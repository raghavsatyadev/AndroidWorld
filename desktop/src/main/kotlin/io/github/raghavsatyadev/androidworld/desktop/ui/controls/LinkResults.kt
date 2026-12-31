package io.github.raghavsatyadev.androidworld.desktop.ui.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.BannerAction
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.BannerTone
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.DeepLinkLauncherIntent
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.DeepLinkLauncherState
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.HandlersRow
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.HandlersState
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.LaunchBanner
import io.github.raghavsatyadev.androidworld.desktop.ui.apps.Hint
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** "Who handles this link?", answered by the device's resolver a moment after typing stops. */
@Composable
internal fun HandlersLine(state: DeepLinkLauncherState) {
  var showAll by rememberSaveable { mutableStateOf(false) }
  Column(Modifier.animateContentSize()) {
    when (val handlers = state.handlers) {
      HandlersState.Hidden -> Unit
      HandlersState.Checking ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          EnergyOpenRing(hue = EnergyHue.Cobalt, size = 18.dp)
          Caption("Checking which app opens this link…")
        }
      is HandlersState.Ready -> {
        val row = HandlersRow.of(handlers.handlers, state.packageName, state::label)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(Modifier.size(10.dp).background(toneColor(row.tone), CircleShape))
          Text(row.text, style = MaterialTheme.typography.bodyMedium)
          row.handler?.let {
            Text(
              state.label(it.substringBefore('/')),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          row.link?.let {
            EnergyGhostButton(onClick = { showAll = !showAll }) { Text(it.removeSuffix(" ▾")) }
          }
        }
        AnimatedVisibility(showAll && row.link != null, enter = reveal(), exit = conceal()) {
          Column(Modifier.padding(start = 18.dp)) {
            handlers.handlers.matches.forEach {
              Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
          }
        }
      }
    }
  }
}

/** The result of the last Open, in the hue of how it went, with its follow-up action. */
@Composable
internal fun BannerCard(
  banner: LaunchBanner,
  label: (String) -> String,
  onIntent: (DeepLinkLauncherIntent) -> Unit,
  copy: (String, String) -> Unit,
) {
  val hue =
    when (banner.tone) {
      BannerTone.Success -> EnergyHue.Emerald
      BannerTone.Warning -> EnergyHue.Gold
      BannerTone.Error -> EnergyHue.Coral
    }
  GlassPanel(
    shape = MaterialTheme.shapes.large,
    hue = hue,
    glow = { 0.45f },
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          banner.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        banner.appPackage?.let(label)?.takeUnless { it in banner.title }?.let {
          Text(it, style = MaterialTheme.typography.labelLarge)
        }
        if (banner.detail.isNotBlank()) Text(banner.detail, style = MaterialTheme.typography.bodyMedium)
        banner.mono?.let {
          Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        }
        when (val action = banner.action) {
          is BannerAction.CopyVerifyCommand ->
            EnergyGhostButton(onClick = { copy(action.command, action.toast) }, hue = hue) {
              Text("Copy verify command")
            }
          BannerAction.TurnOnColdStart ->
            EnergyGhostButton(onClick = { onIntent(DeepLinkLauncherIntent.SetColdStart(true)) }, hue = hue) {
              Text("Turn on cold start")
            }
          null -> Unit
        }
      }
      IconTooltip("Dismiss") {
        EnergyIconButton(onClick = { onIntent(DeepLinkLauncherIntent.DismissResult) }, hue = hue) {
          Icon(Icons.Filled.Close, "Dismiss")
        }
      }
    }
  }
}

/** Links opened before, newest first. A click fills the form; play opens it again. */
@Composable
internal fun LinkHistory(state: DeepLinkLauncherState, onIntent: (DeepLinkLauncherIntent) -> Unit) {
  SectionCard("History") {
    if (state.history.isEmpty()) {
      Caption("Links you open appear here.")
      return@SectionCard
    }
    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      state.history.forEach { entry ->
        val target = entry.handledBy.ifBlank { entry.packageName }
        val meta =
          listOfNotNull(target.takeIf(String::isNotBlank)?.let(state::label), whenText(entry.lastRun))
            .joinToString(" · ")
        GlassPanel(
          shape = MaterialTheme.shapes.medium,
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.medium)
              .desktopHover(MaterialTheme.shapes.medium)
              .clickable { onIntent(DeepLinkLauncherIntent.Reuse(entry)) },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                entry.uri,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (meta.isNotEmpty()) {
                Text(
                  meta,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Hint("Open again") {
                EnergyIconButton(
                  onClick = { onIntent(DeepLinkLauncherIntent.Rerun(entry)) },
                  enabled = state.serial != null && !state.launch.busy,
                  hue = EnergyHue.Cobalt,
                ) {
                  Icon(Icons.Filled.PlayArrow, "Open again")
                }
              }
              Hint("Remove from history") {
                EnergyIconButton(
                  onClick = { onIntent(DeepLinkLauncherIntent.Remove(entry)) },
                  hue = EnergyHue.Coral,
                ) {
                  Icon(Icons.Filled.Delete, "Remove")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun toneColor(tone: BannerTone): Color =
  when (tone) {
    BannerTone.Success -> EnergyHue.Emerald.core
    BannerTone.Warning -> EnergyHue.Gold.core
    BannerTone.Error -> EnergyHue.Coral.core
  }

private val WHEN_FORMAT = DateTimeFormatter.ofPattern("d MMM, HH:mm")

private fun whenText(millis: Long): String? =
  millis.takeIf { it > 0 }?.let {
    WHEN_FORMAT.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
  }
