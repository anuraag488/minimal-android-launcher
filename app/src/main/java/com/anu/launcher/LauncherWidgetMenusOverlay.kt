package com.anu.launcher
import com.anu.launcher.core.runQuietly

import com.anu.launcher.model.HomeGridConfig

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.bringHomeItemToFront
import com.anu.launcher.data.removeHomeItem
import com.anu.launcher.data.sendHomeItemToBack
import com.anu.launcher.data.setHomeItemPinMode
import com.anu.launcher.data.toggleHomeWidgetPadding
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomeItemPinMode
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.feature.settings.LauncherSettingsSection
import com.anu.launcher.feature.home.WidgetOptionsOverlay
import kotlin.math.roundToInt

@Composable
internal fun LauncherWidgetMenusOverlay(
    targetItemId: String,
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appWidgetManager: AppWidgetManager,
    appsByKey: Map<String, AppInfo>,
    currentPageIndex: Int,
    callbacks: LauncherActivityCallbacks
) {
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val targetId = targetItemId
    val ownerPageIndex = launcherState.pages.indexOfFirst { p -> p.items.any { it.id == targetId } }
    val item = launcherState.pages.getOrNull(ownerPageIndex)?.items?.firstOrNull { it.id == targetId }
    if (item == null) {
        LaunchedEffect(targetId) { ui.activeContextMenu = null }
        return
    }
    val anchor = remember(targetId, ownerPageIndex, currentPageIndex) {
        resolveWidgetPopupAnchor(
            widgetBounds = ui.layout.resolveHomeItemBounds(
                launcherState,
                if (item.pinMode == HomeItemPinMode.ALL_PAGES) currentPageIndex else ownerPageIndex,
                item
            ),
            touch = ui.layout.lastTouchRootPos
        )
    }
    val pinSuffix = when (item.pinMode) {
        HomeItemPinMode.NONE -> ""
        HomeItemPinMode.THIS_PAGE -> " • Pinned"
        HomeItemPinMode.ALL_PAGES -> " • All pages"
    }
    val gridBounds = ui.layout.pageGridBounds[ownerPageIndex] ?: ui.layout.pageGridBounds[-1]
    val safeDensity = ui.layout.densityScale.coerceAtLeast(0.5f)
    val viewportHeightDp = (gridBounds?.height?.div(safeDensity))?.coerceAtLeast(320f) ?: 640f
    val ffRect = item.resolvedFreeformRect(launcherState.subColumns, launcherState.subRows, viewportHeightDp)
    val spanSub = "${ffRect.widthPct.roundToInt()}%×${ffRect.heightDp.roundToInt()}dp • (${ffRect.xPct.roundToInt()}%, ${ffRect.yDp.roundToInt()}dp)$pinSuffix"
    val ownerItems = launcherState.pages.getOrNull(ownerPageIndex)?.items.orEmpty()
    val sameTierItems = ownerItems.filter { it.pinMode == item.pinMode }
    val hasOverlap = sameTierItems.any {
        it.id != item.id && it.resolvedFreeformRect(launcherState.subColumns, launcherState.subRows, viewportHeightDp).overlaps(ffRect)
    }
    val onBringToFront: (() -> Unit)? = if (hasOverlap && sameTierItems.lastOrNull()?.id != item.id) {
        {
            stateHolder.bringHomeItemToFront(item.id)
            callbacks.onShowToast("Brought widget to front")
        }
    } else {
        null
    }
    val onSendToBack: (() -> Unit)? = if (hasOverlap && sameTierItems.firstOrNull()?.id != item.id) {
        {
            stateHolder.sendHomeItemToBack(item.id)
            callbacks.onShowToast("Sent widget to back")
        }
    } else {
        null
    }
    val onSelectPin: (HomeItemPinMode) -> Unit = { mode ->
        stateHolder.setHomeItemPinMode(item.id, mode)
        val msg = when (mode) {
            HomeItemPinMode.NONE -> "Widget unpinned"
            HomeItemPinMode.THIS_PAGE -> "Pinned widget on this page"
            HomeItemPinMode.ALL_PAGES -> "Pinned widget on all pages"
        }
        callbacks.onShowToast(msg)
    }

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
            val restoreProvider = if (info == null) item.providerComponent?.takeIf { it.isNotBlank() } else null
            val pageRemovePadding = launcherState.pages.getOrNull(ownerPageIndex)?.removePadding == true
            val effectivePad = when (item.removePadding) {
                true -> 0
                false -> launcherState.settings.widgetPaddingDp.takeIf { it > 0 } ?: 4
                null -> if (pageRemovePadding) 0 else launcherState.settings.widgetPaddingDp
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
                pinMode = item.pinMode,
                onSelectPinMode = onSelectPin,
                onDismiss = { ui.activeContextMenu = null },
                openAppLabel = openWidgetAppLabel,
                onOpenApp = onOpenWidgetApp,
                onResizeAndMove = { ui.resizingWidgetId = item.id },
                onPositionAndSize = { ui.openDialog(LauncherDialog.HomeItemPositionSize(item.id)) },
                onBringToFront = onBringToFront,
                onSendToBack = onSendToBack,
                onWidgetSettings = if (hasConfigure) {
                    { callbacks.onOpenWidgetSettings(item.appWidgetId) }
                } else {
                    null
                },
                onTogglePadding = { stateHolder.toggleHomeWidgetPadding(item.id) },
                onMoveToFolder = { ui.openDialog(LauncherDialog.MoveWidgetToFolder(item.id)) },
                onRestoreWidget = restoreProvider?.let { provider ->
                    {
                        callbacks.onRequestRebindWidget(provider, WidgetDestination.RebindHomeWidget(item.id))
                    }
                },
                onPageOptions = { ui.openDialog(LauncherDialog.HomeMenu) },
                onRemove = {
                    if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                    stateHolder.removeHomeItem(item.id)
                    callbacks.onShowToast("Widget removed")
                }
            )
        }

        is HomeItem.BuiltinWidget -> {
            val pageRemovePadding = launcherState.pages.getOrNull(ownerPageIndex)?.removePadding == true
            val effectivePad = when (item.removePadding) {
                true -> 0
                false -> launcherState.settings.widgetPaddingDp.takeIf { it > 0 } ?: 4
                null -> if (pageRemovePadding) 0 else launcherState.settings.widgetPaddingDp
            }
            val title = when (item.type) {
                BuiltinWidgetType.ITEMS -> item.itemsConfig?.title?.takeIf { it.isNotBlank() } ?: BuiltinWidgetType.ITEMS.defaultTitle
                else -> item.type.defaultTitle
            }
            val iconRes = when (item.type) {
                BuiltinWidgetType.WEATHER_CALENDAR -> R.drawable.ic_weather
                BuiltinWidgetType.NOTIFICATIONS -> R.drawable.ic_notifications
                BuiltinWidgetType.ITEMS -> R.drawable.ic_apps
                BuiltinWidgetType.APP_DRAWER -> R.drawable.ic_apps
                BuiltinWidgetType.DOCK -> R.drawable.ic_apps
                BuiltinWidgetType.EMPTY -> R.drawable.ic_resize
            }
            val settingsLabel = when (item.type) {
                BuiltinWidgetType.WEATHER_CALENDAR -> "Weather & Calendar settings"
                BuiltinWidgetType.NOTIFICATIONS -> "Notification settings"
                BuiltinWidgetType.ITEMS -> "Configure items"
                BuiltinWidgetType.APP_DRAWER -> "App Drawer settings"
                BuiltinWidgetType.DOCK -> "Customize dock"
                BuiltinWidgetType.EMPTY -> ""
            }
            val onSettingsAction: (() -> Unit)? = when (item.type) {
                BuiltinWidgetType.WEATHER_CALENDAR -> ({ ui.openWeatherCalendarSectionSettings() })
                BuiltinWidgetType.NOTIFICATIONS -> ({ ui.openNotificationsSectionSettings() })
                BuiltinWidgetType.ITEMS -> ({
                    ui.openDialog(
                        LauncherDialog.ItemsWidgetEditor(
                            pageIndex = ownerPageIndex.coerceAtLeast(0),
                            editingItemId = item.id,
                            existing = item.itemsConfig
                        )
                    )
                })
                BuiltinWidgetType.APP_DRAWER -> ({ LauncherSettingsActivity.launch(context, initialSection = LauncherSettingsSection.APP_DRAWER) })
                BuiltinWidgetType.DOCK -> ({ ui.openDialog(LauncherDialog.DockEditor) })
                BuiltinWidgetType.EMPTY -> null
            }
            val secondaryToggle: Triple<String, Int, () -> Unit>? = when (item.type) {
                BuiltinWidgetType.APP_DRAWER -> {
                    val hidden = launcherState.settings.hideAppDrawerWidgetMenuBar
                    Triple(
                        if (hidden) "Show menu bar" else "Hide menu bar",
                        if (hidden) R.drawable.ic_visibility else R.drawable.ic_visibility_off
                    ) {
                        stateHolder.updateSettings { copy(hideAppDrawerWidgetMenuBar = !hidden) }
                        callbacks.onShowToast(if (hidden) "Menu bar shown" else "Menu bar hidden")
                    }
                }
                BuiltinWidgetType.DOCK -> {
                    val shown = launcherState.settings.dockShowBackground
                    Triple(
                        if (shown) "Hide dock background" else "Show dock background",
                        if (shown) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                    ) {
                        stateHolder.updateSettings { copy(dockShowBackground = !shown) }
                        callbacks.onShowToast(if (shown) "Dock background hidden" else "Dock background shown")
                    }
                }
                else -> null
            }
            WidgetOptionsOverlay(
                title = title,
                spanSubtitle = spanSub,
                anchorRect = anchor,
                touchPosition = anchor?.center,
                headerIconRes = iconRes,
                isZeroPadding = effectivePad == 0,
                pinMode = item.pinMode,
                onSelectPinMode = onSelectPin,
                onDismiss = { ui.activeContextMenu = null },
                onResizeAndMove = { ui.resizingWidgetId = item.id },
                onPositionAndSize = { ui.openDialog(LauncherDialog.HomeItemPositionSize(item.id)) },
                onBringToFront = onBringToFront,
                onSendToBack = onSendToBack,
                onWidgetSettings = onSettingsAction,
                widgetSettingsLabel = settingsLabel,
                toggleSecondaryLabel = secondaryToggle?.first,
                toggleSecondaryIconRes = secondaryToggle?.second,
                onToggleSecondaryAction = secondaryToggle?.third,
                onTogglePadding = { stateHolder.toggleHomeWidgetPadding(item.id) },
                onNotificationHistory = if (item.type == BuiltinWidgetType.NOTIFICATIONS) {
                    { ui.openDialog(LauncherDialog.NotificationHistory) }
                } else {
                    null
                },
                onPageOptions = { ui.openDialog(LauncherDialog.HomeMenu) },
                onRemove = {
                    if (ui.resizingWidgetId == item.id) ui.resizingWidgetId = null
                    stateHolder.removeHomeItem(item.id)
                    callbacks.onShowToast("$title removed")
                }
            )
        }

        else -> {
            LaunchedEffect(targetId) { ui.activeContextMenu = null }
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
                callbacks.onLaunchApp(parentWidgetApp)
            }
        }
        fallbackLaunchIntent != null -> {
            {
                val pkg = widgetPkg.orEmpty()
                val label = openLabel?.removePrefix("Open ").orEmpty().ifBlank { pkg }
                stateHolder.runWithPackageUnlock(
                    packageName = pkg,
                    title = "Unlock $label",
                    subtitle = "Verify identity to open $label",
                    callbacks = callbacks
                ) {
                    runQuietly { context.startActivity(fallbackLaunchIntent) }
                }
            }
        }
        else -> null
    }
    return openLabel to openAction
}
