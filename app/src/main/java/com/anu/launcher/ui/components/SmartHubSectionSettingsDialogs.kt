package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette

@Composable
fun SmartHubWeatherCalendarSettingsDialog(
    stateHolder: LauncherStateHolder,
    onDismiss: () -> Unit,
    onConfigureWeatherClick: () -> Unit,
    pinAtTopOverride: Boolean? = null,
    onPinAtTopChange: ((Boolean) -> Unit)? = null,
    subtitle: String = "Configure Weather, Calendar & Pin for Smart Hub"
) {
    val palette = LocalLauncherPalette.current
    val settings = stateHolder.state.settings
    var activeTab by remember { mutableStateOf(WidgetConfigEditorTab.THIS_WIDGET) }
    val effectivePinAtTop = if (onPinAtTopChange != null) {
        pinAtTopOverride ?: settings.pinWeatherCalendarInNotificationCard
    } else {
        settings.pinWeatherCalendarInNotificationCard
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.85f
    ) {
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
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Weather & Calendar Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (activeTab == WidgetConfigEditorTab.SHARED_SETTINGS) {
                                "Shared across Weather & Calendar widgets & Smart Hub"
                            } else {
                                subtitle
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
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
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Applies across Smart Hub and standalone Weather & Calendar widgets (saves immediately)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )

                    SettingToggleRow(
                        title = "Show weather (${settings.weatherProvider.label})",
                        subtitle = "Display live temperature, feels-like & rain chance",
                        checked = settings.showWeatherInNotificationCard,
                        onCheckedChange = { stateHolder.setShowWeatherInNotificationCard(it) }
                    )

                    if (settings.showWeatherInNotificationCard) {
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
                        subtitle = "Display your next upcoming calendar events inside the container",
                        checked = settings.showCalendarInNotificationCard,
                        onCheckedChange = { stateHolder.setShowCalendarInNotificationCard(it) }
                    )

                    if (settings.showCalendarInNotificationCard) {
                        GridStepperRow(
                            title = "Upcoming events shown",
                            value = settings.calendarEventCount,
                            min = CalendarWidgetConfig.MIN_EVENT_COUNT,
                            max = CalendarWidgetConfig.MAX_EVENT_COUNT,
                            onChange = { stateHolder.setCalendarEventCount(it) }
                        )
                    }

                    if (onPinAtTopChange != null) {
                        HorizontalDivider(color = palette.divider)
                        SettingToggleRow(
                            title = "Pin at top (default)",
                            subtitle = "Global default for Smart Hub cards that do not override Pin",
                            checked = settings.pinWeatherCalendarInNotificationCard,
                            onCheckedChange = { stateHolder.setPinWeatherCalendarInNotificationCard(it) }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingToggleRow(
                        title = "Pin at top",
                        subtitle = if (onPinAtTopChange != null) {
                            "Keep Weather & Calendar fixed at the top of this Smart Hub while scrolling"
                        } else {
                            "Keep Weather & Calendar fixed at the top while scrolling other Smart Hub sections"
                        },
                        checked = effectivePinAtTop,
                        onCheckedChange = { pinned ->
                            if (onPinAtTopChange != null) {
                                onPinAtTopChange(pinned)
                            } else {
                                stateHolder.setPinWeatherCalendarInNotificationCard(pinned)
                            }
                        }
                    )

                    Text(
                        text = "Switch to Shared Settings below to configure Weather provider, location, and Calendar events.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            WidgetConfigEditorBottomBar(
                selectedTab = activeTab,
                onSelectTab = { activeTab = it }
            )
        }
    }
}

@Composable
fun SmartHubNotificationsSettingsDialog(
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    onDismiss: () -> Unit,
    onOpenNotificationHistory: () -> Unit,
    onOpenNotificationRules: () -> Unit,
    scopedHubCard: HomeItem.NotificationCard? = null,
    onUpdateScopedHubNotifications: ((
        pinNotifications: Boolean?,
        showHeader: Boolean?,
        groupByApp: Boolean?,
        maxVisible: Int?,
        includePackages: List<String>?,
        excludePackages: List<String>?
    ) -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    var activeTab by remember(scopedHubCard?.id) { mutableStateOf(WidgetConfigEditorTab.THIS_WIDGET) }
    val activeScopedHub = if (onUpdateScopedHubNotifications != null) scopedHubCard else null
    val isHubScoped = activeScopedHub != null
    val effPinNotif = if (activeScopedHub != null) {
        activeScopedHub.pinNotificationsOverride ?: settings.pinNotificationsInSmartHub
    } else {
        settings.pinNotificationsInSmartHub
    }
    val effIncludePackages = if (activeScopedHub != null) {
        activeScopedHub.notificationIncludePackagesOverride ?: settings.notificationIncludePackages
    } else {
        settings.notificationIncludePackages
    }
    val effExcludePackages = if (activeScopedHub != null) {
        activeScopedHub.notificationExcludePackagesOverride ?: settings.notificationExcludePackages
    } else {
        settings.notificationExcludePackages
    }
    val effMaxVisible = if (activeScopedHub != null) {
        activeScopedHub.maxVisibleCountOverride ?: settings.notificationMaxVisibleCount
    } else {
        settings.notificationMaxVisibleCount
    }
    val effShowHeader = if (activeScopedHub != null) {
        activeScopedHub.showCardHeaderOverride ?: settings.showNotificationCardHeader
    } else {
        settings.showNotificationCardHeader
    }
    val effGroupByApp = if (activeScopedHub != null) {
        activeScopedHub.groupNotificationsOverride ?: settings.groupNotificationsByApp
    } else {
        settings.groupNotificationsByApp
    }
    fun updateScoped(
        pinNotif: Boolean? = scopedHubCard?.pinNotificationsOverride,
        showHeader: Boolean? = scopedHubCard?.showCardHeaderOverride,
        groupByApp: Boolean? = scopedHubCard?.groupNotificationsOverride,
        maxVisible: Int? = scopedHubCard?.maxVisibleCountOverride,
        includePkgs: List<String>? = scopedHubCard?.notificationIncludePackagesOverride,
        excludePkgs: List<String>? = scopedHubCard?.notificationExcludePackagesOverride
    ) {
        onUpdateScopedHubNotifications?.invoke(pinNotif, showHeader, groupByApp, maxVisible, includePkgs, excludePkgs)
    }
    val notificationRuleCount = launcherState.notificationRules.count { it.enabled }
    var showIncludeAppsPicker by remember { mutableStateOf(false) }
    var includeAppSearch by remember { mutableStateOf("") }
    var showExcludeAppsPicker by remember { mutableStateOf(false) }
    var excludeAppSearch by remember { mutableStateOf("") }
    var showNotificationPreviewStudio by remember { mutableStateOf(false) }

    val uniqueApps = remember(allApps) {
        allApps
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.90f
    ) {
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
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Notifications Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (activeTab == WidgetConfigEditorTab.SHARED_SETTINGS) {
                                "Shared swipe, snooze, appearance, history & rules"
                            } else if (isHubScoped) {
                                "Per-hub pin, header, grouping, limit & app filters"
                            } else {
                                "Pin, header, grouping, limit & app filters"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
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
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Applies across Smart Hub and all Notifications widgets (saves immediately)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )

                    SettingToggleRow(
                        title = "Hide ongoing & non-clearable notifications",
                        subtitle = "Hide persistent & foreground items (media notifications always stay visible at the top)",
                        checked = settings.hideOngoingNotifications,
                        onCheckedChange = { stateHolder.setHideOngoingNotifications(it) }
                    )

                    SettingToggleRow(
                        title = "Auto-collapse container",
                        subtitle = "Start collapsed and automatically collapse after opening a notification, on Back press, or returning Home",
                        checked = settings.autoCollapseEmptyNotifications && effShowHeader,
                        onCheckedChange = { enabled ->
                            stateHolder.setAutoCollapseEmptyNotifications(enabled)
                            if (enabled && isHubScoped && !effShowHeader) {
                                updateScoped(showHeader = true)
                            }
                        }
                    )

                    if (isHubScoped) {
                        HorizontalDivider(color = palette.divider)
                        SettingToggleRow(
                            title = "Pin Notifications at top (default)",
                            subtitle = "Global default for Smart Hub cards that do not override Pin",
                            checked = settings.pinNotificationsInSmartHub,
                            onCheckedChange = { stateHolder.setPinNotificationsInSmartHub(it) }
                        )
                        SettingToggleRow(
                            title = "Show Notifications header bar (default)",
                            subtitle = "Global default when a widget does not override it",
                            checked = settings.showNotificationCardHeader,
                            onCheckedChange = { stateHolder.setShowNotificationCardHeader(it) }
                        )
                        SettingToggleRow(
                            title = "Group notifications by app (default)",
                            subtitle = "Global default when a widget does not override it",
                            checked = settings.groupNotificationsByApp,
                            onCheckedChange = { stateHolder.setGroupNotificationsByApp(it) }
                        )
                        SettingSliderRow(
                            title = "Max visible notifications (default)",
                            subtitle = "0 = unlimited; extra items show a View all button",
                            value = settings.notificationMaxVisibleCount,
                            min = NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                            max = NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT,
                            step = 1,
                            valueSuffix = "",
                            onValueChange = { stateHolder.setNotificationMaxVisibleCount(it) }
                        )
                    }

                    HorizontalDivider(color = palette.divider)

                    Text(
                        text = "Swipe left action",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    NotificationSwipeActionRow(
                        selected = settings.notificationSwipeLeftAction,
                        onSelect = { stateHolder.setNotificationSwipeLeftAction(it) }
                    )

                    Text(
                        text = "Swipe right action",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    NotificationSwipeActionRow(
                        selected = settings.notificationSwipeRightAction,
                        onSelect = { stateHolder.setNotificationSwipeRightAction(it) }
                    )

                    Text(
                        text = "Default snooze duration",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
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
                                    .clickable { stateHolder.setNotificationSnoozeMinutes(mins) }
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

                    HorizontalDivider(color = palette.divider)

                    NotificationAppearanceLivePreviewCard(
                        settings = settings,
                        showPinStudioButton = true,
                        onOpenPreviewStudio = { showNotificationPreviewStudio = true }
                    )

                    NotificationAppearanceControls(
                        stateHolder = stateHolder,
                        includeHeaderToggle = false
                    )

                    HorizontalDivider(color = palette.divider)

                    SettingToggleRow(
                        title = "Record notification history",
                        subtitle = "Keep a local searchable log of received and dismissed notifications",
                        checked = settings.notificationHistoryEnabled,
                        onCheckedChange = { stateHolder.setNotificationHistoryEnabled(it) }
                    )

                    if (settings.notificationHistoryEnabled) {
                        SettingSliderRow(
                            title = "History retention limit",
                            subtitle = "Maximum saved notification history entries",
                            value = settings.notificationHistoryLimit,
                            min = NotificationWidgetConfig.MIN_HISTORY_LIMIT,
                            max = NotificationWidgetConfig.MAX_HISTORY_LIMIT,
                            step = NotificationWidgetConfig.HISTORY_LIMIT_STEP,
                            valueSuffix = "",
                            onValueChange = { limit ->
                                stateHolder.setNotificationHistoryLimit(limit)
                                NotificationHistoryStore.trimToLimit(context, limit)
                            }
                        )
                    }

                    ActionMenuRow(
                        iconRes = R.drawable.ic_history,
                        label = "View notification history",
                        tint = palette.primary
                    ) {
                        onDismiss()
                        onOpenNotificationHistory()
                    }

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
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingToggleRow(
                        title = "Pin at top",
                        subtitle = if (isHubScoped) {
                            "Keep Notifications pinned at the top of this Smart Hub while scrolling"
                        } else {
                            "Keep the Notifications container pinned at the top while scrolling other Smart Hub sections"
                        },
                        checked = effPinNotif,
                        onCheckedChange = { pinned ->
                            if (isHubScoped) updateScoped(pinNotif = pinned)
                            else stateHolder.setPinNotificationsInSmartHub(pinned)
                        }
                    )

                    SettingToggleRow(
                        title = "Show Notifications header bar",
                        subtitle = "Display the Notifications (count), History, Clear all, and collapse toggle bar",
                        checked = effShowHeader,
                        onCheckedChange = { show ->
                            if (isHubScoped) updateScoped(showHeader = show)
                            else stateHolder.setShowNotificationCardHeader(show)
                        }
                    )

                    SettingToggleRow(
                        title = "Group notifications by app",
                        subtitle = "Combine multiple alerts from the same app into an expandable group card",
                        checked = effGroupByApp,
                        onCheckedChange = { grouped ->
                            if (isHubScoped) updateScoped(groupByApp = grouped)
                            else stateHolder.setGroupNotificationsByApp(grouped)
                        }
                    )

                    SettingSliderRow(
                        title = "Max visible notifications",
                        subtitle = "Limit rows shown inside the card (0 = unlimited; extra items show a View all button)",
                        value = effMaxVisible,
                        min = NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                        max = NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT,
                        step = 1,
                        valueSuffix = "",
                        onValueChange = { limit ->
                            if (isHubScoped) updateScoped(maxVisible = limit)
                            else stateHolder.setNotificationMaxVisibleCount(limit)
                        }
                    )

                    HorizontalDivider(color = palette.divider)

                    Text(
                        text = if (isHubScoped) "App filter for this Smart Hub" else "App filter (Include / Exclude apps)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )

                    StandaloneAppFilterPickerBlock(
                        title = if (effIncludePackages.isNotEmpty()) {
                            "Include apps (only ${effIncludePackages.size} selected)"
                        } else {
                            "Include apps (All apps)"
                        },
                        subtitle = "When selected, only notifications from these apps appear in this container",
                        expanded = showIncludeAppsPicker,
                        onToggleExpanded = { showIncludeAppsPicker = !showIncludeAppsPicker },
                        searchQuery = includeAppSearch,
                        onSearchQueryChange = { includeAppSearch = it },
                        selectedPackages = effIncludePackages,
                        uniqueApps = uniqueApps,
                        iconShape = settings.iconShape,
                        onTogglePackage = { pkg ->
                            val next = if (pkg in effIncludePackages) {
                                effIncludePackages - pkg
                            } else {
                                (effIncludePackages + pkg).distinct()
                            }
                            if (isHubScoped) {
                                updateScoped(includePkgs = next, excludePkgs = effExcludePackages - pkg)
                            } else {
                                stateHolder.setNotificationIncludePackages(next)
                            }
                        },
                        onClear = {
                            if (isHubScoped) updateScoped(includePkgs = emptyList())
                            else stateHolder.setNotificationIncludePackages(emptyList())
                        }
                    )

                    StandaloneAppFilterPickerBlock(
                        title = if (effExcludePackages.isNotEmpty()) {
                            "Exclude apps (${effExcludePackages.size} hidden)"
                        } else {
                            "Exclude apps (None)"
                        },
                        subtitle = "Hide notifications from selected apps in this container",
                        expanded = showExcludeAppsPicker,
                        onToggleExpanded = { showExcludeAppsPicker = !showExcludeAppsPicker },
                        searchQuery = excludeAppSearch,
                        onSearchQueryChange = { excludeAppSearch = it },
                        selectedPackages = effExcludePackages,
                        uniqueApps = uniqueApps,
                        iconShape = settings.iconShape,
                        onTogglePackage = { pkg ->
                            val next = if (pkg in effExcludePackages) {
                                effExcludePackages - pkg
                            } else {
                                (effExcludePackages + pkg).distinct()
                            }
                            if (isHubScoped) {
                                updateScoped(excludePkgs = next, includePkgs = effIncludePackages - pkg)
                            } else {
                                stateHolder.setNotificationExcludePackages(next)
                            }
                        },
                        onClear = {
                            if (isHubScoped) updateScoped(excludePkgs = emptyList())
                            else stateHolder.setNotificationExcludePackages(emptyList())
                        }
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
                if (isHubScoped && activeTab == WidgetConfigEditorTab.THIS_WIDGET) {
                    TextButton(
                        onClick = {
                            updateScoped(
                                pinNotif = null,
                                showHeader = null,
                                groupByApp = null,
                                maxVisible = null,
                                includePkgs = null,
                                excludePkgs = null
                            )
                        }
                    ) {
                        Text("Reset to global", color = palette.textSecondary)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            WidgetConfigEditorBottomBar(
                selectedTab = activeTab,
                onSelectTab = { activeTab = it }
            )
        }
    }

    if (showNotificationPreviewStudio) {
        NotificationAppearancePreviewStudioDialog(
            stateHolder = stateHolder,
            onDismiss = {
                showNotificationPreviewStudio = false
            }
        )
    }
}

@Composable
fun SmartHubAppDrawerSettingsDialog(
    stateHolder: LauncherStateHolder,
    onDismiss: () -> Unit,
    onOpenAllDrawerSettings: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = stateHolder.state.settings
    var activeTab by remember { mutableStateOf(WidgetConfigEditorTab.THIS_WIDGET) }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.85f
    ) {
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
                            painter = painterResource(R.drawable.ic_apps),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "App Drawer Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (activeTab == WidgetConfigEditorTab.SHARED_SETTINGS) {
                                "Shared across main App Drawer, Smart Hub & App Drawer widgets"
                            } else {
                                "Configure height for the embedded App Drawer inside Smart Hub"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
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
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Applies across main App Drawer, Smart Hub App Drawer, and App Drawer widgets (saves immediately)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )

                    StandaloneChoiceRow(
                        title = "Layout style",
                        selected = settings.drawerLayoutStyle,
                        options = listOf(
                            DrawerLayoutStyle.ICON_GRID to DrawerLayoutStyle.ICON_GRID.label,
                            DrawerLayoutStyle.COMPACT_CHIPS to DrawerLayoutStyle.COMPACT_CHIPS.label
                        ),
                        onSelect = { stateHolder.setDrawerLayoutStyle(it) }
                    )

                    StandaloneChoiceRow(
                        title = "Grid columns",
                        selected = settings.drawerColumns,
                        options = (HomeGridConfig.MIN_DRAWER_COLUMNS..HomeGridConfig.MAX_DRAWER_COLUMNS).map { it to "$it" },
                        onSelect = { stateHolder.setDrawerColumns(it) }
                    )

                    SettingToggleRow(
                        title = "Show control bar",
                        subtitle = "Display Search, Sort, Filter & Menu controls in App Drawer",
                        checked = settings.showDrawerBottomBar,
                        onCheckedChange = { stateHolder.setShowDrawerBottomBar(it) }
                    )

                    if (settings.showDrawerBottomBar) {
                        StandaloneChoiceRow(
                            title = "Search & bar position",
                            selected = settings.drawerSearchBarPosition,
                            options = listOf(
                                DrawerSearchBarPosition.TOP to DrawerSearchBarPosition.TOP.label,
                                DrawerSearchBarPosition.BOTTOM to DrawerSearchBarPosition.BOTTOM.label
                            ),
                            onSelect = { stateHolder.setDrawerSearchBarPosition(it) }
                        )
                    }

                    StandaloneChoiceRow(
                        title = "A–Z fast-scroll rail / pad",
                        selected = settings.drawerAzRailPosition,
                        options = DrawerAzRailPosition.entries.map { it to it.label },
                        onSelect = { stateHolder.setDrawerAzRailPosition(it) }
                    )

                    SettingToggleRow(
                        title = "Show section headers",
                        subtitle = "Display Pinned, Folders, Most Used & All Apps headers",
                        checked = settings.showDrawerSections,
                        onCheckedChange = { stateHolder.setShowDrawerSections(it) }
                    )

                    SettingToggleRow(
                        title = "Hide Home screen apps",
                        subtitle = "Hide apps already placed on Home from App Drawer",
                        checked = settings.hideHomeAppsInDrawer,
                        onCheckedChange = { stateHolder.setHideHomeAppsInDrawer(it) }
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
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingSliderRow(
                        title = "Smart Hub App Drawer height",
                        subtitle = "Height of the embedded App Drawer section inside Smart Hub",
                        value = settings.smartHubAppDrawerHeightDp,
                        min = NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
                        max = NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP,
                        step = NotificationWidgetConfig.SMART_HUB_DRAWER_HEIGHT_STEP_DP,
                        valueSuffix = "dp",
                        onValueChange = { stateHolder.setSmartHubAppDrawerHeightDp(it) }
                    )

                    Text(
                        text = "Switch to Shared Settings below to configure layout style, grid columns, control bar, A–Z rail/pad, and sections.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            WidgetConfigEditorBottomBar(
                selectedTab = activeTab,
                onSelectTab = { activeTab = it }
            )
        }
    }
}
