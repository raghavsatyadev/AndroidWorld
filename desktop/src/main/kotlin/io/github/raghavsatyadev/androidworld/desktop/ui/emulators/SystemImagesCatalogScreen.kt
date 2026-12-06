package io.github.raghavsatyadev.androidworld.desktop.ui.emulators

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesIntent
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesState
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImage
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImageServices
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImages
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.IconTooltip
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.Caption
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.RefreshButton

private enum class CatalogStatusFilter(val label: String) {
    Available("Not installed"),
    All("All"),
    Installed("Installed"),
}

private enum class CatalogSort(val label: String) {
    NewestApi("Newest API"),
    OldestApi("Oldest API"),
    Services("Google services"),
    Abi("ABI"),
    InstalledFirst("Installed first"),
}

/** Full-window catalog screen for searching, filtering, sorting, and installing/removing emulator system images. */
@OptIn(ExperimentalLayoutApi::class)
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
                    LoadingIndicator(Modifier.size(32.dp))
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
                        OutlinedButton(onClick = {
                            query = ""
                            statusFilter = CatalogStatusFilter.All
                            serviceFilter = null
                            targetFilter = null
                            abiFilter = null
                        }) {
                            Text("Show all images")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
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
                                IconButton(
                                    onClick = { onIntent(SystemImagesIntent.Remove(image)) },
                                    enabled = state.task == null,
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete")
                                }
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { onIntent(SystemImagesIntent.Install(image)) },
                                enabled = state.task == null,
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
            IconButton(onClick = onBack) {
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
            Text("All ABIs", style = MaterialTheme.typography.labelLarge)
            Switch(checked = showAllAbis, onCheckedChange = onToggleAllAbis)
            RefreshButton(onClick = onRefresh)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogFilterBar(
    query: String,
    onQuery: (String) -> Unit,
    statusFilter: CatalogStatusFilter,
    onStatusFilter: (CatalogStatusFilter) -> Unit,
    serviceFilter: SystemImageServices?,
    onServiceFilter: (SystemImageServices?) -> Unit,
    targetFilter: String?,
    availableTargets: List<String>,
    onTargetFilter: (String?) -> Unit,
    abiFilter: String?,
    availableAbis: List<String>,
    onAbiFilter: (String?) -> Unit,
    sortBy: CatalogSort,
    onSortBy: (CatalogSort) -> Unit,
    hasActiveFilters: Boolean,
    onReset: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconTooltip("Clear search") {
                            IconButton(onClick = { onQuery("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear")
                            }
                        }
                    }
                },
                placeholder = { Text("Search Android version, API (e.g. 38), Play Store, Wear OS, arm64…") },
                modifier = Modifier.weight(1f),
            )
            CatalogDropdown(
                label = "Sort: ${sortBy.label}",
                leadingIcon = { Icon(Icons.Filled.Sort, contentDescription = null, modifier = Modifier.size(18.dp)) },
                options = CatalogSort.entries,
                optionLabel = { it.label },
                onSelect = onSortBy,
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CatalogStatusFilter.entries.forEach { status ->
                FilterChip(
                    selected = statusFilter == status,
                    onClick = { onStatusFilter(status) },
                    label = { Text(status.label) },
                )
            }
            SystemImageServices.entries.forEach { tier ->
                FilterChip(
                    selected = serviceFilter == tier,
                    onClick = { onServiceFilter(if (serviceFilter == tier) null else tier) },
                    label = { Text(tier.label) },
                )
            }
            if (availableTargets.size > 1) {
                CatalogDropdown(
                    label = targetFilter ?: "All devices",
                    options = listOf<String?>(null) + availableTargets,
                    optionLabel = { it ?: "All devices" },
                    onSelect = onTargetFilter,
                )
            }
            if (availableAbis.size > 1) {
                CatalogDropdown(
                    label = abiFilter?.let { "ABI: $it" } ?: "ABI: Auto",
                    options = listOf<String?>(null) + availableAbis,
                    optionLabel = { it ?: "Auto (follows All ABIs)" },
                    onSelect = onAbiFilter,
                )
            }
            if (hasActiveFilters) {
                TextButton(onClick = onReset) {
                    Text("Reset")
                }
            }
        }
    }
}

@Composable
private fun <T> CatalogDropdown(
    label: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(Modifier.width(6.dp))
            }
            Text(label)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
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
