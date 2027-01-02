package com.anu.launcher.feature.settings
import com.anu.launcher.core.ui.ActionMenuRow
import com.anu.launcher.core.ui.BoundSettingSliderRow
import com.anu.launcher.core.ui.GridStepperRow
import com.anu.launcher.core.ui.NotificationSwipeActionRow
import com.anu.launcher.core.ui.SettingSliderRow
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.core.ui.SettingsChoiceChipRow

import com.anu.launcher.model.WeatherConfig



import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationWidgetConfig
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.data.resetNotificationElementImageSizes
import com.anu.launcher.data.resetNotificationElementTextSizes
import kotlinx.coroutines.delay

/**
 * Shared Notification swipe, default snooze duration, appearance preview/controls,
 * and history retention UI used across both built-in widgets and Standalone Notifications dialogs.
 */
@Composable
internal fun SharedNotificationSwipeSnoozeAndHistoryControls(
    settings: LauncherSettings,
    stateHolder: LauncherStateHolder,
    onOpenNotificationHistory: () -> Unit,
    historySubtitle: String = "Keep a local searchable log of received and dismissed notifications"
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current

    Text(
        text = "Swipe left action",
        style = MaterialTheme.typography.titleSmall,
        color = palette.textPrimary
    )
    NotificationSwipeActionRow(
        selected = settings.notificationSwipeLeftAction,
        onSelect = { stateHolder.updateSettings { copy(notificationSwipeLeftAction = it) } }
    )

    Text(
        text = "Swipe right action",
        style = MaterialTheme.typography.titleSmall,
        color = palette.textPrimary
    )
    NotificationSwipeActionRow(
        selected = settings.notificationSwipeRightAction,
        onSelect = { stateHolder.updateSettings { copy(notificationSwipeRightAction = it) } }
    )

    Text(
        text = "Default snooze duration",
        style = MaterialTheme.typography.titleSmall,
        color = palette.textPrimary
    )
    SettingsChoiceChipRow(
        options = NotificationWidgetConfig.SNOOZE_PRESETS_MINUTES,
        selected = settings.notificationSnoozeMinutes,
        labelOf = NotificationWidgetConfig::formatSnoozeLabel,
        onSelect = { mins ->
            stateHolder.updateClampedInt(mins, NotificationWidgetConfig.MIN_SNOOZE_MINUTES, NotificationWidgetConfig.MAX_SNOOZE_MINUTES) {
                copy(notificationSnoozeMinutes = it)
            }
        }
    )

    HorizontalDivider(color = palette.divider)

    NotificationAppearanceControls(
        stateHolder = stateHolder,
        includeHeaderToggle = false
    )

    HorizontalDivider(color = palette.divider)

    SettingToggleRow(
        title = "Record notification history",
        subtitle = historySubtitle,
        checked = settings.notificationHistoryEnabled,
        onCheckedChange = { stateHolder.updateSettings { copy(notificationHistoryEnabled = it) } }
    )

    if (settings.notificationHistoryEnabled) {
        var pendingTrimLimit by remember { mutableStateOf<Int?>(null) }
        LaunchedEffect(pendingTrimLimit) {
            val targetLimit = pendingTrimLimit ?: return@LaunchedEffect
            delay(650L)
            NotificationHistoryStore.trimToLimit(context.applicationContext, targetLimit)
            pendingTrimLimit = null
        }
        DisposableEffect(Unit) {
            onDispose {
                pendingTrimLimit?.let { limit ->
                    NotificationHistoryStore.trimToLimit(context.applicationContext, limit)
                }
            }
        }
        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "History retention limit",
            subtitle = "Maximum saved notification history entries",
            value = settings.notificationHistoryLimit,
            min = NotificationWidgetConfig.MIN_HISTORY_LIMIT,
            max = NotificationWidgetConfig.MAX_HISTORY_LIMIT,
            step = NotificationWidgetConfig.HISTORY_LIMIT_STEP,
            debounce = true,
            onAfterChange = { limit -> pendingTrimLimit = limit }
        ) { copy(notificationHistoryLimit = it) }
    }

    ActionMenuRow(
        iconRes = R.drawable.ic_history,
        label = "View notification history",
        tint = palette.primary,
        onClick = onOpenNotificationHistory
    )
}

