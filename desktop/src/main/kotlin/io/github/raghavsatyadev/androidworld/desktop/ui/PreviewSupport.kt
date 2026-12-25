package io.github.raghavsatyadev.androidworld.desktop.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarPresentation
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewState
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DevicePickerItem
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DevicePickerState
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpAccess
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpSession
import io.github.raghavsatyadev.androidworld.core.application.mcp.tools.mcpCatalog
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.device.Device
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionKind
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionState
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AndroidWorldTheme
import java.awt.Color
import java.awt.GradientPaint
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.jetbrains.skia.Image as SkiaImage

/** Shared light/dark surface wrapper for Compose Desktop preview functions. */
@Composable
internal fun PreviewSurface(dark: Boolean, content: @Composable () -> Unit) {
    AndroidWorldTheme(dark = dark) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
    }
}

/** Deterministic fake devices and sample encoded PNG bytes for previews (zero ADB/disk calls). */
internal object PreviewFixtures {
    val pixelSerial: DeviceSerial = DeviceSerial.of("emulator-5554")
    val phoneSerial: DeviceSerial = DeviceSerial.of("R5CX123456A")

    val sampleEmulatorDevice: Device = Device(
        serial = pixelSerial,
        state = DeviceConnectionState.Online,
        product = "sdk_gphone64_arm64",
        model = "Pixel_9_Pro_API_35",
        device = "emu64a",
    )

    val samplePhoneDevice: Device = Device(
        serial = phoneSerial,
        state = DeviceConnectionState.Online,
        product = "e3qxxx",
        model = "SM_S928B",
        device = "e3q",
    )

    val sampleDeviceBar: DeviceBarViewState = DeviceBarViewState(
        bar = DeviceBarPresentation.Online(sampleEmulatorDevice, onlineCount = 2),
        picker = DevicePickerState(
            isOpen = false,
            items = listOf(
                DevicePickerItem(
                    serial = pixelSerial,
                    model = "Pixel_9_Pro_API_35",
                    product = "sdk_gphone64_arm64",
                    connectionKind = DeviceConnectionKind.Emulator,
                    connectionState = DeviceConnectionState.Online,
                    isSelected = true,
                ),
                DevicePickerItem(
                    serial = phoneSerial,
                    model = "SM_S928B",
                    product = "e3qxxx",
                    connectionKind = DeviceConnectionKind.Usb,
                    connectionState = DeviceConnectionState.Online,
                    isSelected = false,
                ),
            ),
        ),
    )

    val sampleMcpStatus: McpStatus = McpStatus(
        access = McpAccess.FullControl,
        port = 49152,
        sessions = listOf(McpSession(id = "s1", clientName = "Claude Code", lastCall = "ui_tree")),
        toolCount = mcpCatalog().size,
    )

    val sampleScreenPng: ByteArray by lazy { createSamplePng(width = 360, height = 760) }

    val sampleScreenBitmap: ImageBitmap by lazy {
        SkiaImage.makeFromEncoded(sampleScreenPng).toComposeImageBitmap()
    }

    private fun createSamplePng(width: Int, height: Int): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        g.paint = GradientPaint(0f, 0f, Color(0x1E, 0x29, 0x3B), 0f, height.toFloat(), Color(0x0F, 0x76, 0x6E))
        g.fillRect(0, 0, width, height)
        g.color = Color(0xFF, 0xFF, 0xFF, 36)
        g.fillRoundRect(24, 48, width - 48, 56, 20, 20)
        g.fillRoundRect(24, 132, width - 48, 160, 24, 24)
        g.color = Color(0x3D, 0xDC, 0x84, 200)
        g.fillRoundRect(24, 320, width - 48, 52, 24, 24)
        g.dispose()
        return ByteArrayOutputStream().use { out ->
            ImageIO.write(image, "png", out)
            out.toByteArray()
        }
    }
}
