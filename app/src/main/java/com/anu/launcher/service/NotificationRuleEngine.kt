package com.anu.launcher.service

import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationTextMatchMode
import android.util.LruCache
import java.time.Instant
import java.time.ZoneId

data class NotificationRuleDisplayResult(
    val forceIncludeInCard: Boolean = false,
    val isPinned: Boolean = false,
    val highlightColorArgb: Int? = null
)

object NotificationRuleEngine {

    private const val OTP_KEYWORD_PATTERN =
        "(?:otp|code|passcode|pin|verification|verify|security|login|sign[ -]?in|2fa|auth|one[- ]?time|token)"
    private val OTP_KEYWORD_REGEX = Regex("(?i)$OTP_KEYWORD_PATTERN")
    private val OTP_AFTER_KEYWORD_REGEX = Regex("(?i)$OTP_KEYWORD_PATTERN[^\\d\\n]{0,24}\\b(\\d{4,8})\\b")
    private val OTP_BEFORE_KEYWORD_REGEX = Regex("(?i)\\b(\\d{4,8})\\b[^\\d\\n]{0,24}$OTP_KEYWORD_PATTERN")
    private val OTP_DIGITS_REGEX = Regex("\\b(\\d{4,8})\\b")
    private const val MAX_CACHED_REGEX = 64
    private const val MAX_REGEX_PATTERN_LENGTH = 256
    private const val MAX_REGEX_INPUT_LENGTH = 2_000
    private val regexCache = LruCache<String, Regex>(MAX_CACHED_REGEX)

    fun clearMemoryCaches() {
        regexCache.evictAll()
    }

    fun matches(
        rule: NotificationRule,
        packageName: String,
        title: String,
        text: String,
        isOngoing: Boolean,
        isMedia: Boolean,
        category: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!rule.enabled) return false

        val allowedPackages = rule.effectivePackageNames
        if (allowedPackages.isNotEmpty() && allowedPackages.none { it.equals(packageName, ignoreCase = true) }) {
            return false
        }

        val flagMatches = when (rule.flagFilter) {
            NotificationFlagFilter.ANY -> true
            NotificationFlagFilter.ONGOING_ONLY -> isOngoing
            NotificationFlagFilter.NON_ONGOING_ONLY -> !isOngoing
            NotificationFlagFilter.MEDIA_ONLY -> isMedia
            NotificationFlagFilter.NON_MEDIA_ONLY -> !isMedia
        }
        if (!flagMatches) return false

        if (!rule.categoryFilter.matchesCategory(category)) {
            return false
        }

        if (rule.timeWindowEnabled && !isWithinTimeWindow(rule.startMinuteOfDay, rule.endMinuteOfDay, nowMillis)) {
            return false
        }

        if (!matchesText(rule.titleMatchMode, rule.titlePattern, title)) return false
        if (!matchesText(rule.textMatchMode, rule.textPattern, text)) return false

