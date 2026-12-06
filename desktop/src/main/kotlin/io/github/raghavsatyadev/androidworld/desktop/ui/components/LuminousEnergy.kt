package io.github.raghavsatyadev.androidworld.desktop.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** True when system / coroutine motion scale allows ambient animations. */
@Composable
fun animationsEnabled(): Boolean {
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    return scale > 0f
}

/**
 * Calm, hue-shifted OKLCH luminous border and "1 + 1 = 3" translucent surface wash derived from
 * AndroidWorld's emerald seed (`±15°` toward warm mint and seafoam-aqua at higher luminance).
 * Allocates no animation when [active] is false, and falls back to a calm static tinted border
 * when [animationsEnabled] is false.
 */
fun Modifier.luminousEnergyBorder(
    active: Boolean,
    shape: Shape,
    strokeWidth: Dp = 1.5.dp,
): Modifier = composed {
    if (!active) return@composed this

    val emerald = LocalSemanticColors.current.emerald
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val animate = animationsEnabled()

    // Hue-shifted neighbors of AndroidWorld's emerald seed (warm mint +15°, seafoam-aqua -15°).
    val coreEmerald = emerald.accent
    val warmMint = if (isDark) Color(0xFFA4F5A8) else Color(0xFF2E8B45)
    val seafoamAqua = if (isDark) Color(0xFF5CE6C8) else Color(0xFF157F6E)

    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "luminousEnergy")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "luminousPhase",
        )
        value
    } else {
        0.15f
    }

    val washAlpha = if (isDark) 0.08f else 0.06f
    val borderAlpha = if (isDark) 0.72f else 0.55f

    this.drawWithContent {
        val outline = shape.createOutline(size, layoutDirection, this)
        val angle = phase * 2.0 * PI
        val dx = (cos(angle) * size.width * 0.45).toFloat()
        val dy = (sin(angle) * size.height * 0.45).toFloat()
        val center = Offset(size.width / 2f, size.height / 2f)

        // Subtle "1 + 1 = 3" translucent hue-shifted wash behind the content.
        val washBrush = Brush.linearGradient(
            colors = listOf(
                warmMint.copy(alpha = washAlpha),
                coreEmerald.copy(alpha = washAlpha * 0.55f),
                seafoamAqua.copy(alpha = washAlpha * 0.9f),
            ),
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
        )
        drawOutline(outline = outline, brush = washBrush)

        drawContent()

        // Calm hue-shifted luminous perimeter stroke.
        val borderBrush = Brush.linearGradient(
            colors = listOf(
                coreEmerald.copy(alpha = borderAlpha * 0.35f),
                warmMint.copy(alpha = borderAlpha),
                seafoamAqua.copy(alpha = borderAlpha * 0.85f),
                coreEmerald.copy(alpha = borderAlpha * 0.35f),
            ),
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
        )
        drawOutline(
            outline = outline,
            brush = borderBrush,
            style = Stroke(width = strokeWidth.toPx()),
        )
    }
}

/**
 * Active/idle status dot: when [active], renders a crisp emerald core with a calm breathing halo
 * (gated by [animationsEnabled]); when idle, renders a quiet neutral outline dot.
 */
@Composable
fun LuminousStatusDot(active: Boolean, modifier: Modifier = Modifier) {
    val emerald = LocalSemanticColors.current.emerald.accent
    val dotColor = if (active) emerald else MaterialTheme.colorScheme.outline
    val animate = active && animationsEnabled()

    Box(modifier.size(16.dp), contentAlignment = Alignment.Center) {
        if (active) {
            val haloProgress = if (animate) {
                val transition = rememberInfiniteTransition(label = "statusDotHalo")
                val value by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "haloPulse",
                )
                value
            } else {
                0.35f
            }
            Box(
                Modifier
                    .size(10.dp)
                    .graphicsLayer {
                        val s = 1f + haloProgress * 0.85f
                        scaleX = s
                        scaleY = s
                        alpha = if (animate) (1f - haloProgress) * 0.45f else 0.25f
                    }
                    .clip(CircleShape)
                    .background(emerald),
            )
        }
        Box(Modifier.size(9.dp).clip(CircleShape).background(dotColor))
    }
}

@Preview(name = "LuminousEnergy Dark")
@Composable
private fun LuminousEnergyDarkPreview() {
    PreviewSurface(dark = true) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.luminousEnergyBorder(active = true, shape = MaterialTheme.shapes.medium),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LuminousStatusDot(active = true)
                    Text("Antigravity 2.0 · active")
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LuminousStatusDot(active = false)
                    Text("Claude Code · idle")
                }
            }
        }
    }
}

@Preview(name = "LuminousEnergy Light")
@Composable
private fun LuminousEnergyLightPreview() {
    PreviewSurface(dark = false) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.padding(16.dp).luminousEnergyBorder(active = true, shape = MaterialTheme.shapes.medium),
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LuminousStatusDot(active = true)
                Text("Antigravity 2.0 · active")
            }
        }
    }
}
