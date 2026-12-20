package com.anu.launcher

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.WidgetOptionsOverlay
import com.anu.launcher.data.deleteSmartHubWidgetSlot
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.data.removeHomeItem
import com.anu.launcher.data.toggleHomeWidgetPadding
import com.anu.launcher.data.toggleSmartHubWidgetSlotPadding
import com.anu.launcher.data.updateSmartHub
import com.anu.launcher.data.updateNotificationsWidgetOverrides
import com.anu.launcher.data.updateWeatherCalendarWidgetOverrides
import com.anu.launcher.data.removeSmartHubContainerForHub
import com.anu.launcher.data.removeSmartHubWidgetForHub
import androidx.compose.runtime.LaunchedEffect
import com.anu.launcher.service.AppLockSessionStore

@Composable
internal fun LauncherWidgetMenusOverlay(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appWidgetManager: AppWidgetManager,
    appsByKey: Map<String, AppInfo>,
    currentPageIndex: Int,
    callbacks: LauncherActivityCallbacks
) {
    val activeMenu = ui.activeContextMenu
    val homeWidgetMenu = activeMenu as? ContextMenuTarget.HomeWidget
    val canvasWidgetMenu = (activeMenu as? ContextMenuTarget.CanvasWidget)?.target
    if (homeWidgetMenu == null && canvasWidgetMenu == null) return
    val context = LocalContext.current
    val launcherState = stateHolder.state
    homeWidgetMenu?.let { widgetMenu ->
        val targetId = widgetMenu.itemId
        val page = launcherState.pages.getOrNull(currentPageIndex)
        val item = page?.items?.firstOrNull { it.id == targetId }
            ?: launcherState.pages.asSequence().flatMap { it.items.asSequence() }.firstOrNull { it.id == targetId }
        if (item == null) {
            LaunchedEffect(targetId) { ui.activeContextMenu = null }
        } else {
            val anchor = remember(targetId) {
                resolveWidgetPopupAnchor(
                    widgetBounds = ui.layout.homeTileBounds["$currentPageIndex:$targetId"],
                    touch = ui.layout.lastTouchRootPos
                )
            }
            val spanSub = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)} cells"
            when (item) {
                is HomeItem.Widget -> {
                    val info = remember(item.appWidgetId) {
                        if (item.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) null
                        else appWidgetManager.getAppWidgetInfo(item.appWidgetId)
                    }
                    val label = remember(info, item.providerComponent) {
                        runCatching { info?.loadLabel(context.packageManager)?.trim() }.getOrNull()
                            ?.takeIf { it.isNotEmpty() }
                            ?: item.providerComponent?.substringAfterLast('/')?.substringAfterLast('.')
                            ?: "App Widget"
                    }
                    val hasConfigure = info?.configure != null
                    val canRestore = info == null && !item.providerComponent.isNullOrBlank()
                    val effectivePad = when (item.removePadding) {
                        true -> 0
                        false -> launcherState.settings.widgetPaddingDp.takeIf { it > 0 } ?: 4
                        null -> launcherState.settings.widgetPaddingDp
                    }
                    val widgetPkg = info?.provider?.packageName
                        ?: item.providerComponent?.substringBefore('/')?.takeIf { it.isNotBlank() }
                    val (openWidgetAppLabel, onOpenWidgetApp) = rememberWidgetParentAppAction(
                        widgetPkg = widgetPkg,
                        appsByKey = appsByKey,
                        context = context,
                        stateHolder = stateHolder,
                        callbacks = callbacks
                    )
                    WidgetOptionsOverlay(
                        title = label,
                        spanSubtitle = spanSub,
                        anchorRect = anchor,
                        touchPosition = anchor?.center,
                        isZeroPadding = effectivePad == 0,
                        onDismiss = { ui.activeContextMenu = null },
                        openAppLabel = openWidgetAppLabel,
                        onOpenApp = onOpenWidgetApp,
                        onResizeAndMove = { ui.resizingWidgetId = item.id },
                        onWidgetSettings = if (hasConfigure) {
                            { callbacks.onOpenWidgetSettings(item.appWidgetId) }
                        } else {
                            null
                        },
                        onTogglePadding = { stateHolder.toggleHomeWidgetPadding(item.id) },
                        onMoveToFolder = { ui.openDialog(LauncherDialog.MoveWidgetToFolder(item.id)) },
                        onRestoreWidget = if (canRestore) {
                            {
                                item.providerComponent?.let { comp ->
                                    callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindHomeWidget(item.id))
                                }
                            }
                        } else {
                            null
                        },
                        onPageOptions = { ui.openDialog(LauncherDialog.HomeMenu) },
                        onRemove = {
                            if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                            stateHolder.removeHomeItem(item.id)
                            callbacks.onShowToast("Widget removed")
                        }
                    )
                }

                is HomeItem.SmartHub -> {
                    val hubCount = remember(launcherState.pages) {
                        launcherState.pages.sumOf { p -> p.items.count { it is HomeItem.SmartHub } }
                    }
                    val togglePerWidgetOverride = item.showWeatherCalendarOverride != null || hubCount > 1
                    val pressedToken = widgetMenu.smartHubContainerToken
                    val pressedQuickContainer = pressedToken?.let { SmartHubSectionKeys.containerIdFrom(it) }
                        ?.let { cid -> launcherState.smartHubContainers.firstOrNull { it.id == cid } }
                    val pressedCanvasWidget = pressedToken?.let { SmartHubSectionKeys.widgetIdFrom(it) }
                        ?.let { wid -> launcherState.smartHubWidgets.firstOrNull { it.id == wid } }

                    val editContainerLabel: String? = when {
                        pressedQuickContainer != null -> "Edit '${pressedQuickContainer.title}'"
                        pressedCanvasWidget != null -> "Edit '${pressedCanvasWidget.title}' canvas"
                        pressedToken == SmartHubSectionKeys.WEATHER_CALENDAR -> "Weather & Calendar settings"
                        pressedToken == SmartHubSectionKeys.NOTIFICATIONS -> "Notifications settings"
                        pressedToken == SmartHubSectionKeys.APP_DRAWER -> "App Drawer settings"
                        else -> null
                    }
                    val onEditContainerAction: (() -> Unit)? = when {
                        pressedQuickContainer != null -> {
                            {
                                val scoped = item.hasCustomOverrides || hubCount > 1
                                ui.openDialog(
                                    LauncherDialog.SmartHubContainerEditor(
                                        existing = if (scoped) pressedQuickContainer.copy(enabled = true) else pressedQuickContainer,
                                        targetHubId = if (scoped) item.id else null
                                    )
                                )
                            }
                        }
                        pressedCanvasWidget != null -> {
                            { ui.editingSmartHubWidgetId = "canvas:${pressedCanvasWidget.id}" }
                        }
                        pressedToken == SmartHubSectionKeys.WEATHER_CALENDAR -> {
                            {
                                val scopeId = if (item.hasCustomOverrides || hubCount > 1) item.id else null
                                ui.openWeatherCalendarSectionSettings(scopeId)
                            }
                        }
                        pressedToken == SmartHubSectionKeys.NOTIFICATIONS -> {
                            {
                                val scopeId = if (item.hasCustomOverrides || hubCount > 1) item.id else null
                                ui.openNotificationsSectionSettings(scopeId)
                            }
                        }
                        pressedToken == SmartHubSectionKeys.APP_DRAWER -> {
                            {
                                val scopeId = if (item.hasCustomOverrides || hubCount > 1) item.id else null
                                ui.openAppDrawerSectionSettings(scopeId)
                            }
                        }
                        else -> null
                    }
                    val removeContainerLabel: String? = when {
                        pressedQuickContainer != null -> "Remove '${pressedQuickContainer.title}'"
                        pressedCanvasWidget != null -> "Remove '${pressedCanvasWidget.title}'"
                        pressedToken == SmartHubSectionKeys.WEATHER_CALENDAR -> "Remove Weather & Calendar"
                        pressedToken == SmartHubSectionKeys.NOTIFICATIONS -> "Remove Notifications"
                        pressedToken == SmartHubSectionKeys.APP_DRAWER -> "Remove App Drawer"
                        else -> null
                    }
                    fun applyHubOverride(
                        showNotif: Boolean? = item.showNotificationsOverride,
                        showWc: Boolean? = item.showWeatherCalendarOverride,
                        showAppDrawer: Boolean? = item.showAppDrawerOverride,
                        containerIds: List<String>? = item.enabledContainerIdsOverride,
                        hubWidgetIds: List<String>? = item.enabledHubWidgetIdsOverride
                    ) {
                        stateHolder.updateSmartHub(item.id) { card ->
                            card.copy(
                                showNotificationsOverride = showNotif,
                                showWeatherCalendarOverride = showWc,
                                showAppDrawerOverride = showAppDrawer,
                                enabledContainerIdsOverride = containerIds,
                                enabledHubWidgetIdsOverride = hubWidgetIds
                            )
                        }
                    }
                    val onRemoveContainerAction: (() -> Unit)? = when {
                        pressedQuickContainer != null -> {
                            {
                                val scoped = stateHolder.removeSmartHubContainerForHub(item.id, pressedQuickContainer.id)
                                callbacks.onShowToast(
                                    if (scoped) "Removed '${pressedQuickContainer.title}' from this Smart Hub"
                                    else "Removed '${pressedQuickContainer.title}' container"
                                )
                            }
                        }
                        pressedCanvasWidget != null -> {
                            {
                                val wid = pressedCanvasWidget.id
                                if (ui.editingSmartHubWidgetId?.contains(wid) == true) {
                                    ui.editingSmartHubWidgetId = null
                                }
                                val scoped = stateHolder.removeSmartHubWidgetForHub(item.id, wid)
                                callbacks.onShowToast(
                                    if (scoped) "Removed '${pressedCanvasWidget.title}' from this Smart Hub"
                                    else "Removed '${pressedCanvasWidget.title}' canvas"
                                )
                            }
                        }
                        pressedToken == SmartHubSectionKeys.WEATHER_CALENDAR -> {
                            {
                                if (togglePerWidgetOverride) {
                                    applyHubOverride(showWc = false)
                                    callbacks.onShowToast("Removed Weather & Calendar from this Smart Hub")
                                } else {
                                    stateHolder.updateSettings { copy(showWeatherCalendarInSmartHub = false) }
                                    callbacks.onShowToast("Weather & Calendar removed")
                                }
                            }
                        }
                        pressedToken == SmartHubSectionKeys.NOTIFICATIONS -> {
                            {
                                if (item.showNotificationsOverride != null || hubCount > 1) {
                                    applyHubOverride(showNotif = false)
                                    callbacks.onShowToast("Removed Notifications from this Smart Hub")
                                } else {
                                    stateHolder.updateSettings { copy(showNotificationsInSmartHub = false) }
                                    callbacks.onShowToast("Notifications removed")
                                }
                            }
                        }
                        pressedToken == SmartHubSectionKeys.APP_DRAWER -> {
                            {
                                if (item.showAppDrawerOverride != null || hubCount > 1) {
                                    applyHubOverride(showAppDrawer = false)
                                    callbacks.onShowToast("Removed App Drawer from this Smart Hub")
                                } else {
                                    stateHolder.updateSettings { copy(showAppDrawerInSmartHub = false) }
                                    callbacks.onShowToast("App Drawer removed from Smart Hub")
                                }
                            }
                        }
                        else -> null
                    }

                    val showsNotificationsInThisHub =
                        item.showNotificationsOverride ?: launcherState.settings.showNotificationsInSmartHub
                    val showNotificationHistoryAction = showsNotificationsInThisHub &&
                        (pressedToken == null || pressedToken == SmartHubSectionKeys.NOTIFICATIONS)

                    WidgetOptionsOverlay(
                        title = pressedQuickContainer?.title
                            ?: pressedCanvasWidget?.title
                            ?: when (pressedToken) {
                                SmartHubSectionKeys.WEATHER_CALENDAR -> "Weather & Calendar"
                                SmartHubSectionKeys.NOTIFICATIONS -> "Notifications"
                                SmartHubSectionKeys.APP_DRAWER -> "App Drawer"
                                else -> "Smart Hub"
                            },
                        spanSubtitle = if (pressedToken != null) {
                            "Smart Hub container • $spanSub"
                        } else if (item.hasCustomOverrides) {
                            "$spanSub • Custom"
                        } else {
                            spanSub
                        },
                        anchorRect = anchor,
                        touchPosition = anchor?.center,
                        headerIconRes = when {
                            pressedToken == SmartHubSectionKeys.WEATHER_CALENDAR -> R.drawable.ic_weather
                            pressedToken == SmartHubSectionKeys.APP_DRAWER -> R.drawable.ic_apps
                            pressedCanvasWidget != null -> R.drawable.ic_widgets
                            pressedQuickContainer != null -> R.drawable.ic_apps
                            showsNotificationsInThisHub -> R.drawable.ic_notifications
                            else -> R.drawable.ic_widgets
                        },
                        onDismiss = { ui.activeContextMenu = null },
                        onResizeAndMove = { ui.resizingWidgetId = item.id },
                        editContainerLabel = editContainerLabel,
                        onEditContainer = onEditContainerAction,
                        onCustomizeHubWidget = { ui.openDialog(LauncherDialog.ConfiguringSmartHub(item.id)) },
                        onWidgetSettings = { ui.openSettings(LauncherSettingsSection.SMART_HUB) },
                        widgetSettingsLabel = "Smart Hub settings",
                        onManageQuickContainers = { ui.openSmartHubContainers(item.id) },
                        onNotificationHistory = if (showNotificationHistoryAction) {
                            { ui.openDialog(LauncherDialog.NotificationHistory) }
                        } else {
                            null
                        },
                        removeContainerLabel = removeContainerLabel,
                        onRemoveContainer = onRemoveContainerAction,
                        onPageOptions = { ui.openDialog(LauncherDialog.HomeMenu) },
                        onRemove = {
                            if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                            NotificationUiRuntimeStore.clearCard(context, item.id)
                            stateHolder.removeHomeItem(item.id)
                            callbacks.onShowToast("Smart Hub removed")
                        }
                    )
                }

                is HomeItem.WeatherCalendarWidget -> {
                    val showW = item.showWeatherOverride ?: launcherState.settings.showWeatherInSmartHub
                    val showC = item.showCalendarOverride ?: launcherState.settings.showCalendarInSmartHub
                    WidgetOptionsOverlay(
                        title = "Weather & Calendar",
                        spanSubtitle = spanSub,
                        anchorRect = anchor,
                        touchPosition = anchor?.center,
                        headerIconRes = R.drawable.ic_weather,
                        onDismiss = { ui.activeContextMenu = null },
                        onResizeAndMove = { ui.resizingWidgetId = item.id },
                        editContainerLabel = if (showW) "Hide Weather on this widget" else "Show Weather on this widget",
                        onEditContainer = {
                            stateHolder.updateWeatherCalendarWidgetOverrides(
                                itemId = item.id,
                                showWeatherOverride = !showW,
                                showCalendarOverride = item.showCalendarOverride
                            )
                        },
                        isWeatherCalendarVisible = showC,
                        toggleSecondaryLabel = if (showC) "Hide Calendar on this widget" else "Show Calendar on this widget",
                        toggleSecondaryIconRes = if (showC) R.drawable.ic_visibility_off else R.drawable.ic_calendar,
                        onToggleWeatherCalendarInSmartHub = {
                            stateHolder.updateWeatherCalendarWidgetOverrides(
                                itemId = item.id,
                                showWeatherOverride = item.showWeatherOverride,
                                showCalendarOverride = !showC
                            )
                        },
                        onWidgetSettings = { ui.openDialog(LauncherDialog.WeatherCalendarSectionSettings()) },
                        widgetSettingsLabel = "Weather & Calendar settings",
                        onPageOptions = { ui.openDialog(LauncherDialog.HomeMenu) },
                        onRemove = {
                            if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                            stateHolder.removeHomeItem(item.id)
                            callbacks.onShowToast("Weather & Calendar widget removed")
                        }
                    )
                }

                is HomeItem.NotificationsWidget -> {
                    val showHeader = item.showHeaderOverride ?: launcherState.settings.showNotificationsHeader
                    val hideBg = item.hideBackgroundOverride ?: launcherState.settings.hideSmartHubBackground
                    WidgetOptionsOverlay(
                        title = "Notifications",
                        spanSubtitle = if (item.hasCustomOverrides) "$spanSub • Custom" else spanSub,
                        anchorRect = anchor,
                        touchPosition = anchor?.center,
                        headerIconRes = R.drawable.ic_notifications,
                        onDismiss = { ui.activeContextMenu = null },
                        onResizeAndMove = { ui.resizingWidgetId = item.id },
                        onCustomizeHubWidget = { ui.openDialog(LauncherDialog.ConfiguringNotificationsWidget(item.id)) },
                        editContainerLabel = if (showHeader) "Hide header bar" else "Show header bar",
                        onEditContainer = {
                            stateHolder.updateNotificationsWidgetOverrides(
                                itemId = item.id,
                                showHeaderOverride = !showHeader,
                                hideBackgroundOverride = item.hideBackgroundOverride,
                                notificationIncludePackagesOverride = item.notificationIncludePackagesOverride,
                                notificationExcludePackagesOverride = item.notificationExcludePackagesOverride,
                                groupNotificationsOverride = item.groupNotificationsOverride,
                                maxVisibleCountOverride = item.maxVisibleCountOverride
                            )
                        },
                        isWeatherCalendarVisible = !hideBg,
                        toggleSecondaryLabel = if (hideBg) "Show card background" else "Hide card background",
                        toggleSecondaryIconRes = if (hideBg) R.drawable.ic_visibility else R.drawable.ic_visibility_off,
                        onToggleWeatherCalendarInSmartHub = {
                            stateHolder.updateNotificationsWidgetOverrides(
                                itemId = item.id,
                                showHeaderOverride = item.showHeaderOverride,
                                hideBackgroundOverride = !hideBg,
                                notificationIncludePackagesOverride = item.notificationIncludePackagesOverride,
                                notificationExcludePackagesOverride = item.notificationExcludePackagesOverride,
                                groupNotificationsOverride = item.groupNotificationsOverride,
                                maxVisibleCountOverride = item.maxVisibleCountOverride
                            )
                        },
                        onWidgetSettings = { ui.openDialog(LauncherDialog.NotificationsSectionSettings()) },
                        widgetSettingsLabel = "Notifications settings",
                        onNotificationHistory = { ui.openDialog(LauncherDialog.NotificationHistory) },
                        onPageOptions = { ui.openDialog(LauncherDialog.HomeMenu) },
                        onRemove = {
                            if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                            NotificationUiRuntimeStore.clearCard(context, item.id)
                            stateHolder.removeHomeItem(item.id)
                            callbacks.onShowToast("Notifications widget removed")
                        }
                    )
                }

                is HomeItem.AppDrawerWidget -> {
                    WidgetOptionsOverlay(
                        title = "App Drawer Widget",
                        spanSubtitle = if (item.hasCustomOverrides) "$spanSub • Custom" else spanSub,
                        anchorRect = anchor,
                        touchPosition = anchor?.center,
                        headerIconRes = R.drawable.ic_apps,
                        onDismiss = { ui.activeContextMenu = null },
                        onResizeAndMove = { ui.resizingWidgetId = item.id },
                        onCustomizeHubWidget = { ui.openDialog(LauncherDialog.ConfiguringAppDrawerWidget(item.id)) },
                        onWidgetSettings = { ui.openSettings(LauncherSettingsSection.APP_DRAWER) },
                        widgetSettingsLabel = "App Drawer settings",
                        onPageOptions = { ui.openDialog(LauncherDialog.HomeMenu) },
                        onRemove = {
                            if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                            stateHolder.removeHomeItem(item.id)
                            callbacks.onShowToast("App Drawer widget removed")
                        }
                    )
                }

                else -> {
                    LaunchedEffect(targetId) { ui.activeContextMenu = null }
                }
            }
        }
    }

    canvasWidgetMenu?.let { target ->
        val canvas = launcherState.smartHubWidgets.firstOrNull { it.id == target.containerId }
        val slot = canvas?.slots?.firstOrNull { it.id == target.slotId }
        if (canvas == null || slot == null) {
            LaunchedEffect(target.containerId, target.slotId) { ui.activeContextMenu = null }
        } else {
            val anchor = remember(target.containerId, target.slotId, target.anchorRect) {
                resolveWidgetPopupAnchor(
                    widgetBounds = target.anchorRect,
                    touch = ui.layout.lastTouchRootPos
                )
            }
            val info = remember(slot.appWidgetId) {
                if (slot.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) null
                else appWidgetManager.getAppWidgetInfo(slot.appWidgetId)
            }
            val label = remember(info, slot.providerComponent, slot.label) {
                runCatching { info?.loadLabel(context.packageManager)?.trim() }.getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?: slot.label.ifBlank {
                        slot.providerComponent?.substringAfterLast('/')?.substringAfterLast('.') ?: "App Widget"
                    }
            }
            val hasConfigure = info?.configure != null
            val canRestore = info == null && !slot.providerComponent.isNullOrBlank()
            val effectivePad = when (slot.removePadding ?: canvas.removePadding) {
                true -> 0
                false -> launcherState.settings.widgetPaddingDp.takeIf { it > 0 } ?: 4
                null -> launcherState.settings.widgetPaddingDp
            }
            val widgetPkg = info?.provider?.packageName
                ?: slot.providerComponent?.substringBefore('/')?.takeIf { it.isNotBlank() }
            val (openWidgetAppLabel, onOpenWidgetApp) = rememberWidgetParentAppAction(
                widgetPkg = widgetPkg,
                appsByKey = appsByKey,
                context = context,
                stateHolder = stateHolder,
                callbacks = callbacks
            )
            val spanSub = "${HomeGridConfig.formatSubSpan(slot.colSpan)}×${HomeGridConfig.formatSubSpan(slot.rowSpan)} cells • ${canvas.title}"
            WidgetOptionsOverlay(
                title = label,
                spanSubtitle = spanSub,
                anchorRect = anchor,
                touchPosition = target.touchPosition ?: anchor?.center,
                isZeroPadding = effectivePad == 0,
                onDismiss = { ui.activeContextMenu = null },
                openAppLabel = openWidgetAppLabel,
                onOpenApp = onOpenWidgetApp,
                onResizeAndMove = {
                    ui.editingSmartHubWidgetId = "${canvas.id}:slot:${slot.id}"
                },
                onWidgetSettings = if (hasConfigure) {
                    { callbacks.onOpenWidgetSettings(slot.appWidgetId) }
                } else {
                    null
                },
                onTogglePadding = {
                    stateHolder.toggleSmartHubWidgetSlotPadding(canvas.id, slot.id)
                },
                onRestoreWidget = if (canRestore) {
                    {
                        slot.providerComponent?.let { comp ->
                            callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindSmartHubWidget(canvas.id, slot.id))
                        }
                    }
                } else {
                    null
                },
                onPageOptions = { ui.openDialog(LauncherDialog.HomeMenu) },
                onRemove = {
                    if (ui.editingSmartHubWidgetId == "${canvas.id}:slot:${slot.id}") {
                        ui.editingSmartHubWidgetId = null
                    }
                    stateHolder.deleteSmartHubWidgetSlot(canvas.id, slot.id)
                    callbacks.onShowToast("Removed widget from ${canvas.title}")
                }
            )
        }
    }
}

