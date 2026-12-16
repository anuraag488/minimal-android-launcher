package com.anu.launcher.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewlyInstalledConfigTest {

    @Test
    fun newlyInstalledRespectsThreeDayWindowFirstOpenAndSystemFlag() {
        val now = 10L * 24L * 60L * 60L * 1000L
        val oneDayAgo = now - (24L * 60L * 60L * 1000L)
        val fourDaysAgo = now - (4L * 24L * 60L * 60L * 1000L)

        val freshUnopened = AppInfo(
            label = "Fresh",
            packageName = "com.app.fresh",
            activityName = ".Main",
            icon = null,
            firstInstallTime = oneDayAgo,
            isSystemApp = false
        )
        val freshOpened = AppInfo(
            label = "Opened",
            packageName = "com.app.opened",
            activityName = ".Main",
            icon = null,
            firstInstallTime = oneDayAgo,
            isSystemApp = false
        )
        val reinstalledAfterOldLaunch = AppInfo(
            label = "Reinstalled",
            packageName = "com.app.reinstalled",
            activityName = ".Main",
            icon = null,
            firstInstallTime = now - 60_000L,
            isSystemApp = false
        )
        val expiredApp = AppInfo(
            label = "Old",
            packageName = "com.app.old",
            activityName = ".Main",
            icon = null,
            firstInstallTime = fourDaysAgo,
            isSystemApp = false
        )
        val systemApp = AppInfo(
            label = "System",
            packageName = "com.android.sys",
            activityName = ".Main",
            icon = null,
            firstInstallTime = oneDayAgo,
            isSystemApp = true
        )

        val state = LauncherState(
            appUsageStats = mapOf(
                freshOpened.key to AppUsageStats(score = 1.0, lastLaunchMillis = oneDayAgo + 5_000L),
                reinstalledAfterOldLaunch.key to AppUsageStats(score = 1.0, lastLaunchMillis = fourDaysAgo)
            )
        )

        assertTrue(NewlyInstalledConfig.isNewlyInstalled(freshUnopened, state, now))
        assertFalse(NewlyInstalledConfig.isNewlyInstalled(freshOpened, state, now))
        assertTrue(NewlyInstalledConfig.isNewlyInstalled(reinstalledAfterOldLaunch, state, now))
        assertFalse(NewlyInstalledConfig.isNewlyInstalled(expiredApp, state, now))
        assertFalse(NewlyInstalledConfig.isNewlyInstalled(systemApp, state, now))

        val resolved = NewlyInstalledConfig.resolveNewlyInstalledApps(
            allApps = listOf(freshUnopened, freshOpened, reinstalledAfterOldLaunch, expiredApp, systemApp),
            state = state,
            nowMillis = now
        )
        assertEquals(listOf(reinstalledAfterOldLaunch.key, freshUnopened.key), resolved.map { it.key })
    }

    @Test
    fun sanitizeOrderPreservesCustomOrderAndAppendsMissingSections() {
        val partial = listOf(DrawerSectionOption.FOLDERS, DrawerSectionOption.PINNED)
        val sanitized = DrawerSectionOption.sanitizeOrder(partial)

        assertEquals(DrawerSectionOption.DEFAULT_ORDER.size, sanitized.size)
        assertEquals(DrawerSectionOption.FOLDERS, sanitized[0])
        assertEquals(DrawerSectionOption.PINNED, sanitized[1])
        assertTrue(DrawerSectionOption.NEWLY_INSTALLED in sanitized)
    }

    @Test
    fun appUsageStatsHalfLifeDecaysByHalfAfterSevenDays() {
        val start = 1_000_000L
        val stats = AppUsageStats(score = 10.0, lastLaunchMillis = start, totalLaunches = 10)
        val afterHalfLife = start + MostUsedConfig.HALF_LIFE_MILLIS.toLong()
        assertEquals(5.0, stats.effectiveScore(afterHalfLife), 0.01)

        val nanStats = AppUsageStats(score = Double.NaN, lastLaunchMillis = start)
        assertEquals(0.0, nanStats.effectiveScore(start), 0.0001)
    }
}
