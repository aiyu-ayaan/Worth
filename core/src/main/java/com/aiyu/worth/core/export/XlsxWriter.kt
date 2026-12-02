package com.aiyu.worth.core.export

import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.util.TreeMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Writes [report] as an .xlsx workbook: Summary, Categories, Loans, Subscriptions, Vault, then one sheet per month.
 * Hand-written SpreadsheetML (inline strings, no sharedStrings). Money cells are numbers built from minor units with
 * BigDecimal; totals are formulas with cached values, and the workbook recalculates on load. The stream is left open.
 */
fun writeXlsx(report: ExportReport, labels: ExportLabels, out: OutputStream) {
    XlsxBuilder(report, labels).write(out)
}

private sealed interface Cell {
    data class Text(val s: String) : Cell
    data class Num(val v: String) : Cell
    data class Fml(val f: String, val cached: String?, val isText: Boolean = false) : Cell
    object Blank : Cell
}

private enum class K(val fmt: Int, val h: String?, val wrap: Boolean) {
    TEXT(0, null, false), WRAP(0, null, true), MONEY(164, null, false), DATE(165, "center", false),
    PCT(166, null, false), RATE(10, null, false), INT(1, "center", false),
}

private class Col(val header: String, val kind: K)

private class Table(val header: Int, val first: Int, val last: Int, val totalRow: Int, val cells: List<List<Cell>>, val cols: List<Col>)

private class Sheet(val name: String, val widths: List<Double>) {
    val rows = TreeMap<Int, TreeMap<Int, Pair<Cell, Int>>>()
    val heights = HashMap<Int, Int>()
    var freezeRows = 0
    var freezeCols = 0
    var filter: String? = null
    var filterAbs: String? = null
    var printTitleRow: Int? = null
    /** (sqref, "bar" | "scale") */
    val conditional = ArrayList<Pair<String, String>>()

    fun put(r: Int, c: Int, cell: Cell, style: Int) {
        rows.getOrPut(r) { TreeMap() }[c] = cell to style
    }

    fun setFilter(c1: Int, r1: Int, c2: Int, r2: Int) {
        filter = "${colName(c1)}$r1:${colName(c2)}$r2"
        filterAbs = "\$${colName(c1)}\$$r1:\$${colName(c2)}\$$r2"
    }
}

private const val F_NORMAL = 0
private const val F_BOLD = 1
private const val F_HEADER = 2
private const val F_TITLE = 3
private const val F_SUB = 4
private const val F_SECTION = 5
private const val F_MUTED = 6

private const val FILL_NONE = 0
private const val FILL_HEADER = 2
private const val FILL_ZEBRA = 3
private const val FILL_BANNER = 4
private const val FILL_SECTION = 5
private const val FILL_TOTAL = 6

private const val B_NONE = 0
private const val B_THIN = 1
private const val B_TOTAL = 2

private fun colName(n: Int): String {
    var x = n
    val sb = StringBuilder()
    while (x > 0) { val rem = (x - 1) % 26; sb.append('A' + rem); x = (x - 1) / 26 }
    return sb.reverse().toString()
}

/** XML-safe text: escapes markup, drops characters XML 1.0 forbids (control characters, lone surrogates, U+FFFE/F). */
private fun esc(s: String): String {
    val sb = StringBuilder(s.length + 16)
    var i = 0
    while (i < s.length) {
        val ch = s[i]
        when {
            ch == '&' -> sb.append("&amp;")
            ch == '<' -> sb.append("&lt;")
            ch == '>' -> sb.append("&gt;")
            ch == '"' -> sb.append("&quot;")
            ch == '\n' || ch == '\t' -> sb.append(ch)
            ch < ' ' -> Unit
            Character.isHighSurrogate(ch) -> if (i + 1 < s.length && Character.isLowSurrogate(s[i + 1])) { sb.append(ch).append(s[i + 1]); i++ }
            Character.isLowSurrogate(ch) -> Unit
            ch == '￾' || ch == '￿' -> Unit
            else -> sb.append(ch)
        }
        i++
    }
    return sb.toString()
}

private class Styles(private val symbol: String, private val fractionDigits: Int) {
    private val xfs = ArrayList<String>()
    private val index = HashMap<String, Int>()

    init { xf(0, 0, 0, 0, null, false, null) }

    private fun xf(font: Int, fill: Int, border: Int, fmt: Int, h: String?, wrap: Boolean, v: String?): Int {
        val align = if (h != null || wrap || v != null) {
            "<alignment" + (h?.let { " horizontal=\"$it\"" } ?: "") + (v?.let { " vertical=\"$it\"" } ?: "") + (if (wrap) " wrapText=\"1\"" else "") + "/>"
        } else null
        val s = "<xf numFmtId=\"$fmt\" fontId=\"$font\" fillId=\"$fill\" borderId=\"$border\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\"" +
            (if (align != null) " applyAlignment=\"1\">$align</xf>" else "/>")
        return index.getOrPut(s) { xfs.add(s); xfs.size - 1 }
    }

