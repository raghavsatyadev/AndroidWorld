package io.github.raghavsatyadev.androidworld.desktop.ui.apps

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsIntent
import io.github.raghavsatyadev.androidworld.core.application.appdetails.DATABASE_PAGE_SIZE
import io.github.raghavsatyadev.androidworld.core.application.appdetails.DatabaseEditorState
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SqlResult
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SqlRows
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SqlValue
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyCheckbox
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField

private val CELL_WIDTH = 180.dp

private data class CellEdit(
  val rowIndex: Int,
  val column: String,
  val value: String,
  val isNull: Boolean,
)

/** One app database, copied locally: browse tables, edit cells, run SQL, push back on Save. */
@Composable
fun DatabaseEditor(
  db: DatabaseEditorState,
  deviceDisconnected: Boolean = false,
  onIntent: (AppDetailsIntent) -> Unit,
) {
  var edit by remember(db.fileName) { mutableStateOf<CellEdit?>(null) }
  Column(Modifier.fillMaxSize()) {
    EditorBar(
      title = db.fileName,
      dirty = db.dirty,
      saving = db.saving,
      canSave = !deviceDisconnected,
      subtitleOverride = if (deviceDisconnected) "Device disconnected — reconnect to save" else null,
      onSave = { onIntent(AppDetailsIntent.SaveDatabase) },
      onRevert = { onIntent(AppDetailsIntent.RevertDatabase) },
    )
    if (db.loading && db.tables.isEmpty()) {
      EmptyState("Copying ${db.fileName} from the device…", loading = true)
      return@Column
    }
    val dbError = db.error
    if (!db.loading && db.tables.isEmpty() && dbError != null) {
      Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(dbError, color = MaterialTheme.colorScheme.error)
        EnergyGhostButton(onClick = { onIntent(AppDetailsIntent.OpenDatabase(db.fileName)) }) {
          Text("Retry")
        }
      }
      return@Column
    }
    AnimatedVisibility(db.error != null, enter = reveal(), exit = conceal()) {
      Text(
        db.error.orEmpty(),
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = 16.dp),
      )
    }
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(db.tables, key = { it }) { table ->
        EnergyChip(
          selected = table == db.table,
          onClick = { onIntent(AppDetailsIntent.ShowTable(table)) },
          hue = EnergyHue.Cobalt,
          label = { Text(table) },
        )
      }
    }
    SqlBox(db.queryResult, onIntent)
    val page = db.page
    Box(Modifier.weight(1f).fillMaxWidth()) {
      when {
        db.table == null -> EmptyState("Pick a table to see its rows")
        page == null -> EmptyState("Reading ${db.table}…", loading = true)
        else ->
          Grid(page, editable = page.rowIds != null, modifier = Modifier.fillMaxSize()) {
            rowIndex,
            column,
            value ->
            edit =
              CellEdit(
                rowIndex,
                column,
                if (value is SqlValue.Null) "" else value.display,
                value is SqlValue.Null,
              )
          }
      }
    }
    page?.let { Pager(it, db.offset, onIntent) }
  }
  edit?.let { current ->
    CellDialog(current, onDismiss = { edit = null }) { done ->
      onIntent(
        AppDetailsIntent.EditCell(done.rowIndex, done.column, if (done.isNull) null else done.value)
      )
      edit = null
    }
  }
}

@Composable
private fun SqlBox(result: SqlResult?, onIntent: (AppDetailsIntent) -> Unit) {
  var sql by rememberSaveable { mutableStateOf("") }
  Column(
    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      EnergyTextField(
        value = sql,
        onValueChange = { sql = it },
        placeholder = "SQL",
        singleLine = false,
        maxLines = 4,
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        hue = EnergyHue.Cobalt,
        modifier = Modifier.weight(1f),
      )
      EnergySecondaryButton(
        onClick = { onIntent(AppDetailsIntent.RunSql(sql)) },
        enabled = sql.isNotBlank(),
        hue = EnergyHue.Cobalt,
      ) {
        Text("Run")
      }
    }
    AnimatedVisibility(result != null, enter = reveal(), exit = conceal()) {
      when (result) {
        is SqlResult.Failed -> Text(result.message, color = MaterialTheme.colorScheme.error)
        is SqlResult.Updated ->
          Text(
            "${result.count} ${if (result.count == 1) "row" else "rows"} changed",
            color = MaterialTheme.colorScheme.primary,
          )
        is SqlResult.Rows ->
          Box(Modifier.heightIn(max = 240.dp)) { Grid(result.rows, editable = false) { _, _, _ -> } }
        null -> Unit
      }
    }
  }
}

