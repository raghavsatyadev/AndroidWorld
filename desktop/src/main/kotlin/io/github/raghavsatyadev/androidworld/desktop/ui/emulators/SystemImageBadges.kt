package io.github.raghavsatyadev.androidworld.desktop.ui.emulators

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.sdk.ImageMessage
import io.github.raghavsatyadev.androidworld.core.application.sdk.ImageTask
import io.github.raghavsatyadev.androidworld.core.application.sdk.ImageTaskKind
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesState
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImage
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImageServices
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.Caption
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import kotlinx.coroutines.delay

/** Prominent visual row for one [SystemImage] with OS version, API, Google services, target, ABI, and 16 KB badges. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SystemImageRow(
    image: SystemImage,
    hostAbis: Set<String>,
    modifier: Modifier = Modifier,
    showInstalledBadge: Boolean = false,
    trailing: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isHostAbi = hostAbis.isEmpty() || image.abi in hostAbis
    GlassPanel(
        shape = MaterialTheme.shapes.large,
        hue = if (showInstalledBadge && image.installed) EnergyHue.Emerald else null,
        glow = { if (showInstalledBadge && image.installed) 0.25f else 0f },
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = image.osVersionLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ImageBadge(
                        text = image.apiLabel,
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer,
                        mono = true,
                    )
                    if (showInstalledBadge && image.installed) {
                        ImageBadge(
                            text = "Installed",
                            icon = Icons.Filled.CheckCircle,
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ServiceTierBadge(image.services)
                    if (image.targetLabel != "Phone / Tablet") {
                        ImageBadge(
                            text = image.targetLabel,
                            containerColor = colors.surfaceContainerHighest,
                            contentColor = colors.onSurface,
                        )
                    }
                    ImageBadge(
                        text = image.abi,
                        containerColor = if (isHostAbi) colors.surfaceContainerHigh else colors.surfaceContainer,
                        contentColor = if (isHostAbi) colors.onSurface else colors.onSurfaceVariant,
                        mono = true,
                    )
                    if (image.is16KbPages) {
                        ImageBadge(
                            text = "16 KB pages",
                            containerColor = colors.surfaceContainerHighest,
                            contentColor = colors.onSurfaceVariant,
                        )
                    }
                }

                val details = buildString {
                    append("rev ")
                    append(image.version)
                    if (image.description.isNotBlank()) {
                        append(" · ")
                        append(image.description)
                    }
                }
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            trailing()
        }
    }
}

@Composable
internal fun ServiceTierBadge(services: SystemImageServices) {
    val colors = MaterialTheme.colorScheme
    when (services) {
        SystemImageServices.PlayStore -> ImageBadge(
            text = services.label,
            icon = Icons.Filled.Shop,
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
        )
        SystemImageServices.PlayServices -> ImageBadge(
            text = services.label,
            icon = Icons.Filled.Extension,
            containerColor = colors.tertiaryContainer,
            contentColor = colors.onTertiaryContainer,
        )
        SystemImageServices.None -> ImageBadge(
            text = services.label,
            icon = Icons.Filled.Android,
            containerColor = colors.surfaceContainerHighest,
            contentColor = colors.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ImageBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    mono: Boolean = false,
) {
    @Suppress("UNUSED_VARIABLE") val ignoredContainer = containerColor
    @Suppress("UNUSED_VARIABLE") val ignoredContent = contentColor
    GlassPanel(shape = MaterialTheme.shapes.small) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                fontFamily = if (mono) FontFamily.Monospace else null,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun ImageRunningTaskRow(task: ImageTask?, onCancel: () -> Unit) {
    var lastTask by remember { mutableStateOf(task) }
    if (task != null) lastTask = task
    AnimatedVisibility(task != null, enter = reveal(), exit = conceal()) {
        val current = task ?: lastTask ?: return@AnimatedVisibility
        val start = remember(task) { System.currentTimeMillis() }
        var now by remember(task) { mutableStateOf(start) }
        LaunchedEffect(task) {
            if (task != null) {
                while (true) {
                    delay(1000)
                    now = System.currentTimeMillis()
                }
            }
        }
        val elapsedSec = maxOf(0L, (now - start) / 1000)
        val elapsedStr = "%d:%02d".format(elapsedSec / 60, elapsedSec % 60)

        GlassPanel(
            shape = MaterialTheme.shapes.large,
            hue = EnergyHue.Emerald,
            glow = { 0.35f },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EnergyOpenRing(hue = EnergyHue.Emerald, size = 22.dp)
                val text = when {
                    current.cancelling ->
                        "Cancelling ${current.image.osVersionLabel} (${current.image.apiLabel}, ${current.image.abi})…"
                    current.kind == ImageTaskKind.Installing ->
                        "Downloading and installing ${current.image.osVersionLabel} (${current.image.apiLabel}, ${current.image.abi})… Elapsed $elapsedStr"
                    else ->
                        "Deleting ${current.image.osVersionLabel} (${current.image.apiLabel}, ${current.image.abi})…"
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (current.kind == ImageTaskKind.Installing) {
                    EnergySecondaryButton(onClick = onCancel, enabled = !current.cancelling, hue = EnergyHue.Coral) {
                        Text(if (current.cancelling) "Cancelling…" else "Cancel")
                    }
                }
            }
        }
    }
}

@Composable
internal fun ImageMessageBanner(message: ImageMessage?, onDismiss: () -> Unit) {
    AnimatedVisibility(message != null, enter = reveal(), exit = conceal()) {
        val shown = message ?: return@AnimatedVisibility
        val hue = if (shown.isError) EnergyHue.Coral else EnergyHue.Emerald
        GlassPanel(
            shape = MaterialTheme.shapes.large,
            hue = hue,
            glow = { 0.45f },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (shown.isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                    null,
                    tint = if (shown.isError) MaterialTheme.colorScheme.error else LocalSemanticColors.current.emerald.accent,
                )
                Text(shown.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                IconTooltip("Dismiss") {
                    EnergyIconButton(onClick = onDismiss, hue = hue) { Icon(Icons.Filled.Close, "Dismiss") }
                }
            }
        }
    }
}

internal fun sampleSystemImagesState() = SystemImagesState(
    loaded = true,
    hostAbis = setOf("x86_64", "x86"),
    showAllAbis = true,
    images = listOf(
        SystemImage(
            path = "system-images/android-38.0-beta1/google_apis_playstore_ps16k/x86_64",
            apiLevel = "38.0-beta1",
            extension = null,
            tag = "google_apis_playstore_ps16k",
            abi = "x86_64",
            version = "1.0.0",
            description = "16 KB Page Size Google Play Intel x86_64 Atom System Image",
            installed = true,
        ),
        SystemImage(
            path = "system-images/android-38.0-beta1/google_apis_ps16k/x86_64",
            apiLevel = "38.0-beta1",
            extension = null,
            tag = "google_apis_ps16k",
            abi = "x86_64",
            version = "1.0.0",
            description = "16 KB Page Size Google APIs Intel x86_64 Atom System Image",
            installed = false,
        ),
        SystemImage(
            path = "system-images/android-36.1/default/x86_64",
            apiLevel = "36.1",
            extension = null,
            tag = "default",
            abi = "x86_64",
            version = "2.0.0",
            description = "Intel x86_64 Atom System Image",
            installed = false,
        ),
        SystemImage(
            path = "system-images/android-34/android-wear/x86_64",
            apiLevel = "34",
            extension = null,
            tag = "android-wear",
            abi = "x86_64",
            version = "1.0.0",
            description = "Wear OS 5 Intel x86_64 Atom System Image",
            installed = true,
        ),
    ),
)
