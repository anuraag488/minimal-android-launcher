package com.anu.launcher.feature.settings
import com.anu.launcher.core.ui.formatHomeGestureLabel
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.feature.themeeditor.ThemeAndSystemBarsSettingsSection

import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.model.ThemeAppearanceConfig


import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.R
import com.anu.launcher.data.DebugLogExporter
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.anu.launcher.model.FrequentConfig
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.data.resetAllSettingsToDefaults
import com.anu.launcher.model.FolderPreviewStyle

enum class LauncherSettingsSection(val title: String) {
    THEME("Theme & Surfaces"),
    ICONS("Icons, Chips & Badges"),
    HOME("Home Screen"),
    APP_DRAWER("App Drawer"),
    FOLDERS("Folders & Smart Lists"),
    NOTIFICATIONS("Notifications & Weather"),
    GESTURES("Gestures"),
    SYSTEM("Permissions, Backup & System")
}

class LauncherSettingsUiCallbacks(
    val onPickGestureShortcut: (HomeGestureSlot) -> Unit = {},
    val onOpenAccessibilitySettings: () -> Unit,
    val onRequestWallpaperBlurPermission: () -> Unit = {},
    val onRequestContactsPermission: () -> Unit,
    val onRequestCallPhonePermission: () -> Unit = {},
    val onAuthenticateUser: (title: String, subtitle: String, onSuccess: () -> Unit) -> Unit = { _, _, ok -> ok() },
    val onExportDebugLogs: () -> Unit,
    val onExportErrorLogs: () -> Unit,
    val onClearCrashLog: () -> Unit,
    val onOpenDefaultHomeSettings: () -> Unit,
    val onRestartLauncher: () -> Unit,
    val onShowToast: (String) -> Unit
)

private data class SettingsSearchEntry(
    val section: LauncherSettingsSection,
    val label: String,
    val keywords: String = ""
)

