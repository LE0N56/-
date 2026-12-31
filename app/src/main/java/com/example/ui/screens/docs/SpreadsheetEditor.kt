package com.example.ui.screens.docs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SheetData
import com.example.data.model.evaluateSimpleFormula
import com.example.data.model.excelColumnLetter
import com.example.ui.theme.MidadTheme

@Composable
fun SpreadsheetEditor(
    sheets: List<SheetData>,
    onSheetsChanged: (List<SheetData>) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeSheets = sheets.ifEmpty { listOf(SheetData()) }
    var activeSheetIndex by remember { mutableIntStateOf(0) }
    if (activeSheetIndex >= safeSheets.size) activeSheetIndex = 0
    val currentSheet = safeSheets[activeSheetIndex]

    var selectedRow by remember(activeSheetIndex) { mutableIntStateOf(0) }
    var selectedCol by remember(activeSheetIndex) { mutableIntStateOf(0) }
    if (selectedRow >= currentSheet.rows.size) selectedRow = 0
    val colCount = currentSheet.colCount.coerceAtLeast(1)
    if (selectedCol >= colCount) selectedCol = 0

    var showAddSheetDialog by remember { mutableStateOf(false) }
    var newSheetName by remember { mutableStateOf("") }

    val selectedCellRaw = currentSheet.rows.getOrNull(selectedRow)?.getOrNull(selectedCol).orEmpty()
    val selectedCellEvaluated = remember(selectedCellRaw, currentSheet) {
        evaluateSimpleFormula(selectedCellRaw, currentSheet)
    }

    fun updateCell(row: Int, col: Int, value: String) {
        val updatedRows = currentSheet.rows.mapIndexed { ri, r ->
            if (ri != row) r
            else List(maxOf(r.size, col + 1)) { ci ->
                if (ci == col) value else r.getOrNull(ci).orEmpty()
            }
        }
        val nextSheets = safeSheets.mapIndexed { idx, s ->
            if (idx == activeSheetIndex) s.copy(rows = updatedRows) else s
        }
        onSheetsChanged(nextSheets)
    }

    fun addRow() {
        val nextRows = currentSheet.rows + listOf(List(colCount) { "" })
        val nextSheets = safeSheets.mapIndexed { idx, s ->
            if (idx == activeSheetIndex) s.copy(rows = nextRows) else s
        }
        onSheetsChanged(nextSheets)
    }

    fun addColumn() {
        val nextRows = currentSheet.rows.map { it + "" }
        val nextSheets = safeSheets.mapIndexed { idx, s ->
            if (idx == activeSheetIndex) s.copy(rows = nextRows) else s
        }
        onSheetsChanged(nextSheets)
    }

    val horizontalScroll = rememberScrollState()
    val ext = MidadTheme.extendedColors
    val cellWidth = 120.dp
    val rowNumWidth = 44.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Sheet Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(safeSheets) { idx, sheet ->
                FilterChip(
                    selected = idx == activeSheetIndex,
                    onClick = { activeSheetIndex = idx },
                    label = { Text(sheet.name, maxLines = 1) },
                    modifier = Modifier.testTag("sheet_tab_$idx")
                )
            }
            item {
                OutlinedButton(
                    onClick = {
                        newSheetName = "ورقة ${safeSheets.size + 1}"
                        showAddSheetDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_sheet_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.docs_sheet_add), style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Formula & Value Bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ext.accentSage.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Functions,
                                contentDescription = null,
                                tint = ext.accentSage,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${excelColumnLetter(selectedCol)}${selectedRow + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ext.accentSage
                            )
                        }
                    }
                    OutlinedTextField(
                        value = selectedCellRaw,
                        onValueChange = { updateCell(selectedRow, selectedCol, it) },
                        placeholder = { Text("قيمة أو معادلة مثل =SUM(C2:C5)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("formula_bar_input")
                    )
                }
                if (selectedCellRaw.trim().startsWith("=")) {
                    Text(
                        text = "النتيجة المحسوبة: $selectedCellEvaluated",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.accentSage
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Add Row / Column actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = ::addRow,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("add_row_button")
            ) {
                Icon(Icons.Outlined.TableRows, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.docs_row_add), style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = ::addColumn,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("add_col_button")
            ) {
                Icon(Icons.Outlined.ViewColumn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.docs_col_add), style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Scrollable Grid
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
                .horizontalScroll(horizontalScroll),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // Column Letter Headers
            stickyHeader {
                Row(
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Box(
                        modifier = Modifier
                            .width(rowNumWidth)
                            .height(38.dp)
                            .border(0.5.dp, ext.cardBorder),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "#",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    repeat(colCount) { ci ->
                        val isColSelected = ci == selectedCol
                        Box(
                            modifier = Modifier
                                .width(cellWidth)
                                .height(38.dp)
                                .background(
                                    if (isColSelected) ext.accentSage.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceContainer
                                )
                                .border(0.5.dp, ext.cardBorder),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = excelColumnLetter(ci),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isColSelected) ext.accentSage
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            itemsIndexed(currentSheet.rows) { ri, row ->
                val isHeaderRow = ri == 0
                Row {
                    Box(
                        modifier = Modifier
                            .width(rowNumWidth)
                            .height(48.dp)
                            .background(
                                if (ri == selectedRow) ext.accentSage.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .border(0.5.dp, ext.cardBorder),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${ri + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (ri == selectedRow) ext.accentSage
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    repeat(colCount) { ci ->
                        val raw = row.getOrNull(ci).orEmpty()
                        val display = remember(raw, currentSheet) {
                            evaluateSimpleFormula(raw, currentSheet)
                        }
                        val isSelected = ri == selectedRow && ci == selectedCol
                        Box(
                            modifier = Modifier
                                .width(cellWidth)
                                .height(48.dp)
                                .background(
                                    when {
                                        isSelected -> ext.accentSage.copy(alpha = 0.14f)
                                        isHeaderRow -> MaterialTheme.colorScheme.surfaceContainerLow
                                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                    }
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.5.dp,
                                    color = if (isSelected) ext.accentSage else ext.cardBorder
                                )
                                .clickable {
                                    selectedRow = ri
                                    selectedCol = ci
                                }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = display,
                                style = if (isHeaderRow) {
                                    MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                },
                                color = if (raw.trim().startsWith("=")) ext.accentSage
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddSheetDialog) {
        AlertDialog(
            onDismissRequest = { showAddSheetDialog = false },
            title = { Text(stringResource(R.string.docs_sheet_add)) },
            text = {
                OutlinedTextField(
                    value = newSheetName,
                    onValueChange = { if (it.length <= 31) newSheetName = it },
                    singleLine = true,
                    label = { Text("اسم الورقة") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newSheetName.trim().ifBlank { "ورقة ${safeSheets.size + 1}" }
                        val newSheet = SheetData(
                            name = trimmed,
                            rows = List(6) { List(4) { "" } }
                        )
                        onSheetsChanged(safeSheets + newSheet)
                        activeSheetIndex = safeSheets.size
                        showAddSheetDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSheetDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
