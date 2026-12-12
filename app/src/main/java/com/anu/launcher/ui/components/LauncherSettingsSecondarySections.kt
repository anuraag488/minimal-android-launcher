package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette

@Composable
internal fun GesturesSettingsSection(
    settings: LauncherSettings,
    hasLockAccessibility: Boolean,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onDoubleTapHomeActionChange: (HomeGestureAction) -> Unit,
    onSwipeUpHomeActionChange: (HomeGestureAction) -> Unit,
    onSwipeDownHomeActionChange: (HomeGestureAction) -> Unit,
    onToggleDrawerSwipeDownToClose: (Boolean) -> Unit,
    onResetGestures: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    val palette = LocalLauncherPalette.current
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
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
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
}

@Composable
internal fun SpacingSettingsSection(
    settings: LauncherSettings,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onHomeHorizontalMarginChange: (Int) -> Unit,
    onHomeVerticalMarginChange: (Int) -> Unit,
    onIconTilePaddingChange: (Int) -> Unit,
    onWidgetPaddingChange: (Int) -> Unit,
    onResetLayoutSpacing: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val isCustomSpacing = settings.homeHorizontalMarginDp != LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP ||
        settings.homeVerticalMarginDp != LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP ||
        settings.iconTilePaddingDp != LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP ||
        settings.widgetPaddingDp != LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP

    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_resize,
        title = "Page Margins & Padding",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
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
}

