package com.anu.launcher.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.DebugLogExporter
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.DrawerAzPadPosition
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WallpaperColorSource
import com.anu.launcher.model.WallpaperThemeVariant
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchStyleOption
import com.anu.launcher.ui.theme.LocalLauncherPalette

private enum class SettingsSectionId {
    THEME,
    GRID,
    APP_DRAWER,
    FOLDERS,
    GESTURES,
    SPACING,
    ICONS,
    MOST_USED,
    NOTIFICATIONS,
    SYSTEM
}

@Composable
fun LauncherSettingsDialog(
    settings: LauncherSettings,
    notificationRuleCount: Int = 0,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasContactsPermission: Boolean,
    onDismiss: () -> Unit,
    onTogglePageIndicator: (Boolean) -> Unit,
    onToggleAutoRemoveEmptyPages: (Boolean) -> Unit = {},
    onHomeHorizontalMarginChange: (Int) -> Unit,
    onHomeVerticalMarginChange: (Int) -> Unit,
    onIconTilePaddingChange: (Int) -> Unit,
    onWidgetPaddingChange: (Int) -> Unit = {},
    onResetLayoutSpacing: () -> Unit,
    onHideFolderAppsModeChange: (HideFolderAppsMode) -> Unit,
    onToggleHideHomeAppsInDrawer: (Boolean) -> Unit,
    onToggleHideFolderAppsInDrawerHighlights: (Boolean) -> Unit,
    onToggleShowFolderSections: (Boolean) -> Unit,
    onFolderColumnsChange: (Int) -> Unit = {},
    onFolderRowsChange: (Int) -> Unit = {},
    onFolderSortModeChange: (FolderSortMode) -> Unit = {},
    onToggleSubGridPositioning: (Boolean) -> Unit,
    onToggleLockLayoutEditing: (Boolean) -> Unit = {},
    onToggleShowMostUsedFolderInDrawer: (Boolean) -> Unit,
    onToggleShowNotificationsFolderInDrawer: (Boolean) -> Unit = {},
    onToggleShowDrawerSections: (Boolean) -> Unit,
    onMoveDrawerSection: (DrawerSectionOption, Int) -> Unit = { _, _ -> },
    onToggleDrawerSectionVisibility: (DrawerSectionOption) -> Unit = {},
    onResetDrawerSectionOrder: () -> Unit = {},
    onToggleShowMostUsedFolderSections: (Boolean) -> Unit,
    onToggleMostUsedIncludeApps: (Boolean) -> Unit,
    onToggleMostUsedIncludeShortcuts: (Boolean) -> Unit,
    onToggleMostUsedIncludeContacts: (Boolean) -> Unit,
    onMostUsedFolderLimitChange: (Int) -> Unit,
    onToggleRecentSearchIncludeApps: (Boolean) -> Unit = {},
    onToggleRecentSearchIncludeShortcuts: (Boolean) -> Unit = {},
    onToggleRecentSearchIncludeContacts: (Boolean) -> Unit = {},
    onToggleRecentSearchIncludeFolders: (Boolean) -> Unit = {},
    onRecentSearchLimitChange: (Int) -> Unit,
    onRecentSearchStyleChange: (RecentSearchStyleOption) -> Unit,
    onRecentSearchCornerRadiusChange: (Int) -> Unit,
    onClearRecentSearches: () -> Unit,
    onResetMostUsedHistory: () -> Unit,
    onIconSizePercentChange: (Int) -> Unit,
    onIconShapeChange: (IconShapeOption) -> Unit,
    onToggleNormalizeIconSizes: (Boolean) -> Unit = {},
    onToggleReshapeLegacyIcons: (Boolean) -> Unit,
    onToggleTransparentStatusBar: (Boolean) -> Unit,
    onToggleTransparentNavigationBar: (Boolean) -> Unit,
    onThemeModeChange: (ThemeModeOption) -> Unit,
    onWallpaperThemeVariantChange: (WallpaperThemeVariant) -> Unit,
    onWallpaperColorSourceChange: (WallpaperColorSource) -> Unit,
    onThemeAccentChange: (ThemeAccentOption) -> Unit,
    onSurfaceOpacityChange: (Int) -> Unit,
    onGlassBlurRadiusChange: (Int) -> Unit = {},
    onToggleShowWidgetBorders: (Boolean) -> Unit = {},
    onToggleShowNotificationsInCard: (Boolean) -> Unit = {},
    onTogglePinWeatherCalendarInCard: (Boolean) -> Unit = {},
    onToggleShowNotificationBadges: (Boolean) -> Unit = {},
    onToggleOpenNotificationDialogOnAppTap: (Boolean) -> Unit = {},
    onToggleHideOngoingNotifications: (Boolean) -> Unit,
    onToggleNotificationDynamicHeight: (Boolean) -> Unit,
    onNotificationMaxHeightChange: (Int) -> Unit,
    onNotificationSwipeLeftActionChange: (NotificationSwipeAction) -> Unit = {},
    onNotificationSwipeRightActionChange: (NotificationSwipeAction) -> Unit = {},
    onNotificationSnoozeMinutesChange: (Int) -> Unit = {},
    onSetNotificationCloseButtonMode: (show: Boolean, onLeft: Boolean) -> Unit,
    onNotificationCornerRadiusChange: (Int) -> Unit,
    onOpenNotificationRules: () -> Unit,
    onToggleShowWeatherInNotificationCard: (Boolean) -> Unit,
    onConfigureWeatherClick: () -> Unit,
    onToggleShowCalendarInNotificationCard: (Boolean) -> Unit,
    onCalendarEventCountChange: (Int) -> Unit,
    homePages: List<HomePage> = emptyList(),
    primaryPageIndex: Int = 0,
    onTogglePageVerticalScroll: (pageIndex: Int, enabled: Boolean) -> Unit = { _, _ -> },
    onHomeGridSizeChange: (columns: Int, rows: Int) -> Unit,
    onDrawerColumnsChange: (Int) -> Unit,
    onDrawerHeightPercentChange: (Int) -> Unit,
    onDrawerSearchBarPositionChange: (DrawerSearchBarPosition) -> Unit,
    onDrawerAzRailPositionChange: (DrawerAzRailPosition) -> Unit,
    onDrawerAzPadPositionChange: (DrawerAzPadPosition) -> Unit = {},
    onDrawerAzPadWidthPercentChange: (Int) -> Unit = {},
    onToggleDrawerAzPadDimBackground: (Boolean) -> Unit = {},
    onDrawerScrollTopPositionChange: (DrawerScrollTopPosition) -> Unit = {},
    pinnedDrawerItemCount: Int = 0,
    onOpenReorderPinnedItems: (() -> Unit)? = null,
    onDoubleTapHomeActionChange: (HomeGestureAction) -> Unit,
    onSwipeUpHomeActionChange: (HomeGestureAction) -> Unit,
    onSwipeDownHomeActionChange: (HomeGestureAction) -> Unit,
    onToggleDrawerSwipeDownToClose: (Boolean) -> Unit,
    onResetGestures: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onExportDebugLogs: () -> Unit,
    onExportErrorLogs: () -> Unit,
    onClearCrashLog: () -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
    onRestartLauncher: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    var expandedSections by remember { mutableStateOf<Set<SettingsSectionId>>(emptySet()) }
    val allExpanded = expandedSections.size == SettingsSectionId.entries.size

    fun toggleSection(id: SettingsSectionId) {
        expandedSections = if (id in expandedSections) {
            expandedSections - id
        } else {
            expandedSections + id
        }
    }

    val themeSummary = buildString {
        append(settings.themeMode.label)
        if (settings.themeMode == ThemeModeOption.WALLPAPER) {
            val srcShort = if (settings.wallpaperColorSource == WallpaperColorSource.DIRECT) "Direct" else "Material You"
            append(" (${settings.wallpaperThemeVariant.label}, $srcShort)")
        } else if (settings.themeMode == ThemeModeOption.TRANSPARENT) {
            val blurPart = if (settings.glassBlurRadiusDp > 0) ", ${settings.glassBlurRadiusDp}dp blur" else ", no blur"
            append(" (${settings.wallpaperThemeVariant.label}$blurPart)")
        }
        if (settings.themeAccent != ThemeAccentOption.AUTO) {
            append(" • ${settings.themeAccent.label}")
        }
        append(" • ${settings.surfaceOpacityPercent}% ${if (settings.themeMode == ThemeModeOption.TRANSPARENT) "frost" else "opacity"}")
    }

    val gridSummary = buildString {
        append("${settings.homeColumns}×${settings.homeRows} grid")
        if (settings.subGridPositioning) append(" • 0.5-cell")
        if (settings.lockLayoutEditing) append(" • Locked")
    }

    val appDrawerSummary = buildString {
        append("${settings.drawerColumns} cols")
        if (settings.drawerHeightPercent < 100) append(" • ${settings.drawerHeightPercent}% height")
        if (settings.drawerSearchBarPosition == DrawerSearchBarPosition.BOTTOM) append(" • Bottom search")
        if (settings.drawerAzRailPosition == DrawerAzRailPosition.PAD) append(" • A–Z Pad (${settings.drawerAzPadPosition.label})") else if (settings.drawerAzRailPosition != DrawerAzRailPosition.OFF) append(" • A–Z ${settings.drawerAzRailPosition.label}")
        if (settings.showDrawerSections) append(" • Sections")
        if (DrawerSectionOption.sanitizeOrder(settings.drawerSectionOrder) != DrawerSectionOption.DEFAULT_ORDER) append(" • Custom order")
        if (settings.hiddenDrawerSections.isNotEmpty()) append(" • ${settings.hiddenDrawerSections.size} hidden")
        if (settings.hideHomeAppsInDrawer) append(" • Hide Home apps")
    }

    val foldersSummary = buildList {
        val colsShort = FolderGridConfig.formatColumnsShort(settings.folderColumns)
        val rowsShort = FolderGridConfig.formatRowsLabel(settings.folderRows)
        add("$colsShort×$rowsShort")
        add(settings.folderSortMode.label)
        add(if (settings.showFolderSections) "Sections on" else "Unified grid")
        add(
            when (settings.hideFolderAppsMode) {
                HideFolderAppsMode.OFF -> "Show all items"
                HideFolderAppsMode.DRAWER_FOLDERS -> "Hide drawer folder items"
                HideFolderAppsMode.ALL_FOLDERS -> "Hide all folder items"
            }
        )
    }.joinToString(" • ")

    val gesturesSummary = "Double-tap: ${settings.doubleTapHomeAction.label} • Up: ${settings.swipeUpHomeAction.label} • Down: ${settings.swipeDownHomeAction.label}"

    val spacingSummary = "Side ${settings.homeHorizontalMarginDp}dp • Vert ${settings.homeVerticalMarginDp}dp • Icon ${settings.iconTilePaddingDp}dp • Widget ${settings.widgetPaddingDp}dp"

    val iconsSummary = buildString {
        append("${settings.iconSizePercent}% • ${settings.iconShape.label}")
        if (settings.normalizeIconSizes) append(" • Normalized")
        if (settings.reshapeLegacyIcons) append(" • Legacy reshaped")
    }

    val includedTypes = buildList {
        if (settings.mostUsedIncludeApps) add("Apps")
        if (settings.mostUsedIncludeShortcuts) add("Shortcuts")
        if (settings.mostUsedIncludeContacts) add("Contacts")
    }
    val mostUsedSummary = buildString {
        append(if (includedTypes.isEmpty()) "Nothing included" else includedTypes.joinToString(", "))
        append(" • Limit ${settings.mostUsedFolderLimit}")
    }

    val notifSummary = buildList {
        if (notificationRuleCount > 0) {
            add("$notificationRuleCount rule${if (notificationRuleCount == 1) "" else "s"}")
        }
        if (settings.showWeatherInNotificationCard) {
            add(if (settings.weatherUseFahrenheit) "Weather (°F)" else "Weather (°C)")
        }
        if (settings.showCalendarInNotificationCard) {
            add("Calendar (${settings.calendarEventCount})")
        }
        add("${settings.notificationCornerRadiusDp}dp radius")
    }.joinToString(" • ")

    val enabledPermissionsCount = listOf(
        hasNotificationAccess,
        hasLockAccessibility,
        hasContactsPermission
    ).count { it }
    val context = LocalContext.current
    var hasSavedCrashLog by remember { mutableStateOf(DebugLogExporter.hasSavedCrashLog(context)) }
    var hasSavedErrorLog by remember { mutableStateOf(DebugLogExporter.hasSavedErrorLog(context)) }
    val systemSummary = "$enabledPermissionsCount/3 permissions • Backup & Debug Logs"

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
    ) {
                // Sticky top header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Launcher Settings",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TextButton(
                        onClick = {
                            expandedSections = if (allExpanded) {
                                emptySet()
                            } else {
                                SettingsSectionId.entries.toSet()
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (allExpanded) "Collapse all" else "Expand all",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.done),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                HorizontalDivider(color = palette.divider)

                // Collapsible settings sections
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Theme & System Bars
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_wallpaper,
                        title = "Theme & System Bars",
                        summary = themeSummary,
                        expanded = SettingsSectionId.THEME in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.THEME) }
                    ) {
                        Text(
                            text = "Applies globally to Home, App Drawer, Folders, A–Z Pad, Notification widget & Weather/Calendar",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        ThemeModePickerRow(
                            selectedMode = settings.themeMode,
                            onSelectMode = onThemeModeChange
                        )

                        if (settings.themeMode == ThemeModeOption.TRANSPARENT) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Frosted glass tone",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WallpaperVariantPickerRow(
                                selectedVariant = settings.wallpaperThemeVariant,
                                onSelectVariant = onWallpaperThemeVariantChange
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "System follows device Light / Dark mode; Home icon labels automatically stay crisp against your wallpaper",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textHint
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            SettingSliderRow(
                                title = "Backdrop glass blur",
                                subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    "Live frosted blur behind App Drawer, Folders, Menus & Dialogs (0dp = crisp)"
                                } else {
                                    "Requires Android 12+ for hardware backdrop blur"
                                },
                                value = settings.glassBlurRadiusDp,
                                min = ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
                                max = ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP,
                                step = ThemeAppearanceConfig.GLASS_BLUR_STEP_DP,
                                valueSuffix = "dp",
                                onValueChange = onGlassBlurRadiusChange
                            )

                            if (palette.extractedWallpaperColors.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                ExtractedWallpaperColorsStrip(
                                    swatches = palette.extractedWallpaperColors
                                )
                            }
                        }

                        if (settings.themeMode == ThemeModeOption.WALLPAPER) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Wallpaper theme variant",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WallpaperVariantPickerRow(
                                selectedVariant = settings.wallpaperThemeVariant,
                                onSelectVariant = onWallpaperThemeVariantChange
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Wallpaper color source",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WallpaperColorSourcePickerRow(
                                selectedSource = settings.wallpaperColorSource,
                                supportsMaterialYou = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                                onSelectSource = onWallpaperColorSourceChange
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (settings.wallpaperColorSource == WallpaperColorSource.DIRECT) {
                                    "Extracts primary, secondary & tertiary colors directly from your wallpaper on all Android versions"
                                } else {
                                    "Follows Android 12+ system Wallpaper & style Material You palette"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textHint
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            ExtractedWallpaperColorsStrip(
                                swatches = palette.extractedWallpaperColors
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Accent color",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ThemeAccentPickerRow(
                            selectedAccent = settings.themeAccent,
                            isDark = palette.isDark,
                            onSelectAccent = onThemeAccentChange
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        SettingSliderRow(
                            title = if (settings.themeMode == ThemeModeOption.TRANSPARENT) "Glass frost density" else "Surface opacity",
                            subtitle = if (settings.themeMode == ThemeModeOption.TRANSPARENT) {
                                "Dial frosted glass tint across App Drawer, Folders, Menus & Cards (0% = ultra clear)"
                            } else {
                                "Adjust translucency across widgets, folders, cards & drawer (0% = clear widgets)"
                            },
                            value = settings.surfaceOpacityPercent,
                            min = ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                            max = ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT,
                            step = ThemeAppearanceConfig.SURFACE_OPACITY_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = onSurfaceOpacityChange
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        SettingToggleRow(
                            title = if (settings.themeMode == ThemeModeOption.TRANSPARENT) "Frosted glass widget frames" else "Show widget borders",
                            subtitle = if (settings.themeMode == ThemeModeOption.TRANSPARENT) {
                                "Wrap Notification and App Drawer widgets in a subtle frosted glass rim (off = floating clear)"
                            } else {
                                "Display subtle outlines around the Notification and App Drawer widgets"
                            },
                            checked = settings.showWidgetBorders,
                            onCheckedChange = onToggleShowWidgetBorders
                        )


                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Transparent status bar",
                            subtitle = "Show wallpaper behind the top status bar (turn off for a solid black bar)",
                            checked = settings.transparentStatusBar,
                            onCheckedChange = onToggleTransparentStatusBar
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Transparent navigation bar",
                            subtitle = "Show wallpaper behind the bottom navigation bar (turn off for a solid black bar)",
                            checked = settings.transparentNavigationBar,
                            onCheckedChange = onToggleTransparentNavigationBar
                        )
                    }

                    // 2. Home Grid & Layout
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_home,
                        title = "Home Grid & Layout",
                        summary = gridSummary,
                        expanded = SettingsSectionId.GRID in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.GRID) }
                    ) {
                        GridStepperRow(
                            title = "Home columns",
                            value = settings.homeColumns,
                            min = HomeGridConfig.MIN_COLUMNS,
                            max = HomeGridConfig.MAX_COLUMNS,
                            onChange = { newCols -> onHomeGridSizeChange(newCols, settings.homeRows) }
                        )
                        GridStepperRow(
                            title = "Home rows",
                            value = settings.homeRows,
                            min = HomeGridConfig.MIN_ROWS,
                            max = HomeGridConfig.MAX_ROWS,
                            onChange = { newRows -> onHomeGridSizeChange(settings.homeColumns, newRows) }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SettingToggleRow(
                            title = "Lock layout editing",
                            subtitle = "Prevent moving, resizing, adding, or removing items on Home, Drawer & Folders (external apps can still request shortcuts & widgets)",
                            checked = settings.lockLayoutEditing,
                            onCheckedChange = onToggleLockLayoutEditing
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Sub-grid positioning (0.5 cell)",
                            subtitle = "Place icons & folders on half-cell steps; widgets always support 0.5-cell sub-grid resizing",
                            checked = settings.subGridPositioning,
                            onCheckedChange = onToggleSubGridPositioning
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show page indicator",
                            subtitle = "Display page indicator dots at the bottom of multi-page Home screens",
                            checked = settings.showPageIndicator,
                            onCheckedChange = onTogglePageIndicator
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Auto-remove empty pages",
                            subtitle = "Automatically delete Home pages once all items are moved or removed from them",
                            checked = settings.autoRemoveEmptyPages,
                            onCheckedChange = onToggleAutoRemoveEmptyPages
                        )



                        if (homePages.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = palette.divider)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Vertical scroll per page",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Allow individual Home pages to scroll vertically for extra rows of apps & widgets",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                homePages.forEachIndexed { idx, page ->
                                    val mainTag = if (idx == primaryPageIndex && homePages.size > 1) " (Main)" else ""
                                    SettingToggleRow(
                                        title = "Page ${idx + 1}$mainTag",
                                        subtitle = if (page.verticalScrollEnabled) "Scrolls vertically" else "Fixed single screen",
                                        checked = page.verticalScrollEnabled,
                                        onCheckedChange = { enabled -> onTogglePageVerticalScroll(idx, enabled) }
                                    )
                                }
                            }
                        }
                    }

                    // 3. App Drawer
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_apps,
                        title = "App Drawer",
                        summary = appDrawerSummary,
                        expanded = SettingsSectionId.APP_DRAWER in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.APP_DRAWER) }
                    ) {
                        GridStepperRow(
                            title = "Drawer columns",
                            value = settings.drawerColumns,
                            min = HomeGridConfig.MIN_DRAWER_COLUMNS,
                            max = HomeGridConfig.MAX_DRAWER_COLUMNS,
                            onChange = onDrawerColumnsChange
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SettingSliderRow(
                            title = "App Drawer height",
                            subtitle = "Dock the drawer at the bottom at reduced height for easier thumb reach (100% = full screen)",
                            value = settings.drawerHeightPercent,
                            min = DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
                            max = DrawerLayoutConfig.MAX_HEIGHT_PERCENT,
                            step = DrawerLayoutConfig.HEIGHT_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = onDrawerHeightPercentChange
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Drawer search bar position",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Place the search bar & menu at the bottom of the App Drawer for one-handed reach",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DrawerSearchBarPosition.entries.forEach { pos ->
                                val isSelected = pos == settings.drawerSearchBarPosition
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onDrawerSearchBarPositionChange(pos) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = pos.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "A–Z fast-scroll rail",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Scrub along the left/right edge, or choose Pad for a floating search button in App Drawer & widget (tap to search, swipe up/hold for A–Z pad, swipe outside pad for all apps)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DrawerAzRailPosition.entries.forEach { pos ->
                                val isSelected = pos == settings.drawerAzRailPosition
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onDrawerAzRailPositionChange(pos) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = pos.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (settings.drawerAzRailPosition == DrawerAzRailPosition.PAD) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Controls position (Search, Filter & Menu)",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Keep Search / A–Z, Filter, and 3-dot menu buttons together on the left, center, or right",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DrawerAzPadPosition.entries.forEach { padPos ->
                                    val isSelected = padPos == settings.drawerAzPadPosition
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                            .border(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) palette.primary else palette.borderSubtle,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { onDrawerAzPadPositionChange(padPos) }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = padPos.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            SettingSliderRow(
                                title = "A–Z pad width",
                                subtitle = "Adjust width of the floating A–Z letter pad for easier one-handed reach",
                                value = settings.drawerAzPadWidthPercent,
                                min = DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
                                max = DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT,
                                step = DrawerLayoutConfig.AZ_PAD_WIDTH_STEP_PERCENT,
                                valueSuffix = "%",
                                onValueChange = onDrawerAzPadWidthPercentChange
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            SettingToggleRow(
                                title = "Dim background when pad opens",
                                subtitle = "Darken the backdrop behind the floating A–Z pad while sliding over letters",
                                checked = settings.drawerAzPadDimBackground,
                                onCheckedChange = onToggleDrawerAzPadDimBackground
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Go-to-Top button",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Choose where the floating scroll-to-top button appears when scrolling the App Drawer",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DrawerScrollTopPosition.entries.forEach { topPos ->
                                val isSelected = topPos == settings.drawerScrollTopPosition
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onDrawerScrollTopPositionChange(topPos) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = topPos.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }



                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(8.dp))

                        SettingToggleRow(
                            title = "Hide Home screen apps",
                            subtitle = "Hide apps placed on Home pages (and Home folders) from App Drawer, Most Used, and Recent Searches (they remain searchable)",
                            checked = settings.hideHomeAppsInDrawer,
                            onCheckedChange = onToggleHideHomeAppsInDrawer
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show sections in App Drawer",
                            subtitle = "Separate Pinned, Folders, Notifications, Most Used, Recently Searched, and Other Apps with headers and dividers",
                            checked = settings.showDrawerSections,
                            onCheckedChange = onToggleShowDrawerSections
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        val orderedDrawerSections = remember(settings.drawerSectionOrder) {
                            DrawerSectionOption.sanitizeOrder(settings.drawerSectionOrder)
                        }
                        val isCustomSectionConfig =
                            orderedDrawerSections != DrawerSectionOption.DEFAULT_ORDER ||
                                settings.hiddenDrawerSections.isNotEmpty()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Drawer section order",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Reorder or hide Pinned, Folders, Notifications, Most Used, Recently Searched, and Other Apps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted
                                )
                            }
                            if (isCustomSectionConfig) {
                                TextButton(
                                    onClick = onResetDrawerSectionOrder,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Reset", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            orderedDrawerSections.forEachIndexed { idx, section ->
                                val isHidden = !settings.isDrawerSectionVisible(section)
                                val iconRes = when (section) {
                                    DrawerSectionOption.PINNED -> R.drawable.ic_pin
                                    DrawerSectionOption.FOLDERS -> R.drawable.ic_folder
                                    DrawerSectionOption.NOTIFICATIONS -> R.drawable.ic_notifications
                                    DrawerSectionOption.MOST_USED -> R.drawable.ic_star
                                    DrawerSectionOption.RECENT_SEARCHES -> R.drawable.ic_search
                                    DrawerSectionOption.OTHER_APPS -> R.drawable.ic_apps
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isHidden) palette.cardSurfaceSubtle else palette.cardSurfaceElevated)
                                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${idx + 1}.",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isHidden) palette.textHint else palette.primary,
                                        modifier = Modifier.width(20.dp)
                                    )
                                    Icon(
                                        painter = painterResource(iconRes),
                                        contentDescription = null,
                                        tint = if (isHidden) palette.textHint else palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isHidden) "${section.label} (Hidden)" else section.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isHidden) palette.textHint else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onToggleDrawerSectionVisibility(section) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(if (isHidden) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                            contentDescription = if (isHidden) "Show ${section.label}" else "Hide ${section.label}",
                                            tint = if (isHidden) palette.textHint else palette.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveDrawerSection(section, -1) },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_arrow_up),
                                            contentDescription = "Move ${section.label} up",
                                            tint = if (idx > 0) palette.textPrimary else palette.borderSubtle,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveDrawerSection(section, +1) },
                                        enabled = idx < orderedDrawerSections.lastIndex,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_arrow_down),
                                            contentDescription = "Move ${section.label} down",
                                            tint = if (idx < orderedDrawerSections.lastIndex) palette.textPrimary else palette.borderSubtle,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (pinnedDrawerItemCount >= 2 && onOpenReorderPinnedItems != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            ActionMenuRow(
                                iconRes = R.drawable.ic_drag_handle,
                                label = "Reorder pinned items ($pinnedDrawerItemCount)",
                                tint = palette.primary
                            ) {
                                onDismiss()
                                onOpenReorderPinnedItems()
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show Most Used folder in Drawer",
                            subtitle = "Display an auto-updated Most Used smart folder (can also be pinned to Home)",
                            checked = settings.showMostUsedFolderInDrawer,
                            onCheckedChange = onToggleShowMostUsedFolderInDrawer
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show Notifications folder in Drawer",
                            subtitle = "Display a live Notifications smart folder containing apps with active notifications (can also be pinned to Home)",
                            checked = settings.showNotificationsFolderInDrawer,
                            onCheckedChange = onToggleShowNotificationsFolderInDrawer
                        )

                        if (settings.isDrawerSectionVisible(DrawerSectionOption.RECENT_SEARCHES)) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Include in Recently Searched",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Choose which item types appear in the Recently Searched section",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SettingsFilterChip(
                                    label = "Apps",
                                    iconRes = R.drawable.ic_apps,
                                    selected = settings.recentSearchIncludeApps,
                                    onClick = { onToggleRecentSearchIncludeApps(!settings.recentSearchIncludeApps) },
                                    modifier = Modifier.weight(1f)
                                )
                                SettingsFilterChip(
                                    label = "Shortcuts",
                                    iconRes = R.drawable.ic_shortcut,
                                    selected = settings.recentSearchIncludeShortcuts,
                                    onClick = { onToggleRecentSearchIncludeShortcuts(!settings.recentSearchIncludeShortcuts) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SettingsFilterChip(
                                    label = "Contacts",
                                    iconRes = R.drawable.ic_person,
                                    selected = settings.recentSearchIncludeContacts,
                                    onClick = { onToggleRecentSearchIncludeContacts(!settings.recentSearchIncludeContacts) },
                                    modifier = Modifier.weight(1f)
                                )
                                SettingsFilterChip(
                                    label = "Folders",
                                    iconRes = R.drawable.ic_folder,
                                    selected = settings.recentSearchIncludeFolders,
                                    onClick = { onToggleRecentSearchIncludeFolders(!settings.recentSearchIncludeFolders) },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            SettingSliderRow(
                                title = "Recently searched items",
                                subtitle = "Maximum number of recently searched items shown in the App Drawer",
                                value = settings.recentSearchLimit,
                                min = RecentSearchConfig.MIN_LIMIT,
                                max = RecentSearchConfig.MAX_LIMIT,
                                step = RecentSearchConfig.LIMIT_STEP,
                                valueSuffix = " items",
                                onValueChange = onRecentSearchLimitChange
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Recently searched layout",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Display as a multi-row icon grid like Most Used, or a compact chip strip",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RecentSearchStyleOption.entries.forEach { option ->
                                    val isSelected = option == settings.recentSearchStyle
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                            .border(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) palette.primary else palette.borderSubtle,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { onRecentSearchStyleChange(option) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            SettingSliderRow(
                                title = "Recently searched corner radius",
                                subtitle = "Adjust corner roundness of recent search chips & item highlights",
                                value = settings.recentSearchCornerRadiusDp,
                                min = RecentSearchConfig.MIN_CORNER_RADIUS_DP,
                                max = RecentSearchConfig.MAX_CORNER_RADIUS_DP,
                                step = RecentSearchConfig.CORNER_RADIUS_STEP_DP,
                                valueSuffix = "dp",
                                onValueChange = onRecentSearchCornerRadiusChange
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(4.dp))

                        ActionMenuRow(
                            iconRes = R.drawable.ic_close,
                            label = "Clear recent searches",
                            tint = palette.textSecondary
                        ) {
                            onClearRecentSearches()
                        }
                    }

                    // 4. Folders
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_folder,
                        title = "Folders",
                        summary = foldersSummary,
                        expanded = SettingsSectionId.FOLDERS in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.FOLDERS) }
                    ) {
                        GridStepperRow(
                            title = "Folder grid columns",
                            value = settings.folderColumns,
                            min = FolderGridConfig.AUTO_COLUMNS,
                            max = FolderGridConfig.MAX_COLUMNS,
                            displayValue = FolderGridConfig.formatColumnsValue(settings.folderColumns),
                            onDecrease = {
                                onFolderColumnsChange(FolderGridConfig.stepColumns(settings.folderColumns, -1))
                            },
                            onIncrease = {
                                onFolderColumnsChange(FolderGridConfig.stepColumns(settings.folderColumns, +1))
                            },
                            onChange = onFolderColumnsChange
                        )
                        Text(
                            text = "0 = Auto (matches App Drawer columns)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        GridStepperRow(
                            title = "Folder grid rows",
                            value = settings.folderRows,
                            min = FolderGridConfig.AUTO_ROWS,
                            max = FolderGridConfig.MAX_ROWS,
                            displayValue = FolderGridConfig.formatRowsValue(settings.folderRows),
                            onDecrease = {
                                onFolderRowsChange(FolderGridConfig.stepRows(settings.folderRows, -1))
                            },
                            onIncrease = {
                                onFolderRowsChange(FolderGridConfig.stepRows(settings.folderRows, +1))
                            },
                            onChange = onFolderRowsChange
                        )
                        Text(
                            text = "0 = Auto (fits up to screen height); otherwise scrolls vertically",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Default folder sort order",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Order items inside folders (can also be overridden per folder via 3-dot → Folder settings)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FolderSortMode.entries.forEach { mode ->
                                val isSelected = mode == settings.folderSortMode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onFolderSortModeChange(mode) }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(8.dp))

                        SettingToggleRow(
                            title = "Show sections in folders",
                            subtitle = "Separate Widgets, Folders, Apps, Shortcuts, and Contacts with headers and dividers inside folders",
                            checked = settings.showFolderSections,
                            onCheckedChange = onToggleShowFolderSections
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show sections in Most Used folder",
                            subtitle = "Group Most Used folder items into Apps, Shortcuts, and Contacts sections",
                            checked = settings.showMostUsedFolderSections,
                            onCheckedChange = onToggleShowMostUsedFolderSections
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Hide folder items in App Drawer",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Hide apps, shortcuts, contacts, and nested folders placed inside folders from the App Drawer grid (they remain searchable)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HideFolderAppsMode.entries.forEach { mode ->
                                val isSelected = mode == settings.hideFolderAppsMode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onHideFolderAppsModeChange(mode) }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (settings.hideFolderAppsMode != HideFolderAppsMode.OFF) {
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingToggleRow(
                                title = "Also hide in Drawer Most Used & Recent",
                                subtitle = "Prevent hidden folder items from appearing in the App Drawer's Most Used and Recently Searched rows",
                                checked = settings.hideFolderAppsInDrawerHighlights,
                                onCheckedChange = onToggleHideFolderAppsInDrawerHighlights
                            )
                        }
                    }

                    // 4. Gestures
                    val usesLockGesture = settings.doubleTapHomeAction == HomeGestureAction.LOCK_SCREEN ||
                        settings.swipeUpHomeAction == HomeGestureAction.LOCK_SCREEN ||
                        settings.swipeDownHomeAction == HomeGestureAction.LOCK_SCREEN
                    val isCustomGestures = settings.doubleTapHomeAction != HomeGestureAction.LOCK_SCREEN ||
                        settings.swipeUpHomeAction != HomeGestureAction.OPEN_DRAWER ||
                        settings.swipeDownHomeAction != HomeGestureAction.OPEN_SEARCH ||
                        !settings.drawerSwipeDownToClose

                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_drag_handle,
                        title = "Gestures",
                        summary = gesturesSummary,
                        expanded = SettingsSectionId.GESTURES in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.GESTURES) }
                    ) {
                        GestureActionPickerSection(
                            title = "Double-tap empty area",
                            subtitle = "Action when double-tapping empty wallpaper on any Home page",
                            selectedAction = settings.doubleTapHomeAction,
                            options = listOf(
                                HomeGestureAction.LOCK_SCREEN,
                                HomeGestureAction.OPEN_DRAWER,
                                HomeGestureAction.OPEN_SEARCH,
                                HomeGestureAction.OPEN_SETTINGS,
                                HomeGestureAction.NONE
                            ),
                            onSelectAction = onDoubleTapHomeActionChange
                        )

                        if (usesLockGesture) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (hasLockAccessibility) palette.cardSurfaceElevated else palette.warningContainer)
                                    .border(
                                        width = 0.75.dp,
                                        color = if (hasLockAccessibility) palette.borderSubtle else palette.warning.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        onDismiss()
                                        onOpenAccessibilitySettings()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(if (hasLockAccessibility) R.drawable.ic_check else R.drawable.ic_lock),
                                    contentDescription = null,
                                    tint = if (hasLockAccessibility) palette.secondary else palette.warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (hasLockAccessibility) {
                                        "Lock screen Accessibility service is enabled"
                                    } else {
                                        "Tap to enable Lock Screen Accessibility service"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasLockAccessibility) palette.textSecondary else palette.warning,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        GestureActionPickerSection(
                            title = "Swipe up on Home",
                            subtitle = "Action when swiping upward on the Home Screen",
                            selectedAction = settings.swipeUpHomeAction,
                            options = listOf(
                                HomeGestureAction.OPEN_DRAWER,
                                HomeGestureAction.OPEN_SEARCH,
                                HomeGestureAction.LOCK_SCREEN,
                                HomeGestureAction.OPEN_SETTINGS,
                                HomeGestureAction.NONE
                            ),
                            onSelectAction = onSwipeUpHomeActionChange
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        GestureActionPickerSection(
                            title = "Swipe down on Home",
                            subtitle = "Action when swiping downward on the Home Screen",
                            selectedAction = settings.swipeDownHomeAction,
                            options = listOf(
                                HomeGestureAction.OPEN_SEARCH,
                                HomeGestureAction.OPEN_DRAWER,
                                HomeGestureAction.LOCK_SCREEN,
                                HomeGestureAction.OPEN_SETTINGS,
                                HomeGestureAction.NONE
                            ),
                            onSelectAction = onSwipeDownHomeActionChange
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(8.dp))

                        SettingToggleRow(
                            title = "Swipe down to close App Drawer",
                            subtitle = "Pull down from the top handle or top of the app grid to close the App Drawer",
                            checked = settings.drawerSwipeDownToClose,
                            onCheckedChange = onToggleDrawerSwipeDownToClose
                        )

                        if (isCustomGestures) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = onResetGestures) {
                                    Text("Reset gestures to defaults", color = palette.primary)
                                }
                            }
                        }
                    }

                    // 3. Page Margins & Icon Padding
                    val isCustomSpacing = settings.homeHorizontalMarginDp != LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP ||
                        settings.homeVerticalMarginDp != LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP ||
                        settings.iconTilePaddingDp != LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP ||
                        settings.widgetPaddingDp != LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP

                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_resize,
                        title = "Page Margins & Padding",
                        summary = spacingSummary,
                        expanded = SettingsSectionId.SPACING in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.SPACING) }
                    ) {
                        SettingSliderRow(
                            title = "Home side margin",
                            subtitle = "Left & right edge padding on Home pages",
                            value = settings.homeHorizontalMarginDp,
                            min = LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP,
                            max = LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP,
                            step = 2,
                            valueSuffix = "dp",
                            onValueChange = onHomeHorizontalMarginChange
                        )

                        SettingSliderRow(
                            title = "Home top & bottom margin",
                            subtitle = "Vertical edge padding on Home pages",
                            value = settings.homeVerticalMarginDp,
                            min = LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
                            max = LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP,
                            step = 2,
                            valueSuffix = "dp",
                            onValueChange = onHomeVerticalMarginChange
                        )

                        SettingSliderRow(
                            title = "Icon tile padding",
                            subtitle = "Inner spacing around icons & labels on Home and Drawer",
                            value = settings.iconTilePaddingDp,
                            min = LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
                            max = LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP,
                            step = 1,
                            valueSuffix = "dp",
                            onValueChange = onIconTilePaddingChange
                        )

                        SettingSliderRow(
                            title = "Widget padding",
                            subtitle = "Transparent outer spacing around Home, Folder, and built-in widgets (0dp = edge-to-edge)",
                            value = settings.widgetPaddingDp,
                            min = LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
                            max = LayoutSpacingConfig.MAX_WIDGET_PADDING_DP,
                            step = 1,
                            valueSuffix = "dp",
                            onValueChange = onWidgetPaddingChange
                        )

                        if (isCustomSpacing) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = onResetLayoutSpacing) {
                                    Text("Reset spacing to defaults", color = palette.primary)
                                }
                            }
                        }
                    }

                    // 4. Icons & Appearance
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_apps,
                        title = "Icons & Appearance",
                        summary = iconsSummary,
                        expanded = SettingsSectionId.ICONS in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.ICONS) }
                    ) {
                        SettingSliderRow(
                            title = "Icon size",
                            subtitle = "Scale icons across Home, Drawer, and Folders (auto-fits cell width)",
                            value = settings.iconSizePercent,
                            min = IconAppearanceConfig.MIN_SIZE_PERCENT,
                            max = IconAppearanceConfig.MAX_SIZE_PERCENT,
                            step = IconAppearanceConfig.SIZE_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = onIconSizePercentChange
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Icon shape",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        IconShapePickerGrid(
                            selectedShape = settings.iconShape,
                            onSelectShape = onIconShapeChange
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingToggleRow(
                            title = "Normalize icon sizes",
                            subtitle = "Balance visual size across adaptive apps, padded icons, legacy icons, shortcuts, and folders",
                            checked = settings.normalizeIconSizes,
                            onCheckedChange = onToggleNormalizeIconSizes
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Reshape legacy icons",
                            subtitle = "Clip or place older non-adaptive icons onto a matching shaped plate so every icon shares the same shape",
                            checked = settings.reshapeLegacyIcons,
                            onCheckedChange = onToggleReshapeLegacyIcons
                        )
                    }

                    // Most Used
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_star,
                        title = "Most Used",
                        summary = mostUsedSummary,
                        expanded = SettingsSectionId.MOST_USED in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.MOST_USED) }
                    ) {
                        Text(
                            text = "Include in Most Used",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Choose which item types appear in Most Used (Drawer & Smart Folder)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SettingsFilterChip(
                                label = "Apps",
                                iconRes = R.drawable.ic_apps,
                                selected = settings.mostUsedIncludeApps,
                                onClick = { onToggleMostUsedIncludeApps(!settings.mostUsedIncludeApps) },
                                modifier = Modifier.weight(1f)
                            )
                            SettingsFilterChip(
                                label = "Shortcuts",
                                iconRes = R.drawable.ic_shortcut,
                                selected = settings.mostUsedIncludeShortcuts,
                                onClick = { onToggleMostUsedIncludeShortcuts(!settings.mostUsedIncludeShortcuts) },
                                modifier = Modifier.weight(1f)
                            )
                            SettingsFilterChip(
                                label = "Contacts",
                                iconRes = R.drawable.ic_person,
                                selected = settings.mostUsedIncludeContacts,
                                onClick = { onToggleMostUsedIncludeContacts(!settings.mostUsedIncludeContacts) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingSliderRow(
                            title = "Most Used folder limit",
                            subtitle = "Maximum items shown inside the Most Used smart folder",
                            value = settings.mostUsedFolderLimit,
                            min = SmartFolders.MIN_FOLDER_LIMIT,
                            max = SmartFolders.MAX_FOLDER_LIMIT,
                            step = SmartFolders.FOLDER_LIMIT_STEP,
                            valueSuffix = " items",
                            onValueChange = onMostUsedFolderLimitChange
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(4.dp))

                        ActionMenuRow(
                            iconRes = R.drawable.ic_delete,
                            label = "Reset most-used history",
                            tint = palette.danger
                        ) {
                            onResetMostUsedHistory()
                        }
                    }

                    // 6. Notifications, Weather & Calendar
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_notifications,
                        title = "Notifications, Weather & Calendar",
                        summary = notifSummary,
                        expanded = SettingsSectionId.NOTIFICATIONS in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.NOTIFICATIONS) }
                    ) {
                        SettingToggleRow(
                            title = "Show notifications in widget",
                            subtitle = "Turn off to use the card purely as a Weather & Calendar widget",
                            checked = settings.showNotificationsInNotificationCard,
                            onCheckedChange = onToggleShowNotificationsInCard
                        )

                        if (settings.showNotificationsInNotificationCard && (settings.showWeatherInNotificationCard || settings.showCalendarInNotificationCard)) {
                            Spacer(modifier = Modifier.height(6.dp))
                            SettingToggleRow(
                                title = "Pin Weather & Calendar at top",
                                subtitle = "Keep the Weather & Calendar header fixed while scrolling notifications",
                                checked = settings.pinWeatherCalendarInNotificationCard,
                                onCheckedChange = onTogglePinWeatherCalendarInCard
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show notification count badges",
                            subtitle = "Show numeric counts on app & folder icons (obeys rules) and show notified apps in App Drawer",
                            checked = settings.showNotificationBadges,
                            onCheckedChange = onToggleShowNotificationBadges
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show notification dialog on app tap",
                            subtitle = "Tapping an app with active notifications opens its notifications with swipe actions & a Launch button",
                            checked = settings.openNotificationDialogOnAppTap,
                            onCheckedChange = onToggleOpenNotificationDialogOnAppTap
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Hide ongoing & non-clearable notifications",
                            subtitle = "Hide persistent & foreground items (media notifications always stay visible at the top)",
                            checked = settings.hideOngoingNotifications,
                            onCheckedChange = onToggleHideOngoingNotifications
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Dynamic widget height",
                            subtitle = "Auto-size the Notification widget to fit active items up to the max height below",
                            checked = settings.notificationDynamicHeight,
                            onCheckedChange = onToggleNotificationDynamicHeight
                        )

                        if (settings.notificationDynamicHeight) {
                            Spacer(modifier = Modifier.height(4.dp))
                            GridStepperRow(
                                title = "Max height",
                                value = settings.notificationMaxHeightDp,
                                min = NotificationWidgetConfig.MIN_MAX_HEIGHT_DP,
                                max = NotificationWidgetConfig.MAX_MAX_HEIGHT_DP,
                                step = NotificationWidgetConfig.HEIGHT_STEP_DP,
                                valueSuffix = "dp",
                                onChange = onNotificationMaxHeightChange
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Swipe left action",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        NotificationSwipeActionRow(
                            selected = settings.notificationSwipeLeftAction,
                            onSelect = onNotificationSwipeLeftActionChange
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Swipe right action",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        NotificationSwipeActionRow(
                            selected = settings.notificationSwipeRightAction,
                            onSelect = onNotificationSwipeRightActionChange
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Default snooze duration",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Used when swiping to snooze (and highlighted in the snooze button menu)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NotificationWidgetConfig.SNOOZE_PRESETS_MINUTES.forEach { mins ->
                                val isSelected = settings.notificationSnoozeMinutes == mins
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onNotificationSnoozeMinutesChange(mins) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = NotificationWidgetConfig.formatSnoozeLabel(mins),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Dismiss × button",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Choose where to place the close button on notification cards, or hide it",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val closeOptions = listOf(
                                Triple("Hidden", false, settings.notificationCloseButtonOnLeft),
                                Triple("Left", true, true),
                                Triple("Right", true, false)
                            )
                            closeOptions.forEach { (label, show, onLeft) ->
                                val isSelected = if (!show) {
                                    !settings.showNotificationCloseButton
                                } else {
                                    settings.showNotificationCloseButton && settings.notificationCloseButtonOnLeft == onLeft
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSetNotificationCloseButtonMode(show, onLeft) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingSliderRow(
                            title = "Notification widget corner radius",
                            subtitle = "Uniformly adjusts outer frame, cards, actions, badges, and conversation bubbles",
                            value = settings.notificationCornerRadiusDp,
                            min = NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
                            max = NotificationWidgetConfig.MAX_CORNER_RADIUS_DP,
                            step = NotificationWidgetConfig.CORNER_RADIUS_STEP_DP,
                            valueSuffix = "dp",
                            onValueChange = onNotificationCornerRadiusChange
                        )



                        ActionMenuRow(
                            iconRes = R.drawable.ic_rule,
                            label = if (notificationRuleCount > 0) {
                                "Notification rules ($notificationRuleCount active)"
                            } else {
                                "Notification rules"
                            },
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onOpenNotificationRules()
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(8.dp))

                        SettingToggleRow(
                            title = "Show weather (Google Weather API)",
                            subtitle = "Display live temperature, feels-like & rain chance at the top of the Notification card",
                            checked = settings.showWeatherInNotificationCard,
                            onCheckedChange = onToggleShowWeatherInNotificationCard
                        )

                        if (settings.showWeatherInNotificationCard) {
                            val weatherConfigLabel = buildString {
                                append("Google Weather API & location (")
                                append(if (settings.weatherApiKey.isNotBlank()) "Key set" else "Set API key")
                                if (settings.weatherManualLocation.isNotBlank()) {
                                    append(" • ${settings.weatherManualLocation}")
                                }
                                append(" • ${WeatherConfig.formatIntervalLabel(settings.weatherUpdateIntervalMinutes)}")
                                append(if (settings.weatherUseFahrenheit) " • °F)" else " • °C)")
                            }
                            ActionMenuRow(
                                iconRes = R.drawable.ic_weather,
                                label = weatherConfigLabel,
                                tint = palette.primary
                            ) {
                                onDismiss()
                                onConfigureWeatherClick()
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show upcoming calendar events",
                            subtitle = "Display your next upcoming calendar events inside the Notification card",
                            checked = settings.showCalendarInNotificationCard,
                            onCheckedChange = onToggleShowCalendarInNotificationCard
                        )

                        if (settings.showCalendarInNotificationCard) {
                            Spacer(modifier = Modifier.height(4.dp))
                            GridStepperRow(
                                title = "Upcoming events shown",
                                value = settings.calendarEventCount,
                                min = CalendarWidgetConfig.MIN_EVENT_COUNT,
                                max = CalendarWidgetConfig.MAX_EVENT_COUNT,
                                onChange = onCalendarEventCountChange
                            )
                        }
                    }

                    // 7. Permissions, Backup & System
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_backup,
                        title = "Permissions, Backup & System",
                        summary = systemSummary,
                        expanded = SettingsSectionId.SYSTEM in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.SYSTEM) }
                    ) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_notifications,
                            label = if (hasNotificationAccess) {
                                "Notification access (Enabled)"
                            } else {
                                "Notification access (Tap to enable)"
                            }
                        ) {
                            onDismiss()
                            onOpenNotificationAccessSettings()
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_lock,
                            label = if (hasLockAccessibility) {
                                "Lock screen accessibility (Enabled)"
                            } else {
                                "Lock screen accessibility (Tap to enable)"
                            }
                        ) {
                            onDismiss()
                            onOpenAccessibilitySettings()
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_person,
                            label = if (hasContactsPermission) {
                                "Contacts search access (Enabled)"
                            } else {
                                "Contacts search access (Tap to enable)"
                            }
                        ) {
                            onDismiss()
                            onRequestContactsPermission()
                        }

                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        ActionMenuRow(
                            iconRes = R.drawable.ic_backup,
                            label = stringResource(R.string.backup_layout)
                        ) {
                            onDismiss()
                            onBackupLayout()
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_restore,
                            label = stringResource(R.string.restore_layout)
                        ) {
                            onDismiss()
                            onRestoreLayout()
                        }

                        val logBadgeSuffix = when {
                            hasSavedCrashLog && hasSavedErrorLog -> " (crash & errors captured)"
                            hasSavedCrashLog -> " (crash log captured)"
                            hasSavedErrorLog -> " (errors captured)"
                            else -> ""
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_info,
                            label = "Export debug logs$logBadgeSuffix",
                            tint = if (hasSavedCrashLog) palette.warning else palette.textPrimary
                        ) {
                            onDismiss()
                            onExportDebugLogs()
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_info,
                            label = "Export error logs only$logBadgeSuffix",
                            tint = if (hasSavedCrashLog || hasSavedErrorLog) palette.warning else palette.textPrimary
                        ) {
                            onDismiss()
                            onExportErrorLogs()
                        }

                        if (hasSavedCrashLog || hasSavedErrorLog) {
                            val clearLabel = when {
                                hasSavedCrashLog && hasSavedErrorLog -> "Clear saved crash & error logs"
                                hasSavedCrashLog -> "Clear saved crash log"
                                else -> "Clear saved error logs"
                            }
                            ActionMenuRow(
                                iconRes = R.drawable.ic_delete,
                                label = clearLabel,
                                tint = palette.danger
                            ) {
                                hasSavedCrashLog = false
                                hasSavedErrorLog = false
                                onClearCrashLog()
                            }
                        }

                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        ActionMenuRow(
                            iconRes = R.drawable.ic_home,
                            label = "Default Home app settings"
                        ) {
                            onDismiss()
                            onOpenDefaultHomeSettings()
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_refresh,
                            label = "Restart launcher"
                        ) {
                            onDismiss()
                            onRestartLauncher()
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                // Sticky bottom footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.done))
                    }
                }
    }
}
