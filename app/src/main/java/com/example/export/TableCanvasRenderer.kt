package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.example.data.model.AppLanguage
import com.example.data.model.ColumnType
import com.example.data.model.CustomTable
import com.example.data.model.FormulaEngine
import com.example.data.model.PaperOrientation
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Renders any CustomTable as a crisp Moroccan invoice-style spreadsheet for both
 * multi-page A4 PDF (Portrait or Landscape auto-selected) and dynamic-height high-res PNG.
 * Uses StaticLayout (HarfBuzz) for faithful Arabic RTL shaping and mixed FR/AR text.
 */
class TableCanvasRenderer(private val context: Context) {

    private data class VisualColumn(
        val logicalIndex: Int, // -1 means row index "#" column
        val header: String,
        val isNumeric: Boolean,
        val width: Float,
        val x: Float
    )

    private data class Palette(
        val primary: Int,
        val accent: Int,
        val ink: Int,
        val muted: Int,
        val border: Int,
        val stripe: Int,
        val totalBg: Int,
        val regularFont: Typeface,
        val boldFont: Typeface,
        val isRtl: Boolean
    )

    private fun buildPalette(table: CustomTable): Palette {
        val primary = InvoiceFormatters.parseColorSafe(table.primaryColorHex, Color.parseColor("#0F2544"))
        val accent = InvoiceFormatters.parseColorSafe(table.accentColorHex, Color.parseColor("#B8863B"))
        return Palette(
            primary = primary,
            accent = accent,
            ink = Color.parseColor("#141E2E"),
            muted = Color.parseColor("#556275"),
            border = Color.parseColor("#CFD8E3"),
            stripe = Color.parseColor("#F5F7FB"),
            totalBg = Color.argb(26, Color.red(primary), Color.green(primary), Color.blue(primary)),
            regularFont = InvoiceFormatters.loadCairoTypeface(context, false),
            boldFont = InvoiceFormatters.loadCairoTypeface(context, true),
            isRtl = table.language == AppLanguage.AR
        )
    }

    private fun choosePageDimensions(table: CustomTable, orientation: PaperOrientation): Pair<Float, Float> {
        val useLandscape = when (orientation) {
            PaperOrientation.LANDSCAPE -> true
            PaperOrientation.PORTRAIT -> false
            PaperOrientation.AUTO -> table.columns.size >= 6
        }
        return if (useLandscape) 842f to 595f else 595f to 842f
    }

