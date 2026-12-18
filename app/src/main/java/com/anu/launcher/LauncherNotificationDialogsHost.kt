package com.anu.launcher

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.anu.launcher.ui.components.NotificationCardContainersSheetDialog
import com.anu.launcher.ui.components.SnoozedNotificationsSheetDialog
import com.anu.launcher.ui.components.LocalNotifiedAppKeys
import com.anu.launcher.ui.components.NotificationSnoozeStore
import com.anu.launcher.ui.components.AppDrawerWidgetConfigDialog
import com.anu.launcher.ui.components.NotificationCardHubConfigDialog
import com.anu.launcher.ui.components.NotificationsWidgetConfigDialog
import com.anu.launcher.ui.components.NotificationCardContainerEditorDialog
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.AllNotificationsSheetDialog
import com.anu.launcher.ui.components.AppNotificationsPreviewDialog
import com.anu.launcher.ui.components.DrawerItemPickerDialog
import com.anu.launcher.ui.components.LauncherLogViewerDialog
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.NotificationRuleEditorSheetDialog
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.components.NotificationHistoryDialog
import com.anu.launcher.ui.components.NotificationRulesSheetDialog
import com.anu.launcher.ui.components.SmartHubAppDrawerSettingsDialog
import com.anu.launcher.ui.components.SmartHubNotificationsSettingsDialog
import com.anu.launcher.ui.components.SmartHubWeatherCalendarSettingsDialog

