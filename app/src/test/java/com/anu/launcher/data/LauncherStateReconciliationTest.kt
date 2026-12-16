package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.FolderItemOrderKeys
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherStateReconciliationTest {

    @Test
    fun pruneEmptyPagesRemovesEmptyPagesAndUpdatesPrimaryIndex() {
        val state = LauncherState(
            pages = listOf(
                HomePage(id = "p0", items = emptyList()),
                HomePage(
                    id = "p1",
                    items = listOf(HomeItem.AppShortcut(id = "i1", appKey = "pkg.a/A"))
                ),
                HomePage(id = "p2", items = emptyList())
            ),
            primaryPageIndex = 1
        )

        val pruned = pruneEmptyPagesFromState(state)
        assertEquals(1, pruned.pages.size)
        assertEquals("p1", pruned.pages.first().id)
        assertEquals(0, pruned.primaryPageIndex)
    }

    @Test
    fun pruneOrphanPinnedShortcutsRemovesUnreferencedAndKeepsReferenced() {
        val keptSc = PinnedShortcut(id = "sc_kept", label = "Kept", packageName = "pkg.a", intentUri = "intent://kept")
        val orphanSc = PinnedShortcut(id = "sc_orphan", label = "Orphan", packageName = "pkg.b", intentUri = "intent://orphan")
        val orphanContact = CachedContact(lookupKey = "c_orphan", contactId = 10L, displayName = "Ghost")

        val state = LauncherState(
            pages = listOf(
                HomePage(
                    id = "p0",
                    items = listOf(HomeItem.PinnedShortcutRef(id = "ref1", shortcutId = "sc_kept"))
                )
            ),
            pinnedShortcuts = mapOf(keptSc.id to keptSc, orphanSc.id to orphanSc),
            cachedContacts = mapOf(orphanContact.lookupKey to orphanContact),
            hiddenDrawerItemKeys = setOf(
                DrawerHiddenItemKeys.forShortcut("sc_orphan"),
                DrawerHiddenItemKeys.forContact("c_orphan")
            )
        )

        val cleaned = pruneOrphanPinnedShortcuts(state)
        assertTrue("sc_kept" in cleaned.pinnedShortcuts)
        assertFalse("sc_orphan" in cleaned.pinnedShortcuts)
        assertTrue(cleaned.cachedContacts.isEmpty())
        assertTrue(cleaned.hiddenDrawerItemKeys.isEmpty())
    }

    @Test
    fun collectExclusivelyOwnedSubtreeSkipsSharedChildFolders() {
        val sharedChild = LauncherFolder(id = "f_shared", name = "Shared", appKeys = emptyList())
        val exclusiveChild = LauncherFolder(id = "f_excl", name = "Exclusive", appKeys = emptyList())
        val root = LauncherFolder(
            id = "f_root",
            name = "Root",
            appKeys = emptyList(),
            childFolderIds = listOf("f_shared", "f_excl")
        )
        val state = LauncherState(
            folders = mapOf(
                root.id to root,
                sharedChild.id to sharedChild,
                exclusiveChild.id to exclusiveChild
            ),
            drawerFolderIds = listOf("f_shared")
        )

        val subtree = collectExclusivelyOwnedSubtree(state, "f_root")
        assertEquals(setOf("f_root", "f_excl"), subtree)
    }

    @Test
    fun prepareRestoredStateHandlesRebindUnavailableWidgetsAndPreservesApiKeys() {
        val current = LauncherState(
            pages = listOf(
                HomePage(
                    id = "cur0",
                    items = listOf(HomeItem.Widget(id = "old_w", appWidgetId = 101, providerComponent = "pkg.old/W"))
                )
            ),
            settings = LauncherSettings(weatherApiKey = "secret-google-key", openWeatherApiKey = "secret-owm-key")
        )
        val unavailablePopup = LauncherBuiltinShortcuts.popupWidgetShortcut(
            label = "Dead Popup",
            appWidgetId = 202,
            providerComponent = "pkg.missing/Popup"
        )
        val restoredRaw = LauncherState(
            pages = listOf(
                HomePage(
                    id = "r0",
                    items = listOf(
                        HomeItem.Widget(id = "w_bound", appWidgetId = 301, providerComponent = "pkg.keep/W"),
                        HomeItem.Widget(id = "w_rebind", appWidgetId = 302, providerComponent = "pkg.installed/W"),
                        HomeItem.Widget(id = "w_missing", appWidgetId = 303, providerComponent = "pkg.gone/W"),
                        HomeItem.PinnedShortcutRef(id = "p_dead", shortcutId = unavailablePopup.id)
                    )
                )
            ),
            pinnedShortcuts = mapOf(unavailablePopup.id to unavailablePopup),
            settings = LauncherSettings(weatherApiKey = "", openWeatherApiKey = "")
        )

        val result = prepareRestoredState(
            currentState = current,
            restoredRaw = restoredRaw,
            isWidgetBound = { id -> id == 301 },
            isProviderInstalled = { comp -> comp == "pkg.installed/W" }
        )

        assertEquals(1, result.summary.widgetsNeedRebind)
        assertEquals(2, result.summary.skippedUnavailableWidgets)
        assertEquals(listOf(101), result.widgetIdsToDelete)
        assertEquals("secret-google-key", result.cleanedState.settings.weatherApiKey)
        assertEquals("secret-owm-key", result.cleanedState.settings.openWeatherApiKey)

        val remainingWidgets = result.cleanedState.pages.first().items.filterIsInstance<HomeItem.Widget>()
        assertEquals(2, remainingWidgets.size)
        assertEquals(301, remainingWidgets.first { it.id == "w_bound" }.appWidgetId)
        assertEquals(
            AppWidgetManager.INVALID_APPWIDGET_ID,
            remainingWidgets.first { it.id == "w_rebind" }.appWidgetId
        )
        assertTrue(result.cleanedState.pinnedShortcuts.isEmpty())
    }

    @Test
    fun reconcileInstalledAppsStateRemapsRenamedActivityAcrossState() {
        val oldKey = "com.example.notes/.OldMain"
        val newKey = "com.example.notes/.NewMain"
        val current = LauncherState(
            pages = listOf(
                HomePage(id = "p0", items = listOf(HomeItem.AppShortcut(id = "h1", appKey = oldKey)))
            ),
            folders = mapOf(
                "f1" to LauncherFolder(
                    id = "f1",
                    name = "Notes",
                    appKeys = listOf(oldKey),
                    customItemOrder = listOf(FolderItemOrderKeys.forApp(oldKey))
                )
            ),
            pinnedDrawerAppKeys = listOf(oldKey),
            pinnedDrawerItemOrder = listOf(DrawerPinnedItemKeys.forApp(oldKey)),
            hiddenDrawerItemKeys = setOf(DrawerHiddenItemKeys.forApp(oldKey)),
            notificationCardContainers = listOf(
                NotificationCardItemContainer(
                    id = "c1",
                    title = "Quick",
                    manualItemTokens = listOf("app:$oldKey")
                )
            ),
            recentSearchItems = listOf(RecentSearchItem.App(oldKey)),
            appUsageStats = mapOf(
                oldKey to AppUsageStats(score = 3.0, lastLaunchMillis = 1_000L, totalLaunches = 2),
                newKey to AppUsageStats(score = 2.0, lastLaunchMillis = 2_000L, totalLaunches = 1)
            )
        )
        val installed = listOf(
            AppInfo(label = "Notes", packageName = "com.example.notes", activityName = ".NewMain", icon = null)
        )

        val updated = reconcileInstalledAppsState(current, installed)
        assertNotNull(updated)
        updated!!
        assertEquals(newKey, (updated.pages.first().items.first() as HomeItem.AppShortcut).appKey)
        assertEquals(listOf(newKey), updated.folders["f1"]?.appKeys)
        assertEquals(listOf(FolderItemOrderKeys.forApp(newKey)), updated.folders["f1"]?.customItemOrder)
        assertEquals(listOf(newKey), updated.pinnedDrawerAppKeys)
        assertEquals(listOf(DrawerPinnedItemKeys.forApp(newKey)), updated.pinnedDrawerItemOrder)
        assertTrue(DrawerHiddenItemKeys.forApp(newKey) in updated.hiddenDrawerItemKeys)
        assertEquals(listOf("app:$newKey"), updated.notificationCardContainers.first().manualItemTokens)
        assertEquals(listOf(RecentSearchItem.App(newKey)), updated.recentSearchItems)
        val mergedStats = updated.appUsageStats[newKey]
        assertNotNull(mergedStats)
        assertEquals(5.0, mergedStats!!.score, 0.0001)
        assertEquals(3, mergedStats.totalLaunches)
        assertEquals(2_000L, mergedStats.lastLaunchMillis)
    }
}
