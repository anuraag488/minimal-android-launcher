package com.anu.launcher.data
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.EncodeDefault

import android.appwidget.AppWidgetManager
import android.content.Context
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DockAppearanceConfig
import com.anu.launcher.model.DockTokens
import com.anu.launcher.model.DrawerBrowseSection
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderWidget
import com.anu.launcher.model.FrequentConfig
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.ItemUsageStats
import com.anu.launcher.model.ItemsWidgetConfig
import com.anu.launcher.model.ItemsWidgetDefaults
import com.anu.launcher.model.ItemsWidgetSortMode
import com.anu.launcher.model.ItemsWidgetSource
import com.anu.launcher.model.ItemsWidgetStyle
import com.anu.launcher.model.KeyColorToneRef
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.NewlyInstalledConfig
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationRuleDefaults
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.SavedThemePreset
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.ThemePresetConfig
import com.anu.launcher.model.ThemeRoleSeedAdjustment
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.service.AppLockConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.UUID

@Serializable
private data class LauncherTelemetryPayload(
    val usageStats: Map<String, ItemUsageStats> = emptyMap()
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
private data class LauncherBackupEnvelope(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val backupFormat: String = LauncherStorage.BACKUP_FORMAT,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val backupVersion: Int = LauncherStorage.BACKUP_VERSION,
    val exportedAtMillis: Long = 0L,
    val state: LauncherState
)

internal fun defaultItemsWidgetConfig(id: String = UUID.randomUUID().toString()): ItemsWidgetConfig =
    ItemsWidgetConfig(
        id = id,
        title = "Items",
        enabled = true,
        sources = listOf(ItemsWidgetSource.FREQUENT),
        style = ItemsWidgetStyle.HORIZONTAL_ROW,
        columns = 4,
        maxItems = 12,
        showHeader = false
    )

private fun seedDefaultHomeWidgets(settings: LauncherSettings): List<HomeItem> {
    val subCols = settings.subColumns
    val subRows = settings.subRows
    val wSpan = (4 * HomeGridConfig.SUBGRID_SCALE).coerceIn(3.coerceAtMost(subCols), subCols)
    val wcRows = BuiltinWidgetType.WEATHER_CALENDAR.defaultHomeRowSpan.coerceIn(2.coerceAtMost(subRows), subRows)
    val items = mutableListOf<HomeItem>(
        HomeItem.BuiltinWidget(
            id = UUID.randomUUID().toString(),
            type = BuiltinWidgetType.WEATHER_CALENDAR,
            col = 0,
            row = 0,
            colSpan = wSpan,
            rowSpan = wcRows
        )
    )
    val remainingRows = (subRows - wcRows).coerceAtLeast(0)
    if (remainingRows >= 2) {
        val notifRows = BuiltinWidgetType.NOTIFICATIONS.defaultHomeRowSpan.coerceIn(2, remainingRows)
        items.add(
            HomeItem.BuiltinWidget(
                id = UUID.randomUUID().toString(),
                type = BuiltinWidgetType.NOTIFICATIONS,
                col = 0,
                row = wcRows,
                colSpan = wSpan,
                rowSpan = notifRows
            )
        )
    }
    return items
}

internal fun normalizeHomePages(
    pages: List<HomePage>,
    settings: LauncherSettings = LauncherSettings()
): List<HomePage> = pages.ifEmpty {
    listOf(HomePage(id = "page_default", items = seedDefaultHomeWidgets(settings)))
}

class LauncherStorage(context: Context) {

    private val appContext = context.applicationContext
    private val stateFile = File(appContext.filesDir, "launcher_state.json")

    init {
        LauncherLogger.init(appContext)
    }

    private val backupFile = File(appContext.filesDir, "launcher_state.json.bak")
    private val tempFile = File(appContext.filesDir, "launcher_state.json.tmp")
    private val telemetryFile = File(appContext.filesDir, "launcher_telemetry.json")
    private val telemetryTempFile = File(appContext.filesDir, "launcher_telemetry.json.tmp")

    fun lastModifiedMillis(): Long = synchronized(ioLock) {
        if (stateFile.exists()) stateFile.lastModified() else 0L
    }

    fun load(): LauncherState = synchronized(ioLock) {
        val baseState = AtomicJsonFileStore.readParsedWithBackup(
            primaryFile = stateFile,
            backupFile = backupFile,
            onPrimaryError = { err ->
                LauncherLogger.e(TAG, "Failed to load primary launcher_state.json; trying backup", err)
            },
            onBackupError = { err ->
                LauncherLogger.e(TAG, "Failed to load backup launcher_state.json.bak; falling back to default state", err)
            }
        ) { raw ->
            LauncherJson.decodeFromString<LauncherState>(raw).sanitized()
        } ?: LauncherState()

        val telemetry = loadTelemetryIfPresent() ?: return@synchronized baseState
        baseState.copy(usageStats = telemetry)
    }

    fun loadWithTimestamp(): Pair<LauncherState, Long> = synchronized(ioLock) {
        load() to lastModifiedMillis()
    }

    fun save(state: LauncherState): Long = synchronized(ioLock) {
        if (!telemetryFile.exists() && state.usageStats.isNotEmpty()) {
            saveTelemetry(state)
        }
        runCatching {
            val payload = LauncherJson.encodeToString(
                state.copy(
                    pinnedDrawerItemOrder = state.orderedPinnedDrawerItemTokens(),
                    primaryPageIndex = state.safePrimaryPageIndex,
                    usageStats = emptyMap()
                )
            )
            AtomicJsonFileStore.writeAtomicUtf8(
                targetFile = stateFile,
                tempFile = tempFile,
                payload = payload,
                backupFile = backupFile
            )
        }.onFailure { err ->
            LauncherLogger.e(TAG, "Failed to save launcher_state.json", err)
        }.getOrDefault(if (stateFile.exists()) stateFile.lastModified() else 0L)
    }

    fun saveTelemetry(state: LauncherState) {
        synchronized(telemetryLock) {
            try {
                val nowMs = System.currentTimeMillis()
                val cleaned = filterValidUsageStats(state.usageStats, nowMs)
                val payload = LauncherJson.encodeToString(LauncherTelemetryPayload(usageStats = cleaned))
                AtomicJsonFileStore.writeAtomicUtf8(
                    targetFile = telemetryFile,
                    tempFile = telemetryTempFile,
                    payload = payload
                )
            } catch (err: Throwable) {
                if (err is kotlin.coroutines.cancellation.CancellationException) throw err
                LauncherLogger.e(TAG, "Failed to save launcher_telemetry.json", err)
            }
        }
    }

    private fun loadTelemetryIfPresent(): Map<String, ItemUsageStats>? = synchronized(telemetryLock) {
        if (!telemetryFile.exists()) return@synchronized null
        runCatching {
            val raw = telemetryFile.readText(Charsets.UTF_8)
            val parsed = LauncherJson.decodeFromString<LauncherTelemetryPayload>(raw)
            filterValidUsageStats(parsed.usageStats, System.currentTimeMillis())
        }.onFailure { err ->
            LauncherLogger.e(TAG, "Failed to load launcher_telemetry.json; using fallback telemetry", err)
        }.getOrNull()
    }

    fun exportBackupJson(
        state: LauncherState,
        resolveProvider: (Int) -> String?,
        includeApiKeys: Boolean = false
    ): String {
        val nowMs = System.currentTimeMillis()
        val exportState = state.copy(
            settings = if (includeApiKeys) {
                state.settings
            } else {
                state.settings.copy(weatherApiKey = "", openWeatherApiKey = "")
            },
            pinnedDrawerItemOrder = state.orderedPinnedDrawerItemTokens(),
            primaryPageIndex = state.safePrimaryPageIndex,
            usageStats = filterValidUsageStats(state.usageStats, nowMs),
            folders = state.folders.mapValues { (_, folder) ->
                folder.copy(
                    widgets = folder.widgets.map { fw ->
                        fw.copy(providerComponent = fw.providerComponent ?: resolveProvider(fw.appWidgetId))
                    }
                )
            },
            pages = state.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.Widget) {
                            item.copy(providerComponent = item.providerComponent ?: resolveProvider(item.appWidgetId))
                        } else {
                            item
                        }
                    }
                )
            },
            pinnedShortcuts = state.pinnedShortcuts.mapValues { (_, sc) ->
                if (LauncherBuiltinShortcuts.isPopupWidget(sc) &&
                    sc.popupWidgetProvider == null &&
                    sc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
                ) {
                    sc.copy(popupWidgetProvider = resolveProvider(sc.popupWidgetId))
                } else {
                    sc
                }
            }
        )
        return LauncherPrettyJson.encodeToString(
            LauncherBackupEnvelope(
                backupFormat = BACKUP_FORMAT,
                backupVersion = BACKUP_VERSION,
                exportedAtMillis = nowMs,
                state = exportState
            )
        )
    }

    fun parseBackupJson(rawJson: String): Result<LauncherState> = runCatching {
        val envelope = LauncherJson.decodeFromString<LauncherBackupEnvelope>(rawJson)
        require(envelope.backupFormat == BACKUP_FORMAT) {
            "File is not a valid Minimal Launcher backup"
        }
        if (envelope.backupVersion > BACKUP_VERSION) {
            LauncherLogger.w(
                TAG,
                "Importing backup from newer format v${envelope.backupVersion} (supported v$BACKUP_VERSION); unknown fields will be ignored"
            )
        }
        envelope.state.sanitized()
    }

    companion object {
        private const val TAG = "LauncherStorage"
        private val ioLock = Any()
        private val telemetryLock = Any()
        const val BACKUP_FORMAT = "minimal-launcher-backup"
        const val BACKUP_VERSION = 8
    }
}

