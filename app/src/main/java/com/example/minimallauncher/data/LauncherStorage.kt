package com.example.minimallauncher.data

import android.appwidget.AppWidgetManager
import android.content.Context
import com.example.minimallauncher.model.AppUsageStats
import com.example.minimallauncher.model.CachedContact
import com.example.minimallauncher.model.CalendarWidgetConfig
import com.example.minimallauncher.model.DrawerAzRailPosition
import com.example.minimallauncher.model.DrawerLayoutConfig
import com.example.minimallauncher.model.DrawerSearchBarPosition
import com.example.minimallauncher.model.FolderWidget
import com.example.minimallauncher.model.GridRect
import com.example.minimallauncher.model.HideFolderAppsMode
import com.example.minimallauncher.model.HomeGestureAction
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.HomePage
import com.example.minimallauncher.model.IconAppearanceConfig
import com.example.minimallauncher.model.IconShapeOption
import com.example.minimallauncher.model.LayoutSpacingConfig
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherSettings
import com.example.minimallauncher.model.LauncherState
import com.example.minimallauncher.model.NotificationFlagFilter
import com.example.minimallauncher.model.NotificationRule
import com.example.minimallauncher.model.NotificationRuleDefaults
import com.example.minimallauncher.model.NotificationTextMatchMode
import com.example.minimallauncher.model.NotificationWidgetConfig
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.RecentSearchConfig
import com.example.minimallauncher.model.RecentSearchStyleOption
import com.example.minimallauncher.model.RecentSearchItem
import com.example.minimallauncher.model.SmartFolders
import com.example.minimallauncher.model.ThemeAccentOption
import com.example.minimallauncher.model.ThemeAppearanceConfig
import com.example.minimallauncher.model.ThemeModeOption
import com.example.minimallauncher.model.WallpaperColorSource
import com.example.minimallauncher.model.WallpaperThemeVariant
import com.example.minimallauncher.model.WeatherConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

class LauncherStorage(context: Context) {

    private val appContext = context.applicationContext
    private val stateFile = File(appContext.filesDir, "launcher_state.json")
    private val backupFile = File(appContext.filesDir, "launcher_state.json.bak")
    private val tempFile = File(appContext.filesDir, "launcher_state.json.tmp")
    private val ioLock = Any()

    fun lastModifiedMillis(): Long = synchronized(ioLock) {
        if (stateFile.exists()) stateFile.lastModified() else 0L
    }

    fun load(): LauncherState = synchronized(ioLock) {
        if (stateFile.exists()) {
            val primary = runCatching {
                parseJson(stateFile.readText(Charsets.UTF_8)).getOrThrow()
            }.getOrNull()
            if (primary != null) return@synchronized primary
        }
        if (backupFile.exists()) {
            val fallback = runCatching {
                parseJson(backupFile.readText(Charsets.UTF_8)).getOrThrow()
            }.getOrNull()
            if (fallback != null) return@synchronized fallback
        }
        LauncherState()
    }

