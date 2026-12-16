package com.anu.launcher.service

import com.anu.launcher.model.NotificationCategoryFilter
import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationTextMatchMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class NotificationRuleEngineTest {

    private fun localTimeMillis(hour: Int, minute: Int): Long =
        LocalDate.of(2026, 12, 16)
            .atTime(hour, minute)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    @Test
    fun disabledRuleNeverMatches() {
        val rule = NotificationRule(
            id = "r1",
            name = "Disabled",
            enabled = false,
            packageNames = listOf("com.example.chat")
        )
        assertFalse(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "com.example.chat",
                title = "Hello",
                text = "World",
                isOngoing = false,
                isMedia = false
            )
        )
    }

    @Test
    fun packageFlagCategoryAndTextModesMatchCorrectly() {
        val rule = NotificationRule(
            id = "r2",
            name = "Bank Alerts",
            packageNames = listOf("com.bank.app"),
            titleMatchMode = NotificationTextMatchMode.STARTS_WITH,
            titlePattern = "Alert",
            textMatchMode = NotificationTextMatchMode.REGEX,
            textPattern = "debited\\s+\\$?\\d+",
            flagFilter = NotificationFlagFilter.NON_ONGOING_ONLY,
            categoryFilter = NotificationCategoryFilter.MESSAGE
        )

        assertTrue(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "COM.BANK.APP",
                title = "  Alert: Card",
                text = "Your account was debited $42 today",
                isOngoing = false,
                isMedia = false,
                category = "msg"
            )
        )
        assertFalse(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "com.bank.app",
                title = "Alert: Card",
                text = "Your account was debited $42 today",
                isOngoing = true,
                isMedia = false,
                category = "msg"
            )
        )
        assertFalse(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "com.bank.app",
                title = "Alert: Card",
                text = "Your account was debited $42 today",
                isOngoing = false,
                isMedia = false,
                category = "promo"
            )
        )
    }

    @Test
    fun invalidRegexFailsSafelyWithoutThrowing() {
        val rule = NotificationRule(
            id = "r3",
            name = "Broken Regex",
            textMatchMode = NotificationTextMatchMode.REGEX,
            textPattern = "[unclosed("
        )
        assertFalse(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "com.example.app",
                title = "Title",
                text = "Any body",
                isOngoing = false,
                isMedia = false
            )
        )
    }

    @Test
    fun overnightTimeWindowMatchesAcrossMidnight() {
        val rule = NotificationRule(
            id = "r4",
            name = "Night Quiet",
            timeWindowEnabled = true,
            startMinuteOfDay = 22 * 60,
            endMinuteOfDay = 7 * 60
        )

        assertTrue(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "com.example.app",
                title = "Ping",
                text = "Body",
                isOngoing = false,
                isMedia = false,
                nowMillis = localTimeMillis(23, 30)
            )
        )
        assertTrue(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "com.example.app",
                title = "Ping",
                text = "Body",
                isOngoing = false,
                isMedia = false,
                nowMillis = localTimeMillis(6, 45)
            )
        )
        assertFalse(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "com.example.app",
                title = "Ping",
                text = "Body",
                isOngoing = false,
                isMedia = false,
                nowMillis = localTimeMillis(14, 0)
            )
        )
    }

    @Test
    fun evaluateDisplayCombinesActionsAndUsesFirstHighlightColor() {
        val item = ActiveNotificationItem(
            key = "k1",
            packageName = "com.example.mail",
            appName = "Mail",
            title = "Urgent invoice",
            text = "Please review",
            postTime = 1_000L,
            isClearable = true,
            isOngoing = false,
            isMedia = false,
            appIcon = null,
            contentIntent = null,
            actions = emptyList()
        )
        val rules = listOf(
            NotificationRule(
                id = "a",
                name = "Highlight Blue",
                titleMatchMode = NotificationTextMatchMode.CONTAINS,
                titlePattern = "urgent",
                actionHighlight = true,
                highlightColorArgb = 0xFF2563EB.toInt()
            ),
            NotificationRule(
                id = "b",
                name = "Pin & Red",
                packageNames = listOf("com.example.mail"),
                actionIncludeInCard = true,
                actionPinToTop = true,
                actionHighlight = true,
                highlightColorArgb = 0xFFDC2626.toInt()
            )
        )

        val result = NotificationRuleEngine.evaluateDisplay(item, rules)
        assertTrue(result.forceIncludeInCard)
        assertTrue(result.isPinned)
        assertEquals(0xFF2563EB.toInt(), result.highlightColorArgb)
    }

    @Test
    fun extractOtpCodeRespectsKeywordRequirementAndBareFallback() {
        assertEquals(
            "482910",
            NotificationRuleEngine.extractOtpCode(
                title = "Security Alert",
                body = "Your verification code is 482910. Expires in 5 minutes."
            )
        )
        assertNull(
            NotificationRuleEngine.extractOtpCode(
                title = "Delivery",
                body = "Order 982134 has shipped.",
                allowBareDigitsFallback = false
            )
        )
        assertEquals(
            "982134",
            NotificationRuleEngine.extractOtpCode(
                title = "Delivery",
                body = "Order 982134 has shipped.",
                allowBareDigitsFallback = true
            )
        )
    }
}
