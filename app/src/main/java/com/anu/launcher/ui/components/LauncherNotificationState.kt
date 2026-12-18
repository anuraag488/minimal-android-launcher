package com.anu.launcher.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationRuleEngine
import kotlinx.coroutines.delay

/**
 * Stable runtime holder for live notification state, isolated from [LauncherRoot] so high-frequency
 * notification updates (e.g. download progress bars, media playback updates, chat messages) only
 * recompose the specific widgets/dialogs that display them.
 */
@Stable
class LauncherNotificationState(
    initialAllActive: List<ActiveNotificationItem> = emptyList(),
    initialVisible: List<ActiveNotificationItem> = emptyList(),
    initialHiddenOngoingCount: Int = 0,
    initialHasAccess: Boolean = false,
    initialNotifiedAppKeys: List<String> = emptyList(),
    initialBadgesByPackage: Map<String, NotificationBadgeInfo> = emptyMap()
) {
    var allActive by mutableStateOf(initialAllActive)
        internal set
    var visible by mutableStateOf(initialVisible)
        internal set
    var hiddenOngoingCount by mutableIntStateOf(initialHiddenOngoingCount)
        internal set
    var hasNotificationAccess by mutableStateOf(initialHasAccess)
        internal set
    var notifiedAppKeys by mutableStateOf(initialNotifiedAppKeys)
        internal set
    var badgesByPackage by mutableStateOf(initialBadgesByPackage)
        internal set
}

val LocalLauncherNotificationState = staticCompositionLocalOf { LauncherNotificationState() }

private fun computeVisibleNotifications(
    activeNotifications: List<ActiveNotificationItem>,
    hideOngoingNotifications: Boolean,
    rules: List<NotificationRule>
): List<ActiveNotificationItem> {
    val decorated = if (rules.isEmpty()) {
        activeNotifications
    } else {
        val nowMs = System.currentTimeMillis()
        activeNotifications.map { notif ->
            val eval = NotificationRuleEngine.evaluateDisplay(
                notification = notif,
                rules = rules,
                nowMillis = nowMs
            )
            notif.copy(
                isRulePinned = eval.isPinned,
                ruleHighlightColorArgb = eval.highlightColorArgb,
                isRuleForceIncluded = eval.forceIncludeInCard
            )
        }
    }
    val filtered = if (hideOngoingNotifications) {
        decorated.filter {
            it.isMedia || (it.isClearable && !it.isOngoing) || it.isRuleForceIncluded
        }
    } else {
        decorated
    }
    return filtered.sortedWith(
        compareByDescending<ActiveNotificationItem> { it.isRulePinned }
            .thenByDescending { it.isMedia }
            .thenByDescending { it.postTime }
    )
}

private fun computeNotificationBadges(
    visibleNotifications: List<ActiveNotificationItem>,
    showNotificationBadges: Boolean
): Map<String, NotificationBadgeInfo> {
    if (!showNotificationBadges || visibleNotifications.isEmpty()) {
        return emptyMap()
    }
    val grouped = LinkedHashMap<String, NotificationBadgeInfo>()
    visibleNotifications.forEach { notif ->
        val unseen = !NotificationUiRuntimeStore.isNotificationSeen(notif)
        val prev = grouped[notif.packageName]
        grouped[notif.packageName] = if (prev == null) {
            NotificationBadgeInfo(count = 1, hasUnseen = unseen)
        } else {
            NotificationBadgeInfo(count = prev.count + 1, hasUnseen = prev.hasUnseen || unseen)
        }
    }
    return grouped
}

@Composable
fun rememberLauncherNotificationState(
    context: Context,
    initialHideOngoing: Boolean,
    initialRules: List<NotificationRule>,
    initialShowBadges: Boolean,
    initialAllApps: List<AppInfo>
): LauncherNotificationState = remember(context) {
    val initialActive = NotificationHub.notifications.value
    val initialVisible = computeVisibleNotifications(initialActive, initialHideOngoing, initialRules)
    LauncherNotificationState(
        initialAllActive = initialActive,
        initialVisible = initialVisible,
        initialHiddenOngoingCount = (initialActive.size - initialVisible.size).coerceAtLeast(0),
        initialHasAccess = NotificationHub.hasNotificationAccess(context),
        initialNotifiedAppKeys = computeNotifiedAppKeys(initialVisible, initialAllApps),
        initialBadgesByPackage = computeNotificationBadges(initialVisible, initialShowBadges)
    )
}

