package com.aiyu.worth.ui.export

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.math.BigDecimal
import java.math.RoundingMode

/** ARGB colors of a PDF, filled from the theme at the call site (no raw colors here). */
class PdfPalette(
    val page: Int,
    val card: Int,
    val ink: Int,
    val inkMuted: Int,
    val outline: Int,
    val headerFill: Int,
    val headerText: Int,
    val zebra: Int,
    val accent: Int,
    val onAccent: Int,
    val income: Int,
    val spend: Int,
    val emi: Int,
)

/** One table column; [weight] is its share of the table width. */
class PdfCol(val header: String, val weight: Float, val right: Boolean = false)

/** One tile of a KPI grid. [valueColor] is a tone: the value also carries a sign or glyph, never color alone. */
class PdfKpi(val label: String, val value: String, val sub: String? = null, val valueColor: Int? = null)

/** One bar of a share list. */
class PdfBar(val label: String, val value: String, val fraction: Float, val share: String, val color: Int)

internal const val PAGE_W = 595
internal const val PAGE_H = 842
internal const val MARGIN = 36f
internal const val CONTENT_W = PAGE_W - 2 * MARGIN
private const val FOOTER_Y = 824f
internal const val BOTTOM = 806f

/**
 * Cursor-based page builder over [PdfDocument]: [y] runs down the page, [ensure] starts a new page when a block does
 * not fit. [totalPages] is 0 on the counting pass and the real count on the drawing pass (footer "n / total").
 */
