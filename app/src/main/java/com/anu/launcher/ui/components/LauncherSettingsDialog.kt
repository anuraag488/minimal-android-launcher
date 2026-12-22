package com.anu.launcher.ui.components

import com.anu.launcher.model.ThemeAppearanceConfig

import com.anu.launcher.model.FloatingSearchPageScope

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.data.resetAllSettingsToDefaults
import com.anu.launcher.model.FolderPreviewStyle

enum class LauncherSettingsSection(val title: String) {
    THEME("Theme & Surfaces"),
    ICONS("Icons, Chips & Badges"),
    HOME("Home Screen"),
    FLOATING_SEARCH("Floating Search"),
    APP_DRAWER("App Drawer"),
    FOLDERS("Folders & Smart Lists"),
    SMART_HUB("Smart Hub"),
    NOTIFICATIONS("Notifications & Weather"),
    GESTURES("Gestures"),
    SYSTEM("Permissions, Backup & System")
}

class LauncherSettingsUiCallbacks(
    val onOpenReorderPinnedItems: () -> Unit,
    val onOpenNotificationHistory: () -> Unit,
    val onOpenNotificationRules: () -> Unit,
    val onOpenSmartHubSectionsForCard: (String?) -> Unit,
    val onCustomizeSmartHubCard: (String) -> Unit = {},
    val onMoveFloatingSearch: () -> Unit = {},
    val onOpenNotificationsContainerSettings: () -> Unit = {},
    val onOpenWeatherCalendarContainerSettings: () -> Unit = {},
    val onPickGestureShortcut: (HomeGestureSlot) -> Unit = {},
    val onConfigureWeatherClick: () -> Unit,
    val onOpenNotificationAccessSettings: () -> Unit,
    val onOpenAccessibilitySettings: () -> Unit,
    val onRequestWallpaperBlurPermission: () -> Unit = {},
    val onRequestContactsPermission: () -> Unit,
    val onRequestCallPhonePermission: () -> Unit = {},
    val onOpenManageLockedApps: () -> Unit = {},
    val onAuthenticateUser: (title: String, subtitle: String, onSuccess: () -> Unit) -> Unit = { _, _, ok -> ok() },
    val onBackupLayout: () -> Unit,
    val onRestoreLayout: () -> Unit,
    val onOpenLogViewer: () -> Unit = {},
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
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Brightness mode & AMOLED dark", "system light dark amoled oled black smoked glass"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Surface style (Solid, Translucent, Frosted Glass)", "solid opaque translucent transparent frosted smoked glass opacity frost"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Blur (card wallpaper blur & Home popup blur)", "widget blur backdrop blur folder app drawer smart hub vibrancy saturation frost grain wallpaper permission"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Color palette, custom color & wallpaper swatches", "material you dynamic colors wallpaper swatches custom hex hue indigo emerald crimson gold plum cobalt teal sage amber terracotta rose violet mono"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Scheme style (Tonal Spot, Expressive, Vibrant, CMF)", "palette style tonal spot expressive vibrant fidelity content neutral rainbow fruit salad cmf materialkolor"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Contrast level & surface tint intensity", "contrast wcag surface tint neutral subtle tinted rich"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Motion style & font family", "material expressive springs standard reduced motion animations font sans serif mono typography"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Surface opacity / frost", "transparency card alpha"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Card & widget corner radius", "smart hub app drawer widget section header roundness corners"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Widget borders", "outline frame border"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Transparent status & navigation bar", "system bars black"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Reset theme & surfaces to defaults", "restore default theme glass blur opacity reset"),

    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Icon size & label size", "font size sp scale"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Icon label background", "pill backdrop text shadow"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Icon shape", "circle squircle rounded square teardrop system cookie clover burst sunny arch pentagon expressive"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Normalize & reshape legacy icons", "uniform adaptive plate"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Compact chip size & corner radius", "chips pill size scale roundness corners radius drawer recent"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Badges & pills (size, order, corner, shortcut owner)", "pin count link shortcut owner badge pill size scale order corner hide show"),

    SettingsSearchEntry(LauncherSettingsSection.HOME, "Home columns & rows", "grid size layout density"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Lock layout editing", "prevent move resize edit lock"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Sub-grid positioning (0.5 cell)", "half cell precision"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Show page indicator", "dots multi page"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Auto-remove empty pages", "delete blank page"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Vertical scroll per page", "scrollable home page extra rows"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Home side & vertical margins", "edge padding spacing"),
    SettingsSearchEntry(LauncherSettingsSection.HOME, "Icon tile & widget padding", "icon gap spacing 0dp edge to edge"),

    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "App Drawer layout & chip columns", "compact chips icon grid columns auto"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Drawer columns & height", "sheet height thumb reach"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Scroll to expand drawer height", "full screen expand"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Drawer scroll behavior", "continuous snap row paged page scrolling"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Drawer search bar position", "top bottom search"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Show App Drawer bottom bar, button order & visibility", "hide bottom bar rearrange reorder search sort filter menu buttons"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Search keyboard (System, Built-in QWERTY, T9)", "keyboard qwerty t9 dialer keypad built in search"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "A–Z fast-scroll rail & pad", "alphabet index pad width dim background"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Controls & Go-to-Top button position", "left center right scroll top"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Reset sort to Smart on Back", "sort name installed updated"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Hide Home screen apps", "duplicate home drawer"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Drawer sections & section order", "headers dividers pinned folders reorder"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Reorder pinned items", "pin order"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Smart folders in Drawer (Most Used, Notifications, Other)", "most used notifications other uncategorized apps folder"),

    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Folder icon style & App Library columns (2×2, 3×3, App Library)", "folder preview style 3x3 2x2 app library 2 columns 3 columns resize large cards thumbnail"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Folder grid columns & rows", "auto folder size"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Default folder sort order", "name usage custom user defined"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Show sections in folders", "headers widgets folders apps shortcuts contacts"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Hide folder items in App Drawer", "hide drawer folder highlights"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Include in Most Used & limits", "apps shortcuts contacts drawer rows folder count auto reset history"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Recently used items, types, layout & reset usage", "recently used recent searches chips grid limit clear reset usage most used history"),

    SettingsSearchEntry(LauncherSettingsSection.SMART_HUB, "Smart Hub sections, built-in widgets, containers & canvases", "smart hub reorder sections weather calendar notifications app drawer third party widgets free grid canvas mix icons resize move auto collapse pinned most used recently used newly installed folders folder contents horizontal strip chips manual split include item types apps shortcuts contacts"),
    SettingsSearchEntry(LauncherSettingsSection.SMART_HUB, "Auto-collapse containers on Back press", "smart hub back button collapse fold"),
    SettingsSearchEntry(LauncherSettingsSection.SMART_HUB, "Stick container headers & pin collapsed scrolled headers", "smart hub sticky header pin collapsed scroll container notification group"),
    SettingsSearchEntry(LauncherSettingsSection.SMART_HUB, "Smart Hub container spacing, padding & hide background", "0dp gap space between containers transparent background"),
    SettingsSearchEntry(LauncherSettingsSection.FLOATING_SEARCH, "Floating Search button, page scope, move mode & gestures", "floating search pin all pages selected pages move anywhere free float bottom left center right az pad tap long press swipe up slide scrub sort filter menu order lock screen"),

    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification widget, filters, swipe & snooze settings", "notifications include exclude filter apps pin swipe snooze preview text scale group"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification rules & auto-OTP", "rules filter highlight pin auto copy otp dismiss snooze"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification history log", "history past dismissed alerts log"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification count badges & app tap dialog", "unread dots app icon preview alerts"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Weather & Calendar settings", "google weather openweathermap owm api key temperature forecast location upcoming calendar events pin"),

    SettingsSearchEntry(LauncherSettingsSection.GESTURES, "Double-tap empty area", "lock screen gesture launcher action pull notification status bar recents drawer search settings"),
    SettingsSearchEntry(LauncherSettingsSection.GESTURES, "Swipe up & swipe down on Home", "open drawer search settings lock pull notification status bar recents notifications launcher action"),
    SettingsSearchEntry(LauncherSettingsSection.GESTURES, "Swipe down to close App Drawer", "pull down dismiss"),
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
    val appDrawer: String,
    val folders: String,
    val smartHub: String,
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
        val isSolidSurface = !settings.transparentSurfaces &&
            settings.surfaceOpacityPercent >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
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
        if (!isSolidSurface) {
            append(" • ${settings.surfaceOpacityPercent}% ${if (settings.transparentSurfaces) "frost" else "opacity"}")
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

    val appDrawerSummary = buildString {
        if (settings.drawerLayoutStyle == DrawerLayoutStyle.COMPACT_CHIPS) {
            val colsPart = if (settings.drawerCompactChipColumns > CompactChipConfig.AUTO_COLUMNS) {
                "${settings.drawerCompactChipColumns} cols"
            } else {
                "Auto"
            }
            append("Compact chips ($colsPart)")
        } else {
            append("${settings.drawerColumns} cols")
        }
        if (settings.drawerScrollMode != DrawerScrollMode.CONTINUOUS) {
            append(" • ${settings.drawerScrollMode.label}")
        }
        if (settings.drawerHeightPercent < 100) append(" • ${settings.drawerHeightPercent}% height")
        if (!settings.showDrawerBottomBar) append(" • Bar hidden")
        else if (settings.drawerSearchBarPosition == DrawerSearchBarPosition.BOTTOM) append(" • Bottom bar")
        if (settings.drawerKeyboardMode != DrawerKeyboardMode.SYSTEM) append(" • ${settings.drawerKeyboardMode.label} keypad")
        if (settings.drawerAzRailPosition == DrawerAzRailPosition.PAD) append(" • A–Z Pad (${settings.drawerAzPadPosition.label})") else if (settings.drawerAzRailPosition != DrawerAzRailPosition.OFF) append(" • A–Z ${settings.drawerAzRailPosition.label}")
        if (settings.showDrawerSections) append(" • Sections")
        if (settings.hiddenDrawerSections.isNotEmpty()) append(" • ${settings.hiddenDrawerSections.size} hidden")
        if (settings.hideHomeAppsInDrawer) append(" • Hide Home apps")
    }

    val foldersSummary = buildList {
        val colsShort = FolderGridConfig.formatColumnsShort(settings.folderColumns)
        val rowsShort = FolderGridConfig.formatRowsLabel(settings.folderRows)
        add("Folders $colsShort×$rowsShort")
        if (settings.folderPreviewStyle != FolderPreviewStyle.GRID_2X2) {
            add(settings.folderPreviewStyle.label)
        }
        add(settings.folderSortMode.label)
        val drawerMostUsedLabel = if (settings.mostUsedDrawerLimit <= MostUsedConfig.DRAWER_LIMIT_AUTO) {
            "Auto"
        } else {
            "${settings.mostUsedDrawerLimit}"
        }
        add("Most Used $drawerMostUsedLabel/${settings.mostUsedFolderLimit}")
        add("Recent ${settings.recentlyUsedLimit}")
    }.joinToString(" • ")

    val smartHubSummary = buildList {
        val activeBuiltins = launcherState.smartHubBuiltins.count { it.enabled }
        val activeContainers = launcherState.smartHubContainers.count { it.enabled }
        val activeWidgets = launcherState.smartHubWidgets.count { it.enabled }
        if (activeBuiltins > 0) add("$activeBuiltins built-in${if (activeBuiltins == 1) "" else "s"}")
        if (activeContainers > 0) add("$activeContainers container${if (activeContainers == 1) "" else "s"}")
        if (activeWidgets > 0) add("$activeWidgets canvas${if (activeWidgets == 1) "" else "es"}")
        if (settings.hideSmartHubBackground) add("No bg")
    }.joinToString(" • ").ifEmpty { "Built-in widgets, containers & canvases" }

    val notifSummary = buildList {
        if (notificationRuleCount > 0) {
            add("$notificationRuleCount rule${if (notificationRuleCount == 1) "" else "s"}")
        }
        if (settings.showNotificationBadges) add("Badges")
        if (settings.showWeatherInSmartHub) {
            add(if (settings.weatherUseFahrenheit) "Weather (°F)" else "Weather (°C)")
        }
        if (settings.showCalendarInSmartHub) {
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
        appDrawer = appDrawerSummary,
        folders = foldersSummary,
        smartHub = smartHubSummary,
        notifications = notifSummary,
        gestures = gesturesSummary,
        system = systemSummary
    )
}

@Composable
fun LauncherSettingsDialog(
    stateHolder: LauncherStateHolder,
    initialExpandedSection: LauncherSettingsSection? = null,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasContactsPermission: Boolean,
    hasCallPhonePermission: Boolean = false,
    uiCallbacks: LauncherSettingsUiCallbacks,
    allApps: List<AppInfo> = emptyList(),
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    onDismiss: () -> Unit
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
    var expandedSections by remember(initialExpandedSection) {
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

    LaunchedEffect(initialExpandedSection) {
        val target = initialExpandedSection ?: return@LaunchedEffect
        delay(40L)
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
        val (crash, err, dbg) = withContext(Dispatchers.IO) {
            Triple(
                DebugLogExporter.hasSavedCrashLog(context),
                DebugLogExporter.hasSavedErrorLog(context),
                DebugLogExporter.hasSavedDebugLog(context)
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
    val summaries = remember(launcherState, appsByKey, enabledPermissionsCount) {
        buildLauncherSettingsSummaries(
            launcherState = launcherState,
            appsByKey = appsByKey,
            enabledPermissionsCount = enabledPermissionsCount
        )
    }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        LauncherSettingsHeaderBar(
            isSearching = isSearching,
            allExpanded = allExpanded,
            onToggleExpandAll = {
                expandedSections = if (allExpanded) {
                    emptySet()
                } else {
                    LauncherSettingsSection.entries.toSet()
                }
            },
            onDismiss = onDismiss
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
                    delay(50L)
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
                .weight(1f, fill = false),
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
            onDismiss = onDismiss,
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

        HorizontalDivider(color = palette.divider)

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

        if (showResetAllSettingsConfirm) {
            val currentSettings = stateHolder.state.settings
            val hasWeatherKeys = currentSettings.weatherApiKey.isNotBlank() ||
                currentSettings.openWeatherApiKey.isNotBlank()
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
    onToggleExpandAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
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
                    .clip(rememberLauncherIconShape())
                    .background(palette.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = null,
                    tint = palette.onPrimaryContainer,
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

        if (!isSearching) {
            TextButton(
                onClick = onToggleExpandAll,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (allExpanded) "Collapse all" else "Expand all",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary
                )
            }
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
        val settingsSearchShape = RoundedCornerShape(LocalLauncherCornerRadiusDp.current.coerceIn(0, 21).dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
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
                        style = MaterialTheme.typography.bodySmall,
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
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.primaryContainer.copy(alpha = 0.85f))
                            .border(0.75.dp, palette.primary.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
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

        if (isSectionVisible(LauncherSettingsSection.FLOATING_SEARCH)) {
            val fsSettings = stateHolder.state.settings
            val fsBaseSummary = if (!fsSettings.floatingSearchEnabled) {
                "Off"
            } else {
                val scopeText = when (fsSettings.floatingSearchPageScope) {
                    FloatingSearchPageScope.ALL_PAGES -> "All pages"
                    FloatingSearchPageScope.PRIMARY_PAGE -> "Main page"
                    FloatingSearchPageScope.SELECTED_PAGES -> "${fsSettings.floatingSearchPageIds.size} selected page${if (fsSettings.floatingSearchPageIds.size == 1) "" else "s"}"
                }
                "On • $scopeText • Tap ${fsSettings.floatingSearchTapAction.shortLabel}"
            }
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.FLOATING_SEARCH] = coords.positionInParent().y.roundToInt()
                }
            ) {
                FloatingSearchSettingsSection(
                    stateHolder = stateHolder,
                    uiCallbacks = uiCallbacks,
                    hasLockAccessibility = hasLockAccessibility,
                    summary = effectiveSummary(LauncherSettingsSection.FLOATING_SEARCH, fsBaseSummary),
                    expanded = isSectionExpanded(LauncherSettingsSection.FLOATING_SEARCH),
                    onToggle = { onToggleSection(LauncherSettingsSection.FLOATING_SEARCH) },
                    onDismiss = onDismiss
                )
            }
        }

        if (isSectionVisible(LauncherSettingsSection.APP_DRAWER)) {
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.APP_DRAWER] = coords.positionInParent().y.roundToInt()
                }
            ) {
                AppDrawerSettingsSection(
                    stateHolder = stateHolder,
                    uiCallbacks = uiCallbacks,
                    summary = effectiveSummary(LauncherSettingsSection.APP_DRAWER, summaries.appDrawer),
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

        if (isSectionVisible(LauncherSettingsSection.SMART_HUB)) {
            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsetsY[LauncherSettingsSection.SMART_HUB] = coords.positionInParent().y.roundToInt()
                }
            ) {
                SmartHubSettingsSection(
                    stateHolder = stateHolder,
                    uiCallbacks = uiCallbacks,
                    hasLockAccessibility = hasLockAccessibility,
                    summary = effectiveSummary(LauncherSettingsSection.SMART_HUB, summaries.smartHub),
                    expanded = isSectionExpanded(LauncherSettingsSection.SMART_HUB),
                    onToggle = { onToggleSection(LauncherSettingsSection.SMART_HUB) },
                    onDismiss = onDismiss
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
                text = "Resets all launcher settings (theme, icons, grid, drawer, folders, Smart Hub, and gestures) to defaults. Your Home pages, folders, widgets, shortcuts, contacts, and notification rules will be kept.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            if (hasWeatherKeys) {
                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Keep saved Weather API keys",
                    subtitle = "Preserve your Google Weather / OpenWeatherMap API keys",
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
