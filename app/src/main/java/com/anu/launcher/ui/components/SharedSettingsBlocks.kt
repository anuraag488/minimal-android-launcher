package com.anu.launcher.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.FloatingSearchGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.data.moveFloatingSearchButtonOrder

/**
 * Shared Notification swipe, default snooze duration, appearance preview/controls,
 * and history retention UI used across both Smart Hub and Standalone Notifications dialogs.
 */
@Composable
internal fun SharedNotificationSwipeSnoozeAndHistoryControls(
    settings: LauncherSettings,
    stateHolder: LauncherStateHolder,
    onOpenPreviewStudio: () -> Unit,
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
        onOpenPreviewStudio = onOpenPreviewStudio
    )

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
        tint = palette.primary,
        onClick = onOpenNotificationHistory
    )
}

/**
 * Shared App Drawer layout, column count, control bar, A–Z rail/pad, sections, and
 * hide-home-apps defaults shared between Smart Hub and Standalone App Drawer config sheets.
 */
@Composable
internal fun SharedAppDrawerDefaultControls(
    settings: LauncherSettings,
    stateHolder: LauncherStateHolder,
    labelSuffix: String = "",
    showSmartHubHeightSlider: Boolean = false
) {
    val palette = LocalLauncherPalette.current

    Text(
        text = "Applies across main App Drawer, Smart Hub App Drawer, and App Drawer widgets (saves immediately)",
        style = MaterialTheme.typography.labelSmall,
        color = palette.primary
    )

    StandaloneChoiceRow(
        title = "Layout style$labelSuffix",
        selected = settings.drawerLayoutStyle,
        options = listOf(
            DrawerLayoutStyle.ICON_GRID to DrawerLayoutStyle.ICON_GRID.label,
            DrawerLayoutStyle.COMPACT_CHIPS to DrawerLayoutStyle.COMPACT_CHIPS.label
        ),
        onSelect = { stateHolder.updateSettings { copy(drawerLayoutStyle = it) } }
    )

    StandaloneChoiceRow(
        title = "Grid columns$labelSuffix",
        selected = settings.drawerColumns,
        options = (HomeGridConfig.MIN_DRAWER_COLUMNS..HomeGridConfig.MAX_DRAWER_COLUMNS).map { it to "$it" },
        onSelect = { stateHolder.setDrawerColumns(it) }
    )

    SettingToggleRow(
        title = "Show control bar$labelSuffix",
        subtitle = "Display Search, Sort, Filter & Menu controls in App Drawer",
        checked = settings.showDrawerBottomBar,
        onCheckedChange = { stateHolder.updateSettings { copy(showDrawerBottomBar = it) } }
    )

    if (settings.showDrawerBottomBar) {
        StandaloneChoiceRow(
            title = "Search & bar position$labelSuffix",
            selected = settings.drawerSearchBarPosition,
            options = listOf(
                DrawerSearchBarPosition.TOP to DrawerSearchBarPosition.TOP.label,
                DrawerSearchBarPosition.BOTTOM to DrawerSearchBarPosition.BOTTOM.label
            ),
            onSelect = { stateHolder.updateSettings { copy(drawerSearchBarPosition = it) } }
        )
    }

    StandaloneChoiceRow(
        title = "A–Z fast-scroll rail / pad$labelSuffix",
        selected = settings.drawerAzRailPosition,
        options = DrawerAzRailPosition.entries.map { it to it.label },
        onSelect = { stateHolder.updateSettings { copy(drawerAzRailPosition = it) } }
    )

    SettingToggleRow(
        title = "Show section headers$labelSuffix",
        subtitle = "Display Pinned, Folders, Most Used & All Apps headers",
        checked = settings.showDrawerSections,
        onCheckedChange = { stateHolder.updateSettings { copy(showDrawerSections = it) } }
    )

    SettingToggleRow(
        title = "Hide Home screen apps$labelSuffix",
        subtitle = "Hide apps already placed on Home from App Drawer",
        checked = settings.hideHomeAppsInDrawer,
        onCheckedChange = { stateHolder.updateSettings { copy(hideHomeAppsInDrawer = it) } }
    )

    if (showSmartHubHeightSlider) {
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
    }
}

/**
 * Shared Floating Search position selector, gesture rows, optional accessibility status banner,
 * and action button order controls shared between Smart Hub Settings and Hub Config dialog.
 */
