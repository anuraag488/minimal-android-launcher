package com.anu.launcher.ui.components

import androidx.compose.foundation.background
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
import kotlin.math.roundToInt
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.LaunchedEffect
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
import com.anu.launcher.model.DrawerAzPadPosition
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WallpaperColorSource
import com.anu.launcher.model.WallpaperThemeVariant
import com.anu.launcher.model.RecentSearchStyleOption
import com.anu.launcher.ui.theme.LocalLauncherPalette

enum class LauncherSettingsSection {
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
    initialExpandedSection: LauncherSettingsSection? = null,
    notificationRuleCount: Int = 0,
    notificationCardContainerCount: Int = 0,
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
    onReorderDrawerSections: (List<DrawerSectionOption>) -> Unit = {},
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
    onIconLabelSizeSpChange: (Int) -> Unit = {},
    onToggleShowIconLabelBackground: (Boolean) -> Unit = {},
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
    onToggleShowWeatherCalendarCard: (Boolean) -> Unit = {},
    onTogglePinWeatherCalendarInCard: (Boolean) -> Unit = {},
    onToggleShowNotificationBadges: (Boolean) -> Unit = {},
    onToggleOpenNotificationDialogOnAppTap: (Boolean) -> Unit = {},
    onToggleHideOngoingNotifications: (Boolean) -> Unit,
    onToggleNotificationDynamicHeight: (Boolean) -> Unit,
    onToggleNotificationPushContentBelow: (Boolean) -> Unit = {},
    onNotificationMaxHeightChange: (Int) -> Unit,
    onNotificationSwipeLeftActionChange: (NotificationSwipeAction) -> Unit = {},
    onNotificationSwipeRightActionChange: (NotificationSwipeAction) -> Unit = {},
    onNotificationSnoozeMinutesChange: (Int) -> Unit = {},
    onSetNotificationCloseButtonMode: (show: Boolean, onLeft: Boolean) -> Unit,
    onNotificationCornerRadiusChange: (Int) -> Unit,
    onNotificationTextScaleChange: (Int) -> Unit = {},
    onNotificationItemSpacingChange: (Int) -> Unit = {},
    onNotificationCardPaddingChange: (Int) -> Unit = {},
    onToggleShowNotificationCardHeader: (Boolean) -> Unit = {},
    onNotificationMaxVisibleCountChange: (Int) -> Unit = {},
    onToggleAutoCollapseEmptyNotifications: (Boolean) -> Unit = {},
    onToggleGroupNotificationsByApp: (Boolean) -> Unit = {},
    onToggleNotificationHistoryEnabled: (Boolean) -> Unit = {},
    onNotificationHistoryLimitChange: (Int) -> Unit = {},
    onOpenNotificationHistory: () -> Unit = {},
    onOpenNotificationRules: () -> Unit,
    onOpenNotificationCardContainers: () -> Unit = {},
    onNotificationCardSearchPositionChange: (NotificationCardSearchPosition) -> Unit = {},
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
    onToggleDrawerScrollToExpandHeight: (Boolean) -> Unit = {},
    onDrawerScrollModeChange: (DrawerScrollMode) -> Unit = {},
    onDrawerSearchBarPositionChange: (DrawerSearchBarPosition) -> Unit,
    onDrawerAzRailPositionChange: (DrawerAzRailPosition) -> Unit,
    onDrawerAzPadPositionChange: (DrawerAzPadPosition) -> Unit = {},
    onDrawerAzPadWidthPercentChange: (Int) -> Unit = {},
    onToggleDrawerAzPadDimBackground: (Boolean) -> Unit = {},
    onDrawerScrollTopPositionChange: (DrawerScrollTopPosition) -> Unit = {},
    onToggleResetDrawerSortOnBack: (Boolean) -> Unit = {},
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
    var expandedSections by remember(initialExpandedSection) {
        mutableStateOf(
            if (initialExpandedSection != null) setOf(initialExpandedSection) else emptySet()
        )
    }
    val allExpanded = expandedSections.size == LauncherSettingsSection.entries.size
    val settingsScrollState = rememberScrollState()
    val sectionOffsetsY = remember { HashMap<LauncherSettingsSection, Int>() }

    LaunchedEffect(initialExpandedSection) {
        val target = initialExpandedSection ?: return@LaunchedEffect
        // Wait for layout pass to record section Y positions before scrolling cleanly to the target
        kotlinx.coroutines.delay(40L)
        val y = sectionOffsetsY[target]
        if (y != null && y > 0) {
            settingsScrollState.animateScrollTo(y)
        }
    }

