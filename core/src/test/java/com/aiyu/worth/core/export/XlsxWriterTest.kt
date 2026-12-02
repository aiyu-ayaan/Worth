package com.aiyu.worth.core.export

import com.aiyu.worth.core.data.Ledger
import com.aiyu.worth.core.db.Budget
import com.aiyu.worth.core.db.Category
import com.aiyu.worth.core.db.EmiPayment
import com.aiyu.worth.core.db.Expense
import com.aiyu.worth.core.db.IncomeEntry
import com.aiyu.worth.core.db.IncomeSource
import com.aiyu.worth.core.db.IncomeType
import com.aiyu.worth.core.db.Loan
import com.aiyu.worth.core.db.LoanType
import com.aiyu.worth.core.db.PayMethod
import com.aiyu.worth.core.db.Recurrence
import com.aiyu.worth.core.db.SubKind
import com.aiyu.worth.core.db.Subscription
import com.aiyu.worth.core.db.VaultItem
import com.aiyu.worth.core.db.VaultType
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.core.money.monthSummary
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element

class XlsxWriterTest {
    private val today = LocalDate.of(2026, 3, 20)
    private val weird = "A & <B>"
    private val note = "Café ☕\nline2\u0001end"

    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()
    private fun key(d: LocalDate) = MonthKey.of(d).value

    private val ledger = Ledger(
        sources = listOf(IncomeSource(1, "Salary", IncomeType.SALARY, 100_000_00, Recurrence.MONTHLY, 1, day(2025, 6, 1), null, "blue")),
        entries = listOf(
            IncomeEntry(1, 1, 100_000_00, day(2026, 1, 1), 202601, "Jan pay"),
            IncomeEntry(2, 1, 60_000_00, day(2026, 2, 1), 202602),
            IncomeEntry(3, null, 5_000_50, day(2026, 2, 9), 202602, "gift"),
        ),
        loans = listOf(
            Loan(1, "Bike", "Bank", LoanType.VEHICLE, 1_00_000_00, 1200, 12, day(2026, 1, 5), 5, 8_885_00, linkedIncomeId = 1, autoDebit = false, toneKey = "red"),
        ),
        payments = listOf(EmiPayment(1, 1, 1, day(2026, 1, 5), 8_885_00), EmiPayment(2, 1, 2, day(2026, 2, 5), 8_885_00)),
        categories = listOf(Category(1, "Food", "i", "green", 0), Category(2, weird, "i", "red", 1)),
        budgets = listOf(Budget(1, 20_000_00)),
        expenses = listOf(
            Expense(1, 1_234_56, 1, day(2026, 1, 3), 202601, PayMethod.UPI, 1, note),
            Expense(2, 99_00, 2, day(2026, 1, 2), 202601, PayMethod.CASH, null),
            Expense(3, 500_00, 1, day(2026, 3, 4), 202603, PayMethod.CARD, 1),
        ),
        vault = listOf(VaultItem(1, "Savings", VaultType.SAVINGS, 50_000_00, toneKey = "blue", goalMinor = 1_00_000_00)),
        subscriptions = listOf(
            Subscription(1, "Stream", 649_00, 1, day(2026, 1, 10), linkedIncomeId = 1, toneKey = "red"),
            Subscription(2, "Rent", 12_000_00, 1, day(2026, 2, 1), toneKey = "red", kind = SubKind.RENT_HOME),
        ),
    )

    private fun build(): ByteArray {
        val report = buildExportReport(ledger, MonthKey(202601), MonthKey(202603), today, "INR", 2, "₹")
        return ByteArrayOutputStream().also { writeXlsx(report, englishLabels, it) }.toByteArray()
    }

