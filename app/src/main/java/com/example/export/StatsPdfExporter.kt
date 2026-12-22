package com.example.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.ui.statistics.QuarterlyReportTableData
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfExportResult(
    val file: File,
    val fileName: String,
    val uri: Uri,
    val sizeBytes: Long,
    val reportTitle: String,
)

object StatsPdfExporter {

    // Standard ISO A4 Landscape in PDF points (72 DPI): 842 x 595 pt
    private const val PAGE_WIDTH = 842
    private const val PAGE_HEIGHT = 595
    private const val MARGIN_X = 34f
    private const val MARGIN_TOP = 30f

    // Exact brand & semantic colors matching the in-app report table
    private val COLOR_EMERALD_DARK = Color.parseColor("#0F5C4D")
    private val COLOR_EMERALD_HEADER_BG = Color.parseColor("#D6EFE8")
    private val COLOR_EMERALD_SOFT_BG = Color.parseColor("#ECF7F3")
    private val COLOR_AMBER_BROWN = Color.parseColor("#B45309")
    private val COLOR_RED_BOLD = Color.parseColor("#B91C1C")
    private val COLOR_GREEN_BOLD = Color.parseColor("#15803D")
    private val COLOR_INK_PRIMARY = Color.parseColor("#14201C")
    private val COLOR_INK_SECONDARY = Color.parseColor("#4A5B55")
    private val COLOR_INK_TERTIARY = Color.parseColor("#6B7D76")
    private val COLOR_ALT_ROW = Color.parseColor("#F7FBF9")
    private val COLOR_GRID_LINE = Color.parseColor("#B8CEC6")

    fun exportQuarterlyReportPdf(
        context: Context,
        report: QuarterlyReportTableData,
    ): PdfExportResult {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)

        try {
            drawReportPage(page.canvas, report)
        } finally {
            document.finishPage(page)
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "BaoCao_ThongKe_TanPhu_${report.period.fileSlug}_${report.year}.pdf"
        val outFile = File(exportDir, fileName)

        FileOutputStream(outFile).use { fos ->
            document.writeTo(fos)
        }
        document.close()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile,
        )