    fun toggleSection(id: LauncherSettingsSection) {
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
        if (settings.drawerScrollMode != DrawerScrollMode.CONTINUOUS) {
            append(" • ${settings.drawerScrollMode.label}")
        }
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
        append("${settings.iconSizePercent}% • ${settings.iconLabelSizeSp}sp • ${settings.iconShape.label}")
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
                                LauncherSettingsSection.entries.toSet()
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
                        .verticalScroll(settingsScrollState)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemeAndSystemBarsSettingsSection(
                        settings = settings,
                        summary = themeSummary,
                        expanded = LauncherSettingsSection.THEME in expandedSections,
                        onToggle = { toggleSection(LauncherSettingsSection.THEME) },
                        onThemeModeChange = onThemeModeChange,
                        onWallpaperThemeVariantChange = onWallpaperThemeVariantChange,
                        onWallpaperColorSourceChange = onWallpaperColorSourceChange,
                        onThemeAccentChange = onThemeAccentChange,
                        onSurfaceOpacityChange = onSurfaceOpacityChange,
                        onGlassBlurRadiusChange = onGlassBlurRadiusChange,
                        onToggleShowWidgetBorders = onToggleShowWidgetBorders,
                        onToggleTransparentStatusBar = onToggleTransparentStatusBar,
                        onToggleTransparentNavigationBar = onToggleTransparentNavigationBar
                    )

                    HomeGridSettingsSection(
                        settings = settings,
                        homePages = homePages,
                        primaryPageIndex = primaryPageIndex,
                        summary = gridSummary,
                        expanded = LauncherSettingsSection.GRID in expandedSections,
                        onToggle = { toggleSection(LauncherSettingsSection.GRID) },
                        onHomeGridSizeChange = onHomeGridSizeChange,
                        onToggleLockLayoutEditing = onToggleLockLayoutEditing,
                        onToggleSubGridPositioning = onToggleSubGridPositioning,
                        onTogglePageIndicator = onTogglePageIndicator,
                        onToggleAutoRemoveEmptyPages = onToggleAutoRemoveEmptyPages,
                        onTogglePageVerticalScroll = onTogglePageVerticalScroll
                    )

                    Box(
                        modifier = Modifier.onGloballyPositioned { coords ->
                            sectionOffsetsY[LauncherSettingsSection.APP_DRAWER] = coords.positionInParent().y.roundToInt()
                        }
                    ) {
                    AppDrawerSettingsSection(
                        settings = settings,
                        pinnedDrawerItemCount = pinnedDrawerItemCount,
                        summary = appDrawerSummary,
                        expanded = LauncherSettingsSection.APP_DRAWER in expandedSections,
                        onToggle = { toggleSection(LauncherSettingsSection.APP_DRAWER) },
                        onDismiss = onDismiss,
                        onDrawerColumnsChange = onDrawerColumnsChange,
                        onDrawerHeightPercentChange = onDrawerHeightPercentChange,
                        onToggleDrawerScrollToExpandHeight = onToggleDrawerScrollToExpandHeight,
                        onDrawerScrollModeChange = onDrawerScrollModeChange,
                        onDrawerSearchBarPositionChange = onDrawerSearchBarPositionChange,
                        onDrawerAzRailPositionChange = onDrawerAzRailPositionChange,
                        onDrawerAzPadPositionChange = onDrawerAzPadPositionChange,
                        onDrawerAzPadWidthPercentChange = onDrawerAzPadWidthPercentChange,
                        onToggleDrawerAzPadDimBackground = onToggleDrawerAzPadDimBackground,
                        onDrawerScrollTopPositionChange = onDrawerScrollTopPositionChange,
                        onToggleResetDrawerSortOnBack = onToggleResetDrawerSortOnBack,
                        onToggleHideHomeAppsInDrawer = onToggleHideHomeAppsInDrawer,
                        onToggleShowDrawerSections = onToggleShowDrawerSections,
                        onReorderDrawerSections = onReorderDrawerSections,
                        onToggleDrawerSectionVisibility = onToggleDrawerSectionVisibility,
                        onResetDrawerSectionOrder = onResetDrawerSectionOrder,
                        onOpenReorderPinnedItems = onOpenReorderPinnedItems,
                        onToggleShowMostUsedFolderInDrawer = onToggleShowMostUsedFolderInDrawer,
                        onToggleShowNotificationsFolderInDrawer = onToggleShowNotificationsFolderInDrawer,
                        onToggleRecentSearchIncludeApps = onToggleRecentSearchIncludeApps,
                        onToggleRecentSearchIncludeShortcuts = onToggleRecentSearchIncludeShortcuts,
                        onToggleRecentSearchIncludeContacts = onToggleRecentSearchIncludeContacts,
                        onToggleRecentSearchIncludeFolders = onToggleRecentSearchIncludeFolders,
                        onRecentSearchLimitChange = onRecentSearchLimitChange,
                        onRecentSearchStyleChange = onRecentSearchStyleChange,
                        onRecentSearchCornerRadiusChange = onRecentSearchCornerRadiusChange,
                        onClearRecentSearches = onClearRecentSearches
                    )
                    }

                    FoldersSettingsSection(
                        settings = settings,
                        summary = foldersSummary,
                        expanded = LauncherSettingsSection.FOLDERS in expandedSections,
                        onToggle = { toggleSection(LauncherSettingsSection.FOLDERS) },
                        onFolderColumnsChange = onFolderColumnsChange,
                        onFolderRowsChange = onFolderRowsChange,
                        onFolderSortModeChange = onFolderSortModeChange,
                        onToggleShowFolderSections = onToggleShowFolderSections,
                        onToggleShowMostUsedFolderSections = onToggleShowMostUsedFolderSections,
                        onHideFolderAppsModeChange = onHideFolderAppsModeChange,
                        onToggleHideFolderAppsInDrawerHighlights = onToggleHideFolderAppsInDrawerHighlights
                    )

                    GesturesSettingsSection(
                        settings = settings,
                        hasLockAccessibility = hasLockAccessibility,
                        summary = gesturesSummary,
                        expanded = LauncherSettingsSection.GESTURES in expandedSections,
                        onToggle = { toggleSection(LauncherSettingsSection.GESTURES) },
                        onDismiss = onDismiss,
                        onDoubleTapHomeActionChange = onDoubleTapHomeActionChange,
                        onSwipeUpHomeActionChange = onSwipeUpHomeActionChange,
                        onSwipeDownHomeActionChange = onSwipeDownHomeActionChange,
                        onToggleDrawerSwipeDownToClose = onToggleDrawerSwipeDownToClose,
                        onResetGestures = onResetGestures,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings
                    )

                    SpacingSettingsSection(
                        settings = settings,
                        summary = spacingSummary,
                        expanded = LauncherSettingsSection.SPACING in expandedSections,
                        onToggle = { toggleSection(LauncherSettingsSection.SPACING) },
                        onHomeHorizontalMarginChange = onHomeHorizontalMarginChange,
                        onHomeVerticalMarginChange = onHomeVerticalMarginChange,
                        onIconTilePaddingChange = onIconTilePaddingChange,
                        onWidgetPaddingChange = onWidgetPaddingChange,
                        onResetLayoutSpacing = onResetLayoutSpacing
                    )

                    IconsAppearanceSettingsSection(
                        settings = settings,
                        summary = iconsSummary,
                        expanded = LauncherSettingsSection.ICONS in expandedSections,
                        onToggle = { toggleSection(LauncherSettingsSection.ICONS) },
                        onIconSizePercentChange = onIconSizePercentChange,
                        onIconLabelSizeSpChange = onIconLabelSizeSpChange,
                        onToggleShowIconLabelBackground = onToggleShowIconLabelBackground,
                        onIconShapeChange = onIconShapeChange,
                        onToggleNormalizeIconSizes = onToggleNormalizeIconSizes,
                        onToggleReshapeLegacyIcons = onToggleReshapeLegacyIcons
                    )

                    MostUsedSettingsSection(
                        settings = settings,
                        summary = mostUsedSummary,
                        expanded = LauncherSettingsSection.MOST_USED in expandedSections,
                        onToggle = { toggleSection(LauncherSettingsSection.MOST_USED) },
                        onToggleMostUsedIncludeApps = onToggleMostUsedIncludeApps,
                        onToggleMostUsedIncludeShortcuts = onToggleMostUsedIncludeShortcuts,
                        onToggleMostUsedIncludeContacts = onToggleMostUsedIncludeContacts,
                        onMostUsedFolderLimitChange = onMostUsedFolderLimitChange,
                        onResetMostUsedHistory = onResetMostUsedHistory
                    )

                    Box(
                        modifier = Modifier.onGloballyPositioned { coords ->
                            sectionOffsetsY[LauncherSettingsSection.NOTIFICATIONS] = coords.positionInParent().y.roundToInt()
                        }
                    ) {
                    NotificationsWeatherCalendarSettingsSection(
                        settings = settings,
                        notificationRuleCount = notificationRuleCount,
                        notificationCardContainerCount = notificationCardContainerCount,
                        summary = notifSummary,
                        expanded = LauncherSettingsSection.NOTIFICATIONS in expandedSections,
                        onToggle = { toggleSection(LauncherSettingsSection.NOTIFICATIONS) },
                        onDismiss = onDismiss,
                        onToggleShowNotificationsInCard = onToggleShowNotificationsInCard,
                        onToggleShowWeatherCalendarCard = onToggleShowWeatherCalendarCard,
                        onTogglePinWeatherCalendarInCard = onTogglePinWeatherCalendarInCard,
                        onToggleShowNotificationBadges = onToggleShowNotificationBadges,
                        onToggleOpenNotificationDialogOnAppTap = onToggleOpenNotificationDialogOnAppTap,
                        onToggleHideOngoingNotifications = onToggleHideOngoingNotifications,
                        onToggleNotificationDynamicHeight = onToggleNotificationDynamicHeight,
                        onToggleNotificationPushContentBelow = onToggleNotificationPushContentBelow,
                        onNotificationMaxHeightChange = onNotificationMaxHeightChange,
                        onNotificationSwipeLeftActionChange = onNotificationSwipeLeftActionChange,
                        onNotificationSwipeRightActionChange = onNotificationSwipeRightActionChange,
                        onNotificationSnoozeMinutesChange = onNotificationSnoozeMinutesChange,
                        onSetNotificationCloseButtonMode = onSetNotificationCloseButtonMode,
                        onNotificationCornerRadiusChange = onNotificationCornerRadiusChange,
                        onNotificationTextScaleChange = onNotificationTextScaleChange,
                        onNotificationItemSpacingChange = onNotificationItemSpacingChange,
                        onNotificationCardPaddingChange = onNotificationCardPaddingChange,
                        onToggleShowNotificationCardHeader = onToggleShowNotificationCardHeader,
                        onNotificationMaxVisibleCountChange = onNotificationMaxVisibleCountChange,
                        onToggleAutoCollapseEmptyNotifications = onToggleAutoCollapseEmptyNotifications,
                        onToggleGroupNotificationsByApp = onToggleGroupNotificationsByApp,
                        onToggleNotificationHistoryEnabled = onToggleNotificationHistoryEnabled,
                        onNotificationHistoryLimitChange = onNotificationHistoryLimitChange,
                        onOpenNotificationHistory = onOpenNotificationHistory,
                        onOpenNotificationRules = onOpenNotificationRules,
                        onOpenNotificationCardContainers = onOpenNotificationCardContainers,
                        onNotificationCardSearchPositionChange = onNotificationCardSearchPositionChange,
                        onToggleShowWeatherInNotificationCard = onToggleShowWeatherInNotificationCard,
                        onConfigureWeatherClick = onConfigureWeatherClick,
                        onToggleShowCalendarInNotificationCard = onToggleShowCalendarInNotificationCard,
                        onCalendarEventCountChange = onCalendarEventCountChange
                    )
                    }

                    SystemPermissionsSettingsSection(
                        hasNotificationAccess = hasNotificationAccess,
                        hasLockAccessibility = hasLockAccessibility,
                        hasContactsPermission = hasContactsPermission,
                        hasSavedCrashLog = hasSavedCrashLog,
                        hasSavedErrorLog = hasSavedErrorLog,
                        summary = systemSummary,
                        expanded = LauncherSettingsSection.SYSTEM in expandedSections,
                        onToggle = { toggleSection(LauncherSettingsSection.SYSTEM) },
                        onDismiss = onDismiss,
                        onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onRequestContactsPermission = onRequestContactsPermission,
                        onBackupLayout = onBackupLayout,
                        onRestoreLayout = onRestoreLayout,
                        onExportDebugLogs = onExportDebugLogs,
                        onExportErrorLogs = onExportErrorLogs,
                        onClearSavedLogs = {
                            hasSavedCrashLog = false
                            hasSavedErrorLog = false
                            onClearCrashLog()
                        },
                        onOpenDefaultHomeSettings = onOpenDefaultHomeSettings,
                        onRestartLauncher = onRestartLauncher
                    )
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