    fun body(k: K, zebra: Boolean) = xf(F_NORMAL, if (zebra) FILL_ZEBRA else FILL_NONE, B_THIN, k.fmt, k.h, k.wrap, "top")
    fun muted(zebra: Boolean) = xf(F_MUTED, if (zebra) FILL_ZEBRA else FILL_NONE, B_THIN, 0, null, false, "top")
    fun label(zebra: Boolean) = xf(F_BOLD, if (zebra) FILL_ZEBRA else FILL_NONE, B_THIN, 0, null, false, "top")
    fun total(k: K) = xf(F_BOLD, FILL_TOTAL, B_TOTAL, k.fmt, k.h, false, "center")
    fun header() = xf(F_HEADER, FILL_HEADER, B_THIN, 0, "center", true, "center")
    fun band() = xf(F_SECTION, FILL_SECTION, B_NONE, 0, null, false, "center")
    fun bannerTitle() = xf(F_TITLE, FILL_BANNER, B_NONE, 0, null, false, "center")
    fun bannerSub() = xf(F_SUB, FILL_BANNER, B_NONE, 0, null, false, "center")

    private fun moneyFormat(): String {
        val sym = symbol.replace("\"", "")
        val digits = "#,##0" + if (fractionDigits > 0) "." + "0".repeat(fractionDigits) else ""
        val q = if (sym.isEmpty()) "" else "\"$sym\""
        return "$q$digits;-$q$digits"
    }

    fun xml(): String {
        val fonts = listOf(
            font(false, false, 11, "FF1F2937"), font(true, false, 11, "FF1F2937"), font(true, false, 11, "FFFFFFFF"),
            font(true, false, 18, "FFFFFFFF"), font(false, true, 10, "FFC9D6E8"), font(true, false, 12, "FF0F2A47"),
            font(false, true, 10, "FF6B7280"),
        )
        val fills = listOf(
            "<fill><patternFill patternType=\"none\"/></fill>", "<fill><patternFill patternType=\"gray125\"/></fill>",
            solid("FF1F3A5F"), solid("FFF3F6FA"), solid("FF0F2A47"), solid("FFDCE6F1"), solid("FFE8EEF5"),
        )
        val thin = "<color rgb=\"FFBFC8D4\"/>"
        val borders = listOf(
            "<border><left/><right/><top/><bottom/><diagonal/></border>",
            "<border><left style=\"thin\">$thin</left><right style=\"thin\">$thin</right><top style=\"thin\">$thin</top><bottom style=\"thin\">$thin</bottom><diagonal/></border>",
            "<border><left style=\"thin\">$thin</left><right style=\"thin\">$thin</right><top style=\"medium\"><color rgb=\"FF1F3A5F\"/></top><bottom style=\"thin\">$thin</bottom><diagonal/></border>",
        )
        return buildString {
            append(XML_DECL)
            append("<styleSheet xmlns=\"$NS_MAIN\">")
            append("<numFmts count=\"3\">")
            append("<numFmt numFmtId=\"164\" formatCode=\"${esc(moneyFormat())}\"/>")
            append("<numFmt numFmtId=\"165\" formatCode=\"dd\\-mmm\\-yyyy\"/>")
            append("<numFmt numFmtId=\"166\" formatCode=\"0.0%\"/>")
            append("</numFmts>")
            append("<fonts count=\"${fonts.size}\">").append(fonts.joinToString("")).append("</fonts>")
            append("<fills count=\"${fills.size}\">").append(fills.joinToString("")).append("</fills>")
            append("<borders count=\"${borders.size}\">").append(borders.joinToString("")).append("</borders>")
            append("<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>")
            append("<cellXfs count=\"${xfs.size}\">").append(xfs.joinToString("")).append("</cellXfs>")
            append("<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>")
            append("</styleSheet>")
        }
    }

    private fun font(bold: Boolean, italic: Boolean, size: Int, rgb: String) =
        "<font>" + (if (bold) "<b/>" else "") + (if (italic) "<i/>" else "") + "<sz val=\"$size\"/><color rgb=\"$rgb\"/><name val=\"Calibri\"/><family val=\"2\"/></font>"

    private fun solid(rgb: String) = "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"$rgb\"/><bgColor indexed=\"64\"/></patternFill></fill>"
}

private const val XML_DECL = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
private const val NS_MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
private const val NS_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val REL_BASE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

private class XlsxBuilder(val r: ExportReport, val l: ExportLabels) {
    private val fd = r.fractionDigits
    private val st = Styles(r.currencySymbol, fd)
    private val usedNames = HashSet<String>()

