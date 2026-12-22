package com.anu.launcher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherLogger
import com.anu.launcher.data.addDirectWidgetToSmartHub
import com.anu.launcher.data.addPinnedShortcutToDrawer
import com.anu.launcher.data.addPinnedShortcutToFolder
import com.anu.launcher.data.addPinnedShortcutToHome
import com.anu.launcher.data.addWidgetSlotToSmartHubContainer
import com.anu.launcher.data.addWidgetToFolder
import com.anu.launcher.data.addWidgetToHome
import com.anu.launcher.data.assignPinnedShortcutToGesture
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.data.updateBoundFolderWidgetId
import com.anu.launcher.data.updateBoundHomeWidgetId
import com.anu.launcher.data.updateBoundPopupWidgetShortcutId
import com.anu.launcher.data.updateBoundSmartHubWidgetSlotId
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.model.WidgetProviderItem
import com.anu.launcher.service.PendingIntentCompat
import com.anu.launcher.widget.WidgetRepository

internal fun MainActivity.handleCreateShortcutResult(resultCode: Int, data: Intent?) {
    val fallbackPackage = pendingCreateShortcutPackage
    val destination = pendingCreateShortcutDestination
    pendingCreateShortcutPackage = ""
    pendingCreateShortcutDestination = PinDestination.DrawerTarget
    if (resultCode == Activity.RESULT_OK && data != null) {
        val pinned = AppRepository.buildPinnedShortcutFromCreateResult(
            context = this,
            resultData = data,
            fallbackPackage = fallbackPackage
        )
        if (pinned != null) {
            commitPinnedShortcut(pinned, destination)
        } else {
            showToast("No shortcut returned")
        }
    }
}

internal fun MainActivity.handleBindWidgetResult(resultCode: Int, data: Intent?) {
    val widgetId = pendingWidgetId
    val provider = pendingProviderInfo
    if (resultCode == Activity.RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && provider != null) {
        configureOrCompleteWidget(
            widgetId = widgetId,
            providerInfo = provider,
            heightDp = pendingWidgetHeightDp,
            colSpan = pendingWidgetColSpan,
            rowSpan = pendingWidgetRowSpan,
            destination = pendingWidgetDestination
        )
    } else {
        val extraWidgetId = data?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        cleanupPendingWidget()
        if (extraWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && extraWidgetId != widgetId) {
            runCatching { appWidgetHost.deleteAppWidgetId(extraWidgetId) }
        }
    }
}

internal fun MainActivity.handleWidgetConfigureActivityResult(resultCode: Int, data: Intent?) {
    val resultWidgetId = data?.getIntExtra(
        AppWidgetManager.EXTRA_APPWIDGET_ID,
        AppWidgetManager.INVALID_APPWIDGET_ID
    ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
    val hadPendingMeta = pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
    val widgetId = if (hadPendingMeta) pendingWidgetId else resultWidgetId
    val heightDp = pendingWidgetHeightDp
    val colSpan = pendingWidgetColSpan
    val rowSpan = pendingWidgetRowSpan
    val destination = pendingWidgetDestination
    val providerComp = pendingProviderInfo?.provider?.flattenToString()
    clearPendingReferences()
    if (resultCode == Activity.RESULT_OK && hadPendingMeta && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
        commitWidget(widgetId, heightDp, colSpan, rowSpan, destination, providerComp)
    } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
        runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
    }
}

internal fun MainActivity.handleIncomingPinIntent(intent: Intent?) {
    if (intent == null) return
    val action = intent.action
    if (
        action != LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT &&
        action != LauncherApps.ACTION_CONFIRM_PIN_APPWIDGET
    ) {
        return
    }
    val launcherApps = getSystemService(LauncherApps::class.java) ?: return
    val request = runCatching { launcherApps.getPinItemRequest(intent) }.getOrNull() ?: return
    if (request.isValid) {
        pendingSystemPinRequest = request
    }
}