private fun filterValidUsageStats(
    raw: Map<String, ItemUsageStats>,
    nowMs: Long
): Map<String, ItemUsageStats> {
    if (raw.isEmpty()) return emptyMap()
    val out = LinkedHashMap<String, ItemUsageStats>(raw.size)
    raw.forEach { (key, stats) ->
        if (key.isBlank()) return@forEach
        val clean = stats.copy(
            score = if (stats.score.isFinite() && stats.score >= 0.0) stats.score else 0.0,
            lastLaunchMillis = stats.lastLaunchMillis.coerceAtLeast(0L),
            totalLaunches = stats.totalLaunches.coerceAtLeast(0)
        )
        if (clean.shouldPersist(key, nowMs)) {
            out[key] = clean
        }
    }
    return out
}

private fun LauncherSettings.sanitized(): LauncherSettings = copy(
    homeHorizontalMarginDp = homeHorizontalMarginDp.coerceIn(LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP, LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP),
    homeVerticalMarginDp = homeVerticalMarginDp.coerceIn(LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP, LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP),
    iconTilePaddingDp = iconTilePaddingDp.coerceIn(LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP, LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP),
    widgetPaddingDp = widgetPaddingDp.coerceIn(LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP),
    homeColumns = homeColumns.coerceIn(HomeGridConfig.MIN_COLUMNS, HomeGridConfig.MAX_COLUMNS),
    homeRows = homeRows.coerceIn(HomeGridConfig.MIN_ROWS, HomeGridConfig.MAX_ROWS),
    drawerColumns = drawerColumns.coerceIn(HomeGridConfig.MIN_DRAWER_COLUMNS, HomeGridConfig.MAX_DRAWER_COLUMNS),
    folderColumns = FolderGridConfig.sanitizeColumns(folderColumns),
    folderRows = FolderGridConfig.sanitizeRows(folderRows),
    appLibraryFolderColumns = appLibraryFolderColumns.coerceIn(2, 3),
    compactChipSizePercent = CompactChipConfig.sanitizeSizePercent(compactChipSizePercent),
    compactChipCornerRadiusDp = CompactChipConfig.sanitizeCornerRadiusDp(compactChipCornerRadiusDp),
    drawerOneHandedHeightPercent = drawerOneHandedHeightPercent.coerceIn(
        DrawerLayoutConfig.MIN_ONE_HANDED_HEIGHT_PERCENT,
        DrawerLayoutConfig.MAX_ONE_HANDED_HEIGHT_PERCENT
    ),
    drawerAzPadWidthPercent = drawerAzPadWidthPercent.coerceIn(DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT, DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT),
    drawerSectionOrder = DrawerBrowseSection.sanitizeOrder(drawerSectionOrder),
    hiddenDrawerSections = hiddenDrawerSections.distinct(),
    notificationSnoozeMinutes = notificationSnoozeMinutes.coerceIn(NotificationWidgetConfig.MIN_SNOOZE_MINUTES, NotificationWidgetConfig.MAX_SNOOZE_MINUTES),
    notificationControlButtonScalePercent = notificationControlButtonScalePercent.coerceIn(NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT, NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT),
    notificationActionButtonScalePercent = notificationActionButtonScalePercent.coerceIn(NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT, NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT),
    cardCornerRadiusDp = cardCornerRadiusDp.coerceIn(NotificationWidgetConfig.MIN_CORNER_RADIUS_DP, NotificationWidgetConfig.MAX_CORNER_RADIUS_DP),
    notificationTextScalePercent = notificationTextScalePercent.coerceIn(NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT),
    notificationHeaderTextScalePercent = notificationHeaderTextScalePercent.coerceIn(NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT),
    notificationTitleTextScalePercent = notificationTitleTextScalePercent.coerceIn(NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT),
    notificationBodyTextScalePercent = notificationBodyTextScalePercent.coerceIn(NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT),
    notificationImageScalePercent = notificationImageScalePercent.coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT),
    notificationAppIconScalePercent = notificationAppIconScalePercent.coerceIn(NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT, NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT),
    notificationThumbScalePercent = notificationThumbScalePercent.coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT),
    notificationBigPictureScalePercent = notificationBigPictureScalePercent.coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT),
    notificationChatPhotoScalePercent = notificationChatPhotoScalePercent.coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT),
    notificationItemSpacingDp = notificationItemSpacingDp.coerceIn(NotificationWidgetConfig.MIN_ITEM_SPACING_DP, NotificationWidgetConfig.MAX_ITEM_SPACING_DP),
    notificationCardPaddingDp = notificationCardPaddingDp.coerceIn(NotificationWidgetConfig.MIN_CARD_PADDING_DP, NotificationWidgetConfig.MAX_CARD_PADDING_DP),
    notificationMaxVisibleCount = notificationMaxVisibleCount.coerceIn(NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT, NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT),
    notificationHistoryLimit = notificationHistoryLimit.coerceIn(NotificationWidgetConfig.MIN_HISTORY_LIMIT, NotificationWidgetConfig.MAX_HISTORY_LIMIT),
    dockTokens = DockTokens.sanitize(dockTokens),
    dockIconSizePercent = DockAppearanceConfig.sanitizeIconSizePercent(dockIconSizePercent),
    notificationIncludePackages = notificationIncludePackages.filter { it.isNotBlank() }.distinct(),
    notificationExcludePackages = notificationExcludePackages.filter { it.isNotBlank() }.distinct(),
    notificationsFolderGridColumns = notificationsFolderGridColumns?.let(FolderGridConfig::sanitizeColumns),
    notificationsFolderGridRows = notificationsFolderGridRows?.let(FolderGridConfig::sanitizeRows),
    otherAppsFolderGridColumns = otherAppsFolderGridColumns?.let(FolderGridConfig::sanitizeColumns),
    otherAppsFolderGridRows = otherAppsFolderGridRows?.let(FolderGridConfig::sanitizeRows),
    frequentFolderGridColumns = frequentFolderGridColumns?.let(FolderGridConfig::sanitizeColumns),
    frequentFolderGridRows = frequentFolderGridRows?.let(FolderGridConfig::sanitizeRows),
    frequentDrawerLimit = FrequentConfig.sanitizeDrawerLimit(frequentDrawerLimit),
    frequentFolderLimit = frequentFolderLimit.coerceIn(SmartFolders.MIN_FOLDER_LIMIT, SmartFolders.MAX_FOLDER_LIMIT),
    iconSizePercent = iconSizePercent.coerceIn(IconAppearanceConfig.MIN_SIZE_PERCENT, IconAppearanceConfig.MAX_SIZE_PERCENT),
    iconLabelSizeSp = iconLabelSizeSp.coerceIn(IconAppearanceConfig.MIN_LABEL_SIZE_SP, IconAppearanceConfig.MAX_LABEL_SIZE_SP),
    iconBadgeSizePercent = IconBadgeConfig.sanitizeSizePercent(iconBadgeSizePercent),
    iconBadgeOrder = IconBadgeType.sanitizeOrder(iconBadgeOrder),
    customAccentColorArgb = customAccentColorArgb or (0xFF shl 24),
    wallpaperSwatchIndex = wallpaperSwatchIndex.coerceIn(0, ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT - 1),
    transitionDurationMs = transitionDurationMs.coerceIn(ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS, ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS),
    themeTextScalePercent = themeTextScalePercent.coerceIn(ThemeAppearanceConfig.MIN_TEXT_SCALE_PERCENT, ThemeAppearanceConfig.MAX_TEXT_SCALE_PERCENT),
    themePrimaryTextOpacityPercent = themePrimaryTextOpacityPercent?.coerceIn(ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT, ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT),
    themeSecondaryTextOpacityPercent = themeSecondaryTextOpacityPercent?.coerceIn(ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT, ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT),
    homeTextOpacityPercent = homeTextOpacityPercent?.coerceIn(ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT, ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT),
    surfaceOpacityPercent = surfaceOpacityPercent.coerceIn(ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT, ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT),
    glassBlurRadiusDp = glassBlurRadiusDp.coerceIn(ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP, ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP),
    widgetBlurRadiusDp = widgetBlurRadiusDp.coerceIn(ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP, ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP),
    widgetBlurVibrancyPercent = widgetBlurVibrancyPercent.coerceIn(ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT, ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT),
    themeColorOverrides = themeColorOverrides.sanitized(),
    surfaceColorOverrides = surfaceColorOverrides.sanitized(),
    lightThemeAdjustments = lightThemeAdjustments.sanitized(),
    darkThemeAdjustments = darkThemeAdjustments.sanitized(),
    weatherUpdateIntervalMinutes = weatherUpdateIntervalMinutes.coerceIn(WeatherConfig.MIN_UPDATE_INTERVAL_MINUTES, WeatherConfig.MAX_UPDATE_INTERVAL_MINUTES),
    calendarEventCount = calendarEventCount.coerceIn(CalendarWidgetConfig.MIN_EVENT_COUNT, CalendarWidgetConfig.MAX_EVENT_COUNT),
    appLockTimeoutSeconds = AppLockConfig.sanitizeTimeoutSeconds(appLockTimeoutSeconds)
).migrateLegacyThemeOverridesToProfiles()

