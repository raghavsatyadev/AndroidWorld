@file:OptIn(ExperimentalCoroutinesApi::class)

package io.github.raghavsatyadev.androidworld.core.application.mirroring

import io.github.raghavsatyadev.androidworld.core.application.feedback.FeedbackViewModel
import io.github.raghavsatyadev.androidworld.core.application.nav.NavigationViewModel
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.device.Device
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionState
import io.github.raghavsatyadev.androidworld.core.domain.device.SelectedDeviceState
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveredTool
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryError
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryOutcome
import io.github.raghavsatyadev.androidworld.core.domain.discovery.FakeHostPlatformProvider
import io.github.raghavsatyadev.androidworld.core.domain.discovery.FakeToolLocator
import io.github.raghavsatyadev.androidworld.core.domain.discovery.OperatingSystem
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolExecutablePath
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolSource
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolVersion
import io.github.raghavsatyadev.androidworld.core.domain.dispatch.DispatcherProvider
import io.github.raghavsatyadev.androidworld.core.domain.nav.FakeNavigationPersistence
import io.github.raghavsatyadev.androidworld.core.domain.nav.NavigationState
import io.github.raghavsatyadev.androidworld.core.domain.nav.ViewId
import io.github.raghavsatyadev.androidworld.core.domain.process.ProcessEvent
import io.github.raghavsatyadev.androidworld.core.domain.process.ProcessExecutor
import io.github.raghavsatyadev.androidworld.core.domain.process.ProcessRequest
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

private class AvailabilityTestDispatchers(dispatcher: CoroutineDispatcher) : DispatcherProvider {
    override val default = dispatcher
    override val io = dispatcher
    override val main = dispatcher
}

private class AvailabilityScriptedProcessExecutor(
    private val script: (ProcessRequest) -> Flow<ProcessEvent>,
) : ProcessExecutor {
    val requests = mutableListOf<ProcessRequest>()
    override fun execute(request: ProcessRequest): Flow<ProcessEvent> {
        requests += request
        return script(request)
    }
}

private fun availabilityRunningForeverFlow(): Flow<ProcessEvent> = flow {
    emit(ProcessEvent.StderrText("INFO: Device: Pixel 8 Pro"))
    awaitCancellation()
}

private val availSerialA = DeviceSerial.of("AAAA111")
private val availScrcpyVersion = ToolVersion.of("2.7")

private fun availDiscoveredScrcpy() = DiscoveredTool(
    id = ToolId.Scrcpy,
    source = ToolSource.PathFallback,
    path = ToolExecutablePath.of("/opt/homebrew/bin/scrcpy"),
    version = availScrcpyVersion,
)

private fun availOnlineDevice(serial: DeviceSerial) = Device(serial = serial, state = DeviceConnectionState.Online)

class MirroringAvailabilityTest {

    private class Harness(
        toolOutcome: (ToolId) -> DiscoveryOutcome = { DiscoveryOutcome.Found(availDiscoveredScrcpy()) },
        script: (ProcessRequest) -> Flow<ProcessEvent> = { availabilityRunningForeverFlow() },
    ) {
        val scope = TestScope()
        val dispatcher = StandardTestDispatcher(scope.testScheduler)
        val dispatchers = AvailabilityTestDispatchers(dispatcher)
        val executor = AvailabilityScriptedProcessExecutor(script)
        val sessionManager = MirroringSessionManager(
            scope = scope,
            dispatchers = dispatchers,
            toolLocator = FakeToolLocator { toolOutcome(it) },
            processExecutor = executor,
        )
        val availability = ScrcpyAvailabilityViewModel(
            scope,
            dispatchers,
            FakeToolLocator { toolOutcome(it) },
            FakeHostPlatformProvider(OperatingSystem.MacOs),
        )
        val selectedDeviceState = MutableStateFlow<SelectedDeviceState>(SelectedDeviceState.None)
        val feedback = FeedbackViewModel(scope = scope, dispatchers = dispatchers)
        val navigation = NavigationViewModel(scope, dispatchers, FakeNavigationPersistence(), ViewId.Device)
        val viewModel = MirroringViewModel(
            scope = scope,
            dispatchers = dispatchers,
            selectedDeviceState = selectedDeviceState,
            sessionManager = sessionManager,
            feedback = feedback,
            navigation = navigation,
            currentOptions = { io.github.raghavsatyadev.androidworld.core.domain.mirroring.MirroringOptions.DEFAULT },
            scrcpyAvailability = availability,
        )
    }