@Composable
private fun Grid(
  rows: SqlRows,
  editable: Boolean,
  modifier: Modifier = Modifier,
  onCell: (Int, String, SqlValue) -> Unit,
) {
  val scroll: ScrollState = rememberScrollState()
  val list = rememberLazyListState()
  Box(modifier) {
    Column(Modifier.padding(end = 14.dp, bottom = 12.dp).horizontalScroll(scroll)) {
      Row(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        rows.columns.forEach { Cell(it, bold = true) }
      }
      EnergyDivider(Modifier.width(CELL_WIDTH * rows.columns.size))
      LazyColumn(state = list) {
        itemsIndexed(rows.rows) { index, row ->
          Row {
            row.forEachIndexed { c, value ->
              val column = rows.columns[c]
              Cell(
                value.display,
                muted = value is SqlValue.Null || value is SqlValue.Blob,
                modifier =
                  if (editable && value !is SqlValue.Blob) {
                    Modifier.clickable(role = Role.Button, onClickLabel = "Edit $column") {
                      onCell(index, column, value)
                    }
                  } else Modifier,
              )
            }
          }
          EnergyDivider(Modifier.width(CELL_WIDTH * rows.columns.size))
        }
      }
    }
    Box(Modifier.matchParentSize()) {
      VerticalScrollbar(
        adapter = rememberScrollbarAdapter(list),
        modifier =
          Modifier.align(Alignment.CenterEnd)
            .fillMaxHeight()
            .padding(end = 2.dp, top = 4.dp, bottom = 14.dp),
      )
      HorizontalScrollbar(
        adapter = rememberScrollbarAdapter(scroll),
        modifier =
          Modifier.align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(start = 4.dp, end = 14.dp, bottom = 2.dp),
      )
    }
  }
}

@Composable
private fun Cell(
  text: String,
  bold: Boolean = false,
  muted: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Text(
    text,
    modifier = modifier.width(CELL_WIDTH).padding(horizontal = 12.dp, vertical = 8.dp),
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    fontFamily = if (bold) null else FontFamily.Monospace,
    fontWeight = if (bold) FontWeight.SemiBold else null,
    style = MaterialTheme.typography.bodyMedium,
    color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
  )
}

@Composable
private fun Pager(page: SqlRows, offset: Long, onIntent: (AppDetailsIntent) -> Unit) {
  val end = offset + page.rows.size
  val total = page.totalRows
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      if (page.rows.isEmpty()) "No rows"
      else "Rows ${offset + 1}–$end" + (total?.let { " of $it" } ?: ""),
      style = MaterialTheme.typography.labelLarge,
      modifier = Modifier.weight(1f),
    )
    IconTooltip("Previous page") {
      EnergyIconButton(
        onClick = { onIntent(AppDetailsIntent.ShowPage((offset - DATABASE_PAGE_SIZE).coerceAtLeast(0))) },
        enabled = offset > 0,
        hue = EnergyHue.Cobalt,
      ) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous page")
      }
    }
    IconTooltip("Next page") {
      EnergyIconButton(
        onClick = { onIntent(AppDetailsIntent.ShowPage(offset + DATABASE_PAGE_SIZE)) },
        enabled = if (total != null) end < total else page.rows.size == DATABASE_PAGE_SIZE,
        hue = EnergyHue.Cobalt,
      ) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next page")
      }
    }
  }
}

@Composable
private fun CellDialog(initial: CellEdit, onDismiss: () -> Unit, onDone: (CellEdit) -> Unit) {
  var edit by remember(initial) { mutableStateOf(initial) }
  EnergyDialog(
    onDismissRequest = onDismiss,
    hue = EnergyHue.Cobalt,
    title = { Text("Edit ${initial.column}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EnergyTextField(
          value = edit.value,
          onValueChange = { edit = edit.copy(value = it, isNull = false) },
          placeholder = "Value",
          enabled = !edit.isNull,
          hue = EnergyHue.Cobalt,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          Modifier.clip(MaterialTheme.shapes.small)
            .toggleable(
              value = edit.isNull,
              role = Role.Checkbox,
              onValueChange = { edit = edit.copy(isNull = it) },
            )
            .heightIn(min = 44.dp)
            .padding(horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          EnergyCheckbox(
            checked = edit.isNull,
            onCheckedChange = { edit = edit.copy(isNull = it) },
            hue = EnergyHue.Cobalt,
          )
          Text("NULL")
        }
      }
    },
    confirmButton = {
      EnergyButton(onClick = { onDone(edit) }, hue = EnergyHue.Cobalt) { Text("Apply") }
    },
    dismissButton = { EnergyGhostButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
