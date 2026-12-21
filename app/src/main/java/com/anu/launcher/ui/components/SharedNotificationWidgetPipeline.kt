package com.anu.launcher.ui.components

import androidx.compose.runtime.Immutable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem

/**
 * Resolved notification display pipeline shared by both Smart Hub Notifications built-in
 * instances and standalone Home Screen Notifications widgets.
 */
internal data class ResolvedNotificationWidgetState(
    val effectiveBehavior: SmartHubBehaviorConfig,
    val containerNotifications: List<ActiveNotificationItem>,
    val groupedSlots: List<NotificationDisplaySlot>,
    val truncatedCount: Int,
    val clearableCount: Int,
    val unseenCount: Int,
    val onClear: () -> Unit
)

internal fun resolveNotificationWidgetState(
    notifications: List<ActiveNotificationItem>,
    baseBehavior: SmartHubBehaviorConfig,
    showHeader: Boolean,
    hideBackground: Boolean = baseBehavior.hideBackground,
    pinAtTop: Boolean = baseBehavior.pinNotificationsAtTop,
    groupByApp: Boolean,
    maxVisibleCount: Int,
    includePackages: List<String>,
    excludePackages: List<String>,
    onDismissNotification: (String) -> Unit,
    onClearAllClearable: () -> Unit
): ResolvedNotificationWidgetState {
    val clampedMaxVis = maxVisibleCount.coerceIn(
        NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
        NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
    )
    val includeSet = includePackages.toSet()
    val excludeSet = excludePackages.toSet()
    val containerNotifications = if (includeSet.isEmpty() && excludeSet.isEmpty()) {
        notifications
    } else {
        notifications.filter { n ->
            val included = includeSet.isEmpty() || n.packageName in includeSet || n.isRuleForceIncluded
            val excluded = n.packageName in excludeSet && !n.isRuleForceIncluded
            included && !excluded
        }
    }
    val clearableKeys = containerNotifications
        .filter { it.isClearable && !it.isMedia && !it.isOngoing }
        .map { it.key }
    val hasPackageFilter = includeSet.isNotEmpty() || excludeSet.isNotEmpty()
    val displayed = if (clampedMaxVis > 0 && containerNotifications.size > clampedMaxVis) {
        containerNotifications.take(clampedMaxVis)
    } else {
        containerNotifications
    }
    val groupedSlots = if (!groupByApp) {
        displayed.map { NotificationDisplaySlot.Single(it) }
    } else {
        buildNotificationDisplaySlots(displayed)
    }
    val effectiveBehavior = baseBehavior.copy(
        showNotifications = true,
        pinNotificationsAtTop = pinAtTop,
        showNotificationsHeader = showHeader,
        hideBackground = hideBackground,
        includePackages = includePackages,
        excludePackages = excludePackages,
        groupNotificationsByApp = groupByApp,
        maxVisibleCount = clampedMaxVis
    )
    return ResolvedNotificationWidgetState(
        effectiveBehavior = effectiveBehavior,
        containerNotifications = containerNotifications,
        groupedSlots = groupedSlots,
        truncatedCount = (containerNotifications.size - displayed.size).coerceAtLeast(0),
        clearableCount = clearableKeys.size,
        unseenCount = containerNotifications.count { !NotificationUiRuntimeStore.isNotificationSeen(it) },
        onClear = {
            if (hasPackageFilter) {
                clearableKeys.forEach(onDismissNotification)
            } else {
                onClearAllClearable()
            }
        }
    )
}

/**
 * Marks currently visible notifications (single items + items inside expanded app groups)
 * as seen in [NotificationUiRuntimeStore].
 */
internal fun collectVisibleNotificationSlotItems(
    runtimeKey: String,
    groupedSlots: List<NotificationDisplaySlot>
): List<ActiveNotificationItem> = buildList {
    groupedSlots.forEach { slot ->
        when (slot) {
            is NotificationDisplaySlot.Single -> add(slot.item)
            is NotificationDisplaySlot.AppGroup -> {
                if (NotificationUiRuntimeStore.isAppGroupExpanded(runtimeKey, slot.packageName)) {
                    addAll(slot.items)
                }
            }
        }
    }
}

/**
 * Shared auto-collapse lifecycle effect: collapses on launcher stop and registers the
 * Back-handler collapse controller in [NotificationUiRuntimeStore].
 */
@Composable
internal fun NotificationAutoCollapseEffect(
    controllerKey: String,
    enabled: Boolean,
    isLauncherStarted: Boolean,
    isExpanded: () -> Boolean,
    onCollapse: () -> Unit
) {
    val latestIsExpanded by rememberUpdatedState(isExpanded)
    val latestOnCollapse by rememberUpdatedState(onCollapse)

    LaunchedEffect(isLauncherStarted, enabled) {
        if (!isLauncherStarted && enabled) {
            latestOnCollapse()
        }
    }

    DisposableEffect(controllerKey, enabled) {
        if (enabled) {
            NotificationUiRuntimeStore.registerAutoCollapseController(
                key = controllerKey,
                isExpanded = { latestIsExpanded() },
                collapse = { latestOnCollapse() }
            )
        } else {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(controllerKey)
        }
        onDispose {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(controllerKey)
        }
    }
}
