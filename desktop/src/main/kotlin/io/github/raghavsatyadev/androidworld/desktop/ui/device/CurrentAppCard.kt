package io.github.raghavsatyadev.androidworld.desktop.ui.device

import io.github.raghavsatyadev.androidworld.desktop.ui.components.IconTooltip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppAction
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppDisplay
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppViewState
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.ui.components.AppIconImage
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.components.StableBusySlot
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily

@Composable
fun CurrentAppCard(graph: AppGraph) {
    val vm = graph.currentApp
    val state by vm.state.collectAsState()
    DisposableEffect(vm) {
        vm.setVisible(true)
        vm.setWindowFocused(true)
        onDispose { vm.setVisible(false) }
    }
    CurrentAppCardContent(
        state = state,
        onRefresh = vm::refreshNow,
        onAction = vm::perform,
    )
}

/** Stateless Current App card with flat tonal metadata pills, 1 dominant CTA, and confirmation dialog. */
@Composable
fun CurrentAppCardContent(
    state: CurrentAppViewState,
    onRefresh: () -> Unit,
    onAction: (CurrentAppAction, String) -> Unit,
) {
    var confirm by remember { mutableStateOf<Pair<CurrentAppAction, String>?>(null) }

    SectionCard(
        title = "Foreground app",
        trailing = {
            StableBusySlot(busy = state.refreshing || state.busy != null) {
                IconTooltip("Refresh current app") {
                    IconButton(onClick = onRefresh, modifier = Modifier.desktopHover(CircleShape)) {
                        Icon(Icons.Outlined.Refresh, "Refresh current app", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
    ) {
        when (val display = state.display) {
            CurrentAppDisplay.Reading -> LoadingIndicator(Modifier.size(44.dp))
            CurrentAppDisplay.Locked -> Text("The device screen is locked.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            is CurrentAppDisplay.Error -> Text(display.reason, color = MaterialTheme.colorScheme.error)
            is CurrentAppDisplay.Home -> Text(
                "Launcher home" + (display.lastApp?.let { " · last app $it" } ?: ""),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is CurrentAppDisplay.App -> AppDetails(display, state, onAction = { action ->
                val pkg = display.app.packageName
                if (action == CurrentAppAction.ClearData || action == CurrentAppAction.Uninstall) confirm = action to pkg
                else onAction(action, pkg)
            })
        }
    }

    confirm?.let { (action, pkg) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (action == CurrentAppAction.Uninstall) "Uninstall $pkg?" else "Clear data of $pkg?") },
            text = { Text("This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { onAction(action, pkg); confirm = null }) {
                    Text(
                        if (action == CurrentAppAction.Uninstall) "Uninstall" else "Clear data",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppDetails(display: CurrentAppDisplay.App, state: CurrentAppViewState, onAction: (CurrentAppAction) -> Unit) {
    val info = display.snapshot.info
    val details = display.snapshot.details
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        AppIconImage(info?.icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                info?.label ?: display.app.packageName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                display.app.packageName,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                display.app.activity.substringAfterLast('/'),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        details?.versionName?.let { TonalMetaPill("v$it" + (details.versionCode?.let { c -> " ($c)" } ?: "")) }
        details?.targetSdk?.let { TonalMetaPill("target $it") }
        details?.minSdk?.let { TonalMetaPill("min $it") }
        if (details?.debuggable == true) TonalMetaPill("debuggable", highlight = true)
        if (details?.system == true) TonalMetaPill("system")
        display.snapshot.process?.let { p -> TonalMetaPill(if (display.killed) "killed" else "pid ${p.pid}", mono = true) }
    }
    val busy = state.busy != null
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onAction(if (display.killed) CurrentAppAction.Launch else CurrentAppAction.Restart) },
            enabled = !busy,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.widthIn(min = 116.dp),
        ) {
            Icon(if (display.killed) Icons.Rounded.PlayArrow else Icons.Rounded.RestartAlt, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (display.killed) "Launch" else "Restart")
        }
        SecondaryAction("Force stop", Icons.Rounded.Stop, !busy && !display.killed) { onAction(CurrentAppAction.Kill) }
        SecondaryAction("Process death", Icons.Rounded.Stop, !busy && !display.killed) { onAction(CurrentAppAction.ProcessDeath) }
        SecondaryAction("Reset permissions", Icons.Rounded.RestartAlt, !busy) { onAction(CurrentAppAction.ResetPermissions) }
        DangerAction("Clear data", Icons.Outlined.DeleteSweep, !busy) { onAction(CurrentAppAction.ClearData) }
        DangerAction("Uninstall", Icons.Outlined.Delete, !busy && details?.system != true) { onAction(CurrentAppAction.Uninstall) }
    }
}

@Composable
private fun TonalMetaPill(text: String, highlight: Boolean = false, mono: Boolean = false) {
    Surface(
        shape = CircleShape,
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = text,
            style = if (mono) {
                MaterialTheme.typography.labelMedium.copy(fontFamily = AppMonoFontFamily)
            } else {
                MaterialTheme.typography.labelMedium
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SecondaryAction(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) =
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Icon(icon, null, Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DangerAction(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) =
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(6.dp))
        Text(label, color = MaterialTheme.colorScheme.error)
    }
