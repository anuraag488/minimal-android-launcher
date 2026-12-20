package com.anu.launcher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.anu.launcher.data.addIconsToSmartHubCanvas
import com.anu.launcher.data.addOrUpdateNotificationCardContainer
import com.anu.launcher.data.addOrUpdateNotificationRule
import com.anu.launcher.data.createSmartHubCanvas
import com.anu.launcher.data.deleteNotificationRule
import com.anu.launcher.data.deleteSmartHubWidgetSlot
import com.anu.launcher.data.moveSmartHubSection
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.data.resetSmartHubSectionOrder
import com.anu.launcher.data.toggleNotificationCardContainerEnabled
import com.anu.launcher.data.toggleNotificationRuleEnabled
import com.anu.launcher.data.toggleSmartHubWidgetEnabled
import com.anu.launcher.data.updateAppDrawerWidgetOverrides
import com.anu.launcher.data.updateNotificationCard
import com.anu.launcher.data.updateNotificationsWidgetOverrides
import com.anu.launcher.data.updateSmartHubWidget
import com.anu.launcher.data.removeSmartHubContainerForHub
import com.anu.launcher.data.removeSmartHubWidgetForHub
import androidx.compose.runtime.derivedStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
    val hasOwnDialog by remember(ui) {
        derivedStateOf {
            ui.activeDialogs.any {
                it is LauncherDialog.AppNotifications ||
                    it is LauncherDialog.AllNotifications ||
                    it is LauncherDialog.NotificationHistory ||
                    it is LauncherDialog.LogViewer ||
                    it is LauncherDialog.NotificationRules ||
                    it is LauncherDialog.NotificationRuleEditor ||
                    it is LauncherDialog.SnoozedQueue
            }
        }
    }
    if (!hasOwnDialog) return
    val appNotifDialog = ui.findDialog<LauncherDialog.AppNotifications>()
    val allNotifsOpen = ui.hasDialog<LauncherDialog.AllNotifications>()
    val notifHistoryOpen = ui.hasDialog<LauncherDialog.NotificationHistory>()
    val logViewerOpen = ui.hasDialog<LauncherDialog.LogViewer>()
    val notifRulesOpen = ui.hasDialog<LauncherDialog.NotificationRules>()
    val ruleEditorDialog = ui.findDialog<LauncherDialog.NotificationRuleEditor>()
    val snoozedQueueOpen = ui.hasDialog<LauncherDialog.SnoozedQueue>()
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

    appNotifDialog?.app?.let { targetApp ->
        val appNotifications = remember(visibleNotifications, targetApp.notificationBadgeKey) {
            visibleNotifications.filter { it.notificationBadgeKey == targetApp.notificationBadgeKey }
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
                ui.closeDialog<LauncherDialog.AppNotifications>()
            },
            onLaunchApp = {
                ui.closeDialog<LauncherDialog.AppNotifications>()
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordAppLaunch(targetApp.key)
                callbacks.onLaunchApp(targetApp)
            },
            onOpenNotification = { notif ->
                ui.closeDialog<LauncherDialog.AppNotifications>()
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
                ui.closeDialog<LauncherDialog.AppNotifications>()
                ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed(fromNotification = notif)))
            }
        )
    }

    if (allNotifsOpen) {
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
                ui.closeDialog<LauncherDialog.AllNotifications>()
            },
            onRequestNotificationAccess = {
                ui.closeDialog<LauncherDialog.AllNotifications>()
                callbacks.onOpenNotificationAccessSettings()
            },
            onOpenNotification = { notif ->
                NotificationUiRuntimeStore.markNotificationsSeen(listOf(notif))
                ui.closeDialog<LauncherDialog.AllNotifications>()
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
                ui.closeDialog<LauncherDialog.AllNotifications>()
                ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed(fromNotification = notif)))
            },
            onOpenNotificationHistory = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.closeDialog<LauncherDialog.AllNotifications>()
                ui.openDialog(LauncherDialog.NotificationHistory)
            },
            onOpenNotificationRules = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.closeDialog<LauncherDialog.AllNotifications>()
                ui.openDialog(LauncherDialog.NotificationRules)
            },
            onOpenNotificationSettings = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.closeDialog<LauncherDialog.AllNotifications>()
                ui.openSettings(LauncherSettingsSection.NOTIFICATIONS)
            }
        )
    }

    if (notifHistoryOpen) {
        LaunchedEffect(Unit) {
            NotificationHistoryStore.ensureLoadedAsync(context)
        }
        val historyEntries by NotificationHistoryStore.entries.collectAsStateWithLifecycle()
        NotificationHistoryDialog(
            entries = historyEntries,
            historyEnabled = launcherState.settings.notificationHistoryEnabled,
            appIconByPackage = appIconByPackage,
            onDismiss = { ui.closeDialog<LauncherDialog.NotificationHistory>() },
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
                ui.closeDialog<LauncherDialog.NotificationHistory>()
                ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed(fromHistoryEntry = entry)))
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

    if (logViewerOpen) {
        LauncherLogViewerDialog(
            verboseLoggingEnabled = launcherState.settings.enableDebugLogging,
            onExportDebugLogs = callbacks.onExportDebugLogs,
            onShowToast = callbacks.onShowToast,
            onDismiss = { ui.closeDialog<LauncherDialog.LogViewer>() }
        )
    }

    if (notifRulesOpen) {
        NotificationRulesSheetDialog(
            rules = launcherState.notificationRules,
            onDismiss = { ui.closeDialog<LauncherDialog.NotificationRules>() },
            onCreateRule = {
                ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed()))
            },
            onEditRule = { rule ->
                ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed(existingRule = rule)))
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

    ruleEditorDialog?.seed?.let { seed ->
        NotificationRuleEditorSheetDialog(
            seed = seed,
            allApps = ui.allApps,
            activeNotifications = allActiveNotifications,
            onDismiss = { ui.closeDialog<LauncherDialog.NotificationRuleEditor>() },
            onSave = { savedRule ->
                stateHolder.addOrUpdateNotificationRule(savedRule)
                ui.closeDialog<LauncherDialog.NotificationRuleEditor>()
                callbacks.onShowToast("Saved rule '${savedRule.name}'")
            }
        )
    }

    if (snoozedQueueOpen) {
        LaunchedEffect(Unit) {
            NotificationSnoozeStore.ensureLoadedAsync(context)
        }
        SnoozedNotificationsSheetDialog(
            entries = NotificationSnoozeStore.entries.toList(),
            appIconByPackage = appIconByPackage,
            onDismiss = { ui.closeDialog<LauncherDialog.SnoozedQueue>() },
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
    val containersDialogState by remember(ui) {
        derivedStateOf { ui.findDialog<LauncherDialog.NotificationContainers>() }
    }
    val containersDialog = containersDialogState ?: return
    val launcherState = stateHolder.state
    val allHubCards = remember(launcherState.pages) {
        launcherState.pages.flatMap { p -> p.items.filterIsInstance<HomeItem.NotificationCard>() }
    }
    val scopedHubCard = containersDialog.targetCardId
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
                    tok == SmartHubSectionKeys.WEATHER_CALENDAR -> true
                    tok == SmartHubSectionKeys.NOTIFICATIONS -> true
                    tok == SmartHubSectionKeys.APP_DRAWER -> true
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
            ui.openDialog(LauncherDialog.WidgetPicker(WidgetDestination.SmartHubDirectWidgetTarget(
                targetHubCardId = scopedHubCard?.id
            )))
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
            ui.openDialog(LauncherDialog.WidgetPicker(WidgetDestination.SmartHubContainerTarget(containerId)))
        },
        onAddIconsToHubCanvas = { containerId ->
            ui.openDialog(LauncherDialog.PickingCanvasIcons(containerId))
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
            val scoped = stateHolder.removeSmartHubWidgetForHub(scopedHubCard?.id, id)
            callbacks.onShowToast(
                if (scoped) "Removed canvas from this Smart Hub"
                else "Removed widget container from Smart Hub"
            )
        },
        onDeleteHubWidgetSlot = { containerId, slotId ->
            stateHolder.deleteSmartHubWidgetSlot(containerId, slotId)
            callbacks.onShowToast("Removed widget from container")
        },
        onOpenHubWidgetSettings = { appWidgetId ->
            callbacks.onOpenWidgetSettings(appWidgetId)
        },
        onDismiss = { ui.closeDialog<LauncherDialog.NotificationContainers>() },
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
            ui.openDialog(
                LauncherDialog.NotificationContainerEditor(
                    existing = null,
                    targetCardId = containersDialog.targetCardId
                )
            )
        },
        onEditContainer = { container ->
            val liveGlobal = launcherState.notificationCardContainers.firstOrNull { it.id == container.id } ?: container
            val editorSeed = if (scopedHubCard != null) {
                liveGlobal.copy(enabled = container.id in effEnabledContainerIds)
            } else {
                liveGlobal
            }
            ui.openDialog(
                LauncherDialog.NotificationContainerEditor(
                    existing = editorSeed,
                    targetCardId = containersDialog.targetCardId
                )
            )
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
            val scoped = stateHolder.removeSmartHubContainerForHub(scopedHubCard?.id, id)
            callbacks.onShowToast(
                if (scoped) "Removed container from this Smart Hub"
                else "Container deleted"
            )
        }
    )
}