    private fun money(minor: Long): String = BigDecimal.valueOf(minor, fd).toPlainString()
    private fun mNum(minor: Long) = Cell.Num(money(minor))
    private fun date(d: LocalDate) = Cell.Num((d.toEpochDay() + 25569).toString())
    private fun dateOrBlank(d: LocalDate?) = if (d == null) Cell.Blank else date(d)
    private fun frac(bps: Long) = BigDecimal.valueOf(bps, 4).toPlainString()
    private fun plain(b: BigDecimal) = b.stripTrailingZeros().toPlainString()
    private fun ratio(n: BigDecimal, d: BigDecimal) = if (d.signum() > 0) plain(n.divide(d, 8, RoundingMode.HALF_UP)) else "0"
    private fun ratio(n: Long, d: Long) = ratio(BigDecimal.valueOf(n), BigDecimal.valueOf(d))

    private fun sheetName(raw: String): String {
        val clean = raw.map { if (it in "[]:*?/\\" || it.isISOControl()) ' ' else it }.joinToString("").trim().trim('\'').ifEmpty { "Sheet" }
        val base = clean.take(31).trim().trim('\'').ifEmpty { "Sheet" }
        var name = base
        var n = 2
        while (!usedNames.add(name.lowercase())) {
            val suffix = " ($n)"
            name = base.take(31 - suffix.length) + suffix
            n++
        }
        return name
    }

    private fun quote(name: String) = "'" + name.replace("'", "''") + "'"

    // ---- layout helpers ----

    private fun banner(sh: Sheet, title: String, sub: String, ncols: Int) {
        for (c in 1..ncols) { sh.put(1, c, Cell.Blank, st.bannerTitle()); sh.put(2, c, Cell.Blank, st.bannerSub()) }
        sh.put(1, 1, Cell.Text(title), st.bannerTitle())
        sh.put(2, 1, Cell.Text(sub), st.bannerSub())
        sh.heights[1] = 32
        sh.heights[2] = 20
    }

    private fun subtitle(withPeriod: Boolean): String {
        val gen = l.generatedOn(l.formatDate(r.generatedAt))
        return if (withPeriod) l.period(r.from, r.to) + "  |  " + gen else gen
    }

    private fun band(sh: Sheet, row: Int, text: String, ncols: Int) {
        for (c in 1..ncols) sh.put(row, c, Cell.Blank, st.band())
        sh.put(row, 1, Cell.Text(text), st.band())
        sh.heights[row] = 22
    }

    private fun table(sh: Sheet, header: Int, cols: List<Col>, emptyAt: Int, items: Int, row: (i: Int, r: Int) -> List<Cell>): Table {
        cols.forEachIndexed { c, col -> sh.put(header, c + 1, Cell.Text(col.header), st.header()) }
        sh.heights[header] = 30
        val count = maxOf(items, 1)
        val cells = ArrayList<List<Cell>>()
        for (i in 0 until count) {
            val rr = header + 1 + i
            val zebra = i % 2 == 1
            val rowCells = if (items == 0) cols.indices.map { if (it == emptyAt) Cell.Text(l.emptyTable) else Cell.Blank } else row(i, rr)
            rowCells.forEachIndexed { c, cell ->
                sh.put(rr, c + 1, cell, if (items == 0 && c == emptyAt) st.muted(zebra) else st.body(cols[c].kind, zebra))
            }
            cells += rowCells
        }
        return Table(header, header + 1, header + count, header + count + 1, cells, cols)
    }

    private fun values(t: Table, c: Int): List<BigDecimal> = t.cells.mapNotNull {
        when (val x = it[c]) {
            is Cell.Num -> BigDecimal(x.v)
            is Cell.Fml -> if (x.isText) null else x.cached?.let(::BigDecimal)
            else -> null
        }
    }

    private fun aggregate(fn: String, vals: List<BigDecimal>): String = plain(
        when (fn) {
            "SUM" -> vals.fold(BigDecimal.ZERO, BigDecimal::add)
            "AVERAGE" -> if (vals.isEmpty()) BigDecimal.ZERO else vals.fold(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal(vals.size), 10, RoundingMode.HALF_UP)
            "MIN" -> vals.minOrNull() ?: BigDecimal.ZERO
            else -> vals.maxOrNull() ?: BigDecimal.ZERO
        },
    )

    /** A bold footer row at [row]: [fn] over the data range of every column in [fnCols], [overrides] replace single cells. */
    private fun footer(sh: Sheet, t: Table, row: Int, label: String, fn: String, fnCols: Set<Int>, overrides: Map<Int, Cell> = emptyMap(), labelCol: Int = 0) {
        t.cols.forEachIndexed { c, col ->
            val cell: Cell = when {
                c in overrides -> overrides.getValue(c)
                c in fnCols -> {
                    val rng = "${colName(c + 1)}${t.first}:${colName(c + 1)}${t.last}"
                    Cell.Fml(if (fn == "AVERAGE") "IFERROR(AVERAGE($rng),0)" else "$fn($rng)", aggregate(fn, values(t, c)))
                }
                c == labelCol -> Cell.Text(label)
                else -> Cell.Blank
            }
            sh.put(row, c + 1, cell, st.total(if (cell is Cell.Text) K.TEXT else col.kind))
        }
    }

