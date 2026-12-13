package com.anu.launcher.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import com.anu.launcher.R
import com.anu.launcher.data.DebugLogExporter
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WallpaperColorSource
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType

enum class LauncherSettingsSection(val title: String) {
    THEME("Theme & System Bars"),
    GRID("Home Grid & Layout"),
    APP_DRAWER("App Drawer"),
    FOLDERS("Folders"),
    GESTURES("Gestures"),
    SPACING("Page Margins & Padding"),
    ICONS("Icons & Appearance"),
    MOST_USED("Most Used"),
    NOTIFICATIONS("Smart Hub & Notifications"),
    SYSTEM("Permissions, Backup & System")
}

class LauncherSettingsUiCallbacks(
    val onOpenReorderPinnedItems: () -> Unit,
    val onOpenNotificationHistory: () -> Unit,
    val onOpenNotificationRules: () -> Unit,
    val onOpenNotificationCardContainers: () -> Unit,
    val onOpenNotificationsContainerSettings: () -> Unit = {},
    val onOpenWeatherCalendarContainerSettings: () -> Unit = {},
    val onConfigureWeatherClick: () -> Unit,
    val onOpenNotificationAccessSettings: () -> Unit,
    val onOpenAccessibilitySettings: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onBackupLayout: () -> Unit,
    val onRestoreLayout: () -> Unit,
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
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Theme mode", "dark amoled light system wallpaper transparent glass"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Frosted glass tone & blur", "backdrop blur radius transparent frosted"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Wallpaper theme variant & color source", "material you direct dynamic colors"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Accent color", "sky emerald amber rose violet cyan mono"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Surface opacity / frost", "transparency card alpha"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Widget borders", "outline frame border"),
    SettingsSearchEntry(LauncherSettingsSection.THEME, "Transparent status & navigation bar", "system bars black"),

    SettingsSearchEntry(LauncherSettingsSection.GRID, "Home columns & rows", "grid size layout density"),
    SettingsSearchEntry(LauncherSettingsSection.GRID, "Lock layout editing", "prevent move resize edit lock"),
    SettingsSearchEntry(LauncherSettingsSection.GRID, "Sub-grid positioning (0.5 cell)", "half cell precision"),
    SettingsSearchEntry(LauncherSettingsSection.GRID, "Show page indicator", "dots multi page"),
    SettingsSearchEntry(LauncherSettingsSection.GRID, "Auto-remove empty pages", "delete blank page"),
    SettingsSearchEntry(LauncherSettingsSection.GRID, "Vertical scroll per page", "scrollable home page extra rows"),

    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "App Drawer layout, compact chip size & columns", "compact chips icon grid pill size scale columns auto"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Drawer columns & height", "sheet height thumb reach"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Scroll to expand drawer height", "full screen expand"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Drawer scroll behavior", "continuous snap row paged page scrolling"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Drawer search bar position", "top bottom search"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "A–Z fast-scroll rail & pad", "alphabet index pad width dim background"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Controls & Go-to-Top button position", "left center right scroll top"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Reset sort to Smart on Back", "sort name installed updated"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Hide Home screen apps", "duplicate home drawer"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Drawer sections & section order", "headers dividers pinned folders reorder"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Reorder pinned items", "pin order"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Smart folders in Drawer", "most used notifications folder"),
    SettingsSearchEntry(LauncherSettingsSection.APP_DRAWER, "Recently used items & style", "recently used recent searches pad chips grid radius clear"),

    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Folder grid columns & rows", "auto folder size"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Default folder sort order", "name usage custom user defined"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Show sections in folders", "headers widgets folders apps shortcuts contacts"),
    SettingsSearchEntry(LauncherSettingsSection.FOLDERS, "Hide folder items in App Drawer", "hide drawer folder highlights"),

    SettingsSearchEntry(LauncherSettingsSection.GESTURES, "Double-tap empty area", "lock screen gesture"),
    SettingsSearchEntry(LauncherSettingsSection.GESTURES, "Swipe up & swipe down on Home", "open drawer search settings lock"),
    SettingsSearchEntry(LauncherSettingsSection.GESTURES, "Swipe down to close App Drawer", "pull down dismiss"),
    SettingsSearchEntry(LauncherSettingsSection.GESTURES, "Reset gestures", "default gestures"),

    SettingsSearchEntry(LauncherSettingsSection.SPACING, "Home side & vertical margins", "edge padding spacing"),
    SettingsSearchEntry(LauncherSettingsSection.SPACING, "Icon tile padding", "icon gap spacing"),
    SettingsSearchEntry(LauncherSettingsSection.SPACING, "Widget padding", "0dp edge to edge"),

    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Icon size & label size", "font size sp scale"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Icon label background", "pill backdrop text shadow"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Icon shape", "circle squircle rounded square teardrop system"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Normalize & reshape legacy icons", "uniform adaptive plate"),
    SettingsSearchEntry(LauncherSettingsSection.ICONS, "Badges & pills (size, order, corner, shortcut owner)", "pin count link shortcut owner badge pill size scale order corner hide show"),

    SettingsSearchEntry(LauncherSettingsSection.MOST_USED, "Include in Most Used", "apps shortcuts contacts"),
    SettingsSearchEntry(LauncherSettingsSection.MOST_USED, "Most Used drawer & folder limits", "max items limit drawer rows folder count auto"),
    SettingsSearchEntry(LauncherSettingsSection.MOST_USED, "Reset most-used history", "clear usage stats"),

    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notifications container settings (include/exclude apps, pin)", "smart hub notifications include exclude filter apps pin swipe snooze"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Auto-collapse containers on Back press", "smart hub back button collapse fold"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Show & pin Weather & Calendar card", "fixed top header"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification count badges", "unread dots app icon"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification dialog on app tap", "preview alerts"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Hide ongoing notifications", "persistent foreground media"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Dynamic height & push content below", "auto size max height"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Swipe left/right & snooze duration", "dismiss snooze queue"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Dismiss ×, snooze & action button size", "close snooze action reply media call button left right hidden scale size"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification live preview & studio", "preview studio sample live pin card look"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification radius, background, text & image sizes, spacing & padding", "corner scale individual header title body app icon avatar big picture chat photo thumbnail preview gap transparent hide widget background 0dp"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Max visible notifications & header bar", "view all auto collapse empty"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Group notifications by app", "bundled app group expand"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Notification history & rules", "otp auto tap dismiss log"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Smart Hub sections, containers & 3rd-party widgets", "smart hub reorder sections weather calendar notifications third party widgets auto collapse pinned most used recently used folders folder contents horizontal strip chips manual split include item types apps shortcuts contacts"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Floating Search button in widget", "bottom left center right az pad"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Weather (Google Weather API)", "temperature feels like rain forecast location"),
    SettingsSearchEntry(LauncherSettingsSection.NOTIFICATIONS, "Upcoming calendar events", "schedule agenda count"),

    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Permissions (Notification, Accessibility, Contacts)", "access grant"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Backup & restore layout", "export import json"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Export debug & error logs", "crash log clear"),
    SettingsSearchEntry(LauncherSettingsSection.SYSTEM, "Default Home app & restart launcher", "system home")
)

