@file:OptIn(ExperimentalCoroutinesApi::class)

package io.github.raghavsatyadev.androidworld.core.application.network

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbStreamEvent
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTextResult
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.adb.FakeAdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.device.Device
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionState
import io.github.raghavsatyadev.androidworld.core.domain.device.SelectedDeviceState
import io.github.raghavsatyadev.androidworld.core.domain.network.FakeHostNetworkInfo
import io.github.raghavsatyadev.androidworld.core.domain.network.FakeNetworkRecentsPersistence
import io.github.raghavsatyadev.androidworld.core.domain.network.HostInterfaceEnumeration
import io.github.raghavsatyadev.androidworld.core.domain.network.NetworkInterfaceCandidate
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyEndpoint
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyHost
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyHostResult
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyPort
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyPortResult
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyReadState
import io.github.raghavsatyadev.androidworld.core.domain.process.ByteSink
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

internal val proxySerialA = DeviceSerial.of("AAAA111")
internal val proxySerialB = DeviceSerial.of("BBBB222")

internal fun proxyOnlineState(serial: DeviceSerial) =
    SelectedDeviceState.Online(Device(serial = serial, state = DeviceConnectionState.Online))

internal fun proxyCompletedText(stdout: String, exitCode: Int? = 0) =
    AdbTextResult(AdbOutcome.Completed(exitCode), stdout = stdout, stderr = "")

internal fun proxyControllerHarness(
    transport: AdbTransport,
    hostNetworkInfo: FakeHostNetworkInfo = FakeHostNetworkInfo(),
    recentsPersistence: FakeNetworkRecentsPersistence = FakeNetworkRecentsPersistence(),
): Triple<TestScope, MutableStateFlow<SelectedDeviceState>, ProxyController> {
    val scope = TestScope()
    val dispatcher = StandardTestDispatcher(scope.testScheduler)
    val selectedDeviceState = MutableStateFlow<SelectedDeviceState>(SelectedDeviceState.None)
    val controller = ProxyController(
        scope = scope,
        dispatchers = TestDispatcherProviderFixture(dispatcher),
        transport = transport,
        selectedDeviceState = selectedDeviceState,
        hostNetworkInfo = hostNetworkInfo,
        recentsPersistence = recentsPersistence,
    )
    return Triple(scope, selectedDeviceState, controller)
}

internal data class DelayedResponse(val delayMillis: Long, val stdout: String)

internal class DelayedAdbTransport(private val responses: List<DelayedResponse>) : AdbTransport {
    private var index = 0
    private val _calls = mutableListOf<AdbRequest>()
    val calls: List<AdbRequest> get() = _calls

    override suspend fun executeText(request: AdbRequest): AdbTextResult {
        _calls += request
        val response = responses[index++]
        if (response.delayMillis > 0) delay(response.delayMillis)
        return AdbTextResult(AdbOutcome.Completed(0), stdout = response.stdout, stderr = "")
    }

    override fun executeStream(request: AdbRequest): Flow<AdbStreamEvent> = emptyFlow()

    override suspend fun executeBinary(request: AdbRequest, sink: ByteSink): AdbOutcome = AdbOutcome.Completed(0)
}

class ProxyControllerFormAndIpTest {

    @Test
    fun `editing the port field live-validates without issuing any command`() = runTest {
        val transport = FakeAdbTransport(textScript = { proxyCompletedText(":0") })
        val (scope, selectedDeviceState, controller) = proxyControllerHarness(transport)
        selectedDeviceState.value = proxyOnlineState(proxySerialA)
        scope.runCurrent()

        controller.handle(ProxyIntent.EditHost("10.0.4.117"))
        controller.handle(ProxyIntent.EditPort("70000"))
        scope.runCurrent()

        controller.state.value.portError shouldBe "Port must be 1-65535"
        controller.state.value.canSubmit shouldBe false
    }

    @Test
    fun `a fully valid form can submit`() = runTest {
        val transport = FakeAdbTransport(textScript = { proxyCompletedText(":0") })
        val (scope, selectedDeviceState, controller) = proxyControllerHarness(transport)
        selectedDeviceState.value = proxyOnlineState(proxySerialA)
        scope.runCurrent()

        controller.handle(ProxyIntent.EditHost("10.0.4.117"))
        controller.handle(ProxyIntent.EditPort("8888"))
        scope.runCurrent()

        controller.state.value.canSubmit shouldBe true
    }