private fun LauncherSettings.migrateLegacyThemeOverridesToProfiles(): LauncherSettings {
    val hasLegacyColorOrOpacity = !themeColorOverrides.isEmpty ||
        surfaceColorOverrides.colorAndOpacityOverrideCount > 0 ||
        themePrimaryTextOpacityPercent != null ||
        themeSecondaryTextOpacityPercent != null ||
        homeTextOpacityPercent != null
    if (!hasLegacyColorOrOpacity) return this
    if (!lightThemeAdjustments.isEmpty || !darkThemeAdjustments.isEmpty) {
        return copy(
            themeColorOverrides = ThemeColorOverrides(),
            surfaceColorOverrides = surfaceColorOverrides.onlySharedMetrics(),
            themePrimaryTextOpacityPercent = null,
            themeSecondaryTextOpacityPercent = null,
            homeTextOpacityPercent = null
        )
    }
    val migrated = ThemeModeAdjustments(
        colorOverrides = themeColorOverrides.sanitized(),
        surfaceColorOverrides = surfaceColorOverrides.withoutSharedMetrics().sanitized(),
        primaryTextOpacityPercent = themePrimaryTextOpacityPercent,
        secondaryTextOpacityPercent = themeSecondaryTextOpacityPercent,
        homeTextOpacityPercent = homeTextOpacityPercent
    )
    return if (themeMode == ThemeModeOption.LIGHT) {
        copy(
            lightThemeAdjustments = migrated,
            themeColorOverrides = ThemeColorOverrides(),
            surfaceColorOverrides = surfaceColorOverrides.onlySharedMetrics(),
            themePrimaryTextOpacityPercent = null,
            themeSecondaryTextOpacityPercent = null,
            homeTextOpacityPercent = null
        )
    } else {
        copy(
            darkThemeAdjustments = migrated,
            themeColorOverrides = ThemeColorOverrides(),
            surfaceColorOverrides = surfaceColorOverrides.onlySharedMetrics(),
            themePrimaryTextOpacityPercent = null,
            themeSecondaryTextOpacityPercent = null,
            homeTextOpacityPercent = null
        )
    }
}