internal fun MainActivity.acceptSystemPinRequest(
    request: LauncherApps.PinItemRequest,
    destination: PinDestination
) {
    pendingSystemPinRequest = null
    if (!request.isValid) {
        showToast("Pin request expired")
        return
    }

    when (request.requestType) {
        LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT -> {
            val info = request.shortcutInfo ?: return
            val accepted = runCatching { request.accept() }.onFailure { err ->
                LauncherLogger.e(MainActivity.ERROR_TAG, "PinItemRequest.accept() failed for shortcut ${info.`package`}/${info.id}", err)
            }.getOrDefault(false)
            if (!accepted) {
                showToast("Unable to pin shortcut")
                return
            }
            val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(this, info)
            commitPinnedShortcut(pinned, destination)
            stateHolder.hydrateShortcutIconAsync(this, info)
            val appCtx = applicationContext
            val pkg = pinned.packageName
            val ids = stateHolder.referencedLauncherShortcutIdsForPackage(pkg)
            runIoTask {
                AppRepository.syncSystemPinnedShortcutsForPackage(appCtx, pkg, ids)
            }
        }

        LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET -> {
            val providerInfo = request.getAppWidgetProviderInfo(this) ?: return
            val widgetId = appWidgetHost.allocateAppWidgetId()
            val extras = Bundle().apply {
                putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            val accepted = runCatching { request.accept(extras) }.onFailure { err ->
                LauncherLogger.e(MainActivity.ERROR_TAG, "PinItemRequest.accept() failed for widget ${providerInfo.provider}", err)
            }.getOrDefault(false)
            if (!accepted) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                showToast("Unable to add widget")
                return
            }
            val metrics = WidgetRepository.computeDefaultMetrics(
                info = providerInfo,
                density = resources.displayMetrics.density
            )
            val providerComp = providerInfo.provider.flattenToString()
            val widgetDest = when (destination) {
                is PinDestination.HomePageTarget -> WidgetDestination.HomePageTarget(destination.pageIndex)
                is PinDestination.FolderTarget -> WidgetDestination.FolderTarget(destination.folderId)
                PinDestination.DrawerTarget,
                is PinDestination.GestureTarget -> WidgetDestination.HomePageTarget(stateHolder.state.safePrimaryPageIndex)
            }
            commitWidget(
                widgetId = widgetId,
                heightDp = metrics.defaultHeightDp,
                colSpan = metrics.defaultColSpan,
                rowSpan = metrics.defaultRowSpan,
                destination = widgetDest,
                providerComponent = providerComp
            )
        }
    }
}

internal fun MainActivity.reconfigureWidget(appWidgetId: Int) {
    if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
    val info = appWidgetManager.getAppWidgetInfo(appWidgetId)
    if (info?.configure == null) {
        showToast("This widget has no settings")
        return
    }
    runCatching {
        appWidgetHost.startAppWidgetConfigureActivityForResult(
            this,
            appWidgetId,
            0,
            MainActivity.REQUEST_RECONFIGURE_WIDGET,
            PendingIntentCompat.buildBackgroundStartOptions()
        )
    }.onFailure { err ->
        LauncherLogger.e(MainActivity.ERROR_TAG, "Failed to open widget settings for widgetId=$appWidgetId", err)
        showToast("Unable to open widget settings")
    }
}

internal fun MainActivity.startSavedWidgetRebind(providerComponent: String, destination: WidgetDestination) {
    val targetComp = ComponentName.unflattenFromString(providerComponent)
    val info = appWidgetManager.installedProviders.firstOrNull { it.provider == targetComp }
    if (info == null) {
        showToast("Widget app is not installed on this device")
        return
    }
    val metrics = WidgetRepository.computeDefaultMetrics(
        info = info,
        density = resources.displayMetrics.density
    )
    val item = WidgetProviderItem(
        providerInfo = info,
        label = info.loadLabel(packageManager),
        appName = info.provider.packageName,
        defaultHeightDp = metrics.defaultHeightDp,
        defaultColSpan = metrics.defaultColSpan,
        defaultRowSpan = metrics.defaultRowSpan,
        preview = null
    )
    startWidgetBindFlow(item, destination)
}

internal fun MainActivity.startWidgetBindFlow(item: WidgetProviderItem, destination: WidgetDestination) {
    cleanupPendingWidget()
    val widgetId = appWidgetHost.allocateAppWidgetId()
    pendingWidgetId = widgetId
    pendingProviderInfo = item.providerInfo
    pendingWidgetHeightDp = item.defaultHeightDp
    pendingWidgetColSpan = item.defaultColSpan
    pendingWidgetRowSpan = item.defaultRowSpan
    pendingWidgetDestination = destination

    val allowed = appWidgetManager.bindAppWidgetIdIfAllowed(
        widgetId,
        item.providerInfo.provider
    )
    if (allowed) {
        configureOrCompleteWidget(
            widgetId = widgetId,
            providerInfo = item.providerInfo,
            heightDp = item.defaultHeightDp,
            colSpan = item.defaultColSpan,
            rowSpan = item.defaultRowSpan,
            destination = destination
        )
    } else {
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, item.providerInfo.provider)
        }
        runCatching {
            bindWidgetLauncher.launch(intent)
        }.onFailure { err ->
            LauncherLogger.e(MainActivity.ERROR_TAG, "Failed to launch ACTION_APPWIDGET_BIND for ${item.providerInfo.provider}", err)
            cleanupPendingWidget()
            showToast("Unable to bind widget")
        }
    }
}

