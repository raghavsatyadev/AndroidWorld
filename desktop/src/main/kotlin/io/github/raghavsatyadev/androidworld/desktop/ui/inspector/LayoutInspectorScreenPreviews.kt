package io.github.raghavsatyadev.androidworld.desktop.ui.inspector

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.layout.InspectorCapture
import io.github.raghavsatyadev.androidworld.core.application.layout.LayoutInspectorState
import io.github.raghavsatyadev.androidworld.core.application.layout.LayoutSnapshot
import io.github.raghavsatyadev.androidworld.core.domain.layout.PixelRect
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiHierarchy
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiNode
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiNodeFlags
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleRoot = UiNode(
    id = 0,
    className = "android.widget.FrameLayout",
    packageName = "com.example.shop.debug",
    bounds = PixelRect(0, 0, 360, 760),
    children = listOf(
        UiNode(
            id = 1,
            className = "android.widget.TextView",
            resourceId = "com.example.shop.debug:id/title",
            text = "Featured Items",
            packageName = "com.example.shop.debug",
            bounds = PixelRect(24, 48, 336, 104),
        ),
        UiNode(
            id = 2,
            className = "android.widget.ImageButton",
            resourceId = "com.example.shop.debug:id/cart_button",
            packageName = "com.example.shop.debug",
            bounds = PixelRect(24, 132, 60, 168),
            flags = UiNodeFlags(clickable = true, focusable = true),
        ),
        UiNode(
            id = 3,
            className = "android.widget.Button",
            resourceId = "com.example.shop.debug:id/checkout_btn",
            text = "Checkout",
            packageName = "com.example.shop.debug",
            bounds = PixelRect(24, 320, 336, 372),
            flags = UiNodeFlags(clickable = true, focusable = true),
        ),
    ),
)

private val sampleInspectorState = LayoutInspectorState(
    capture = InspectorCapture(
        snapshot = LayoutSnapshot(
            png = PreviewFixtures.sampleScreenPng,
            hierarchy = UiHierarchy(root = sampleRoot, densityDpi = 480),
        ),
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
)

@Preview(name = "Inspector Light", widthDp = 1200, heightDp = 800)
@Composable
fun LayoutInspectorScreenLightPreview() {
    PreviewSurface(dark = false) {
        LayoutInspectorScreenContent(
            state = sampleInspectorState,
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

@Preview(name = "Inspector Dark", widthDp = 1200, heightDp = 800)
@Composable
fun LayoutInspectorScreenDarkPreview() {
    PreviewSurface(dark = true) {
        LayoutInspectorScreenContent(
            state = sampleInspectorState,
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