    private fun textPaint(color: Int, size: Float, typeface: Typeface): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.textSize = size
        this.typeface = typeface
    }

    private fun makeLayout(
        text: String,
        paint: TextPaint,
        width: Float,
        alignment: Layout.Alignment,
        isRtl: Boolean
    ): StaticLayout {
        val safeW = max(14, width.toInt())
        val dir = if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, safeW)
                .setAlignment(alignment)
                .setTextDirection(dir)
                .setLineSpacing(1.5f, 1.08f)
                .setIncludePad(false)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, safeW, alignment, 1.08f, 1.5f, false)
        }
    }

    private fun drawStatic(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    /** Automatically computes proportional column widths so no columns or numbers get clipped. */
    private fun computeColumns(
        table: CustomTable,
        p: Palette,
        startX: Float,
        totalWidth: Float,
        fontSize: Float
    ): List<VisualColumn> {
        val measurePaint = textPaint(p.ink, fontSize, p.regularFont)
        val headerPaint = textPaint(p.ink, fontSize, p.boldFont)

        data class RawCol(val logicalIndex: Int, val header: String, val isNumeric: Boolean, val weight: Float)
        val rawCols = mutableListOf<RawCol>()

        if (table.showRowNumbers) {
            rawCols.add(RawCol(-1, "#", true, 32f))
        }

        table.columns.forEachIndexed { idx, col ->
            val header = col.name.ifBlank { FormulaEngine.columnLetter(idx) }
            val isNum = col.type == ColumnType.NUMBER || col.type == ColumnType.CURRENCY || col.type == ColumnType.FORMULA
            var maxW = max(56f, headerPaint.measureText(header) + 18f)
            // Sample up to 60 rows for accurate content width weighting
            table.rows.take(60).forEach { row ->
                val txt = FormulaEngine.displayCellValue(table, row, idx)
                if (txt.isNotEmpty()) {
                    val lineMax = txt.split('\n').maxOfOrNull { measurePaint.measureText(it) } ?: 0f
                    maxW = max(maxW, (lineMax + 18f).coerceAtMost(260f))
                }
            }
            if (col.showTotal) {
                val tot = FormulaEngine.formatColumnTotal(table, idx)
                maxW = max(maxW, headerPaint.measureText(tot) + 20f)
            }
            rawCols.add(RawCol(idx, header, isNum, maxW))
        }

        val ordered = if (p.isRtl) rawCols.reversed() else rawCols
        val sumWeights = ordered.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
        var cursorX = startX
        return ordered.map { rc ->
            val w = totalWidth * (rc.weight / sumWeights)
            val vc = VisualColumn(rc.logicalIndex, rc.header, rc.isNumeric, w, cursorX)
            cursorX += w
            vc
        }
    }

    private fun measureTitleBlockHeight(table: CustomTable, p: Palette, contentW: Float): Float {
        val title = table.title.ifBlank { if (p.isRtl) "جدول" else "Tableau" }
        val tLay = makeLayout(title, textPaint(p.primary, 19f, p.boldFont), contentW - 60f, Layout.Alignment.ALIGN_NORMAL, p.isRtl)
        val subLay = if (table.subtitle.isNotBlank()) {
            makeLayout(table.subtitle, textPaint(p.muted, 9.5f, p.regularFont), contentW - 60f, Layout.Alignment.ALIGN_NORMAL, p.isRtl)
        } else null
        return tLay.height + (subLay?.height?.plus(4f) ?: 0f) + 24f
    }

    private fun drawTitleBlock(canvas: Canvas, table: CustomTable, p: Palette, x: Float, y: Float, w: Float): Float {
        val title = table.title.ifBlank { if (p.isRtl) "جدول" else "Tableau" }
        val tLay = makeLayout(title, textPaint(p.primary, 19f, p.boldFont), w - 90f, Layout.Alignment.ALIGN_NORMAL, p.isRtl)
        val dateStr = InvoiceFormatters.formatDate(table.updatedAt)
        val dLay = makeLayout(dateStr, textPaint(p.muted, 9f, p.regularFont), 85f, if (p.isRtl) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_OPPOSITE, p.isRtl)

        drawStatic(canvas, tLay, if (p.isRtl) x + 90f else x, y)
        drawStatic(canvas, dLay, if (p.isRtl) x else x + w - 85f, y + 6f)

        var cy = y + tLay.height + 3f
        if (table.subtitle.isNotBlank()) {
            val subLay = makeLayout(table.subtitle, textPaint(p.muted, 9.5f, p.regularFont), w - 90f, Layout.Alignment.ALIGN_NORMAL, p.isRtl)
            drawStatic(canvas, subLay, if (p.isRtl) x + 90f else x, cy)
            cy += subLay.height + 5f
        }
        val lineY = cy + 6f
        val accentP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.accent; strokeWidth = 1.6f }
        canvas.drawLine(x, lineY, x + w, lineY, accentP)
        return lineY + 12f
    }

    private fun drawHeaderRow(canvas: Canvas, cols: List<VisualColumn>, p: Palette, y: Float, fontSize: Float): Float {
        val hPaint = textPaint(Color.WHITE, fontSize, p.boldFont)
        val layouts = cols.map { col ->
            val align = if (col.isNumeric && col.logicalIndex >= 0) Layout.Alignment.ALIGN_OPPOSITE
            else if (col.logicalIndex == -1) Layout.Alignment.ALIGN_CENTER
            else Layout.Alignment.ALIGN_NORMAL
            makeLayout(col.header, hPaint, col.width - 10f, align, p.isRtl)
        }
        val rowH = max(26f, (layouts.maxOfOrNull { it.height } ?: 14) + 12f)
        val totalW = cols.sumOf { it.width.toDouble() }.toFloat()
        val startX = cols.firstOrNull()?.x ?: 0f

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.primary }
        canvas.drawRect(startX, y, startX + totalW, y + rowH, bg)

        val sep = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 255, 255, 255)
            strokeWidth = 0.7f
        }
        cols.forEachIndexed { idx, col ->
            val lay = layouts[idx]
            drawStatic(canvas, lay, col.x + 5f, y + (rowH - lay.height) / 2f)
            if (idx > 0) canvas.drawLine(col.x, y, col.x, y + rowH, sep)
        }
        return y + rowH
    }

    private fun measureDataRow(table: CustomTable, cols: List<VisualColumn>, p: Palette, rowIdx: Int, fontSize: Float): Pair<Float, List<StaticLayout>> {
        val row = table.rows[rowIdx]
        val paint = textPaint(p.ink, fontSize, p.regularFont)
        val boldPaint = textPaint(p.ink, fontSize, p.boldFont)
        val layouts = cols.map { col ->
            val text = if (col.logicalIndex == -1) (rowIdx + 1).toString()
            else FormulaEngine.displayCellValue(table, row, col.logicalIndex)
            val isFormula = col.logicalIndex >= 0 && table.columns[col.logicalIndex].type == ColumnType.FORMULA
            val align = if (col.logicalIndex == -1) Layout.Alignment.ALIGN_CENTER
            else if (col.isNumeric) Layout.Alignment.ALIGN_OPPOSITE
            else Layout.Alignment.ALIGN_NORMAL
            makeLayout(text.ifEmpty { " " }, if (isFormula) boldPaint else paint, col.width - 10f, align, if (col.isNumeric) false else p.isRtl)
        }
        val rowH = max(23f, (layouts.maxOfOrNull { it.height } ?: 12) + 10f)
        return rowH to layouts
    }

    private fun drawDataRow(canvas: Canvas, cols: List<VisualColumn>, p: Palette, rowIdx: Int, y: Float, rowH: Float, layouts: List<StaticLayout>) {
        val startX = cols.firstOrNull()?.x ?: 0f
        val totalW = cols.sumOf { it.width.toDouble() }.toFloat()

        if (rowIdx % 2 == 1) {
            val stripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.stripe }
            canvas.drawRect(startX, y, startX + totalW, y + rowH, stripe)
        }
        val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.border
            strokeWidth = 0.7f
        }
        canvas.drawRect(startX, y, startX + totalW, y + rowH, Paint(borderP).apply { style = Paint.Style.STROKE })
        cols.forEachIndexed { idx, col ->
            if (idx > 0) canvas.drawLine(col.x, y, col.x, y + rowH, borderP)
            val lay = layouts[idx]
            drawStatic(canvas, lay, col.x + 5f, y + (rowH - lay.height) / 2f)
        }
    }

    private fun drawTotalRow(canvas: Canvas?, table: CustomTable, cols: List<VisualColumn>, p: Palette, y: Float, fontSize: Float): Float {
        if (!FormulaEngine.hasAnyTotalRow(table)) return 0f
        val bPaint = textPaint(p.primary, fontSize + 0.4f, p.boldFont)
        val totalLabel = if (p.isRtl) "المجموع" else "TOTAL"
        var labelPlaced = false

        val layouts = cols.map { col ->
            val txt = when {
                col.logicalIndex >= 0 && table.columns[col.logicalIndex].showTotal ->
                    FormulaEngine.formatColumnTotal(table, col.logicalIndex)
                !labelPlaced && col.logicalIndex >= 0 -> {
                    labelPlaced = true
                    totalLabel
                }
                else -> ""
            }
            val align = if (col.logicalIndex >= 0 && col.isNumeric) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            makeLayout(txt, bPaint, col.width - 10f, align, if (col.isNumeric) false else p.isRtl)
        }
        val rowH = max(27f, (layouts.maxOfOrNull { it.height } ?: 14) + 12f)
        if (canvas != null) {
            val startX = cols.firstOrNull()?.x ?: 0f
            val totalW = cols.sumOf { it.width.toDouble() }.toFloat()
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.totalBg }
            canvas.drawRect(startX, y, startX + totalW, y + rowH, bg)
            val lineTop = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.primary; strokeWidth = 1.4f }
            val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.border; strokeWidth = 0.7f }
            canvas.drawLine(startX, y, startX + totalW, y, lineTop)
            canvas.drawLine(startX, y + rowH, startX + totalW, y + rowH, lineTop)
            cols.forEachIndexed { idx, col ->
                if (idx > 0) canvas.drawLine(col.x, y, col.x, y + rowH, borderP)
                val lay = layouts[idx]
                drawStatic(canvas, lay, col.x + 5f, y + (rowH - lay.height) / 2f)
            }
        }
        return rowH
    }

    private fun drawNotesBox(canvas: Canvas?, table: CustomTable, p: Palette, x: Float, y: Float, w: Float): Float {
        if (table.notes.isBlank()) return 0f
        val head = if (p.isRtl) "ملاحظات" else "NOTES"
        val hLay = makeLayout(head, textPaint(p.accent, 8.5f, p.boldFont), w - 20f, Layout.Alignment.ALIGN_NORMAL, p.isRtl)
        val bLay = makeLayout(table.notes, textPaint(p.ink, 9.2f, p.regularFont), w - 20f, Layout.Alignment.ALIGN_NORMAL, p.isRtl)
        val boxH = hLay.height + bLay.height + 20f
        if (canvas != null) {
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.stripe }
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = p.border
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            canvas.drawRoundRect(RectF(x, y, x + w, y + boxH), 6f, 6f, bg)
            canvas.drawRoundRect(RectF(x, y, x + w, y + boxH), 6f, 6f, border)
            drawStatic(canvas, hLay, x + 10f, y + 8f)
            drawStatic(canvas, bLay, x + 10f, y + 11f + hLay.height)
        }
        return boxH + 12f
    }

    private fun drawPageDecor(canvas: Canvas, pageW: Float, pageH: Float, p: Palette) {
        val primaryBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.primary }
        val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.accent }
        canvas.drawRect(0f, 0f, pageW, 6f, primaryBar)
        canvas.drawRect(0f, 6f, pageW, 8.5f, accentBar)
        canvas.drawRect(0f, pageH - 4.5f, pageW, pageH, primaryBar)
        drawStar(canvas, if (p.isRtl) 40f else pageW - 40f, 40f, 16f, Color.argb(28, Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent)))
    }

    private fun drawStar(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        for (rot in listOf(0f, 45f)) {
            val path = Path()
            for (i in 0..3) {
                val rad = Math.toRadians((rot + i * 90f).toDouble())
                val px = cx + (r * cos(rad)).toFloat()
                val py = cy + (r * sin(rad)).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            canvas.drawPath(path, paint)
        }
    }

    private fun fontSizeForColumnCount(count: Int): Float = when {
        count >= 9 -> 7.2f
        count >= 7 -> 8.0f
        count >= 5 -> 8.8f
        else -> 9.6f
    }

    /** Generates a multi-page vector PDF (A4 Portrait or Landscape auto-selected to fit all columns). */
    fun renderPdfDocument(table: CustomTable, orientation: PaperOrientation = PaperOrientation.AUTO): PdfDocument {
        val (pageW, pageH) = choosePageDimensions(table, orientation)
        val p = buildPalette(table)
        val margin = 30f
        val contentW = pageW - margin * 2
        val pageBottom = pageH - margin - 24f
        val fontSize = fontSizeForColumnCount(table.columns.size)
        val cols = computeColumns(table, p, margin, contentW, fontSize)

        val pages = mutableListOf<MutableList<(Canvas) -> Unit>>()
        var ops = mutableListOf<(Canvas) -> Unit>()
        pages.add(ops)

        var y = margin + measureTitleBlockHeight(table, p, contentW)
        ops.add { c -> drawTitleBlock(c, table, p, margin, margin, contentW) }

        val headerHeight = drawHeaderRowHeight(cols, p, fontSize)
        var headY = y
        ops.add { c -> drawHeaderRow(c, cols, p, headY, fontSize) }
        y += headerHeight

        table.rows.forEachIndexed { idx, _ ->
            val (rowH, layouts) = measureDataRow(table, cols, p, idx, fontSize)
            if (y + rowH > pageBottom && idx > 0) {
                ops = mutableListOf()
                pages.add(ops)
                y = margin + 4f
                val ny = y
                ops.add { c -> drawHeaderRow(c, cols, p, ny, fontSize) }
                y += headerHeight
            }
            val ry = y
            ops.add { c -> drawDataRow(c, cols, p, idx, ry, rowH, layouts) }
            y += rowH
        }

        val totalH = drawTotalRow(null, table, cols, p, y, fontSize)
        if (totalH > 0f) {
            if (y + totalH > pageBottom) {
                ops = mutableListOf()
                pages.add(ops)
                y = margin + 4f
            }
            val ty = y
            ops.add { c -> drawTotalRow(c, table, cols, p, ty, fontSize) }
            y += totalH + 14f
        } else {
            y += 14f
        }

        val notesH = drawNotesBox(null, table, p, margin, y, contentW)
        if (notesH > 0f) {
            if (y + notesH > pageBottom) {
                ops = mutableListOf()
                pages.add(ops)
                y = margin + 4f
            }
            val ny = y
            ops.add { c -> drawNotesBox(c, table, p, margin, ny, contentW) }
        }

        val doc = PdfDocument()
        pages.forEachIndexed { idx, pageOps ->
            val info = PdfDocument.PageInfo.Builder(pageW.toInt(), pageH.toInt(), idx + 1).create()
            val page = doc.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            drawPageDecor(canvas, pageW, pageH, p)
            pageOps.forEach { it(canvas) }
            val pageLabel = if (p.isRtl) "${idx + 1} / ${pages.size}" else "Page ${idx + 1} / ${pages.size}"
            val pl = makeLayout(pageLabel, textPaint(p.muted, 8f, p.regularFont), contentW, Layout.Alignment.ALIGN_CENTER, p.isRtl)
            drawStatic(canvas, pl, margin, pageH - 24f)
            doc.finishPage(page)
        }
        return doc
    }

    /** Renders exact preview Bitmaps for PDF pages. */
    fun renderPdfPreviewPages(table: CustomTable, orientation: PaperOrientation = PaperOrientation.AUTO, widthPx: Int = 1080): List<Bitmap> {
        val (pageW, pageH) = choosePageDimensions(table, orientation)
        val scale = widthPx / pageW
        val heightPx = (pageH * scale).toInt()
        val p = buildPalette(table)
        val margin = 30f
        val contentW = pageW - margin * 2
        val pageBottom = pageH - margin - 24f
        val fontSize = fontSizeForColumnCount(table.columns.size)
        val cols = computeColumns(table, p, margin, contentW, fontSize)

        val pages = mutableListOf<MutableList<(Canvas) -> Unit>>()
        var ops = mutableListOf<(Canvas) -> Unit>()
        pages.add(ops)

        var y = margin + measureTitleBlockHeight(table, p, contentW)
        ops.add { c -> drawTitleBlock(c, table, p, margin, margin, contentW) }
        val headerHeight = drawHeaderRowHeight(cols, p, fontSize)
        val firstHeadY = y
        ops.add { c -> drawHeaderRow(c, cols, p, firstHeadY, fontSize) }
        y += headerHeight

        table.rows.forEachIndexed { idx, _ ->
            val (rowH, layouts) = measureDataRow(table, cols, p, idx, fontSize)
            if (y + rowH > pageBottom && idx > 0) {
                ops = mutableListOf()
                pages.add(ops)
                y = margin + 4f
                val ny = y
                ops.add { c -> drawHeaderRow(c, cols, p, ny, fontSize) }
                y += headerHeight
            }
            val ry = y
            ops.add { c -> drawDataRow(c, cols, p, idx, ry, rowH, layouts) }
            y += rowH
        }

        val totalH = drawTotalRow(null, table, cols, p, y, fontSize)
        if (totalH > 0f) {
            if (y + totalH > pageBottom) { ops = mutableListOf(); pages.add(ops); y = margin + 4f }
            val ty = y
            ops.add { c -> drawTotalRow(c, table, cols, p, ty, fontSize) }
            y += totalH + 14f
        } else y += 14f

        val notesH = drawNotesBox(null, table, p, margin, y, contentW)
        if (notesH > 0f) {
            if (y + notesH > pageBottom) { ops = mutableListOf(); pages.add(ops); y = margin + 4f }
            val ny = y
            ops.add { c -> drawNotesBox(c, table, p, margin, ny, contentW) }
        }

        return pages.mapIndexed { idx, pageOps ->
            val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.scale(scale, scale)
            canvas.drawColor(Color.WHITE)
            drawPageDecor(canvas, pageW, pageH, p)
            pageOps.forEach { it(canvas) }
            val pageLabel = if (p.isRtl) "${idx + 1} / ${pages.size}" else "Page ${idx + 1} / ${pages.size}"
            val pl = makeLayout(pageLabel, textPaint(p.muted, 8f, p.regularFont), contentW, Layout.Alignment.ALIGN_CENTER, p.isRtl)
            drawStatic(canvas, pl, margin, pageH - 24f)
            bmp
        }
    }

    /** Generates a razor-sharp dynamic-size PNG fitting ALL columns and ALL rows cleanly with zero truncation. */
    fun renderPngBitmap(table: CustomTable, targetWidthPx: Int = 1654): Bitmap {
        val p = buildPalette(table)
        val margin = 30f
        val fontSize = 9.5f
        val naturalColsW = max(535f, (table.columns.size * 102f) + (if (table.showRowNumbers) 36f else 0f))
        val docW = naturalColsW + margin * 2
        val contentW = docW - margin * 2
        val cols = computeColumns(table, p, margin, contentW, fontSize)

        val titleH = measureTitleBlockHeight(table, p, contentW)
        val headerH = drawHeaderRowHeight(cols, p, fontSize)
        val measuredRows = table.rows.indices.map { measureDataRow(table, cols, p, it, fontSize) }
        val rowsH = measuredRows.sumOf { it.first.toDouble() }.toFloat()
        val totalH = drawTotalRow(null, table, cols, p, 0f, fontSize)
        val notesH = drawNotesBox(null, table, p, margin, 0f, contentW)

        val docH = max(420f, margin + titleH + headerH + rowsH + totalH + (if (notesH > 0f) notesH + 14f else 0f) + margin + 10f)
        val scale = targetWidthPx / docW
        val heightPx = (docH * scale).toInt().coerceAtLeast(480)

        val bitmap = Bitmap.createBitmap(targetWidthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        canvas.drawColor(Color.WHITE)
        drawPageDecor(canvas, docW, docH, p)

        var y = margin
        y = drawTitleBlock(canvas, table, p, margin, y, contentW)
        y = drawHeaderRow(canvas, cols, p, y, fontSize)
        measuredRows.forEachIndexed { idx, (rh, layouts) ->
            drawDataRow(canvas, cols, p, idx, y, rh, layouts)
            y += rh
        }
        val th = drawTotalRow(canvas, table, cols, p, y, fontSize)
        y += th + 14f
        drawNotesBox(canvas, table, p, margin, y, contentW)
        return bitmap
    }

    private fun drawHeaderRowHeight(cols: List<VisualColumn>, p: Palette, fontSize: Float): Float {
        val hPaint = textPaint(Color.WHITE, fontSize, p.boldFont)
        val maxH = cols.maxOfOrNull { makeLayout(it.header, hPaint, it.width - 10f, Layout.Alignment.ALIGN_NORMAL, p.isRtl).height } ?: 14
        return max(26f, maxH + 12f)
    }
}
