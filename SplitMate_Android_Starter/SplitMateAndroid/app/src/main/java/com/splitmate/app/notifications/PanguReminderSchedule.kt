package com.splitmate.app.notifications

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZonedDateTime

/** Month-end moves to Friday 23:59 when the calendar month ends on a weekend. */
object PanguReminderSchedule {
    fun monthEndReminder(month: YearMonth, zone: java.time.ZoneId): ZonedDateTime {
        val lastDay = month.atEndOfMonth()
        val reminderDate = when (lastDay.dayOfWeek) {
            DayOfWeek.SATURDAY -> lastDay.minusDays(1)
            DayOfWeek.SUNDAY -> lastDay.minusDays(2)
            else -> lastDay
        }
        val reminderTime = if (reminderDate != lastDay) LocalTime.of(23, 59) else LocalTime.of(9, 0)
        return reminderDate.atTime(reminderTime).atZone(zone)
    }

    fun firstDayReminder(month: YearMonth, zone: java.time.ZoneId): ZonedDateTime =
        month.atDay(1).atTime(2, 0).atZone(zone)

    fun nextReminderAfter(now: ZonedDateTime): ZonedDateTime {
        val month = YearMonth.from(now)
        return sequenceOf(month, month.plusMonths(1), month.plusMonths(2))
            .flatMap { candidateMonth ->
                sequenceOf(monthEndReminder(candidateMonth, now.zone), firstDayReminder(candidateMonth, now.zone))
            }
            .filter { it.isAfter(now) }
            .minOrNull() ?: error("Unable to calculate the next reminder")
    }
}
