package com.anu.launcher.data
import com.anu.launcher.core.LauncherLogger

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
data class UpcomingCalendarEvent(
    val eventId: Long,
    val title: String,
    val beginMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val displayColor: Int
)

object CalendarRepository {

    private const val TAG = "CalendarRepository"
    private const val LOOKAHEAD_DAYS_MS = 30L * 24L * 60L * 60L * 1000L
    private const val ALL_DAY_LOOKBACK_MS = 24L * 60L * 60L * 1000L
    private val WHITESPACE_REGEX = Regex("\\s+")

    private data class LocaleFormatters(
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
    private var cachedFormatters: LocaleFormatters? = null

    private fun currentFormatters(): LocaleFormatters {
        val locale = Locale.getDefault()
        val tag = locale.toLanguageTag()
        cachedFormatters?.takeIf { it.localeTag == tag }?.let { return it }
        return LocaleFormatters(
            localeTag = tag,
            time24h = DateTimeFormatter.ofPattern("HH:mm", locale),
            time12h = DateTimeFormatter.ofPattern("h:mm a", locale),
            day = DateTimeFormatter.ofPattern("EEE", locale),
            monthDay = DateTimeFormatter.ofPattern("MMM d", locale),
            dayMonthDay = DateTimeFormatter.ofPattern("EEE, MMM d", locale),
            monthDayTime24h = DateTimeFormatter.ofPattern("MMM d, HH:mm", locale),
            monthDayTime12h = DateTimeFormatter.ofPattern("MMM d, h:mm a", locale)
        ).also { cachedFormatters = it }
    }

    fun formatLocalTime(epochMillis: Long, is24Hour: Boolean): String {
        val fmts = currentFormatters()
        val fmt = if (is24Hour) fmts.time24h else fmts.time12h
        return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(fmt)
    }

    fun formatLocalMonthDayTime(epochMillis: Long, is24Hour: Boolean): String {
        val fmts = currentFormatters()
        val fmt = if (is24Hour) fmts.monthDayTime24h else fmts.monthDayTime12h
        return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(fmt)
    }

    fun formatDayMonthDay(date: LocalDate): String =
        date.format(currentFormatters().dayMonthDay)

    fun hasCalendarPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadUpcomingEvents(
        context: Context,
        limit: Int = 4,
        nowMillis: Long = System.currentTimeMillis()
    ): List<UpcomingCalendarEvent> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission(context) || limit <= 0) return@withContext emptyList()