/**
 * Shared global Weather & Calendar toggles, provider summary action, and upcoming event count
 * stepper used by both built-in widgets built-in editors and standalone Weather & Calendar settings.
 */
@Composable
internal fun SharedWeatherCalendarDefaultControls(
    settings: LauncherSettings,
    stateHolder: LauncherStateHolder,
    onConfigureWeatherClick: () -> Unit,
    weatherSubtitle: String = "Global default for Weather & Calendar widgets",
    calendarSubtitle: String = "Global default for upcoming events"
) {
    val palette = LocalLauncherPalette.current

    Text(
        text = "Applies across all Weather & Calendar widgets (saves immediately)",
        style = MaterialTheme.typography.labelSmall,
        color = palette.primary
    )

    SettingToggleRow(
        title = "Show weather (${settings.weatherProvider.label})",
        subtitle = weatherSubtitle,
        checked = settings.showWeatherWidget,
        onCheckedChange = { stateHolder.updateSettings { copy(showWeatherWidget = it) } }
    )

    if (settings.showWeatherWidget) {
        val weatherConfigLabel = buildString {
            append("${settings.weatherProvider.label} & location (")
            append(
                when {
                    !settings.weatherProvider.requiresApiKey -> "Free"
                    settings.activeWeatherApiKey.isNotBlank() -> "Key set"
                    else -> "Set API key"
                }
            )
            if (settings.weatherManualLocation.isNotBlank()) {
                append(" • ${settings.weatherManualLocation}")
            }
            append(" • ${WeatherConfig.formatIntervalLabel(settings.weatherUpdateIntervalMinutes)}")
            append(if (settings.weatherUseFahrenheit) " • °F)" else " • °C)")
        }
        ActionMenuRow(
            iconRes = R.drawable.ic_weather,
            label = weatherConfigLabel,
            tint = palette.primary,
            onClick = onConfigureWeatherClick
        )
    }

    HorizontalDivider(color = palette.divider)

    SettingToggleRow(
        title = "Show upcoming calendar events",
        subtitle = calendarSubtitle,
        checked = settings.showCalendarWidget,
        onCheckedChange = { stateHolder.updateSettings { copy(showCalendarWidget = it) } }
    )

    if (settings.showCalendarWidget) {
        GridStepperRow(
            title = "Upcoming events shown",
            value = settings.calendarEventCount,
            min = CalendarWidgetConfig.MIN_EVENT_COUNT,
            max = CalendarWidgetConfig.MAX_EVENT_COUNT,
            onChange = { stateHolder.updateClampedInt(it, CalendarWidgetConfig.MIN_EVENT_COUNT, CalendarWidgetConfig.MAX_EVENT_COUNT) { copy(calendarEventCount = it) } }
        )
    }
}