private fun resolveWidgetPopupAnchor(
    widgetBounds: Rect?,
    touch: androidx.compose.ui.geometry.Offset?
): Rect? = when {
    touch != null && widgetBounds != null -> {
        val cx = touch.x.coerceIn(widgetBounds.left, widgetBounds.right)
        val cy = touch.y.coerceIn(widgetBounds.top, widgetBounds.bottom)
        Rect(cx - 24f, cy - 24f, cx + 24f, cy + 24f)
    }
    touch != null -> Rect(touch.x - 24f, touch.y - 24f, touch.x + 24f, touch.y + 24f)
    widgetBounds != null -> {
        val c = widgetBounds.center
        Rect(c.x - 24f, c.y - 24f, c.x + 24f, c.y + 24f)
    }
    else -> null
}

@Composable
private fun rememberWidgetParentAppAction(
    widgetPkg: String?,
    appsByKey: Map<String, AppInfo>,
    context: android.content.Context,
    stateHolder: LauncherStateHolder,
    callbacks: LauncherActivityCallbacks
): Pair<String?, (() -> Unit)?> {
    val parentWidgetApp = remember(widgetPkg, appsByKey) {
        widgetPkg?.let { pkg ->
            appsByKey.values.firstOrNull { it.packageName == pkg && it.isPersonalProfile }
                ?: appsByKey.values.firstOrNull { it.packageName == pkg }
        }
    }
    val fallbackLaunchIntent = remember(widgetPkg, parentWidgetApp) {
        if (parentWidgetApp == null && !widgetPkg.isNullOrBlank()) {
            runCatching { context.packageManager.getLaunchIntentForPackage(widgetPkg) }.getOrNull()
        } else {
            null
        }
    }
    val openLabel = remember(parentWidgetApp, fallbackLaunchIntent, widgetPkg) {
        when {
            parentWidgetApp != null -> "Open ${parentWidgetApp.label}"
            fallbackLaunchIntent != null && !widgetPkg.isNullOrBlank() -> runCatching {
                val pm = context.packageManager
                val appLabel = pm.getApplicationLabel(pm.getApplicationInfo(widgetPkg, 0)).toString()
                "Open $appLabel"
            }.getOrDefault("Open app")
            else -> null
        }
    }
    val openAction: (() -> Unit)? = when {
        parentWidgetApp != null -> {
            {
                stateHolder.recordAppLaunch(parentWidgetApp.key)
                callbacks.onLaunchApp(parentWidgetApp)
            }
        }
        fallbackLaunchIntent != null -> {
            {
                val pkg = widgetPkg.orEmpty()
                val live = stateHolder.state
                val timeoutSec = live.settings.appLockTimeoutSeconds
                if (
                    pkg.isNotBlank() &&
                    live.isPackageLocked(pkg) &&
                    !AppLockSessionStore.isPackageUnlocked(pkg, timeoutSec)
                ) {
                    val label = openLabel?.removePrefix("Open ").orEmpty().ifBlank { pkg }
                    callbacks.onAuthenticateUser("Unlock $label", "Verify identity to open $label") {
                        AppLockSessionStore.markPackageUnlocked(pkg, stateHolder.state.settings.appLockTimeoutSeconds)
                        runCatching { context.startActivity(fallbackLaunchIntent) }
                    }
                } else {
                    runCatching { context.startActivity(fallbackLaunchIntent) }
                }
            }
        }
        else -> null
    }
    return openLabel to openAction
}
