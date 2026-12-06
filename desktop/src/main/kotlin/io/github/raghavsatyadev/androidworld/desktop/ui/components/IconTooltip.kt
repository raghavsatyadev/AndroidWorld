package io.github.raghavsatyadev.androidworld.desktop.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

/**
 * Shows [text] as a plain hover tooltip over an icon-only control. A null or blank [text] shows no
 * tooltip while keeping the same tree so the wrapped control keeps its state.
 */
@Composable
fun IconTooltip(
    text: String?,
    modifier: Modifier = Modifier,
    position: TooltipAnchorPosition = TooltipAnchorPosition.Above,
    content: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(position),
        tooltip = { if (!text.isNullOrBlank()) PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
        modifier = modifier,
        enableUserInput = !text.isNullOrBlank(),
        content = content,
    )
}

@Preview
@Composable
private fun IconTooltipPreview() {
    PreviewSurface(dark = false) {
        IconTooltip("Refresh") {
            IconButton(onClick = {}) { Icon(Icons.Filled.Refresh, "Refresh") }
        }
    }
}
