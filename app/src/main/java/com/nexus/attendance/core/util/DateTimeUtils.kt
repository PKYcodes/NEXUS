package com.nexus.attendance.core.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeUtils {
    private val dateDisplayFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.getDefault())
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())
    private val time12Formatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
    private val dateTime12Formatter = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.getDefault())
    private val liveClockFormatter = DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.getDefault())
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val isoDateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun formatDateDisplay(date: LocalDate): String = date.format(dateDisplayFormatter)

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatIsoDate(date: LocalDate): String = date.format(isoDateFormatter)

    fun parseIsoDate(iso: String): LocalDate? = runCatching { LocalDate.parse(iso, isoDateFormatter) }.getOrNull()

    fun formatMonthYear(yearMonth: YearMonth): String = yearMonth.format(monthYearFormatter)

    fun formatEpochTime(epochMillis: Long?): String {
        if (epochMillis == null) return "--:--"
        val dt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalTime()
        return dt.format(time12Formatter)
    }

    fun formatEpochDateTime(epochMillis: Long?): String {
        if (epochMillis == null) return "--"
        val dt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()
        return dt.format(dateTime12Formatter)
    }

    fun epochToLocalTime(epochMillis: Long?): LocalTime? {
        if (epochMillis == null) return null
        return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalTime()
    }

    fun toEpochMillis(date: LocalDate, hour: Int, minute: Int): Long {
        val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        return date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun formatLiveClock(now: LocalDateTime): String = now.format(liveClockFormatter)

    fun formatTime24(hour: Int, minute: Int): String =
        LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)).format(time12Formatter)

    fun formatMinutesAsDuration(totalMinutes: Long): String {
        val safe = totalMinutes.coerceAtLeast(0L)
        val hours = safe / 60
        val mins = safe % 60
        return "${hours}h ${mins.toString().padStart(2, '0')}m"
    }

    fun greetingForHour(hour: Int): String = when (hour) {
        in 5..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        in 17..21 -> "Good Evening"
        else -> "Good Night"
    }
}