    // ---- sheets ----

    private fun summarySheet(): Sheet {
        val sh = Sheet(sheetName(l.sheetSummary), listOf(22.0, 16.0, 16.0, 16.0, 16.0, 16.0, 14.0, 18.0))
        banner(sh, l.reportTitle, subtitle(true), 8)
        val cols = listOf(
            Col(l.colMonth, K.TEXT), Col(l.colIncome, K.MONEY), Col(l.colEmis, K.MONEY), Col(l.colSubscriptions, K.MONEY),
            Col(l.colSpent, K.MONEY), Col(l.colLeft, K.MONEY), Col(l.colSavingsRate, K.PCT), Col(l.colIncomeBasis, K.TEXT),
        )
        val ms = r.months
        val t = table(sh, 4, cols, 0, ms.size) { i, rr ->
            val m = ms[i]
            listOf(
                Cell.Text(l.monthLong(m.month)), mNum(m.incomeUsed), mNum(m.emiDue), mNum(m.subscriptions), mNum(m.spent),
                Cell.Fml("B$rr-C$rr-D$rr-E$rr", money(m.left)),
                Cell.Fml("IF(B$rr>0,F$rr/B$rr,0)", frac(m.savingsRateBps)),
                Cell.Text(if (m.incomeIsExpected) l.basisExpected else l.basisReceived),
            )
        }
        val sumCols = setOf(1, 2, 3, 4, 5)
        val tr = t.totalRow
        val inc = values(t, 1).fold(BigDecimal.ZERO, BigDecimal::add)
        val left = values(t, 5).fold(BigDecimal.ZERO, BigDecimal::add)
        footer(sh, t, tr, l.rowTotal, "SUM", sumCols, mapOf(6 to Cell.Fml("IF(B$tr>0,F$tr/B$tr,0)", if (inc.signum() > 0) ratio(left, inc) else "0")))
        footer(sh, t, tr + 1, l.rowAverage, "AVERAGE", sumCols + 6)
        footer(sh, t, tr + 2, l.rowMin, "MIN", sumCols + 6)
        footer(sh, t, tr + 3, l.rowMax, "MAX", sumCols + 6)
        if (ms.isNotEmpty()) {
            val g = "G${t.first}:G${t.last}"
            val a = "A${t.first}:A${t.last}"
            val bestIdx = ms.indices.maxByOrNull { ms[it].savingsRateBps }!!
            val worstIdx = ms.indices.minByOrNull { ms[it].savingsRateBps }!!
            var row = tr + 5
            for ((label, fn, idx) in listOf(Triple(l.bestMonth, "MAX", bestIdx), Triple(l.worstMonth, "MIN", worstIdx))) {
                sh.put(row, 1, Cell.Text(label), st.label(false))
                sh.put(row, 2, Cell.Fml("INDEX($a,MATCH($fn($g),$g,0))", l.monthLong(ms[idx].month), isText = true), st.body(K.TEXT, false))
                sh.put(row, 3, Cell.Fml("$fn($g)", frac(ms[idx].savingsRateBps)), st.body(K.PCT, false))
                row++
            }
            sh.conditional += "G${t.first}:G${t.last}" to "bar"
        }
        sh.freezeRows = 4
        sh.freezeCols = 1
        sh.setFilter(1, 4, 8, t.last)
        sh.printTitleRow = 4
        return sh
    }

    private fun categoriesSheet(): Sheet {
        val ms = r.months
        val n = ms.size
        val widths = listOf(28.0) + List(n) { 14.0 } + listOf(16.0, 12.0)
        val sh = Sheet(sheetName(l.sheetCategories), widths)
        banner(sh, l.sheetCategories, subtitle(true), widths.size)
        val cols = listOf(Col(l.colCategory, K.TEXT)) + ms.map { Col(l.monthShort(it.month), K.MONEY) } + listOf(Col(l.colTotal, K.MONEY), Col(l.colShare, K.PCT))
        val rows = r.categoryMatrix.rows
        val totalCol = n + 2
        val shareCol = n + 3
        val totRow = 4 + 1 + maxOf(rows.size, 1)
        val grand = rows.sumOf { it.total }
        val t = table(sh, 4, cols, 0, rows.size) { i, rr ->
            val row = rows[i]
            listOf<Cell>(Cell.Text(row.name)) + row.perMonth.map { mNum(it) } + listOf(
                Cell.Fml("SUM(B$rr:${colName(n + 1)}$rr)", money(row.total)),
                Cell.Fml("IF(${colName(totalCol)}$totRow>0,${colName(totalCol)}$rr/${colName(totalCol)}$totRow,0)", ratio(row.total, grand)),
            )
        }
        footer(sh, t, t.totalRow, l.rowTotal, "SUM", (1..n + 2).toSet())
        sh.freezeRows = 4
        sh.freezeCols = 1
        sh.setFilter(1, 4, shareCol, t.last)
        sh.printTitleRow = 4
        if (rows.size > 1) sh.conditional += "${colName(shareCol)}${t.first}:${colName(shareCol)}${t.last}" to "scale"
        return sh
    }

