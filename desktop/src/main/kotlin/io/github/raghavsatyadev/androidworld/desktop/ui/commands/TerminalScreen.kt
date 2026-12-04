package io.github.raghavsatyadev.androidworld.desktop.ui.commands

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.androidworld.core.application.commands.TerminalIntent
import io.github.raghavsatyadev.androidworld.core.application.commands.TerminalLine
import io.github.raghavsatyadev.androidworld.core.application.commands.TerminalState
import io.github.raghavsatyadev.androidworld.core.application.commands.TerminalStatus
import io.github.raghavsatyadev.androidworld.desktop.di.CommandsModule
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.apps.Hint
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.MonoCodeStyle

@Composable
fun TerminalScreen(module: CommandsModule) {
    val state by module.terminal.state.collectAsState()
    LaunchedEffect(state.serial, state.status) {
        if (state.status == TerminalStatus.Idle) module.terminal.handle(TerminalIntent.Start)
    }
    TerminalScreenContent(state, module.terminal::handle)
}

/** Scrollback above, an input line with its prompt below. Up/Down walk the history. Stateless. */
@Composable
fun TerminalScreenContent(state: TerminalState, onIntent: (TerminalIntent) -> Unit) {
    if (state.status == TerminalStatus.NoDevice) {
        EmptyState("Pick an online device from the menu at the top right to open its shell.", icon = Icons.Filled.Terminal)
        return
    }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("adb shell on ${state.serial}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (state.status == TerminalStatus.Starting || state.status == TerminalStatus.Running) {
                LoadingIndicator(Modifier.size(28.dp))
            }
            state.lastExitCode?.takeIf { it != 0 }?.let {
                Text("exit $it", color = MaterialTheme.colorScheme.error, style = MonoCodeStyle)
            }
            Hint("Clear the scrollback") {
                IconButton(onClick = { onIntent(TerminalIntent.Clear) }) { Icon(Icons.Filled.ClearAll, "Clear") }
            }
            Hint("End the shell and anything it runs, then open a new one (resets the directory)") {
                IconButton(onClick = { onIntent(TerminalIntent.Restart) }) { Icon(Icons.Filled.RestartAlt, "Restart shell") }
            }
        }
        Scrollback(state.lines, Modifier.weight(1f))
        InputLine(state, onIntent)
        Text(
            "No tty: full-screen programs such as top or vi don't work (try top -n 1). Restart stops a command that won't end.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(name = "Terminal Light", widthDp = 1100, heightDp = 760)
@Composable
private fun TerminalScreenLightPreview() {
    PreviewSurface(dark = false) {
        TerminalScreenContent(state = sampleTerminalState(), onIntent = {})
    }
}

@Preview(name = "Terminal Dark", widthDp = 1100, heightDp = 760)
@Composable
private fun TerminalScreenDarkPreview() {
    PreviewSurface(dark = true) {
        TerminalScreenContent(state = sampleTerminalState(), onIntent = {})
    }
}

private fun sampleTerminalState() = TerminalState(
    serial = "emulator-5554",
    status = TerminalStatus.Ready,
    directory = "/sdcard/Download",
    lines = listOf(
        TerminalLine.Notice("Shell session opened on emulator-5554."),
        TerminalLine.Command("emulator-5554:/ \$", "cd /sdcard/Download && ls -la"),
        TerminalLine.Output("total 24"),
        TerminalLine.Output("drwxrwx--x 2 root sdcard_rw 4096 2026-11-29 10:12 ."),
        TerminalLine.Output("-rw-rw---- 1 root sdcard_rw 8420 2026-11-29 10:12 trace.json"),
        TerminalLine.Command("emulator-5554:/sdcard/Download \$", "getprop ro.build.version.release"),
        TerminalLine.Output("15"),
    ),
    input = "pm list packages -3",
)

@Composable
private fun Scrollback(lines: List<TerminalLine>, modifier: Modifier) {
    val list = rememberLazyListState()
    LaunchedEffect(lines.size) { if (lines.isNotEmpty()) list.scrollToItem(lines.lastIndex) }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        SelectionContainer {
            LazyColumn(state = list, modifier = Modifier.horizontalScroll(rememberScrollState()), contentPadding = PaddingValues(12.dp)) {
                items(lines) { line ->
                    val (text, color) = when (line) {
                        is TerminalLine.Command -> (if (line.prompt.isEmpty()) line.text else "${line.prompt} ${line.text}") to
                            MaterialTheme.colorScheme.primary
                        is TerminalLine.Output -> line.text to MaterialTheme.colorScheme.onSurface
                        is TerminalLine.Notice -> line.text to
                            if (line.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(text, color = color, style = MonoCodeStyle.copy(fontSize = 12.sp), softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun InputLine(state: TerminalState, onIntent: (TerminalIntent) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(state.canSubmit) { if (state.canSubmit) focus.requestFocus() }
    OutlinedTextField(
        value = state.input,
        onValueChange = { onIntent(TerminalIntent.EditInput(it.replace("\n", ""))) },
        enabled = state.canSubmit,
        singleLine = true,
        prefix = { Text(if (state.status == TerminalStatus.Running) "stdin> " else "${state.prompt} ", fontFamily = AppMonoFontFamily) },
        placeholder = { if (state.status == TerminalStatus.Ended) Text("The shell ended. Press Restart.") },
        textStyle = MonoCodeStyle,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.Enter, Key.NumPadEnter -> { onIntent(TerminalIntent.Submit); true }
                Key.DirectionUp -> { onIntent(TerminalIntent.HistoryPrevious); true }
                Key.DirectionDown -> { onIntent(TerminalIntent.HistoryNext); true }
                else -> false
            }
        },
    )
}