        return true
    }

    fun matchingRules(
        rules: List<NotificationRule>,
        packageName: String,
        title: String,
        text: String,
        isOngoing: Boolean,
        isMedia: Boolean,
        category: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): List<NotificationRule> {
        if (rules.isEmpty()) return emptyList()
        return rules.filter { rule ->
            matches(
                rule = rule,
                packageName = packageName,
                title = title,
                text = text,
                isOngoing = isOngoing,
                isMedia = isMedia,
                category = category,
                nowMillis = nowMillis
            )
        }
    }

    fun evaluateDisplay(
        notification: ActiveNotificationItem,
        rules: List<NotificationRule>,
        nowMillis: Long = System.currentTimeMillis()
    ): NotificationRuleDisplayResult {
        if (rules.isEmpty()) return NotificationRuleDisplayResult()
        var forceInclude = false
        var pinned = false
        var highlightColor: Int? = null

        for (rule in rules) {
            if (!matches(
                    rule = rule,
                    packageName = notification.packageName,
                    title = notification.title,
                    text = notification.text,
                    isOngoing = notification.isOngoing,
                    isMedia = notification.isMedia,
                    category = notification.category,
                    nowMillis = nowMillis
                )
            ) {
                continue
            }
            if (rule.actionIncludeInNotificationsWidget) forceInclude = true
            if (rule.actionPinToTop) pinned = true
            if (rule.actionHighlight && highlightColor == null) {
                highlightColor = rule.highlightColorArgb
            }
        }
        return NotificationRuleDisplayResult(
            forceIncludeInCard = forceInclude,
            isPinned = pinned,
            highlightColorArgb = highlightColor
        )
    }

    fun extractOtpCode(title: String, body: String, allowBareDigitsFallback: Boolean = false): String? {
        val combined = "$title\n$body"
        if (OTP_KEYWORD_REGEX.containsMatchIn(combined)) {
            OTP_AFTER_KEYWORD_REGEX.find(combined)?.groupValues?.getOrNull(1)?.let { return it }
            OTP_BEFORE_KEYWORD_REGEX.find(combined)?.groupValues?.getOrNull(1)?.let { return it }
            OTP_DIGITS_REGEX.find(combined)?.groupValues?.getOrNull(1)?.let { return it }
        }
        if (allowBareDigitsFallback) {
            return OTP_DIGITS_REGEX.find(combined)?.groupValues?.getOrNull(1)
        }
        return null
    }

    fun nextTimeWindowBoundaryDelayMillis(
        rules: List<NotificationRule>,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        val windowedRules = rules.filter { it.enabled && it.timeWindowEnabled }
        if (windowedRules.isEmpty()) return null
        val zone = ZoneId.systemDefault()
        val nowZdt = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val today = nowZdt.toLocalDate()
        var earliestMillis = Long.MAX_VALUE

        fun considerMinute(minuteOfDay: Int) {
            val clamped = minuteOfDay.coerceIn(0, 1439)
            val hour = clamped / 60
            val minute = clamped % 60
            var candidate = today.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
            if (candidate <= nowMillis) {
                candidate = today.plusDays(1).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
            }
            if (candidate < earliestMillis) {
                earliestMillis = candidate
            }
        }

        windowedRules.forEach { rule ->
            val s = rule.startMinuteOfDay.coerceIn(0, 1439)
            val e = rule.endMinuteOfDay.coerceIn(0, 1439)
            if ((e + 1) % 1440 == s) return@forEach
            considerMinute(s)
            considerMinute((e + 1) % 1440)
        }
        if (earliestMillis == Long.MAX_VALUE) return null
        return (earliestMillis - nowMillis).coerceAtLeast(1_000L)
    }

    private fun isWithinTimeWindow(startMin: Int, endMin: Int, nowMillis: Long): Boolean {
        val localTime = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalTime()
        val currentMin = localTime.hour * 60 + localTime.minute
        val s = startMin.coerceIn(0, 1439)
        val e = endMin.coerceIn(0, 1439)
        return if (s <= e) {
            currentMin in s..e
        } else {
            // Overnight window (e.g. 22:00 -> 07:00)
            currentMin >= s || currentMin <= e
        }
    }

    private fun matchesText(mode: NotificationTextMatchMode, pattern: String, target: String): Boolean {
        if (mode == NotificationTextMatchMode.IGNORE) return true
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return true
        return when (mode) {
            NotificationTextMatchMode.IGNORE -> true
            NotificationTextMatchMode.CONTAINS -> target.contains(trimmed, ignoreCase = true)
            NotificationTextMatchMode.STARTS_WITH -> target.trimStart().startsWith(trimmed, ignoreCase = true)
            NotificationTextMatchMode.REGEX -> {
                if (trimmed.length > MAX_REGEX_PATTERN_LENGTH) return false
                val boundedTarget = if (target.length > MAX_REGEX_INPUT_LENGTH) {
                    target.substring(0, MAX_REGEX_INPUT_LENGTH)
                } else {
                    target
                }
                runCatching {
                    val compiled = regexCache.get(trimmed) ?: Regex(trimmed, RegexOption.IGNORE_CASE).also { r ->
                        regexCache.put(trimmed, r)
                    }
                    compiled.containsMatchIn(boundedTarget)
                }.getOrDefault(false)
            }
        }
    }
}
