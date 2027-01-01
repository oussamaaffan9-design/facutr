package com.example.ui.screens

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.CustomTable
import com.example.data.model.PaperOrientation
import com.example.export.ExportFormat
import com.example.export.InvoiceFormatters
import com.example.export.TableExportManager
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.MoroccanNavy
import com.example.ui.theme.WhatsappGreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TablePreviewScreen(
    table: CustomTable,
    uiLanguage: AppLanguage,
    exportManager: TableExportManager,
    onBack: () -> Unit,
    onNotify: (String) -> Unit
) {
    val s = AppStrings.ui(uiLanguage)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var format by remember { mutableStateOf(ExportFormat.PDF) }
    var orientation by remember { mutableStateOf(PaperOrientation.AUTO) }
    var isRendering by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }
    var pdfPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var pngBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var zoom by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                val file = runCatching { exportManager.generatePdfFile(table, orientation) }.getOrNull()
                val ok = file?.let { exportManager.saveFileToUri(it, uri).isSuccess } == true
                isBusy = false
                onNotify(if (ok) s.savedSuccess else s.exportFailed)
            }
        }
    }

    val savePngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                val file = runCatching { exportManager.generatePngFile(table) }.getOrNull()
                val ok = file?.let { exportManager.saveFileToUri(it, uri).isSuccess } == true
                isBusy = false
                onNotify(if (ok) s.savedSuccess else s.exportFailed)
            }
        }
    }

    LaunchedEffect(table, format, orientation) {
        isRendering = true
        zoom = 1f
        offsetX = 0f
        offsetY = 0f
        if (format == ExportFormat.PDF) {
            val pages = runCatching { exportManager.renderPdfPreview(table, orientation) }.getOrDefault(emptyList())
            pdfPages.forEach { it.recycle() }
            pdfPages = pages
        } else {
            val bmp = runCatching { exportManager.renderPngPreview(table) }.getOrNull()
            pngBitmap?.recycle()
            pngBitmap = bmp
        }
        isRendering = false
    }

    DisposableEffect(Unit) {
        onDispose {
            pdfPages.forEach { it.recycle() }
            pngBitmap?.recycle()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(s.previewTitle, style = MaterialTheme.typography.titleMedium)
                        Text(table.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.cancel)
                    }
                },
                actions = {
                    IconButton(onClick = { zoom = (zoom - 0.3f).coerceAtLeast(1f); if (zoom == 1f) { offsetX = 0f; offsetY = 0f } }) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                    }
                    IconButton(onClick = { zoom = (zoom + 0.35f).coerceAtMost(3f) }) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = format == ExportFormat.PDF,
                            onClick = { format = ExportFormat.PDF },
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(s.formatPdf) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MoroccanNavy, selectedLabelColor = Color.White, selectedLeadingIconColor = Color.White),
                            modifier = Modifier.weight(1f).testTag("export_format_pdf")
                        )
                        FilterChip(
                            selected = format == ExportFormat.PNG,
                            onClick = { format = ExportFormat.PNG },
                            leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(s.formatPng) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MoroccanNavy, selectedLabelColor = Color.White, selectedLeadingIconColor = Color.White),
                            modifier = Modifier.weight(1f).testTag("export_format_png")
                        )
                    }

                    if (format == ExportFormat.PDF) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            PaperOrientation.entries.forEach { mode ->
                                val label = when (mode) {
                                    PaperOrientation.AUTO -> s.orientationAuto
                                    PaperOrientation.PORTRAIT -> s.orientationPortrait
                                    PaperOrientation.LANDSCAPE -> s.orientationLandscape
                                }
                                FilterChip(
                                    selected = orientation == mode,
                                    onClick = { orientation = mode },
                                    label = { Text(label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MoroccanNavy.copy(alpha = 0.14f), selectedLabelColor = MoroccanNavy),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (!isBusy) {
                                scope.launch {
                                    isBusy = true
                                    val handled = exportManager.shareViaWhatsApp(context, table, format, orientation)
                                    isBusy = false
                                    if (!handled) onNotify(s.whatsappNotInstalled)
                                }
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsappGreen, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("whatsapp_share_button")
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${s.shareWhatsapp} (${format.name})", fontWeight = FontWeight.Bold)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (format == ExportFormat.PNG) {
                                    scope.launch {
                                        isBusy = true
                                        val ok = exportManager.savePngToGallery(table).isSuccess
                                        isBusy = false
                                        if (ok) onNotify(s.savedSuccess)
                                        else savePngLauncher.launch(InvoiceFormatters.safeFileName(table.title, "png"))
                                    }
                                } else {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        scope.launch {
                                            isBusy = true
                                            val ok = exportManager.savePdfToDownloads(table, orientation).isSuccess
                                            isBusy = false
                                            if (ok) onNotify(s.savedSuccess)
                                            else savePdfLauncher.launch(InvoiceFormatters.safeFileName(table.title, "pdf"))
                                        }
                                    } else {
                                        savePdfLauncher.launch(InvoiceFormatters.safeFileName(table.title, "pdf"))
                                    }
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_export_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.saveToPhone, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { exportManager.printTable(context, table, orientation) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("print_button")
                        ) {
                            Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.print, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    exportManager.shareNative(context, table, format, orientation)
                                    isBusy = false
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(0.85f).height(48.dp).testTag("native_share_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFFE7ECF3))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, z, _ ->
                        val next = (zoom * z).coerceIn(1f, 3f)
                        zoom = next
                        if (next > 1f) { offsetX += pan.x; offsetY += pan.y } else { offsetX = 0f; offsetY = 0f }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (isRendering) {
                CircularProgressIndicator(color = MoroccanNavy)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = offsetX
                            translationY = offsetY
                        },
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (format == ExportFormat.PDF) {
                        pdfPages.forEachIndexed { idx, bmp ->
                            Surface(shadowElevation = 5.dp, shape = RoundedCornerShape(4.dp), color = Color.White) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Page ${idx + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        pngBitmap?.let { bmp ->
                            Surface(shadowElevation = 5.dp, shape = RoundedCornerShape(4.dp), color = Color.White) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "PNG preview",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
