package io.github.raghavsatyadev.androidworld.core.domain.layout

/** Compact before/after diff of visible labels on screen, for bounded MCP action replies. */
data class UiTreeDiff(
    val changed: Boolean,
    val appeared: List<String>,
    val gone: List<String>,
) {
    fun formatLine(): String = buildString {
        append("screen_changed=").append(changed)
        if (appeared.isNotEmpty()) append(" | appeared: ").append(appeared.joinToString(", "))
        if (gone.isNotEmpty()) append(" | gone: ").append(gone.joinToString(", "))
    }

    companion object {
        private const val MAX_ITEMS = 12

        /** Deterministic structural signature of visible nodes, used to detect when a screen has settled. */
        fun signature(hierarchy: UiHierarchy): String = buildString {
            hierarchy.root.descendantsAndSelf().forEach { node ->
                if (!node.bounds.isEmpty && (node.text.isNotEmpty() || node.contentDescription.isNotEmpty() || node.resourceId.isNotEmpty() || node.flags.actionable)) {
                    append(node.shortClassName).append('|')
                        .append(node.text).append('|')
                        .append(node.contentDescription).append('|')
                        .append(node.shortResourceId).append('|')
                        .append(node.bounds.left).append(',').append(node.bounds.top).append(',')
                        .append(node.bounds.right).append(',').append(node.bounds.bottom).append('\n')
                }
            }
        }

        /** True when any visible node's text, description, or resource id contains [query] (case-insensitive). */
        fun containsText(hierarchy: UiHierarchy, query: String): Boolean =
            hierarchy.root.descendantsAndSelf().any { node ->
                !node.bounds.isEmpty && (
                    node.text.contains(query, ignoreCase = true) ||
                        node.contentDescription.contains(query, ignoreCase = true) ||
                        node.resourceId.contains(query, ignoreCase = true)
                    )
            }

        /** Computes which visible labels appeared and disappeared between [before] and [after]. */
        fun diff(before: UiHierarchy?, after: UiHierarchy): UiTreeDiff {
            if (before == null) return UiTreeDiff(changed = true, appeared = emptyList(), gone = emptyList())
            val beforeLabels = visibleLabels(before)
            val afterLabels = visibleLabels(after)
            val appeared = (afterLabels - beforeLabels).take(MAX_ITEMS)
            val gone = (beforeLabels - afterLabels).take(MAX_ITEMS)
            val changed = appeared.isNotEmpty() || gone.isNotEmpty() || signature(before) != signature(after)
            return UiTreeDiff(changed = changed, appeared = appeared, gone = gone)
        }

        private fun visibleLabels(hierarchy: UiHierarchy): LinkedHashSet<String> {
            val out = LinkedHashSet<String>()
            hierarchy.root.descendantsAndSelf().forEach { node ->
                if (node.bounds.isEmpty) return@forEach
                val label = when {
                    node.text.isNotBlank() -> "\"${node.text.trim().take(60)}\""
                    node.contentDescription.isNotBlank() -> "\"${node.contentDescription.trim().take(60)}\""
                    node.resourceId.isNotBlank() -> "#${node.shortResourceId}"
                    else -> null
                }
                if (label != null) out += label
            }
            return out
        }
    }
}