@Composable
internal fun NotificationAppearanceControls(
    stateHolder: LauncherStateHolder,
    includeHeaderToggle: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val settings = stateHolder.state.settings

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
    val closeMode = when {
        !settings.showNotificationCloseButton -> "Hidden"
        settings.notificationCloseButtonOnLeft -> "Left"
        else -> "Right"
    }
    SettingsChoiceChipRow(
        options = listOf("Hidden", "Left", "Right"),
        selected = closeMode,
        labelOf = { it },
        onSelect = { choice ->
            val show = choice != "Hidden"
            val onLeft = if (choice == "Hidden") settings.notificationCloseButtonOnLeft else choice == "Left"
            stateHolder.updateSettings { copy(showNotificationCloseButton = show, notificationCloseButtonOnLeft = onLeft) }
        }
    )

    if (settings.showNotificationCloseButton) {
        Spacer(modifier = Modifier.height(8.dp))
        SettingToggleRow(
            title = "Show snooze button",
            subtitle = "Display the quick snooze clock button beside the Dismiss × button",
            checked = settings.showNotificationSnoozeButton,
            onCheckedChange = { stateHolder.updateSettings { copy(showNotificationSnoozeButton = it) } }
        )
        Spacer(modifier = Modifier.height(4.dp))
        SettingSliderRow(
            title = "Close & snooze button size",
            subtitle = "Scale the Dismiss × and Snooze circular buttons on notification cards",
            value = settings.notificationControlButtonScalePercent,
            min = NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT,
            max = NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT,
            step = NotificationWidgetConfig.CONTROL_BUTTON_SCALE_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT, NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationControlButtonScalePercent = it) } }
        )
    }

    Spacer(modifier = Modifier.height(6.dp))

    SettingSliderRow(
        title = "Action buttons size",
        subtitle = "Scale Reply, Mark read, Media controls & Call action buttons",
        value = settings.notificationActionButtonScalePercent,
        min = NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT,
        max = NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT,
        step = NotificationWidgetConfig.ACTION_BUTTON_SCALE_STEP_PERCENT,
        valueSuffix = "%",
        onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT, NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationActionButtonScalePercent = it) } }
    )

    Spacer(modifier = Modifier.height(10.dp))

    SettingSliderRow(
        title = "Notification widget corner radius",
        subtitle = "Uniformly adjusts outer frame, cards, actions, badges, and conversation bubbles",
        value = settings.cardCornerRadiusDp,
        min = NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        max = NotificationWidgetConfig.MAX_CORNER_RADIUS_DP,
        step = NotificationWidgetConfig.CORNER_RADIUS_STEP_DP,
        valueSuffix = "dp",
        onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_CORNER_RADIUS_DP, NotificationWidgetConfig.MAX_CORNER_RADIUS_DP, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(cardCornerRadiusDp = it) } }
    )

    SettingSliderRow(
        title = "Notification text size (overall)",
        subtitle = "Master scale for all text inside the Notification card",
        value = settings.notificationTextScalePercent,
        min = NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
        max = NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT,
        step = NotificationWidgetConfig.TEXT_SCALE_STEP_PERCENT,
        valueSuffix = "%",
        onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationTextScalePercent = it) } }
    )

    var expandIndividualTextSizes by remember { mutableStateOf(false) }
    val hasCustomElementTextSizes =
        settings.notificationHeaderTextScalePercent != NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT ||
            settings.notificationTitleTextScalePercent != NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT ||
            settings.notificationBodyTextScalePercent != NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT
    val textSummary = if (hasCustomElementTextSizes) {
        "Header ${settings.notificationHeaderTextScalePercent}% • Title ${settings.notificationTitleTextScalePercent}% • Body ${settings.notificationBodyTextScalePercent}%"
    } else {
        "Default (100% each)"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expandIndividualTextSizes = !expandIndividualTextSizes }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Individual text sizes",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = textSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasCustomElementTextSizes) palette.primary else palette.textMuted
                )
            }
            Icon(
                painter = painterResource(if (expandIndividualTextSizes) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expandIndividualTextSizes) "Collapse" else "Expand",
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        if (expandIndividualTextSizes) {
            Spacer(modifier = Modifier.height(6.dp))
            SettingSliderRow(
                title = "Header & time text",
                subtitle = "App name, timestamp, badges & chat sender names",
                value = settings.notificationHeaderTextScalePercent,
                min = NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT,
                step = NotificationWidgetConfig.ELEMENT_TEXT_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationHeaderTextScalePercent = it) } }
            )
            SettingSliderRow(
                title = "Title text",
                subtitle = "Notification title & conversation name",
                value = settings.notificationTitleTextScalePercent,
                min = NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT,
                step = NotificationWidgetConfig.ELEMENT_TEXT_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationTitleTextScalePercent = it) } }
            )
            SettingSliderRow(
                title = "Body & messages text",
                subtitle = "Notification content & chat message bubbles",
                value = settings.notificationBodyTextScalePercent,
                min = NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT,
                step = NotificationWidgetConfig.ELEMENT_TEXT_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationBodyTextScalePercent = it) } }
            )
            if (hasCustomElementTextSizes) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { stateHolder.resetNotificationElementTextSizes() }) {
                        Text("Reset text sizes", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    }
                }
            }
        }
    }

    SettingSliderRow(
        title = "Notification image size (overall)",
        subtitle = "Master scale for all images inside notifications",
        value = settings.notificationImageScalePercent,
        min = NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
        max = NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT,
        step = NotificationWidgetConfig.IMAGE_SCALE_STEP_PERCENT,
        valueSuffix = "%",
        onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationImageScalePercent = it) } }
    )

    var expandIndividualImageSizes by remember { mutableStateOf(false) }
    val hasCustomElementImageSizes =
        settings.notificationAppIconScalePercent != NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT ||
            settings.notificationThumbScalePercent != NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT ||
            settings.notificationBigPictureScalePercent != NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT ||
            settings.notificationChatPhotoScalePercent != NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT
    val imageSummary = if (hasCustomElementImageSizes) {
        "Icon ${settings.notificationAppIconScalePercent}% • Thumb ${settings.notificationThumbScalePercent}% • Picture ${settings.notificationBigPictureScalePercent}% • Chat ${settings.notificationChatPhotoScalePercent}%"
    } else {
        "Default (100% each)"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expandIndividualImageSizes = !expandIndividualImageSizes }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Individual image sizes",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = imageSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasCustomElementImageSizes) palette.primary else palette.textMuted
                )
            }
            Icon(
                painter = painterResource(if (expandIndividualImageSizes) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expandIndividualImageSizes) "Collapse" else "Expand",
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        if (expandIndividualImageSizes) {
            Spacer(modifier = Modifier.height(6.dp))
            SettingSliderRow(
                title = "App icon & avatar",
                subtitle = "Small app icon, conversation avatar & group sender avatars",
                value = settings.notificationAppIconScalePercent,
                min = NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT,
                step = NotificationWidgetConfig.IMAGE_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT, NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationAppIconScalePercent = it) } }
            )
            SettingSliderRow(
                title = "Thumbnail (large icon)",
                subtitle = "Right-side notification thumbnail, album art & caller photo",
                value = settings.notificationThumbScalePercent,
                min = NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT,
                step = NotificationWidgetConfig.IMAGE_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationThumbScalePercent = it) } }
            )
            SettingSliderRow(
                title = "Big picture",
                subtitle = "Expanded banner image inside rich notifications",
                value = settings.notificationBigPictureScalePercent,
                min = NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT,
                step = NotificationWidgetConfig.IMAGE_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationBigPictureScalePercent = it) } }
            )
            SettingSliderRow(
                title = "Chat photo preview",
                subtitle = "Inline image attachments inside MessagingStyle bubbles",
                value = settings.notificationChatPhotoScalePercent,
                min = NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT,
                step = NotificationWidgetConfig.IMAGE_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationChatPhotoScalePercent = it) } }
            )
            if (hasCustomElementImageSizes) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { stateHolder.resetNotificationElementImageSizes() }) {
                        Text("Reset image sizes", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    }
                }
            }
        }
    }

    SettingSliderRow(
        title = "Notification item spacing",
        subtitle = "Vertical gap between notification rows inside the Notifications widget",
        value = settings.notificationItemSpacingDp,
        min = NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
        max = NotificationWidgetConfig.MAX_ITEM_SPACING_DP,
        step = NotificationWidgetConfig.ITEM_SPACING_STEP_DP,
        valueSuffix = "dp",
        onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_ITEM_SPACING_DP, NotificationWidgetConfig.MAX_ITEM_SPACING_DP, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationItemSpacingDp = it) } }
    )

    if (!settings.hideNotificationsBackground) {
        SettingSliderRow(
            title = "Notifications card padding",
            subtitle = "Inner padding around content inside the Notifications widget (0dp = flush edges)",
            value = settings.notificationCardPaddingDp,
            min = NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            max = NotificationWidgetConfig.MAX_CARD_PADDING_DP,
            step = NotificationWidgetConfig.CARD_PADDING_STEP_DP,
            valueSuffix = "dp",
            onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_CARD_PADDING_DP, NotificationWidgetConfig.MAX_CARD_PADDING_DP, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(notificationCardPaddingDp = it) } }
        )
    }

    Spacer(modifier = Modifier.height(6.dp))

    SettingToggleRow(
        title = "Hide Notifications outer background",
        subtitle = "Remove the outer Notifications widget frame & border so individual notification cards float cleanly over the wallpaper",
        checked = settings.hideNotificationsBackground,
        onCheckedChange = { stateHolder.updateSettings { copy(hideNotificationsBackground = it) } }
    )

    if (includeHeaderToggle) {
        Spacer(modifier = Modifier.height(4.dp))
        SettingToggleRow(
            title = "Show Notifications header bar",
            subtitle = "Display the Notifications (count), History, Clear all, and collapse toggle bar",
            checked = settings.showNotificationsHeader,
            onCheckedChange = { stateHolder.setShowNotificationsHeader(it) }
        )
    }
}