internal fun MainActivity.configureOrCompleteWidget(
    widgetId: Int,
    providerInfo: AppWidgetProviderInfo,
    heightDp: Int,
    colSpan: Int,
    rowSpan: Int,
    destination: WidgetDestination
) {
    val isConfigOptional = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        (providerInfo.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
    } else {
        false
    }
    val providerComp = providerInfo.provider.flattenToString()

    if (providerInfo.configure != null && !isConfigOptional) {
        runCatching {
            appWidgetHost.startAppWidgetConfigureActivityForResult(
                this,
                widgetId,
                0,
                MainActivity.REQUEST_CONFIGURE_WIDGET,
                PendingIntentCompat.buildBackgroundStartOptions()
            )
        }.onFailure { err ->
            LauncherLogger.w(MainActivity.ERROR_TAG, "Widget configure activity failed for $providerComp; committing widget anyway", err)
            clearPendingReferences()
            commitWidget(widgetId, heightDp, colSpan, rowSpan, destination, providerComp)
        }
    } else {
        clearPendingReferences()
        commitWidget(widgetId, heightDp, colSpan, rowSpan, destination, providerComp)
    }
}

internal fun MainActivity.commitWidget(
    widgetId: Int,
    heightDp: Int,
    colSpan: Int,
    rowSpan: Int,
    destination: WidgetDestination,
    providerComponent: String?
) {
    LauncherLogger.i(
        MainActivity.ERROR_TAG,
        "commitWidget id=$widgetId dest=${destination::class.simpleName} span=${colSpan}x${rowSpan} h=${heightDp}dp provider=${providerComponent ?: "unknown"}"
    )
    when (destination) {
        is WidgetDestination.HomePageTarget -> {
            stateHolder.addWidgetToHome(
                appWidgetId = widgetId,
                colSpanFullCells = colSpan,
                rowSpanFullCells = rowSpan,
                pageIndex = destination.pageIndex,
                providerComponent = providerComponent
            )
            showToast("Widget added to Home")
        }
        is WidgetDestination.FolderTarget -> {
            val added = stateHolder.addWidgetToFolder(
                folderId = destination.folderId,
                appWidgetId = widgetId,
                heightDp = heightDp,
                providerComponent = providerComponent
            )
            if (!added) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            } else {
                val folderName = stateHolder.state.folders[destination.folderId]?.name ?: "folder"
                showToast("Widget added to $folderName")
            }
        }
        is WidgetDestination.RebindHomeWidget -> {
            val rebound = stateHolder.updateBoundHomeWidgetId(
                itemId = destination.itemId,
                newAppWidgetId = widgetId,
                providerComponent = providerComponent
            )
            if (!rebound) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            } else {
                showToast("Widget restored")
            }
        }
        is WidgetDestination.SmartHubContainerTarget -> {
            val info = appWidgetManager.getAppWidgetInfo(widgetId)
            val widgetLabel = runCatching { info?.loadLabel(packageManager)?.trim() }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: providerComponent?.substringAfterLast('/')?.substringAfterLast('.')
                ?: "Widget"
            val added = stateHolder.addWidgetSlotToSmartHubContainer(
                containerId = destination.containerId,
                label = widgetLabel,
                appWidgetId = widgetId,
                heightDp = heightDp,
                providerComponent = providerComponent
            )
            if (!added) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            } else {
                val containerTitle = stateHolder.state.smartHubWidgets
                    .firstOrNull { it.id == destination.containerId }?.title ?: "widget container"
                showToast("Added '$widgetLabel' to $containerTitle")
            }
        }
        is WidgetDestination.SmartHubDirectWidgetTarget -> {
            val info = appWidgetManager.getAppWidgetInfo(widgetId)
            val widgetLabel = runCatching { info?.loadLabel(packageManager)?.trim() }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: providerComponent?.substringAfterLast('/')?.substringAfterLast('.')
                ?: "Widget"
            val created = stateHolder.addDirectWidgetToSmartHub(
                label = widgetLabel,
                appWidgetId = widgetId,
                heightDp = heightDp,
                providerComponent = providerComponent,
                targetHubId = destination.targetHubId
            )
            if (created == null) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            } else {
                showToast("Added '${created.title}' to Smart Hub")
            }
        }
        is WidgetDestination.RebindFolderWidget -> {
            val rebound = stateHolder.updateBoundFolderWidgetId(
                folderId = destination.folderId,
                folderWidgetId = destination.folderWidgetId,
                newAppWidgetId = widgetId,
                providerComponent = providerComponent
            )
            if (!rebound) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            } else {
                showToast("Folder widget restored")
            }
        }
        is WidgetDestination.RebindSmartHubWidget -> {
            val rebound = stateHolder.updateBoundSmartHubWidgetSlotId(
                hubWidgetId = destination.hubWidgetId,
                slotId = destination.slotId,
                newAppWidgetId = widgetId,
                providerComponent = providerComponent
            )
            if (!rebound) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            } else {
                showToast("Smart Hub widget restored")
            }
        }
        is WidgetDestination.PopupWidgetShortcutTarget -> {
            val info = appWidgetManager.getAppWidgetInfo(widgetId)
            val widgetLabel = runCatching { info?.loadLabel(packageManager)?.trim() }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: providerComponent?.substringAfterLast('/')?.substringAfterLast('.')
                ?: "Popup Widget"
            val pkg = info?.provider?.packageName
                ?: providerComponent?.substringBefore('/')
            val iconDrawable = runCatching {
                info?.loadIcon(this, DisplayMetrics.DENSITY_HIGH)
            }.getOrNull() ?: pkg?.let { p ->
                runCatching { packageManager.getApplicationIcon(p) }.getOrNull()
            }
            val iconBase64 = iconDrawable?.let { AppRepository.drawableToBase64Png(it, 144) }
            val popupSc = LauncherBuiltinShortcuts.popupWidgetShortcut(
                label = widgetLabel,
                appWidgetId = widgetId,
                providerComponent = providerComponent,
                heightDp = heightDp.coerceIn(
                    LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
                    LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
                ),
                iconBase64 = iconBase64
            )
            if (!commitPinnedShortcut(popupSc, destination.pinDestination, itemKind = "Popup widget")) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            }
        }
        is WidgetDestination.RebindPopupWidgetShortcut -> {
            val rebound = stateHolder.updateBoundPopupWidgetShortcutId(
                shortcutId = destination.shortcutId,
                newAppWidgetId = widgetId,
                providerComponent = providerComponent
            )
            if (!rebound) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            } else {
                showToast("Popup widget restored")
            }
        }
    }
}

