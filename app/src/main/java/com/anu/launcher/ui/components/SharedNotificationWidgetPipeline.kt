package com.anu.launcher.ui.components

import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem

/**
 * Resolved notification display pipeline for Home Screen Notifications widgets.
 */
internal data class ResolvedNotificationWidgetState(
    val effectiveBehavior: NotificationWidgetBehavior,
    val containerNotifications: List<ActiveNotificationItem>,
    val groupedSlots: List<NotificationDisplaySlot>,
    val truncatedCount: Int,
    val clearableCount: Int,
    val unseenCount: Int,
    val onClear: () -> Unit
)

internal fun resolveNotificationWidgetState(
    notifications: List<ActiveNotificationItem>,
    baseBehavior: NotificationWidgetBehavior,
    showHeader: Boolean,
    hideBackground: Boolean = baseBehavior.hideBackground,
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
