package com.anu.launcher.data

import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationCardContainerSource
import com.anu.launcher.model.NotificationCardContainerSortMode
import com.anu.launcher.model.NotificationCardContainerStyle
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationTextMatchMode
import com.anu.launcher.model.ThemeModeOption
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherSerializationCodecTest {

    @Test
    fun settingsDtoRoundTripRespectsIncludeApiKeysAndIgnoresUnknownFields() {
        val original = LauncherSettings(
            homeColumns = 5,
            homeRows = 7,
            drawerColumns = 4,
            themeMode = ThemeModeOption.TRANSPARENT,
            notificationCardSearchPosition = NotificationCardSearchPosition.BOTTOM_CENTER,
            weatherApiKey = "secret-google-key",
            openWeatherApiKey = "secret-owm-key",
            notificationIncludePackages = listOf("com.a", "com.b")
        )

        val withKeysJson = LauncherJson.codec.encodeToString(original.toDto(includeApiKeys = true))
        val decodedWithKeys = LauncherJson.codec.decodeFromString<LauncherSettingsDto>(withKeysJson).toDomain()
        assertEquals("secret-google-key", decodedWithKeys.weatherApiKey)
        assertEquals("secret-owm-key", decodedWithKeys.openWeatherApiKey)
        assertEquals(ThemeModeOption.TRANSPARENT, decodedWithKeys.themeMode)
        assertEquals(NotificationCardSearchPosition.BOTTOM_CENTER, decodedWithKeys.notificationCardSearchPosition)
        assertEquals(listOf("com.a", "com.b"), decodedWithKeys.notificationIncludePackages)

        val withoutKeysJson = LauncherJson.codec.encodeToString(original.toDto(includeApiKeys = false))
        assertFalse(withoutKeysJson.contains("secret-google-key"))
        assertFalse(withoutKeysJson.contains("secret-owm-key"))
        val decodedWithoutKeys = LauncherJson.codec.decodeFromString<LauncherSettingsDto>(withoutKeysJson).toDomain()
        assertEquals("", decodedWithoutKeys.weatherApiKey)
        assertEquals("", decodedWithoutKeys.openWeatherApiKey)

        // Forward compatibility: unknown keys must be ignored without throwing
        val futureJson = """{"homeColumns":5,"brandNewFutureSetting":true,"unknownObj":{"nested":123}}"""
        val decodedFuture = LauncherJson.codec.decodeFromString<LauncherSettingsDto>(futureJson).toDomain()
        assertEquals(5, decodedFuture.homeColumns)
    }

    @Test
    fun homePagesDtoRoundTripPreservesOverridesAndSkipsUnknownFutureItemTypes() {
        val settings = LauncherSettings(homeColumns = 4, homeRows = 6)
        val pages = listOf(
            HomePage(
                id = "page_1",
                verticalScrollEnabled = true,
                items = listOf(
                    HomeItem.AppShortcut(id = "app_1", appKey = "com.demo/Main", col = 0, row = 0),
                    HomeItem.NotificationCard(
                        id = "hub_1",
                        col = 0,
                        row = 2,
                        colSpan = 8,
                        rowSpan = 6,
                        hideCardBackgroundOverride = true,
                        searchPositionOverride = NotificationCardSearchPosition.BOTTOM_RIGHT,
                        enabledContainerIdsOverride = emptyList()
                    )
                )
            )
        )

        val encoded = LauncherJson.pretty.encodeToString(pages.toHomePageDtos(resolveProvider = null))
        val decodedDtos = LauncherJson.codec.decodeFromString<List<HomePageDto>>(encoded)
        val withUnknownItem = listOf(
            decodedDtos[0].copy(
                items = decodedDtos[0].items + HomeItemDto(id = "future_1", type = "future_widget_v99", col = 0, row = 10)
            )
        )
        val restored = withUnknownItem.toDomainHomePages(
            foldersMap = emptyMap(),
            shortcutsMap = emptyMap(),
            contactsMap = emptyMap(),
            settings = settings
        )

        assertEquals(1, restored.size)
        assertTrue(restored[0].verticalScrollEnabled)
        assertEquals(2, restored[0].items.size)
        val hub = restored[0].items[1] as HomeItem.NotificationCard
        assertEquals(true, hub.hideCardBackgroundOverride)
        assertEquals(NotificationCardSearchPosition.BOTTOM_RIGHT, hub.searchPositionOverride)
        assertEquals(emptyList<String>(), hub.enabledContainerIdsOverride)
    }

    @Test
    fun notificationRulesAndContainersRoundTrip() {
        val rules = listOf(
            NotificationRule(
                id = "rule_1",
                name = "VIP",
                packageNames = listOf("com.chat.app"),
                titleMatchMode = NotificationTextMatchMode.CONTAINS,
                titlePattern = "Urgent",
                actionPinToTop = true,
                actionHighlight = true
            )
        )
        val ruleJson = LauncherJson.codec.encodeToString(rules.toNotificationRuleDtos())
        val restoredRules = LauncherJson.codec.decodeFromString<List<NotificationRuleDto>>(ruleJson).toDomainNotificationRules()
        assertEquals(1, restoredRules.size)
        assertEquals("VIP", restoredRules[0].name)
        assertTrue(restoredRules[0].actionPinToTop)

        val containers = listOf(
            NotificationCardItemContainer(
                id = "c1",
                title = "Top",
                sources = listOf(NotificationCardContainerSource.MOST_USED, NotificationCardContainerSource.PINNED),
                style = NotificationCardContainerStyle.CHIPS,
                sortMode = NotificationCardContainerSortMode.MOST_USED,
                maxItems = 8,
                sourceMaxItems = mapOf(
                    NotificationCardContainerSource.MOST_USED to 5,
                    NotificationCardContainerSource.PINNED to 3
                )
            )
        )
        val cJson = LauncherJson.codec.encodeToString(containers.toContainerDtos())
        val restoredContainers = LauncherJson.codec.decodeFromString<List<NotificationCardItemContainerDto>>(cJson).toDomainContainers()
        assertEquals(1, restoredContainers.size)
        assertEquals(5, restoredContainers[0].sourceMaxItems[NotificationCardContainerSource.MOST_USED])
        assertEquals(3, restoredContainers[0].sourceMaxItems[NotificationCardContainerSource.PINNED])
    }
}