    @Test
    fun `selecting a recent fills the fields without enabling`() = runTest {
        val transport = FakeAdbTransport(textScript = { proxyCompletedText(":0") })
        val recents = FakeNetworkRecentsPersistence(
            initial = listOf(
                ProxyEndpoint(
                    (ProxyHost.parse("10.0.4.117") as ProxyHostResult.Valid).host,
                    (ProxyPort.parse(8888) as ProxyPortResult.Valid).port,
                ),
            ),
        )
        val (scope, selectedDeviceState, controller) = proxyControllerHarness(transport, recentsPersistence = recents)
        selectedDeviceState.value = proxyOnlineState(proxySerialA)
        scope.runCurrent()
        val requestsBefore = transport.textRequests.size

        val endpoint = controller.state.value.recents.single()
        controller.handle(ProxyIntent.SelectRecent(endpoint))
        scope.runCurrent()

        controller.state.value.hostInput shouldBe "10.0.4.117"
        controller.state.value.portInput shouldBe "8888"
        transport.textRequests.size shouldBe requestsBefore
    }

    @Test
    fun `enabling successfully records the endpoint as the most recent, persisted entry`() = runTest {
        val responses = mutableListOf("10.0.4.117:8888")
        val transport = FakeAdbTransport(textScript = { proxyCompletedText(responses.removeFirst()) })
        val recents = FakeNetworkRecentsPersistence()
        val (scope, selectedDeviceState, controller) = proxyControllerHarness(transport, recentsPersistence = recents)
        selectedDeviceState.value = proxyOnlineState(proxySerialA)
        scope.runCurrent()
        responses += "ignored-put-response"
        responses += "10.0.4.117:8888"

        controller.handle(ProxyIntent.Enable(hostInput = "10.0.4.117", portInput = "8888"))
        scope.runCurrent()

        val expected = ProxyEndpoint(
            (ProxyHost.parse("10.0.4.117") as ProxyHostResult.Valid).host,
            (ProxyPort.parse(8888) as ProxyPortResult.Valid).port,
        )
        controller.state.value.recents shouldBe listOf(expected)
        recents.writes.last() shouldBe listOf(expected)
    }

    @Test
    fun `a recents persistence failure is surfaced without stopping later proxy work`() = runTest {
        val responses = mutableListOf(":0", "ignored-put-response", "10.0.4.117:8888", "ignored-reset", ":0")
        val transport = FakeAdbTransport(textScript = { proxyCompletedText(responses.removeFirst()) })
        val recents = FakeNetworkRecentsPersistence().apply {
            writeFailure = IllegalStateException("disk full")
        }
        val (scope, selectedDeviceState, controller) = proxyControllerHarness(transport, recentsPersistence = recents)
        selectedDeviceState.value = proxyOnlineState(proxySerialA)
        scope.runCurrent()

        controller.handle(ProxyIntent.Enable(hostInput = "10.0.4.117", portInput = "8888"))
        scope.runCurrent()

        controller.state.value.error shouldBe "Failed to save recent proxy endpoints: disk full"

        controller.handle(ProxyIntent.Reset)
        scope.runCurrent()

        controller.state.value.readState shouldBe ProxyReadState.Disabled
        controller.state.value.error shouldBe null
        transport.textRequests.size shouldBe 5
    }

    @Test
    fun `a device switch preserves recents and form text but resets per-serial truth`() = runTest {
        val transport = FakeAdbTransport(textScript = { proxyCompletedText(":0") })
        val recents = FakeNetworkRecentsPersistence(
            initial = listOf(
                ProxyEndpoint(
                    (ProxyHost.parse("10.0.4.117") as ProxyHostResult.Valid).host,
                    (ProxyPort.parse(8888) as ProxyPortResult.Valid).port,
                ),
            ),
        )
        val (scope, selectedDeviceState, controller) = proxyControllerHarness(transport, recentsPersistence = recents)
        selectedDeviceState.value = proxyOnlineState(proxySerialA)
        scope.runCurrent()
        controller.handle(ProxyIntent.EditHost("proxy.acme.dev"))
        scope.runCurrent()

        selectedDeviceState.value = proxyOnlineState(proxySerialB)
        scope.runCurrent()

        controller.state.value.hostInput shouldBe "proxy.acme.dev"
        controller.state.value.recents.size shouldBe 1
        controller.state.value.serial shouldBe proxySerialB
        controller.state.value.readState shouldBe ProxyReadState.Disabled
    }