private val SETTINGS_SEARCH_CATALOG: List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Theme Editor (Light & Dark, Hue/Chroma, Borders, Presets & JSON)", "theme editor light dark profile separate invert key colors hue chroma saturation tone primary secondary tertiary neutral variant error border corner radius home text shadow app drawer dock folder weather calendar notification background text color opacity transparency alpha text size font scale preset save export import json"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Brightness mode & AMOLED dark", "system light dark amoled oled black smoked glass"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Surface style (Solid, Translucent, Frosted Glass)", "solid opaque translucent transparent frosted smoked glass opacity frost"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Blur (card wallpaper blur & Home popup blur)", "widget blur backdrop blur folder app drawer built-in widgets vibrancy saturation frost grain wallpaper permission"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Color palette, custom color & wallpaper swatches", "material you dynamic colors wallpaper swatches custom hex hue indigo emerald crimson gold plum cobalt teal sage amber terracotta rose violet mono"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Scheme style (Tonal Spot, Expressive, Vibrant, CMF)", "palette style tonal spot expressive vibrant fidelity content neutral rainbow fruit salad cmf materialkolor"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Contrast level & surface tint intensity", "contrast wcag surface tint neutral subtle tinted rich"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Transition animations & duration (0 = off)", "transition animation duration speed time ms off disable 0 drawer folder pages menu popup"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Motion style & font family", "material expressive springs standard reduced motion animations font sans serif mono typography"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Surface opacity / frost", "transparency card alpha"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Card & widget corner radius", "built-in widgets app drawer widget section header roundness corners"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Widget borders", "outline frame border"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Transparent status & navigation bar", "system bars black"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Reset theme & surfaces to defaults", "restore default theme glass blur opacity reset"),

    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Icon size & label size", "font size sp scale"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Icon label background", "pill backdrop text shadow"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Icon shape", "circle squircle rounded square soft square teardrop system cookie clover burst sunny arch pentagon expressive"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Normalize & reshape legacy icons", "uniform adaptive plate"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Compact chip size & corner radius", "chips pill size scale roundness corners radius drawer recent"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Badges & pills (size, order, corner, shortcut owner)", "favourite favourites pin count link shortcut owner badge pill size scale order corner hide show"),

    SettingsSearchEntry(LauncherSettingsSection.HOME, "Home columns & rows", "grid size layout density"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Lock layout editing", "prevent move resize edit lock"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Sub-grid positioning (0.5 cell)", "half cell precision"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Show page indicator", "dots multi page"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Auto-remove empty pages", "delete blank page"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Reset view on returning to launcher", "do not keep view close drawer folder return main home page top scroll"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Vertical scroll per page", "scrollable home page extra rows"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Home side & vertical margins", "edge padding spacing"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Icon tile & widget padding", "icon gap spacing 0dp edge to edge"),

    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "App Drawer view type (Grid, App Library)", "drawer view type grid app library large folder cards"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "One-handed App Drawer (lower sheet height & expand on scroll)", "one handed reachability lower half pull down sheet height expand scroll full screen"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Search keyboard (System, Built-in QWERTY, T9)", "keyboard qwerty t9 dialer keypad built in search"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Search bar position, grid columns & A–Z pad", "top bottom search columns alphabet index pad width dim background"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Customize drawer control bar (reorder buttons & match Dock)", "drawer bar customize buttons match dock search sort filter menu close icon size"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "App Drawer sections (Notifications, show, hide & reorder)", "drawer sections notifications favourites frequent frecency newly installed folders apps hide reorder show"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Reorder favourites & reset sort on Back", "favourites pin order sort name installed updated"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Smart folders (Frequent, Notifications, Other)", "frequent frecency most used recent notifications other uncategorized apps folder"),

    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Folder icon style & App Library columns (2×2, 3×3, App Library)", "folder preview style 3x3 2x2 app library 2 columns 3 columns resize large cards thumbnail"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Folder grid columns & rows", "auto folder size"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Default folder sort order", "name usage custom user defined"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Show sections in folders", "headers widgets folders apps shortcuts contacts"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Frequent (Frecency) types, limits & reset usage", "frequent frecency most used recent apps shortcuts contacts folders drawer rows folder count auto clear reset usage history"),

    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification widget, filters, swipe & snooze settings", "notifications include exclude filter apps pin swipe snooze text scale group"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification rules & auto-OTP", "rules filter highlight pin auto copy otp dismiss snooze"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification history log", "history past dismissed alerts log"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification count badges & app tap dialog", "unread dots app icon preview alerts"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Weather & Calendar settings", "google open-meteo openweather api key temperature forecast sheet hourly 7-day tap action weather app location upcoming calendar events pin"),

    SettingsSearchEntry(LauncherSettingsSection.GESTURES, "Double-tap empty area", "lock screen gesture launcher action pull notification status bar recents drawer search settings"),
    SettingsSearchEntry(LauncherSettingsSection.GESTURES, "Swipe up & swipe down on Home", "open drawer search settings lock pull notification status bar recents notifications launcher action"),
    SettingsSearchEntry(LauncherSettingsSection.GESTURES, "Swipe down to close App Drawer", "pull down dismiss app drawer search overlay"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Permissions (Notification, Accessibility, Contacts)", "access grant"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Direct dial contacts", "call phone permission immediate dialer keypad contact default action"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "App lock & Hidden items vault", "lock app biometric fingerprint pin password privacy vault grace timeout redact hide notification content lock now"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Private Space & Work Profile", "private space hide container work profile quiet mode pause resume"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Backup & restore layout", "export import json"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Log viewer, verbose debug logging & export logs", "log viewer logcat logging diagnostics crash log clear filter search"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Reset all settings to defaults", "factory reset restore default settings values"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Default Home app & restart launcher", "system home")
)

private val SETTINGS_WHITESPACE_REGEX = Regex("\\s+")

