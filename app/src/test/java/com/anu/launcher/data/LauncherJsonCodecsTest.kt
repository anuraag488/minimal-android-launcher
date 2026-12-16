package com.anu.launcher.data

import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationCardContainerSource
import com.anu.launcher.model.NotificationCardContainerStyle
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.NotificationCategoryFilter
import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationTextMatchMode
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WeatherProviderOption
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherJsonCodecsTest {

    @Test
    fun launcherSettingsRoundTripsThroughJsonAndClampsOutOfRangeValues() {
        val original = LauncherSettings(
            themeMode = ThemeModeOption.TRANSPARENT,
            homeColumns = 5,
            homeRows = 8,
            drawerSectionOrder = listOf(
                DrawerSectionOption.NEWLY_INSTALLED,
                DrawerSectionOption.PINNED,
                DrawerSectionOption.FOLDERS,
                DrawerSectionOption.NOTIFICATIONS,
                DrawerSectionOption.MOST_USED,
                DrawerSectionOption.RECENT_SEARCHES,
                DrawerSectionOption.OTHER_APPS
            ),
            hiddenDrawerSections = setOf(DrawerSectionOption.RECENT_SEARCHES),
            weatherProvider = WeatherProviderOption.OPEN_WEATHER_MAP,
            weatherUpdateIntervalMinutes = 45,
            weatherUseFahrenheit = true,
            hideOngoingNotifications = true,
            notificationHistoryLimit = 250
        )

        val json = launcherSettingsToJson(original)
        val restored = parseLauncherSettingsJson(json)

        assertEquals(original.themeMode, restored.themeMode)
        assertEquals(original.homeColumns, restored.homeColumns)
        assertEquals(original.homeRows, restored.homeRows)
        assertEquals(original.drawerSectionOrder, restored.drawerSectionOrder)
        assertEquals(original.hiddenDrawerSections, restored.hiddenDrawerSections)
        assertEquals(original.weatherProvider, restored.weatherProvider)
        assertEquals(original.weatherUpdateIntervalMinutes, restored.weatherUpdateIntervalMinutes)
        assertEquals(original.weatherUseFahrenheit, restored.weatherUseFahrenheit)
        assertEquals(original.hideOngoingNotifications, restored.hideOngoingNotifications)
        assertEquals(original.notificationHistoryLimit, restored.notificationHistoryLimit)

        val clamped = parseLauncherSettingsJson(JSONObject().put("homeColumns", 99).put("homeRows", 1))
        assertEquals(8, clamped.homeColumns)
        assertEquals(4, clamped.homeRows)
    }

    @Test
    fun notificationRulesAndContainersRoundTripThroughJson() {
        val rules = listOf(
            NotificationRule(
                id = "rule_1",
                name = "OTP Copier",
                packageNames = listOf("com.bank.app"),
                titleMatchMode = NotificationTextMatchMode.CONTAINS,
                titlePattern = "OTP",
                flagFilter = NotificationFlagFilter.NON_ONGOING_ONLY,
                categoryFilter = NotificationCategoryFilter.MESSAGE,
                timeWindowEnabled = true,
                startMinuteOfDay = 8 * 60,
                endMinuteOfDay = 21 * 60,
                actionAutoCopyOtp = true,
                actionPinToTop = true
            )
        )
        val parsedRules = parseNotificationRulesJson(notificationRulesToJson(rules))
        assertEquals(1, parsedRules.size)
        assertEquals("OTP Copier", parsedRules.first().name)
        assertEquals(NotificationTextMatchMode.CONTAINS, parsedRules.first().titleMatchMode)
        assertTrue(parsedRules.first().actionAutoCopyOtp)

        val containers = listOf(
            NotificationCardItemContainer(
                id = "cont_new",
                title = "Newly Installed",
                sources = listOf(
                    NotificationCardContainerSource.NEWLY_INSTALLED,
                    NotificationCardContainerSource.PINNED
                ),
                style = NotificationCardContainerStyle.HORIZONTAL_ROW,
                columns = 5,
                maxItems = 10,
                sourceMaxItems = mapOf(
                    NotificationCardContainerSource.NEWLY_INSTALLED to 4,
                    NotificationCardContainerSource.PINNED to 6
                )
            )
        )
        val parsedContainers = parseNotificationCardContainersJson(
            notificationCardContainersToJson(containers)
        )
        assertEquals(1, parsedContainers.size)
        assertEquals(containers.first().sources, parsedContainers.first().sources)
        assertEquals(containers.first().sourceMaxItems, parsedContainers.first().sourceMaxItems)
    }

    @Test
    fun homePagesRoundTripThroughJson() {
        val settings = LauncherSettings(homeColumns = 5, homeRows = 8)
        val pages = listOf(
            HomePage(
                id = "p0",
                verticalScrollEnabled = true,
                items = listOf(
                    HomeItem.AppShortcut(id = "a1", appKey = "com.example/Main", col = 2, row = 4),
                    HomeItem.NotificationCard(id = "n1", col = 0, row = 6, colSpan = 10, rowSpan = 4)
                )
            )
        )

        val parsed = parseHomePagesJson(
            pagesArray = homePagesToJson(pages, resolveProvider = null),
            foldersMap = emptyMap(),
            shortcutsMap = mutableMapOf(),
            contactsMap = emptyMap(),
            settings = settings
        )

        assertEquals(1, parsed.size)
        assertTrue(parsed.first().verticalScrollEnabled)
        assertEquals(2, parsed.first().items.size)
        assertEquals("a1", parsed.first().items[0].id)
        assertEquals("n1", parsed.first().items[1].id)
    }
}
