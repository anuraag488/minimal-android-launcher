package com.anu.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchMatcherTest {

    @Test
    fun labelRelevanceTiersOrderPrefixWordSubstringAcronymPackageFuzzy() {
        assertEquals(0, AppSearchMatcher.labelOrPackageMatchRank("Firefox", "org.mozilla.firefox", "fire"))
        assertEquals(1, AppSearchMatcher.labelOrPackageMatchRank("Google Maps", "com.google.android.apps.maps", "map"))
        assertEquals(1, AppSearchMatcher.labelOrPackageMatchRank("WhatsApp", "com.whatsapp", "app"))
        assertEquals(2, AppSearchMatcher.labelOrPackageMatchRank("Telegram", "org.telegram.messenger", "leg"))
        assertEquals(3, AppSearchMatcher.labelOrPackageMatchRank("HDFC Bank", "com.snapwork.hdfc", "hb"))
        assertEquals(4, AppSearchMatcher.labelOrPackageMatchRank("Where is My Train", "com.whereismytrain.android", "wm"))
        assertEquals(5, AppSearchMatcher.labelOrPackageMatchRank("X", "com.twitter.android", "twitter"))
        assertEquals(6, AppSearchMatcher.labelOrPackageMatchRank("X", "com.twitter.android", "witt"))
        assertEquals(7, AppSearchMatcher.labelOrPackageMatchRank("Termux", "com.termux", "trmx"))
        assertEquals(-1, AppSearchMatcher.labelOrPackageMatchRank("Calculator", "com.android.calculator2", "zzz"))
    }

    @Test
    fun packageMatchSkipsGenericRootsUnlessQueryHasDot() {
        assertEquals(-1, AppSearchMatcher.packageMatchRank("com.example.demo", "com"))
        assertEquals(0, AppSearchMatcher.packageMatchRank("com.example.demo", "com.ex"))
        assertEquals(0, AppSearchMatcher.packageMatchRank("com.example.demo", "exam"))
        assertEquals(-1, AppSearchMatcher.packageMatchRank("com.example.demo", "e"))
    }

    @Test
    fun acronymMatchesCamelCaseAndSpaces() {
        assertEquals(0, AppSearchMatcher.acronymMatchRank("Where is My Train", "wimt"))
        assertEquals(0, AppSearchMatcher.acronymMatchRank("MyPortfolio", "mp"))
        assertEquals(1, AppSearchMatcher.acronymMatchRank("Where is My Train", "wt"))
        assertEquals(-1, AppSearchMatcher.acronymMatchRank("Calendar", "ca"))
    }

    @Test
    fun fuzzySubsequenceEnforcesWordBoundaryAndSpan() {
        assertTrue(AppSearchMatcher.fuzzySubsequenceMatch("WhatsApp", "wsp"))
        assertTrue(AppSearchMatcher.fuzzySubsequenceMatch("GPay", "gpy"))
        assertFalse(AppSearchMatcher.fuzzySubsequenceMatch("SupercalifragilisticexpialidociousZ", "sz"))
    }

    @Test
    fun t9MatchesPrefixMultiWordInitialsAndPackage() {
        assertEquals(1, AppSearchMatcher.t9MatchRank("WhatsApp", "com.whatsapp", "942"))
        assertEquals(1, AppSearchMatcher.t9MatchRank("HDFC Bank", "com.snapwork.hdfc", "43 22"))
        assertEquals(2, AppSearchMatcher.t9MatchRank("HDFC Bank", "com.snapwork.hdfc", "226"))
        assertEquals(3, AppSearchMatcher.t9MatchRank("HDFC Bank", "com.snapwork.hdfc", "42"))
        assertEquals(6, AppSearchMatcher.t9MatchRank("X", "com.twitter.android", "894"))
        assertEquals(-1, AppSearchMatcher.t9MatchRank("Calendar", "com.google.calendar", "100"))
    }

    @Test
    fun wordBoundaryCharDetectionHandlesSpacesAndCamelCase() {
        assertTrue(AppSearchMatcher.hasWordStartingWithChar("WhatsApp", 'A'))
        assertTrue(AppSearchMatcher.hasWordStartingWithChar("Google Maps", 'M'))
        assertFalse(AppSearchMatcher.hasWordStartingWithChar("Telegram", 'G'))
    }
}
