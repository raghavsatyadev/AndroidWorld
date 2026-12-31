package io.github.raghavsatyadev.androidworld.desktop.ui.emulators

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySegmentedRow
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImageServices
import io.github.raghavsatyadev.appkit.components.IconTooltip

internal enum class CatalogStatusFilter(val label: String) {
    Available("Available"),
    All("All"),
    Installed("Installed"),
}

internal enum class CatalogSort(val label: String) {
    NewestApi("Newest API"),
    OldestApi("Oldest API"),
    Services("Google services"),
    Abi("ABI"),
    InstalledFirst("Installed first"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CatalogFilterBar(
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
    showAllAbis: Boolean,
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
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EnergySegmentedRow(
                options = CatalogStatusFilter.entries.map { it.label },
                selectedIndex = CatalogStatusFilter.entries.indexOf(statusFilter),
                onSelect = { onStatusFilter(CatalogStatusFilter.entries[it]) },
                hue = EnergyHue.Emerald,
            )
            EnergyTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconTooltip("Clear search") {
                            EnergyIconButton(onClick = { onQuery("") }, hue = EnergyHue.Emerald) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear")
                            }
                        }
                    }
                },
                placeholder = "Search Android version, API (e.g. 38), Wear OS, arm64…",
                hue = EnergyHue.Emerald,
                modifier = Modifier.weight(1f),
            )
            CatalogSortButton(sortBy = sortBy, onSortBy = onSortBy)
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Services",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 2.dp),
            )
            SystemImageServices.entries.forEach { tier ->
                val (shortLabel, icon) = when (tier) {
                    SystemImageServices.PlayStore -> "Play Store" to Icons.Filled.Shop
                    SystemImageServices.PlayServices -> "Play Services" to Icons.Filled.Extension
                    SystemImageServices.None -> "AOSP only" to Icons.Filled.Android
                }
                EnergyChip(
                    selected = serviceFilter == tier,
                    onClick = { onServiceFilter(if (serviceFilter == tier) null else tier) },
                    hue = EnergyHue.Emerald,
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(shortLabel) },
                )
            }
            if (availableTargets.size > 1 || availableAbis.size > 1) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(1.dp)
                        .height(22.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
            if (availableTargets.size > 1) {
                CatalogDropdownChip(
                    label = targetFilter?.let { "Device: $it" } ?: "Device: All",
                    selected = targetFilter != null,
                    options = listOf<String?>(null) + availableTargets,
                    optionLabel = { it ?: "All devices" },
                    onSelect = onTargetFilter,
                )
            }
            if (availableAbis.size > 1) {
                val autoLabel = if (showAllAbis) "All" else "Host"
                CatalogDropdownChip(
                    label = abiFilter?.let { "ABI: $it" } ?: "ABI: $autoLabel",
                    selected = abiFilter != null,
                    options = listOf<String?>(null) + availableAbis,
                    optionLabel = { it ?: "Auto ($autoLabel)" },
                    onSelect = onAbiFilter,
                )
            }
            if (hasActiveFilters) {
                EnergyGhostButton(onClick = onReset) {
                    Text("Reset")
                }
            }
        }
    }
}

@Composable
private fun CatalogSortButton(sortBy: CatalogSort, onSortBy: (CatalogSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        EnergySecondaryButton(onClick = { expanded = true }, hue = EnergyHue.Emerald) {
            Icon(Icons.Filled.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(sortBy.label)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            CatalogSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        expanded = false
                        onSortBy(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun <T> CatalogDropdownChip(
    label: String,
    selected: Boolean,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        EnergyChip(
            selected = selected,
            onClick = { expanded = true },
            hue = EnergyHue.Emerald,
            label = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label)
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            },
        )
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