@Composable
internal fun LauncherNotificationsAndRulesDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    hasNotificationAccess: Boolean,
    allActiveNotifications: List<ActiveNotificationItem>,
    visibleNotifications: List<ActiveNotificationItem>,
    callbacks: LauncherActivityCallbacks
) {
    val hasAnyOpen = ui.appNotificationDialogTarget != null ||
        ui.isAllNotificationsDialogOpen ||
        ui.isNotificationHistoryOpen ||
        ui.isLogViewerOpen ||
        ui.isNotificationRulesOpen ||
        ui.notificationRuleEditorSeed != null ||
        ui.isSnoozedQueueOpen
    if (!hasAnyOpen) return
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val handleSnoozeNotification: (String, Int) -> Unit = { key, mins ->
        val targetNotif = allActiveNotifications.firstOrNull { it.key == key }
        val ok = NotificationHub.snooze(key, mins.toLong() * 60_000L)
        if (ok) {
            if (targetNotif != null) {
                NotificationSnoozeStore.recordSnooze(targetNotif, mins, context)
            }
            callbacks.onShowToast("Snoozed for ${NotificationWidgetConfig.formatSnoozeLabel(mins)}")
        } else {
            callbacks.onShowToast("Unable to snooze notification")
        }
    }

    ui.appNotificationDialogTarget?.let { targetApp ->
        val appNotifications = remember(visibleNotifications, targetApp.packageName) {
            visibleNotifications.filter { it.packageName == targetApp.packageName }
        }
        AppNotificationsPreviewDialog(
            app = targetApp,
            notifications = appNotifications,
            iconShape = launcherState.settings.iconShape,
            swipeLeftAction = launcherState.settings.notificationSwipeLeftAction,
            swipeRightAction = launcherState.settings.notificationSwipeRightAction,
            defaultSnoozeMinutes = launcherState.settings.notificationSnoozeMinutes,
            showCloseButton = launcherState.settings.showNotificationCloseButton,
            closeButtonOnLeft = launcherState.settings.notificationCloseButtonOnLeft,
            cornerRadiusDp = launcherState.settings.notificationCornerRadiusDp,
            onDismiss = {
                NotificationUiRuntimeStore.markNotificationsSeen(appNotifications)
                ui.appNotificationDialogTarget = null
            },
            onLaunchApp = {
                ui.appNotificationDialogTarget = null
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordAppLaunch(targetApp.key)
                callbacks.onLaunchApp(targetApp)
            },
            onOpenNotification = { notif ->
                ui.appNotificationDialogTarget = null
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                callbacks.onOpenNotification(notif)
            },
            onTriggerAction = callbacks.onTriggerNotificationAction,
            onSendDirectReply = callbacks.onSendDirectReply,
            onDismissNotification = { key -> NotificationHub.dismiss(key) },
            onSnoozeNotification = handleSnoozeNotification,
            onClearAllForApp = {
                appNotifications
                    .filter { it.isClearable && !it.isMedia && !it.isOngoing }
                    .forEach { NotificationHub.dismiss(it.key) }
            },
            onCreateRuleFromNotification = { notif ->
                ui.appNotificationDialogTarget = null
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed(fromNotification = notif)
            }
        )
    }

    if (ui.isAllNotificationsDialogOpen) {
        AllNotificationsSheetDialog(
            notifications = visibleNotifications,
            hasNotificationAccess = hasNotificationAccess,
            swipeLeftAction = launcherState.settings.notificationSwipeLeftAction,
            swipeRightAction = launcherState.settings.notificationSwipeRightAction,
            defaultSnoozeMinutes = launcherState.settings.notificationSnoozeMinutes,
            showCloseButton = launcherState.settings.showNotificationCloseButton,
            closeButtonOnLeft = launcherState.settings.notificationCloseButtonOnLeft,
            cornerRadiusDp = launcherState.settings.notificationCornerRadiusDp,
            onDismiss = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.isAllNotificationsDialogOpen = false
            },
            onRequestNotificationAccess = {
                ui.isAllNotificationsDialogOpen = false
                callbacks.onOpenNotificationAccessSettings()
            },
            onOpenNotification = { notif ->
                NotificationUiRuntimeStore.markNotificationsSeen(listOf(notif))
                ui.isAllNotificationsDialogOpen = false
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                callbacks.onOpenNotification(notif)
            },
            onTriggerAction = callbacks.onTriggerNotificationAction,
            onSendDirectReply = callbacks.onSendDirectReply,
            onDismissNotification = { key -> NotificationHub.dismiss(key) },
            onSnoozeNotification = handleSnoozeNotification,
            onClearAllClearable = { NotificationHub.clearAllClearable() },
            onCreateRuleFromNotification = { notif ->
                ui.isAllNotificationsDialogOpen = false
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed(fromNotification = notif)
            },
            onOpenNotificationHistory = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.isAllNotificationsDialogOpen = false
                ui.isNotificationHistoryOpen = true
            },
            onOpenNotificationRules = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.isAllNotificationsDialogOpen = false
                ui.isNotificationRulesOpen = true
            },
            onOpenNotificationSettings = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.isAllNotificationsDialogOpen = false
                ui.openSettings(LauncherSettingsSection.NOTIFICATIONS)
            }
        )
    }

    if (ui.isNotificationHistoryOpen) {
        LaunchedEffect(Unit) {
            NotificationHistoryStore.ensureLoadedAsync(context)
        }
        val historyEntries by NotificationHistoryStore.entries.collectAsState()
        NotificationHistoryDialog(
            entries = historyEntries,
            historyEnabled = launcherState.settings.notificationHistoryEnabled,
            appIconByPackage = appIconByPackage,
            onDismiss = { ui.isNotificationHistoryOpen = false },
            onOpenAppPackage = { pkg ->
                val app = appsByKey.values.firstOrNull { it.packageName == pkg }
                if (app != null) {
                    stateHolder.recordAppLaunch(app.key)
                    callbacks.onLaunchApp(app)
                } else {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                    if (launchIntent != null) {
                        runCatching { context.startActivity(launchIntent) }
                    } else {
                        callbacks.onShowToast("App not installed")
                    }
                }
            },
            onCreateRuleFromEntry = { entry ->
                ui.isNotificationHistoryOpen = false
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed(fromHistoryEntry = entry)
            },
            onDeleteEntry = { entryId ->
                NotificationHistoryStore.deleteEntry(context, entryId)
            },
            onClearAll = {
                NotificationHistoryStore.clearAll(context)
                callbacks.onShowToast("Notification history cleared")
            },
            onCopiedToast = { msg -> callbacks.onShowToast(msg) }
        )
    }

    if (ui.isLogViewerOpen) {
        LauncherLogViewerDialog(
            verboseLoggingEnabled = launcherState.settings.enableDebugLogging,
            onExportDebugLogs = callbacks.onExportDebugLogs,
            onShowToast = callbacks.onShowToast,
            onDismiss = { ui.isLogViewerOpen = false }
        )
    }

    if (ui.isNotificationRulesOpen) {
        NotificationRulesSheetDialog(
            rules = launcherState.notificationRules,
            onDismiss = { ui.isNotificationRulesOpen = false },
            onCreateRule = {
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed()
            },
            onEditRule = { rule ->
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed(existingRule = rule)
            },
            onToggleRule = { ruleId, enabled ->
                stateHolder.toggleNotificationRuleEnabled(ruleId, enabled)
            },
            onDeleteRule = { ruleId ->
                stateHolder.deleteNotificationRule(ruleId)
                callbacks.onShowToast("Rule deleted")
            }
        )
    }

    ui.notificationRuleEditorSeed?.let { seed ->
        NotificationRuleEditorSheetDialog(
            seed = seed,
            allApps = ui.allApps,
            activeNotifications = allActiveNotifications,
            onDismiss = { ui.notificationRuleEditorSeed = null },
            onSave = { savedRule ->
                stateHolder.addOrUpdateNotificationRule(savedRule)
                ui.notificationRuleEditorSeed = null
                callbacks.onShowToast("Saved rule '${savedRule.name}'")
            }
        )
    }

    if (ui.isSnoozedQueueOpen) {
        LaunchedEffect(Unit) {
            NotificationSnoozeStore.ensureLoadedAsync(context)
        }
        SnoozedNotificationsSheetDialog(
            entries = NotificationSnoozeStore.entries.toList(),
            appIconByPackage = appIconByPackage,
            onDismiss = { ui.isSnoozedQueueOpen = false },
            onRestoreNow = { entry ->
                val ok = NotificationHub.unsnoozeNow(entry.key)
                NotificationSnoozeStore.removeByKey(entry.key, context)
                callbacks.onShowToast(
                    if (ok) "Restoring '${entry.appName}' notification"
                    else "Removed from snoozed queue"
                )
            },
            onOpenAppPackage = { pkg ->
                val app = appsByKey.values.firstOrNull { it.packageName == pkg }
                if (app != null) {
                    stateHolder.recordAppLaunch(app.key)
                    callbacks.onLaunchApp(app)
                } else {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                    if (launchIntent != null) {
                        runCatching { context.startActivity(launchIntent) }
                    }
                }
            },
            onRemoveEntry = { key ->
                NotificationSnoozeStore.removeByKey(key, context)
            }
        )
    }
}

