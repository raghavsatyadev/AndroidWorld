package io.github.raghavsatyadev.androidworld.desktop.ui.emulators

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySwitch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesIntent
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesState
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImage
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImageServices
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImages
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ScrollbarBox
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.Caption
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.RefreshButton

/** Full-window catalog screen for searching, filtering, sorting, and installing/removing emulator system images. */
@Composable
fun SystemImagesCatalogScreen(
    state: SystemImagesState,
    onIntent: (SystemImagesIntent) -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf(CatalogStatusFilter.Available) }
    var serviceFilter by rememberSaveable { mutableStateOf<SystemImageServices?>(null) }
    var targetFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var abiFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var sortBy by rememberSaveable { mutableStateOf(CatalogSort.NewestApi) }

    val availableTargets = remember(state.images) {
        state.images.map { it.targetLabel }.distinct().sorted()
    }
    val availableAbis = remember(state.images) {
        state.images.map { it.abi }.distinct().sorted()
    }

    val filtered = remember(
        state.images,
        state.hostAbis,
        state.showAllAbis,
        query,
        statusFilter,
        serviceFilter,
        targetFilter,
        abiFilter,
        sortBy,
    ) {
        val needle = query.trim()
        val matching = state.images.filter { image ->
            val matchesStatus = when (statusFilter) {
                CatalogStatusFilter.All -> true
                CatalogStatusFilter.Available -> !image.installed
                CatalogStatusFilter.Installed -> image.installed
            }
            val matchesAbi = when {
                abiFilter != null -> image.abi == abiFilter
                image.installed -> true
                state.showAllAbis || state.hostAbis.isEmpty() -> true
                else -> image.abi in state.hostAbis
            }
            val matchesService = serviceFilter == null || image.services == serviceFilter
            val matchesTarget = targetFilter == null || image.targetLabel == targetFilter
            val matchesQuery = needle.isEmpty() ||
                image.osVersionLabel.contains(needle, ignoreCase = true) ||
                image.apiLabel.contains(needle, ignoreCase = true) ||
                image.tagLabel.contains(needle, ignoreCase = true) ||
                image.services.label.contains(needle, ignoreCase = true) ||
                image.targetLabel.contains(needle, ignoreCase = true) ||
                image.abi.contains(needle, ignoreCase = true) ||
                image.description.contains(needle, ignoreCase = true)
            matchesStatus && matchesAbi && matchesService && matchesTarget && matchesQuery
        }
        val comparator = when (sortBy) {
            CatalogSort.NewestApi ->
                compareByDescending<SystemImage, String>(SystemImages.apiOrder) { it.apiLevel }
                    .thenBy(nullsFirst<Int>()) { it.extension }
                    .thenBy { it.services.ordinal }
                    .thenBy { it.abi }
            CatalogSort.OldestApi ->
                compareBy<SystemImage, String>(SystemImages.apiOrder) { it.apiLevel }
                    .thenBy(nullsFirst<Int>()) { it.extension }
                    .thenBy { it.services.ordinal }
                    .thenBy { it.abi }
            CatalogSort.Services ->
                compareBy<SystemImage> { it.services.ordinal }
                    .thenByDescending(SystemImages.apiOrder) { it.apiLevel }
                    .thenBy { it.abi }
            CatalogSort.Abi ->
                compareBy<SystemImage> { it.abi }
                    .thenByDescending(SystemImages.apiOrder) { it.apiLevel }
                    .thenBy { it.services.ordinal }
            CatalogSort.InstalledFirst ->
                compareByDescending<SystemImage> { it.installed }
                    .thenByDescending(SystemImages.apiOrder) { it.apiLevel }
                    .thenBy { it.services.ordinal }
        }
        matching.sortedWith(comparator)
    }

    val hasActiveFilters = query.isNotBlank() ||
        statusFilter != CatalogStatusFilter.Available ||
        serviceFilter != null ||
        targetFilter != null ||
        abiFilter != null

    val screenFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { screenFocus.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    onBack()
                    true
                } else {
                    false
                }
            }
            .focusRequester(screenFocus)
            .focusable()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CatalogHeader(
            totalShown = filtered.size,
            installedCount = state.installed.size,
            showAllAbis = state.showAllAbis,
            onBack = onBack,
            onToggleAllAbis = { onIntent(SystemImagesIntent.SetShowAllAbis(it)) },
            onRefresh = { onIntent(SystemImagesIntent.Refresh) },
        )

        ImageMessageBanner(state.message) { onIntent(SystemImagesIntent.DismissMessage) }
        ImageRunningTaskRow(state.task) { onIntent(SystemImagesIntent.Cancel) }

        CatalogFilterBar(
            query = query,
            onQuery = { query = it },
            statusFilter = statusFilter,
            onStatusFilter = { statusFilter = it },
            serviceFilter = serviceFilter,
            onServiceFilter = { serviceFilter = it },
            targetFilter = targetFilter,
            availableTargets = availableTargets,
            onTargetFilter = { targetFilter = it },
            abiFilter = abiFilter,
            availableAbis = availableAbis,
            showAllAbis = state.showAllAbis,
            onAbiFilter = { abiFilter = it },
            sortBy = sortBy,
            onSortBy = { sortBy = it },
            hasActiveFilters = hasActiveFilters,
            onReset = {
                query = ""
                statusFilter = CatalogStatusFilter.Available
                serviceFilter = null
                targetFilter = null
                abiFilter = null
            },
        )

        if (state.loading && !state.loaded) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    EnergyOpenRing(hue = EnergyHue.Emerald, size = 26.dp)
                    Caption("Reading system images from the android CLI…")
                }
            }
        } else if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("No system images match these filters.", style = MaterialTheme.typography.titleMedium)
                    if (!state.showAllAbis && abiFilter == null && state.hostAbis.isNotEmpty()) {
                        Caption("Showing ABIs for this computer (${state.hostAbis.joinToString()}). Turn on All ABIs to see the rest.")
                    }
                    if (hasActiveFilters) {
                        EnergySecondaryButton(onClick = {
                            query = ""
                            statusFilter = CatalogStatusFilter.All
                            serviceFilter = null
                            targetFilter = null
                            abiFilter = null
                        }, hue = EnergyHue.Emerald) {
                            Text("Show all images")
                        }
                    }
                }
            }
        } else {
            val listState = rememberLazyListState()
            ScrollbarBox(listState, Modifier.fillMaxSize()) { contentModifier ->
                LazyColumn(
                    state = listState,
                    modifier = contentModifier,
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.path }) { image ->
                        SystemImageRow(
                            image = image,
                            hostAbis = state.hostAbis,
                            showInstalledBadge = true,
                        ) {
                            if (image.installed) {
                                IconTooltip("Delete system image") {
                                    EnergyIconButton(
                                        onClick = { onIntent(SystemImagesIntent.Remove(image)) },
                                        enabled = state.task == null,
                                        hue = EnergyHue.Coral,
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            } else {
                                EnergySecondaryButton(
                                    onClick = { onIntent(SystemImagesIntent.Install(image)) },
                                    enabled = state.task == null,
                                    hue = EnergyHue.Emerald,
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Install")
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
private fun CatalogHeader(
    totalShown: Int,
    installedCount: Int,
    showAllAbis: Boolean,
    onBack: () -> Unit,
    onToggleAllAbis: (Boolean) -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTooltip("Back to Emulators (Esc)") {
            EnergyIconButton(onClick = onBack, hue = EnergyHue.Emerald) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "System image catalog",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Caption("$totalShown shown · $installedCount installed on this machine")
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .toggleable(
                        value = showAllAbis,
                        role = Role.Switch,
                        onValueChange = onToggleAllAbis,
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("All ABIs", style = MaterialTheme.typography.labelLarge)
                EnergySwitch(checked = showAllAbis, onCheckedChange = onToggleAllAbis, hue = EnergyHue.Emerald)
            }
            RefreshButton(onClick = onRefresh)
        }
    }
}

@Preview
@Composable
private fun SystemImagesCatalogPreviewDark() {
    PreviewSurface(dark = true) {
        SystemImagesCatalogScreen(
            state = sampleSystemImagesState(),
            onIntent = {},
            onBack = {},
        )
    }
}

@Preview
@Composable
private fun SystemImagesCatalogPreviewLight() {
    PreviewSurface(dark = false) {
        SystemImagesCatalogScreen(
            state = sampleSystemImagesState(),
            onIntent = {},
            onBack = {},
        )
    }
}