private fun ThemeColorOverrides.sanitized(): ThemeColorOverrides = ThemeColorOverrides(
    slotTones = slotTones.mapValues { (_, t) ->
        t.coerceIn(ThemeAppearanceConfig.MIN_KEY_TONE, ThemeAppearanceConfig.MAX_KEY_TONE)
    },
    seedAdjustments = seedAdjustments
        .filterKeys { it.supportsSeedTuning }
        .mapValues { (_, adj) ->
            ThemeRoleSeedAdjustment(
                hueDegrees = adj.hueDegrees?.let { ((it % 360) + 360) % 360 },
                chromaPercent = adj.chromaPercent
                    ?.coerceIn(ThemeAppearanceConfig.MIN_SEED_CHROMA_PERCENT, ThemeAppearanceConfig.MAX_SEED_CHROMA_PERCENT)
                    ?.takeIf { it != ThemeAppearanceConfig.DEFAULT_SEED_CHROMA_PERCENT }
            )
        }
        .filterValues { !it.isEmpty }
)

internal fun ThemePresetConfig.sanitized(): ThemePresetConfig = copy(
    customAccentColorArgb = customAccentColorArgb or (0xFF shl 24),
    wallpaperSwatchIndex = wallpaperSwatchIndex.coerceIn(0, ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT - 1),
    transitionDurationMs = transitionDurationMs.coerceIn(
        ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS,
        ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS
    ),
    themeTextScalePercent = themeTextScalePercent.coerceIn(
        ThemeAppearanceConfig.MIN_TEXT_SCALE_PERCENT,
        ThemeAppearanceConfig.MAX_TEXT_SCALE_PERCENT
    ),
    iconLabelSizeSp = iconLabelSizeSp.coerceIn(
        IconAppearanceConfig.MIN_LABEL_SIZE_SP,
        IconAppearanceConfig.MAX_LABEL_SIZE_SP
    ),
    surfaceOpacityPercent = surfaceOpacityPercent.coerceIn(
        ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
    ),
    glassBlurRadiusDp = glassBlurRadiusDp.coerceIn(
        ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
        ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP
    ),
    widgetBlurRadiusDp = widgetBlurRadiusDp.coerceIn(
        ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
        ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP
    ),
    widgetBlurVibrancyPercent = widgetBlurVibrancyPercent.coerceIn(
        ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
        ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT
    ),
    cardCornerRadiusDp = cardCornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    ),
    lightThemeAdjustments = lightThemeAdjustments.sanitized(),
    darkThemeAdjustments = darkThemeAdjustments.sanitized(),
    sharedSurfaceMetrics = sharedSurfaceMetrics.onlySharedMetrics().sanitized()
)