@Composable
internal fun LauncherSmartHubContainersManagerHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    callbacks: LauncherActivityCallbacks
) {
    if (!ui.isNotificationContainersOpen) return
    val launcherState = stateHolder.state
    if (ui.isNotificationContainersOpen) {
        val allHubCards = remember(launcherState.pages) {
            launcherState.pages.flatMap { p -> p.items.filterIsInstance<HomeItem.NotificationCard>() }
        }
        val scopedHubCard = ui.notificationContainersTargetCardId
            ?.let { targetId -> allHubCards.firstOrNull { it.id == targetId } }
            ?.takeIf { it.hasCustomOverrides || allHubCards.size > 1 }
        val effShowWc = if (scopedHubCard != null) {
            scopedHubCard.showWeatherCalendarOverride ?: launcherState.settings.showWeatherCalendarCard
        } else {
            launcherState.settings.showWeatherCalendarCard
        }
        val effShowNotif = if (scopedHubCard != null) {
            scopedHubCard.showNotificationsOverride ?: launcherState.settings.showNotificationsInNotificationCard
        } else {
            launcherState.settings.showNotificationsInNotificationCard
        }
        val effShowAppDrawer = if (scopedHubCard != null) {
            scopedHubCard.showAppDrawerOverride ?: launcherState.settings.showAppDrawerInSmartHub
        } else {
            launcherState.settings.showAppDrawerInSmartHub
        }
        val effPinWc = if (scopedHubCard != null) {
            scopedHubCard.pinWeatherCalendarOverride ?: launcherState.settings.pinWeatherCalendarInNotificationCard
        } else {
            launcherState.settings.pinWeatherCalendarInNotificationCard
        }
        val effPinNotif = if (scopedHubCard != null) {
            scopedHubCard.pinNotificationsOverride ?: launcherState.settings.pinNotificationsInSmartHub
        } else {
            launcherState.settings.pinNotificationsInSmartHub
        }
        val effShowHeader = if (scopedHubCard != null) {
            scopedHubCard.showCardHeaderOverride ?: launcherState.settings.showNotificationCardHeader
        } else {
            launcherState.settings.showNotificationCardHeader
        }
        val effIncludeCount = if (scopedHubCard != null) {
            (scopedHubCard.notificationIncludePackagesOverride ?: launcherState.settings.notificationIncludePackages).size
        } else {
            launcherState.settings.notificationIncludePackages.size
        }
        val effExcludeCount = if (scopedHubCard != null) {
            (scopedHubCard.notificationExcludePackagesOverride ?: launcherState.settings.notificationExcludePackages).size
        } else {
            launcherState.settings.notificationExcludePackages.size
        }
        val effSectionOrder = if (scopedHubCard != null) {
            scopedHubCard.sectionOrderOverride ?: launcherState.settings.smartHubSectionOrder
        } else {
            launcherState.settings.smartHubSectionOrder
        }
        val effEnabledContainerIds = remember(scopedHubCard, launcherState.notificationCardContainers) {
            if (scopedHubCard != null) {
                (scopedHubCard.enabledContainerIdsOverride
                    ?: launcherState.notificationCardContainers.filter { it.enabled }.map { it.id }).toSet()
            } else {
                emptySet()
            }
        }
        val effEnabledHubWidgetIds = remember(scopedHubCard, launcherState.smartHubWidgets) {
            if (scopedHubCard != null) {
                (scopedHubCard.enabledHubWidgetIdsOverride
                    ?: launcherState.smartHubWidgets.filter { it.enabled }.map { it.id }).toSet()
            } else {
                emptySet()
            }
        }
        val displayedContainers = remember(scopedHubCard, launcherState.notificationCardContainers, effEnabledContainerIds) {
            if (scopedHubCard != null) {
                launcherState.notificationCardContainers
                    .filter { it.id in effEnabledContainerIds }
                    .map { it.copy(enabled = true) }
            } else {
                launcherState.notificationCardContainers
            }
        }
        val reusableContainers = remember(scopedHubCard, launcherState.notificationCardContainers, effEnabledContainerIds) {
            if (scopedHubCard != null) {
                launcherState.notificationCardContainers.filter { c -> c.id !in effEnabledContainerIds }
            } else {
                emptyList()
            }
        }
        val displayedHubWidgets = remember(scopedHubCard, launcherState.smartHubWidgets, effEnabledHubWidgetIds) {
            if (scopedHubCard != null) {
                launcherState.smartHubWidgets
                    .filter { it.id in effEnabledHubWidgetIds }
                    .map { it.copy(enabled = true) }
            } else {
                launcherState.smartHubWidgets
            }
        }
        val reusableHubWidgets = remember(scopedHubCard, launcherState.smartHubWidgets, effEnabledHubWidgetIds) {
            if (scopedHubCard != null) {
                launcherState.smartHubWidgets.filter { hw -> hw.id !in effEnabledHubWidgetIds }
            } else {
                emptyList()
            }
        }

        NotificationCardContainersSheetDialog(
            containers = displayedContainers,
            hubWidgets = displayedHubWidgets,
            sectionOrder = effSectionOrder,
            showWeatherCalendar = effShowWc,
            showNotifications = effShowNotif,
            showAppDrawer = effShowAppDrawer,
            appDrawerHeightDp = launcherState.settings.smartHubAppDrawerHeightDp,
            pinWeatherCalendar = effPinWc,
            pinNotifications = effPinNotif,
            autoCollapseNotifications = launcherState.settings.autoCollapseEmptyNotifications && effShowHeader,
            notificationIncludeCount = effIncludeCount,
            notificationExcludeCount = effExcludeCount,
            sheetTitle = if (scopedHubCard != null) "This Smart Hub's Sections" else "Smart Hub Sections & Widgets",
            sheetSubtitle = if (scopedHubCard != null) {
                "Add, reorder & remove sections for this Smart Hub only"
            } else {
                "Add & reorder built-in widgets, containers & 3rd-party canvases"
            },
            perHubMode = scopedHubCard != null,
            reusableContainers = reusableContainers,
            reusableHubWidgets = reusableHubWidgets,
            onAttachExistingContainer = { cid ->
                if (scopedHubCard != null) {
                    val nextIds = (effEnabledContainerIds + cid).toList()
                    val nextOrder = scopedHubCard.sectionOrderOverride?.let { ord ->
                        (ord + SmartHubSectionKeys.forContainer(cid)).distinct()
                    }
                    stateHolder.applyPerHubOverrides(scopedHubCard, containerIds = nextIds, sectionOrder = nextOrder)
                }
            },
            onAttachExistingHubWidget = { wid ->
                if (scopedHubCard != null) {
                    val nextIds = (effEnabledHubWidgetIds + wid).toList()
                    val nextOrder = scopedHubCard.sectionOrderOverride?.let { ord ->
                        (ord + SmartHubSectionKeys.forWidget(wid)).distinct()
                    }
                    stateHolder.applyPerHubOverrides(scopedHubCard, hubWidgetIds = nextIds, sectionOrder = nextOrder)
                }
            },
            onToggleWeatherCalendar = { show ->
                if (scopedHubCard != null) {
                    stateHolder.applyPerHubOverrides(scopedHubCard, showWc = show)
                } else {
                    stateHolder.updateSettings { copy(showWeatherCalendarCard = show) }
                }
            },
            onToggleNotifications = { show ->
                if (scopedHubCard != null) {
                    stateHolder.applyPerHubOverrides(scopedHubCard, showNotif = show)
                } else {
                    stateHolder.updateSettings { copy(showNotificationsInNotificationCard = show) }
                }
            },
            onToggleAppDrawer = { show ->
                if (scopedHubCard != null) {
                    stateHolder.applyPerHubOverrides(scopedHubCard, showAppDrawer = show)
                } else {
                    stateHolder.updateSettings { copy(showAppDrawerInSmartHub = show) }
                }
            },
            onChangeAppDrawerHeight = { stateHolder.setSmartHubAppDrawerHeightDp(it) },
            onEditWeatherCalendar = { ui.openWeatherCalendarSectionSettings(scopedHubCard?.id) },
            onEditNotifications = { ui.openNotificationsSectionSettings(scopedHubCard?.id) },
            onEditAppDrawer = { ui.openAppDrawerSectionSettings(scopedHubCard?.id) },
            onMoveSection = { token, delta ->
                if (scopedHubCard != null) {
                    val sanitized = SmartHubSectionKeys.sanitizeOrder(
                        rawOrder = effSectionOrder,
                        containerIds = launcherState.notificationCardContainers.map { it.id },
                        widgetIds = launcherState.smartHubWidgets.map { it.id }
                    ).toMutableList()
                    fun isVisibleHere(tok: String): Boolean = when {
                        tok == SmartHubSectionKeys.WEATHER_CALENDAR -> effShowWc
                        tok == SmartHubSectionKeys.NOTIFICATIONS -> effShowNotif
                        tok == SmartHubSectionKeys.APP_DRAWER -> effShowAppDrawer
                        SmartHubSectionKeys.containerIdFrom(tok) != null ->
                            SmartHubSectionKeys.containerIdFrom(tok) in effEnabledContainerIds
                        SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                            SmartHubSectionKeys.widgetIdFrom(tok) in effEnabledHubWidgetIds
                        else -> false
                    }
                    val idx = sanitized.indexOf(token)
                    if (idx >= 0 && delta != 0) {
                        val step = if (delta < 0) -1 else 1
                        var targetIdx = idx + step
                        while (targetIdx in sanitized.indices && !isVisibleHere(sanitized[targetIdx])) {
                            targetIdx += step
                        }
                        if (targetIdx in sanitized.indices && targetIdx != idx) {
                            val moved = sanitized.removeAt(idx)
                            sanitized.add(targetIdx, moved)
                            stateHolder.applyPerHubOverrides(scopedHubCard, sectionOrder = sanitized)
                        }
                    }
                } else {
                    stateHolder.moveSmartHubSection(token, delta)
                }
            },
            onResetSectionOrder = {
                if (scopedHubCard != null) {
                    stateHolder.applyPerHubOverrides(scopedHubCard, sectionOrder = null)
                    callbacks.onShowToast("Reset section order for this Smart Hub")
                } else {
                    stateHolder.resetSmartHubSectionOrder()
                    callbacks.onShowToast("Smart Hub section order reset")
                }
            },
            onAddDirectWidgetToSmartHub = {
                ui.widgetPickerDestination = WidgetDestination.SmartHubDirectWidgetTarget(
                    targetHubCardId = scopedHubCard?.id
                )
            },
            onCreateSmartHubCanvas = {
                val created = stateHolder.createSmartHubCanvas(enabled = scopedHubCard == null)
                if (scopedHubCard != null) {
                    val nextIds = (effEnabledHubWidgetIds + created.id).toList()
                    val nextOrder = scopedHubCard.sectionOrderOverride?.let { ord ->
                        (ord + SmartHubSectionKeys.forWidget(created.id)).distinct()
                    }
                    stateHolder.applyPerHubOverrides(scopedHubCard, hubWidgetIds = nextIds, sectionOrder = nextOrder)
                }
                ui.editingSmartHubWidgetId = "canvas:${created.id}"
                callbacks.onShowToast("Added '${created.title}' Free-Grid Canvas")
            },
            onAddWidgetToHubContainer = { containerId ->
                ui.widgetPickerDestination = WidgetDestination.SmartHubContainerTarget(containerId)
            },
            onAddIconsToHubCanvas = { containerId ->
                ui.pickingCanvasIconsContainerId = containerId
            },
            onUpdateHubWidget = { updated ->
                if (scopedHubCard != null) {
                    val liveGlobal = launcherState.smartHubWidgets.firstOrNull { it.id == updated.id }
                    stateHolder.updateSmartHubWidget(
                        updated.copy(enabled = liveGlobal?.enabled ?: updated.enabled)
                    )
                    val wasEnabledHere = updated.id in effEnabledHubWidgetIds
                    if (updated.enabled != wasEnabledHere) {
                        val nextIds = if (updated.enabled) {
                            (effEnabledHubWidgetIds + updated.id).toList()
                        } else {
                            (effEnabledHubWidgetIds - updated.id).toList()
                        }
                        stateHolder.applyPerHubOverrides(scopedHubCard, hubWidgetIds = nextIds)
                    }
                } else {
                    stateHolder.updateSmartHubWidget(updated)
                }
                callbacks.onShowToast("Updated '${updated.title}'")
            },
            onToggleHubWidget = { id, enabled ->
                if (scopedHubCard != null) {
                    val nextIds = if (enabled) {
                        (effEnabledHubWidgetIds + id).toList()
                    } else {
                        (effEnabledHubWidgetIds - id).toList()
                    }
                    stateHolder.applyPerHubOverrides(scopedHubCard, hubWidgetIds = nextIds)
                } else {
                    stateHolder.toggleSmartHubWidgetEnabled(id, enabled)
                }
            },
            onDeleteHubWidget = { id ->
                if (ui.editingSmartHubWidgetId?.contains(id) == true) {
                    ui.editingSmartHubWidgetId = null
                }
                if (scopedHubCard != null) {
                    val liveGlobal = launcherState.smartHubWidgets.firstOrNull { it.id == id }
                    val usedByOtherHub = allHubCards.any { other ->
                        other.id != scopedHubCard.id && (
                            other.enabledHubWidgetIdsOverride?.contains(id)
                                ?: (liveGlobal?.enabled == true)
                            )
                    }
                    stateHolder.applyPerHubOverrides(scopedHubCard, hubWidgetIds = (effEnabledHubWidgetIds - id).toList())
                    if (!usedByOtherHub) {
                        stateHolder.deleteSmartHubWidget(id)
                    }
                    callbacks.onShowToast("Removed canvas from this Smart Hub")
                } else {
                    stateHolder.deleteSmartHubWidget(id)
                    callbacks.onShowToast("Removed widget container from Smart Hub")
                }
            },
            onDeleteHubWidgetSlot = { containerId, slotId ->
                stateHolder.deleteSmartHubWidgetSlot(containerId, slotId)
                callbacks.onShowToast("Removed widget from container")
            },
            onOpenHubWidgetSettings = { appWidgetId ->
                callbacks.onOpenWidgetSettings(appWidgetId)
            },
            onDismiss = {
                ui.isNotificationContainersOpen = false
                ui.notificationContainersTargetCardId = null
            },
            onCreatePreset = { preset ->
                if (scopedHubCard != null) {
                    stateHolder.addOrUpdateNotificationCardContainer(preset.copy(enabled = false))
                    val nextIds = (effEnabledContainerIds + preset.id).toList()
                    val nextOrder = scopedHubCard.sectionOrderOverride?.let { ord ->
                        (ord + SmartHubSectionKeys.forContainer(preset.id)).distinct()
                    }
                    stateHolder.applyPerHubOverrides(scopedHubCard, containerIds = nextIds, sectionOrder = nextOrder)
                    callbacks.onShowToast("Added '${preset.title}' to this Smart Hub")
                } else {
                    stateHolder.addOrUpdateNotificationCardContainer(preset)
                    callbacks.onShowToast("Added '${preset.title}' container")
                }
            },
            onCreateCustom = {
                ui.editingNotificationContainer = null
                ui.isCreatingNotificationContainer = true
            },
            onEditContainer = { container ->
                ui.isCreatingNotificationContainer = false
                val liveGlobal = launcherState.notificationCardContainers.firstOrNull { it.id == container.id } ?: container
                ui.editingNotificationContainer = if (scopedHubCard != null) {
                    liveGlobal.copy(enabled = container.id in effEnabledContainerIds)
                } else {
                    liveGlobal
                }
            },
            onToggleContainer = { id, enabled ->
                if (scopedHubCard != null) {
                    val nextIds = if (enabled) {
                        (effEnabledContainerIds + id).toList()
                    } else {
                        (effEnabledContainerIds - id).toList()
                    }
                    stateHolder.applyPerHubOverrides(scopedHubCard, containerIds = nextIds)
                } else {
                    stateHolder.toggleNotificationCardContainerEnabled(id, enabled)
                }
            },
            onDeleteContainer = { id ->
                if (scopedHubCard != null) {
                    val liveGlobal = launcherState.notificationCardContainers.firstOrNull { it.id == id }
                    val usedByOtherHub = allHubCards.any { other ->
                        other.id != scopedHubCard.id && (
                            other.enabledContainerIdsOverride?.contains(id)
                                ?: (liveGlobal?.enabled == true)
                            )
                    }
                    stateHolder.applyPerHubOverrides(scopedHubCard, containerIds = (effEnabledContainerIds - id).toList())
                    if (!usedByOtherHub) {
                        stateHolder.deleteNotificationCardContainer(id)
                    }
                    callbacks.onShowToast("Removed container from this Smart Hub")
                } else {
                    stateHolder.deleteNotificationCardContainer(id)
                    callbacks.onShowToast("Container deleted")
                }
            }
        )
    }
}