    private fun loansSheet(): Sheet {
        val sh = Sheet(sheetName(l.sheetLoans), listOf(26.0, 20.0, 16.0, 18.0, 10.0, 14.0, 16.0, 10.0, 10.0, 18.0, 14.0, 14.0))
        banner(sh, l.sheetLoans, subtitle(false), 12)
        val cols = listOf(
            Col(l.colName, K.TEXT), Col(l.colLender, K.TEXT), Col(l.colType, K.TEXT), Col(l.colPrincipal, K.MONEY), Col(l.colRate, K.RATE),
            Col(l.colRateType, K.TEXT), Col(l.colEmi, K.MONEY), Col(l.colTenure, K.INT), Col(l.colPaidCount, K.INT),
            Col(l.colRemaining, K.MONEY), Col(l.colNextDue, K.DATE), Col(l.colStatus, K.TEXT),
        )
        val rows = r.loans
        val t = table(sh, 4, cols, 0, rows.size) { i, _ ->
            val x = rows[i]
            listOf(
                Cell.Text(x.name), Cell.Text(x.lender), Cell.Text(l.loanType(x.type)), mNum(x.principal), Cell.Num(frac(x.annualRateBps.toLong())),
                Cell.Text(l.rateType(x.rateType)), mNum(x.emi), Cell.Num(x.tenureMonths.toString()), Cell.Num(x.paidCount.toString()),
                mNum(x.remainingPrincipal), dateOrBlank(x.nextDue),
                Cell.Text(when (x.state) { LoanRowState.ACTIVE -> l.loanActive; LoanRowState.OVERDUE -> l.loanOverdue; LoanRowState.CLOSED -> l.loanClosed }),
            )
        }
        footer(sh, t, t.totalRow, l.rowTotal, "SUM", setOf(3, 9))
        sh.freezeRows = 4
        sh.freezeCols = 1
        sh.setFilter(1, 4, 12, t.last)
        sh.printTitleRow = 4
        return sh
    }

    private fun subscriptionsSheet(): Sheet {
        val sh = Sheet(sheetName(l.sheetSubscriptions), listOf(26.0, 18.0, 16.0, 18.0, 16.0, 14.0, 14.0, 14.0, 22.0))
        banner(sh, l.sheetSubscriptions, subtitle(false), 9)
        val cols = listOf(
            Col(l.colName, K.TEXT), Col(l.colType, K.TEXT), Col(l.colAmount, K.MONEY), Col(l.colEvery, K.TEXT), Col(l.colMonthlyCost, K.MONEY),
            Col(l.colStart, K.DATE), Col(l.colNextCharge, K.DATE), Col(l.colCancelled, K.DATE), Col(l.colPaidFrom, K.TEXT),
        )
        val rows = r.subscriptions
        val t = table(sh, 4, cols, 0, rows.size) { i, _ ->
            val x = rows[i]
            listOf(
                Cell.Text(x.name), Cell.Text(l.subKind(x.kind)), mNum(x.amount), Cell.Text(l.everyMonths(x.everyMonths)), mNum(x.monthlyCost),
                date(x.start), dateOrBlank(x.nextCharge), dateOrBlank(x.cancelled), Cell.Text(x.paidFrom ?: l.noSource),
            )
        }
        // Active charges are listed first, so the monthly total covers just that block.
        val active = rows.count { it.active }
        val monthly: Cell = if (active == 0) mNum(0) else Cell.Fml("SUM(E${t.first}:E${t.first + active - 1})", money(rows.take(active).sumOf { it.monthlyCost }))
        footer(sh, t, t.totalRow, l.rowTotalActive, "SUM", emptySet(), mapOf(4 to monthly))
        sh.freezeRows = 4
        sh.freezeCols = 1
        sh.setFilter(1, 4, 9, t.last)
        sh.printTitleRow = 4
        return sh
    }

