package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.ActionMenuRow
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.SettingSliderRow
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.core.ui.rememberLauncherIconShape
import com.anu.launcher.feature.settings.SharedNotificationSwipeSnoozeAndHistoryControls
import com.anu.launcher.feature.settings.SharedWeatherCalendarDefaultControls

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.data.setNotificationExcludePackages
import com.anu.launcher.data.setNotificationIncludePackages

@Composable
fun WeatherCalendarWidgetSettingsDialog(
    stateHolder: LauncherStateHolder,
    onDismiss: () -> Unit,
    onConfigureWeatherClick: () -> Unit,
    subtitle: String = "Configure Weather provider, forecast & Calendar events"
) {
    val palette = LocalLauncherPalette.current
    val settings = stateHolder.state.settings

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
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
                            .clip(rememberLauncherIconShape())
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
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
                            text = subtitle,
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
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SharedWeatherCalendarDefaultControls(
                    settings = settings,
                    stateHolder = stateHolder,
                    onConfigureWeatherClick = {
                        onDismiss()
                        onConfigureWeatherClick()
                    },
                    weatherSubtitle = "Display live temperature, feels-like & rain chance",
                    calendarSubtitle = "Display your next upcoming calendar events inside the widget"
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
fun NotificationsWidgetSettingsDialog(
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    onDismiss: () -> Unit,
    onOpenNotificationHistory: () -> Unit,
    onOpenNotificationRules: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    var activeTab by remember { mutableStateOf(WidgetConfigEditorTab.THIS_WIDGET) }
    val effIncludePackages = settings.notificationIncludePackages
    val effExcludePackages = settings.notificationExcludePackages
    val effMaxVisible = settings.notificationMaxVisibleCount
    val effShowHeader = settings.showNotificationsHeader
    val effGroupByApp = settings.groupNotificationsByApp
    val notificationRuleCount = launcherState.notificationRules.count { it.enabled }
    var showIncludeAppsPicker by remember { mutableStateOf(false) }
    var includeAppSearch by remember { mutableStateOf("") }
    var showExcludeAppsPicker by remember { mutableStateOf(false) }
    var excludeAppSearch by remember { mutableStateOf("") }

    val uniqueApps = remember(allApps) {
        allApps
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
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
                            .clip(rememberLauncherIconShape())
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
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
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Applies across all Notifications widgets (saves immediately)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )

                    SettingToggleRow(
                        title = "Hide ongoing & non-clearable notifications",
                        subtitle = "Hide persistent & foreground items (media notifications always stay visible at the top)",
                        checked = settings.hideOngoingNotifications,
                        onCheckedChange = { stateHolder.updateSettings { copy(hideOngoingNotifications = it) } }
                    )

                    SettingToggleRow(
                        title = "Auto-collapse widget",
                        subtitle = "Start collapsed and automatically collapse after opening a notification, on Back press, or returning Home",
                        checked = settings.autoCollapseEmptyNotifications && effShowHeader,
                        onCheckedChange = { enabled ->
                            stateHolder.setAutoCollapseEmptyNotifications(enabled)
                        }
                    )

                    HorizontalDivider(color = palette.divider)

                    SharedNotificationSwipeSnoozeAndHistoryControls(
                        settings = settings,
                        stateHolder = stateHolder,
                        onOpenNotificationHistory = {
                            onDismiss()
                            onOpenNotificationHistory()
                        }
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
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingToggleRow(
                        title = "Show Notifications header bar",
                        subtitle = "Display the Notifications (count), History, Clear all, and collapse toggle bar",
                        checked = effShowHeader,
                        onCheckedChange = { show -> stateHolder.setShowNotificationsHeader(show) }
                    )

                    SettingToggleRow(
                        title = "Group notifications by app",
                        subtitle = "Combine multiple alerts from the same app into an expandable group card",
                        checked = effGroupByApp,
                        onCheckedChange = { grouped -> stateHolder.updateSettings { copy(groupNotificationsByApp = grouped) } }
                    )

                    SettingSliderRow(
                        title = "Max visible notifications",
                        subtitle = "Limit rows shown inside the card (0 = unlimited; extra items show a View all button)",
                        value = effMaxVisible,
                        min = NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                        max = NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT,
                        step = 1,
                        valueSuffix = "",
                        onValueChange = { limit -> stateHolder.updateClampedInt(limit, NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT, NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT) { copy(notificationMaxVisibleCount = it) } }
                    )

                    HorizontalDivider(color = palette.divider)

                    Text(
                        text = "App filter (Include / Exclude apps)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )

                    NotificationAppFilterPickerBlock(
                        title = if (effIncludePackages.isNotEmpty()) {
                            "Include apps (only ${effIncludePackages.size} selected)"
                        } else {
                            "Include apps (All apps)"
                        },
                        subtitle = "When selected, only notifications from these apps appear in this widget",
                        expanded = showIncludeAppsPicker,
                        onToggleExpanded = { showIncludeAppsPicker = !showIncludeAppsPicker },
                        searchQuery = includeAppSearch,
                        onSearchQueryChange = { includeAppSearch = it },
                        selectedPackages = effIncludePackages,
                        uniqueApps = uniqueApps,
                        iconShape = settings.iconShape,
                        onTogglePackage = { pkg ->
                            val adding = pkg !in effIncludePackages
                            val next = if (adding) {
                                (effIncludePackages + pkg).distinct()
                            } else {
                                effIncludePackages - pkg
                            }
                            stateHolder.setNotificationIncludePackages(next)
                        },
                        onClear = {
                            stateHolder.setNotificationIncludePackages(emptyList())
                        }
                    )

                    NotificationAppFilterPickerBlock(
                        title = if (effExcludePackages.isNotEmpty()) {
                            "Exclude apps (${effExcludePackages.size} hidden)"
                        } else {
                            "Exclude apps (None)"
                        },
                        subtitle = "Hide notifications from selected apps in this widget",
                        expanded = showExcludeAppsPicker,
                        onToggleExpanded = { showExcludeAppsPicker = !showExcludeAppsPicker },
                        searchQuery = excludeAppSearch,
                        onSearchQueryChange = { excludeAppSearch = it },
                        selectedPackages = effExcludePackages,
                        uniqueApps = uniqueApps,
                        iconShape = settings.iconShape,
                        onTogglePackage = { pkg ->
                            val adding = pkg !in effExcludePackages
                            val next = if (adding) {
                                (effExcludePackages + pkg).distinct()
                            } else {
                                effExcludePackages - pkg
                            }
                            stateHolder.setNotificationExcludePackages(next)
                        },
                        onClear = {
                            stateHolder.setNotificationExcludePackages(emptyList())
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
                Spacer(modifier = Modifier.width(1.dp))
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