internal fun SavedThemePreset.sanitized(): SavedThemePreset = copy(
    id = id.ifBlank { UUID.randomUUID().toString() },
    name = name.trim().take(ThemeAppearanceConfig.MAX_THEME_PRESET_NAME_LENGTH).ifBlank { "Custom Theme" },
    config = config.sanitized()
)

private fun ThemeModeAdjustments.sanitized(): ThemeModeAdjustments = copy(
    colorOverrides = colorOverrides.sanitized(),
    surfaceColorOverrides = surfaceColorOverrides.withoutSharedMetrics().sanitized(),
    surfaceOpacityPercent = surfaceOpacityPercent?.coerceIn(
        ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
    ),
    primaryTextOpacityPercent = primaryTextOpacityPercent?.coerceIn(
        ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    ),
    secondaryTextOpacityPercent = secondaryTextOpacityPercent?.coerceIn(
        ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    ),
    homeTextOpacityPercent = homeTextOpacityPercent?.coerceIn(
        ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    ),
    homeTextShadowStrengthPercent = homeTextShadowStrengthPercent?.coerceIn(
        ThemeAppearanceConfig.MIN_HOME_TEXT_SHADOW_PERCENT,
        ThemeAppearanceConfig.MAX_HOME_TEXT_SHADOW_PERCENT
    )
)

private fun KeyColorToneRef.sanitized(): KeyColorToneRef =
    copy(tone = tone.coerceIn(ThemeAppearanceConfig.MIN_KEY_TONE, ThemeAppearanceConfig.MAX_KEY_TONE))

