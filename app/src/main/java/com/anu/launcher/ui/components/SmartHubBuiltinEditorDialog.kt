package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartHubBuiltinWidget
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette

@Composable
fun SmartHubBuiltinEditorDialog(
    widget: SmartHubBuiltinWidget,
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    onDismiss: () -> Unit,
    onSave: (SmartHubBuiltinWidget) -> Unit,
    onConfigureWeatherClick: () -> Unit = {},
    onOpenNotificationHistory: () -> Unit = {},
    onOpenNotificationRules: () -> Unit = {},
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

    // WeatherCalendar config state
    val initWc = widget.config as? BuiltinWidgetConfig.WeatherCalendar ?: BuiltinWidgetConfig.WeatherCalendar()
    var showWeatherOv by remember(widget.id) { mutableStateOf(initWc.showWeatherOverride) }
    var showCalendarOv by remember(widget.id) { mutableStateOf(initWc.showCalendarOverride) }

    // Notifications config state
    val initNotif = widget.config as? BuiltinWidgetConfig.Notifications ?: BuiltinWidgetConfig.Notifications()
    var groupNotifOv by remember(widget.id) { mutableStateOf(initNotif.groupNotificationsOverride) }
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
    var showIncludePicker by remember(widget.id) { mutableStateOf(false) }
    var showExcludePicker by remember(widget.id) { mutableStateOf(false) }
    var includeSearch by remember(widget.id) { mutableStateOf("") }
    var excludeSearch by remember(widget.id) { mutableStateOf("") }
    var showPreviewStudio by remember(widget.id) { mutableStateOf(false) }

    // AppDrawer config state
    val initDrawer = widget.config as? BuiltinWidgetConfig.AppDrawer ?: BuiltinWidgetConfig.AppDrawer()
    var useCustomDrawerHeight by remember(widget.id) { mutableStateOf(initDrawer.heightDpOverride != null) }
    var customDrawerHeightDp by remember(widget.id) {
        mutableIntStateOf(initDrawer.heightDpOverride ?: settings.smartHubAppDrawerHeightDp)
    }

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
                            .clip(RoundedCornerShape(10.dp))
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
                            text = "Edit ${spec.displayName}",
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
                            Text(
                                text = "Applies across Smart Hub and standalone Weather & Calendar widgets (saves immediately)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary
                            )
                            SettingToggleRow(
                                title = "Show weather (${settings.weatherProvider.label})",
                                subtitle = "Global default for Weather & Calendar widgets",
                                checked = settings.showWeatherInSmartHub,
                                onCheckedChange = { stateHolder.updateSettings { copy(showWeatherInSmartHub = it) } }
                            )
                            if (settings.showWeatherInSmartHub) {
                                val weatherConfigLabel = buildString {
                                    append("${settings.weatherProvider.label} & location (")
                                    append(if (settings.activeWeatherApiKey.isNotBlank()) "Key set" else "Set API key")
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
                            HorizontalDivider(color = palette.divider)
                            SettingToggleRow(
                                title = "Show upcoming calendar events",
                                subtitle = "Global default for upcoming events",
                                checked = settings.showCalendarInSmartHub,
                                onCheckedChange = { stateHolder.updateSettings { copy(showCalendarInSmartHub = it) } }
                            )
                            if (settings.showCalendarInSmartHub) {
                                GridStepperRow(
                                    title = "Upcoming events shown",
                                    value = settings.calendarEventCount,
                                    min = CalendarWidgetConfig.MIN_EVENT_COUNT,
                                    max = CalendarWidgetConfig.MAX_EVENT_COUNT,
                                    onChange = { stateHolder.setCalendarEventCount(it) }
                                )
                            }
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
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Widget title") },
                        placeholder = { Text(spec.displayName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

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
                            StandaloneTriStateRow(
                                title = "Group notifications by app",
                                globalLabel = if (settings.groupNotificationsByApp) "Global (Group)" else "Global (Flat)",
                                trueLabel = "Group",
                                falseLabel = "Flat",
                                value = groupNotifOv,
                                onChange = { groupNotifOv = it }
                            )

                            SettingToggleRow(
                                title = "Custom max visible count",
                                subtitle = if (useCustomMaxVisible) {
                                    if (customMaxVisible == 0) "Unlimited notifications in this widget"
                                    else "Show up to $customMaxVisible notifications in this widget"
                                } else {
                                    "Following global limit (${if (settings.notificationMaxVisibleCount == 0) "All" else settings.notificationMaxVisibleCount.toString()})"
                                },
                                checked = useCustomMaxVisible,
                                onCheckedChange = { useCustomMaxVisible = it }
                            )
                            if (useCustomMaxVisible) {
                                SettingSliderRow(
                                    title = "Max visible notifications",
                                    subtitle = "0 = show all notifications",
                                    value = customMaxVisible,
                                    min = NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                                    max = NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT,
                                    step = 1,
                                    valueSuffix = "",
                                    onValueChange = { customMaxVisible = it }
                                )
                            }

                            SettingToggleRow(
                                title = "Custom app filters",
                                subtitle = if (useCustomAppFilters) {
                                    buildList {
                                        if (customIncludePkgs.isNotEmpty()) add("Only ${customIncludePkgs.size} included")
                                        if (customExcludePkgs.isNotEmpty()) add("${customExcludePkgs.size} excluded")
                                    }.joinToString(" • ").ifEmpty { "Showing all apps for this widget" }
                                } else {
                                    "Following global Notifications app filters"
                                },
                                checked = useCustomAppFilters,
                                onCheckedChange = { useCustomAppFilters = it }
                            )

                            if (useCustomAppFilters) {
                                StandaloneAppFilterPickerBlock(
                                    title = "Include only apps (${customIncludePkgs.size})",
                                    subtitle = "When non-empty, only selected apps appear in this widget",
                                    expanded = showIncludePicker,
                                    onToggleExpanded = { showIncludePicker = !showIncludePicker },
                                    searchQuery = includeSearch,
                                    onSearchQueryChange = { includeSearch = it },
                                    selectedPackages = customIncludePkgs,
                                    uniqueApps = uniqueApps,
                                    iconShape = settings.iconShape,
                                    onTogglePackage = { pkg ->
                                        customIncludePkgs = if (pkg in customIncludePkgs) {
                                            customIncludePkgs.filterNot { it == pkg }
                                        } else {
                                            customExcludePkgs = customExcludePkgs.filterNot { it == pkg }
                                            customIncludePkgs + pkg
                                        }
                                    },
                                    onClear = { customIncludePkgs = emptyList() }
                                )

                                StandaloneAppFilterPickerBlock(
                                    title = "Exclude apps (${customExcludePkgs.size})",
                                    subtitle = "Hide notifications from selected apps in this widget",
                                    expanded = showExcludePicker,
                                    onToggleExpanded = { showExcludePicker = !showExcludePicker },
                                    searchQuery = excludeSearch,
                                    onSearchQueryChange = { excludeSearch = it },
                                    selectedPackages = customExcludePkgs,
                                    uniqueApps = uniqueApps,
                                    iconShape = settings.iconShape,
                                    onTogglePackage = { pkg ->
                                        customExcludePkgs = if (pkg in customExcludePkgs) {
                                            customExcludePkgs.filterNot { it == pkg }
                                        } else {
                                            customIncludePkgs = customIncludePkgs.filterNot { it == pkg }
                                            customExcludePkgs + pkg
                                        }
                                    },
                                    onClear = { customExcludePkgs = emptyList() }
                                )
                            }
                        }

                        BuiltinWidgetType.APP_DRAWER -> {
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
                        }
                    }

                    HorizontalDivider(color = palette.divider)

                    SettingToggleRow(
                        title = "Enabled",
                        subtitle = "Show this built-in widget in Smart Hub (when not overridden per hub)",
                        checked = enabled,
                        onCheckedChange = { enabled = it }
                    )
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
                        }
                    ) {
                        Text("Reset overrides", color = palette.textSecondary)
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
                            val nextConfig: BuiltinWidgetConfig = when (widget.type) {
                                BuiltinWidgetType.WEATHER_CALENDAR -> BuiltinWidgetConfig.WeatherCalendar(
                                    showWeatherOverride = showWeatherOv,
                                    showCalendarOverride = showCalendarOv
                                )
                                BuiltinWidgetType.NOTIFICATIONS -> BuiltinWidgetConfig.Notifications(
                                    showHeaderOverride = showHeader,
                                    groupNotificationsOverride = groupNotifOv,
                                    maxVisibleCountOverride = if (useCustomMaxVisible) customMaxVisible else null,
                                    includePackagesOverride = if (useCustomAppFilters) customIncludePkgs else null,
                                    excludePackagesOverride = if (useCustomAppFilters) customExcludePkgs else null
                                )
                                BuiltinWidgetType.APP_DRAWER -> BuiltinWidgetConfig.AppDrawer(
                                    heightDpOverride = if (useCustomDrawerHeight) customDrawerHeightDp else null
                                )
                            }
                            onSave(
                                widget.copy(
                                    title = title.trim().ifEmpty { spec.displayName },
                                    enabled = enabled,
                                    showHeader = if (spec.supportsHeaderToggle) showHeader else false,
                                    pinnedAtTop = pinnedAtTop,
                                    autoCollapse = spec.supportsAutoCollapse && autoCollapse && showHeader,
                                    config = nextConfig
                                )
                            )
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
