package com.anu.launcher.service

import com.anu.launcher.model.NotificationCategoryFilter
import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationTextMatchMode
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class NotificationRuleDisplayResult(
    val forceIncludeInCard: Boolean = false,
    val isPinned: Boolean = false,
    val highlightColorArgb: Int? = null
)

object NotificationRuleEngine {

    private val OTP_KEYWORD_REGEX = Regex(
        "(?i)(?:otp|code|passcode|pin|verification|verify|security|login|sign[ -]?in|2fa|auth|one[- ]?time|token)"
    )
    private val OTP_DIGITS_REGEX = Regex("\\b(\\d{4,8})\\b")
    private const val MAX_CACHED_REGEX = 64
    private val regexCache = ConcurrentHashMap<String, Regex>()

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
        if (OTP_KEYWORD_REGEX.containsMatchIn(combined)) {
            OTP_DIGITS_REGEX.find(combined)?.groupValues?.getOrNull(1)?.let { return it }
        }
        if (allowBareDigitsFallback) {
            return OTP_DIGITS_REGEX.find(combined)?.groupValues?.getOrNull(1)
        }
        return null
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 1439)
        val h = clamped / 60
        val m = clamped % 60
        return String.format(Locale.getDefault(), "%02d:%02d", h, m)
    }

    fun summarizeApps(labels: List<String>, packageNames: List<String>): String {
        val display = if (labels.isNotEmpty()) labels else packageNames
        return when (display.size) {
            0 -> "Any app"
            1 -> display[0]
            2 -> "${display[0]}, ${display[1]}"
            else -> "${display[0]}, ${display[1]} +${display.size - 2}"
        }
    }

    fun summarizeConditions(rule: NotificationRule): String {
        val parts = buildList {
            add(summarizeApps(rule.effectiveAppLabels, rule.effectivePackageNames))
            if (rule.categoryFilter != NotificationCategoryFilter.ANY) {
                add("Category: ${rule.categoryFilter.label}")
            }
            if (rule.titleMatchMode != NotificationTextMatchMode.IGNORE && rule.titlePattern.isNotBlank()) {
                add("Title ${rule.titleMatchMode.label.lowercase()} \"${rule.titlePattern}\"")
            }
            if (rule.textMatchMode != NotificationTextMatchMode.IGNORE && rule.textPattern.isNotBlank()) {
                add("Text ${rule.textMatchMode.label.lowercase()} \"${rule.textPattern}\"")
            }
            if (rule.flagFilter != NotificationFlagFilter.ANY) {
                add(rule.flagFilter.label)
            }
            if (rule.timeWindowEnabled) {
                add("${formatMinuteOfDay(rule.startMinuteOfDay)}–${formatMinuteOfDay(rule.endMinuteOfDay)}")
            }
        }
        return parts.joinToString(" • ")
    }

    fun actionBadges(rule: NotificationRule): List<String> = buildList {
        if (rule.actionIncludeInCard) add("Include in card")
        if (rule.actionPinToTop) add("Pin to top")
        if (rule.actionHighlight) add("Highlight")
        if (rule.actionAutoCopyOtp) add("Auto-copy OTP")
        if (rule.actionAutoTap && rule.autoTapActionQuery.isNotBlank()) add("Tap \"${rule.autoTapActionQuery}\"")
        if (rule.actionSnooze) add("Snooze ${rule.snoozeDurationMinutes}m")
        if (rule.actionAutoDismiss) add("Auto-dismiss")
    }

    private fun isWithinTimeWindow(startMin: Int, endMin: Int, nowMillis: Long): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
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
                val compiled = regexCache[trimmed] ?: Regex(trimmed, RegexOption.IGNORE_CASE).also { r ->
                    if (regexCache.size >= MAX_CACHED_REGEX) regexCache.clear()
                    regexCache[trimmed] = r
                }
                compiled.containsMatchIn(target)
            }.getOrDefault(false)
        }
    }
}
