package io.github.raghavsatyadev.androidworld.desktop.ui.commands

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.ui.apps.Hint
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.MonoCodeStyle
import io.github.raghavsatyadev.androidworld.core.application.commands.CommandBrowserIntent
import io.github.raghavsatyadev.androidworld.core.application.commands.CommandBrowserState
import io.github.raghavsatyadev.androidworld.core.application.commands.CommandRun
import io.github.raghavsatyadev.androidworld.core.application.commands.CurrentValue
import io.github.raghavsatyadev.androidworld.core.domain.commands.CommandEntry
import io.github.raghavsatyadev.androidworld.core.domain.commands.CommandRisk
import io.github.raghavsatyadev.appkit.motion.animationsEnabled

/** One catalog entry: a header that opens it, then its fields, current value, preview, Run and output. */
@Composable
internal fun CommandEntryCard(
    entry: CommandEntry,
    state: CommandBrowserState,
    open: Boolean,
    onIntent: (CommandBrowserIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassPanel(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        hue = if (open) EnergyHue.Cobalt else null,
        glow = { if (open) 0.30f else 0f },
    ) {
        Column {
            EntryHeader(entry, open) { onIntent(CommandBrowserIntent.Open(if (open) null else entry.id)) }
            AnimatedVisibility(open, enter = reveal(), exit = conceal()) {
                EntryBody(entry, state, onIntent)
            }
        }
    }
}

@Composable
private fun EntryHeader(entry: CommandEntry, open: Boolean, onToggle: () -> Unit) {
    val turn by animateFloatAsState(
        if (open) 180f else 0f,
        if (animationsEnabled()) MaterialTheme.motionScheme.fastSpatialSpec() else snap(),
    )
    Row(
        Modifier.fillMaxWidth()
            .desktopHover(MaterialTheme.shapes.extraLarge)
            .clickable(role = Role.Button, onClickLabel = if (open) "Collapse ${entry.name}" else "Expand ${entry.name}", onClick = onToggle)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(entry.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RiskBadge(entry.risk)
        Text(entry.category.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.Rounded.ExpandMore, if (open) "Collapse" else "Expand", Modifier.rotate(turn), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RiskBadge(risk: CommandRisk) {
    val (label, hue) = when (risk) {
        CommandRisk.Read -> "Read" to EnergyHue.Emerald
        CommandRisk.Reversible -> "Changes" to EnergyHue.Gold
        CommandRisk.Destructive -> "Asks first" to EnergyHue.Coral
    }
    EnergyBadge(hue = hue) { Text(label) }
}

@Composable
private fun EntryBody(entry: CommandEntry, state: CommandBrowserState, onIntent: (CommandBrowserIntent) -> Unit) {
    val values = state.valuesOf(entry)
    val problems = state.problems(entry)
    val run = state.runs[entry.id]
    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        entry.warning?.let { WarningLine(it) }
        entry.fields.forEachIndexed { index, field ->
            CommandFieldInput(
                field = field,
                value = values.getOrElse(index) { "" },
                problem = problems[index],
                onValue = { onIntent(CommandBrowserIntent.SetField(entry.id, index, it)) },
            )
        }
        if (entry.current != null) CurrentValueRow(state.currents[entry.id], state.canReadCurrent(entry)) { onIntent(CommandBrowserIntent.ReadCurrent(entry.id)) }
        CommandLine(state.preview(entry))
        RunRow(entry, state, run, onIntent)
        AnimatedVisibility(run != null && !run.running, enter = reveal(), exit = conceal()) {
            run?.let { RunOutput(it) { onIntent(CommandBrowserIntent.ClearOutput(entry.id)) } }
        }
    }
}

@Composable
private fun WarningLine(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.WarningAmber, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun CurrentValueRow(current: CurrentValue?, canRead: Boolean, onRefresh: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Now", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AnimatedContent(current, Modifier.weight(1f), transitionSpec = fadeThrough(), label = "current") { value ->
            when (value) {
                CurrentValue.Reading -> EnergyOpenRing(hue = EnergyHue.Cobalt, size = 22.dp)
                is CurrentValue.Known -> SelectionContainer { Text(value.text, style = MonoCodeStyle) }
                is CurrentValue.Unknown -> Text(value.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                null -> Text(if (canRead) "Not read yet" else "Fill in the fields to read it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Hint("Read again from the device") {
            EnergyIconButton(
                onClick = onRefresh,
                enabled = canRead && current != CurrentValue.Reading,
                hue = EnergyHue.Cobalt,
            ) { Icon(Icons.Outlined.Refresh, "Read again") }
        }
    }
}

/** The exact command line that Run sends, with placeholders for fields still empty. */
@Composable
private fun CommandLine(line: String) {
    GlassPanel(shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        SelectionContainer {
            Text(
                "$ adb shell $line",
                style = MonoCodeStyle,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun RunRow(entry: CommandEntry, state: CommandBrowserState, run: CommandRun?, onIntent: (CommandBrowserIntent) -> Unit) {
    val running = run?.running == true
    val runHue = if (entry.risk == CommandRisk.Destructive) EnergyHue.Coral else EnergyHue.Cobalt
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        EnergyButton(
            onClick = { onIntent(CommandBrowserIntent.Run(entry.id)) },
            enabled = state.canRun(entry),
            hue = runHue,
        ) {
            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
            Text("Run", Modifier.padding(start = 6.dp))
        }
        AnimatedVisibility(running, enter = reveal(), exit = conceal()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EnergyOpenRing(hue = runHue, size = 26.dp)
                EnergySecondaryButton(onClick = { onIntent(CommandBrowserIntent.Cancel(entry.id)) }, hue = EnergyHue.Coral) { Text("Cancel") }
            }
        }
        if (state.serial == null) Text("Pick a device first", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun RunOutput(run: CommandRun, onClear: () -> Unit) {
    val statusColor = when {
        run.failed -> MaterialTheme.colorScheme.error
        run.exitCode == 0 -> LocalSemanticColors.current.emerald.accent
        else -> MaterialTheme.colorScheme.onSurface
    }
    GlassPanel(
        shape = MaterialTheme.shapes.medium,
        hue = if (run.failed) EnergyHue.Coral else null,
        glow = { if (run.failed) 0.40f else 0f },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val status = when {
                    run.exitCode != null -> "Exit code ${run.exitCode}"
                    run.failed -> "Failed"
                    else -> "Done"
                }
                Text(status, style = MaterialTheme.typography.labelLarge, color = statusColor, modifier = Modifier.weight(1f))
                EnergyGhostButton(onClick = onClear) { Text("Clear") }
            }
            SelectionContainer {
                Text(
                    run.output.ifEmpty { "(no output)" },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily, fontFeatureSettings = "tnum"),
                    modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                )
            }
        }
    }
}