private fun matchSettingsSearch(query: String): List<SettingsSearchEntry> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    val tokens = q.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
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

@Composable
fun LauncherSettingsDialog(
    stateHolder: LauncherStateHolder,
    initialExpandedSection: LauncherSettingsSection? = null,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasContactsPermission: Boolean,
    uiCallbacks: LauncherSettingsUiCallbacks,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val scope = rememberCoroutineScope()
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val notificationRuleCount = launcherState.notificationRules.count { it.enabled }

    var searchQuery by remember { mutableStateOf("") }
    var expandedSections by remember(initialExpandedSection) {
        mutableStateOf(
            if (initialExpandedSection != null) setOf(initialExpandedSection) else emptySet()
        )
    }
    val allExpanded = expandedSections.size == LauncherSettingsSection.entries.size
    val settingsScrollState = rememberScrollState()
    val sectionOffsetsY = remember { HashMap<LauncherSettingsSection, Int>() }

    val isSearching = searchQuery.isNotBlank()
    val searchMatches = remember(searchQuery) { matchSettingsSearch(searchQuery) }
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

    fun toggleSection(id: LauncherSettingsSection) {
        expandedSections = if (id in expandedSections) {
            expandedSections - id
        } else {
            expandedSections + id
        }
    }

    fun jumpToSection(target: LauncherSettingsSection) {
        searchQuery = ""
        expandedSections = expandedSections + target
        scope.launch {
            delay(50L)
            val y = sectionOffsetsY[target]
            if (y != null) {
                settingsScrollState.animateScrollTo(y.coerceAtLeast(0))
            }
        }
    }

    fun isSectionVisible(id: LauncherSettingsSection): Boolean =
        !isSearching || id in matchingSections

    fun isSectionExpanded(id: LauncherSettingsSection): Boolean =
        if (isSearching) id in matchingSections else id in expandedSections

    fun effectiveSummary(id: LauncherSettingsSection, baseSummary: String): String {
        if (!isSearching) return baseSummary
        val labels = matchLabelsBySection[id].orEmpty()
        return if (labels.isEmpty()) baseSummary else "Matches: ${labels.take(3).joinToString(" • ")}"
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
        if (settings.drawerLayoutStyle == DrawerLayoutStyle.COMPACT_CHIPS) {
            val colsPart = if (settings.drawerCompactChipColumns > CompactChipConfig.AUTO_COLUMNS) {
                " • ${settings.drawerCompactChipColumns} cols"
            } else {
                " • Auto"
            }
            append("Compact chips (${settings.compactChipSizePercent}%$colsPart)")
        } else {
            append("${settings.drawerColumns} cols")
            if (settings.compactChipSizePercent != CompactChipConfig.DEFAULT_SIZE_PERCENT) {
                append(" • Chips ${settings.compactChipSizePercent}%")
            }
        }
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
        val hasCustomBadges = settings.iconBadgeSizePercent != IconBadgeConfig.DEFAULT_SIZE_PERCENT ||
            IconBadgeType.sanitizeOrder(settings.iconBadgeOrder) != IconBadgeType.DEFAULT_ORDER ||
            settings.pinBadgeCorner != IconBadgeConfig.DEFAULT_PIN_CORNER ||
            settings.countBadgeCorner != IconBadgeConfig.DEFAULT_COUNT_CORNER ||
            settings.linkBadgeCorner != IconBadgeConfig.DEFAULT_LINK_CORNER ||
            settings.shortcutBadgeCorner != IconBadgeConfig.DEFAULT_SHORTCUT_CORNER ||
            !settings.showShortcutOwnerBadge
        if (hasCustomBadges) append(" • Custom pills")
    }

    val includedTypes = buildList {
        if (settings.mostUsedIncludeApps) add("Apps")
        if (settings.mostUsedIncludeShortcuts) add("Shortcuts")
        if (settings.mostUsedIncludeContacts) add("Contacts")
    }
    val mostUsedSummary = buildString {
        append(if (includedTypes.isEmpty()) "Nothing included" else includedTypes.joinToString(", "))
        val drawerLimitLabel = if (settings.mostUsedDrawerLimit <= MostUsedConfig.DRAWER_LIMIT_AUTO) {
            "Auto (${settings.drawerColumns * MostUsedConfig.DRAWER_MAX_ROWS})"
        } else {
            "${settings.mostUsedDrawerLimit}"
        }
        append(" • Drawer $drawerLimitLabel • Folder ${settings.mostUsedFolderLimit}")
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
        if (settings.hideNotificationCardBackground) {
            add("No bg")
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

            if (!isSearching) {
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

        // Sticky Settings Search bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(palette.cardSurfaceSubtle)
                    .border(
                        width = if (isSearching) 1.5.dp else 1.dp,
                        color = if (isSearching) palette.primary else palette.borderSubtle,
                        shape = RoundedCornerShape(21.dp)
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
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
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
                                .clickable { jumpToSection(match.section) }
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
            if (isSearching && matchingSections.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No settings match \"${searchQuery.trim()}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = { searchQuery = "" }) {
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
                        summary = effectiveSummary(LauncherSettingsSection.THEME, themeSummary),
                        expanded = isSectionExpanded(LauncherSettingsSection.THEME),
                        onToggle = { toggleSection(LauncherSettingsSection.THEME) }
                    )
                }
            }

            if (isSectionVisible(LauncherSettingsSection.GRID)) {
                Box(
                    modifier = Modifier.onGloballyPositioned { coords ->
                        sectionOffsetsY[LauncherSettingsSection.GRID] = coords.positionInParent().y.roundToInt()
                    }
                ) {
                    HomeGridSettingsSection(
                        stateHolder = stateHolder,
                        uiCallbacks = uiCallbacks,
                        summary = effectiveSummary(LauncherSettingsSection.GRID, gridSummary),
                        expanded = isSectionExpanded(LauncherSettingsSection.GRID),
                        onToggle = { toggleSection(LauncherSettingsSection.GRID) }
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
                        summary = effectiveSummary(LauncherSettingsSection.APP_DRAWER, appDrawerSummary),
                        expanded = isSectionExpanded(LauncherSettingsSection.APP_DRAWER),
                        onToggle = { toggleSection(LauncherSettingsSection.APP_DRAWER) },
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
                        summary = effectiveSummary(LauncherSettingsSection.FOLDERS, foldersSummary),
                        expanded = isSectionExpanded(LauncherSettingsSection.FOLDERS),
                        onToggle = { toggleSection(LauncherSettingsSection.FOLDERS) }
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
                        hasLockAccessibility = hasLockAccessibility,
                        summary = effectiveSummary(LauncherSettingsSection.GESTURES, gesturesSummary),
                        expanded = isSectionExpanded(LauncherSettingsSection.GESTURES),
                        onToggle = { toggleSection(LauncherSettingsSection.GESTURES) },
                        onDismiss = onDismiss
                    )
                }
            }

            if (isSectionVisible(LauncherSettingsSection.SPACING)) {
                Box(
                    modifier = Modifier.onGloballyPositioned { coords ->
                        sectionOffsetsY[LauncherSettingsSection.SPACING] = coords.positionInParent().y.roundToInt()
                    }
                ) {
                    SpacingSettingsSection(
                        stateHolder = stateHolder,
                        uiCallbacks = uiCallbacks,
                        summary = effectiveSummary(LauncherSettingsSection.SPACING, spacingSummary),
                        expanded = isSectionExpanded(LauncherSettingsSection.SPACING),
                        onToggle = { toggleSection(LauncherSettingsSection.SPACING) }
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
                        summary = effectiveSummary(LauncherSettingsSection.ICONS, iconsSummary),
                        expanded = isSectionExpanded(LauncherSettingsSection.ICONS),
                        onToggle = { toggleSection(LauncherSettingsSection.ICONS) }
                    )
                }
            }

            if (isSectionVisible(LauncherSettingsSection.MOST_USED)) {
                Box(
                    modifier = Modifier.onGloballyPositioned { coords ->
                        sectionOffsetsY[LauncherSettingsSection.MOST_USED] = coords.positionInParent().y.roundToInt()
                    }
                ) {
                    MostUsedSettingsSection(
                        stateHolder = stateHolder,
                        uiCallbacks = uiCallbacks,
                        summary = effectiveSummary(LauncherSettingsSection.MOST_USED, mostUsedSummary),
                        expanded = isSectionExpanded(LauncherSettingsSection.MOST_USED),
                        onToggle = { toggleSection(LauncherSettingsSection.MOST_USED) }
                    )
                }
            }

            if (isSectionVisible(LauncherSettingsSection.NOTIFICATIONS)) {
                Box(
                    modifier = Modifier.onGloballyPositioned { coords ->
                        sectionOffsetsY[LauncherSettingsSection.NOTIFICATIONS] = coords.positionInParent().y.roundToInt()
                    }
                ) {
                    NotificationsWeatherCalendarSettingsSection(
                        stateHolder = stateHolder,
                        uiCallbacks = uiCallbacks,
                        summary = effectiveSummary(LauncherSettingsSection.NOTIFICATIONS, notifSummary),
                        expanded = isSectionExpanded(LauncherSettingsSection.NOTIFICATIONS),
                        onToggle = { toggleSection(LauncherSettingsSection.NOTIFICATIONS) },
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
                        uiCallbacks = uiCallbacks,
                        hasNotificationAccess = hasNotificationAccess,
                        hasLockAccessibility = hasLockAccessibility,
                        hasContactsPermission = hasContactsPermission,
                        hasSavedCrashLog = hasSavedCrashLog,
                        hasSavedErrorLog = hasSavedErrorLog,
                        summary = effectiveSummary(LauncherSettingsSection.SYSTEM, systemSummary),
                        expanded = isSectionExpanded(LauncherSettingsSection.SYSTEM),
                        onToggle = { toggleSection(LauncherSettingsSection.SYSTEM) },
                        onDismiss = onDismiss,
                        onClearSavedLogs = {
                            hasSavedCrashLog = false
                            hasSavedErrorLog = false
                            uiCallbacks.onClearCrashLog()
                        }
                    )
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