@Composable
internal fun SharedFloatingSearchControls(
    settings: LauncherSettings,
    stateHolder: LauncherStateHolder,
    forceShowGestures: Boolean = false,
    compactPositionButtons: Boolean = false,
    showLockAccessibilityStatus: Boolean = false,
    hasLockAccessibility: Boolean = false,
    onOpenAccessibilitySettings: (() -> Unit)? = null,
    showSlideTip: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val posCorner = if (compactPositionButtons) 10.dp else 12.dp
    val posTextStyle = if (compactPositionButtons) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        NotificationCardSearchPosition.entries.forEach { pos ->
            val isSelected = pos == settings.notificationCardSearchPosition
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(posCorner))
                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.primary else palette.borderSubtle,
                        shape = RoundedCornerShape(posCorner)
                    )
                    .clickable { stateHolder.updateSettings { copy(notificationCardSearchPosition = pos) } }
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
                    style = posTextStyle,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                    maxLines = 1
                )
            }
        }
    }

    if (settings.notificationCardSearchPosition != NotificationCardSearchPosition.OFF || forceShowGestures) {
        if (!compactPositionButtons) {
            Spacer(modifier = Modifier.height(8.dp))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.cardSurfaceSubtle)
                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Floating Search gestures",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary
            )
            val tapOptions = remember {
                listOf(
                    FloatingSearchGestureAction.OFF,
                    FloatingSearchGestureAction.OPEN_DRAWER,
                    FloatingSearchGestureAction.OPEN_SEARCH,
                    FloatingSearchGestureAction.EXPAND_ACTIONS,
                    FloatingSearchGestureAction.LOCK_SCREEN
                )
            }
            val dragOrHoldOptions = remember { FloatingSearchGestureAction.entries }

            FloatingSearchGestureRow(
                label = "Tap",
                selected = settings.floatingSearchTapAction,
                options = tapOptions,
                onSelect = { stateHolder.updateSettings { copy(floatingSearchTapAction = it) } }
            )
            FloatingSearchGestureRow(
                label = "Long press",
                selected = settings.floatingSearchLongPressAction,
                options = dragOrHoldOptions,
                onSelect = { stateHolder.updateSettings { copy(floatingSearchLongPressAction = it) } }
            )
            FloatingSearchGestureRow(
                label = "Swipe up",
                selected = settings.floatingSearchSwipeUpAction,
                options = dragOrHoldOptions,
                onSelect = { stateHolder.updateSettings { copy(floatingSearchSwipeUpAction = it) } }
            )
            FloatingSearchGestureRow(
                label = "Slide left / right",
                selected = settings.floatingSearchSlideAction,
                options = dragOrHoldOptions,
                onSelect = { stateHolder.updateSettings { copy(floatingSearchSlideAction = it) } }
            )

            if (showLockAccessibilityStatus && onOpenAccessibilitySettings != null) {
                val floatingUsesLock = settings.floatingSearchTapAction == FloatingSearchGestureAction.LOCK_SCREEN ||
                    settings.floatingSearchLongPressAction == FloatingSearchGestureAction.LOCK_SCREEN ||
                    settings.floatingSearchSwipeUpAction == FloatingSearchGestureAction.LOCK_SCREEN ||
                    settings.floatingSearchSlideAction == FloatingSearchGestureAction.LOCK_SCREEN
                if (floatingUsesLock) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (hasLockAccessibility) palette.cardSurfaceElevated else palette.warningContainer)
                            .border(
                                width = 0.75.dp,
                                color = if (hasLockAccessibility) palette.borderSubtle else palette.warning.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable(onClick = onOpenAccessibilitySettings)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(if (hasLockAccessibility) R.drawable.ic_check else R.drawable.ic_lock),
                            contentDescription = null,
                            tint = if (hasLockAccessibility) palette.secondary else palette.warning,
                            modifier = Modifier.size(15.dp)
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
            }

            if (showSlideTip) {
                Text(
                    text = "Tip: With Slide set to Actions, keep holding as you slide across Sort, Filter & 3-Dot Menu and lift on a button to open it directly.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textHint
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Action buttons order (left → right)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary
            )
            val orderedExtraButtons = remember(settings.floatingSearchButtonOrder) {
                FloatingSearchExtraButton.sanitizeOrder(settings.floatingSearchButtonOrder)
            }
            orderedExtraButtons.forEachIndexed { idx, btn ->
                val btnIconRes = when (btn) {
                    FloatingSearchExtraButton.SORT -> R.drawable.ic_sort
                    FloatingSearchExtraButton.FILTER -> R.drawable.ic_filter_list
                    FloatingSearchExtraButton.MENU -> R.drawable.ic_more_vert
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(btnIconRes),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${idx + 1}. ${btn.label}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { stateHolder.moveFloatingSearchButtonOrder(btn, -1) },
                        enabled = idx > 0,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_up),
                            contentDescription = "Move ${btn.label} left",
                            tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    IconButton(
                        onClick = { stateHolder.moveFloatingSearchButtonOrder(btn, +1) },
                        enabled = idx < orderedExtraButtons.lastIndex,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_down),
                            contentDescription = "Move ${btn.label} right",
                            tint = if (idx < orderedExtraButtons.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FloatingSearchGestureRow(
    label: String,
    selected: FloatingSearchGestureAction,
    options: List<FloatingSearchGestureAction>,
    onSelect: (FloatingSearchGestureAction) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { opt ->
                val isSel = opt == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSel) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSel) 1.25.dp else 0.75.dp,
                            color = if (isSel) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelect(opt) }
                        .padding(vertical = 6.dp, horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = opt.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSel) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
