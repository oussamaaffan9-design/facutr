package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.model.ColumnType
import com.example.data.model.CustomTable
import com.example.data.model.FormulaEngine
import com.example.data.model.TableColumn
import com.example.data.model.TableRow
import com.example.export.InvoiceFormatters
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CairoFamily
import com.example.ui.theme.MoroccanNavy
import java.util.UUID

private val tableColorPalette = listOf("#0F2544", "#1E3A5F", "#1B6B5A", "#6B2D3E", "#2E3744", "#7A3E1D")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TableEditorScreen(
    table: CustomTable,
    uiLanguage: AppLanguage,
    saveLabel: String?,
    onBack: () -> Unit,
    onUpdate: ((CustomTable) -> CustomTable) -> Unit,
    onSaveNow: () -> Unit,
    onOpenExport: () -> Unit
) {
    val s = AppStrings.ui(uiLanguage)
    val isTableRtl = table.language == AppLanguage.AR
    val primaryColor = Color(InvoiceFormatters.parseColorSafe(table.primaryColorHex, 0xFF0F2544.toInt()))
    val accentColor = Color(InvoiceFormatters.parseColorSafe(table.accentColorHex, 0xFFB8863B.toInt()))

    var editingCell by remember { mutableStateOf<Pair<Int, Int>?>(null) } // (rowIdx, colIdx)
    var editingColumnIdx by remember { mutableStateOf<Int?>(null) }
    var showAddColumn by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }

    // Column Edit Sheet
    editingColumnIdx?.let { colIdx ->
        val col = table.columns.getOrNull(colIdx)
        if (col != null) {
            ColumnEditorSheet(
                title = "${FormulaEngine.columnLetter(colIdx)} · ${col.name}",
                initialColumn = col,
                allColumns = table.columns,
                selfIndex = colIdx,
                uiLanguage = uiLanguage,
                canDelete = table.columns.size > 1,
                canMoveLeft = colIdx > 0,
                canMoveRight = colIdx < table.columns.lastIndex,
                onDismiss = { editingColumnIdx = null },
                onSave = { updated ->
                    val next = table.columns.toMutableList()
                    next[colIdx] = updated
                    onUpdate { it.copy(columns = next) }
                    editingColumnIdx = null
                },
                onMove = { delta ->
                    val target = colIdx + delta
                    if (target in table.columns.indices) {
                        val next = table.columns.toMutableList()
                        val tmp = next[colIdx]
                        next[colIdx] = next[target]
                        next[target] = tmp
                        onUpdate { it.copy(columns = next) }
                        editingColumnIdx = target
                    }
                },
                onDelete = {
                    onUpdate { t ->
                        t.copy(
                            columns = t.columns.filterNot { it.id == col.id },
                            rows = t.rows.map { r -> r.copy(cells = r.cells - col.id) }
                        )
                    }
                    editingColumnIdx = null
                }
            )
        }
    }

    // Add New Column Sheet
    if (showAddColumn) {
        val nextIdx = table.columns.size
        ColumnEditorSheet(
            title = "${s.addColumn} ${FormulaEngine.columnLetter(nextIdx)}",
            initialColumn = TableColumn(name = "", type = ColumnType.TEXT),
            allColumns = table.columns + TableColumn(name = "New"),
            selfIndex = nextIdx,
            uiLanguage = uiLanguage,
            canDelete = false,
            canMoveLeft = false,
            canMoveRight = false,
            onDismiss = { showAddColumn = false },
            onSave = { created ->
                val safeName = created.name.trim().ifBlank { FormulaEngine.columnLetter(nextIdx) }
                onUpdate { it.copy(columns = it.columns + created.copy(name = safeName)) }
                showAddColumn = false
            },
            onMove = {},
            onDelete = {}
        )
    }

    // Table Options Sheet
    if (showOptionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showOptionsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(s.tableOptions, style = MaterialTheme.typography.titleLarge, color = MoroccanNavy)

                OutlinedTextField(
                    value = table.currencySymbol,
                    onValueChange = { c -> onUpdate { it.copy(currencySymbol = c) } },
                    label = { Text(s.currencyLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(s.invoiceDirection, style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = table.language == AppLanguage.FR,
                        onClick = { onUpdate { it.copy(language = AppLanguage.FR) } },
                        label = { Text("Français (LTR)") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MoroccanNavy, selectedLabelColor = Color.White),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = table.language == AppLanguage.AR,
                        onClick = { onUpdate { it.copy(language = AppLanguage.AR) } },
                        label = { Text("العربية (RTL)") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MoroccanNavy, selectedLabelColor = Color.White),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(s.tableColorLabel, style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(tableColorPalette) { hex ->
                        val c = Color(InvoiceFormatters.parseColorSafe(hex, 0xFF0F2544.toInt()))
                        val selected = hex.equals(table.primaryColorHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (selected) 2.5.dp else 1.dp, if (selected) BrassGold else Color.LightGray, CircleShape)
                                .clickable { onUpdate { it.copy(primaryColorHex = hex) } },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.showRowNumbers, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = table.showRowNumbers,
                        onCheckedChange = { checked -> onUpdate { it.copy(showRowNumbers = checked) } }
                    )
                }
            }
        }
    }

    // Cell Edit Dialog (fast Excel-like navigation across cells)
    editingCell?.let { (rowIdx, colIdx) ->
        val row = table.rows.getOrNull(rowIdx)
        val col = table.columns.getOrNull(colIdx)
        if (row != null && col != null) {
            if (col.type == ColumnType.FORMULA) {
                editingCell = null
                editingColumnIdx = colIdx
            } else {
                CellEditDialog(
                    cellAddress = "${FormulaEngine.columnLetter(colIdx)}${rowIdx + 1}",
                    column = col,
                    initialValue = row.cells[col.id].orEmpty(),
                    uiLanguage = uiLanguage,
                    canDeleteRow = table.rows.size > 1,
                    onDismiss = { editingCell = null },
                    onSave = { newVal ->
                        onUpdate { t ->
                            val rows = t.rows.toMutableList()
                            val r = rows[rowIdx]
                            rows[rowIdx] = r.copy(cells = r.cells + (col.id to newVal))
                            t.copy(rows = rows)
                        }
                    },
                    onMovePrev = {
                        val (pr, pc) = findPrevEditableCell(table, rowIdx, colIdx)
                        editingCell = pr to pc
                    },
                    onMoveNext = {
                        val (nr, nc) = findNextEditableCell(table, rowIdx, colIdx)
                        editingCell = nr to nc
                    },
                    onDeleteRow = {
                        onUpdate { t -> t.copy(rows = t.rows.filterNot { it.id == row.id }) }
                        editingCell = null
                    }
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = table.title.ifBlank { if (isTableRtl) "جدول" else "Tableau" },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = saveLabel ?: "${table.columns.size} ${s.colsLabel} · ${table.rows.size} ${s.rowsLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { onSaveNow(); onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.cancel)
                    }
                },
                actions = {
                    IconButton(onClick = { showOptionsSheet = true }, modifier = Modifier.testTag("table_options_button")) {
                        Icon(Icons.Outlined.Tune, contentDescription = s.tableOptions, tint = primaryColor)
                    }
                    Button(
                        onClick = { onSaveNow(); onOpenExport() },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                        modifier = Modifier.padding(end = 8.dp).testTag("table_export_button")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("PDF / PNG", style = MaterialTheme.typography.labelMedium)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Invoice-like White Sheet Card containing Title + Subtitle + Excel Table
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides if (isTableRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Signature Moroccan navy + brass gold top bars
                        Box(modifier = Modifier.fillMaxWidth().height(5.dp).background(primaryColor))
                        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(accentColor))

                        // Editable Title & Optional Header Note
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            BasicTextField(
                                value = table.title,
                                onValueChange = { txt -> onUpdate { it.copy(title = txt) } },
                                textStyle = TextStyle(
                                    fontFamily = CairoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = primaryColor
                                ),
                                cursorBrush = SolidColor(primaryColor),
                                decorationBox = { inner ->
                                    Box {
                                        if (table.title.isEmpty()) {
                                            Text(s.tableTitleHint, fontSize = 18.sp, color = Color(0xFF9AA5B4))
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("table_title_field")
                            )
                            BasicTextField(
                                value = table.subtitle,
                                onValueChange = { txt -> onUpdate { it.copy(subtitle = txt) } },
                                textStyle = TextStyle(
                                    fontFamily = CairoFamily,
                                    fontSize = 13.sp,
                                    color = Color(0xFF556275)
                                ),
                                cursorBrush = SolidColor(primaryColor),
                                decorationBox = { inner ->
                                    Box {
                                        if (table.subtitle.isEmpty()) {
                                            Text(s.headerNoteHint, fontSize = 12.5.sp, color = Color(0xFF9AA5B4))
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Scrollable Excel-like Grid
                        val colWidth = 118.dp
                        val indexColWidth = 38.dp
                        val borderColor = Color(0xFFD2DBE6)
                        val stripeColor = Color(0xFFF6F8FC)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Column {
                                // Column Letters Row (A, B, C...)
                                Row(modifier = Modifier.background(Color(0xFFEDF1F7))) {
                                    if (table.showRowNumbers) {
                                        Box(
                                            modifier = Modifier
                                                .width(indexColWidth)
                                                .height(22.dp)
                                                .border(0.5.dp, borderColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("", fontSize = 10.sp)
                                        }
                                    }
                                    table.columns.forEachIndexed { idx, col ->
                                        Box(
                                            modifier = Modifier
                                                .width(colWidth)
                                                .height(22.dp)
                                                .border(0.5.dp, borderColor)
                                                .clickable { editingColumnIdx = idx },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = FormulaEngine.columnLetter(idx),
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF5A687D)
                                                )
                                                if (col.type == ColumnType.FORMULA) {
                                                    Icon(
                                                        Icons.Outlined.Functions,
                                                        contentDescription = null,
                                                        tint = accentColor,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Navy Header Row (Tap any column to edit!)
                                Row(modifier = Modifier.background(primaryColor)) {
                                    if (table.showRowNumbers) {
                                        Box(
                                            modifier = Modifier
                                                .width(indexColWidth)
                                                .height(48.dp)
                                                .border(0.5.dp, Color.White.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("#", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                    table.columns.forEachIndexed { idx, col ->
                                        Box(
                                            modifier = Modifier
                                                .width(colWidth)
                                                .height(48.dp)
                                                .border(0.5.dp, Color.White.copy(alpha = 0.2f))
                                                .clickable { editingColumnIdx = idx }
                                                .padding(horizontal = 8.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = col.name.ifBlank { FormulaEngine.columnLetter(idx) },
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.5.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Data Rows
                                table.rows.forEachIndexed { rIdx, row ->
                                    Row(
                                        modifier = Modifier.background(if (rIdx % 2 == 1) stripeColor else Color.White)
                                    ) {
                                        if (table.showRowNumbers) {
                                            Box(
                                                modifier = Modifier
                                                    .width(indexColWidth)
                                                    .height(48.dp)
                                                    .border(0.5.dp, borderColor),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${rIdx + 1}",
                                                    fontSize = 11.5.sp,
                                                    color = Color(0xFF64748B),
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                        table.columns.forEachIndexed { cIdx, col ->
                                            val isFormula = col.type == ColumnType.FORMULA
                                            val isNumeric = col.type == ColumnType.NUMBER || col.type == ColumnType.CURRENCY || isFormula
                                            val display = FormulaEngine.displayCellValue(table, row, cIdx)
                                            Box(
                                                modifier = Modifier
                                                    .width(colWidth)
                                                    .height(48.dp)
                                                    .background(if (isFormula) primaryColor.copy(alpha = 0.04f) else Color.Transparent)
                                                    .border(0.5.dp, borderColor)
                                                    .clickable { editingCell = rIdx to cIdx }
                                                    .padding(horizontal = 8.dp),
                                                contentAlignment = if (isNumeric) Alignment.CenterEnd else Alignment.CenterStart
                                            ) {
                                                Text(
                                                    text = display,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (isFormula) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isFormula) primaryColor else Color(0xFF141E2E),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = if (isNumeric) TextAlign.End else TextAlign.Start
                                                )
                                            }
                                        }
                                    }
                                }

                                // Optional Bottom TOTAL Row
                                if (FormulaEngine.hasAnyTotalRow(table)) {
                                    var labelShown = false
                                    Row(
                                        modifier = Modifier
                                            .background(primaryColor.copy(alpha = 0.10f))
                                    ) {
                                        if (table.showRowNumbers) {
                                            Box(
                                                modifier = Modifier
                                                    .width(indexColWidth)
                                                    .height(46.dp)
                                                    .border(0.75.dp, primaryColor.copy(alpha = 0.3f))
                                            )
                                        }
                                        table.columns.forEachIndexed { cIdx, col ->
                                            val isNum = col.type == ColumnType.NUMBER || col.type == ColumnType.CURRENCY || col.type == ColumnType.FORMULA
                                            val txt = when {
                                                col.showTotal -> FormulaEngine.formatColumnTotal(table, cIdx)
                                                !labelShown -> {
                                                    labelShown = true
                                                    s.totalRowLabel
                                                }
                                                else -> ""
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .width(colWidth)
                                                    .height(46.dp)
                                                    .border(0.75.dp, primaryColor.copy(alpha = 0.3f))
                                                    .padding(horizontal = 8.dp),
                                                contentAlignment = if (col.showTotal && isNum) Alignment.CenterEnd else Alignment.CenterStart
                                            ) {
                                                Text(
                                                    text = txt,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = primaryColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Quick Mobile Actions: + Row / + Column
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onUpdate { it.copy(rows = it.rows + TableRow(id = UUID.randomUUID().toString())) }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("add_row_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.addRow)
                            }
                            OutlinedButton(
                                onClick = { showAddColumn = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, primaryColor),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("add_column_button")
                            ) {
                                Icon(Icons.Rounded.ViewColumn, contentDescription = null, modifier = Modifier.size(18.dp), tint = primaryColor)
                                Spacer(Modifier.width(6.dp))
                                Text(s.addColumn, color = primaryColor)
                            }
                        }
                    }
                }
            }

            // Free-text Notes Pad below the table
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.tableNotesTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                    OutlinedTextField(
                        value = table.notes,
                        onValueChange = { txt -> onUpdate { it.copy(notes = txt) } },
                        placeholder = { Text(s.tableNotesHint) },
                        minLines = 3,
                        maxLines = 8,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("table_notes_field")
                    )
                }
            }

            Spacer(Modifier.height(36.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CellEditDialog(
    cellAddress: String,
    column: TableColumn,
    initialValue: String,
    uiLanguage: AppLanguage,
    canDeleteRow: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onMovePrev: () -> Unit,
    onMoveNext: () -> Unit,
    onDeleteRow: () -> Unit
) {
    val s = AppStrings.ui(uiLanguage)
    var value by remember(cellAddress, initialValue) { mutableStateOf(initialValue) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val formatted = InvoiceFormatters.formatDate(ms)
                        value = formatted
                        onSave(formatted)
                    }
                    showDatePicker = false
                }) { Text(s.confirm) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(s.cancel) } }
        ) { DatePicker(state = state) }
    }

    AlertDialog(
        onDismissRequest = { onSave(value); onDismiss() },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${column.name} ($cellAddress)", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (canDeleteRow) {
                    IconButton(onClick = onDeleteRow) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = s.deleteRow, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it; onSave(it) },
                    label = { Text(AppStrings.columnTypeLabel(column.type, uiLanguage)) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (column.type == ColumnType.NUMBER || column.type == ColumnType.CURRENCY) {
                            KeyboardType.Decimal
                        } else KeyboardType.Text
                    ),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("cell_edit_input")
                )
                if (column.type == ColumnType.DATE) {
                    OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (uiLanguage == AppLanguage.AR) "اختيار تاريخ" else "Choisir une date")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSave(value); onMovePrev() },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.previous)
                    }
                    OutlinedButton(
                        onClick = { onSave(value); onMoveNext() },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(s.next)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(value); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = MoroccanNavy)
            ) { Text(s.save) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnEditorSheet(
    title: String,
    initialColumn: TableColumn,
    allColumns: List<TableColumn>,
    selfIndex: Int,
    uiLanguage: AppLanguage,
    canDelete: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onDismiss: () -> Unit,
    onSave: (TableColumn) -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit
) {
    val s = AppStrings.ui(uiLanguage)
    var name by remember { mutableStateOf(initialColumn.name) }
    var type by remember { mutableStateOf(initialColumn.type) }
    var formula by remember { mutableStateOf(initialColumn.formula) }
    var showTotal by remember { mutableStateOf(initialColumn.showTotal) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(s.deleteColumn) },
            text = { Text(s.deleteColumnConfirm) },
            confirmButton = {
                Button(
                    onClick = { confirmDelete = false; onDelete() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.delete) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(s.cancel) } }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MoroccanNavy)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(s.columnName) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("column_name_input")
            )

            Text(s.columnType, style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ColumnType.entries) { ct ->
                    FilterChip(
                        selected = type == ct,
                        onClick = {
                            type = ct
                            if (ct == ColumnType.CURRENCY || ct == ColumnType.FORMULA) showTotal = true
                        },
                        label = { Text(AppStrings.columnTypeLabel(ct, uiLanguage)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MoroccanNavy, selectedLabelColor = Color.White)
                    )
                }
            }

            // Optional Formula Builder
            if (type == ColumnType.FORMULA) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val otherLetters = allColumns.indices
                        .filter { it != selfIndex }
                        .map { FormulaEngine.columnLetter(it) }

                    OutlinedTextField(
                        value = formula,
                        onValueChange = { formula = it },
                        label = { Text(s.formulaLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("column_formula_input")
                    )
                    Text(s.formulaHelp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    if (otherLetters.size >= 2) {
                        val a = otherLetters[otherLetters.size - 2]
                        val b = otherLetters[otherLetters.size - 1]
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { formula = "$a*$b" }, modifier = Modifier.weight(1f)) { Text("$a × $b", maxLines = 1) }
                            OutlinedButton(onClick = { formula = "$a+$b" }, modifier = Modifier.weight(1f)) { Text("$a + $b", maxLines = 1) }
                            OutlinedButton(onClick = { formula = "$a-$b" }, modifier = Modifier.weight(1f)) { Text("$a − $b", maxLines = 1) }
                        }
                    }

                    // Tappable column reference chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(otherLetters) { letter ->
                            FilterChip(
                                selected = false,
                                onClick = { formula += letter },
                                label = { Text(letter) }
                            )
                        }
                        items(listOf("*", "+", "-", "/")) { op ->
                            FilterChip(
                                selected = false,
                                onClick = { formula += op },
                                label = { Text(op) }
                            )
                        }
                    }
                }
            }

            if (type == ColumnType.NUMBER || type == ColumnType.CURRENCY || type == ColumnType.FORMULA) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.showColumnTotal, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = showTotal, onCheckedChange = { showTotal = it })
                }
            }

            if (canMoveLeft || canMoveRight) {
                HorizontalDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(enabled = canMoveLeft, onClick = { onMove(-1) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.moveLeft)
                    }
                    OutlinedButton(enabled = canMoveRight, onClick = { onMove(1) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(s.moveRight)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (canDelete) {
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = s.deleteColumn, modifier = Modifier.size(18.dp))
                    }
                }
                Button(
                    onClick = {
                        onSave(initialColumn.copy(name = name, type = type, formula = formula, showTotal = showTotal))
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MoroccanNavy),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_column_button")
                ) {
                    Text(s.save)
                }
            }
        }
    }
}

private fun findNextEditableCell(table: CustomTable, r: Int, c: Int): Pair<Int, Int> {
    var nr = r
    var nc = c + 1
    repeat(table.rows.size * table.columns.size + 1) {
        if (nc >= table.columns.size) { nc = 0; nr++ }
        if (nr >= table.rows.size) nr = 0
        if (table.columns.getOrNull(nc)?.type != ColumnType.FORMULA) return nr to nc
        nc++
    }
    return r to c
}

private fun findPrevEditableCell(table: CustomTable, r: Int, c: Int): Pair<Int, Int> {
    var pr = r
    var pc = c - 1
    repeat(table.rows.size * table.columns.size + 1) {
        if (pc < 0) { pc = table.columns.lastIndex; pr-- }
        if (pr < 0) pr = table.rows.lastIndex
        if (table.columns.getOrNull(pc)?.type != ColumnType.FORMULA) return pr to pc
        pc--
    }
    return r to c
}