private fun SurfaceColorOverride.sanitized(): SurfaceColorOverride = copy(
    background = background?.sanitized(),
    text = text?.sanitized(),
    secondaryText = secondaryText?.sanitized(),
    accentText = accentText?.sanitized(),
    border = border?.sanitized(),
    textScalePercent = textScalePercent
        ?.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_TEXT_SCALE_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_TEXT_SCALE_PERCENT
        )
        ?.takeIf { it != ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT },
    cornerRadiusDp = cornerRadiusDp?.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    ),
    backgroundOpacityPercent = backgroundOpacityPercent?.coerceIn(
        ThemeAppearanceConfig.MIN_SURFACE_OVERRIDE_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_SURFACE_OVERRIDE_OPACITY_PERCENT
    ),
    textOpacityPercent = textOpacityPercent?.coerceIn(
        ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    ),
    secondaryTextOpacityPercent = secondaryTextOpacityPercent?.coerceIn(
        ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    ),
    accentTextOpacityPercent = accentTextOpacityPercent?.coerceIn(
        ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    ),
    borderOpacityPercent = borderOpacityPercent?.coerceIn(
        ThemeAppearanceConfig.MIN_BORDER_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_BORDER_OPACITY_PERCENT
    )
)

private fun LauncherSurfaceColorOverrides.sanitized(): LauncherSurfaceColorOverrides = copy(
    appDrawer = appDrawer.sanitized(),
    dock = dock.sanitized(),
    folder = folder.sanitized(),
    weatherCalendar = weatherCalendar.sanitized(),
    notifications = notifications.sanitized(),
    itemsWidget = itemsWidget.sanitized(),
    menusAndSheets = menusAndSheets.sanitized(),
    azPad = azPad.sanitized(),
    pagesOverview = pagesOverview.sanitized()
)

private fun ItemsWidgetConfig.sanitized(fallbackId: String): ItemsWidgetConfig {
    val cleanId = id.ifBlank { fallbackId }
    val cleanSources = sources.distinct().ifEmpty { listOf(ItemsWidgetSource.FREQUENT) }
    val cleanSourceSet = cleanSources.toSet()
    return copy(
        id = cleanId,
        title = title.ifBlank { "Items" },
        sources = cleanSources,
        columns = columns.coerceIn(ItemsWidgetDefaults.MIN_COLUMNS, ItemsWidgetDefaults.MAX_COLUMNS),
        maxItems = maxItems.coerceIn(ItemsWidgetDefaults.MIN_MAX_ITEMS, ItemsWidgetDefaults.MAX_MAX_ITEMS),
        manualItemTokens = manualItemTokens.filter { it.isNotBlank() }.distinct(),
        customItemOrder = customItemOrder.filter { it.isNotBlank() }.distinct(),
        excludedContainerIds = excludedContainerIds.filter { it.isNotBlank() && it != cleanId }.distinct(),
        excludedSources = excludedSources.distinct(),
        excludedItemTokens = excludedItemTokens.filter { it.isNotBlank() }.distinct(),
        chipSizePercent = chipSizePercent?.let(CompactChipConfig::sanitizeSizePercent),
        chipColumns = CompactChipConfig.sanitizeColumns(chipColumns),
        sourceMaxItems = sourceMaxItems.mapValues { (_, q) -> q.coerceIn(0, ItemsWidgetDefaults.MAX_MAX_ITEMS) },
        sourceSortModes = sourceSortModes
            .filterKeys { it in cleanSourceSet }
            .filterValues { it != ItemsWidgetSortMode.SOURCE_ORDER && it != ItemsWidgetSortMode.CUSTOM },
        sourceFolderIds = sourceFolderIds.filter { it.isNotBlank() }.distinct(),
        stripRows = stripRows.coerceIn(ItemsWidgetDefaults.MIN_STRIP_ROWS, ItemsWidgetDefaults.MAX_STRIP_ROWS),
        newlyInstalledDays = newlyInstalledDays.coerceIn(NewlyInstalledConfig.MIN_WINDOW_DAYS, NewlyInstalledConfig.MAX_WINDOW_DAYS)
    )
}

private fun NotificationRule.sanitized(): NotificationRule = copy(
    id = id.ifBlank { UUID.randomUUID().toString() },
    name = name.ifBlank { "Rule" },
    packageNames = effectivePackageNames,
    appLabels = effectiveAppLabels,
    startMinuteOfDay = startMinuteOfDay.coerceIn(0, 24 * 60 - 1),
    endMinuteOfDay = endMinuteOfDay.coerceIn(0, 24 * 60 - 1),
    snoozeDurationMinutes = snoozeDurationMinutes.coerceIn(NotificationRuleDefaults.MIN_SNOOZE_MINUTES, NotificationRuleDefaults.MAX_SNOOZE_MINUTES)
)