private fun matchSettingsSearch(query: String): List<SettingsSearchEntry> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    val tokens = q.lowercase().split(SETTINGS_WHITESPACE_REGEX).filter { it.isNotBlank() }
    val ranked = mutableListOf<Pair<Int, SettingsSearchEntry>>()
    SETTINGS_SEARCH_CATALOG.forEach { entry ->
        val labelRank = AppSearchMatcher.labelOrPackageMatchRank(entry.label, "", q)
        val sectionRank = AppSearchMatcher.labelOrPackageMatchRank(entry.section.title, "", q)
        val combinedText = "${entry.label} ${entry.section.title} ${entry.keywords}".lowercase()
        val allTokensMatch = tokens.all { tok -> combinedText.contains(tok) }
        val rank = when {
            labelRank in 0..2 -> labelRank
            allTokensMatch && entry.label.contains(q, ignoreCase = true) -> 2
            labelRank in 3..4 -> 3
            allTokensMatch -> 4
            sectionRank in 0..2 -> 5
            labelRank >= 0 -> 6
            else -> -1
        }
        if (rank >= 0) {
            ranked.add(rank to entry)
        }
    }
    return ranked
        .sortedWith(compareBy<Pair<Int, SettingsSearchEntry>> { it.first }.thenBy { it.second.section.ordinal })
        .map { it.second }
}

private data class LauncherSettingsSummaries(
    val theme: String,
    val icons: String,
    val home: String,
    val folders: String,
    val notifications: String,
    val gestures: String,
    val system: String
)

private fun buildLauncherSettingsSummaries(
    launcherState: LauncherState,
    appsByKey: Map<String, AppInfo>,
    enabledPermissionsCount: Int
): LauncherSettingsSummaries {
    val settings = launcherState.settings
    val notificationRuleCount = launcherState.notificationRules.count { it.enabled }

    val themeSummary = buildString {
        append(settings.themeMode.label)
        val lightOpacity = settings.resolvedSurfaceOpacityPercent(isDark = false)
        val darkOpacity = settings.resolvedSurfaceOpacityPercent(isDark = true)
        val isSolidSurface = !settings.transparentSurfaces && when (settings.themeMode) {
            ThemeModeOption.LIGHT -> lightOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
            ThemeModeOption.DARK -> darkOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
            ThemeModeOption.SYSTEM -> lightOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT &&
                darkOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        }
        val surfaceLabel = when {
            settings.transparentSurfaces ->
                if (settings.themeMode != ThemeModeOption.LIGHT && settings.useAmoledInDarkMode) "Smoked glass" else "Frosted glass"
            isSolidSurface ->
                if (settings.themeMode != ThemeModeOption.LIGHT && settings.useAmoledInDarkMode) "AMOLED solid" else "Solid"
            else ->
                if (settings.themeMode != ThemeModeOption.LIGHT && settings.useAmoledInDarkMode) "AMOLED" else "Translucent"
        }
        append(" • $surfaceLabel")
        append(" • ${settings.themeAccent.label}")
        if (settings.themeTextScalePercent != ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT) {
            append(" • ${settings.themeTextScalePercent}% text")
        }
        val totalCustomColors = settings.totalCustomThemeAdjustmentsCount
        if (totalCustomColors > 0) {
            append(" • $totalCustomColors custom")
        }
        if (!isSolidSurface) {
            val opacityLabel = when (settings.themeMode) {
                ThemeModeOption.LIGHT -> "${lightOpacity}%"
                ThemeModeOption.DARK -> "${darkOpacity}%"
                ThemeModeOption.SYSTEM -> if (lightOpacity == darkOpacity) "${darkOpacity}%" else "L${lightOpacity}%/D${darkOpacity}%"
            }
            append(" • $opacityLabel ${if (settings.transparentSurfaces) "frost" else "opacity"}")
            if (settings.widgetBlurEnabled) {
                append(" • ${settings.widgetBlurRadiusDp}dp blur")
            } else if (settings.transparentSurfaces && settings.glassBlurRadiusDp > 0) {
                append(" • ${settings.glassBlurRadiusDp}dp popup blur")
            }
        }
    }

    val iconsSummary = buildString {
        append("${settings.iconSizePercent}% • ${settings.iconLabelSizeSp}sp • ${settings.iconShape.label}")
        append(" • Chips ${settings.compactChipSizePercent}% (${settings.compactChipCornerRadiusDp}dp)")
        val hasCustomBadges = settings.iconBadgeSizePercent != IconBadgeConfig.DEFAULT_SIZE_PERCENT ||
            IconBadgeType.sanitizeOrder(settings.iconBadgeOrder) != IconBadgeType.DEFAULT_ORDER ||
            settings.pinBadgeCorner != IconBadgeConfig.DEFAULT_PIN_CORNER ||
            settings.countBadgeCorner != IconBadgeConfig.DEFAULT_COUNT_CORNER ||
            settings.linkBadgeCorner != IconBadgeConfig.DEFAULT_LINK_CORNER ||
            settings.shortcutBadgeCorner != IconBadgeConfig.DEFAULT_SHORTCUT_CORNER ||
            !settings.showShortcutOwnerBadge
        if (hasCustomBadges) append(" • Custom pills")
    }

    val homeSummary = buildString {
        append("${settings.homeColumns}×${settings.homeRows} grid")
        if (settings.subGridPositioning) append(" • 0.5-cell")
        if (settings.lockLayoutEditing) append(" • Locked")
        append(" • Margins ${settings.homeHorizontalMarginDp}/${settings.homeVerticalMarginDp}dp")
        append(" • Pad ${settings.iconTilePaddingDp}/${settings.widgetPaddingDp}dp")
    }

    val foldersSummary = buildList {
        val colsShort = FolderGridConfig.formatColumnsShort(settings.folderColumns)
        val rowsShort = FolderGridConfig.formatRowsLabel(settings.folderRows)
        add("Folders $colsShort×$rowsShort")
        if (settings.folderPreviewStyle != FolderPreviewStyle.GRID_2X2) {
            add(settings.folderPreviewStyle.label)
        }
        add(settings.folderSortMode.label)
        val drawerFrequentLabel = if (settings.frequentDrawerLimit <= FrequentConfig.DRAWER_LIMIT_AUTO) {
            "Auto"
        } else {
            "${settings.frequentDrawerLimit}"
        }
        add("Frequent $drawerFrequentLabel/${settings.frequentFolderLimit}")
    }.joinToString(" • ")

    val notifSummary = buildList {
        if (notificationRuleCount > 0) {
            add("$notificationRuleCount rule${if (notificationRuleCount == 1) "" else "s"}")
        }
        if (settings.showNotificationBadges) add("Badges")
        if (settings.showWeatherWidget) {
            add(if (settings.weatherUseFahrenheit) "Weather (°F)" else "Weather (°C)")
        }
        if (settings.showCalendarWidget) {
            add("Calendar (${settings.calendarEventCount})")
        }
    }.joinToString(" • ").ifEmpty { "Filters, rules, badges, Weather & Calendar" }

    val gesturesSummary =
        "2×tap ${formatHomeGestureLabel(settings.doubleTapHomeAction, settings.doubleTapHomeTarget, appsByKey, launcherState.pinnedShortcuts)} • " +
            "↑ ${formatHomeGestureLabel(settings.swipeUpHomeAction, settings.swipeUpHomeTarget, appsByKey, launcherState.pinnedShortcuts)} • " +
            "↓ ${formatHomeGestureLabel(settings.swipeDownHomeAction, settings.swipeDownHomeTarget, appsByKey, launcherState.pinnedShortcuts)}"
    val systemSummary = "$enabledPermissionsCount/3 permissions • Backup & Logs"

    return LauncherSettingsSummaries(
        theme = themeSummary,
        icons = iconsSummary,
        home = homeSummary,
        folders = foldersSummary,
        notifications = notifSummary,
        gestures = gesturesSummary,
        system = systemSummary
    )
}