@Composable
internal fun LauncherSmartHubEditorsDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    callbacks: LauncherActivityCallbacks
) {
    val hasOwnDialog by remember(ui) {
        derivedStateOf {
            ui.activeDialogs.any {
                it is LauncherDialog.WeatherCalendarSectionSettings ||
                    it is LauncherDialog.NotificationsSectionSettings ||
                    it is LauncherDialog.AppDrawerSectionSettings ||
                    it is LauncherDialog.NotificationContainerEditor ||
                    it is LauncherDialog.ConfiguringNotificationCard ||
                    it is LauncherDialog.ConfiguringNotificationsWidget ||
                    it is LauncherDialog.ConfiguringAppDrawerWidget ||
                    it is LauncherDialog.PickingCanvasIcons
            }
        }
    }
    if (!hasOwnDialog) return
    val wcSectionDialog = ui.findDialog<LauncherDialog.WeatherCalendarSectionSettings>()
    val notifSectionDialog = ui.findDialog<LauncherDialog.NotificationsSectionSettings>()
    val drawerSectionDialog = ui.findDialog<LauncherDialog.AppDrawerSectionSettings>()
    val containerEditorDialog = ui.findDialog<LauncherDialog.NotificationContainerEditor>()
    val configHubDialog = ui.findDialog<LauncherDialog.ConfiguringNotificationCard>()
    val configNotifsWidgetDialog = ui.findDialog<LauncherDialog.ConfiguringNotificationsWidget>()
    val configDrawerWidgetDialog = ui.findDialog<LauncherDialog.ConfiguringAppDrawerWidget>()
    val canvasIconsDialog = ui.findDialog<LauncherDialog.PickingCanvasIcons>()
    val launcherState = stateHolder.state
    fun findHubCard(cardId: String?): HomeItem.NotificationCard? = cardId?.let { targetId ->
        launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.NotificationCard>()
            .firstOrNull { it.id == targetId }
    }

    wcSectionDialog?.let { dlg ->
        val sectionTargetHub = findHubCard(dlg.targetCardId)
        SmartHubWeatherCalendarSettingsDialog(
            stateHolder = stateHolder,
            onDismiss = { ui.closeDialog<LauncherDialog.WeatherCalendarSectionSettings>() },
            onConfigureWeatherClick = { ui.openDialog(LauncherDialog.WeatherConfig) },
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

    notifSectionDialog?.let { dlg ->
        val sectionTargetHub = findHubCard(dlg.targetCardId)
        SmartHubNotificationsSettingsDialog(
            stateHolder = stateHolder,
            allApps = ui.allApps,
            onDismiss = { ui.closeDialog<LauncherDialog.NotificationsSectionSettings>() },
            onOpenNotificationHistory = { ui.openDialog(LauncherDialog.NotificationHistory) },
            onOpenNotificationRules = { ui.openDialog(LauncherDialog.NotificationRules) },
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

    if (drawerSectionDialog != null) {
        SmartHubAppDrawerSettingsDialog(
            stateHolder = stateHolder,
            onDismiss = { ui.closeDialog<LauncherDialog.AppDrawerSectionSettings>() },
            onOpenAllDrawerSettings = {
                ui.closeDialog<LauncherDialog.NotificationContainers>()
                ui.openSettings(LauncherSettingsSection.APP_DRAWER)
            }
        )
    }

    containerEditorDialog?.let { editorDlg ->
        NotificationCardContainerEditorDialog(
            existing = editorDlg.existing,
            launcherState = launcherState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            onDismiss = { ui.closeDialog<LauncherDialog.NotificationContainerEditor>() },
            onSave = { saved ->
                val isNew = editorDlg.existing == null
                val allHubCards = launcherState.pages.flatMap { p -> p.items.filterIsInstance<HomeItem.NotificationCard>() }
                val scopedTargetHub = editorDlg.targetCardId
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
                ui.closeDialog<LauncherDialog.NotificationContainerEditor>()
                callbacks.onShowToast("Saved '${saved.title}'")
            }
        )
    }

    configHubDialog?.cardId?.let { cardId ->
        val card = findHubCard(cardId)
        if (card == null) {
            LaunchedEffect(cardId) { ui.closeDialog<LauncherDialog.ConfiguringNotificationCard>() }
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
                onDismiss = { ui.closeDialog<LauncherDialog.ConfiguringNotificationCard>() },
                onManageGlobalContainers = { ui.openNotificationContainers(card.id) },
                onSave = { showNotifOv, showWcOv, showAppDrawerOv, hideBgOv, searchPosOv, containerIdsOv, hubWidgetIdsOv, sectionOrderOv ->
                    stateHolder.updateNotificationCard(card.id) { currentCard ->
                        currentCard.copy(
                            showNotificationsOverride = showNotifOv,
                            showWeatherCalendarOverride = showWcOv,
                            showAppDrawerOverride = showAppDrawerOv,
                            hideCardBackgroundOverride = hideBgOv,
                            searchPositionOverride = searchPosOv,
                            enabledContainerIdsOverride = containerIdsOv,
                            enabledHubWidgetIdsOverride = hubWidgetIdsOv,
                            sectionOrderOverride = sectionOrderOv
                        )
                    }
                    ui.closeDialog<LauncherDialog.ConfiguringNotificationCard>()
                    callbacks.onShowToast("Updated Smart Hub configuration")
                }
            )
        }
    }

    configNotifsWidgetDialog?.widgetId?.let { widgetId ->
        val notifWidget = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.NotificationsWidget>()
            .firstOrNull { it.id == widgetId }
        if (notifWidget == null) {
            LaunchedEffect(widgetId) { ui.closeDialog<LauncherDialog.ConfiguringNotificationsWidget>() }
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
                onOpenNotificationHistory = { ui.openDialog(LauncherDialog.NotificationHistory) },
                onOpenAllNotificationSettings = { ui.openSettings(LauncherSettingsSection.NOTIFICATIONS) },
                onDismiss = { ui.closeDialog<LauncherDialog.ConfiguringNotificationsWidget>() },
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
                    ui.closeDialog<LauncherDialog.ConfiguringNotificationsWidget>()
                    callbacks.onShowToast("Updated Notifications widget")
                }
            )
        }
    }

    configDrawerWidgetDialog?.widgetId?.let { widgetId ->
        val drawerWidget = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.AppDrawerWidget>()
            .firstOrNull { it.id == widgetId }
        if (drawerWidget == null) {
            LaunchedEffect(widgetId) { ui.closeDialog<LauncherDialog.ConfiguringAppDrawerWidget>() }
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
                onDismiss = { ui.closeDialog<LauncherDialog.ConfiguringAppDrawerWidget>() },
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
                    ui.closeDialog<LauncherDialog.ConfiguringAppDrawerWidget>()
                    callbacks.onShowToast("Updated App Drawer widget")
                }
            )
        }
    }

    canvasIconsDialog?.containerId?.let { canvasId ->
        val canvasWidget = launcherState.smartHubWidgets.firstOrNull { it.id == canvasId }
        if (canvasWidget == null) {
            LaunchedEffect(canvasId) { ui.closeDialog<LauncherDialog.PickingCanvasIcons>() }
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
                onCreateShortcutClick = { ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget)) },
                onCreateContactClick = { ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget)) },
                onDismiss = { ui.closeDialog<LauncherDialog.PickingCanvasIcons>() },
                onConfirm = { _, selection ->
                    ui.closeDialog<LauncherDialog.PickingCanvasIcons>()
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
