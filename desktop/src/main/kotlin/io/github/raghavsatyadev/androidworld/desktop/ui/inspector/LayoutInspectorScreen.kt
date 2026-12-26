package io.github.raghavsatyadev.androidworld.desktop.ui.inspector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.layout.InspectorCapture
import io.github.raghavsatyadev.androidworld.core.application.layout.LayoutInspectorState
import io.github.raghavsatyadev.androidworld.core.application.layout.LayoutSnapshot
import io.github.raghavsatyadev.androidworld.core.domain.layout.PixelRect
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiHierarchy
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiNode
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiNodeFlags
import io.github.raghavsatyadev.androidworld.desktop.di.InspectorModule
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.StableBusySlot
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss")

@Composable
fun LayoutInspectorScreen(module: InspectorModule) {
    val vm = module.viewModel
    val state by vm.state.collectAsState()

    LaunchedEffect(Unit) { vm.onShown() }

    LayoutInspectorScreenContent(
        state = state,
        onHighlightIssuesChange = vm::setHighlightIssues,
        onRecapture = vm::recapture,
        onTap = vm::selectAt,
        onSelectNode = vm::select,
        onToggleNode = vm::toggle,
        onExpandAll = vm::expandAll,
        onCollapseAll = vm::collapseAll,
    )
}

/** Stateless Layout Inspector screen with screenshot overlay, view hierarchy tree, and audit panel. */
@Composable
fun LayoutInspectorScreenContent(
    state: LayoutInspectorState,
    onHighlightIssuesChange: (Boolean) -> Unit,
    onRecapture: () -> Unit,
    onTap: (Double, Double) -> Unit,
    onSelectNode: (Int) -> Unit,
    onToggleNode: (Int) -> Unit,
    onExpandAll: () -> Unit,
    onCollapseAll: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Layout inspector",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                val capture = state.capture
                if (capture != null) {
                    val timeStr = remember(capture.capturedAtMillis) {
                        Instant.ofEpochMilli(capture.capturedAtMillis).atZone(ZoneId.systemDefault()).format(TIME_FORMATTER)
                    }
                    val subtitle = listOfNotNull(
                        capture.deviceName.takeIf { it.isNotBlank() },
                        capture.activity?.takeIf { it.isNotBlank() },
                        timeStr,
                    ).joinToString(" · ")
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .toggleable(
                        value = state.highlightIssues,
                        role = Role.Switch,
                        onValueChange = onHighlightIssuesChange,
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Highlight issues", style = MaterialTheme.typography.labelLarge)
                Switch(
                    checked = state.highlightIssues,
                    onCheckedChange = null,
                )
            }

            StableBusySlot(busy = state.capturing, size = 32.dp, indicatorSize = 24.dp) {}

            FilledTonalButton(
                onClick = onRecapture,
                enabled = state.deviceOnline && !state.capturing,
                shapes = ButtonDefaults.shapes(),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text("Refresh")
            }
        }

        state.error?.let { err ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        if (state.deviceGone) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Device disconnected: showing the last capture.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        val capture = state.capture
        if (capture != null) {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(0.36f).fillMaxHeight(),
                ) {
                    InspectorScreenshot(
                        capture = capture,
                        state = state,
                        onTap = onTap,
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(0.32f).fillMaxHeight(),
                ) {
                    NodeTreePane(
                        state = state,
                        onSelect = onSelectNode,
                        onToggle = onToggleNode,
                        onExpandAll = onExpandAll,
                        onCollapseAll = onCollapseAll,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                InspectorSidePanel(
                    state = state,
                    onSelect = onSelectNode,
                    modifier = Modifier.weight(0.32f).fillMaxHeight(),
                )
            }
        } else {
            EmptyState(
                text = if (state.capturing) "Capturing screen hierarchy…" else "Select an online device and press Refresh.",
                icon = Icons.Outlined.AccountTree,
                loading = state.capturing,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

@Preview(name = "Inspector Light", widthDp = 1200, heightDp = 800)
@Composable
private fun LayoutInspectorScreenLightPreview() {
    LayoutInspectorScreenPreview(dark = false)
}

@Preview(name = "Inspector Dark", widthDp = 1200, heightDp = 800)
@Composable
private fun LayoutInspectorScreenDarkPreview() {
    LayoutInspectorScreenPreview(dark = true)
}

@Composable
private fun LayoutInspectorScreenPreview(dark: Boolean) {
    val root = UiNode(
        id = 0,
        className = "android.widget.FrameLayout",
        packageName = "com.example.shop.debug",
        bounds = PixelRect(0, 0, 360, 760),
        children = listOf(
            UiNode(1, "android.widget.TextView", "com.example.shop.debug:id/title", "Featured Items", packageName = "com.example.shop.debug", bounds = PixelRect(24, 48, 336, 104)),
            UiNode(2, "android.widget.ImageButton", "com.example.shop.debug:id/cart_button", packageName = "com.example.shop.debug", bounds = PixelRect(24, 132, 60, 168), flags = UiNodeFlags(clickable = true, focusable = true)),
            UiNode(3, "android.widget.Button", "com.example.shop.debug:id/checkout_btn", "Checkout", packageName = "com.example.shop.debug", bounds = PixelRect(24, 320, 336, 372), flags = UiNodeFlags(clickable = true, focusable = true)),
        ),
    )
    PreviewSurface(dark = dark) {
        LayoutInspectorScreenContent(
            state = LayoutInspectorState(
                capture = InspectorCapture(
                    snapshot = LayoutSnapshot(PreviewFixtures.sampleScreenPng, UiHierarchy(root, densityDpi = 480)),
                    serial = PreviewFixtures.pixelSerial,
                    deviceName = "Pixel 9 Pro API 35",
                    activity = ".MainActivity",
                    capturedAtMillis = 1_764_410_000_000L,
                ),
                deviceOnline = true,
                deviceName = "Pixel 9 Pro API 35",
                selectedNodeId = 2,
                expanded = setOf(0),
                highlightIssues = true,
            ),
            onHighlightIssuesChange = {},
            onRecapture = {},
            onTap = { _, _ -> },
            onSelectNode = {},
            onToggleNode = {},
            onExpandAll = {},
            onCollapseAll = {},
        )
    }
}
