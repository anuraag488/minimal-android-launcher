package com.anu.launcher.service

import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationTextMatchMode
import java.time.Instant
import java.time.ZoneId

data class NotificationRuleDisplayResult(
    val forceIncludeInCard: Boolean = false,
    val isPinned: Boolean = false,
    val highlightColorArgb: Int? = null
)

object NotificationRuleEngine {

    private val OTP_KEYWORD_REGEX = Regex(
        "(?i)(?:otp|code|passcode|pin|verification|verify|security|login|sign[ -]?in|2fa|auth|one[- ]?time|token)"
    )
    private val OTP_DIGITS_REGEX = Regex("(?<!\\d)(\\d{4,8})(?!\\d)")
    private val OTP_SPLIT_SIX_REGEX = Regex("(?<![\\d-])(\\d{3})[-\\s](\\d{3})(?![\\d-])")
    private val DATE_LITERAL_REGEX = Regex(
        "(?:\\b(?:19|20)\\d{2}[-/.]\\d{1,2}[-/.]\\d{1,2}\\b|\\b\\d{1,2}[-/.]\\d{1,2}[-/.](?:19|20)\\d{2}\\b)"
    )
    private const val MAX_CACHED_REGEX = 64
    private val regexCacheLock = Any()
    private val regexCache = object : LinkedHashMap<String, Regex>(MAX_CACHED_REGEX + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Regex>?): Boolean =
            size > MAX_CACHED_REGEX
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
            if (rule.actionIncludeInCard) forceInclude = true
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
        val maskedDates = DATE_LITERAL_REGEX.replace(combined) { match -> " ".repeat(match.value.length) }
        val keywordMatches = OTP_KEYWORD_REGEX.findAll(maskedDates).toList()

        fun collectCandidates(source: String, includeSplitSix: Boolean): List<Pair<IntRange, String>> {
            val found = mutableListOf<Pair<IntRange, String>>()
            OTP_DIGITS_REGEX.findAll(source).forEach { m ->
                val digits = m.groupValues[1]
                found.add(m.range to digits)
            }
            if (includeSplitSix) {
                OTP_SPLIT_SIX_REGEX.findAll(source).forEach { m ->
                    val merged = m.groupValues[1] + m.groupValues[2]
                    found.add(m.range to merged)
                }
            }
            return found
        }

        if (keywordMatches.isNotEmpty()) {
            val candidates = collectCandidates(maskedDates, includeSplitSix = true)
            if (candidates.isNotEmpty()) {
                val best = candidates.minByOrNull { (range, _) ->
                    keywordMatches.minOf { kw ->
                        when {
                            range.first >= kw.range.last -> range.first - kw.range.last
                            else -> (kw.range.first - range.last).coerceAtLeast(0) + 120
                        }
                    }
                }
                if (best != null) return best.second
            }
            OTP_DIGITS_REGEX.find(combined)?.groupValues?.getOrNull(1)?.let { return it }
        }
        if (allowBareDigitsFallback) {
            OTP_DIGITS_REGEX.find(maskedDates)?.groupValues?.getOrNull(1)?.let { return it }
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
            NotificationTextMatchMode.REGEX -> runCatching {
                val compiled = synchronized(regexCacheLock) {
                    regexCache[trimmed] ?: Regex(trimmed, RegexOption.IGNORE_CASE).also { r ->
                        regexCache[trimmed] = r
                    }
                }
                compiled.containsMatchIn(target)
            }.getOrDefault(false)
        }
    }
}
