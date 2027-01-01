package com.anu.launcher.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Thread-safe, locale-cached date/time formatting helpers shared by `:data:weather`,
 * `:data:calendar`, and `:app` without coupling weather and calendar data modules.
 */
object LocalTimeFormatters {

    data class LocaleFormatters(
        val localeTag: String,
        val time24h: DateTimeFormatter,
        val time12h: DateTimeFormatter,
        val day: DateTimeFormatter,
        val monthDay: DateTimeFormatter,
        val dayMonthDay: DateTimeFormatter,
        val monthDayTime24h: DateTimeFormatter,
        val monthDayTime12h: DateTimeFormatter
    )

    @Volatile
    private var cached: LocaleFormatters? = null

    fun current(): LocaleFormatters {
        val locale = Locale.getDefault()
        val tag = locale.toLanguageTag()
        cached?.takeIf { it.localeTag == tag }?.let { return it }
        return LocaleFormatters(
            localeTag = tag,
            time24h = DateTimeFormatter.ofPattern("HH:mm", locale),
            time12h = DateTimeFormatter.ofPattern("h:mm a", locale),
            day = DateTimeFormatter.ofPattern("EEE", locale),
            monthDay = DateTimeFormatter.ofPattern("MMM d", locale),
            dayMonthDay = DateTimeFormatter.ofPattern("EEE, MMM d", locale),
            monthDayTime24h = DateTimeFormatter.ofPattern("MMM d, HH:mm", locale),
            monthDayTime12h = DateTimeFormatter.ofPattern("MMM d, h:mm a", locale)
        ).also { cached = it }
    }

    fun formatLocalTime(epochMillis: Long, is24Hour: Boolean): String {
        val fmts = current()
        val fmt = if (is24Hour) fmts.time24h else fmts.time12h
        return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(fmt)
    }

    fun formatLocalMonthDayTime(epochMillis: Long, is24Hour: Boolean): String {
        val fmts = current()
        val fmt = if (is24Hour) fmts.monthDayTime24h else fmts.monthDayTime12h
        return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(fmt)
    }

    fun formatDayMonthDay(date: LocalDate): String =
        date.format(current().dayMonthDay)
}
