package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.CustomTable
import com.example.data.model.FormulaEngine
import com.example.data.model.TablePresetKind
import com.example.export.InvoiceFormatters
import com.example.ui.components.EightPointStar
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.BrassGoldLight
import com.example.ui.theme.MoroccanNavy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    tables: List<CustomTable>,
    totalCount: Int,
    searchQuery: String,
    uiLanguage: AppLanguage,
    showNewTableSheet: Boolean,
    onDismissNewTableSheet: () -> Unit,
    onRequestNewTable: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit,
    onSearchChange: (String) -> Unit,
    onCreateFromPreset: (TablePresetKind, String?) -> Unit,
    onOpenTable: (CustomTable) -> Unit,
    onExportTable: (CustomTable) -> Unit,
    onDuplicateTable: (CustomTable) -> Unit,
    onDeleteTable: (CustomTable) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = AppStrings.ui(uiLanguage)
    var tableToDelete by remember { mutableStateOf<CustomTable?>(null) }

    tableToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { tableToDelete = null },
            title = { Text(s.deleteTableTitle) },
            text = { Text("${target.title} — ${s.deleteTableConfirm}") },
            confirmButton = {
                Button(
                    onClick = { onDeleteTable(target); tableToDelete = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.delete) }
            },
            dismissButton = { TextButton(onClick = { tableToDelete = null }) { Text(s.cancel) } }
        )
    }

    if (showNewTableSheet) {
        var customName by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = onDismissNewTableSheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(s.pickStarterTitle, style = MaterialTheme.typography.titleLarge, color = MoroccanNavy)
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text(s.tableTitleHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("new_table_name_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TablePresetKind.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { preset ->
                                Surface(
                                    onClick = {
                                        onCreateFromPreset(preset, customName.takeIf { it.isNotBlank() })
                                        onDismissNewTableSheet()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (preset == TablePresetKind.INVOICE_FR || preset == TablePresetKind.INVOICE_AR)
                                        MoroccanNavy else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("preset_${preset.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                        Text(
                                            text = AppStrings.presetLabel(preset, uiLanguage),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (preset == TablePresetKind.INVOICE_FR || preset == TablePresetKind.INVOICE_AR)
                                                Color.White else MoroccanNavy,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Simple Moroccan Navy Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MoroccanNavy)
            ) {
                val previewBanner = if (LocalInspectionMode.current) painterResource(R.drawable.img_moroccan_header_1798732716688) else null
                AsyncImage(
                    model = R.drawable.img_moroccan_header_1798732716688,
                    contentDescription = null,
                    placeholder = previewBanner,
                    error = previewBanner,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EightPointStar(size = 18.dp, color = BrassGoldLight, strokeWidth = 2f)
                            Text(
                                text = s.appName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Outlined.OfflinePin, contentDescription = null, tint = BrassGoldLight, modifier = Modifier.size(14.dp))
                            Text(
                                text = "${s.offlineTag} · $totalCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onToggleLanguage,
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, BrassGoldLight.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("toggle_ui_language")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Translate, contentDescription = "Language", tint = BrassGoldLight, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (uiLanguage == AppLanguage.FR) "AR" else "FR",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                        Surface(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Box(modifier = Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Settings, contentDescription = s.settingsTitle, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        // Search
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(s.searchHint, style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MoroccanNavy,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth().testTag("dashboard_search")
            )
        }

        if (tables.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val previewImg = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_invoices_1798732704396) else null
                        AsyncImage(
                            model = R.drawable.img_empty_invoices_1798732704396,
                            contentDescription = s.emptyTitle,
                            placeholder = previewImg,
                            error = previewImg,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth(0.75f).aspectRatio(16f / 9f)
                        )
                        Text(s.emptyTitle, style = MaterialTheme.typography.titleLarge, color = MoroccanNavy, textAlign = TextAlign.Center)
                        Text(s.emptySubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        Button(
                            onClick = onRequestNewTable,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MoroccanNavy),
                            modifier = Modifier.height(48.dp).testTag("empty_create_table_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(s.createTable)
                        }
                    }
                }
            }
        } else {
            items(tables, key = { it.id }) { table ->
                val summary = FormulaEngine.primarySummaryTotal(table)
                val accent = Color(InvoiceFormatters.parseColorSafe(table.primaryColorHex, 0xFF0F2544.toInt()))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("table_card_${table.id}")
                        .clickable { onOpenTable(table) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(accent))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(accent.copy(alpha = 0.10f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.TableChart, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = table.title.ifBlank { if (uiLanguage == AppLanguage.AR) "جدول" else "Tableau" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (table.subtitle.isNotBlank()) {
                                        Text(
                                            text = table.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${table.columns.size} ${s.colsLabel} · ${table.rows.size} ${s.rowsLabel} · ${InvoiceFormatters.formatDate(table.updatedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (summary != null) {
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                    modifier = Modifier.padding(end = 8.dp, top = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = table.columns.take(4).joinToString(" · ") { it.name },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF7B879B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row {
                                IconButton(onClick = { onExportTable(table) }) {
                                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = s.exportShare, tint = MoroccanNavy, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { onDuplicateTable(table) }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = s.duplicate, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = { tableToDelete = table }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}
