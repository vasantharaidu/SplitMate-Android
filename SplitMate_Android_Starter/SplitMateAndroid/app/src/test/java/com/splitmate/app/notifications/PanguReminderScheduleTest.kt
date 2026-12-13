package com.splitmate.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class PanguReminderScheduleTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    @Test fun weekdayMonthEndRunsAtNineAm() {
        val due = PanguReminderSchedule.monthEndReminder(YearMonth.of(2026, 12), zone)
        assertEquals(LocalDate.of(2026, 12, 31), due.toLocalDate())
        assertEquals(LocalTime.of(9, 0), due.toLocalTime())
    }

    @Test fun saturdayMonthEndMovesToFriday1159Pm() {
        val due = PanguReminderSchedule.monthEndReminder(YearMonth.of(2026, 1), zone)
        assertEquals(LocalDate.of(2026, 1, 30), due.toLocalDate())
        assertEquals(LocalTime.of(23, 59), due.toLocalTime())
    }

    @Test fun sundayMonthEndMovesToFriday1159Pm() {
        val due = PanguReminderSchedule.monthEndReminder(YearMonth.of(2026, 5), zone)
        assertEquals(LocalDate.of(2026, 5, 29), due.toLocalDate())
        assertEquals(LocalTime.of(23, 59), due.toLocalTime())
    }

    @Test fun firstDayReminderRunsAtTwoAm() {
        val due = PanguReminderSchedule.firstDayReminder(YearMonth.of(2027, 1), zone)
        assertEquals(LocalDate.of(2027, 1, 1), due.toLocalDate())
        assertEquals(LocalTime.of(2, 0), due.toLocalTime())
    }

    @Test fun nextReminderChoosesTheSoonestFutureCalendarEvent() {
        val now = ZonedDateTime.of(2026, 12, 30, 10, 0, 0, 0, zone)
        val due = PanguReminderSchedule.nextReminderAfter(now)
        assertEquals(LocalDate.of(2026, 12, 31), due.toLocalDate())
        assertEquals(LocalTime.of(9, 0), due.toLocalTime())
        assertTrue(due.isAfter(now))
    }
}