    private fun vaultSheet(): Sheet {
        val sh = Sheet(sheetName(l.sheetVault), listOf(28.0, 20.0, 18.0, 18.0, 12.0))
        banner(sh, l.sheetVault, subtitle(false), 5)
        val cols = listOf(Col(l.colName, K.TEXT), Col(l.colType, K.TEXT), Col(l.colValue, K.MONEY), Col(l.colGoal, K.MONEY), Col(l.colProgress, K.PCT))
        val rows = r.vault
        val t = table(sh, 4, cols, 0, rows.size) { i, rr ->
            val x = rows[i]
            listOf(
                Cell.Text(x.name), Cell.Text(l.vaultType(x.type)), mNum(x.value),
                x.goal?.let { mNum(it) } ?: Cell.Blank,
                if (x.goal != null && x.goal > 0) Cell.Fml("IF(D$rr>0,C$rr/D$rr,0)", ratio(x.value, x.goal)) else Cell.Blank,
            )
        }
        footer(sh, t, t.totalRow, l.rowTotal, "SUM", setOf(2))
        val nwBand = t.totalRow + 2
        band(sh, nwBand, l.netWorthTitle, 3)
        val a = nwBand + 1
        val d = a + 1
        val n = d + 1
        val nw = r.netWorth
        val items = listOf(
            Triple(l.netAssets, Cell.Fml("C${t.totalRow}", money(rows.sumOf { it.value })), a),
            Triple(l.netDebt, mNum(nw.debt), d),
            Triple(l.netWorth, Cell.Fml("C$a-C$d", money(rows.sumOf { it.value } - nw.debt)), n),
        )
        items.forEachIndexed { i, (label, cell, row) ->
            sh.put(row, 1, Cell.Text(label), st.label(i % 2 == 1))
            sh.put(row, 2, Cell.Blank, st.body(K.TEXT, i % 2 == 1))
            sh.put(row, 3, cell, st.body(K.MONEY, i % 2 == 1))
        }
        sh.freezeRows = 4
        sh.freezeCols = 1
        sh.setFilter(1, 4, 5, t.last)
        sh.printTitleRow = 4
        return sh
    }

    private fun monthSheet(m: MonthReport): Sheet {
        val sh = Sheet(sheetName(l.monthShort(m.month)), listOf(13.0, 26.0, 17.0, 24.0, 24.0, 40.0))
        banner(sh, l.monthLong(m.month), subtitle(false), 6)
        sh.freezeRows = 2

        // Sections first (their total cells feed the overview), the overview sits above them in reserved rows 4..13.
        var cur = 15
        band(sh, cur, l.sectionIncome, 4)
        val inc = table(sh, cur + 1, listOf(Col(l.colDate, K.DATE), Col(l.colSource, K.TEXT), Col(l.colAmount, K.MONEY), Col(l.colNote, K.WRAP)), 1, m.incomes.size) { i, _ ->
            val x = m.incomes[i]
            listOf(date(x.date), Cell.Text(x.source ?: l.noSource), mNum(x.amount), Cell.Text(x.note))
        }
        footer(sh, inc, inc.totalRow, l.rowTotal, "SUM", setOf(2), labelCol = 1)
        cur = inc.totalRow + 2

        band(sh, cur, l.sectionEmis, 5)
        val emi = table(sh, cur + 1, listOf(Col(l.colDueDate, K.DATE), Col(l.colLoan, K.TEXT), Col(l.colAmount, K.MONEY), Col(l.colInstallment, K.INT), Col(l.colStatus, K.TEXT)), 1, m.emis.size) { i, _ ->
            val x = m.emis[i]
            listOf(date(x.dueDate), Cell.Text(x.loan), mNum(x.amount), Cell.Num(x.installmentNo.toString()), Cell.Text(l.emiState(x.state)))
        }
        footer(sh, emi, emi.totalRow, l.rowTotal, "SUM", setOf(2), labelCol = 1)
        cur = emi.totalRow + 2

        band(sh, cur, l.sectionSubscriptions, 4)
        val sub = table(sh, cur + 1, listOf(Col(l.colDate, K.DATE), Col(l.colName, K.TEXT), Col(l.colAmount, K.MONEY), Col(l.colType, K.TEXT)), 1, m.subscriptionCharges.size) { i, _ ->
            val x = m.subscriptionCharges[i]
            listOf(date(x.date), Cell.Text(x.name), mNum(x.amount), Cell.Text(l.subKind(x.kind)))
        }
        footer(sh, sub, sub.totalRow, l.rowTotal, "SUM", setOf(2), labelCol = 1)
        cur = sub.totalRow + 2

        band(sh, cur, l.sectionExpenses, 6)
        val exp = table(
            sh, cur + 1,
            listOf(Col(l.colDate, K.DATE), Col(l.colCategory, K.TEXT), Col(l.colAmount, K.MONEY), Col(l.colMethod, K.TEXT), Col(l.colPaidFrom, K.TEXT), Col(l.colNote, K.WRAP)),
            1, m.expenses.size,
        ) { i, _ ->
            val x = m.expenses[i]
            listOf(date(x.date), Cell.Text(x.category), mNum(x.amount), Cell.Text(l.payMethod(x.method)), Cell.Text(x.paidFrom ?: l.noSource), Cell.Text(x.note))
        }
        footer(sh, exp, exp.totalRow, l.rowTotal, "SUM", setOf(2), labelCol = 1)
        sh.setFilter(1, exp.header, 6, exp.last)
        cur = exp.totalRow + 2

        band(sh, cur, l.sectionCategories, 5)
        val cat = table(
            sh, cur + 1,
            listOf(Col(l.colRank, K.INT), Col(l.colCategory, K.TEXT), Col(l.colAmount, K.MONEY), Col(l.colShare, K.PCT), Col(l.colBudget, K.MONEY)),
            1, m.categories.size,
        ) { i, _ ->
            val x = m.categories[i]
            listOf(Cell.Num((i + 1).toString()), Cell.Text(x.name), mNum(x.amount), Cell.Num(frac(x.shareBps)), x.budget?.let { mNum(it) } ?: Cell.Blank)
        }
        footer(sh, cat, cat.totalRow, l.rowTotal, "SUM", setOf(2, 3), labelCol = 1)
        if (m.categories.size > 1) sh.conditional += "D${cat.first}:D${cat.last}" to "scale"

        // Overview block, rows 4..13.
        band(sh, 4, l.sectionOverview, 3)
        val k = 5
        val usedRow = k + 2
        val emiRow = k + 3
        val subRow = k + 5
        val spentRow = k + 6
        val leftRow = k + 7
        val kpis = listOf(
            Triple(l.kpiIncomeReceived, Cell.Fml("C${inc.totalRow}", money(m.incomeReceived)), K.MONEY),
            Triple(l.kpiIncomeExpected, mNum(m.incomeExpected), K.MONEY),
            Triple(l.kpiIncomeUsed, mNum(m.incomeUsed), K.MONEY),
            Triple(l.kpiEmiDue, Cell.Fml("C${emi.totalRow}", money(m.emiDue)), K.MONEY),
            Triple(l.kpiEmiPaid, mNum(m.emiPaid), K.MONEY),
            Triple(l.kpiSubscriptions, Cell.Fml("C${sub.totalRow}", money(m.subscriptions)), K.MONEY),
            Triple(l.kpiSpent, Cell.Fml("C${exp.totalRow}", money(m.spent)), K.MONEY),
            Triple(l.kpiLeft, Cell.Fml("C$usedRow-C$emiRow-C$subRow-C$spentRow", money(m.left)), K.MONEY),
            Triple(l.kpiSavingsRate, Cell.Fml("IF(C$usedRow>0,C$leftRow/C$usedRow,0)", frac(m.savingsRateBps)), K.PCT),
        )
        kpis.forEachIndexed { i, (label, cell, kind) ->
            val zebra = i % 2 == 1
            sh.put(k + i, 2, Cell.Text(label), st.label(zebra))
            sh.put(k + i, 3, cell, st.body(kind, zebra))
        }
        return sh
    }