    @Test
    fun `a missing scrcpy is known before any click and blocks starting with the fix in the toast`() = runTest {
        val discoveryError = DiscoveryError.ToolNotFound(ToolId.Scrcpy, listOf(ToolSource.PathFallback))
        val h = Harness(toolOutcome = { DiscoveryOutcome.Failed(discoveryError) })
        h.selectedDeviceState.value = SelectedDeviceState.Online(availOnlineDevice(availSerialA))
        h.scope.runCurrent()

        h.viewModel.state.value.scrcpy.shouldBeInstanceOf<ScrcpyAvailability.Missing>()

        h.viewModel.handle(MirroringIntent.Toggle)
        h.scope.runCurrent()

        h.executor.requests shouldBe emptyList()
        h.viewModel.state.value.presentationState shouldBe MirroringPresentationState.Idle
        val toast = h.feedback.state.value.toasts.single()
        toast.text shouldBe "scrcpy is not installed, or not on PATH. Install it (brew install scrcpy) or set its path in Settings."
        toast.action?.label shouldBe "Open Settings"
    }

    @Test
    fun `check again re-resolves scrcpy and re-enables mirroring once it is installed`() = runTest {
        var installed = false
        val h = Harness(
            toolOutcome = {
                if (installed) {
                    DiscoveryOutcome.Found(availDiscoveredScrcpy())
                } else {
                    DiscoveryOutcome.Failed(DiscoveryError.ToolNotFound(ToolId.Scrcpy, emptyList()))
                }
            },
        )
        h.scope.runCurrent()

        installed = true
        h.viewModel.handle(MirroringIntent.RecheckScrcpy)
        h.scope.runCurrent()

        h.viewModel.state.value.scrcpy shouldBe ScrcpyAvailability.Available(availScrcpyVersion)
    }

    @Test
    fun `open settings asks navigation to open Settings every time and keeps the current view`() = runTest {
        val h = Harness()
        h.scope.runCurrent()
        val settingsRequests = mutableListOf<Unit>()
        h.scope.backgroundScope.launch { h.navigation.openSettingsRequests.collect { settingsRequests += it } }
        h.scope.runCurrent()

        repeat(2) {
            h.viewModel.handle(MirroringIntent.OpenSettings)
            h.scope.runCurrent()
        }

        settingsRequests.size shouldBe 2
        h.navigation.state.value shouldBe NavigationState.Ready(ViewId.Device)
    }

    @Test
    fun `scrcpy disappearing after the check is noticed by the failed start`() = runTest {
        var installed = true
        val h = Harness(
            toolOutcome = {
                if (installed) {
                    DiscoveryOutcome.Found(availDiscoveredScrcpy())
                } else {
                    DiscoveryOutcome.Failed(DiscoveryError.ToolNotFound(ToolId.Scrcpy, emptyList()))
                }
            },
        )
        h.selectedDeviceState.value = SelectedDeviceState.Online(availOnlineDevice(availSerialA))
        h.scope.runCurrent()
        h.viewModel.state.value.scrcpy.shouldBeInstanceOf<ScrcpyAvailability.Available>()

        installed = false
        h.viewModel.handle(MirroringIntent.Toggle)
        h.scope.runCurrent()

        h.viewModel.state.value.scrcpy.shouldBeInstanceOf<ScrcpyAvailability.Missing>()
    }
}
