package ae.sayyara.app.platform

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream

/** Pre-formatted, localised content of a period report. */
data class PeriodReport(
    val title: String,
    val subtitle: String,
    val generated: String,
    val summary: List<Pair<String, String>>,
    val categoryHeader: Triple<String, String, String>,
    val categories: List<Triple<String, String, String>>,
    val monthHeader: List<String>,
    val months: List<List<String>>,
    val footer: String,
    val rtl: Boolean,
)

/** Renders a [PeriodReport] as an A4 PDF with plain vector text (no bitmaps, small files). */
object PeriodReportPdf {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 40f
    private const val PRIMARY = 0xFF0A5C5A.toInt()
    private const val MUTED = 0xFF5A6568.toInt()
    private const val HAIRLINE = 0xFFE5E0D5.toInt()

    fun write(report: PeriodReport, out: OutputStream) {
        val doc = PdfDocument()
        val w = Writer(doc, report.rtl)
        try {
            w.text(report.title, 22f, bold = true, color = PRIMARY)
            w.text(report.subtitle, 12f, color = MUTED)
            w.text(report.generated, 9f, color = MUTED)
            w.gap(14f)

            report.summary.chunked(2).forEach { pair ->
                w.columns(pair.flatMap { listOf(it.first, it.second) }, 11f, boldIndexes = setOf(1, 3))
            }
            w.gap(12f)

            w.section(report.categoryHeader.first)
            w.columns(listOf("", report.categoryHeader.second, report.categoryHeader.third), 9f, color = MUTED)
            report.categories.forEach { w.columns(listOf(it.first, it.second, it.third), 11f) }
            w.gap(12f)

            w.section(report.monthHeader.first())
            w.columns(report.monthHeader.drop(1), 9f, color = MUTED)
            report.months.forEach { w.columns(it, 10f) }
            w.gap(16f)
            w.text(report.footer, 8f, color = MUTED)
        } finally {
            w.finish()
        }
        doc.writeTo(out)
        doc.close()
    }

    private class Writer(private val doc: PdfDocument, private val rtl: Boolean) {
        private var pageNo = 0
        private var page: PdfDocument.Page? = null
        private var y = 0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        init {
            newPage()
        }

        private fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            y = MARGIN
        }

        private fun ensure(h: Float) {
            if (y + h > PAGE_H - MARGIN) newPage()
        }

        private fun style(size: Float, bold: Boolean, color: Int) {
            paint.textSize = size
            paint.color = color
            paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        fun text(s: String, size: Float, bold: Boolean = false, color: Int = Color.BLACK) {
            style(size, bold, color)
            val width = PAGE_W - 2 * MARGIN
            val words = s.split(' ')
            var line = ""
            val lines = mutableListOf<String>()
            for (word in words) {
                val next = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(next) > width && line.isNotEmpty()) {
                    lines += line
                    line = word
                } else {
                    line = next
                }
            }
            if (line.isNotEmpty()) lines += line
            for (l in lines) {
                ensure(size * 1.4f)
                y += size * 1.2f
                paint.textAlign = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT
                page!!.canvas.drawText(l, if (rtl) PAGE_W - MARGIN else MARGIN, y, paint)
                y += size * 0.2f
            }
        }

        fun section(title: String) {
            ensure(30f)
            text(title, 13f, bold = true, color = PRIMARY)
            y += 4f
            paint.color = HAIRLINE
            paint.strokeWidth = 1f
            page!!.canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, paint)
            y += 4f
        }

        /** First column takes 40%, the rest share the remaining width; numbers align to the end. */
        fun columns(cells: List<String>, size: Float, color: Int = Color.BLACK, boldIndexes: Set<Int> = emptySet()) {
            if (cells.isEmpty()) return
            ensure(size * 1.8f)
            y += size * 1.3f
            val width = PAGE_W - 2 * MARGIN
            val first = if (cells.size == 4) width / 4 else width * 0.4f
            val rest = if (cells.size > 1) (width - first) / (cells.size - 1) else 0f
            cells.forEachIndexed { i, cell ->
                style(size, i in boldIndexes, color)
                val start = if (i == 0) 0f else first + rest * (i - 1)
                val end = if (i == 0) first else first + rest * i
                val alignEnd = i > 0 && cells.size != 4 || cells.size == 4 && i % 2 == 1
                // Map logical start/end to page x, mirrored for right-to-left.
                val (x, align) = if (!rtl) {
                    if (alignEnd) (MARGIN + end - 6f) to Paint.Align.RIGHT else (MARGIN + start) to Paint.Align.LEFT
                } else {
                    if (alignEnd) (PAGE_W - MARGIN - end + 6f) to Paint.Align.LEFT else (PAGE_W - MARGIN - start) to Paint.Align.RIGHT
                }
                paint.textAlign = align
                page!!.canvas.drawText(ellipsize(cell, (end - start) - 8f), x, y, paint)
            }
            y += size * 0.5f
        }

        private fun ellipsize(s: String, max: Float): String {
            if (paint.measureText(s) <= max) return s
            var t = s
            while (t.isNotEmpty() && paint.measureText("$t…") > max) t = t.dropLast(1)
            return "$t…"
        }

        fun gap(h: Float) {
            y += h
        }

        fun finish() {
            page?.let { doc.finishPage(it) }
            page = null
        }
    }
}