internal fun MainActivity.commitPinnedShortcut(
    shortcut: PinnedShortcut,
    destination: PinDestination,
    itemKind: String = "Shortcut"
): Boolean = when (destination) {
    is PinDestination.HomePageTarget -> {
        stateHolder.addPinnedShortcutToHome(shortcut, destination.pageIndex)
        showToast("$itemKind '${shortcut.label}' added to Page ${destination.pageIndex + 1}")
        true
    }
    is PinDestination.FolderTarget -> {
        val ok = stateHolder.addPinnedShortcutToFolder(shortcut, destination.folderId)
        if (ok) {
            val fName = stateHolder.state.folders[destination.folderId]?.name ?: "folder"
            showToast("$itemKind '${shortcut.label}' added to $fName")
        }
        ok
    }
    PinDestination.DrawerTarget -> {
        val added = stateHolder.addPinnedShortcutToDrawer(shortcut)
        showToast(
            if (added) "$itemKind '${shortcut.label}' added to App Drawer"
            else "'${shortcut.label}' is already in App Drawer"
        )
        true
    }
    is PinDestination.GestureTarget -> {
        stateHolder.assignPinnedShortcutToGesture(destination.slot, shortcut)
        showToast("$itemKind '${shortcut.label}' set for ${destination.slot.label}")
        true
    }
}

internal fun MainActivity.cleanupPendingWidget() {
    val widgetId = pendingWidgetId
    clearPendingReferences()
    if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
        runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
    }
}

internal fun MainActivity.clearPendingReferences() {
    pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    pendingProviderInfo = null
}

internal fun MainActivity.launchCreateShortcutActivity(
    item: CreateShortcutActivityItem,
    destination: PinDestination
) {
    pendingCreateShortcutDestination = destination
    pendingCreateShortcutPackage = item.packageName
    val intent = Intent(Intent.ACTION_CREATE_SHORTCUT).apply {
        component = ComponentName(item.packageName, item.activityName)
    }
    runCatching {
        createShortcutLauncher.launch(intent)
    }.onFailure { err ->
        LauncherLogger.e(MainActivity.ERROR_TAG, "Failed to open shortcut creator ${item.packageName}/${item.activityName}", err)
        showToast("Unable to open shortcut creator")
    }
}
