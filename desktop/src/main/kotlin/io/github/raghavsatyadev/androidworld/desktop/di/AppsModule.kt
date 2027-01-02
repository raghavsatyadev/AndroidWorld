package io.github.raghavsatyadev.androidworld.desktop.di

import io.github.raghavsatyadev.androidworld.desktop.confirm.ConfirmRequest
import io.github.raghavsatyadev.androidworld.desktop.deeplinks.LazyDeepLinkAnalyzer
import io.github.raghavsatyadev.androidworld.desktop.persistence.AppStore
import io.github.raghavsatyadev.androidworld.core.adapters.adb.appdata.AdbAppDatabaseTransfer
import io.github.raghavsatyadev.androidworld.core.adapters.adb.packages.AdbPackageRepository
import io.github.raghavsatyadev.androidworld.core.adapters.jvm.deeplinks.JvmApkDeepLinkAnalyzer
import io.github.raghavsatyadev.androidworld.core.adapters.jvm.deeplinks.JvmAssetLinksFetcher
import io.github.raghavsatyadev.androidworld.core.adapters.jvm.sqlite.JdbcSqliteEngine
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsIntent
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsViewModel
import io.github.raghavsatyadev.androidworld.core.application.apps.AppsIntent
import io.github.raghavsatyadev.androidworld.core.application.apps.AppLifecycleViewModel
import io.github.raghavsatyadev.androidworld.core.application.apps.AppsViewModel
import io.github.raghavsatyadev.androidworld.core.application.apps.ClearDataViewModel
import io.github.raghavsatyadev.androidworld.core.application.apps.SelectedPackageViewModel
import io.github.raghavsatyadev.androidworld.core.application.apps.UninstallViewModel
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.device.SelectedDeviceState
import io.github.raghavsatyadev.androidworld.core.domain.feedback.FeedbackSeverity
import io.github.raghavsatyadev.androidworld.core.domain.packages.PackageRepository
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Area
import java.io.File
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * The Apps area: package list, the selected app's lifecycle / clear / uninstall actions and its
 * details page. Shares the core's use cases, so the Apps screen, the Device screen's current-app
 * card and MCP all go through the same per-package guards. The same view models
 * as the core's own composition.
 */
class AppsModule(private val core: AppGraph) {
    private val moduleScope = core.childScope()
    private val _installingApk = MutableStateFlow(false)

    /** `true` while an `adb install -r` from the Apps picker or drag-and-drop is in flight. */
    val installingApk: StateFlow<Boolean> = _installingApk.asStateFlow()
    val selectedPackage = SelectedPackageViewModel(core.childScope(), core.dispatchers, core.adapters.selectedPackage)

    val packages: PackageRepository = AdbPackageRepository(
        scope = core.childScope(),
        dispatchers = core.dispatchers,
        transport = core.adbTransport,
        appInfoHelper = core.appInfoHelper,
    )

    val list = AppsViewModel(
        scope = core.childScope(),
        dispatchers = core.dispatchers,
        packageRepository = packages,
        selectedDeviceViewModel = core.selectedDevice,
        selectedPackageViewModel = selectedPackage,
        pinnedPackages = core.adapters.pinnedPackages,
    )

    val lifecycle = AppLifecycleViewModel(
        scope = core.childScope(),
        dispatchers = core.dispatchers,
        selectedDeviceState = core.selectedDevice.state,
        selectedPackageState = selectedPackage.state,
        appLifecycleUseCase = core.lifecycle,
        feedback = core.feedback,
    )

    val clearData = ClearDataViewModel(
        scope = core.childScope(),
        dispatchers = core.dispatchers,
        selectedDeviceState = core.selectedDevice.state,
        selectedPackageState = selectedPackage.state,
        currentPackageScope = list.currentPackageScope,
        clearDataUseCase = core.clearData,
        confirmationPort = core.confirmations,
        packageRepository = packages,
        feedback = core.feedback,
    )

    val uninstall = UninstallViewModel(
        scope = core.childScope(),
        dispatchers = core.dispatchers,
        selectedDeviceState = core.selectedDevice.state,
        selectedPackageState = selectedPackage.state,
        currentPackageScope = list.currentPackageScope,
        uninstallUseCase = core.uninstall,
        confirmationPort = core.confirmations,
        packageRepository = packages,
        selectedPackageViewModel = selectedPackage,
        feedback = core.feedback,
    )

