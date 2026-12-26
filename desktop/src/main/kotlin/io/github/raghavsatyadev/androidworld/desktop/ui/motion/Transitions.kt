package io.github.raghavsatyadev.androidworld.desktop.ui.motion

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import io.github.raghavsatyadev.appkit.motion.animationsEnabled

/*
 * The app's transitions. Every duration and curve comes from the theme's M3 Expressive
 * [MotionScheme] (spatial springs for movement, effects springs for fades), so screens never
 * hard-code timings and all motion changes together when the scheme does.
 *
 * - fadeThrough: switching between peers (rail areas, section tabs) — no spatial relation.
 * - ContainerSwitch (SharedContainer.kt): a card or row growing into the page it opens.
 * - reveal / conceal: a block appearing or disappearing inside a screen (banners, editors).
 */

private const val ENTER_SCALE = 0.94f

/** Peer-to-peer switch: the old content fades out quickly, the new one fades and settles in. */
@Composable
fun <S> fadeThrough(): AnimatedContentTransitionScope<S>.() -> ContentTransform {
    val motion = MaterialTheme.motionScheme
    val animate = animationsEnabled()
    return { fadeThroughTransform(motion, animate) }
}

private fun fadeThroughTransform(motion: MotionScheme, animate: Boolean): ContentTransform =
    if (animate) {
        ContentTransform(
            targetContentEnter = fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = ENTER_SCALE),
            initialContentExit = fadeOut(motion.fastEffectsSpec()),
            sizeTransform = SizeTransform(clip = false),
        )
    } else {
        ContentTransform(
            targetContentEnter = fadeIn(motion.fastEffectsSpec()),
            initialContentExit = fadeOut(motion.fastEffectsSpec()),
            sizeTransform = null,
        )
    }

/** A block entering inside a screen: grows open and fades in (plain fade under reduce motion). */
@Composable
fun reveal(): EnterTransition {
    val motion = MaterialTheme.motionScheme
    return if (animationsEnabled()) {
        expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec())
    } else {
        fadeIn(motion.fastEffectsSpec())
    }
}

/** The reverse of [reveal]. */
@Composable
fun conceal(): ExitTransition {
    val motion = MaterialTheme.motionScheme
    return if (animationsEnabled()) {
        shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec())
    } else {
        fadeOut(motion.fastEffectsSpec())
    }
}