    // ---- package ----

    private fun sheetXml(sh: Sheet, selected: Boolean): String {
        val maxRow = sh.rows.lastKey()
        val maxCol = sh.rows.values.maxOf { it.lastKey() }
        return buildString {
            append(XML_DECL)
            append("<worksheet xmlns=\"$NS_MAIN\" xmlns:r=\"$NS_REL\">")
            append("<sheetPr><tabColor rgb=\"FF1F3A5F\"/><pageSetUpPr fitToPage=\"1\"/></sheetPr>")
            append("<dimension ref=\"A1:${colName(maxCol)}$maxRow\"/>")
            append("<sheetViews><sheetView showGridLines=\"0\" workbookViewId=\"0\"${if (selected) " tabSelected=\"1\"" else ""}>")
            val fr = sh.freezeRows
            val fc = sh.freezeCols
            if (fr > 0 || fc > 0) {
                val tl = "${colName(fc + 1)}${fr + 1}"
                val pane = when { fr > 0 && fc > 0 -> "bottomRight"; fr > 0 -> "bottomLeft"; else -> "topRight" }
                append("<pane")
                if (fc > 0) append(" xSplit=\"$fc\"")
                if (fr > 0) append(" ySplit=\"$fr\"")
                append(" topLeftCell=\"$tl\" activePane=\"$pane\" state=\"frozen\"/>")
                if (fr > 0 && fc > 0) append("<selection pane=\"topRight\"/><selection pane=\"bottomLeft\"/>")
                append("<selection pane=\"$pane\" activeCell=\"$tl\" sqref=\"$tl\"/>")
            }
            append("</sheetView></sheetViews>")
            append("<sheetFormatPr defaultRowHeight=\"15\"/>")
            append("<cols>")
            sh.widths.forEachIndexed { i, w -> append("<col min=\"${i + 1}\" max=\"${i + 1}\" width=\"$w\" customWidth=\"1\"/>") }
            append("</cols>")
            append("<sheetData>")
            for ((rn, cells) in sh.rows) {
                append("<row r=\"$rn\"")
                sh.heights[rn]?.let { append(" ht=\"$it\" customHeight=\"1\"") }
                append(">")
                for ((cn, pair) in cells) append(cellXml("${colName(cn)}$rn", pair.first, pair.second))
                append("</row>")
            }
            append("</sheetData>")
            sh.filter?.let { append("<autoFilter ref=\"$it\"/>") }
            var priority = 1
            for ((sqref, type) in sh.conditional) {
                append("<conditionalFormatting sqref=\"$sqref\"><cfRule type=\"${if (type == "bar") "dataBar" else "colorScale"}\" priority=\"${priority++}\">")
                if (type == "bar") append("<dataBar><cfvo type=\"min\"/><cfvo type=\"max\"/><color rgb=\"FF5B9BD5\"/></dataBar>")
                else append("<colorScale><cfvo type=\"min\"/><cfvo type=\"max\"/><color rgb=\"FFFFFFFF\"/><color rgb=\"FF9DC3E6\"/></colorScale>")
                append("</cfRule></conditionalFormatting>")
            }
            append("<pageMargins left=\"0.5\" right=\"0.5\" top=\"0.6\" bottom=\"0.7\" header=\"0.3\" footer=\"0.3\"/>")
            append("<pageSetup paperSize=\"9\" orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"0\"/>")
            append("<headerFooter><oddFooter>&amp;L${esc(l.footer.replace("&", "&&"))}&amp;R&amp;P / &amp;N</oddFooter></headerFooter>")
            append("</worksheet>")
        }
    }

