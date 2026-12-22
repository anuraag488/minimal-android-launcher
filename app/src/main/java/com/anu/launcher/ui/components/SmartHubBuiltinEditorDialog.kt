package com.anu.launcher.ui.components

import com.anu.launcher.model.NotificationMediaDisplayMode

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.BuiltinWidgetConfig
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartHubBuiltinWidget
import com.anu.launcher.ui.theme.LocalLauncherPalette

/**
 * Unified editor dialog for built-in widgets—used both for Smart Hub [SmartHubBuiltinWidget]
 * sections and standalone Home Screen [com.anu.launcher.model.HomeItem.BuiltinWidget] cards.
 */
@Composable
fun SmartHubBuiltinEditorDialog(
    widget: SmartHubBuiltinWidget,
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    onDismiss: () -> Unit,
    onSave: (SmartHubBuiltinWidget) -> Unit,
    standaloneMode: Boolean = false,
    standaloneShowHeaderOverride: Boolean? = null,
    standaloneHideBackgroundOverride: Boolean? = null,
    onSaveStandalone: ((
        title: String,
        showHeaderOverride: Boolean?,
        hideBackgroundOverride: Boolean?,
        config: BuiltinWidgetConfig
    ) -> Unit)? = null,
    onConfigureWeatherClick: () -> Unit = {},
    onOpenNotificationHistory: () -> Unit = {},
    onOpenNotificationRules: () -> Unit = {},
    onOpenAllNotificationSettings: (() -> Unit)? = null,
    onOpenAllDrawerSettings: () -> Unit = {}
) {
    val palette = LocalLauncherPalette.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val spec = SmartHubBuiltinRegistry[widget.type]

    var activeTab by remember(widget.id) { mutableStateOf(WidgetConfigEditorTab.THIS_WIDGET) }
    var title by remember(widget.id) { mutableStateOf(widget.title) }
    var enabled by remember(widget.id) { mutableStateOf(widget.enabled) }
    var showHeader by remember(widget.id) { mutableStateOf(widget.showHeader) }
    var pinnedAtTop by remember(widget.id) { mutableStateOf(widget.pinnedAtTop) }
    var autoCollapse by remember(widget.id) { mutableStateOf(widget.autoCollapse && widget.showHeader) }

    // Standalone-only tri-state header & background overrides
    var standaloneShowHeaderOv by remember(widget.id) { mutableStateOf(standaloneShowHeaderOverride) }
    var standaloneHideBgOv by remember(widget.id) { mutableStateOf(standaloneHideBackgroundOverride) }

    // WeatherCalendar config state
    val initWc = widget.config as? BuiltinWidgetConfig.WeatherCalendar ?: BuiltinWidgetConfig.WeatherCalendar()
    var showWeatherOv by remember(widget.id) { mutableStateOf(initWc.showWeatherOverride) }
    var showCalendarOv by remember(widget.id) { mutableStateOf(initWc.showCalendarOverride) }

    // MediaPlayer config state
    val initMedia = widget.config as? BuiltinWidgetConfig.MediaPlayer ?: BuiltinWidgetConfig.MediaPlayer()
    var mediaShowWhenIdle by remember(widget.id) { mutableStateOf(initMedia.showWhenIdle) }

    // Notifications config state
    val initNotif = widget.config as? BuiltinWidgetConfig.Notifications ?: BuiltinWidgetConfig.Notifications()
    var groupNotifOv by remember(widget.id) { mutableStateOf(initNotif.groupNotificationsOverride) }
    var mediaDisplayMode by remember(widget.id) { mutableStateOf(initNotif.mediaDisplayMode) }
    var useCustomMaxVisible by remember(widget.id) { mutableStateOf(initNotif.maxVisibleCountOverride != null) }
    var customMaxVisible by remember(widget.id) {
        mutableIntStateOf(initNotif.maxVisibleCountOverride ?: settings.notificationMaxVisibleCount)
    }
    var useCustomAppFilters by remember(widget.id) {
        mutableStateOf(initNotif.includePackagesOverride != null || initNotif.excludePackagesOverride != null)
    }
    var customIncludePkgs by remember(widget.id) {
        mutableStateOf(initNotif.includePackagesOverride ?: settings.notificationIncludePackages)
    }
    var customExcludePkgs by remember(widget.id) {
        mutableStateOf(initNotif.excludePackagesOverride ?: settings.notificationExcludePackages)
    }
    var showPreviewStudio by remember(widget.id) { mutableStateOf(false) }

    // AppDrawer config state
    val initDrawer = widget.config as? BuiltinWidgetConfig.AppDrawer ?: BuiltinWidgetConfig.AppDrawer()
    var useCustomDrawerHeight by remember(widget.id) { mutableStateOf(initDrawer.heightDpOverride != null) }
    var customDrawerHeightDp by remember(widget.id) {
        mutableIntStateOf(initDrawer.heightDpOverride ?: settings.smartHubAppDrawerHeightDp)
    }
    var layoutStyleOv by remember(widget.id) { mutableStateOf(initDrawer.layoutStyleOverride) }
    var columnsOv by remember(widget.id) { mutableStateOf(initDrawer.columnsOverride) }
    var searchPosOv by remember(widget.id) { mutableStateOf(initDrawer.searchBarPositionOverride) }
    var showBottomBarOv by remember(widget.id) { mutableStateOf(initDrawer.showBottomBarOverride) }
    var showSectionsOv by remember(widget.id) { mutableStateOf(initDrawer.showSectionsOverride) }
    var useCustomHiddenSections by remember(widget.id) { mutableStateOf(initDrawer.hiddenSectionsOverride != null) }
    var customHiddenSections by remember(widget.id) {
        mutableStateOf(initDrawer.hiddenSectionsOverride ?: settings.hiddenDrawerSections)
    }
    var hideHomeAppsOv by remember(widget.id) { mutableStateOf(initDrawer.hideHomeAppsOverride) }
    var azRailOv by remember(widget.id) { mutableStateOf(initDrawer.azRailPositionOverride) }

    val uniqueApps = remember(allApps) {
        allApps.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
    val enabledRulesCount = launcherState.notificationRules.count { it.enabled }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            painter = painterResource(spec.iconRes),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (standaloneMode) "Customize ${spec.displayName}" else "Edit ${spec.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (activeTab == WidgetConfigEditorTab.SHARED_SETTINGS) {
                                "Shared defaults across Smart Hub & standalone widgets"
                            } else {
                                "Customize this built-in widget instance"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            if (activeTab == WidgetConfigEditorTab.SHARED_SETTINGS) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (widget.type) {
                        BuiltinWidgetType.WEATHER_CALENDAR -> {
                            SharedWeatherCalendarDefaultControls(
                                settings = settings,
                                stateHolder = stateHolder,
                                onConfigureWeatherClick = {
                                    onDismiss()
                                    onConfigureWeatherClick()
                                }
                            )
                        }

                        BuiltinWidgetType.NOTIFICATIONS -> {
                            Text(
                                text = "Applies across Smart Hub and all Notifications widgets (saves immediately)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary
                            )
                            SettingToggleRow(
                                title = "Hide ongoing & non-clearable notifications",
                                subtitle = "Hide persistent & foreground items (media stays visible)",
                                checked = settings.hideOngoingNotifications,
                                onCheckedChange = { stateHolder.updateSettings { copy(hideOngoingNotifications = it) } }
                            )
                            HorizontalDivider(color = palette.divider)
                            SharedNotificationSwipeSnoozeAndHistoryControls(
                                settings = settings,
                                stateHolder = stateHolder,
                                onOpenPreviewStudio = { showPreviewStudio = true },
                                onOpenNotificationHistory = {
                                    onDismiss()
                                    onOpenNotificationHistory()
                                }
                            )
                            ActionMenuRow(
                                iconRes = R.drawable.ic_rule,
                                label = if (enabledRulesCount > 0) {
                                    "Notification rules ($enabledRulesCount active)"
                                } else {
                                    "Notification rules"
                                },
                                tint = palette.primary
                            ) {
                                onDismiss()
                                onOpenNotificationRules()
                            }
                            if (onOpenAllNotificationSettings != null) {
                                ActionMenuRow(
                                    iconRes = R.drawable.ic_settings,
                                    label = "All Notifications & Weather settings",
                                    tint = palette.primary
                                ) {
                                    onDismiss()
                                    onOpenAllNotificationSettings()
                                }
                            }
                        }

                        BuiltinWidgetType.APP_DRAWER -> {
                            SharedAppDrawerDefaultControls(
                                settings = settings,
                                stateHolder = stateHolder,
                                showSmartHubHeightSlider = true
                            )
                            HorizontalDivider(color = palette.divider)
                            ActionMenuRow(
                                iconRes = R.drawable.ic_settings,
                                label = "All App Drawer settings",
                                tint = palette.primary
                            ) {
                                onDismiss()
                                onOpenAllDrawerSettings()
                            }
                        }

                        BuiltinWidgetType.MEDIA_PLAYER -> {
                            Text(
                                text = "Media Player uses your active Notification Access session to display live playback controls and automatically hides when nothing is playing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            if (onOpenAllNotificationSettings != null) {
                                ActionMenuRow(
                                    iconRes = R.drawable.ic_notifications,
                                    label = "Notifications & Media settings",
                                    tint = palette.primary
                                ) {
                                    onDismiss()
                                    onOpenAllNotificationSettings()
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!standaloneMode || widget.type == BuiltinWidgetType.NOTIFICATIONS) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Widget title") },
                            placeholder = { Text(spec.displayName) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (!standaloneMode) {
                        SettingToggleRow(
                            title = "Pin at top",
                            subtitle = "Keep this widget fixed at the top of Smart Hub while scrolling other sections",
                            checked = pinnedAtTop,
                            onCheckedChange = { pinnedAtTop = it }
                        )

                        if (spec.supportsHeaderToggle) {
                            SettingToggleRow(
                                title = "Show header bar",
                                subtitle = "Display the collapsible header bar above this widget",
                                checked = showHeader,
                                onCheckedChange = {
                                    showHeader = it
                                    if (!it) autoCollapse = false
                                }
                            )
                        }

                        if (spec.supportsAutoCollapse) {
                            SettingToggleRow(
                                title = "Auto-collapse widget",
                                subtitle = "Start collapsed and fold back automatically on Back press or returning Home",
                                checked = autoCollapse && showHeader,
                                onCheckedChange = {
                                    autoCollapse = it
                                    if (it) showHeader = true
                                }
                            )
                        }

                        HorizontalDivider(color = palette.divider)
                    }

                    when (widget.type) {
                        BuiltinWidgetType.WEATHER_CALENDAR -> {
                            StandaloneTriStateRow(
                                title = "Weather pane",
                                globalLabel = if (settings.showWeatherInSmartHub) "Global (Show)" else "Global (Hide)",
                                value = showWeatherOv,
                                onChange = { showWeatherOv = it }
                            )
                            StandaloneTriStateRow(
                                title = "Calendar pane",
                                globalLabel = if (settings.showCalendarInSmartHub) "Global (Show)" else "Global (Hide)",
                                value = showCalendarOv,
                                onChange = { showCalendarOv = it }
                            )
                        }

                        BuiltinWidgetType.NOTIFICATIONS -> {
                            if (standaloneMode) {
                                StandaloneTriStateRow(
                                    title = "Header bar",
                                    globalLabel = if (settings.showNotificationsHeader) "Global (Show)" else "Global (Hide)",
                                    value = standaloneShowHeaderOv,
                                    onChange = { standaloneShowHeaderOv = it }
                                )
                                StandaloneTriStateRow(
                                    title = "Card background",
                                    globalLabel = if (settings.hideSmartHubBackground) "Global (Hidden)" else "Global (Shown)",
                                    trueLabel = "Hide",
                                    falseLabel = "Show",
                                    value = standaloneHideBgOv,
                                    onChange = { standaloneHideBgOv = it }
                                )
                            }
                            StandaloneChoiceRow(
                                title = "Media playback cards",
                                selected = mediaDisplayMode,
                                options = listOf(
                                    NotificationMediaDisplayMode.AUTO to "Auto",
                                    NotificationMediaDisplayMode.ALWAYS_SHOW to "Show",
                                    NotificationMediaDisplayMode.ALWAYS_HIDE to "Hide"
                                ),
                                onSelect = { mediaDisplayMode = it }
                            )
                            Text(
                                text = "Auto hides media cards here whenever a Media Player widget is active on the same hub or page.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                            SharedNotificationInstanceOverridesForm(
                                instanceKey = widget.id,
                                globalGroupByApp = settings.groupNotificationsByApp,
                                globalMaxVisibleCount = settings.notificationMaxVisibleCount,
                                groupOverride = groupNotifOv,
                                onGroupOverrideChange = { groupNotifOv = it },
                                useCustomMaxVisible = useCustomMaxVisible,
                                onUseCustomMaxVisibleChange = { useCustomMaxVisible = it },
                                customMaxVisible = customMaxVisible,
                                onCustomMaxVisibleChange = { customMaxVisible = it },
                                useCustomAppFilters = useCustomAppFilters,
                                onUseCustomAppFiltersChange = { useCustomAppFilters = it },
                                customIncludePackages = customIncludePkgs,
                                customExcludePackages = customExcludePkgs,
                                onUpdateAppFilters = { inc, exc ->
                                    customIncludePkgs = inc
                                    customExcludePkgs = exc
                                },
                                uniqueApps = uniqueApps,
                                iconShape = settings.iconShape,
                                showDividers = standaloneMode
                            )
                        }

                        BuiltinWidgetType.APP_DRAWER -> {
                            if (!standaloneMode) {
                                SettingToggleRow(
                                    title = "Custom drawer height",
                                    subtitle = if (useCustomDrawerHeight) {
                                        "Using ${customDrawerHeightDp}dp for this widget"
                                    } else {
                                        "Following global Smart Hub App Drawer height (${settings.smartHubAppDrawerHeightDp}dp)"
                                    },
                                    checked = useCustomDrawerHeight,
                                    onCheckedChange = { useCustomDrawerHeight = it }
                                )
                                if (useCustomDrawerHeight) {
                                    SettingSliderRow(
                                        title = "App Drawer height",
                                        subtitle = "Height of this embedded App Drawer section",
                                        value = customDrawerHeightDp,
                                        min = NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
                                        max = NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP,
                                        step = NotificationWidgetConfig.SMART_HUB_DRAWER_HEIGHT_STEP_DP,
                                        valueSuffix = "dp",
                                        onValueChange = { customDrawerHeightDp = it }
                                    )
                                }
                                HorizontalDivider(color = palette.divider)
                            }

                            StandaloneChoiceRow(
                                title = "Layout style",
                                selected = layoutStyleOv,
                                options = listOf(
                                    null to "Global (${settings.drawerLayoutStyle.label})",
                                    DrawerLayoutStyle.ICON_GRID to DrawerLayoutStyle.ICON_GRID.label,
                                    DrawerLayoutStyle.COMPACT_CHIPS to DrawerLayoutStyle.COMPACT_CHIPS.label
                                ),
                                onSelect = { layoutStyleOv = it }
                            )

                            StandaloneChoiceRow(
                                title = "Grid columns",
                                selected = columnsOv,
                                options = listOf(null to "Global (${settings.drawerColumns})") +
                                    (HomeGridConfig.MIN_DRAWER_COLUMNS..HomeGridConfig.MAX_DRAWER_COLUMNS).map { it to "$it" },
                                onSelect = { columnsOv = it }
                            )

                            StandaloneTriStateRow(
                                title = "Show control bar",
                                globalLabel = if (settings.showDrawerBottomBar) "Global (Show)" else "Global (Hide)",
                                value = showBottomBarOv,
                                onChange = { showBottomBarOv = it }
                            )

                            if (showBottomBarOv ?: settings.showDrawerBottomBar) {
                                StandaloneChoiceRow(
                                    title = "Search & bar position",
                                    selected = searchPosOv,
                                    options = listOf(
                                        null to "Global (${settings.drawerSearchBarPosition.label})",
                                        DrawerSearchBarPosition.TOP to DrawerSearchBarPosition.TOP.label,
                                        DrawerSearchBarPosition.BOTTOM to DrawerSearchBarPosition.BOTTOM.label
                                    ),
                                    onSelect = { searchPosOv = it }
                                )
                            }

                            StandaloneChoiceRow(
                                title = "A–Z fast-scroll rail / pad",
                                selected = azRailOv,
                                options = listOf(null to "Global (${settings.drawerAzRailPosition.label})") +
                                    DrawerAzRailPosition.entries.map { it to it.label },
                                onSelect = { azRailOv = it }
                            )

                            StandaloneTriStateRow(
                                title = "Show section headers",
                                globalLabel = if (settings.showDrawerSections) "Global (Show)" else "Global (Hide)",
                                value = showSectionsOv,
                                onChange = { showSectionsOv = it }
                            )

                            StandaloneTriStateRow(
                                title = "Hide Home screen apps",
                                globalLabel = if (settings.hideHomeAppsInDrawer) "Global (Hide)" else "Global (Show all)",
                                trueLabel = "Hide",
                                falseLabel = "Show all",
                                value = hideHomeAppsOv,
                                onChange = { hideHomeAppsOv = it }
                            )

                            HorizontalDivider(color = palette.divider)
                            SettingToggleRow(
                                title = "Custom visible sections",
                                subtitle = if (useCustomHiddenSections) {
                                    val visibleCount = DrawerSectionOption.DEFAULT_ORDER.size - customHiddenSections.size
                                    "$visibleCount of ${DrawerSectionOption.DEFAULT_ORDER.size} sections shown in this widget"
                                } else {
                                    "Following global App Drawer section visibility"
                                },
                                checked = useCustomHiddenSections,
                                onCheckedChange = { useCustomHiddenSections = it }
                            )

                            if (useCustomHiddenSections) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DrawerSectionOption.DEFAULT_ORDER.forEach { sec ->
                                        val isVisible = sec !in customHiddenSections
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isVisible) palette.primaryContainer else palette.cardSurfaceElevated)
                                                .border(
                                                    width = if (isVisible) 1.25.dp else 0.75.dp,
                                                    color = if (isVisible) palette.primary else palette.borderSubtle,
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable {
                                                    customHiddenSections = if (isVisible) {
                                                        customHiddenSections + sec
                                                    } else {
                                                        customHiddenSections - sec
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = sec.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isVisible) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isVisible) palette.onPrimaryContainer else palette.textMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        BuiltinWidgetType.MEDIA_PLAYER -> {
                            if (standaloneMode) {
                                StandaloneTriStateRow(
                                    title = "Header bar",
                                    globalLabel = "Default (Hidden)",
                                    value = standaloneShowHeaderOv,
                                    onChange = { standaloneShowHeaderOv = it }
                                )
                                StandaloneTriStateRow(
                                    title = "Card background",
                                    globalLabel = if (settings.hideSmartHubBackground) "Global (Hidden)" else "Global (Shown)",
                                    trueLabel = "Hide",
                                    falseLabel = "Show",
                                    value = standaloneHideBgOv,
                                    onChange = { standaloneHideBgOv = it }
                                )
                            }
                            SettingToggleRow(
                                title = "Show placeholder when idle",
                                subtitle = "Keep a compact card visible when nothing is playing (off = dynamically hides to 0dp)",
                                checked = mediaShowWhenIdle,
                                onCheckedChange = { mediaShowWhenIdle = it }
                            )
                        }
                    }

                    if (!standaloneMode) {
                        HorizontalDivider(color = palette.divider)

                        SettingToggleRow(
                            title = "Enabled",
                            subtitle = "Show this built-in widget in Smart Hub (when not overridden per hub)",
                            checked = enabled,
                            onCheckedChange = { enabled = it }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeTab == WidgetConfigEditorTab.THIS_WIDGET) {
                    TextButton(
                        onClick = {
                            title = spec.displayName
                            showHeader = spec.supportsHeaderToggle
                            pinnedAtTop = false
                            autoCollapse = false
                            standaloneShowHeaderOv = null
                            standaloneHideBgOv = null
                            showWeatherOv = null
                            showCalendarOv = null
                            groupNotifOv = null
                            useCustomMaxVisible = false
                            customMaxVisible = settings.notificationMaxVisibleCount
                            useCustomAppFilters = false
                            customIncludePkgs = settings.notificationIncludePackages
                            customExcludePkgs = settings.notificationExcludePackages
                            useCustomDrawerHeight = false
                            customDrawerHeightDp = settings.smartHubAppDrawerHeightDp
                            layoutStyleOv = null
                            columnsOv = null
                            searchPosOv = null
                            showBottomBarOv = null
                            showSectionsOv = null
                            useCustomHiddenSections = false
                            customHiddenSections = settings.hiddenDrawerSections
                            hideHomeAppsOv = null
                            azRailOv = null
                            mediaDisplayMode = NotificationMediaDisplayMode.AUTO
                            mediaShowWhenIdle = false
                        }
                    ) {
                        Text(
                            if (standaloneMode) "Reset to global" else "Reset overrides",
                            color = palette.textSecondary
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            val cleanTitle = title.trim().ifEmpty { spec.displayName }
                            val nextConfig: BuiltinWidgetConfig = when (widget.type) {
                                BuiltinWidgetType.WEATHER_CALENDAR -> BuiltinWidgetConfig.WeatherCalendar(
                                    showWeatherOverride = showWeatherOv,
                                    showCalendarOverride = showCalendarOv
                                )
                                BuiltinWidgetType.NOTIFICATIONS -> BuiltinWidgetConfig.Notifications(
                                    showHeaderOverride = null,
                                    groupNotificationsOverride = groupNotifOv,
                                    maxVisibleCountOverride = if (useCustomMaxVisible) customMaxVisible else null,
                                    includePackagesOverride = if (useCustomAppFilters) customIncludePkgs else null,
                                    excludePackagesOverride = if (useCustomAppFilters) customExcludePkgs else null,
                                    mediaDisplayMode = mediaDisplayMode
                                )
                                BuiltinWidgetType.APP_DRAWER -> BuiltinWidgetConfig.AppDrawer(
                                    heightDpOverride = if (!standaloneMode && useCustomDrawerHeight) customDrawerHeightDp else null,
                                    layoutStyleOverride = layoutStyleOv,
                                    columnsOverride = columnsOv,
                                    searchBarPositionOverride = searchPosOv,
                                    showBottomBarOverride = showBottomBarOv,
                                    showSectionsOverride = showSectionsOv,
                                    hiddenSectionsOverride = if (useCustomHiddenSections) customHiddenSections else null,
                                    hideHomeAppsOverride = hideHomeAppsOv,
                                    azRailPositionOverride = azRailOv
                                )
                                BuiltinWidgetType.MEDIA_PLAYER -> BuiltinWidgetConfig.MediaPlayer(
                                    showWhenIdle = mediaShowWhenIdle
                                )
                            }
                            if (standaloneMode && onSaveStandalone != null) {
                                onSaveStandalone(
                                    cleanTitle,
                                    standaloneShowHeaderOv,
                                    standaloneHideBgOv,
                                    nextConfig
                                )
                            } else {
                                onSave(
                                    widget.copy(
                                        title = cleanTitle,
                                        enabled = enabled,
                                        showHeader = if (spec.supportsHeaderToggle) showHeader else false,
                                        pinnedAtTop = pinnedAtTop,
                                        autoCollapse = spec.supportsAutoCollapse && autoCollapse && showHeader,
                                        config = nextConfig
                                    )
                                )
                            }
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.save),
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            WidgetConfigEditorBottomBar(
                selectedTab = activeTab,
                onSelectTab = { activeTab = it }
            )
        }
    }

    if (showPreviewStudio) {
        NotificationAppearancePreviewStudioDialog(
            stateHolder = stateHolder,
            onDismiss = { showPreviewStudio = false }
        )
    }
}
