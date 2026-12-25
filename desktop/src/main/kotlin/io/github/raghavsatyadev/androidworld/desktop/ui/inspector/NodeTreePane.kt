package io.github.raghavsatyadev.androidworld.desktop.ui.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.layout.LayoutInspectorState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover

@Composable
fun NodeTreePane(
    state: LayoutInspectorState,
    onSelect: (Int) -> Unit,
    onToggle: (Int) -> Unit,
    onExpandAll: () -> Unit,
    onCollapseAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val findingNodeIds: Set<Int> = remember(state.capture) {
        state.capture?.findings?.map { it.node.id }?.toSet().orEmpty()
    }
    val listState = rememberLazyListState()

    LaunchedEffect(state.selectedNodeId) {
        val selectedId = state.selectedNodeId ?: return@LaunchedEffect
        val index = state.rows.indexOfFirst { it.node.id == selectedId }
        if (index >= 0) {
            listState.animateScrollToItem(index)
        }
    }

    Column(modifier = modifier.fillMaxHeight()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Hierarchy",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onExpandAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) { Text("Expand all", maxLines = 1, softWrap = false) }
            TextButton(
                onClick = onCollapseAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) { Text("Collapse all", maxLines = 1, softWrap = false) }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Deep trees would push names off the pane at a fixed step; shrink the step so the
            // deepest row's indent never takes more than half the width.
            val deepest = state.rows.maxOfOrNull { it.depth } ?: 0
            val indentStep = if (deepest == 0) 14.dp else minOf(14.dp, maxWidth * 0.5f / deepest)
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            ) {
                items(state.rows, key = { it.node.id }) { row ->
                    val selected = row.node.id == state.selectedNodeId
                    val hasFinding = row.node.id in findingNodeIds
                    val rowBg = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent

                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .let { mod -> if (selected) mod.background(rowBg) else mod.desktopHover(MaterialTheme.shapes.small) }
                            .selectable(selected = selected, role = Role.Tab) { onSelect(row.node.id) }
                            .padding(
                                start = indentStep * row.depth,
                                end = 8.dp,
                                top = 2.dp,
                                bottom = 2.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (row.hasChildren) {
                            Box(
                                modifier = Modifier.size(30.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel = if (row.expanded) "Collapse" else "Expand",
                                    ) { onToggle(row.node.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (row.expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight,
                                    contentDescription = if (row.expanded) "Collapse" else "Expand",
                                    modifier = Modifier.size(18.dp),
                                    tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Spacer(Modifier.size(30.dp))
                        }

                        if (hasFinding) {
                            Box(
                                modifier = Modifier.padding(horizontal = 4.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error),
                            )
                        } else {
                            Spacer(Modifier.width(4.dp))
                        }

                        val shortName = row.node.shortClassName.ifEmpty { "View" }
                        val label = row.node.label
                        val primaryInk = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                        val secondaryInk = if (selected) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant
                        val text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = primaryInk)) {
                                append(shortName)
                            }
                            if (label.isNotEmpty() && label != shortName) {
                                append(" ")
                                withStyle(SpanStyle(color = secondaryInk)) {
                                    append(label)
                                }
                            }
                        }

                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
        }
    }
}
