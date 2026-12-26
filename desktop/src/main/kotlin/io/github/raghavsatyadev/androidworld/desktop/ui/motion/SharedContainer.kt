@file:OptIn(ExperimentalSharedTransitionApi::class)

package io.github.raghavsatyadev.androidworld.desktop.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import io.github.raghavsatyadev.appkit.motion.animationsEnabled

private val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
private val LocalSharedVisibility = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Swaps between an overview and the page opened from one of its cards, so that the card marked with
 * [sharedContainer] grows into the page and shrinks back. Each side keeps its scroll position.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <S> ContainerSwitch(
    state: S,
    contentKey: (S) -> Any,
    modifier: Modifier = Modifier,
    content: @Composable (S) -> Unit,
) {
    val enter = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val exit = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val saved = rememberSaveableStateHolder()
    SharedTransitionLayout(modifier) {
        AnimatedContent(
            state,
            transitionSpec = { fadeIn(enter) togetherWith fadeOut(exit) },
            contentKey = contentKey,
            label = "container switch",
        ) { shown ->
            CompositionLocalProvider(
                LocalSharedScope provides this@SharedTransitionLayout,
                LocalSharedVisibility provides this,
            ) {
                saved.SaveableStateProvider(contentKey(shown)) { content(shown) }
            }
        }
    }
}

/** Marks one side of a container transform inside a [ContainerSwitch]; does nothing elsewhere. */
@Composable
fun Modifier.sharedContainer(key: String): Modifier {
    if (!animationsEnabled()) return this
    val shared = LocalSharedScope.current ?: return this
    val visibility = LocalSharedVisibility.current ?: return this
    return with(shared) {
        this@sharedContainer.sharedBounds(rememberSharedContentState(key), visibility)
    }
}