@Composable
internal fun LauncherSmartHubEditorsDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    hasNotificationAccess: Boolean,
    callbacks: LauncherActivityCallbacks
) {
    val hasAnyOpen = ui.isEditingWeatherCalendarContainer ||
        ui.isEditingNotificationsContainer ||
        ui.isEditingAppDrawerContainer ||
        ui.isCreatingNotificationContainer ||
        ui.editingNotificationContainer != null ||
        ui.configuringNotificationCardId != null ||
        ui.configuringNotificationsWidgetId != null ||
        ui.configuringAppDrawerWidgetId != null ||
        ui.pickingCanvasIconsContainerId != null
    if (!hasAnyOpen) return
    val launcherState = stateHolder.state
    val sectionTargetHub = ui.sectionSettingsTargetCardId?.let { targetId ->
        launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.NotificationCard>()
            .firstOrNull { it.id == targetId }
    }

    if (ui.isEditingWeatherCalendarContainer) {
        SmartHubWeatherCalendarSettingsDialog(
            stateHolder = stateHolder,
            onDismiss = {
                ui.isEditingWeatherCalendarContainer = false
                if (!ui.isEditingNotificationsContainer && !ui.isEditingAppDrawerContainer) {
                    ui.sectionSettingsTargetCardId = null
                }
            },
            onConfigureWeatherClick = { ui.isWeatherConfigOpen = true },
            pinAtTopOverride = sectionTargetHub?.pinWeatherCalendarOverride,
            onPinAtTopChange = if (sectionTargetHub != null) {
                { pinned ->
                    stateHolder.updateNotificationCard(sectionTargetHub.id) { card ->
                        card.copy(pinWeatherCalendarOverride = pinned)
                    }
                }
            } else {
                null
            },
            subtitle = if (sectionTargetHub != null) {
                "Configure Weather, Calendar & Pin for this Smart Hub"
            } else {
                "Configure Weather, Calendar & Pin for Smart Hub"
            }
        )
    }

    if (ui.isEditingNotificationsContainer) {
        SmartHubNotificationsSettingsDialog(
            stateHolder = stateHolder,
            allApps = ui.allApps,
            onDismiss = {
                ui.isEditingNotificationsContainer = false
                if (!ui.isEditingWeatherCalendarContainer && !ui.isEditingAppDrawerContainer) {
                    ui.sectionSettingsTargetCardId = null
                }
            },
            onOpenNotificationHistory = { ui.isNotificationHistoryOpen = true },
            onOpenNotificationRules = { ui.isNotificationRulesOpen = true },
            scopedHubCard = sectionTargetHub,
            onUpdateScopedHubNotifications = if (sectionTargetHub != null) {
                { pinNotif, showHeader, groupByApp, maxVisible, includePkgs, excludePkgs ->
                    stateHolder.updateNotificationCard(sectionTargetHub.id) { card ->
                        card.copy(
                            pinNotificationsOverride = pinNotif,
                            showCardHeaderOverride = showHeader,
                            groupNotificationsOverride = groupByApp,
                            maxVisibleCountOverride = maxVisible,
                            notificationIncludePackagesOverride = includePkgs,
                            notificationExcludePackagesOverride = excludePkgs
                        )
                    }
                }
            } else {
                null
            }
        )
    }

    if (ui.isEditingAppDrawerContainer) {
        SmartHubAppDrawerSettingsDialog(
            stateHolder = stateHolder,
            onDismiss = {
                ui.isEditingAppDrawerContainer = false
                if (!ui.isEditingWeatherCalendarContainer && !ui.isEditingNotificationsContainer) {
                    ui.sectionSettingsTargetCardId = null
                }
            },
            onOpenAllDrawerSettings = {
                ui.isNotificationContainersOpen = false
                ui.notificationContainersTargetCardId = null
                ui.openSettings(LauncherSettingsSection.APP_DRAWER)
            }
        )
    }

    if (ui.isCreatingNotificationContainer || ui.editingNotificationContainer != null) {
        NotificationCardContainerEditorDialog(
            existing = ui.editingNotificationContainer,
            launcherState = launcherState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            onDismiss = {
                ui.isCreatingNotificationContainer = false
                ui.editingNotificationContainer = null
                if (!ui.isNotificationContainersOpen) {
                    ui.notificationContainersTargetCardId = null
                }
            },
            onSave = { saved ->
                val isNew = ui.isCreatingNotificationContainer && ui.editingNotificationContainer == null
                val allHubCards = launcherState.pages.flatMap { p -> p.items.filterIsInstance<HomeItem.NotificationCard>() }
                val scopedTargetHub = ui.notificationContainersTargetCardId
                    ?.let { tid -> allHubCards.firstOrNull { it.id == tid } }
                    ?.takeIf { it.hasCustomOverrides || allHubCards.size > 1 }
                if (scopedTargetHub != null) {
                    val baseIds = scopedTargetHub.enabledContainerIdsOverride
                        ?: launcherState.notificationCardContainers.filter { it.enabled }.map { it.id }
                    if (isNew) {
                        stateHolder.addOrUpdateNotificationCardContainer(saved.copy(enabled = false))
                        val nextOrder = scopedTargetHub.sectionOrderOverride?.let { ord ->
                            (ord + SmartHubSectionKeys.forContainer(saved.id)).distinct()
                        }
                        stateHolder.applyPerHubOverrides(
                            scopedTargetHub,
                            containerIds = (baseIds + saved.id).distinct(),
                            sectionOrder = nextOrder
                        )
                    } else {
                        val liveGlobal = launcherState.notificationCardContainers.firstOrNull { it.id == saved.id }
                        stateHolder.addOrUpdateNotificationCardContainer(
                            saved.copy(enabled = liveGlobal?.enabled ?: saved.enabled)
                        )
                        val wasEnabledHere = saved.id in baseIds
                        if (saved.enabled != wasEnabledHere) {
                            val nextIds = if (saved.enabled) {
                                (baseIds + saved.id).distinct()
                            } else {
                                baseIds.filterNot { it == saved.id }
                            }
                            stateHolder.applyPerHubOverrides(scopedTargetHub, containerIds = nextIds)
                        }
                    }
                } else {
                    stateHolder.addOrUpdateNotificationCardContainer(saved)
                }
                ui.isCreatingNotificationContainer = false
                ui.editingNotificationContainer = null
                if (!ui.isNotificationContainersOpen) {
                    ui.notificationContainersTargetCardId = null
                }
                callbacks.onShowToast("Saved '${saved.title}'")
            }
        )
    }

    ui.configuringNotificationCardId?.let { cardId ->
        val card = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.NotificationCard>()
            .firstOrNull { it.id == cardId }
        if (card == null) {
            ui.configuringNotificationCardId = null
        } else {
            NotificationCardHubConfigDialog(
                card = card,
                stateHolder = stateHolder,
                allContainers = launcherState.notificationCardContainers,
                allHubWidgets = launcherState.smartHubWidgets,
                globalShowNotifications = launcherState.settings.showNotificationsInNotificationCard,
                globalShowWeatherCalendar = launcherState.settings.showWeatherCalendarCard,
                globalShowAppDrawer = launcherState.settings.showAppDrawerInSmartHub,
                globalHideCardBackground = launcherState.settings.hideNotificationCardBackground,
                globalSectionOrder = launcherState.settings.smartHubSectionOrder,
                onOpenAllSmartHubSettings = { ui.openSettings(LauncherSettingsSection.SMART_HUB) },
                onDismiss = { ui.configuringNotificationCardId = null },
                onManageGlobalContainers = { ui.openNotificationContainers(card.id) },
                onSave = { hideBgOv, searchPosOv, containerIdsOv, hubWidgetIdsOv, sectionOrderOv ->
                    stateHolder.updateNotificationCard(card.id) { currentCard ->
                        currentCard.copy(
                            hideCardBackgroundOverride = hideBgOv,
                            searchPositionOverride = searchPosOv,
                            enabledContainerIdsOverride = containerIdsOv,
                            enabledHubWidgetIdsOverride = hubWidgetIdsOv,
                            sectionOrderOverride = sectionOrderOv
                        )
                    }
                    ui.configuringNotificationCardId = null
                    callbacks.onShowToast("Updated Smart Hub configuration")
                }
            )
        }
    }

    ui.configuringNotificationsWidgetId?.let { widgetId ->
        val notifWidget = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.NotificationsWidget>()
            .firstOrNull { it.id == widgetId }
        if (notifWidget == null) {
            ui.configuringNotificationsWidgetId = null
        } else {
            NotificationsWidgetConfigDialog(
                widget = notifWidget,
                stateHolder = stateHolder,
                allApps = ui.allApps,
                iconShape = launcherState.settings.iconShape,
                globalShowCardHeader = launcherState.settings.showNotificationCardHeader,
                globalHideCardBackground = launcherState.settings.hideNotificationCardBackground,
                globalGroupByApp = launcherState.settings.groupNotificationsByApp,
                globalMaxVisibleCount = launcherState.settings.notificationMaxVisibleCount,
                globalIncludePackages = launcherState.settings.notificationIncludePackages,
                globalExcludePackages = launcherState.settings.notificationExcludePackages,
                onOpenNotificationHistory = { ui.isNotificationHistoryOpen = true },
                onOpenAllNotificationSettings = { ui.openSettings(LauncherSettingsSection.NOTIFICATIONS) },
                onDismiss = { ui.configuringNotificationsWidgetId = null },
                onSave = { showHeaderOv, hideBgOv, groupOv, maxVisOv, includePkgsOv, excludePkgsOv ->
                    stateHolder.updateNotificationsWidgetOverrides(
                        itemId = notifWidget.id,
                        showCardHeaderOverride = showHeaderOv,
                        hideCardBackgroundOverride = hideBgOv,
                        notificationIncludePackagesOverride = includePkgsOv,
                        notificationExcludePackagesOverride = excludePkgsOv,
                        groupNotificationsOverride = groupOv,
                        maxVisibleCountOverride = maxVisOv
                    )
                    ui.configuringNotificationsWidgetId = null
                    callbacks.onShowToast("Updated Notifications widget")
                }
            )
        }
    }

    ui.configuringAppDrawerWidgetId?.let { widgetId ->
        val drawerWidget = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.AppDrawerWidget>()
            .firstOrNull { it.id == widgetId }
        if (drawerWidget == null) {
            ui.configuringAppDrawerWidgetId = null
        } else {
            AppDrawerWidgetConfigDialog(
                widget = drawerWidget,
                stateHolder = stateHolder,
                globalLayoutStyle = launcherState.settings.drawerLayoutStyle,
                globalColumns = launcherState.settings.drawerColumns,
                globalSearchBarPosition = launcherState.settings.drawerSearchBarPosition,
                globalShowBottomBar = launcherState.settings.showDrawerBottomBar,
                globalShowSections = launcherState.settings.showDrawerSections,
                globalHiddenSections = launcherState.settings.hiddenDrawerSections,
                globalHideHomeApps = launcherState.settings.hideHomeAppsInDrawer,
                globalAzRailPosition = launcherState.settings.drawerAzRailPosition,
                onOpenAllDrawerSettings = { ui.openSettings(LauncherSettingsSection.APP_DRAWER) },
                onDismiss = { ui.configuringAppDrawerWidgetId = null },
                onSave = { layoutStyleOv, columnsOv, searchPosOv, showBottomBarOv, showSectionsOv, hiddenSectionsOv, hideHomeAppsOv, azRailOv ->
                    stateHolder.updateAppDrawerWidgetOverrides(
                        itemId = drawerWidget.id,
                        layoutStyleOverride = layoutStyleOv,
                        columnsOverride = columnsOv,
                        searchBarPositionOverride = searchPosOv,
                        showBottomBarOverride = showBottomBarOv,
                        showSectionsOverride = showSectionsOv,
                        hiddenSectionsOverride = hiddenSectionsOv,
                        hideHomeAppsOverride = hideHomeAppsOv,
                        azRailPositionOverride = azRailOv
                    )
                    ui.configuringAppDrawerWidgetId = null
                    callbacks.onShowToast("Updated App Drawer widget")
                }
            )
        }
    }

    ui.pickingCanvasIconsContainerId?.let { canvasId ->
        val canvasWidget = launcherState.smartHubWidgets.firstOrNull { it.id == canvasId }
        if (canvasWidget == null) {
            ui.pickingCanvasIconsContainerId = null
        } else {
            val placedApps = remember(canvasWidget.canvasIcons) {
                canvasWidget.canvasIcons.filter { it.token.startsWith("app:") }
                    .mapTo(HashSet()) { it.token.removePrefix("app:") }
            }
            val placedShortcuts = remember(canvasWidget.canvasIcons) {
                canvasWidget.canvasIcons.filter { it.token.startsWith("shortcut:") }
                    .mapTo(HashSet()) { it.token.removePrefix("shortcut:") }
            }
            val placedContacts = remember(canvasWidget.canvasIcons) {
                canvasWidget.canvasIcons.filter { it.token.startsWith("contact:") }
                    .mapTo(HashSet()) { it.token.removePrefix("contact:") }
            }
            val placedFolders = remember(canvasWidget.canvasIcons) {
                canvasWidget.canvasIcons.filter { it.token.startsWith("folder:") }
                    .mapTo(HashSet()) { it.token.removePrefix("folder:") }
            }
            DrawerItemPickerDialog(
                title = "Add icons to '${canvasWidget.title}'",
                launcherState = launcherState,
                allApps = ui.allApps,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                notifiedAppKeys = LocalNotifiedAppKeys.current,
                initialName = null,
                editingFolderId = null,
                allowSmartFolders = true,
                alreadyPlacedAppKeys = placedApps,
                alreadyPlacedShortcutIds = placedShortcuts,
                alreadyPlacedContactKeys = placedContacts,
                alreadyPlacedFolderIds = placedFolders,
                alreadyPlacedBadgeText = "In canvas",
                requireNonEmptySelection = true,
                confirmLabel = "Add",
                autoSelectTokenEvent = ui.pickerAutoSelectToken,
                onCreateShortcutClick = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
                onCreateContactClick = { ui.contactPickerDestination = PinDestination.DrawerTarget },
                onDismiss = { ui.pickingCanvasIconsContainerId = null },
                onConfirm = { _, selection ->
                    ui.pickingCanvasIconsContainerId = null
                    val added = stateHolder.addIconsToSmartHubCanvas(
                        containerId = canvasId,
                        appKeys = selection.appKeys,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        folderIds = selection.folderIds
                    )
                    if (added > 0) {
                        callbacks.onShowToast("Added $added icon${if (added == 1) "" else "s"} to '${canvasWidget.title}'")
                    } else {
                        callbacks.onShowToast("No free space left in '${canvasWidget.title}'")
                    }
                }
            )
        }
    }
}

private fun LauncherStateHolder.applyPerHubOverrides(
    hub: HomeItem.NotificationCard,
    showNotif: Boolean? = hub.showNotificationsOverride,
    showWc: Boolean? = hub.showWeatherCalendarOverride,
    showAppDrawer: Boolean? = hub.showAppDrawerOverride,
    containerIds: List<String>? = hub.enabledContainerIdsOverride,
    hubWidgetIds: List<String>? = hub.enabledHubWidgetIdsOverride,
    sectionOrder: List<String>? = hub.sectionOrderOverride
) {
    updateNotificationCard(hub.id) { card ->
        card.copy(
            showNotificationsOverride = showNotif,
            showWeatherCalendarOverride = showWc,
            showAppDrawerOverride = showAppDrawer,
            enabledContainerIdsOverride = containerIds,
            enabledHubWidgetIdsOverride = hubWidgetIds,
            sectionOrderOverride = sectionOrder
        )
    }
}
