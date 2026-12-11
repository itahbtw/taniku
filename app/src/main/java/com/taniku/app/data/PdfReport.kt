package com.taniku.app.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LaporanModel(
    val komoditas: String,
    val lahanNama: String,
    val tglMulai: String,
    val tglSelesai: String?,
    val pendapatanRows: List<Pair<String, Double>>,
    val totalPendapatan: Double,
    val biayaRows: List<Pair<String, Double>>,
    val totalBiaya: Double,
    val nilaiSaprotan: Double = 0.0,
    val laba: Double,
)

/** Membuat laporan laba-rugi sebagai PDF native lalu mengirimnya ke dialog cetak Android. */
object PdfReport {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f

    fun build(context: Context, model: LaporanModel): File {
        val document = PdfDocument()
        val title = Paint().apply {
            color = Color.BLACK
            textSize = 17f
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        val heading = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            isAntiAlias = true
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        val body = Paint().apply {
            color = Color.BLACK
            textSize = 10.5f
            isAntiAlias = true
        }
        val bodyBold = Paint(body).apply {
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        val muted = Paint(body).apply { color = Color.rgb(110, 110, 110) }
        val small = Paint(body).apply { textSize = 9f }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas: Canvas = page.canvas
        var y = MARGIN + 14f

        fun newPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN + 14f
        }

        fun ensureSpace(height: Float) {
            if (y + height > PAGE_HEIGHT - MARGIN - 20f) newPage()
        }

        fun drawWrapped(text: String, paint: Paint, x: Float, maxWidth: Float): Float {
            var remaining = text
            var lineY = y
            while (remaining.isNotEmpty()) {
                var cut = remaining.length
                while (cut > 0 && paint.measureText(remaining.substring(0, cut)) > maxWidth) cut--
                if (cut == 0) cut = 1
                canvas.drawText(remaining.substring(0, cut), x, lineY, paint)
                remaining = remaining.substring(cut).trimStart()
                lineY += paint.textSize + 3f
            }
            return lineY
        }

        fun drawRow(label: String, value: String, paint: Paint = body, valuePaint: Paint = body) {
            ensureSpace(16f)
            val valueWidth = 130f
            val baseline = y
            val labelEnd = drawWrapped(label, paint, MARGIN + 8f, PAGE_WIDTH - 2 * MARGIN - valueWidth)
            canvas.drawText(value, PAGE_WIDTH - MARGIN, baseline, Paint(valuePaint).apply {
                textAlign = Paint.Align.RIGHT
            })
            y = kotlin.math.max(labelEnd, baseline + paint.textSize + 3f) + 3f
        }

        // ===== Header =====
        canvas.drawText("LAPORAN LABA-RUGI", PAGE_WIDTH / 2f, y, title)
        y += 22f
        canvas.drawText(
            "${model.komoditas} · ${model.lahanNama}",
            PAGE_WIDTH / 2f,
            y,
            Paint(bodyBold).apply { textAlign = Paint.Align.CENTER },
        )
        y += 15f
        canvas.drawText(
            "Musim ${model.tglMulai.take(4)} · ${formatTanggal(model.tglMulai)} s.d. ${model.tglSelesai?.let { formatTanggal(it) } ?: "sekarang"}",
            PAGE_WIDTH / 2f,
            y,
            Paint(small).apply { textAlign = Paint.Align.CENTER },
        )
        y += 10f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, Paint().apply { strokeWidth = 1.2f })
        y += 20f

        // ===== Pendapatan =====
        canvas.drawText("PENDAPATAN", MARGIN, y, heading)
        y += 16f
        if (model.pendapatanRows.isEmpty()) {
            drawRow("Belum ada penjualan", "Rp 0", muted)
        } else {
            model.pendapatanRows.forEach { (label, value) -> drawRow(label, formatRupiah(value)) }
        }
        drawRow("Total Pendapatan", formatRupiah(model.totalPendapatan), bodyBold, bodyBold)
        y += 14f

        // ===== Biaya =====
        canvas.drawText("BIAYA PRODUKSI", MARGIN, y, heading)
        y += 16f
        if (model.biayaRows.isEmpty()) {
            drawRow("Belum ada biaya", "Rp 0", muted)
        } else {
            model.biayaRows.forEach { (label, value) -> drawRow(label, formatRupiah(value)) }
        }
        drawRow("Total Biaya", formatRupiah(model.totalBiaya), bodyBold, bodyBold)
        if (model.nilaiSaprotan > 0) {
            drawRow("Nilai pemakaian saprotan (estimasi)", formatRupiah(model.nilaiSaprotan))
            drawRow("  (bukan pengeluaran tunai periode ini)", "", muted)
        }
        y += 24f

        // ===== Laba / rugi =====
        ensureSpace(60f)
        val box = android.graphics.RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 48f)
        canvas.drawRect(box, Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        })
        canvas.drawText(
            if (model.laba >= 0) "LABA BERSIH" else "RUGI",
            PAGE_WIDTH / 2f,
            y + 17f,
            Paint(heading).apply { textAlign = Paint.Align.CENTER },
        )
        canvas.drawText(
            formatRupiah(model.laba),
            PAGE_WIDTH / 2f,
            y + 38f,
            Paint(bodyBold).apply {
                textSize = 15f
                textAlign = Paint.Align.CENTER
            },
        )
        y += 70f

        // ===== Footer =====
        ensureSpace(20f)
        canvas.drawText(
            "Dicetak: " + SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("id-ID")).format(Date()),
            MARGIN,
            PAGE_HEIGHT - MARGIN / 2,
            Paint(small).apply { textAlign = Paint.Align.LEFT },
        )
        if (pageNumber > 1) {
            canvas.drawText(
                "Halaman $pageNumber",
                PAGE_WIDTH - MARGIN,
                PAGE_HEIGHT - MARGIN / 2,
                Paint(small).apply { textAlign = Paint.Align.RIGHT },
            )
        }

        document.finishPage(page)
        val file = File(context.cacheDir, "laporan-taniku.pdf")
        FileOutputStream(file).use { out -> document.writeTo(out) }
        document.close()
        return file
    }

    fun print(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }
}
