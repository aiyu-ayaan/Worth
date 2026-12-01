package com.aiyu.worth.ui.components

import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Material date picker works in UTC midnight millis; the app stores epoch days. */
class PickerMillisTest {
    @Test fun roundTripKeepsTheDayInAnyZone() {
        val saved = TimeZone.getDefault()
        try {
            listOf("Asia/Kolkata", "Pacific/Kiritimati", "Pacific/Pago_Pago").forEach { zone ->
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2028, 2, 29), LocalDate.of(1969, 12, 31)).forEach { date ->
                    val millis = pickerMillis(date.toEpochDay())
                    assertEquals(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), millis)
                    assertEquals(date.toEpochDay(), pickerEpochDay(millis))
                }
            }
        } finally {
            TimeZone.setDefault(saved)
        }
    }
}