        return PdfExportResult(
            file = outFile,
            fileName = fileName,
            uri = uri,
            sizeBytes = outFile.length(),
            reportTitle = report.reportTitle,
        )
    }

    private fun drawReportPage(canvas: Canvas, report: QuarterlyReportTableData) {
        val contentWidth = PAGE_WIDTH - MARGIN_X * 2f

        // White page background
        canvas.drawColor(Color.WHITE)

        // Top Emerald accent bar
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EMERALD_DARK
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(
            RectF(MARGIN_X, MARGIN_TOP, MARGIN_X + contentWidth, MARGIN_TOP + 6f),
            3f,
            3f,
            accentPaint,
        )

        // Title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EMERALD_DARK
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val titleY = MARGIN_TOP + 30f
        canvas.drawText(report.reportTitle, MARGIN_X, titleY, titlePaint)

        // Subtitle (Category scope + Total members + Export timestamp)
        val dateStamp = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        val scopeLabel = report.categoryFilterLabel ?: "Tất cả phân loại"
        val subtitleText = "Phân loại: $scopeLabel   •   Tổng danh sách: ${report.totalMembersCount} thành viên   •   Xuất lúc: $dateStamp"
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_SECONDARY
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val subtitleY = titleY + 18f
        canvas.drawText(subtitleText, MARGIN_X, subtitleY, subtitlePaint)

        // Build column schema dynamically based on period & next-year target presence
        data class PdfCol(
            val title: String,
            val weight: Float,
            val headerColor: Int,
            val alignLeft: Boolean = false,
        )

        val cols = buildList {
            add(PdfCol("Hạng mục", 2.4f, COLOR_EMERALD_DARK, alignLeft = true))
            add(PdfCol("M.Tiêu ${report.year}", 1.15f, COLOR_AMBER_BROWN))
            report.periodColumnHeaders.forEach { h ->
                add(PdfCol(h, 0.95f, COLOR_EMERALD_DARK))
            }
            if (report.hasNextYearTarget) {
                add(PdfCol("M.Tiêu ${report.nextYear}", 1.15f, COLOR_AMBER_BROWN))
            }
            add(PdfCol(report.avgColumnHeader, 1.05f, COLOR_EMERALD_DARK))
            add(PdfCol("Đạt %", 1.0f, COLOR_AMBER_BROWN))
            add(PdfCol("Còn lại", 1.05f, COLOR_RED_BOLD))
        }

        val totalWeight = cols.sumOf { it.weight.toDouble() }.toFloat()
        val colWidths = cols.map { (it.weight / totalWeight) * contentWidth }
        val colLefts = FloatArray(cols.size).also { arr ->
            var cursor = MARGIN_X
            colWidths.forEachIndexed { idx, w ->
                arr[idx] = cursor
                cursor += w
            }
        }

        val tableTop = subtitleY + 18f
        val headerHeight = 32f
        val rowHeight = 31f
        val tableHeight = headerHeight + report.rows.size * rowHeight

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRID_LINE
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EMERALD_DARK
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        // Draw header row background
        fillPaint.color = COLOR_EMERALD_HEADER_BG
        canvas.drawRect(MARGIN_X, tableTop, MARGIN_X + contentWidth, tableTop + headerHeight, fillPaint)

        // Draw header text
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        cols.forEachIndexed { colIdx, col ->
            headerTextPaint.color = col.headerColor
            headerTextPaint.textAlign = if (col.alignLeft) Paint.Align.LEFT else Paint.Align.CENTER
            val x = if (col.alignLeft) colLefts[colIdx] + 10f else colLefts[colIdx] + colWidths[colIdx] / 2f
            val y = verticalCenterBaseline(tableTop, headerHeight, headerTextPaint)
            canvas.drawText(col.title, x, y, headerTextPaint)
        }

        // Draw data rows
        val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11f
        }

        report.rows.forEachIndexed { rowIdx, row ->
            val yTop = tableTop + headerHeight + rowIdx * rowHeight
            val yBottom = yTop + rowHeight

            // Row background
            fillPaint.color = if (rowIdx % 2 == 1) COLOR_ALT_ROW else Color.WHITE
            canvas.drawRect(MARGIN_X, yTop, MARGIN_X + contentWidth, yBottom, fillPaint)

            // Build cell texts & styles in exact column order
            data class CellSpec(
                val text: String,
                val color: Int,
                val bold: Boolean,
                val alignLeft: Boolean = false,
                val bgTint: Int? = null,
            )

            val cells = buildList {
                add(
                    CellSpec(
                        text = row.label,
                        color = if (row.isSummaryRow) COLOR_EMERALD_DARK else COLOR_INK_PRIMARY,
                        bold = true,
                        alignLeft = true,
                    )
                )
                add(
                    CellSpec(
                        text = if (row.targetCurrentYear > 0) row.targetCurrentYear.toString() else "—",
                        color = COLOR_AMBER_BROWN,
                        bold = true,
                    )
                )
                row.periodValues.forEach { v ->
                    add(
                        CellSpec(
                            text = v?.toString() ?: "—",
                            color = if (v != null) COLOR_INK_PRIMARY else COLOR_INK_TERTIARY,
                            bold = false,
                        )
                    )
                }
                if (report.hasNextYearTarget) {
                    add(
                        CellSpec(
                            text = row.targetNextYear?.takeIf { it > 0 }?.toString() ?: "—",
                            color = COLOR_AMBER_BROWN,
                            bold = true,
                        )
                    )
                }
                add(
                    CellSpec(
                        text = row.periodAverage.toString(),
                        color = COLOR_EMERALD_DARK,
                        bold = true,
                        bgTint = COLOR_EMERALD_SOFT_BG,
                    )
                )
                add(
                    CellSpec(
                        text = row.percentFormatted,
                        color = COLOR_AMBER_BROWN,
                        bold = true,
                    )
                )
                val remColor = when {
                    row.targetCurrentYear <= 0 -> COLOR_INK_TERTIARY
                    row.remaining < 0 -> COLOR_RED_BOLD
                    else -> COLOR_GREEN_BOLD
                }
                add(
                    CellSpec(
                        text = if (row.targetCurrentYear > 0) row.remainingFormatted else "—",
                        color = remColor,
                        bold = true,
                    )
                )
            }

            cells.forEachIndexed { colIdx, cell ->
                val left = colLefts[colIdx]
                val w = colWidths[colIdx]
                if (cell.bgTint != null) {
                    fillPaint.color = cell.bgTint
                    canvas.drawRect(left, yTop, left + w, yBottom, fillPaint)
                }
                cellTextPaint.color = cell.color
                cellTextPaint.typeface = Typeface.create(
                    Typeface.SANS_SERIF,
                    if (cell.bold) Typeface.BOLD else Typeface.NORMAL,
                )
                cellTextPaint.textAlign = if (cell.alignLeft) Paint.Align.LEFT else Paint.Align.CENTER
                val x = if (cell.alignLeft) left + 10f else left + w / 2f
                val baseline = verticalCenterBaseline(yTop, rowHeight, cellTextPaint)
                canvas.drawText(cell.text, x, baseline, cellTextPaint)
            }

            // Horizontal row separator
            canvas.drawLine(MARGIN_X, yTop, MARGIN_X + contentWidth, yTop, gridPaint)
        }

        // Vertical column separators
        for (i in 1 until cols.size) {
            val x = colLefts[i]
            canvas.drawLine(x, tableTop, x, tableTop + tableHeight, gridPaint)
        }

        // Crisp outer table frame
        canvas.drawRect(MARGIN_X, tableTop, MARGIN_X + contentWidth, tableTop + tableHeight, outerBorderPaint)

        // Legend & Footer below table
        val legendY = (tableTop + tableHeight + 24f).coerceAtMost(PAGE_HEIGHT - 32f)
        val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        var lx = MARGIN_X
        fun drawLegendItem(dotColor: Int, label: String) {
            fillPaint.color = dotColor
            canvas.drawCircle(lx + 4f, legendY - 3f, 3.5f, fillPaint)
            legendPaint.color = dotColor
            canvas.drawText(label, lx + 12f, legendY, legendPaint)
            lx += legendPaint.measureText(label) + 26f
        }
        drawLegendItem(COLOR_AMBER_BROWN, "Vàng nâu: Mục tiêu & Tỷ lệ Đạt %")
        drawLegendItem(COLOR_EMERALD_DARK, "Xanh đậm: Trung bình kỳ (${report.avgColumnHeader})")
        drawLegendItem(COLOR_RED_BOLD, "Đỏ đậm: Chênh lệch còn thiếu so với mục tiêu")

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK_TERTIARY
            textSize = 9f
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(
            "Điểm Danh Tân Phú — Báo cáo định dạng A4 ngang sẵn sàng in và chia sẻ qua Zalo",
            MARGIN_X,
            PAGE_HEIGHT - 16f,
            footerPaint,
        )
    }

    private fun verticalCenterBaseline(top: Float, height: Float, paint: Paint): Float {
        val fm = paint.fontMetrics
        return top + height / 2f - (fm.ascent + fm.descent) / 2f
    }

    /**
     * Opens Android's native Print / "Save as PDF" dialog pre-configured to A4 Landscape.
     */
    fun launchSystemPrintDialog(context: Context, result: PdfExportResult) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(result.fileName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?,
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Không thể ghi file PDF")
                    return
                }
                try {
                    FileInputStream(result.file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(result.reportTitle, adapter, attrs)
    }
}