    private fun parts(bytes: ByteArray): Map<String, Document> {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val out = LinkedHashMap<String, Document>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zin ->
            while (true) {
                val e = zin.getNextEntry() ?: break
                out[e.name] = f.newDocumentBuilder().parse(ByteArrayInputStream(zin.readBytes()))
            }
        }
        return out
    }

    private fun Document.all(tag: String): List<Element> = (0 until getElementsByTagNameNS("*", tag).length).map { getElementsByTagNameNS("*", tag).item(it) as Element }
    private fun Element.kids(tag: String): List<Element> = (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }.filter { it.localName == tag }

    private data class C(val ref: String, val v: String?, val f: String?, val text: String?, val style: Int)

    private fun cells(doc: Document): Map<String, C> = doc.all("c").associate { c ->
        val ref = c.getAttribute("r")
        ref to C(ref, c.kids("v").firstOrNull()?.textContent, c.kids("f").firstOrNull()?.textContent, c.kids("is").firstOrNull()?.textContent, c.getAttribute("s").toInt())
    }

    private fun money(minor: Long) = BigDecimal.valueOf(minor, 2)
    private fun num(c: C?) = BigDecimal(c!!.v!!)

    @Test fun packageIsWellFormedWithAllParts() {
        val p = parts(build())
        assertEquals(
            listOf("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/_rels/workbook.xml.rels", "xl/styles.xml") + (1..8).map { "xl/worksheets/sheet$it.xml" },
            p.keys.toList(),
        )
        val wb = p.getValue("xl/workbook.xml")
        assertEquals(listOf("Summary", "Categories", "Loans", "Subscriptions", "Vault", "Jan 2026", "Feb 2026", "Mar 2026"), wb.all("sheet").map { it.getAttribute("name") })
        assertEquals("1", wb.all("calcPr").single().getAttribute("fullCalcOnLoad"))
        val fills = p.getValue("xl/styles.xml").all("fill")
        assertEquals("none", fills[0].kids("patternFill").single().getAttribute("patternType"))
        assertEquals("gray125", fills[1].kids("patternFill").single().getAttribute("patternType"))
    }

    @Test fun cellsAreOrderedAndStylesExist() {
        val p = parts(build())
        val xfCount = p.getValue("xl/styles.xml").all("cellXfs").single().kids("xf").size
        for ((name, doc) in p) {
            if (!name.startsWith("xl/worksheets/")) continue
            var lastRow = 0
            for (row in doc.all("row")) {
                val r = row.getAttribute("r").toInt()
                assertTrue("$name row $r", r > lastRow)
                lastRow = r
                var lastCol = 0
                for (c in row.kids("c")) {
                    val ref = c.getAttribute("r")
                    val letters = ref.takeWhile { it.isLetter() }
                    assertEquals("$name $ref", r, ref.drop(letters.length).toInt())
                    val col = letters.fold(0) { a, ch -> a * 26 + (ch - 'A' + 1) }
                    assertTrue("$name $ref", col > lastCol)
                    lastCol = col
                    assertTrue(c.getAttribute("s").toInt() < xfCount)
                }
            }
        }
    }

    @Test fun summaryMatchesMonthSummaryAndFormulasExist() {
        val doc = parts(build()).getValue("xl/worksheets/sheet1.xml")
        val c = cells(doc)
        for ((i, m) in listOf(202601, 202602, 202603).withIndex()) {
            val s = monthSummary(MonthKey(m), today, ledger.sources, ledger.entries, ledger.loans, ledger.payments, ledger.expenses, emptyList(), ledger.subscriptions)
            val row = 5 + i
            assertEquals(money(s.income), num(c["B$row"]))
            assertEquals(money(s.emiDue), num(c["C$row"]))
            assertEquals(money(s.subscriptions), num(c["D$row"]))
            assertEquals(money(s.spent), num(c["E$row"]))
            assertEquals("B$row-C$row-D$row-E$row", c["F$row"]!!.f)
            assertEquals(money(s.left), num(c["F$row"]))
            assertEquals("IF(B$row>0,F$row/B$row,0)", c["G$row"]!!.f)
        }
        assertEquals("SUM(B5:B7)", c["B8"]!!.f)
        assertEquals("IFERROR(AVERAGE(F5:F7),0)", c["F9"]!!.f)
        assertEquals("MIN(G5:G7)", c["G10"]!!.f)
        assertEquals("MAX(E5:E7)", c["E11"]!!.f)
        assertEquals(1, doc.all("conditionalFormatting").size)
        assertEquals("A4:H7", doc.all("autoFilter").single().getAttribute("ref"))
    }

    @Test fun monthSheetKpisEqualMonthSummary() {
        val p = parts(build())
        for ((i, m) in listOf(202601, 202602, 202603).withIndex()) {
            val s = monthSummary(MonthKey(m), today, ledger.sources, ledger.entries, ledger.loans, ledger.payments, ledger.expenses, emptyList(), ledger.subscriptions)
            val c = cells(p.getValue("xl/worksheets/sheet${6 + i}.xml"))
            assertEquals(money(s.incomeReceived), num(c["C5"]))
            assertEquals(money(s.incomeExpected), num(c["C6"]))
            assertEquals(money(s.income), num(c["C7"]))
            assertEquals(money(s.emiDue), num(c["C8"]))
            assertEquals(money(s.emiPaid), num(c["C9"]))
            assertEquals(money(s.subscriptions), num(c["C10"]))
            assertEquals(money(s.spent), num(c["C11"]))
            assertEquals(money(s.left), num(c["C12"]))
            assertEquals("C7-C8-C10-C11", c["C12"]!!.f)
            // Section totals are SUM formulas over the rows above them.
            val sums = c.values.filter { it.f?.startsWith("SUM(") == true }
            assertTrue(sums.size >= 5)
        }
    }

    @Test fun textIsEscapedAndControlCharsStripped() {
        val p = parts(build())
        val cat = cells(p.getValue("xl/worksheets/sheet2.xml"))
        assertTrue(cat.values.any { it.text == weird })
        val jan = cells(p.getValue("xl/worksheets/sheet6.xml"))
        assertTrue(jan.values.any { it.text == weird })
        assertTrue(jan.values.any { it.text == "Café ☕\nlineend".replace("lineend", "line2end") })
    }

    @Test fun moneyIsExactAndMonthsCoverEmptyOnes() {
        val report = buildExportReport(ledger, MonthKey(202603), MonthKey(202511), today, "INR", 2)
        assertEquals(MonthKey(202511), report.from)
        assertEquals(5, report.months.size)
        assertEquals(1_234_56L + 99_00L, report.months.single { it.month.value == 202601 }.spent)
        val bytes = ByteArrayOutputStream().also { writeXlsx(report, englishLabels, it) }.toByteArray()
        assertEquals(10, parts(bytes).keys.count { it.startsWith("xl/worksheets/") })
        val c = cells(parts(build()).getValue("xl/worksheets/sheet6.xml"))
        assertTrue(c.values.any { it.v == "1234.56" })
    }
}