    fun save(state: LauncherState): Long = synchronized(ioLock) {
        runCatching {
            val payload = toJsonObject(state, resolveProvider = null).toString().toByteArray(Charsets.UTF_8)
            FileOutputStream(tempFile).use { fos ->
                fos.write(payload)
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (stateFile.exists() && stateFile.length() > 0L) {
                runCatching { stateFile.copyTo(backupFile, overwrite = true) }
            }
            if (!tempFile.renameTo(stateFile)) {
                tempFile.copyTo(stateFile, overwrite = true)
                runCatching { tempFile.delete() }
            }
            stateFile.lastModified()
        }.getOrDefault(if (stateFile.exists()) stateFile.lastModified() else 0L)
    }

    fun exportBackupJson(
        state: LauncherState,
        resolveProvider: (Int) -> String?
    ): String {
        val root = toJsonObject(state, resolveProvider = resolveProvider)
        root.put("backupFormat", BACKUP_FORMAT)
        root.put("backupVersion", BACKUP_VERSION)
        root.put("exportedAtMillis", System.currentTimeMillis())
        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): Result<LauncherState> = parseJson(rawJson, requireLauncherKeys = true)

    private fun parseJson(
        rawJson: String,
        requireLauncherKeys: Boolean = false
    ): Result<LauncherState> = runCatching {
        val root = JSONObject(rawJson)
        if (requireLauncherKeys) {
            val hasRecognizedKey = root.has("pages") ||
                root.has("homeItems") ||
                root.has("folders") ||
                root.has("settings") ||
                root.optString("backupFormat") == BACKUP_FORMAT
            require(hasRecognizedKey) { "File is not a valid Minimal Launcher backup" }
        }

        // Legacy v1-v3 files stored full-cell integers (scale = 1); v4 stores half-cell sub-grid units (scale = 2)
        val unitScale = root.optInt("gridUnitScale", 1).coerceIn(1, HomeGridConfig.SUBGRID_SCALE)
        val factor = HomeGridConfig.SUBGRID_SCALE / unitScale

        val settingsObj = root.optJSONObject("settings")
        val settings = LauncherSettings(
            showClockAndDate = settingsObj?.optBoolean("showClockAndDate", true) ?: true,
            showPageIndicator = settingsObj?.optBoolean("showPageIndicator", true) ?: true,
            homeHorizontalMarginDp = (
                settingsObj?.optInt("homeHorizontalMarginDp", LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP)
                    ?: LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP
                ).coerceIn(
                    LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP,
                    LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP
                ),
            homeVerticalMarginDp = (
                settingsObj?.optInt("homeVerticalMarginDp", LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP)
                    ?: LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP
                ).coerceIn(
                    LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
                    LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP
                ),
            iconTilePaddingDp = (
                settingsObj?.optInt("iconTilePaddingDp", LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP)
                    ?: LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP
                ).coerceIn(
                    LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
                    LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP
                ),
            hideAppsInDrawerFolders = HideFolderAppsMode.fromStorageKey(
                settingsObj?.optString("hideFolderAppsMode"),
                settingsObj?.optBoolean("hideAppsInDrawerFolders", true) ?: true
            ) != HideFolderAppsMode.OFF,
            hideFolderAppsMode = HideFolderAppsMode.fromStorageKey(
                settingsObj?.optString("hideFolderAppsMode"),
                settingsObj?.optBoolean("hideAppsInDrawerFolders", true) ?: true
            ),
            hideFolderAppsInDrawerHighlights = settingsObj?.optBoolean("hideFolderAppsInDrawerHighlights", true) ?: true,
            sortDrawerFoldersAlphabetically = settingsObj?.optBoolean("sortDrawerFoldersAlphabetically", true) ?: true,
            showFolderSections = settingsObj?.optBoolean("showFolderSections", false) ?: false,
            homeColumns = (settingsObj?.optInt("homeColumns", HomeGridConfig.DEFAULT_COLUMNS)
                ?: HomeGridConfig.DEFAULT_COLUMNS).coerceIn(HomeGridConfig.MIN_COLUMNS, HomeGridConfig.MAX_COLUMNS),
            homeRows = (settingsObj?.optInt("homeRows", HomeGridConfig.DEFAULT_ROWS)
                ?: HomeGridConfig.DEFAULT_ROWS).coerceIn(HomeGridConfig.MIN_ROWS, HomeGridConfig.MAX_ROWS),
            drawerColumns = (settingsObj?.optInt("drawerColumns", HomeGridConfig.DEFAULT_DRAWER_COLUMNS)
                ?: HomeGridConfig.DEFAULT_DRAWER_COLUMNS)
                .coerceIn(HomeGridConfig.MIN_DRAWER_COLUMNS, HomeGridConfig.MAX_DRAWER_COLUMNS),
            drawerHeightPercent = (
                settingsObj?.optInt("drawerHeightPercent", DrawerLayoutConfig.DEFAULT_HEIGHT_PERCENT)
                    ?: DrawerLayoutConfig.DEFAULT_HEIGHT_PERCENT
                ).coerceIn(
                    DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
                    DrawerLayoutConfig.MAX_HEIGHT_PERCENT
                ),
            drawerSearchBarPosition = DrawerSearchBarPosition.fromStorageKey(
                settingsObj?.optString("drawerSearchBarPosition")
            ),
            drawerAzRailPosition = DrawerAzRailPosition.fromStorageKey(
                settingsObj?.optString("drawerAzRailPosition")
            ),
            subGridPositioning = settingsObj?.optBoolean("subGridPositioning", true) ?: true,
            hideOngoingNotifications = settingsObj?.optBoolean("hideOngoingNotifications", false) ?: false,
            notificationDynamicHeight = settingsObj?.optBoolean("notificationDynamicHeight", false) ?: false,
            notificationMaxHeightDp = (
                settingsObj?.optInt("notificationMaxHeightDp", NotificationWidgetConfig.DEFAULT_MAX_HEIGHT_DP)
                    ?: NotificationWidgetConfig.DEFAULT_MAX_HEIGHT_DP
                ).coerceIn(NotificationWidgetConfig.MIN_MAX_HEIGHT_DP, NotificationWidgetConfig.MAX_MAX_HEIGHT_DP),
            notificationSwipeToCancel = settingsObj?.optBoolean("notificationSwipeToCancel", true) ?: true,
            showNotificationCloseButton = settingsObj?.optBoolean("showNotificationCloseButton", true) ?: true,
            notificationCloseButtonOnLeft = settingsObj?.optBoolean("notificationCloseButtonOnLeft", false) ?: false,
            notificationCornerRadiusDp = (
                settingsObj?.optInt("notificationCornerRadiusDp", NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP)
                    ?: NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP
                ).coerceIn(NotificationWidgetConfig.MIN_CORNER_RADIUS_DP, NotificationWidgetConfig.MAX_CORNER_RADIUS_DP),
            showMostUsedAppsInDrawer = settingsObj?.optBoolean("showMostUsedAppsInDrawer", true) ?: true,
            showMostUsedFolderInDrawer = settingsObj?.optBoolean("showMostUsedFolderInDrawer", true) ?: true,
            showDrawerSections = settingsObj?.optBoolean("showDrawerSections", false) ?: false,
            showMostUsedFolderSections = settingsObj?.optBoolean("showMostUsedFolderSections", false) ?: false,
            mostUsedIncludeApps = settingsObj?.optBoolean("mostUsedIncludeApps", true) ?: true,
            mostUsedIncludeShortcuts = settingsObj?.optBoolean("mostUsedIncludeShortcuts", true) ?: true,
            mostUsedIncludeContacts = settingsObj?.optBoolean("mostUsedIncludeContacts", true) ?: true,
            mostUsedFolderLimit = (
                settingsObj?.optInt("mostUsedFolderLimit", SmartFolders.SMART_FOLDER_APP_LIMIT)
                    ?: SmartFolders.SMART_FOLDER_APP_LIMIT
                ).coerceIn(SmartFolders.MIN_FOLDER_LIMIT, SmartFolders.MAX_FOLDER_LIMIT),
            showRecentSearchesInDrawer = settingsObj?.optBoolean("showRecentSearchesInDrawer", true) ?: true,
            recentSearchLimit = (
                settingsObj?.optInt("recentSearchLimit", RecentSearchConfig.DEFAULT_LIMIT)
                    ?: RecentSearchConfig.DEFAULT_LIMIT
                ).coerceIn(RecentSearchConfig.MIN_LIMIT, RecentSearchConfig.MAX_LIMIT),
            recentSearchStyle = RecentSearchStyleOption.fromStorageKey(settingsObj?.optString("recentSearchStyle")),
            recentSearchCornerRadiusDp = (
                settingsObj?.optInt("recentSearchCornerRadiusDp", RecentSearchConfig.DEFAULT_CORNER_RADIUS_DP)
                    ?: RecentSearchConfig.DEFAULT_CORNER_RADIUS_DP
                ).coerceIn(RecentSearchConfig.MIN_CORNER_RADIUS_DP, RecentSearchConfig.MAX_CORNER_RADIUS_DP),
            iconSizePercent = (
                settingsObj?.optInt("iconSizePercent", IconAppearanceConfig.DEFAULT_SIZE_PERCENT)
                    ?: IconAppearanceConfig.DEFAULT_SIZE_PERCENT
                ).coerceIn(IconAppearanceConfig.MIN_SIZE_PERCENT, IconAppearanceConfig.MAX_SIZE_PERCENT),
            iconShape = IconShapeOption.fromStorageKey(settingsObj?.optString("iconShape")),
            reshapeLegacyIcons = settingsObj?.optBoolean("reshapeLegacyIcons", false) ?: false,
            removeWidgetPadding = settingsObj?.optBoolean("removeWidgetPadding", false) ?: false,
            transparentStatusBar = settingsObj?.optBoolean("transparentStatusBar", true) ?: true,
            transparentNavigationBar = settingsObj?.optBoolean("transparentNavigationBar", true) ?: true,
            themeMode = ThemeModeOption.fromStorageKey(settingsObj?.optString("themeMode")),
            wallpaperThemeVariant = WallpaperThemeVariant.fromStorageKey(settingsObj?.optString("wallpaperThemeVariant")),
            wallpaperColorSource = WallpaperColorSource.fromStorageKey(settingsObj?.optString("wallpaperColorSource")),
            themeAccent = ThemeAccentOption.fromStorageKey(settingsObj?.optString("themeAccent")),
            surfaceOpacityPercent = (
                settingsObj?.optInt("surfaceOpacityPercent", ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT)
                    ?: ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT
                ).coerceIn(
                    ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                    ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
                ),
            showWeatherInNotificationCard = settingsObj?.optBoolean("showWeatherInNotificationCard", true) ?: true,
            weatherApiKey = settingsObj?.optString("weatherApiKey", "") ?: "",
            weatherUseFahrenheit = settingsObj?.optBoolean("weatherUseFahrenheit", false) ?: false,
            weatherManualLocation = settingsObj?.optString("weatherManualLocation", "") ?: "",
            weatherUpdateIntervalMinutes = (
                settingsObj?.optInt("weatherUpdateIntervalMinutes", WeatherConfig.DEFAULT_UPDATE_INTERVAL_MINUTES)
                    ?: WeatherConfig.DEFAULT_UPDATE_INTERVAL_MINUTES
                ).coerceIn(WeatherConfig.MIN_UPDATE_INTERVAL_MINUTES, WeatherConfig.MAX_UPDATE_INTERVAL_MINUTES),
            showCalendarInNotificationCard = settingsObj?.optBoolean("showCalendarInNotificationCard", true) ?: true,
            calendarEventCount = (
                settingsObj?.optInt("calendarEventCount", CalendarWidgetConfig.DEFAULT_EVENT_COUNT)
                    ?: CalendarWidgetConfig.DEFAULT_EVENT_COUNT
                ).coerceIn(CalendarWidgetConfig.MIN_EVENT_COUNT, CalendarWidgetConfig.MAX_EVENT_COUNT),
            doubleTapHomeAction = HomeGestureAction.fromStorageKey(
                settingsObj?.optString("doubleTapHomeAction"),
                HomeGestureAction.LOCK_SCREEN
            ),
            swipeUpHomeAction = HomeGestureAction.fromStorageKey(
                settingsObj?.optString("swipeUpHomeAction"),
                HomeGestureAction.OPEN_DRAWER
            ),
            swipeDownHomeAction = HomeGestureAction.fromStorageKey(
                settingsObj?.optString("swipeDownHomeAction"),
                HomeGestureAction.OPEN_SEARCH
            ),
            drawerSwipeDownToClose = settingsObj?.optBoolean("drawerSwipeDownToClose", true) ?: true
        )

        val shortcutsMap = linkedMapOf<String, PinnedShortcut>()
        val shortcutsArray = root.optJSONArray("pinnedShortcuts") ?: JSONArray()
        for (i in 0 until shortcutsArray.length()) {
            val obj = shortcutsArray.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            val label = obj.optString("label").ifBlank { "Shortcut" }
            val packageName = obj.optString("packageName")
            val shortcutId = obj.optString("shortcutId").takeIf { it.isNotBlank() }
            val intentUri = obj.optString("intentUri").takeIf { it.isNotBlank() }
            val iconBase64 = obj.optString("iconBase64").takeIf { it.isNotBlank() }
            if (shortcutId != null || intentUri != null) {
                shortcutsMap[id] = PinnedShortcut(
                    id = id,
                    label = label,
                    packageName = packageName,
                    shortcutId = shortcutId,
                    intentUri = intentUri,
                    iconBase64 = iconBase64
                )
            }
        }

        val contactsMap = linkedMapOf<String, CachedContact>()
        val contactsArr = root.optJSONArray("cachedContacts") ?: JSONArray()
        for (i in 0 until contactsArr.length()) {
            val cObj = contactsArr.optJSONObject(i) ?: continue
            val lookupKey = cObj.optString("lookupKey")
            val contactId = cObj.optLong("contactId", -1L)
            val displayName = cObj.optString("displayName")
            if (lookupKey.isBlank() || displayName.isBlank() || contactId <= 0L) continue
            contactsMap[lookupKey] = CachedContact(
                lookupKey = lookupKey,
                contactId = contactId,
                displayName = displayName,
                primaryPhone = cObj.optString("primaryPhone").takeIf { it.isNotBlank() },
                photoUri = cObj.optString("photoUri").takeIf { it.isNotBlank() }
            )
        }

        val foldersMap = linkedMapOf<String, LauncherFolder>()
        val foldersArray = root.optJSONArray("folders") ?: JSONArray()
        for (i in 0 until foldersArray.length()) {
            val obj = foldersArray.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val name = obj.optString("name")
            if (id.isBlank()) continue
            val appKeys = buildList {
                val arr = obj.optJSONArray("appKeys") ?: JSONArray()
                for (j in 0 until arr.length()) {
                    val key = arr.optString(j)
                    if (key.isNotBlank()) add(key)
                }
            }
            val folderWidgets = buildList {
                val wArr = obj.optJSONArray("widgets") ?: JSONArray()
                for (j in 0 until wArr.length()) {
                    val wObj = wArr.optJSONObject(j) ?: continue
                    val wId = wObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val appWidgetId = wObj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
                    val heightDp = wObj.optInt("heightDp", 160).coerceIn(90, 480)
                    val providerComponent = wObj.optString("providerComponent").takeIf { it.isNotBlank() }
                    val removePadding = if (wObj.has("removePadding") && !wObj.isNull("removePadding")) {
                        wObj.optBoolean("removePadding")
                    } else {
                        null
                    }
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || providerComponent != null) {
                        add(
                            FolderWidget(
                                id = wId,
                                appWidgetId = appWidgetId,
                                heightDp = heightDp,
                                providerComponent = providerComponent,
                                removePadding = removePadding
                            )
                        )
                    }
                }
            }
            val folderShortcutIds = buildList {
                val sArr = obj.optJSONArray("shortcutIds") ?: JSONArray()
                for (j in 0 until sArr.length()) {
                    val sId = sArr.optString(j)
                    if (sId in shortcutsMap) add(sId)
                }
            }
            val folderContactKeys = buildList {
                val cArr = obj.optJSONArray("contactLookupKeys") ?: JSONArray()
                for (j in 0 until cArr.length()) {
                    val lk = cArr.optString(j)
                    if (lk in contactsMap) add(lk)
                }
            }
            foldersMap[id] = LauncherFolder(
                id = id,
                name = name.ifBlank { "Folder" },
                appKeys = appKeys,
                widgets = folderWidgets,
                shortcutIds = folderShortcutIds,
                contactLookupKeys = folderContactKeys
            )
        }

        val drawerFolderIds = buildList {
            val arr = root.optJSONArray("drawerFolderIds") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id in foldersMap) add(id)
            }
        }

        val drawerShortcutIds = buildList {
            val arr = root.optJSONArray("drawerShortcutIds") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id in shortcutsMap) add(id)
            }
        }

        val drawerContactLookupKeys = buildList {
            val arr = root.optJSONArray("drawerContactLookupKeys") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val lk = arr.optString(i)
                if (lk in contactsMap) add(lk)
            }
        }

        val pagesArray = root.optJSONArray("pages")
        val pages = if (pagesArray != null && pagesArray.length() > 0) {
            buildList {
                for (p in 0 until pagesArray.length()) {
                    val pageObj = pagesArray.optJSONObject(p) ?: continue
                    val pageId = pageObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val itemsArr = pageObj.optJSONArray("items") ?: JSONArray()
                    add(HomePage(id = pageId, items = parseHomeItems(itemsArr, foldersMap, shortcutsMap, contactsMap, settings, factor)))
                }
            }
        } else {
            val legacyArr = root.optJSONArray("homeItems") ?: JSONArray()
            listOf(HomePage(id = "page_default", items = parseHomeItems(legacyArr, foldersMap, shortcutsMap, contactsMap, settings, factor)))
        }.ifEmpty {
            listOf(HomePage(id = "page_default"))
        }

        val usageStats = linkedMapOf<String, AppUsageStats>()
        val nowMillis = System.currentTimeMillis()
        val statsObj = root.optJSONObject("appUsageStats")
        if (statsObj != null) {
            val keys = statsObj.keys()
            while (keys.hasNext()) {
                val appKey = keys.next()
                val entry = statsObj.optJSONObject(appKey) ?: continue
                val score = entry.optDouble("score", 0.0)
                val lastLaunch = entry.optLong("lastLaunchMillis", nowMillis).coerceAtLeast(0L)
                val total = entry.optInt("totalLaunches", 1).coerceAtLeast(1)
                if (appKey.isNotBlank() && score.isFinite() && score > 0.0) {
                    usageStats[appKey] = AppUsageStats(
                        score = score,
                        lastLaunchMillis = lastLaunch,
                        totalLaunches = total
                    )
                }
            }
        } else {
            // Migrate legacy all-time appLaunchCounts seamlessly into recency-weighted entries
            val countsObj = root.optJSONObject("appLaunchCounts")
            if (countsObj != null) {
                val keys = countsObj.keys()
                while (keys.hasNext()) {
                    val appKey = keys.next()
                    val count = countsObj.optInt(appKey, 0)
                    if (appKey.isNotBlank() && count > 0) {
                        usageStats[appKey] = AppUsageStats(
                            score = count.toDouble(),
                            lastLaunchMillis = nowMillis,
                            totalLaunches = count
                        )
                    }
                }
            }
        }

        val recentSearchItems = buildList {
            val rArr = root.optJSONArray("recentSearchItems") ?: JSONArray()
            val seen = HashSet<String>()
            for (i in 0 until rArr.length()) {
                val rObj = rArr.optJSONObject(i) ?: continue
                val type = rObj.optString("type")
                val ref = rObj.optString("ref")
                if (ref.isBlank()) continue
                val parsed: RecentSearchItem? = when (type) {
                    "app" -> RecentSearchItem.App(ref)
                    "shortcut" -> if (ref in shortcutsMap) RecentSearchItem.Shortcut(ref) else null
                    "folder" -> if (ref in foldersMap || SmartFolders.isSmartFolder(ref)) RecentSearchItem.Folder(ref) else null
                    "contact" -> if (ref in contactsMap) RecentSearchItem.Contact(ref) else null
                    else -> null
                }
                if (parsed != null && seen.add(parsed.id) && size < RecentSearchConfig.STORAGE_MAX_ITEMS) {
                    add(parsed)
                }
            }
        }

        val notificationRules = buildList {
            val rulesArr = root.optJSONArray("notificationRules") ?: JSONArray()
            for (i in 0 until rulesArr.length()) {
                val obj = rulesArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val name = obj.optString("name").ifBlank { "Rule" }
                add(
                    NotificationRule(
                        id = id,
                        name = name,
                        enabled = obj.optBoolean("enabled", true),
                        packageName = obj.optString("packageName").takeIf { it.isNotBlank() },
                        appLabel = obj.optString("appLabel").takeIf { it.isNotBlank() },
                        titleMatchMode = NotificationTextMatchMode.fromStorageKey(obj.optString("titleMatchMode")),
                        titlePattern = obj.optString("titlePattern", ""),
                        textMatchMode = NotificationTextMatchMode.fromStorageKey(obj.optString("textMatchMode")),
                        textPattern = obj.optString("textPattern", ""),
                        flagFilter = NotificationFlagFilter.fromStorageKey(obj.optString("flagFilter")),
                        timeWindowEnabled = obj.optBoolean("timeWindowEnabled", false),
                        startMinuteOfDay = obj.optInt("startMinuteOfDay", 9 * 60).coerceIn(0, 1439),
                        endMinuteOfDay = obj.optInt("endMinuteOfDay", 18 * 60).coerceIn(0, 1439),
                        actionIncludeInCard = obj.optBoolean("actionIncludeInCard", false),
                        actionPinToTop = obj.optBoolean("actionPinToTop", false),
                        actionHighlight = obj.optBoolean("actionHighlight", false),
                        highlightColorArgb = obj.optInt("highlightColorArgb", NotificationRuleDefaults.DEFAULT_HIGHLIGHT_COLOR_ARGB),
                        actionAutoCopyOtp = obj.optBoolean("actionAutoCopyOtp", false),
                        actionAutoTap = obj.optBoolean("actionAutoTap", false),
                        autoTapActionQuery = obj.optString("autoTapActionQuery", ""),
                        actionSnooze = obj.optBoolean("actionSnooze", false),
                        snoozeDurationMinutes = obj.optInt(
                            "snoozeDurationMinutes",
                            NotificationRuleDefaults.DEFAULT_SNOOZE_MINUTES
                        ).coerceIn(NotificationRuleDefaults.MIN_SNOOZE_MINUTES, NotificationRuleDefaults.MAX_SNOOZE_MINUTES),
                        actionAutoDismiss = obj.optBoolean("actionAutoDismiss", false)
                    )
                )
            }
        }

        LauncherState(
            folders = foldersMap,
            drawerFolderIds = drawerFolderIds,
            drawerShortcutIds = drawerShortcutIds,
            drawerContactLookupKeys = drawerContactLookupKeys,
            pages = pages,
            primaryPageIndex = root.optInt("primaryPageIndex", 0).coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
            settings = settings,
            appUsageStats = usageStats,
            pinnedShortcuts = shortcutsMap,
            cachedContacts = contactsMap,
            recentSearchItems = recentSearchItems,
            notificationRules = notificationRules
        )
    }

    private fun parseHomeItems(
        arr: JSONArray,
        foldersMap: Map<String, LauncherFolder>,
        shortcutsMap: Map<String, PinnedShortcut>,
        contactsMap: Map<String, CachedContact>,
        settings: LauncherSettings,
        factor: Int
    ): List<HomeItem> {
        val subCols = settings.subColumns
        val subRows = settings.subRows
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        val placed = mutableListOf<HomeItem>()
        val occupied = mutableListOf<GridRect>()

        fun allocateRect(
            requestedCol: Int?,
            requestedRow: Int?,
            colSpan: Int,
            rowSpan: Int
        ): GridRect {
            val cSpan = colSpan.coerceIn(1, subCols)
            val rSpan = rowSpan.coerceIn(1, subRows)
            if (requestedCol != null && requestedRow != null) {
                val c = requestedCol.coerceIn(0, subCols - cSpan)
                val r = requestedRow.coerceIn(0, subRows - rSpan)
                val candidate = GridRect(c, r, cSpan, rSpan)
                if (occupied.none { it.overlaps(candidate) }) {
                    occupied.add(candidate)
                    return candidate
                }
            }
            // Prefer whole-cell aligned free slots first, then any sub-grid free slot
            for (step in listOf(HomeGridConfig.SUBGRID_SCALE, 1)) {
                var r = 0
                while (r <= subRows - rSpan) {
                    var c = 0
                    while (c <= subCols - cSpan) {
                        val candidate = GridRect(c, r, cSpan, rSpan)
                        if (occupied.none { it.overlaps(candidate) }) {
                            occupied.add(candidate)
                            return candidate
                        }
                        c += step
                    }
                    r += step
                }
            }
            val fallback = GridRect(0, 0, cSpan, rSpan)
            occupied.add(fallback)
            return fallback
        }

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            val reqCol = if (obj.has("col")) obj.optInt("col") * factor else null
            val reqRow = if (obj.has("row")) obj.optInt("row") * factor else null

            when (obj.optString("type")) {
                "app" -> {
                    val appKey = obj.optString("appKey")
                    if (appKey.isNotBlank()) {
                        val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                        placed.add(HomeItem.AppShortcut(id = id, appKey = appKey, col = rect.col, row = rect.row))
                    }
                }
                "folder" -> {
                    val folderId = obj.optString("folderId")
                    if (folderId in foldersMap || SmartFolders.isSmartFolder(folderId)) {
                        val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                        placed.add(HomeItem.FolderRef(id = id, folderId = folderId, col = rect.col, row = rect.row))
                    }
                }
                "widget" -> {
                    val appWidgetId = obj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
                    val providerComponent = obj.optString("providerComponent").takeIf { it.isNotBlank() }
                    val heightDp = obj.optInt("heightDp", 180).coerceIn(80, 600)
                    val colSpan = if (obj.has("colSpan")) {
                        obj.optInt("colSpan", 4) * factor
                    } else {
                        subCols
                    }.coerceIn(1, subCols)
                    val rowSpan = if (obj.has("rowSpan")) {
                        obj.optInt("rowSpan", 2) * factor
                    } else {
                        ((heightDp / 95f).roundToInt().coerceIn(1, 4)) * HomeGridConfig.SUBGRID_SCALE
                    }.coerceIn(1, subRows)

                    val removePadding = if (obj.has("removePadding") && !obj.isNull("removePadding")) {
                        obj.optBoolean("removePadding")
                    } else {
                        null
                    }
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || providerComponent != null) {
                        val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                        placed.add(
                            HomeItem.Widget(
                                id = id,
                                appWidgetId = appWidgetId,
                                col = rect.col,
                                row = rect.row,
                                colSpan = rect.colSpan,
                                rowSpan = rect.rowSpan,
                                heightDp = heightDp,
                                providerComponent = providerComponent,
                                removePadding = removePadding
                            )
                        )
                    }
                }
                "notification_card" -> {
                    val colSpan = if (obj.has("colSpan")) {
                        obj.optInt("colSpan", 4) * factor
                    } else {
                        subCols
                    }.coerceIn(3, subCols)
                    val rowSpan = if (obj.has("rowSpan")) {
                        obj.optInt("rowSpan", 2) * factor
                    } else {
                        2 * HomeGridConfig.SUBGRID_SCALE
                    }.coerceIn(2, subRows)
                    val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                    placed.add(
                        HomeItem.NotificationCard(
                            id = id,
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan
                        )
                    )
                }
                "lock_shortcut" -> {
                    val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                    placed.add(
                        HomeItem.LockScreenShortcut(
                            id = id,
                            col = rect.col,
                            row = rect.row
                        )
                    )
                }
                "shortcut" -> {
                    val shortcutId = obj.optString("shortcutId")
                    if (shortcutId in shortcutsMap) {
                        val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                        placed.add(
                            HomeItem.PinnedShortcutRef(
                                id = id,
                                shortcutId = shortcutId,
                                col = rect.col,
                                row = rect.row
                            )
                        )
                    }
                }
                "contact" -> {
                    val lookupKey = obj.optString("lookupKey")
                    if (lookupKey in contactsMap) {
                        val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                        placed.add(
                            HomeItem.ContactRef(
                                id = id,
                                lookupKey = lookupKey,
                                col = rect.col,
                                row = rect.row
                            )
                        )
                    }
                }
            }
        }
        return placed
    }

    private fun toJsonObject(
        state: LauncherState,
        resolveProvider: ((Int) -> String?)?
    ): JSONObject {
        val root = JSONObject()
        root.put("gridUnitScale", HomeGridConfig.SUBGRID_SCALE)

        val settingsObj = JSONObject().apply {
            put("showClockAndDate", state.settings.showClockAndDate)
            put("showPageIndicator", state.settings.showPageIndicator)
            put("homeHorizontalMarginDp", state.settings.homeHorizontalMarginDp)
            put("homeVerticalMarginDp", state.settings.homeVerticalMarginDp)
            put("iconTilePaddingDp", state.settings.iconTilePaddingDp)
            put("hideAppsInDrawerFolders", state.settings.hideFolderAppsMode != HideFolderAppsMode.OFF)
            put("hideFolderAppsMode", state.settings.hideFolderAppsMode.storageKey)
            put("hideFolderAppsInDrawerHighlights", state.settings.hideFolderAppsInDrawerHighlights)
            put("sortDrawerFoldersAlphabetically", state.settings.sortDrawerFoldersAlphabetically)
            put("showFolderSections", state.settings.showFolderSections)
            put("homeColumns", state.settings.homeColumns)
            put("homeRows", state.settings.homeRows)
            put("drawerColumns", state.settings.drawerColumns)
            put("drawerHeightPercent", state.settings.drawerHeightPercent)
            put("drawerSearchBarPosition", state.settings.drawerSearchBarPosition.storageKey)
            put("drawerAzRailPosition", state.settings.drawerAzRailPosition.storageKey)
            put("subGridPositioning", state.settings.subGridPositioning)
            put("hideOngoingNotifications", state.settings.hideOngoingNotifications)
            put("notificationDynamicHeight", state.settings.notificationDynamicHeight)
            put("notificationMaxHeightDp", state.settings.notificationMaxHeightDp)
            put("notificationSwipeToCancel", state.settings.notificationSwipeToCancel)
            put("showNotificationCloseButton", state.settings.showNotificationCloseButton)
            put("notificationCloseButtonOnLeft", state.settings.notificationCloseButtonOnLeft)
            put("notificationCornerRadiusDp", state.settings.notificationCornerRadiusDp)
            put("showMostUsedAppsInDrawer", state.settings.showMostUsedAppsInDrawer)
            put("showMostUsedFolderInDrawer", state.settings.showMostUsedFolderInDrawer)
            put("showDrawerSections", state.settings.showDrawerSections)
            put("showMostUsedFolderSections", state.settings.showMostUsedFolderSections)
            put("mostUsedIncludeApps", state.settings.mostUsedIncludeApps)
            put("mostUsedIncludeShortcuts", state.settings.mostUsedIncludeShortcuts)
            put("mostUsedIncludeContacts", state.settings.mostUsedIncludeContacts)
            put("mostUsedFolderLimit", state.settings.mostUsedFolderLimit)
            put("showRecentSearchesInDrawer", state.settings.showRecentSearchesInDrawer)
            put("recentSearchLimit", state.settings.recentSearchLimit)
            put("recentSearchStyle", state.settings.recentSearchStyle.storageKey)
            put("recentSearchCornerRadiusDp", state.settings.recentSearchCornerRadiusDp)
            put("iconSizePercent", state.settings.iconSizePercent)
            put("iconShape", state.settings.iconShape.storageKey)
            put("reshapeLegacyIcons", state.settings.reshapeLegacyIcons)
            put("removeWidgetPadding", state.settings.removeWidgetPadding)
            put("transparentStatusBar", state.settings.transparentStatusBar)
            put("transparentNavigationBar", state.settings.transparentNavigationBar)
            put("themeMode", state.settings.themeMode.storageKey)
            put("wallpaperThemeVariant", state.settings.wallpaperThemeVariant.storageKey)
            put("wallpaperColorSource", state.settings.wallpaperColorSource.storageKey)
            put("themeAccent", state.settings.themeAccent.storageKey)
            put("surfaceOpacityPercent", state.settings.surfaceOpacityPercent)
            put("showWeatherInNotificationCard", state.settings.showWeatherInNotificationCard)
            put("weatherApiKey", state.settings.weatherApiKey)
            put("weatherUseFahrenheit", state.settings.weatherUseFahrenheit)
            put("weatherManualLocation", state.settings.weatherManualLocation)
            put("weatherUpdateIntervalMinutes", state.settings.weatherUpdateIntervalMinutes)
            put("showCalendarInNotificationCard", state.settings.showCalendarInNotificationCard)
            put("calendarEventCount", state.settings.calendarEventCount)
            put("doubleTapHomeAction", state.settings.doubleTapHomeAction.storageKey)
            put("swipeUpHomeAction", state.settings.swipeUpHomeAction.storageKey)
            put("swipeDownHomeAction", state.settings.swipeDownHomeAction.storageKey)
            put("drawerSwipeDownToClose", state.settings.drawerSwipeDownToClose)
        }
        root.put("settings", settingsObj)

        val foldersArray = JSONArray()
        state.folders.values.forEach { folder ->
            val obj = JSONObject()
            obj.put("id", folder.id)
            obj.put("name", folder.name)
            obj.put("appKeys", JSONArray(folder.appKeys))
            val widgetsArr = JSONArray()
            folder.widgets.forEach { fw ->
                val provider = fw.providerComponent ?: resolveProvider?.invoke(fw.appWidgetId)
                val wObj = JSONObject()
                wObj.put("id", fw.id)
                wObj.put("appWidgetId", fw.appWidgetId)
                wObj.put("heightDp", fw.heightDp)
                if (!provider.isNullOrBlank()) {
                    wObj.put("providerComponent", provider)
                }
                if (fw.removePadding != null) {
                    wObj.put("removePadding", fw.removePadding)
                }
                widgetsArr.put(wObj)
            }
            obj.put("widgets", widgetsArr)
            obj.put("shortcutIds", JSONArray(folder.shortcutIds))
            obj.put("contactLookupKeys", JSONArray(folder.contactLookupKeys))
            foldersArray.put(obj)
        }
        root.put("folders", foldersArray)
        root.put("drawerFolderIds", JSONArray(state.drawerFolderIds))
        root.put("drawerShortcutIds", JSONArray(state.drawerShortcutIds))
        root.put("drawerContactLookupKeys", JSONArray(state.drawerContactLookupKeys))

        val pagesArray = JSONArray()
        state.pages.forEach { page ->
            val pageObj = JSONObject()
            pageObj.put("id", page.id)
            val itemsArray = JSONArray()
            page.items.forEach { item ->
                val obj = JSONObject()
                obj.put("id", item.id)
                obj.put("col", item.col)
                obj.put("row", item.row)
                when (item) {
                    is HomeItem.AppShortcut -> {
                        obj.put("type", "app")
                        obj.put("appKey", item.appKey)
                    }
                    is HomeItem.FolderRef -> {
                        obj.put("type", "folder")
                        obj.put("folderId", item.folderId)
                    }
                    is HomeItem.Widget -> {
                        val provider = item.providerComponent ?: resolveProvider?.invoke(item.appWidgetId)
                        obj.put("type", "widget")
                        obj.put("appWidgetId", item.appWidgetId)
                        obj.put("colSpan", item.colSpan)
                        obj.put("rowSpan", item.rowSpan)
                        obj.put("heightDp", item.heightDp)
                        if (!provider.isNullOrBlank()) {
                            obj.put("providerComponent", provider)
                        }
                        if (item.removePadding != null) {
                            obj.put("removePadding", item.removePadding)
                        }
                    }
                    is HomeItem.NotificationCard -> {
                        obj.put("type", "notification_card")
                        obj.put("colSpan", item.colSpan)
                        obj.put("rowSpan", item.rowSpan)
                    }
                    is HomeItem.LockScreenShortcut -> {
                        obj.put("type", "lock_shortcut")
                    }
                    is HomeItem.PinnedShortcutRef -> {
                        obj.put("type", "shortcut")
                        obj.put("shortcutId", item.shortcutId)
                    }
                    is HomeItem.ContactRef -> {
                        obj.put("type", "contact")
                        obj.put("lookupKey", item.lookupKey)
                    }
                }
                itemsArray.put(obj)
            }
            pageObj.put("items", itemsArray)
            pagesArray.put(pageObj)
        }
        root.put("pages", pagesArray)
        root.put("primaryPageIndex", state.safePrimaryPageIndex)

        val statsObj = JSONObject()
        state.appUsageStats.forEach { (appKey, stats) ->
            if (appKey.isNotBlank() && stats.score.isFinite() && stats.score > 0.0) {
                val entry = JSONObject().apply {
                    put("score", stats.score)
                    put("lastLaunchMillis", stats.lastLaunchMillis)
                    put("totalLaunches", stats.totalLaunches)
                }
                statsObj.put(appKey, entry)
            }
        }
        root.put("appUsageStats", statsObj)

        val shortcutsArr = JSONArray()
        state.pinnedShortcuts.values.forEach { sc ->
            val sObj = JSONObject()
            sObj.put("id", sc.id)
            sObj.put("label", sc.label)
            sObj.put("packageName", sc.packageName)
            if (!sc.shortcutId.isNullOrBlank()) sObj.put("shortcutId", sc.shortcutId)
            if (!sc.intentUri.isNullOrBlank()) sObj.put("intentUri", sc.intentUri)
            if (!sc.iconBase64.isNullOrBlank()) sObj.put("iconBase64", sc.iconBase64)
            shortcutsArr.put(sObj)
        }
        root.put("pinnedShortcuts", shortcutsArr)

        val contactsArr = JSONArray()
        state.cachedContacts.values.forEach { c ->
            val cObj = JSONObject()
            cObj.put("lookupKey", c.lookupKey)
            cObj.put("contactId", c.contactId)
            cObj.put("displayName", c.displayName)
            if (!c.primaryPhone.isNullOrBlank()) cObj.put("primaryPhone", c.primaryPhone)
            if (!c.photoUri.isNullOrBlank()) cObj.put("photoUri", c.photoUri)
            contactsArr.put(cObj)
        }
        root.put("cachedContacts", contactsArr)

        val recentArr = JSONArray()
        state.recentSearchItems.take(RecentSearchConfig.STORAGE_MAX_ITEMS).forEach { item ->
            val rObj = JSONObject()
            when (item) {
                is RecentSearchItem.App -> {
                    rObj.put("type", "app")
                    rObj.put("ref", item.appKey)
                }
                is RecentSearchItem.Shortcut -> {
                    rObj.put("type", "shortcut")
                    rObj.put("ref", item.shortcutId)
                }
                is RecentSearchItem.Folder -> {
                    rObj.put("type", "folder")
                    rObj.put("ref", item.folderId)
                }
                is RecentSearchItem.Contact -> {
                    rObj.put("type", "contact")
                    rObj.put("ref", item.lookupKey)
                }
            }
            recentArr.put(rObj)
        }
        root.put("recentSearchItems", recentArr)

        val rulesArr = JSONArray()
        state.notificationRules.forEach { rule ->
            val rObj = JSONObject().apply {
                put("id", rule.id)
                put("name", rule.name)
                put("enabled", rule.enabled)
                if (!rule.packageName.isNullOrBlank()) put("packageName", rule.packageName)
                if (!rule.appLabel.isNullOrBlank()) put("appLabel", rule.appLabel)
                put("titleMatchMode", rule.titleMatchMode.storageKey)
                put("titlePattern", rule.titlePattern)
                put("textMatchMode", rule.textMatchMode.storageKey)
                put("textPattern", rule.textPattern)
                put("flagFilter", rule.flagFilter.storageKey)
                put("timeWindowEnabled", rule.timeWindowEnabled)
                put("startMinuteOfDay", rule.startMinuteOfDay)
                put("endMinuteOfDay", rule.endMinuteOfDay)
                put("actionIncludeInCard", rule.actionIncludeInCard)
                put("actionPinToTop", rule.actionPinToTop)
                put("actionHighlight", rule.actionHighlight)
                put("highlightColorArgb", rule.highlightColorArgb)
                put("actionAutoCopyOtp", rule.actionAutoCopyOtp)
                put("actionAutoTap", rule.actionAutoTap)
                put("autoTapActionQuery", rule.autoTapActionQuery)
                put("actionSnooze", rule.actionSnooze)
                put("snoozeDurationMinutes", rule.snoozeDurationMinutes)
                put("actionAutoDismiss", rule.actionAutoDismiss)
            }
            rulesArr.put(rObj)
        }
        root.put("notificationRules", rulesArr)

        return root
    }

    companion object {
        const val BACKUP_FORMAT = "minimal-launcher-backup"
        const val BACKUP_VERSION = 4
    }
}
