package io.github.raghavsatyadev.androidworld.desktop.ui.device

import io.github.raghavsatyadev.androidworld.desktop.ui.components.IconTooltip

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.constraintlayout.compose.ConstraintLayout
import io.github.raghavsatyadev.androidworld.core.application.remote.RemoteControlIntent
import io.github.raghavsatyadev.androidworld.core.application.remote.RemoteControlViewState
import io.github.raghavsatyadev.androidworld.core.domain.input.SystemKey
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors

@Composable
fun RemoteCard(graph: AppGraph) {
    val vm = graph.remote.remote
    val state by vm.state.collectAsState()
    RemoteCardContent(state = state, onPress = { vm.handle(RemoteControlIntent.Press(it)) })
}

/**
 * Stateless remote control panel with D-pad, navigation, volume, power, and media keys.
 * Zero inner card-in-card border: focus attaches to the card itself with a primary focus ring only when active.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RemoteCardContent(state: RemoteControlViewState, onPress: (SystemKey) -> Unit) {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val emerald = LocalSemanticColors.current.emerald

    fun pressAndRefocus(k: SystemKey) {
        onPress(k)
        focus.requestFocus()
    }

    SectionCard(
        title = "Remote",
        modifier = Modifier
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) {
                    false
                } else {
                    remoteKeyFor(e.key)?.let {
                        onPress(it)
                        true
                    } ?: false
                }
            }
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                focus.requestFocus()
            }
            .let { mod ->
                if (focused) mod.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraLarge)
                else mod
            },
        trailing = {
            Surface(
                shape = CircleShape,
                color = if (focused) emerald.container else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (focused) emerald.onContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Outlined.Keyboard, null, Modifier.size(14.dp))
                    Text(
                        if (focused) "Keys active" else "Click for shortcuts",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 0.dp,
            ) {
                DpadCluster(
                    enabled = state.enabled,
                    onPress = { pressAndRefocus(it) },
                    modifier = Modifier.padding(12.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TonalRemotePill("Back", Icons.AutoMirrored.Rounded.ArrowBack, state.enabled) { pressAndRefocus(SystemKey.Back) }
                    TonalRemotePill("Home", Icons.Rounded.Home, state.enabled) { pressAndRefocus(SystemKey.Home) }
                    TonalRemotePill("Menu", Icons.Rounded.Menu, state.enabled) { pressAndRefocus(SystemKey.Menu) }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TonalRemotePill("Vol −", Icons.AutoMirrored.Rounded.VolumeDown, state.enabled) { pressAndRefocus(SystemKey.VolumeDown) }
                    TonalRemotePill("Mute", Icons.AutoMirrored.Rounded.VolumeOff, state.enabled) { pressAndRefocus(SystemKey.Mute) }
                    TonalRemotePill("Vol +", Icons.AutoMirrored.Rounded.VolumeUp, state.enabled) { pressAndRefocus(SystemKey.VolumeUp) }
                    FilledTonalButton(
                        onClick = { pressAndRefocus(SystemKey.Power) },
                        enabled = state.enabled,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Power")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MediaIconButton(Icons.Rounded.SkipPrevious, "Previous", state.enabled) { pressAndRefocus(SystemKey.MediaPrevious) }
                    MediaIconButton(Icons.Rounded.FastRewind, "Rewind", state.enabled) { pressAndRefocus(SystemKey.Rewind) }
                    MediaIconButton(Icons.Rounded.PlayArrow, "Play/Pause", state.enabled) { pressAndRefocus(SystemKey.PlayPause) }
                    MediaIconButton(Icons.Rounded.FastForward, "Fast forward", state.enabled) { pressAndRefocus(SystemKey.FastForward) }
                    MediaIconButton(Icons.Rounded.SkipNext, "Next", state.enabled) { pressAndRefocus(SystemKey.MediaNext) }
                    MediaIconButton(Icons.Rounded.Stop, "Stop", state.enabled) { pressAndRefocus(SystemKey.MediaStop) }
                }
            }
        }

        Text(
            text = if (state.enabled) {
                "Arrow keys · Enter (OK) · Esc / Backspace (Back) · H (Home) · M (Menu) · + / − (volume) · Space (play)"
            } else {
                "Pick a connected device to send remote keys."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TonalRemotePill(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaIconButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconTooltip(description) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val DpadCell = 50.dp
private val DpadGap = 6.dp
private val DpadSize = DpadCell * 3 + DpadGap * 2

/** D-pad: Up/Left/Right/Down hang off the centered primary OK button, 6dp apart. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DpadCluster(enabled: Boolean, onPress: (SystemKey) -> Unit, modifier: Modifier = Modifier) {
    ConstraintLayout(modifier = modifier.size(DpadSize)) {
        val (up, left, ok, right, down) = createRefs()
        IconTooltip(
            "Up",
            modifier = Modifier.constrainAs(up) {
                bottom.linkTo(ok.top, DpadGap)
                centerHorizontallyTo(ok)
            },
        ) {
            FilledTonalIconButton(
                onClick = { onPress(SystemKey.Up) },
                enabled = enabled,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.size(DpadCell),
            ) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up")
            }
        }
        IconTooltip(
            "Left",
            modifier = Modifier.constrainAs(left) {
                end.linkTo(ok.start, DpadGap)
                centerVerticallyTo(ok)
            },
        ) {
            FilledTonalIconButton(
                onClick = { onPress(SystemKey.Left) },
                enabled = enabled,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.size(DpadCell),
            ) {
                Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = "Left")
            }
        }
        FilledIconButton(
            onClick = { onPress(SystemKey.DpadCenter) },
            enabled = enabled,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.constrainAs(ok) { centerTo(parent) }.size(DpadCell),
        ) {
            Text("OK", style = MaterialTheme.typography.labelLarge)
        }
        IconTooltip(
            "Right",
            modifier = Modifier.constrainAs(right) {
                start.linkTo(ok.end, DpadGap)
                centerVerticallyTo(ok)
            },
        ) {
            FilledTonalIconButton(
                onClick = { onPress(SystemKey.Right) },
                enabled = enabled,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.size(DpadCell),
            ) {
                Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = "Right")
            }
        }
        IconTooltip(
            "Down",
            modifier = Modifier.constrainAs(down) {
                top.linkTo(ok.bottom, DpadGap)
                centerHorizontallyTo(ok)
            },
        ) {
            FilledTonalIconButton(
                onClick = { onPress(SystemKey.Down) },
                enabled = enabled,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.size(DpadCell),
            ) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down")
            }
        }
    }
}

private fun remoteKeyFor(key: Key): SystemKey? =
    when (key) {
        Key.DirectionUp -> SystemKey.Up
        Key.DirectionDown -> SystemKey.Down
        Key.DirectionLeft -> SystemKey.Left
        Key.DirectionRight -> SystemKey.Right
        Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> SystemKey.DpadCenter
        Key.Escape, Key.Backspace -> SystemKey.Back
        Key.H -> SystemKey.Home
        Key.M -> SystemKey.Menu
        Key.Plus, Key.Equals, Key.NumPadAdd -> SystemKey.VolumeUp
        Key.Minus, Key.NumPadSubtract -> SystemKey.VolumeDown
        Key.Spacebar, Key.MediaPlayPause -> SystemKey.PlayPause
        else -> null
    }