    val details = AppDetailsViewModel(
        scope = core.childScope(),
        dispatchers = core.dispatchers,
        transport = core.adbTransport,
        databases = AdbAppDatabaseTransfer(core.adbTransport),
        sqlite = JdbcSqliteEngine(),
        selectedDeviceState = core.selectedDevice.state,
        deepLinkAnalyzer = LazyDeepLinkAnalyzer {
            val analyzer = core.sdk.tool("cmdline-tools", "apkanalyzer") ?: return@LazyDeepLinkAnalyzer null
            JvmApkDeepLinkAnalyzer(
                transport = core.adbTransport,
                processes = core.processExecutor,
                apkanalyzer = analyzer.toString(),
                apksigner = core.sdk.tool("build-tools", "apksigner")?.toString(),
                cacheRoot = AppStore.appDirectory().resolve("deep-links"),
                projectHash = "androidworld",
                assetLinksFetcher = JvmAssetLinksFetcher(),
            )
        },
        confirmDiscard = { title, detail ->
            core.confirmations.ask(ConfirmRequest(title = title, message = detail, confirmLabel = "Discard"))
        },
    )

    init {
        // The details page follows the selected package, opened once its row (label, icon) is loaded.
        list.state
            .map { state -> state.selectedPackageName to state.rows.firstOrNull { it.packageName == state.selectedPackageName } }
            .filter { (name, row) -> name == null || row != null }
            .distinctUntilChanged { a, b -> a.first == b.first }
            .onEach { (name, row) ->
                if (name == null || row == null) details.handle(AppDetailsIntent.Close)
                else details.handle(AppDetailsIntent.Open(name, row.label, row.icon))
            }
            .launchIn(moduleScope)
        // Coming back to Apps re-reads the package list.
        core.navigator.location
            .map { it.area == Area.Apps }
            .distinctUntilChanged()
            .drop(1)
            .filter { it }
            .onEach { list.handle(AppsIntent.Refresh) }
            .launchIn(moduleScope)
    }

    /** Installs one or more `.apk` files via `adb install -r` on the selected online device and refreshes packages. */
    fun installApks(apks: List<File>) {
        val valid = apks.filter { it.isFile && it.name.endsWith(".apk", ignoreCase = true) }
        if (valid.isEmpty() || _installingApk.value) return
        val serial = (core.selectedDevice.state.value as? SelectedDeviceState.Online)?.device?.serial
        if (serial == null) {
            core.toast("Connect an online device to install an APK", FeedbackSeverity.Warning)
            return
        }
        moduleScope.launch(core.dispatchers.io) {
            _installingApk.value = true
            var installedCount = 0
            try {
                for (apk in valid) {
                    val result = core.adbTransport.executeText(
                        AdbDeviceRequest(serial, AdbOperation.Host(listOf("install", "-r", apk.absolutePath)), 5.minutes),
                    )
                    val output = (result.stdout.trim() + "\n" + result.stderr.trim()).trim()
                    val outcome = result.outcome
                    val succeeded = outcome is AdbOutcome.Completed &&
                        (outcome.exitCode == null || outcome.exitCode == 0) &&
                        "Success" in output
                    if (succeeded) {
                        installedCount++
                    } else {
                        val reason = output.lineSequence().firstOrNull { it.isNotBlank() } ?: outcome.toString()
                        core.toast("Install of ${apk.name} failed: $reason", FeedbackSeverity.Error)
                    }
                }
                if (installedCount > 0) {
                    val summary = if (installedCount == 1 && valid.size == 1) {
                        "Installed ${valid.single().name}"
                    } else {
                        "Installed $installedCount APKs"
                    }
                    core.toast(summary, FeedbackSeverity.Success)
                    list.handle(AppsIntent.Refresh)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                core.toast("APK install failed: ${e.message ?: "unknown error"}", FeedbackSeverity.Error)
            } finally {
                _installingApk.value = false
            }
        }
    }
}