@Composable
fun LauncherSettingsScreen(
    stateHolder: LauncherStateHolder,
    initialExpandedSection: LauncherSettingsSection? = null,
    navigationTick: Int = 0,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasContactsPermission: Boolean,
    hasCallPhonePermission: Boolean = false,
    uiCallbacks: LauncherSettingsUiCallbacks,
    allApps: List<AppInfo> = emptyList(),
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    onOpenThemeEditor: () -> Unit = {},
    onClose: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings

    val searchState = rememberTextFieldState()
    val searchQuery = searchState.text.toString()
    var debouncedSettingsSearchQuery by remember { mutableStateOf("") }
    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedSettingsSearchQuery = ""
        } else {
            delay(200L)
            debouncedSettingsSearchQuery = searchQuery
        }
    }
    var expandedSections by remember(initialExpandedSection, navigationTick) {
        mutableStateOf(
            if (initialExpandedSection != null) setOf(initialExpandedSection) else emptySet()
        )
    }
    val allExpanded = expandedSections.size == LauncherSettingsSection.entries.size
    val settingsScrollState = rememberScrollState()
    val sectionOffsetsY = remember { HashMap<LauncherSettingsSection, Int>() }

    val isSearching = debouncedSettingsSearchQuery.isNotBlank()
    val searchMatches = remember(debouncedSettingsSearchQuery) { matchSettingsSearch(debouncedSettingsSearchQuery) }
    val matchingSections = remember(searchMatches) {
        searchMatches.mapTo(LinkedHashSet()) { it.section }
    }
    val matchLabelsBySection = remember(searchMatches) {
        searchMatches.groupBy({ it.section }, { it.label })
    }

    LaunchedEffect(initialExpandedSection, navigationTick) {
        val target = initialExpandedSection ?: return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        val y = sectionOffsetsY[target]
        if (y != null && y > 0) {
            settingsScrollState.animateScrollTo(y)
        }
    }

    var hasSavedCrashLog by remember { mutableStateOf(false) }
    var hasSavedErrorLog by remember { mutableStateOf(false) }
    var hasSavedDebugLog by remember { mutableStateOf(false) }
    LaunchedEffect(settings.enableDebugLogging) {
        if (settings.enableDebugLogging) {
            delay(150L)
        }
        val appCtx = context.applicationContext
        val (crash, err, dbg) = withContext(Dispatchers.IO) {
            Triple(
                DebugLogExporter.hasSavedCrashLog(appCtx),
                com.anu.launcher.core.LauncherLogger.hasSavedErrorLog(appCtx),
                com.anu.launcher.core.LauncherLogger.hasSavedDebugLog(appCtx)
            )
        }
        hasSavedCrashLog = crash
        hasSavedErrorLog = err
        hasSavedDebugLog = dbg
    }

    var showResetAllSettingsConfirm by remember { mutableStateOf(false) }
    var keepWeatherKeysOnReset by remember { mutableStateOf(true) }

    val enabledPermissionsCount = (if (hasNotificationAccess) 1 else 0) +
        (if (hasLockAccessibility) 1 else 0) +
        (if (hasContactsPermission) 1 else 0)
    val appsByKey = remember(allApps) { allApps.associateBy { it.key } }
    val summaries = remember(
        launcherState.settings,
        launcherState.notificationRules,
        launcherState.pinnedShortcuts,
        appsByKey,
        enabledPermissionsCount
    ) {
        buildLauncherSettingsSummaries(
            launcherState = launcherState,
            appsByKey = appsByKey,
            enabledPermissionsCount = enabledPermissionsCount
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.dialogSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        LauncherSettingsHeaderBar(
            isSearching = isSearching,
            allExpanded = allExpanded,
            onOpenThemeEditor = onOpenThemeEditor,
            onToggleExpandAll = {
                expandedSections = if (allExpanded) {
                    emptySet()
                } else {
                    LauncherSettingsSection.entries.toSet()
                }
            },
            onClose = onClose
        )

        LauncherSettingsSearchBar(
            searchState = searchState,
            searchQuery = searchQuery,
            isSearching = isSearching,
            searchMatches = searchMatches,
            onJumpToSection = { target ->
                searchState.clearText()
                expandedSections = expandedSections + target
                scope.launch {
                    withFrameNanos { }
                    withFrameNanos { }
                    val y = sectionOffsetsY[target]
                    if (y != null) {
                        settingsScrollState.animateScrollTo(y.coerceAtLeast(0))
                    }
                }
            }
        )

        HorizontalDivider(color = palette.divider)

        LauncherSettingsSectionsList(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            stateHolder = stateHolder,
            uiCallbacks = uiCallbacks,
            allApps = allApps,
            appIconByPackage = appIconByPackage,
            shortcutIcons = shortcutIcons,
            hasNotificationAccess = hasNotificationAccess,
            hasLockAccessibility = hasLockAccessibility,
            hasContactsPermission = hasContactsPermission,
            hasCallPhonePermission = hasCallPhonePermission,
            hasSavedCrashLog = hasSavedCrashLog,
            hasSavedErrorLog = hasSavedErrorLog,
            hasSavedDebugLog = hasSavedDebugLog,
            summaries = summaries,
            isSearching = isSearching,
            debouncedSearchQuery = debouncedSettingsSearchQuery,
            matchingSections = matchingSections,
            matchLabelsBySection = matchLabelsBySection,
            expandedSections = expandedSections,
            scrollState = settingsScrollState,
            sectionOffsetsY = sectionOffsetsY,
            onClearSearch = { searchState.clearText() },
            onToggleSection = { id ->
                expandedSections = if (id in expandedSections) {
                    expandedSections - id
                } else {
                    expandedSections + id
                }
            },
            onOpenThemeEditor = onOpenThemeEditor,
            onDismiss = {},
            onClearSavedLogs = {
                hasSavedCrashLog = false
                hasSavedErrorLog = false
                hasSavedDebugLog = false
                uiCallbacks.onClearCrashLog()
            },
            onRequestResetAllSettings = {
                keepWeatherKeysOnReset = true
                showResetAllSettingsConfirm = true
            }
        )

        if (showResetAllSettingsConfirm) {
            val currentSettings = stateHolder.state.settings
            val hasWeatherKeys = currentSettings.hasAnyWeatherApiKey
            ResetAllSettingsConfirmDialog(
                hasWeatherKeys = hasWeatherKeys,
                keepWeatherKeysOnReset = keepWeatherKeysOnReset,
                onKeepWeatherKeysChange = { keepWeatherKeysOnReset = it },
                onDismiss = { showResetAllSettingsConfirm = false },
                onConfirmReset = {
                    showResetAllSettingsConfirm = false
                    stateHolder.resetAllSettingsToDefaults(keepWeatherApiKeys = keepWeatherKeysOnReset)
                    uiCallbacks.onShowToast("All settings reset to defaults")
                }
            )
        }
    }
}

