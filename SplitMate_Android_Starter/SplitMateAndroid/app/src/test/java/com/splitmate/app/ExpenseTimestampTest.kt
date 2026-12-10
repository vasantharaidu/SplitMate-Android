package com.splitmate.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class ExpenseTimestampTest {
    private val kolkata = ZoneId.of("Asia/Kolkata")

    @Test
    fun pickerDateRoundTripPreservesLocalTime() {
        val original = Instant.parse("2026-12-11T04:55:00Z").toEpochMilli() // 10:25 in Kolkata
        val pickerDate = ExpenseTimestamp.pickerDateMillis(original, kolkata)
        val selectedDate = Instant.parse("2026-12-12T00:00:00Z").toEpochMilli()

        val updated = ExpenseTimestamp.withPickerDate(original, selectedDate, kolkata)

        assertEquals("2026-12-12T04:55:00Z", Instant.ofEpochMilli(updated).toString())
        assertEquals(ExpenseTimestamp.localTime(original, kolkata), ExpenseTimestamp.localTime(updated, kolkata))
        assertEquals(Instant.parse("2026-12-11T00:00:00Z").toEpochMilli(), pickerDate)
    }

    @Test
    fun timeChangePreservesLocalCalendarDate() {
        val original = Instant.parse("2026-12-11T04:55:00Z").toEpochMilli()
        val updated = ExpenseTimestamp.withTime(original, 20, 45, kolkata)

        assertEquals("2026-12-11", ExpenseTimestamp.localDate(updated, kolkata).toString())
        assertEquals("20:45", ExpenseTimestamp.localTime(updated, kolkata).toString().substring(0, 5))
    }

    @Test
    fun utcZoneKeepsDateAndTimeExact() {
        val original = Instant.parse("2026-12-11T04:55:00Z").toEpochMilli()
        val updated = ExpenseTimestamp.withTime(original, 9, 30, ZoneOffset.UTC)

        assertEquals("2026-12-11T09:30:00Z", Instant.ofEpochMilli(updated).toString())
    }
}