internal class PdfKit(
    private val doc: PdfDocument,
    val pal: PdfPalette,
    private val footer: String,
    private val pageOf: (Int, Int) -> String,
    private val continued: String,
    private val totalPages: Int,
) {
    var y = MARGIN
        private set
    var pageNo = 0
        private set
    private var page: PdfDocument.Page? = null
    lateinit var canvas: Canvas
        private set

    private val paints = HashMap<Triple<Int, Boolean, Int>, Paint>()

    fun paint(size: Float, bold: Boolean = false, color: Int = pal.ink): Paint = paints.getOrPut(Triple(size.toBits(), bold, color)) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.6f }

    fun rect(l: Float, t: Float, r: Float, b: Float, color: Int, radius: Float = 0f) {
        fill.color = color
        if (radius > 0f) canvas.drawRoundRect(RectF(l, t, r, b), radius, radius, fill) else canvas.drawRect(l, t, r, b, fill)
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int = pal.outline) {
        stroke.color = color
        canvas.drawLine(x1, y1, x2, y2, stroke)
    }

    fun newPage() {
        finishPage()
        pageNo += 1
        val p = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
        page = p
        canvas = p.canvas
        canvas.drawColor(pal.page)
        y = MARGIN
    }

    fun finish() = finishPage()

    private fun finishPage() {
        val p = page ?: return
        line(MARGIN, FOOTER_Y - 10f, PAGE_W - MARGIN, FOOTER_Y - 10f)
        val f = paint(8f, color = pal.inkMuted)
        canvas.drawText(ellipsize(footer, f, CONTENT_W - 80f), MARGIN, FOOTER_Y, f)
        val n = pageOf(pageNo, totalPages)
        canvas.drawText(n, PAGE_W - MARGIN - f.measureText(n), FOOTER_Y, f)
        doc.finishPage(p)
        page = null
    }

    /** Starts a new page when [h] does not fit; true when it did. */
    fun ensure(h: Float): Boolean {
        if (y + h <= BOTTOM) return false
        newPage()
        return true
    }

    fun gap(h: Float) { y += h }

    fun ellipsize(s: String, p: Paint, maxW: Float): String {
        if (p.measureText(s) <= maxW) return s
        val n = p.breakText(s, true, (maxW - p.measureText("…")).coerceAtLeast(0f), null)
        return s.take(n).trimEnd() + "…"
    }

    /** Text with its baseline [baseline] below the cursor; the cursor moves by [advance]. */
    fun text(s: String, x: Float, p: Paint, maxW: Float = CONTENT_W, right: Boolean = false, baseline: Float = p.textSize) {
        val t = ellipsize(s, p, maxW)
        canvas.drawText(t, if (right) x + maxW - p.measureText(t) else x, y + baseline, p)
    }

    fun heading(s: String, size: Float = 13f) {
        ensure(size + 22f)
        text(s, MARGIN, paint(size, true))
        y += size + 4f
        line(MARGIN, y, MARGIN + CONTENT_W, y, pal.accent)
        y += 8f
    }

    /** Full-width colored band with a title on the left and an optional value on the right. */
    fun banner(title: String, trailing: String?, sub: String?) {
        ensure(60f)
        rect(MARGIN, y, MARGIN + CONTENT_W, y + 50f, pal.accent, 10f)
        val t = paint(18f, true, pal.onAccent)
        canvas.drawText(title, MARGIN + 14f, y + 24f, t)
        if (sub != null) canvas.drawText(ellipsize(sub, paint(9f, color = pal.onAccent), CONTENT_W - 28f), MARGIN + 14f, y + 40f, paint(9f, color = pal.onAccent))
        if (trailing != null) {
            val p = paint(13f, true, pal.onAccent)
            canvas.drawText(trailing, MARGIN + CONTENT_W - 14f - p.measureText(trailing), y + 24f, p)
        }
        y += 62f
    }

    /** Tiles in a grid, [perRow] per line. */
    fun kpis(items: List<PdfKpi>, perRow: Int = 3) {
        val gapX = 8f
        val w = (CONTENT_W - gapX * (perRow - 1)) / perRow
        val h = 52f
        items.chunked(perRow).forEach { row ->
            ensure(h + 8f)
            row.forEachIndexed { i, k ->
                val x = MARGIN + i * (w + gapX)
                rect(x, y, x + w, y + h, pal.card, 8f)
                canvas.drawText(ellipsize(k.label, paint(8f, color = pal.inkMuted), w - 16f), x + 8f, y + 14f, paint(8f, color = pal.inkMuted))
                val vp = paint(14f, true, k.valueColor ?: pal.ink)
                canvas.drawText(ellipsize(k.value, vp, w - 16f), x + 8f, y + 33f, vp)
                if (k.sub != null) canvas.drawText(ellipsize(k.sub, paint(7.5f, color = pal.inkMuted), w - 16f), x + 8f, y + 46f, paint(7.5f, color = pal.inkMuted))
            }
            y += h + 8f
        }
    }

    /**
     * Table with a filled header row, zebra rows and right-aligned money columns. A table that runs past the page
     * continues on the next one: the header repeats and the title gets the [continued] marker.
     */
    fun table(title: String, cols: List<PdfCol>, rows: List<List<String>>, empty: String, total: List<String>? = null) {
        val rowH = 15f
        val totalW = cols.sumOf { it.weight.toDouble() }.toFloat()
        val widths = cols.map { it.weight / totalW * CONTENT_W }
        val xs = widths.runningFold(MARGIN) { acc, w -> acc + w }
        val body = paint(8.5f)
        val bold = paint(8.5f, true)

        fun head(cont: Boolean) {
            text(if (cont) "$title · $continued" else title, MARGIN, paint(11f, true))
            y += 16f
            rect(MARGIN, y, MARGIN + CONTENT_W, y + rowH + 1f, pal.headerFill, 3f)
            val hp = paint(8f, true, pal.headerText)
            cols.forEachIndexed { i, c ->
                val h = ellipsize(c.header, hp, widths[i] - 8f)
                canvas.drawText(h, if (c.right) xs[i] + widths[i] - 4f - hp.measureText(h) else xs[i] + 4f, y + 11f, hp)
            }
            y += rowH + 1f
        }

        fun row(cells: List<String>, idx: Int, p: Paint, shade: Boolean) {
            if (shade && idx % 2 == 1) rect(MARGIN, y, MARGIN + CONTENT_W, y + rowH, pal.zebra)
            cols.forEachIndexed { i, c ->
                val s = ellipsize(cells.getOrElse(i) { "" }, p, widths[i] - 8f)
                canvas.drawText(s, if (c.right) xs[i] + widths[i] - 4f - p.measureText(s) else xs[i] + 4f, y + 10.5f, p)
            }
            y += rowH
        }

        ensure(16f + rowH + 1f + rowH * minOf(2, maxOf(1, rows.size)))
        head(false)
        if (rows.isEmpty()) {
            text(empty, MARGIN + 4f, paint(8.5f, color = pal.inkMuted), baseline = 10.5f)
            y += rowH
        }
        rows.forEachIndexed { i, r ->
            if (y + rowH > BOTTOM) { newPage(); head(true) }
            row(r, i, body, true)
        }
        if (total != null) {
            if (y + rowH + 2f > BOTTOM) { newPage(); head(true) }
            line(MARGIN, y, MARGIN + CONTENT_W, y, pal.ink)
            y += 1f
            row(total, 0, bold, false)
        }
        y += 14f
    }

    /** Label, value, bar and share per line. */
    fun bars(title: String, items: List<PdfBar>, empty: String) {
        val rowH = 17f
        ensure(24f + rowH * minOf(3, maxOf(1, items.size)))
        text(title, MARGIN, paint(11f, true))
        y += 16f
        if (items.isEmpty()) {
            text(empty, MARGIN + 4f, paint(8.5f, color = pal.inkMuted), baseline = 10.5f)
            y += rowH + 14f
            return
        }
        val labelW = 120f
        val valueW = 80f
        val shareW = 36f
        val barX = MARGIN + labelW
        val barW = CONTENT_W - labelW - valueW - shareW - 12f
        items.forEach { b ->
            if (y + rowH > BOTTOM) { newPage(); text("$title · $continued", MARGIN, paint(11f, true)); y += 16f }
            canvas.drawText(ellipsize(b.label, paint(8.5f), labelW - 6f), MARGIN + 2f, y + 10.5f, paint(8.5f))
            rect(barX, y + 3f, barX + barW, y + 11f, pal.zebra, 4f)
            rect(barX, y + 3f, barX + maxOf(2f, barW * b.fraction.coerceIn(0f, 1f)), y + 11f, b.color, 4f)
            val vp = paint(8.5f)
            val vs = ellipsize(b.value, vp, valueW)
            canvas.drawText(vs, barX + barW + 6f + valueW - vp.measureText(vs), y + 10.5f, vp)
            val sp = paint(8.5f, true)
            canvas.drawText(b.share, MARGIN + CONTENT_W - sp.measureText(b.share), y + 10.5f, sp)
            y += rowH
        }
        y += 14f
    }

    /** Grouped vertical bars, one group per label, one bar per series; [axis] formats the y-axis ticks. */
    fun groupedBars(title: String, labels: List<String>, series: List<Pair<String, Int>>, values: List<List<Long>>, axis: (Long) -> String) {
        val h = 150f
        ensure(h + 50f)
        text(title, MARGIN, paint(11f, true))
        y += 16f
        // Legend: swatch plus name, so series never rely on color alone.
        var lx = MARGIN
        series.forEach { (name, color) ->
            rect(lx, y + 1f, lx + 8f, y + 9f, color, 2f)
            canvas.drawText(name, lx + 12f, y + 9f, paint(8f))
            lx += 12f + paint(8f).measureText(name) + 16f
        }
        y += 18f
        val left = MARGIN + 38f
        val plotW = CONTENT_W - 38f
        val top = y
        val bottom = y + h - 16f
        val max = values.flatten().maxOrNull()?.coerceAtLeast(1L) ?: 1L
        for (i in 0..4) {
            val gy = bottom - (bottom - top) * i / 4f
            line(left, gy, left + plotW, gy, if (i == 0) pal.ink else pal.outline)
            val ap = paint(7f, color = pal.inkMuted)
            val s = axis(max * i / 4)
            canvas.drawText(s, left - 4f - ap.measureText(s), gy + 2.5f, ap)
        }
        val n = labels.size.coerceAtLeast(1)
        val groupW = plotW / n
        val barW = (groupW * 0.8f / series.size).coerceAtMost(14f)
        val step = ((n + 11) / 12).coerceAtLeast(1)
        labels.forEachIndexed { g, label ->
            val gx = left + g * groupW + (groupW - barW * series.size) / 2f
            series.forEachIndexed { s, (_, color) ->
                val v = values[s].getOrElse(g) { 0L }.coerceAtLeast(0L)
                val bh = (bottom - top) * v / max
                if (bh > 0f) rect(gx + s * barW, bottom - bh, gx + (s + 1) * barW - 0.8f, bottom, color)
            }
            if (g % step == 0) {
                val lp = paint(7f, color = pal.inkMuted)
                val t = ellipsize(label, lp, groupW * step)
                canvas.drawText(t, left + g * groupW + (groupW - lp.measureText(t)) / 2f, bottom + 10f, lp)
            }
        }
        y += h + 8f
    }
}

/** Plain-text money for the PDF: grouped thousands (lakh grouping for INR), symbol in front, "-" for negatives. */
internal class PdfMoney(private val code: String, private val digits: Int, private val symbol: String, val short: (Long) -> String) {
    private val indian = code == "INR"

    fun format(minor: Long, signed: Boolean = false): String {
        val d = BigDecimal.valueOf(minor, digits).abs().setScale(digits, RoundingMode.HALF_UP).toPlainString()
        val whole = d.substringBefore('.')
        val frac = if ('.' in d) "." + d.substringAfter('.') else ""
        val sign = when { minor < 0 -> "-"; signed && minor > 0 -> "+"; else -> "" }
        return sign + symbol + group(whole) + frac
    }

    private fun group(s: String): String {
        if (s.length <= 3) return s
        val head = s.dropLast(3)
        val tail = s.takeLast(3)
        val size = if (indian) 2 else 3
        return head.reversed().chunked(size).joinToString(",").reversed() + "," + tail
    }
}

/** 1250 bps -> "12.5%". */
internal fun pct(bps: Long): String = BigDecimal.valueOf(bps, 2).setScale(1, RoundingMode.HALF_UP).toPlainString() + "%"