        val queryStart = nowMillis - ALL_DAY_LOOKBACK_MS
        val queryEnd = nowMillis + LOOKAHEAD_DAYS_MS
        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, queryStart)
        ContentUris.appendId(uriBuilder, queryEnd)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.SELF_ATTENDEE_STATUS
        )

        val selection = "${CalendarContract.Instances.VISIBLE} = 1"
        val sortOrder = "${CalendarContract.Instances.BEGIN} ASC, ${CalendarContract.Instances.END} ASC"

        val localZone = ZoneId.systemDefault()
        val todayLocal = Instant.ofEpochMilli(nowMillis).atZone(localZone).toLocalDate()
        val results = mutableListOf<UpcomingCalendarEvent>()
        val seenKeys = HashSet<Pair<Long, Long>>()
        val seenContentKeys = HashSet<String>()

        try {
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idxEventId = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val idxEnd = cursor.getColumnIndex(CalendarContract.Instances.END)
                val idxAllDay = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                val idxColor = cursor.getColumnIndex(CalendarContract.Instances.DISPLAY_COLOR)
                val idxStatus = cursor.getColumnIndex(CalendarContract.Instances.SELF_ATTENDEE_STATUS)

                while (cursor.moveToNext()) {
                    val status = if (idxStatus >= 0) cursor.getInt(idxStatus) else 0
                    if (status == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue

                    val eventId = if (idxEventId >= 0) cursor.getLong(idxEventId) else continue
                    val begin = if (idxBegin >= 0) cursor.getLong(idxBegin) else continue
                    val end = if (idxEnd >= 0) cursor.getLong(idxEnd) else begin
                    val allDay = if (idxAllDay >= 0) cursor.getInt(idxAllDay) != 0 else false

                    // Filter out already-finished events (handling UTC storage for all-day events properly)
                    if (allDay) {
                        if (end <= begin) {
                            val startUtcDate = Instant.ofEpochMilli(begin).atZone(ZoneOffset.UTC).toLocalDate()
                            if (startUtcDate.isBefore(todayLocal)) continue
                        } else {
                            val endUtcDate = Instant.ofEpochMilli(end).atZone(ZoneOffset.UTC).toLocalDate()
                            if (!endUtcDate.isAfter(todayLocal)) continue
                        }
                    } else {
                        if (end <= nowMillis) continue
                    }

                    val dedupKey = eventId to begin
                    if (!seenKeys.add(dedupKey)) continue

                    val title = if (idxTitle >= 0) cursor.getString(idxTitle)?.trim().orEmpty() else ""
                    val normalizedTitle = title.replace(WHITESPACE_REGEX, " ").lowercase(Locale.ROOT)
                    if (normalizedTitle.isNotEmpty()) {
                        val contentKey = if (allDay) {
                            val startUtcDay = Instant.ofEpochMilli(begin).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                            "allday|$normalizedTitle|$startUtcDay"
                        } else {
                            "timed|$normalizedTitle|${begin / 60_000L}|${end / 60_000L}"
                        }
                        if (!seenContentKeys.add(contentKey)) continue
                    }
                    val color = if (idxColor >= 0) cursor.getInt(idxColor) else 0xFF3B82F6.toInt()

                    results.add(
                        UpcomingCalendarEvent(
                            eventId = eventId,
                            title = title.ifEmpty { "(No title)" },
                            beginMillis = begin,
                            endMillis = end,
                            allDay = allDay,
                            displayColor = color
                        )
                    )
                }
            }
        } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.w(TAG, "Failed to query upcoming calendar events", err)
        }

        // Normalize sort key so today's all-day events sort cleanly alongside local timed events
        results
            .sortedBy { event ->
                if (event.allDay) {
                    val startDate = Instant.ofEpochMilli(event.beginMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    startDate.atStartOfDay(localZone).toInstant().toEpochMilli()
                } else {
                    event.beginMillis
                }
            }
            .take(limit)
    }

    fun formatEventSchedule(
        event: UpcomingCalendarEvent,
        is24Hour: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val localZone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMillis).atZone(localZone).toLocalDate()
        val tomorrow = today.plusDays(1)
        val fmts = currentFormatters()
        val timeFmt = if (is24Hour) fmts.time24h else fmts.time12h

        fun dayLabel(date: LocalDate): String = when {
            date == today -> "Today"
            date == tomorrow -> "Tomorrow"
            date.isAfter(today) && !date.isAfter(today.plusDays(6)) -> date.format(fmts.day)
            else -> date.format(fmts.monthDay)
        }

        if (event.allDay) {
            val startDate = Instant.ofEpochMilli(event.beginMillis).atZone(ZoneOffset.UTC).toLocalDate()
            val effectiveDate = if (startDate.isBefore(today)) today else startDate
            return "${dayLabel(effectiveDate)} • All day"
        }

        val startZdt = Instant.ofEpochMilli(event.beginMillis).atZone(localZone)
        val endZdt = Instant.ofEpochMilli(event.endMillis).atZone(localZone)
        if (event.beginMillis <= nowMillis && event.endMillis > nowMillis) {
            return "Now • until ${endZdt.format(timeFmt)}"
        }

        val startDate = startZdt.toLocalDate()
        return "${dayLabel(startDate)} • ${startZdt.format(timeFmt)}"
    }

    fun formatCompactEventSchedule(
        event: UpcomingCalendarEvent,
        is24Hour: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val localZone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMillis).atZone(localZone).toLocalDate()
        val tomorrow = today.plusDays(1)
        val fmts = currentFormatters()
        val timeFmt = if (is24Hour) fmts.time24h else fmts.time12h

        if (event.allDay) {
            val startDate = Instant.ofEpochMilli(event.beginMillis).atZone(ZoneOffset.UTC).toLocalDate()
            val effectiveDate = if (startDate.isBefore(today)) today else startDate
            return when {
                effectiveDate == today -> "Today"
                effectiveDate == tomorrow -> "Tmrw"
                effectiveDate.isAfter(today) && !effectiveDate.isAfter(today.plusDays(6)) -> effectiveDate.format(fmts.day)
                else -> effectiveDate.format(fmts.monthDay)
            }
        }

        if (event.beginMillis <= nowMillis && event.endMillis > nowMillis) {
            return "Now"
        }

        val startZdt = Instant.ofEpochMilli(event.beginMillis).atZone(localZone)
        val startDate = startZdt.toLocalDate()
        return when {
            startDate == today -> startZdt.format(timeFmt)
            startDate == tomorrow -> "Tmrw ${startZdt.format(timeFmt)}"
            startDate.isAfter(today) && !startDate.isAfter(today.plusDays(6)) ->
                "${startDate.format(fmts.day)} ${startZdt.format(timeFmt)}"
            else -> startDate.format(fmts.monthDay)
        }
    }
}
