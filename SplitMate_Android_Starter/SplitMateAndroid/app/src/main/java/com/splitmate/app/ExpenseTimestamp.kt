package com.splitmate.app

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Converts between Material DatePicker's UTC date values and a real expense
 * timestamp in the device's local time zone. Keeps date/time handling shared
 * by the create and edit expense flows.
 */
object ExpenseTimestamp {
    fun localDate(timestampMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(timestampMillis).atZone(zone).toLocalDate()

    fun localTime(timestampMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalTime =
        Instant.ofEpochMilli(timestampMillis).atZone(zone).toLocalTime()

    fun pickerDateMillis(timestampMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        localDate(timestampMillis, zone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun withPickerDate(
        currentTimestampMillis: Long,
        selectedDateUtcMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val selectedDate = Instant.ofEpochMilli(selectedDateUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return selectedDate.atTime(localTime(currentTimestampMillis, zone))
            .atZone(zone).toInstant().toEpochMilli()
    }

    fun withTime(
        currentTimestampMillis: Long,
        hour: Int,
        minute: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        require(hour in 0..23 && minute in 0..59) { "Invalid expense time." }
        return localDate(currentTimestampMillis, zone).atTime(hour, minute)
            .atZone(zone).toInstant().toEpochMilli()
    }
}