/**
 * Isolated collector & derivation effect for [LauncherNotificationState].
 * Keeps [NotificationHub.notifications] collection and snooze/rule-window timers out of
 * [com.anu.launcher.LauncherRoot] so notification churn never triggers root recomposition.
 */
@Composable
fun LauncherNotificationSyncEffect(
    notificationState: LauncherNotificationState,
    context: Context,
    isActivityStarted: Boolean,
    resumeTick: Int,
    hideOngoingNotifications: Boolean,
    showNotificationBadges: Boolean,
    notificationRules: List<NotificationRule>,
    allApps: List<AppInfo>
) {
    val latestHideOngoing = rememberUpdatedState(hideOngoingNotifications)
    val latestShowBadges = rememberUpdatedState(showNotificationBadges)
    val latestRules = rememberUpdatedState(notificationRules)
    val latestAllApps = rememberUpdatedState(allApps)
    val latestResumeTick = rememberUpdatedState(resumeTick)
    var ruleTimeWindowTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(notificationState, context) {
        NotificationHub.notifications.collect { incoming ->
            notificationState.allActive = incoming
            val hasAccess = NotificationHub.hasNotificationAccess(context)
            if (notificationState.hasNotificationAccess != hasAccess) {
                notificationState.hasNotificationAccess = hasAccess
            }
            NotificationSnoozeStore.ensureLoadedAsync(context)
            NotificationSnoozeStore.pruneExpiredOrReappeared(
                activeKeys = incoming.mapTo(HashSet()) { it.key },
                context = context
            )
        }
    }

    LaunchedEffect(notificationState, context, resumeTick) {
        val hasAccess = NotificationHub.hasNotificationAccess(context)
        if (notificationState.hasNotificationAccess != hasAccess) {
            notificationState.hasNotificationAccess = hasAccess
        }
    }

    LaunchedEffect(isActivityStarted, NotificationSnoozeStore.entries.size) {
        if (!isActivityStarted || NotificationSnoozeStore.entries.isEmpty()) return@LaunchedEffect
        NotificationSnoozeStore.pruneExpiredOrReappeared(
            activeKeys = NotificationHub.notifications.value.mapTo(HashSet()) { it.key },
            context = context
        )
        while (NotificationSnoozeStore.entries.isNotEmpty()) {
            delay(15_000L)
            NotificationSnoozeStore.pruneExpiredOrReappeared(
                activeKeys = NotificationHub.notifications.value.mapTo(HashSet()) { it.key },
                context = context
            )
        }
    }

    LaunchedEffect(isActivityStarted, notificationRules, ruleTimeWindowTick) {
        if (!isActivityStarted) return@LaunchedEffect
        val waitMs = NotificationRuleEngine.nextTimeWindowBoundaryDelayMillis(notificationRules)
            ?: return@LaunchedEffect
        delay(waitMs + 500L)
        if (isActivityStarted) {
            ruleTimeWindowTick++
        }
    }

    LaunchedEffect(notificationState) {
        snapshotFlow {
            // Observe resumeTick & ruleTimeWindowTick so time-windowed rules re-evaluate on resume/boundary
            latestResumeTick.value
            ruleTimeWindowTick
            val active = notificationState.allActive
            val sorted = computeVisibleNotifications(
                activeNotifications = active,
                hideOngoingNotifications = latestHideOngoing.value,
                rules = latestRules.value
            )
            sorted to (active.size - sorted.size).coerceAtLeast(0)
        }.collect { (sorted, hiddenCount) ->
            if (notificationState.visible != sorted) {
                notificationState.visible = sorted
            }
            if (notificationState.hiddenOngoingCount != hiddenCount) {
                notificationState.hiddenOngoingCount = hiddenCount
            }
            NotificationUiRuntimeStore.pruneSeenNotifications(sorted)
        }
    }

    LaunchedEffect(notificationState) {
        snapshotFlow {
            computeNotifiedAppKeys(notificationState.visible, latestAllApps.value)
        }.collect { nextKeys ->
            if (notificationState.notifiedAppKeys != nextKeys) {
                notificationState.notifiedAppKeys = nextKeys
            }
        }
    }

    LaunchedEffect(notificationState) {
        snapshotFlow {
            computeNotificationBadges(notificationState.visible, latestShowBadges.value)
        }.collect { nextBadges ->
            if (notificationState.badgesByPackage != nextBadges) {
                notificationState.badgesByPackage = nextBadges
            }
        }
    }
}
