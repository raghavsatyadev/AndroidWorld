package io.github.raghavsatyadev.androidworld.desktop.ui.inspector

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.layout.LayoutInspectorState
import io.github.raghavsatyadev.androidworld.core.domain.layout.AccessibilityIssueKind
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ScrollbarBox
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily

@Composable
fun InspectorSidePanel(
    state: LayoutInspectorState,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.weight(0.56f).fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxSize()) {
                Text(
                    text = "Properties",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
                )
                val selectedNode = state.selectedNode
                if (selectedNode == null) {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Click the screenshot or a tree row.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val propertiesListState = rememberLazyListState()
                    ScrollbarBox(propertiesListState, Modifier.fillMaxSize()) { contentModifier ->
                        SelectionContainer(modifier = contentModifier) {
                            LazyColumn(
                                state = propertiesListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (state.selectedFindings.isNotEmpty()) {
                                    items(state.selectedFindings) { finding ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = finding.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                                items(state.properties) { (key, value) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(108.dp),
                                        )
                                        Text(
                                            text = value,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = AppMonoFontFamily,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val findings = state.capture?.findings.orEmpty()
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.weight(0.44f).fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Accessibility audit",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${findings.size} ${if (findings.size == 1) "issue" else "issues"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (findings.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    )
                }
                if (findings.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No issues found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val findingsListState = rememberLazyListState()
                    ScrollbarBox(findingsListState, Modifier.fillMaxSize()) { contentModifier ->
                        LazyColumn(
                            state = findingsListState,
                            modifier = contentModifier,
                            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(findings) { finding ->
                                val isSelected = finding.node.id == state.selectedNodeId
                                val rowBg =
                                    if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                val primaryInk =
                                    if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                val secondaryInk =
                                    if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant

                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = rowBg,
                                    modifier = Modifier.fillMaxWidth()
                                        .clip(MaterialTheme.shapes.medium)
                                        .let { mod -> if (isSelected) mod else mod.desktopHover(MaterialTheme.shapes.medium) }
                                        .selectable(selected = isSelected, role = Role.Button) { onSelect(finding.node.id) },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                            ) {
                                                Text(
                                                    text = kindLabel(finding.kind),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    maxLines = 1,
                                                )
                                            }
                                            Text(
                                                text = "[${finding.node.id}] ${finding.node.shortClassName.ifEmpty { "View" }}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = AppMonoFontFamily,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = secondaryInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = finding.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = primaryInk,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun kindLabel(kind: AccessibilityIssueKind): String =
    when (kind) {
        AccessibilityIssueKind.NoLabel,
        AccessibilityIssueKind.ImageWithoutDescription -> "Missing description"
        AccessibilityIssueKind.SmallTouchTarget -> "Small target"
        AccessibilityIssueKind.DuplicateLabel -> "Duplicate label"
        AccessibilityIssueKind.NotAccessibilityFriendly -> "Not accessibility friendly"
    }