    @Test
    fun `Use my computer IP fills the host field with the single resolved candidate`() = runTest {
        val transport = FakeAdbTransport(textScript = { proxyCompletedText(":0") })
        val hostNetworkInfo = FakeHostNetworkInfo(
            enumeration = HostInterfaceEnumeration.Success(
                listOf(NetworkInterfaceCandidate("en0", "Wi-Fi", "10.0.4.117", isUp = true, isLoopback = false)),
            ),
        )
        val (scope, selectedDeviceState, controller) = proxyControllerHarness(transport, hostNetworkInfo = hostNetworkInfo)
        selectedDeviceState.value = proxyOnlineState(proxySerialA)
        scope.runCurrent()

        controller.handle(ProxyIntent.UseComputerIp)
        scope.runCurrent()

        controller.state.value.hostInput shouldBe "10.0.4.117"
        controller.state.value.isResolvingIp shouldBe false
        controller.state.value.isBusy shouldBe false
        controller.state.value.error shouldBe null
    }

    @Test
    fun `Use my computer IP offers the interfaces to pick from when there are several`() = runTest {
        val transport = FakeAdbTransport(textScript = { proxyCompletedText(":0") })
        val hostNetworkInfo = FakeHostNetworkInfo(
            enumeration = HostInterfaceEnumeration.Success(
                listOf(
                    NetworkInterfaceCandidate("en0", "Wi-Fi", "10.0.4.117", isUp = true, isLoopback = false),
                    NetworkInterfaceCandidate("en1", "Ethernet", "10.0.4.200", isUp = true, isLoopback = false),
                ),
            ),
        )
        val (scope, selectedDeviceState, controller) = proxyControllerHarness(transport, hostNetworkInfo = hostNetworkInfo)
        selectedDeviceState.value = proxyOnlineState(proxySerialA)
        scope.runCurrent()

        controller.handle(ProxyIntent.UseComputerIp)
        scope.runCurrent()

        controller.state.value.hostInput shouldBe ""
        controller.state.value.error shouldBe null
        controller.state.value.ipChoices.size shouldBe 2
        controller.state.value.isBusy shouldBe false
    }

    @Test
    fun `Use my computer IP surfaces discovery failure as an error`() = runTest {
        val transport = FakeAdbTransport(textScript = { proxyCompletedText(":0") })
        val hostNetworkInfo = FakeHostNetworkInfo(enumeration = HostInterfaceEnumeration.Failed("permission denied"))
        val (scope, selectedDeviceState, controller) = proxyControllerHarness(transport, hostNetworkInfo = hostNetworkInfo)
        selectedDeviceState.value = proxyOnlineState(proxySerialA)
        scope.runCurrent()

        controller.handle(ProxyIntent.UseComputerIp)
        scope.runCurrent()

        controller.state.value.error shouldBe "permission denied"
        controller.state.value.isResolvingIp shouldBe false
        controller.state.value.isBusy shouldBe false
    }

    @Test
    fun `a device switch queued before a resolve is drained suppresses the stale IP result`() = runTest {
        val transport = DelayedAdbTransport(
            listOf(
                DelayedResponse(delayMillis = 50, stdout = ":0"),
                DelayedResponse(delayMillis = 0, stdout = ":0"),
            ),
        )
        val hostNetworkInfo = FakeHostNetworkInfo(
            enumeration = HostInterfaceEnumeration.Success(
                listOf(NetworkInterfaceCandidate("en0", "Wi-Fi", "10.0.4.117", isUp = true, isLoopback = false)),
            ),
        )
        val (scope, selectedDeviceState, controller) = proxyControllerHarness(transport, hostNetworkInfo = hostNetworkInfo)
        selectedDeviceState.value = proxyOnlineState(proxySerialA)
        scope.runCurrent()

        controller.handle(ProxyIntent.UseComputerIp)
        selectedDeviceState.value = proxyOnlineState(proxySerialB)
        scope.runCurrent()

        scope.advanceTimeBy(50)
        scope.runCurrent()

        controller.state.value.hostInput shouldBe ""
        controller.state.value.serial shouldBe proxySerialB
        controller.state.value.readState shouldBe ProxyReadState.Disabled
        controller.state.value.isResolvingIp shouldBe false
    }
}
