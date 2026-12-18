package com.anu.launcher.service

import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationTextMatchMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class NotificationRuleEngineTest {

    @Test
    fun extractOtpSkipsDatesAndPicksNearestCodeAfterKeyword() {
        assertEquals(
            "849201",
            NotificationRuleEngine.extractOtpCode(
                title = "Bank Alert",
                body = "2026-12-18: Your verification code is 849201. Do not share."
            )
        )
        assertEquals(
            "4829",
            NotificationRuleEngine.extractOtpCode(
                title = "Login",
                body = "On 18/12/2026 use OTP 4829 to sign in."
            )
        )
        assertEquals(
            "551122",
            NotificationRuleEngine.extractOtpCode(
                title = "Order #998877",
                body = "Your security verification code: 551122"
            )
        )
    }

    @Test
    fun extractOtpSupportsHyphenAndSpaceSplitSixDigitCodes() {
        assertEquals(
            "123456",
            NotificationRuleEngine.extractOtpCode("2FA", "Your login passcode is 123-456")
        )
        assertEquals(
            "654321",
            NotificationRuleEngine.extractOtpCode("Security", "Verification code: 654 321")
        )
    }

    @Test
    fun extractOtpRespectsFallbackFlagForNonOtpMessages() {
        assertNull(
            NotificationRuleEngine.extractOtpCode(
                title = "Shipment update",
                body = "Order 998877 has left the warehouse",
                allowBareDigitsFallback = false
            )
        )
        assertEquals(
            "998877",
            NotificationRuleEngine.extractOtpCode(
                title = "Shipment update",
                body = "Order 998877 has left the warehouse",
                allowBareDigitsFallback = true
            )
        )
    }

    @Test
    fun ruleMatchesPackageTextRegexAndFlagsSafely() {
        val rule = NotificationRule(
            id = "r1",
            name = "Bank OTP",
            enabled = true,
            packageNames = listOf("com.example.bank"),
            titleMatchMode = NotificationTextMatchMode.STARTS_WITH,
            titlePattern = "Alert",
            textMatchMode = NotificationTextMatchMode.REGEX,
            textPattern = "code\\s+is\\s+\\d{6}",
            flagFilter = NotificationFlagFilter.NON_ONGOING_ONLY,
            actionAutoCopyOtp = true
        )

        assertTrue(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "com.example.bank",
                title = "Alert: Login",
                text = "Your code is 123456",
                isOngoing = false,
                isMedia = false
            )
        )
        assertFalse(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "com.other.app",
                title = "Alert: Login",
                text = "Your code is 123456",
                isOngoing = false,
                isMedia = false
            )
        )
        assertFalse(
            NotificationRuleEngine.matches(
                rule = rule,
                packageName = "com.example.bank",
                title = "Alert: Login",
                text = "Your code is 123456",
                isOngoing = true,
                isMedia = false
            )
        )

        val brokenRegexRule = rule.copy(textPattern = "[unclosed(")
        assertFalse(
            NotificationRuleEngine.matches(
                rule = brokenRegexRule,
                packageName = "com.example.bank",
                title = "Alert: Login",
                text = "Your code is 123456",
                isOngoing = false,
                isMedia = false
            )
        )
    }

    @Test
    fun timeWindowHandlesDaytimeAndOvernightRanges() {
        val zone = ZoneId.systemDefault()
        val day = LocalDate.of(2026, 12, 18)
        val at1000 = day.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val at2330 = day.atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
        val at0300 = day.atTime(3, 0).atZone(zone).toInstant().toEpochMilli()

        val workHoursRule = NotificationRule(
            id = "work",
            name = "Work",
            timeWindowEnabled = true,
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 17 * 60
        )
        assertTrue(NotificationRuleEngine.matches(workHoursRule, "pkg", "t", "b", false, false, nowMillis = at1000))
        assertFalse(NotificationRuleEngine.matches(workHoursRule, "pkg", "t", "b", false, false, nowMillis = at2330))

        val nightRule = NotificationRule(
            id = "night",
            name = "Quiet",
            timeWindowEnabled = true,
            startMinuteOfDay = 22 * 60,
            endMinuteOfDay = 7 * 60
        )
        assertTrue(NotificationRuleEngine.matches(nightRule, "pkg", "t", "b", false, false, nowMillis = at2330))
        assertTrue(NotificationRuleEngine.matches(nightRule, "pkg", "t", "b", false, false, nowMillis = at0300))
        assertFalse(NotificationRuleEngine.matches(nightRule, "pkg", "t", "b", false, false, nowMillis = at1000))

        val nextDelay = NotificationRuleEngine.nextTimeWindowBoundaryDelayMillis(listOf(workHoursRule), nowMillis = at1000)
        assertNotNull(nextDelay)
        assertTrue(nextDelay!! > 0L)
        assertNull(NotificationRuleEngine.nextTimeWindowBoundaryDelayMillis(emptyList(), nowMillis = at1000))
    }
}
