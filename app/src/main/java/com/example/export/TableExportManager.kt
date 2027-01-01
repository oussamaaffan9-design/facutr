package com.example.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.CustomTable
import com.example.data.model.FormulaEngine
import com.example.data.model.PaperOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class ExportFormat {
    PDF,
    PNG
}

class TableExportManager(private val context: Context) {

    private val renderer = TableCanvasRenderer(context)

    private fun exportsDir(): File = File(context.cacheDir, "exports").apply { mkdirs() }

    private fun uriForFile(file: File): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )

    suspend fun renderPdfPreview(table: CustomTable, orientation: PaperOrientation): List<Bitmap> =
        withContext(Dispatchers.IO) {
            renderer.renderPdfPreviewPages(table, orientation, widthPx = 1080)
        }

    suspend fun renderPngPreview(table: CustomTable): Bitmap =
        withContext(Dispatchers.IO) {
            renderer.renderPngBitmap(table, targetWidthPx = 1080)
        }

    suspend fun generatePdfFile(table: CustomTable, orientation: PaperOrientation): File =
        withContext(Dispatchers.IO) {
            val doc = renderer.renderPdfDocument(table, orientation)
            val file = File(exportsDir(), InvoiceFormatters.safeFileName(table.title, "pdf"))
            try {
                FileOutputStream(file).use { out -> doc.writeTo(out) }
            } finally {
                doc.close()
            }
            file
        }

    suspend fun generatePngFile(table: CustomTable): File =
        withContext(Dispatchers.IO) {
            val bmp = renderer.renderPngBitmap(table, targetWidthPx = 1654)
            val file = File(exportsDir(), InvoiceFormatters.safeFileName(table.title, "png"))
            try {
                FileOutputStream(file).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.flush()
                }
            } finally {
                bmp.recycle()
            }
            file
        }

    suspend fun saveFileToUri(source: File, dest: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(dest)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
                out.flush()
            } ?: error("Cannot open output stream")
        }
    }

    suspend fun savePngToGallery(table: CustomTable): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val file = generatePngFile(table)
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Fatura Pro")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("Insert failed")
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
                out.flush()
            } ?: error("Stream failed")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }

    suspend fun savePdfToDownloads(table: CustomTable, orientation: PaperOrientation): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) error("Use SAF on Android 9 or lower")
                val file = generatePdfFile(table, orientation)
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Fatura Pro")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("Insert failed")
                resolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { input -> input.copyTo(out) }
                    out.flush()
                } ?: error("Stream failed")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            }
        }

    private fun isInstalled(pkg: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
        true
    }.getOrDefault(false)

    suspend fun shareViaWhatsApp(
        activityContext: Context,
        table: CustomTable,
        format: ExportFormat,
        orientation: PaperOrientation
    ): Boolean {
        val file = if (format == ExportFormat.PDF) generatePdfFile(table, orientation) else generatePngFile(table)
        val mime = if (format == ExportFormat.PDF) "application/pdf" else "image/png"
        val uri = uriForFile(file)
        val total = FormulaEngine.primarySummaryTotal(table)?.let { " — $it" }.orEmpty()
        val caption = "${table.title}$total"

        val pkg = when {
            isInstalled("com.whatsapp") -> "com.whatsapp"
            isInstalled("com.whatsapp.w4b") -> "com.whatsapp.w4b"
            else -> null
        }
        if (pkg != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                setPackage(pkg)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (runCatching { activityContext.startActivity(intent) }.isSuccess) return true
        }
        launchShareSheet(activityContext, uri, mime, caption, file.name)
        return false
    }

    suspend fun shareNative(
        activityContext: Context,
        table: CustomTable,
        format: ExportFormat,
        orientation: PaperOrientation
    ) {
        val file = if (format == ExportFormat.PDF) generatePdfFile(table, orientation) else generatePngFile(table)
        val mime = if (format == ExportFormat.PDF) "application/pdf" else "image/png"
        val uri = uriForFile(file)
        val total = FormulaEngine.primarySummaryTotal(table)?.let { " — $it" }.orEmpty()
        launchShareSheet(activityContext, uri, mime, "${table.title}$total", file.name)
    }

    private fun launchShareSheet(activityContext: Context, uri: Uri, mime: String, text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activityContext.startActivity(Intent.createChooser(intent, title))
    }

    fun printTable(activityContext: Context, table: CustomTable, orientation: PaperOrientation) {
        val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = InvoiceFormatters.safeFileName(table.title, "pdf").removeSuffix(".pdf")
        val useLandscape = when (orientation) {
            PaperOrientation.LANDSCAPE -> true
            PaperOrientation.PORTRAIT -> false
            PaperOrientation.AUTO -> table.columns.size >= 6
        }
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) { callback.onLayoutCancelled(); return }
                callback.onLayoutFinished(
                    PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build(),
                    true
                )
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                val doc = renderer.renderPdfDocument(table, orientation)
                try {
                    if (cancellationSignal?.isCanceled == true) { callback.onWriteCancelled(); return }
                    FileOutputStream(destination.fileDescriptor).use { out -> doc.writeTo(out) }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                } finally {
                    doc.close()
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(if (useLandscape) PrintAttributes.MediaSize.ISO_A4.asLandscape() else PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }
}
