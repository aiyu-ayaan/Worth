package com.aiyu.worth.ui.util

import android.icu.text.CompactDecimalFormat
import android.icu.text.NumberFormat
import android.icu.util.Currency
import android.icu.util.ULocale
import androidx.compose.runtime.staticCompositionLocalOf
import java.math.BigDecimal

/**
 * Currency formatting from minor units. INR uses the en-IN locale so amounts group as 1,00,000 and compact as 1.2L
 * (03-DATA-MODEL.md §1); other currencies follow the device locale.
 */
class MoneyFormat(val currencyCode: String) {
    private val locale: ULocale = if (currencyCode == "INR") ULocale("en_IN") else ULocale.getDefault()
    private val currency: Currency = Currency.getInstance(currencyCode)
    val fractionDigits: Int = currency.defaultFractionDigits.coerceAtLeast(0)
    val minorPerUnit: Long = BigDecimal.TEN.pow(fractionDigits).toLong()
    val symbol: String = currency.getSymbol(locale)

    private val whole = NumberFormat.getCurrencyInstance(locale).apply {
        currency = this@MoneyFormat.currency
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    private val exact = NumberFormat.getCurrencyInstance(locale).apply { currency = this@MoneyFormat.currency }
    private val compact = CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT).apply {
        maximumFractionDigits = 1
    }

    private fun major(minor: Long) = BigDecimal(minor).movePointLeft(fractionDigits)

    /** Whole units, rounded: summary cards. */
    fun whole(minor: Long): String = whole.format(major(minor))

    /** Full precision only when there is a fraction: detail rows. */
    fun exact(minor: Long): String = if (minor % minorPerUnit == 0L) whole(minor) else exact.format(major(minor))

    /** "−₹2,300" for money going out; no sign on zero. */
    fun negative(minor: Long): String = if (minor > 0) "−" + whole(minor) else whole(minor)

    /** Short form for chart axes: ₹12K, ₹1.2L. */
    fun short(minor: Long): String = (if (minor < 0) "−" else "") + symbol + compact.format(major(kotlin.math.abs(minor)))

    /** "1234.5" typed by the user → minor units; null when not a valid positive amount. */
    fun parse(text: String): Long? = text.trim().takeIf { it.isNotEmpty() }?.let {
        runCatching { BigDecimal(it).movePointRight(fractionDigits).longValueExact() }.getOrNull()
    }?.takeIf { it >= 0 }

    /** Minor units → editable text without grouping ("1234.5"). */
    fun toInput(minor: Long): String = major(minor).stripTrailingZeros().toPlainString()
}

val LocalMoney = staticCompositionLocalOf { MoneyFormat("INR") }