@Composable
private fun LauncherSettingsHeaderBar(
    isSearching: Boolean,
    allExpanded: Boolean,
    onOpenThemeEditor: () -> Unit,
    onToggleExpandAll: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up),
                    contentDescription = "Back",
                    tint = palette.textPrimary,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(if (isRtl) 90f else -90f)
                )
            }
            Text(
                text = "Launcher Settings",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onOpenThemeEditor,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_wallpaper),
                contentDescription = "Theme Editor",
                tint = palette.primary,
                modifier = Modifier.size(20.dp)
            )
        }

        if (!isSearching) {
            TextButton(
                onClick = onToggleExpandAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (allExpanded) "Collapse" else "Expand",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary
                )
            }
        }
    }
}

@Composable
private fun LauncherSettingsSearchBar(
    searchState: TextFieldState,
    searchQuery: String,
    isSearching: Boolean,
    searchMatches: List<SettingsSearchEntry>,
    onJumpToSection: (LauncherSettingsSection) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val searchRadiusDp = LocalLauncherCornerRadiusDp.current.coerceIn(0, 21)
        val settingsSearchShape = remember(searchRadiusDp) { RoundedCornerShape(searchRadiusDp.dp) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 42.dp)
                .clip(settingsSearchShape)
                .background(palette.cardSurfaceSubtle)
                .border(
                    width = if (isSearching) 1.5.dp else 1.dp,
                    color = if (isSearching) palette.primary else palette.borderSubtle,
                    shape = settingsSearchShape
                )
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = if (isSearching) palette.primary else palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Search settings (blur, snooze, pad, swipe…)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textHint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    state = searchState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { searchState.clearText() },
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(palette.borderSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Clear search",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        if (isSearching && searchMatches.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                searchMatches.take(8).forEach { match ->
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(palette.primaryContainer.copy(alpha = 0.85f))
                            .border(0.75.dp, palette.primary.copy(alpha = 0.5f), PillShape)
                            .clickable { onJumpToSection(match.section) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = match.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LauncherSettingsSectionsList(
    modifier: Modifier,
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    allApps: List<AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasContactsPermission: Boolean,
    hasCallPhonePermission: Boolean,
    hasSavedCrashLog: Boolean,
    hasSavedErrorLog: Boolean,
    hasSavedDebugLog: Boolean,
    summaries: LauncherSettingsSummaries,
    isSearching: Boolean,
    debouncedSearchQuery: String,
    matchingSections: Set<LauncherSettingsSection>,
    matchLabelsBySection: Map<LauncherSettingsSection, List<String>>,
    expandedSections: Set<LauncherSettingsSection>,
    scrollState: ScrollState,
    sectionOffsetsY: MutableMap<LauncherSettingsSection, Int>,
    onClearSearch: () -> Unit,
    onToggleSection: (LauncherSettingsSection) -> Unit,
    onOpenThemeEditor: () -> Unit,
    onDismiss: () -> Unit,
    onClearSavedLogs: () -> Unit,
    onRequestResetAllSettings: () -> Unit
) {
    val palette = LocalLauncherPalette.current

    fun isSectionVisible(id: LauncherSettingsSection): Boolean =
        !isSearching || id in matchingSections

    fun isSectionExpanded(id: LauncherSettingsSection): Boolean =
        if (isSearching) id in matchingSections else id in expandedSections

    fun effectiveSummary(id: LauncherSettingsSection, baseSummary: String): String {
        if (!isSearching) return baseSummary
        val labels = matchLabelsBySection[id].orEmpty()
        return if (labels.isEmpty()) baseSummary else "Matches: ${labels.take(3).joinToString(" • ")}"
    }

    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isSearching && matchingSections.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 36.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No settings match \"${debouncedSearchQuery.trim()}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = onClearSearch) {
                        Text("Clear search", color = palette.primary)
                    }
                }
            }
        }

        if (isSectionVisible(LauncherSettingsSection.THEME)) {
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.THEME] = coords.positionInParent().y.roundToInt()
                }
            ) {
                ThemeAndSystemBarsSettingsSection(
                    stateHolder = stateHolder,
                    summary = effectiveSummary(LauncherSettingsSection.THEME, summaries.theme),
                    expanded = isSectionExpanded(LauncherSettingsSection.THEME),
                    onToggle = { onToggleSection(LauncherSettingsSection.THEME) },
                    onOpenThemeEditor = onOpenThemeEditor,
                    onRequestWallpaperBlurPermission = uiCallbacks.onRequestWallpaperBlurPermission,
                    onShowToast = uiCallbacks.onShowToast
                )
            }
        }

        if (isSectionVisible(LauncherSettingsSection.ICONS)) {
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.ICONS] = coords.positionInParent().y.roundToInt()
                }
            ) {
                IconsAppearanceSettingsSection(
                    stateHolder = stateHolder,
                    summary = effectiveSummary(LauncherSettingsSection.ICONS, summaries.icons),
                    expanded = isSectionExpanded(LauncherSettingsSection.ICONS),
                    onToggle = { onToggleSection(LauncherSettingsSection.ICONS) }
                )
            }
        }

        if (isSectionVisible(LauncherSettingsSection.HOME)) {
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.HOME] = coords.positionInParent().y.roundToInt()
                }
            ) {
                HomeGridSettingsSection(
                    stateHolder = stateHolder,
                    uiCallbacks = uiCallbacks,
                    summary = effectiveSummary(LauncherSettingsSection.HOME, summaries.home),
                    expanded = isSectionExpanded(LauncherSettingsSection.HOME),
                    onToggle = { onToggleSection(LauncherSettingsSection.HOME) }
                )
            }
        }

        if (isSectionVisible(LauncherSettingsSection.APP_DRAWER)) {
            val drawerSettings = stateHolder.state.settings
            val drawerBaseSummary = buildString {
                append("${drawerSettings.drawerViewType.label} • ${drawerSettings.drawerColumns} cols • ${drawerSettings.drawerKeyboardMode.label}")
                if (drawerSettings.drawerOneHandedEnabled) {
                    append(" • One-handed ${drawerSettings.drawerOneHandedHeightPercent}%")
                }
            }
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.APP_DRAWER] = coords.positionInParent().y.roundToInt()
                }
            ) {
                AppDrawerSettingsSection(
                    stateHolder = stateHolder,
                    summary = effectiveSummary(LauncherSettingsSection.APP_DRAWER, drawerBaseSummary),
                    expanded = isSectionExpanded(LauncherSettingsSection.APP_DRAWER),
                    onToggle = { onToggleSection(LauncherSettingsSection.APP_DRAWER) },
                    onDismiss = onDismiss
                )
            }
        }

        if (isSectionVisible(LauncherSettingsSection.FOLDERS)) {
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.FOLDERS] = coords.positionInParent().y.roundToInt()
                }
            ) {
                FoldersSettingsSection(
                    stateHolder = stateHolder,
                    uiCallbacks = uiCallbacks,
                    summary = effectiveSummary(LauncherSettingsSection.FOLDERS, summaries.folders),
                    expanded = isSectionExpanded(LauncherSettingsSection.FOLDERS),
                    onToggle = { onToggleSection(LauncherSettingsSection.FOLDERS) }
                )
            }
        }

        if (isSectionVisible(LauncherSettingsSection.NOTIFICATIONS)) {
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.NOTIFICATIONS] = coords.positionInParent().y.roundToInt()
                }
            ) {
                NotificationsSettingsSection(
                    stateHolder = stateHolder,
                    uiCallbacks = uiCallbacks,
                    summary = effectiveSummary(LauncherSettingsSection.NOTIFICATIONS, summaries.notifications),
                    expanded = isSectionExpanded(LauncherSettingsSection.NOTIFICATIONS),
                    onToggle = { onToggleSection(LauncherSettingsSection.NOTIFICATIONS) },
                    onDismiss = onDismiss
                )
            }
        }

        if (isSectionVisible(LauncherSettingsSection.GESTURES)) {
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.GESTURES] = coords.positionInParent().y.roundToInt()
                }
            ) {
                GesturesSettingsSection(
                    stateHolder = stateHolder,
                    uiCallbacks = uiCallbacks,
                    allApps = allApps,
                    appIconByPackage = appIconByPackage,
                    shortcutIcons = shortcutIcons,
                    hasLockAccessibility = hasLockAccessibility,
                    hasNotificationAccess = hasNotificationAccess,
                    summary = effectiveSummary(LauncherSettingsSection.GESTURES, summaries.gestures),
                    expanded = isSectionExpanded(LauncherSettingsSection.GESTURES),
                    onToggle = { onToggleSection(LauncherSettingsSection.GESTURES) },
                    onDismiss = onDismiss
                )
            }
        }

        if (isSectionVisible(LauncherSettingsSection.SYSTEM)) {
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.SYSTEM] = coords.positionInParent().y.roundToInt()
                }
            ) {
                SystemPermissionsSettingsSection(
                    stateHolder = stateHolder,
                    uiCallbacks = uiCallbacks,
                    hasNotificationAccess = hasNotificationAccess,
                    hasLockAccessibility = hasLockAccessibility,
                    hasContactsPermission = hasContactsPermission,
                    hasCallPhonePermission = hasCallPhonePermission,
                    hasSavedCrashLog = hasSavedCrashLog,
                    hasSavedErrorLog = hasSavedErrorLog,
                    hasSavedDebugLog = hasSavedDebugLog,
                    summary = effectiveSummary(LauncherSettingsSection.SYSTEM, summaries.system),
                    expanded = isSectionExpanded(LauncherSettingsSection.SYSTEM),
                    onToggle = { onToggleSection(LauncherSettingsSection.SYSTEM) },
                    onDismiss = onDismiss,
                    onClearSavedLogs = onClearSavedLogs,
                    onRequestResetAllSettings = onRequestResetAllSettings
                )
            }
        }
    }
}

@Composable
private fun ResetAllSettingsConfirmDialog(
    hasWeatherKeys: Boolean,
    keepWeatherKeysOnReset: Boolean,
    onKeepWeatherKeysChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirmReset: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(
                text = "Reset all settings?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Resets all launcher settings (theme, icons, grid, drawer, folders, notifications, weather, and gestures) to defaults. Your Home pages, folders, widgets, shortcuts, contacts, and notification rules will be kept.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            if (hasWeatherKeys) {
                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Keep saved Weather API keys",
                    subtitle = "Preserve your saved Weather API key(s)",
                    checked = keepWeatherKeysOnReset,
                    onCheckedChange = onKeepWeatherKeysChange
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = palette.textSecondary)
                }
                TextButton(onClick = onConfirmReset) {
                    Text(
                        text = "Reset settings",
                        fontWeight = FontWeight.SemiBold,
                        color = palette.danger
                    )
                }
            }
        }
    }
}