@Composable
internal fun IconsAppearanceSettingsSection(
    settings: LauncherSettings,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onIconSizePercentChange: (Int) -> Unit,
    onIconLabelSizeSpChange: (Int) -> Unit,
    onToggleShowIconLabelBackground: (Boolean) -> Unit,
    onIconShapeChange: (IconShapeOption) -> Unit,
    onToggleNormalizeIconSizes: (Boolean) -> Unit,
    onToggleReshapeLegacyIcons: (Boolean) -> Unit
) {
    val palette = LocalLauncherPalette.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_apps,
        title = "Icons & Appearance",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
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

        SettingSliderRow(
            title = "Icon label size",
            subtitle = "Adjust app, folder, shortcut, and contact label text size everywhere",
            value = settings.iconLabelSizeSp,
            min = IconAppearanceConfig.MIN_LABEL_SIZE_SP,
            max = IconAppearanceConfig.MAX_LABEL_SIZE_SP,
            step = IconAppearanceConfig.LABEL_SIZE_STEP_SP,
            valueSuffix = "sp",
            onValueChange = onIconLabelSizeSpChange
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Icon label background",
            subtitle = "Show a subtle rounded backdrop behind app, folder, shortcut, and contact labels",
            checked = settings.showIconLabelBackground,
            onCheckedChange = onToggleShowIconLabelBackground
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
}

@Composable
internal fun MostUsedSettingsSection(
    settings: LauncherSettings,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onToggleMostUsedIncludeApps: (Boolean) -> Unit,
    onToggleMostUsedIncludeShortcuts: (Boolean) -> Unit,
    onToggleMostUsedIncludeContacts: (Boolean) -> Unit,
    onMostUsedFolderLimitChange: (Int) -> Unit,
    onResetMostUsedHistory: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_star,
        title = "Most Used",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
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
}

@Composable
internal fun NotificationsWeatherCalendarSettingsSection(
    settings: LauncherSettings,
    notificationRuleCount: Int,
    notificationCardContainerCount: Int,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onToggleShowNotificationsInCard: (Boolean) -> Unit,
    onToggleShowWeatherCalendarCard: (Boolean) -> Unit,
    onTogglePinWeatherCalendarInCard: (Boolean) -> Unit,
    onToggleShowNotificationBadges: (Boolean) -> Unit,
    onToggleOpenNotificationDialogOnAppTap: (Boolean) -> Unit,
    onToggleHideOngoingNotifications: (Boolean) -> Unit,
    onToggleNotificationDynamicHeight: (Boolean) -> Unit,
    onToggleNotificationPushContentBelow: (Boolean) -> Unit,
    onNotificationMaxHeightChange: (Int) -> Unit,
    onNotificationSwipeLeftActionChange: (NotificationSwipeAction) -> Unit,
    onNotificationSwipeRightActionChange: (NotificationSwipeAction) -> Unit,
    onNotificationSnoozeMinutesChange: (Int) -> Unit,
    onSetNotificationCloseButtonMode: (show: Boolean, onLeft: Boolean) -> Unit,
    onNotificationCornerRadiusChange: (Int) -> Unit,
    onNotificationTextScaleChange: (Int) -> Unit,
    onNotificationItemSpacingChange: (Int) -> Unit,
    onNotificationCardPaddingChange: (Int) -> Unit,
    onToggleShowNotificationCardHeader: (Boolean) -> Unit,
    onNotificationMaxVisibleCountChange: (Int) -> Unit,
    onToggleAutoCollapseEmptyNotifications: (Boolean) -> Unit,
    onToggleGroupNotificationsByApp: (Boolean) -> Unit,
    onToggleNotificationHistoryEnabled: (Boolean) -> Unit,
    onNotificationHistoryLimitChange: (Int) -> Unit,
    onOpenNotificationHistory: () -> Unit,
    onOpenNotificationRules: () -> Unit,
    onOpenNotificationCardContainers: () -> Unit,
    onNotificationCardSearchPositionChange: (NotificationCardSearchPosition) -> Unit,
    onToggleShowWeatherInNotificationCard: (Boolean) -> Unit,
    onConfigureWeatherClick: () -> Unit,
    onToggleShowCalendarInNotificationCard: (Boolean) -> Unit,
    onCalendarEventCountChange: (Int) -> Unit
) {
    val palette = LocalLauncherPalette.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_notifications,
        title = "Notifications, Weather & Calendar",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingToggleRow(
            title = "Show notifications in widget",
            subtitle = "Turn off to use the card purely as a Weather & Calendar widget",
            checked = settings.showNotificationsInNotificationCard,
            onCheckedChange = onToggleShowNotificationsInCard
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show Weather & Calendar card",
            subtitle = "Turn off to hide the top Weather & Calendar card while keeping your Weather/Calendar preferences",
            checked = settings.showWeatherCalendarCard,
            onCheckedChange = onToggleShowWeatherCalendarCard
        )

        if (settings.showNotificationsInNotificationCard && settings.showWeatherCalendarCard && (settings.showWeatherInNotificationCard || settings.showCalendarInNotificationCard)) {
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
            Spacer(modifier = Modifier.height(6.dp))
            SettingToggleRow(
                title = "Push content below down",
                subtitle = "Dynamically shift icons and widgets below the Notification card downward as it expands",
                checked = settings.notificationPushContentBelow,
                onCheckedChange = onToggleNotificationPushContentBelow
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

        SettingSliderRow(
            title = "Notification text size",
            subtitle = "Scale notification titles, message bodies, and timestamps inside the card",
            value = settings.notificationTextScalePercent,
            min = NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
            max = NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT,
            step = NotificationWidgetConfig.TEXT_SCALE_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = onNotificationTextScaleChange
        )

        SettingSliderRow(
            title = "Notification item spacing",
            subtitle = "Vertical gap between notification rows in the card",
            value = settings.notificationItemSpacingDp,
            min = NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
            max = NotificationWidgetConfig.MAX_ITEM_SPACING_DP,
            step = NotificationWidgetConfig.ITEM_SPACING_STEP_DP,
            valueSuffix = "dp",
            onValueChange = onNotificationItemSpacingChange
        )

        SettingSliderRow(
            title = "Notification card padding",
            subtitle = "Inner padding around content inside the Notification widget",
            value = settings.notificationCardPaddingDp,
            min = NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            max = NotificationWidgetConfig.MAX_CARD_PADDING_DP,
            step = NotificationWidgetConfig.CARD_PADDING_STEP_DP,
            valueSuffix = "dp",
            onValueChange = onNotificationCardPaddingChange
        )

        SettingSliderRow(
            title = "Max visible notifications",
            subtitle = "Limit rows shown inside the card (0 = unlimited; extra items show a View all button)",
            value = settings.notificationMaxVisibleCount,
            min = NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
            max = NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT,
            step = 1,
            valueSuffix = "",
            onValueChange = onNotificationMaxVisibleCountChange
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show Notifications header bar",
            subtitle = "Display the Notifications (count), History, Clear all, and collapse toggle bar",
            checked = settings.showNotificationCardHeader,
            onCheckedChange = onToggleShowNotificationCardHeader
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Auto-collapse when empty",
            subtitle = "Hide the empty placeholder message when there are no active notifications",
            checked = settings.autoCollapseEmptyNotifications,
            onCheckedChange = onToggleAutoCollapseEmptyNotifications
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Group notifications by app",
            subtitle = "Combine multiple alerts from the same app into an expandable group card",
            checked = settings.groupNotificationsByApp,
            onCheckedChange = onToggleGroupNotificationsByApp
        )

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(8.dp))

        SettingToggleRow(
            title = "Record notification history",
            subtitle = "Keep a local searchable log of received and dismissed notifications",
            checked = settings.notificationHistoryEnabled,
            onCheckedChange = onToggleNotificationHistoryEnabled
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
                onValueChange = onNotificationHistoryLimitChange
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

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(8.dp))

        ActionMenuRow(
            iconRes = R.drawable.ic_apps,
            label = if (notificationCardContainerCount > 0) {
                "Quick item containers ($notificationCardContainerCount active)"
            } else {
                "Quick item containers (Pinned, Most Used, Folders)"
            },
            tint = palette.primary
        ) {
            onDismiss()
            onOpenNotificationCardContainers()
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Floating Search button in widget",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Tap to search, drag up for A–Z pad, or hold to reveal Sort, Filter & Menu",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NotificationCardSearchPosition.entries.forEach { pos ->
                val isSelected = pos == settings.notificationCardSearchPosition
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
                        .clickable { onNotificationCardSearchPositionChange(pos) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (pos) {
                            NotificationCardSearchPosition.OFF -> "Off"
                            NotificationCardSearchPosition.BOTTOM_LEFT -> "Left"
                            NotificationCardSearchPosition.BOTTOM_CENTER -> "Center"
                            NotificationCardSearchPosition.BOTTOM_RIGHT -> "Right"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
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
}

@Composable
internal fun SystemPermissionsSettingsSection(
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasContactsPermission: Boolean,
    hasSavedCrashLog: Boolean,
    hasSavedErrorLog: Boolean,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onExportDebugLogs: () -> Unit,
    onExportErrorLogs: () -> Unit,
    onClearSavedLogs: () -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
    onRestartLauncher: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_backup,
        title = "Permissions, Backup & System",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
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
                onClearSavedLogs()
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
