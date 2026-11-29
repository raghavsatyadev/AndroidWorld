package io.github.raghavsatyadev.androidworld.desktop.ui.content

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.content.ContentViewerState
import io.github.raghavsatyadev.androidworld.core.domain.content.PimTable
import io.github.raghavsatyadev.androidworld.core.domain.content.PimTableData
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleRows = listOf(
    listOf("Aarav Mehta", "+1 415 555 0142", "aarav.mehta@example.com", "2026-11-28 18:30"),
    listOf("Priya Nair", "+1 650 555 0198", "priya@example.org", "2026-11-27 09:12"),
    listOf("QA Test Bot", "+1 212 555 0105", "qa@androidworld.dev", "2026-11-25 16:45"),
)

private val sampleContentState = ContentViewerState(
    serial = "emulator-5554",
    table = PimTable.Contacts,
    loading = false,
    notice = null,
    data = PimTableData(
        headers = listOf("Name", "Phones", "Emails", "Updated"),
        rows = sampleRows,
    ),
    visible = sampleRows.indices.toList(),
)

@Preview(name = "Content Light", widthDp = 1100, heightDp = 760)
@Composable
fun ContentScreenLightPreview() {
    PreviewSurface(dark = false) {
        ContentScreenContent(
            state = sampleContentState,
            exported = null,
            onIntent = {},
            onExport = {},
        )
    }
}

@Preview(name = "Content Dark", widthDp = 1100, heightDp = 760)
@Composable
fun ContentScreenDarkPreview() {
    PreviewSurface(dark = true) {
        ContentScreenContent(
            state = sampleContentState,
            exported = "Saved C:\\Users\\Raghav\\Downloads\\emulator-5554-contacts.csv",
            onIntent = {},
            onExport = {},
        )
    }
}