    private fun cellXml(ref: String, cell: Cell, s: Int): String = when (cell) {
        is Cell.Text -> "<c r=\"$ref\" s=\"$s\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${esc(cell.s.take(32767))}</t></is></c>"
        is Cell.Num -> "<c r=\"$ref\" s=\"$s\"><v>${cell.v}</v></c>"
        is Cell.Fml -> "<c r=\"$ref\" s=\"$s\"${if (cell.isText) " t=\"str\"" else ""}><f>${esc(cell.f)}</f>${cell.cached?.let { "<v>${esc(it)}</v>" } ?: ""}</c>"
        Cell.Blank -> "<c r=\"$ref\" s=\"$s\"/>"
    }

    fun write(out: OutputStream) {
        val sheets = buildList {
            add(summarySheet())
            add(categoriesSheet())
            add(loansSheet())
            add(subscriptionsSheet())
            add(vaultSheet())
            r.months.forEach { add(monthSheet(it)) }
        }
        val sheetXmls = sheets.mapIndexed { i, sh -> sheetXml(sh, i == 0) }
        val styles = st.xml()

        val zip = ZipOutputStream(out)
        fun part(name: String, content: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        part(
            "[Content_Types].xml",
            XML_DECL + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                sheets.indices.joinToString("") { "<Override PartName=\"/xl/worksheets/sheet${it + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" } +
                "</Types>",
        )
        part(
            "_rels/.rels",
            XML_DECL + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"$REL_BASE/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>",
        )
        val defined = StringBuilder()
        sheets.forEachIndexed { i, sh ->
            val q = esc(quote(sh.name))
            sh.printTitleRow?.let { defined.append("<definedName name=\"_xlnm.Print_Titles\" localSheetId=\"$i\">$q!\$${it}:\$${it}</definedName>") }
            sh.filterAbs?.let { defined.append("<definedName name=\"_xlnm._FilterDatabase\" localSheetId=\"$i\" hidden=\"1\">$q!${esc(it)}</definedName>") }
        }
        part(
            "xl/workbook.xml",
            XML_DECL + "<workbook xmlns=\"$NS_MAIN\" xmlns:r=\"$NS_REL\"><bookViews><workbookView activeTab=\"0\"/></bookViews><sheets>" +
                sheets.mapIndexed { i, sh -> "<sheet name=\"${esc(sh.name)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>" }.joinToString("") +
                "</sheets>" + (if (defined.isNotEmpty()) "<definedNames>$defined</definedNames>" else "") + "<calcPr fullCalcOnLoad=\"1\"/></workbook>",
        )
        part(
            "xl/_rels/workbook.xml.rels",
            XML_DECL + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                sheets.indices.joinToString("") { "<Relationship Id=\"rId${it + 1}\" Type=\"$REL_BASE/worksheet\" Target=\"worksheets/sheet${it + 1}.xml\"/>" } +
                "<Relationship Id=\"rId${sheets.size + 1}\" Type=\"$REL_BASE/styles\" Target=\"styles.xml\"/></Relationships>",
        )
        part("xl/styles.xml", styles)
        sheetXmls.forEachIndexed { i, x -> part("xl/worksheets/sheet${i + 1}.xml", x) }
        zip.finish()
        out.flush()
    }
}
