package com.aiyu.worth.core.money

import java.time.LocalDate
import java.time.YearMonth

/** A calendar month, stored as `yyyymm` (03-DATA-MODEL.md §1). */
@JvmInline
value class MonthKey(val value: Int) : Comparable<MonthKey> {
    val year: Int get() = value / 100
    val month: Int get() = value % 100
    val yearMonth: YearMonth get() = YearMonth.of(year, month)
    val firstDay: LocalDate get() = yearMonth.atDay(1)
    val lastDay: LocalDate get() = yearMonth.atEndOfMonth()

    operator fun plus(months: Int): MonthKey = of(yearMonth.plusMonths(months.toLong()))
    operator fun minus(months: Int): MonthKey = plus(-months)
    override fun compareTo(other: MonthKey) = value.compareTo(other.value)

    companion object {
        fun of(ym: YearMonth) = MonthKey(ym.year * 100 + ym.monthValue)
        fun of(date: LocalDate) = MonthKey(date.year * 100 + date.monthValue)
    }
}

/** Day [day] of the month, clamped to the month's last day (EMI day 31 → 28/29 Feb, 30 Apr). */
fun YearMonth.clampedDay(day: Int): LocalDate = atDay(day.coerceIn(1, lengthOfMonth()))