private fun attachAcyclicChildFolders(
    foldersMap: MutableMap<String, LauncherFolder>,
    rawChildFolderIds: Map<String, List<String>>
) {
    if (rawChildFolderIds.isEmpty()) return
    fun wouldCreateCycle(parentId: String, childId: String): Boolean {
        if (parentId == childId) return true
        val visited = HashSet<String>().apply { add(childId) }
        val queue = ArrayDeque<String>().apply { add(childId) }
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (next in foldersMap[cur]?.childFolderIds.orEmpty()) {
                if (next == parentId) return true
                if (visited.add(next)) queue.addLast(next)
            }
        }
        return false
    }
    rawChildFolderIds.forEach { (parentId, candidateChildren) ->
        val parent = foldersMap[parentId] ?: return@forEach
        val validChildren = mutableListOf<String>()
        for (cid in candidateChildren) {
            if (cid in foldersMap && !SmartFolders.isSmartFolder(cid) && !wouldCreateCycle(parentId, cid)) {
                validChildren.add(cid)
            }
        }
        if (validChildren.isNotEmpty()) {
            foldersMap[parentId] = parent.copy(childFolderIds = validChildren)
        }
    }
}

private fun LauncherState.sanitized(): LauncherState {
    val cleanSettings = settings.sanitized()
    val nowMs = System.currentTimeMillis()

    val shortcutsMap = LinkedHashMap<String, PinnedShortcut>()
    pinnedShortcuts.values.forEach { sc ->
        if (sc.id.isBlank()) return@forEach
        val hasTarget = !sc.shortcutId.isNullOrBlank() ||
            !sc.intentUri.isNullOrBlank() ||
            sc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID ||
            !sc.popupWidgetProvider.isNullOrBlank()
        if (hasTarget) {
            shortcutsMap[sc.id] = sc.copy(
                label = sc.label.ifBlank { "Shortcut" },
                popupWidgetHeightDp = sc.popupWidgetHeightDp.coerceIn(
                    LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
                    LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
                )
            )
        }
    }

    val contactsMap = LinkedHashMap<String, CachedContact>()
    cachedContacts.values.forEach { c ->
        if (c.lookupKey.isNotBlank() && c.displayName.isNotBlank() && c.contactId > 0L) {
            contactsMap[c.lookupKey] = c
        }
    }

    val foldersMap = LinkedHashMap<String, LauncherFolder>()
    val rawChildFolderIds = LinkedHashMap<String, List<String>>()
    folders.values.forEach { f ->
        if (f.id.isBlank()) return@forEach
        val cleanWidgets = f.widgets.mapNotNull { fw ->
            if (fw.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID && fw.providerComponent.isNullOrBlank()) null
            else FolderWidget(
                id = fw.id.ifBlank { UUID.randomUUID().toString() },
                appWidgetId = fw.appWidgetId,
                heightDp = fw.heightDp.coerceIn(90, 480),
                providerComponent = fw.providerComponent?.takeIf { it.isNotBlank() },
                removePadding = fw.removePadding
            )
        }
        val childIds = f.childFolderIds.filter { it.isNotBlank() && it != f.id }.distinct()
        if (childIds.isNotEmpty()) rawChildFolderIds[f.id] = childIds
        foldersMap[f.id] = f.copy(
            name = f.name.ifBlank { "Folder" },
            appKeys = f.appKeys.filter { it.isNotBlank() },
            widgets = cleanWidgets,
            shortcutIds = f.shortcutIds.filter { it in shortcutsMap },
            contactLookupKeys = f.contactLookupKeys.filter { it in contactsMap },
            childFolderIds = emptyList(),
            gridColumns = f.gridColumns?.let(FolderGridConfig::sanitizeColumns),
            gridRows = f.gridRows?.let(FolderGridConfig::sanitizeRows)
        )
    }
    attachAcyclicChildFolders(foldersMap, rawChildFolderIds)

    val cleanDrawerFolders = drawerFolderIds.filter { it in foldersMap }.distinct()
    val cleanDrawerShortcuts = drawerShortcutIds.filter { it in shortcutsMap }.distinct()
    val cleanDrawerContacts = drawerContactLookupKeys.filter { it in contactsMap }.distinct()
    val cleanPinnedOrder = pinnedDrawerItemOrder.filter { token ->
        val ak = DrawerPinnedItemKeys.appKeyFrom(token)
        val sid = DrawerPinnedItemKeys.shortcutIdFrom(token)
        val lk = DrawerPinnedItemKeys.contactLookupKeyFrom(token)
        ak != null || (sid != null && sid in shortcutsMap) || (lk != null && lk in contactsMap)
    }.distinct()

    val drawerFolderSet = cleanDrawerFolders.toSet()
    val drawerShortcutSet = cleanDrawerShortcuts.toSet()
    val drawerContactSet = cleanDrawerContacts.toSet()
    val cleanHidden = hiddenDrawerItemKeys.filterTo(LinkedHashSet()) { token ->
        if (token.isBlank()) return@filterTo false
        val fid = DrawerHiddenItemKeys.folderIdFrom(token)
        val sid = DrawerHiddenItemKeys.shortcutIdFrom(token)
        val lk = DrawerHiddenItemKeys.contactLookupKeyFrom(token)
        when {
            fid != null -> fid in drawerFolderSet
            sid != null -> sid in drawerShortcutSet
            lk != null -> lk in drawerContactSet
            else -> true
        }
    }
    val cleanLocked = lockedAppKeys.map { it.trim() }.filterTo(LinkedHashSet()) { '/' in it }

    val subCols = cleanSettings.subColumns
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    val cleanPages = normalizeHomePages(
        pages.map { page ->
            val maxSubRows = if (page.verticalScrollEnabled) {
                maxOf(cleanSettings.subRows, HomeGridConfig.MAX_SCROLLABLE_SUB_ROWS)
            } else {
                cleanSettings.subRows
            }
            val cleanItems = page.items.mapNotNull { item ->
                val cleanId = item.id.ifBlank { UUID.randomUUID().toString() }
                when (item) {
                    is HomeItem.AppShortcut -> if (item.appKey.isBlank()) null else item.copy(
                        id = cleanId,
                        col = item.col.coerceIn(0, (subCols - iconSpan).coerceAtLeast(0)),
                        row = item.row.coerceIn(0, (maxSubRows - iconSpan).coerceAtLeast(0))
                    )
                    is HomeItem.FolderRef -> if (item.folderId !in foldersMap) null else {
                        val cSpan = item.colSpan.coerceIn(iconSpan, subCols)
                        val rSpan = item.rowSpan.coerceIn(iconSpan, maxSubRows)
                        item.copy(
                            id = cleanId,
                            col = item.col.coerceIn(0, subCols - cSpan),
                            row = item.row.coerceIn(0, maxSubRows - rSpan),
                            colSpan = cSpan,
                            rowSpan = rSpan
                        )
                    }
                    is HomeItem.Widget -> if (item.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID && item.providerComponent.isNullOrBlank()) null else {
                        val cSpan = item.colSpan.coerceIn(1, subCols)
                        val rSpan = item.rowSpan.coerceIn(1, maxSubRows)
                        item.copy(
                            id = cleanId,
                            col = item.col.coerceIn(0, subCols - cSpan),
                            row = item.row.coerceIn(0, maxSubRows - rSpan),
                            colSpan = cSpan,
                            rowSpan = rSpan
                        )
                    }
                    is HomeItem.BuiltinWidget -> {
                        val minC = if (item.type == BuiltinWidgetType.APP_DRAWER) 4.coerceAtMost(subCols) else 2.coerceAtMost(subCols)
                        val minR = if (item.type == BuiltinWidgetType.APP_DRAWER) 4.coerceAtMost(maxSubRows) else 2.coerceAtMost(maxSubRows)
                        val cSpan = item.colSpan.coerceIn(minC, subCols)
                        val rSpan = item.rowSpan.coerceIn(minR, maxSubRows)
                        val cfg = if (item.type == BuiltinWidgetType.ITEMS) {
                            (item.itemsConfig ?: defaultItemsWidgetConfig(cleanId)).sanitized(cleanId)
                        } else {
                            null
                        }
                        item.copy(
                            id = cleanId,
                            col = item.col.coerceIn(0, subCols - cSpan),
                            row = item.row.coerceIn(0, maxSubRows - rSpan),
                            colSpan = cSpan,
                            rowSpan = rSpan,
                            itemsConfig = cfg
                        )
                    }
                    is HomeItem.PinnedShortcutRef -> if (item.shortcutId !in shortcutsMap) null else item.copy(
                        id = cleanId,
                        col = item.col.coerceIn(0, (subCols - iconSpan).coerceAtLeast(0)),
                        row = item.row.coerceIn(0, (maxSubRows - iconSpan).coerceAtLeast(0))
                    )
                    is HomeItem.ContactRef -> if (item.lookupKey !in contactsMap) null else item.copy(
                        id = cleanId,
                        col = item.col.coerceIn(0, (subCols - iconSpan).coerceAtLeast(0)),
                        row = item.row.coerceIn(0, (maxSubRows - iconSpan).coerceAtLeast(0))
                    )
                }
            }
            page.copy(
                id = page.id.ifBlank { UUID.randomUUID().toString() },
                items = cleanItems
            )
        },
        cleanSettings
    )

    return copy(
        folders = foldersMap,
        drawerFolderIds = cleanDrawerFolders,
        drawerShortcutIds = cleanDrawerShortcuts,
        drawerContactLookupKeys = cleanDrawerContacts,
        pinnedDrawerItemOrder = cleanPinnedOrder,
        hiddenDrawerItemKeys = cleanHidden,
        lockedAppKeys = cleanLocked,
        pages = cleanPages,
        primaryPageIndex = primaryPageIndex.coerceIn(0, (cleanPages.size - 1).coerceAtLeast(0)),
        settings = cleanSettings,
        usageStats = filterValidUsageStats(usageStats, nowMs),
        pinnedShortcuts = shortcutsMap,
        cachedContacts = contactsMap,
        contactDefaultActions = contactDefaultActions.filterKeys { it.isNotBlank() },
        rememberedAppLabels = rememberedAppLabels.filter { (k, v) -> k.isNotBlank() && v.isNotBlank() },
        notificationRules = notificationRules.map { it.sanitized() },
        savedThemePresets = savedThemePresets
            .map { it.sanitized() }
            .distinctBy { it.id }
            .take(ThemeAppearanceConfig.MAX_SAVED_THEME_PRESETS)
    )
}
