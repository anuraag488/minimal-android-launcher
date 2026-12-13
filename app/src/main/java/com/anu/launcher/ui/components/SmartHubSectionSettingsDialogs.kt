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
import com.anu.launcher.model.AppSearchMatcher
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.WeatherConfig

@Composable
fun SmartHubWeatherCalendarSettingsDialog(
    stateHolder: LauncherStateHolder,
    onDismiss: () -> Unit,
    onConfigureWeatherClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = stateHolder.state.settings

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
                            text = "Configure Weather, Calendar & Pin for Smart Hub",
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingToggleRow(
                    title = "Enabled",
                    subtitle = "Display Weather & Calendar container inside Smart Hub",
                    checked = settings.showWeatherCalendarCard,
                    onCheckedChange = { stateHolder.setShowWeatherCalendarCard(it) }
                )

                SettingToggleRow(
                    title = "Pin at top",
                    subtitle = "Keep Weather & Calendar fixed at the top while scrolling other Smart Hub sections",
                    checked = settings.pinWeatherCalendarInNotificationCard,
                    onCheckedChange = { stateHolder.setPinWeatherCalendarInNotificationCard(it) }
                )

                HorizontalDivider(color = palette.divider)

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
        }
    }
}

@Composable
fun SmartHubNotificationsSettingsDialog(
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    onDismiss: () -> Unit,
    onOpenNotificationHistory: () -> Unit,
    onOpenNotificationRules: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings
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
                            text = "Notifications Container Settings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "App filters, swipe actions, layout, preview, history & rules",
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingToggleRow(
                    title = "Enabled",
                    subtitle = "Display live notifications inside Smart Hub",
                    checked = settings.showNotificationsInNotificationCard,
                    onCheckedChange = { stateHolder.setShowNotificationsInNotificationCard(it) }
                )

                SettingToggleRow(
                    title = "Pin at top",
                    subtitle = "Keep the Notifications container pinned at the top while scrolling other Smart Hub sections",
                    checked = settings.pinNotificationsInSmartHub,
                    onCheckedChange = { stateHolder.setPinNotificationsInSmartHub(it) }
                )

                HorizontalDivider(color = palette.divider)

                Text(
                    text = "App filter (Include / Exclude apps)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Include apps picker
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showIncludeAppsPicker = !showIncludeAppsPicker }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (settings.notificationIncludePackages.isNotEmpty()) {
                                    "Include apps (only ${settings.notificationIncludePackages.size} selected)"
                                } else {
                                    "Include apps (All apps)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "When selected, only notifications from these apps appear in this container",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                        Icon(
                            painter = painterResource(if (showIncludeAppsPicker) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (showIncludeAppsPicker) {
                        val includeSet = settings.notificationIncludePackages.toSet()
                        val filteredIncludeApps = remember(uniqueApps, includeAppSearch, includeSet) {
                            val q = includeAppSearch.trim()
                            if (q.isEmpty()) {
                                uniqueApps.sortedByDescending { it.packageName in includeSet }
                            } else {
                                uniqueApps.mapNotNull { app ->
                                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                                    if (rank >= 0) app to rank else null
                                }.sortedWith(
                                    compareBy<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.label.lowercase() }
                                ).map { it.first }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = includeAppSearch,
                                onValueChange = { includeAppSearch = it },
                                placeholder = { Text("Search apps to include…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (settings.notificationIncludePackages.isNotEmpty()) {
                                TextButton(onClick = { stateHolder.setNotificationIncludePackages(emptyList()) }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 170.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filteredIncludeApps.take(80).forEach { app ->
                                val isSel = app.packageName in includeSet
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val next = if (isSel) {
                                                settings.notificationIncludePackages - app.packageName
                                            } else {
                                                settings.notificationIncludePackages + app.packageName
                                            }
                                            stateHolder.setNotificationIncludePackages(next)
                                        }
                                        .padding(vertical = 2.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSel,
                                        onCheckedChange = { checked ->
                                            val next = if (checked) {
                                                settings.notificationIncludePackages + app.packageName
                                            } else {
                                                settings.notificationIncludePackages - app.packageName
                                            }
                                            stateHolder.setNotificationIncludePackages(next)
                                        }
                                    )
                                    AppIconImage(
                                        app = app,
                                        size = 20.dp,
                                        iconShape = settings.iconShape
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = palette.divider)

                    // Exclude apps picker
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showExcludeAppsPicker = !showExcludeAppsPicker }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (settings.notificationExcludePackages.isNotEmpty()) {
                                    "Exclude apps (${settings.notificationExcludePackages.size} hidden)"
                                } else {
                                    "Exclude apps (None)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Hide notifications from selected apps in this container",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                        Icon(
                            painter = painterResource(if (showExcludeAppsPicker) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (showExcludeAppsPicker) {
                        val excludeSet = settings.notificationExcludePackages.toSet()
                        val filteredExcludeApps = remember(uniqueApps, excludeAppSearch, excludeSet) {
                            val q = excludeAppSearch.trim()
                            if (q.isEmpty()) {
                                uniqueApps.sortedByDescending { it.packageName in excludeSet }
                            } else {
                                uniqueApps.mapNotNull { app ->
                                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                                    if (rank >= 0) app to rank else null
                                }.sortedWith(
                                    compareBy<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.label.lowercase() }
                                ).map { it.first }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = excludeAppSearch,
                                onValueChange = { excludeAppSearch = it },
                                placeholder = { Text("Search apps to exclude…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (settings.notificationExcludePackages.isNotEmpty()) {
                                TextButton(onClick = { stateHolder.setNotificationExcludePackages(emptyList()) }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 170.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filteredExcludeApps.take(80).forEach { app ->
                                val isSel = app.packageName in excludeSet
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val next = if (isSel) {
                                                settings.notificationExcludePackages - app.packageName
                                            } else {
                                                settings.notificationExcludePackages + app.packageName
                                            }
                                            stateHolder.setNotificationExcludePackages(next)
                                        }
                                        .padding(vertical = 2.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSel,
                                        onCheckedChange = { checked ->
                                            val next = if (checked) {
                                                settings.notificationExcludePackages + app.packageName
                                            } else {
                                                settings.notificationExcludePackages - app.packageName
                                            }
                                            stateHolder.setNotificationExcludePackages(next)
                                        }
                                    )
                                    AppIconImage(
                                        app = app,
                                        size = 20.dp,
                                        iconShape = settings.iconShape
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Hide ongoing & non-clearable notifications",
                    subtitle = "Hide persistent & foreground items (media notifications always stay visible at the top)",
                    checked = settings.hideOngoingNotifications,
                    onCheckedChange = { stateHolder.setHideOngoingNotifications(it) }
                )

                SettingSliderRow(
                    title = "Max visible notifications",
                    subtitle = "Limit rows shown inside the card (0 = unlimited; extra items show a View all button)",
                    value = settings.notificationMaxVisibleCount,
                    min = NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                    max = NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT,
                    step = 1,
                    valueSuffix = "",
                    onValueChange = { stateHolder.setNotificationMaxVisibleCount(it) }
                )

                SettingToggleRow(
                    title = "Show Notifications header bar",
                    subtitle = "Display the Notifications (count), History, Clear all, and collapse toggle bar",
                    checked = settings.showNotificationCardHeader,
                    onCheckedChange = { stateHolder.setShowNotificationCardHeader(it) }
                )

                SettingToggleRow(
                    title = "Auto-collapse container",
                    subtitle = "Start collapsed and automatically collapse after opening a notification, on Back press, or returning Home",
                    checked = settings.autoCollapseEmptyNotifications && settings.showNotificationCardHeader,
                    onCheckedChange = { stateHolder.setAutoCollapseEmptyNotifications(it) }
                )

                SettingToggleRow(
                    title = "Group notifications by app",
                    subtitle = "Combine multiple alerts from the same app into an expandable group card",
                    checked = settings.groupNotificationsByApp,
                    onCheckedChange = { stateHolder.setGroupNotificationsByApp(it) }
                )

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
        }
    }

    if (showNotificationPreviewStudio) {
        NotificationAppearancePreviewStudioDialog(
            stateHolder = stateHolder,
            onDismiss = { showNotificationPreviewStudio = false }
        )
    }
}
