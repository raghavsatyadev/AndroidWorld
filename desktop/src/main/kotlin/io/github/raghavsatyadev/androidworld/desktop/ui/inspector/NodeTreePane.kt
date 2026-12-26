package io.github.raghavsatyadev.androidworld.desktop.ui.inspector

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollbarAdapter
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
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.layout.LayoutInspectorState
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.motion.animationsEnabled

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
    // The list holds the keyboard focus, so a row that scrolls away or collapses can't drop it.
    val treeFocus = remember { FocusRequester() }
    val motionOn = animationsEnabled()

    LaunchedEffect(state.selectedNodeId) {
        val selectedId = state.selectedNodeId ?: return@LaunchedEffect
        val index = state.rows.indexOfFirst { it.node.id == selectedId }
        if (index >= 0) {
            val layoutInfo = listState.layoutInfo
            val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
            val fullyVisible = visibleItem != null &&
                visibleItem.offset >= layoutInfo.viewportStartOffset &&
                visibleItem.offset + visibleItem.size <= layoutInfo.viewportEndOffset
            if (!fullyVisible) {
                if (motionOn) listState.animateScrollToItem(index) else listState.scrollToItem(index)
            }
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
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconTooltip("Expand all") {
                IconButton(onClick = onExpandAll) {
                    Icon(Icons.Filled.UnfoldMore, contentDescription = "Expand all")
                }
            }
            IconTooltip("Collapse all") {
                IconButton(onClick = onCollapseAll) {
                    Icon(Icons.Filled.UnfoldLess, contentDescription = "Collapse all")
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Deep trees would push names off the pane at a fixed step; shrink the step so the
            // deepest row's indent never takes more than half the width.
            val deepest = state.rows.maxOfOrNull { it.depth } ?: 0
            val indentStep = if (deepest == 0) 14.dp else minOf(14.dp, maxWidth * 0.5f / deepest)
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown || state.rows.isEmpty()) return@onPreviewKeyEvent false
                            val currentIndex = state.rows.indexOfFirst { it.node.id == state.selectedNodeId }
                            when (event.key) {
                                Key.DirectionDown -> {
                                    val next = if (currentIndex < 0) 0 else (currentIndex + 1).coerceAtMost(state.rows.lastIndex)
                                    onSelect(state.rows[next].node.id)
                                    true
                                }
                                Key.DirectionUp -> {
                                    val prev = if (currentIndex < 0) state.rows.lastIndex else (currentIndex - 1).coerceAtLeast(0)
                                    onSelect(state.rows[prev].node.id)
                                    true
                                }
                                Key.DirectionRight -> {
                                    if (currentIndex < 0) return@onPreviewKeyEvent false
                                    val current = state.rows[currentIndex]
                                    when {
                                        current.hasChildren && !current.expanded -> {
                                            onToggle(current.node.id)
                                            true
                                        }
                                        current.hasChildren && current.expanded && currentIndex + 1 < state.rows.size -> {
                                            onSelect(state.rows[currentIndex + 1].node.id)
                                            true
                                        }
                                        else -> false
                                    }
                                }
                                Key.DirectionLeft -> {
                                    if (currentIndex < 0) return@onPreviewKeyEvent false
                                    val current = state.rows[currentIndex]
                                    when {
                                        current.hasChildren && current.expanded -> {
                                            onToggle(current.node.id)
                                            true
                                        }
                                        current.depth > 0 -> {
                                            val parent = (currentIndex - 1 downTo 0)
                                                .firstOrNull { state.rows[it].depth == current.depth - 1 }
                                            if (parent != null) {
                                                onSelect(state.rows[parent].node.id)
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        else -> false
                                    }
                                }
                                else -> false
                            }
                        }
                        .focusRequester(treeFocus)
                        .focusable(),
                    contentPadding = PaddingValues(start = 6.dp, top = 4.dp, end = 14.dp, bottom = 4.dp),
                ) {
                items(state.rows, key = { it.node.id }) { row ->
                    val selected = row.node.id == state.selectedNodeId
                    val hasFinding = row.node.id in findingNodeIds
                    val rowBg = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent

                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .let { mod -> if (selected) mod.background(rowBg) else mod }
                            .focusProperties { canFocus = false }
                            .selectable(selected = selected, role = Role.Tab) {
                                treeFocus.requestFocus()
                                onSelect(row.node.id)
                            }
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
                                    .focusProperties { canFocus = false }
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel = if (row.expanded) "Collapse" else "Expand",
                                    ) {
                                        treeFocus.requestFocus()
                                        onToggle(row.node.id)
                                    },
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

                        Box(
                            modifier = Modifier.width(14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (hasFinding) {
                                Box(
                                    modifier = Modifier.size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error),
                                )
                            }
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
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(listState),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp, top = 4.dp, bottom = 4.dp),
                )
            }
        }
    }
}
