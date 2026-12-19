package com.anu.launcher

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.HomeItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.WidgetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.anu.launcher.data.LauncherLogger
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import com.anu.launcher.data.reconcileInstalledApps
import androidx.compose.runtime.derivedStateOf
import com.anu.launcher.model.AppInfo
import com.anu.launcher.data.IconPackRepository
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import com.anu.launcher.data.UserProfileRepository

private fun applyAppCustomizations(
    apps: List<AppInfo>,
    customLabels: Map<String, String>,
    searchAliases: Map<String, String>
): List<AppInfo> {
    if (apps.isEmpty()) return apps
    var anyChanged = false
    val mapped = apps.map { app ->
        val customLabel = customLabels[app.key]?.trim().orEmpty()
        val effectiveLabel = customLabel.ifEmpty { app.originalLabel }
        val effectiveAliases = searchAliases[app.key]?.trim().orEmpty()
        if (app.label == effectiveLabel && app.searchAliases == effectiveAliases) {
            app
        } else {
            anyChanged = true
            app.copy(
                label = effectiveLabel,
                searchAliases = effectiveAliases
            )
        }
    }
    return if (anyChanged) mapped.sortedBy { it.label.lowercase() } else apps
}

private sealed interface PendingPackageEvent {
    data object Added : PendingPackageEvent
    data object Removed : PendingPackageEvent
    data class Changed(val components: Set<String>?) : PendingPackageEvent
}

@Composable
internal fun LauncherDataEffects(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appWidgetManager: AppWidgetManager,
    callbacks: LauncherActivityCallbacks,
    isActivityStarted: Boolean,
    resumeTick: Int,
    permissionTick: Int,
    hasLocationPermission: Boolean,
    hasCalendarPermission: Boolean,
    hasContactsPermission: Boolean
) {
    val context = LocalContext.current
    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val isScreenInteractive: () -> Boolean = {
        powerManager?.isInteractive != false
    }

    LauncherNotificationConfigSyncEffect(stateHolder = stateHolder)

    LauncherWeatherSyncEffects(
        ui = ui,
        stateHolder = stateHolder,
        isActivityStarted = isActivityStarted,
        resumeTick = resumeTick,
        hasLocationPermission = hasLocationPermission,
        isScreenInteractive = isScreenInteractive
    )

    LauncherCalendarSyncEffects(
        ui = ui,
        stateHolder = stateHolder,
        isActivityStarted = isActivityStarted,
        resumeTick = resumeTick,
        permissionTick = permissionTick,
        hasCalendarPermission = hasCalendarPermission,
        isScreenInteractive = isScreenInteractive
    )

    LauncherSystemBarAppearanceEffect(
        ui = ui,
        stateHolder = stateHolder,
        callbacks = callbacks
    )

    LauncherPackageAndAppSyncEffects(
        ui = ui,
        stateHolder = stateHolder,
        hasContactsPermission = hasContactsPermission,
        resumeTick = resumeTick,
        permissionTick = permissionTick
    )

    LauncherSearchAndPickerEffects(
        ui = ui,
        stateHolder = stateHolder,
        appWidgetManager = appWidgetManager,
        hasContactsPermission = hasContactsPermission,
        resumeTick = resumeTick,
        permissionTick = permissionTick
    )
}

@Composable
private fun LauncherNotificationConfigSyncEffect(
    stateHolder: LauncherStateHolder
) {
    val notifConfig = stateHolder.notificationConfigSlice
    LaunchedEffect(notifConfig) {
        NotificationHub.updateConfig(
            newRules = notifConfig.rules,
            historyEnabled = notifConfig.historyEnabled,
            historyLimit = notifConfig.historyLimit,
            hideOngoing = notifConfig.hideOngoingNotifications
        )
    }
}

@Composable
private fun LauncherSystemBarAppearanceEffect(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    callbacks: LauncherActivityCallbacks
) {
    val palette = LocalLauncherPalette.current
    val systemBarSlice = stateHolder.systemBarSlice
    val lightStatusBarIcons = when {
        !systemBarSlice.transparentStatusBar -> false
        ui.isDrawerOpen && systemBarSlice.drawerHeightPercent >= 100 -> !palette.isDark
        else -> palette.homeUsesDarkText
    }
    val lightNavBarIcons = when {
        !systemBarSlice.transparentNavigationBar -> false
        ui.isDrawerOpen -> !palette.isDark
        else -> palette.homeUsesDarkText
    }
    LaunchedEffect(lightStatusBarIcons, lightNavBarIcons) {
        callbacks.onUpdateSystemBarAppearance(lightStatusBarIcons, lightNavBarIcons)
    }
}

@Composable
private fun LauncherPackageAndAppSyncEffects(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    hasContactsPermission: Boolean,
    resumeTick: Int,
    permissionTick: Int
) {
    val context = LocalContext.current
    val iconStyle = stateHolder.iconStyleSlice
    val pinnedShortcuts = stateHolder.pinnedShortcutsSlice
    val cachedContacts = stateHolder.cachedContactsSlice
    val appCustomization = stateHolder.appCustomizationSlice
    val pendingPackageEvents = remember { LinkedHashMap<String, PendingPackageEvent>() }
    val packageEventSignal = remember { Channel<Unit>(Channel.CONFLATED) }
    val latestIconStyle by rememberUpdatedState(iconStyle)
    val latestAppCustomization by rememberUpdatedState(appCustomization)

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                val pkg = intent.data?.schemeSpecificPart.orEmpty()
                if (pkg == context.packageName) return
                if (
                    action == Intent.ACTION_PACKAGE_REMOVED &&
                    intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                ) {
                    return
                }
                if (pkg.isBlank()) {
                    ui.refreshTrigger++
                    ui.widgetPackageRefreshEpoch++
                    return
                }
                val incoming: PendingPackageEvent = when (action) {
                    Intent.ACTION_PACKAGE_ADDED -> PendingPackageEvent.Added
                    Intent.ACTION_PACKAGE_REMOVED -> PendingPackageEvent.Removed
                    Intent.ACTION_PACKAGE_CHANGED -> {
                        val changedComponents = intent.getStringArrayExtra(Intent.EXTRA_CHANGED_COMPONENT_NAME_LIST)
                            ?.filter { it.isNotBlank() }
                            ?.toSet()
                            ?.takeIf { it.isNotEmpty() }
                        PendingPackageEvent.Changed(changedComponents)
                    }
                    else -> return
                }
                synchronized(pendingPackageEvents) {
                    val existing = pendingPackageEvents[pkg]
                    pendingPackageEvents[pkg] = when {
                        existing == null -> incoming
                        incoming is PendingPackageEvent.Added -> PendingPackageEvent.Added
                        incoming is PendingPackageEvent.Removed -> PendingPackageEvent.Removed
                        existing is PendingPackageEvent.Added -> PendingPackageEvent.Added
                        existing is PendingPackageEvent.Removed -> PendingPackageEvent.Changed(null)
                        existing is PendingPackageEvent.Changed && incoming is PendingPackageEvent.Changed -> {
                            val merged = if (existing.components == null || incoming.components == null) {
                                null
                            } else {
                                existing.components + incoming.components
                            }
                            PendingPackageEvent.Changed(merged)
                        }
                        else -> incoming
                    }
                }
                packageEventSignal.trySend(Unit)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)

        val profileReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                ui.profileRefreshTick++
                ui.refreshTrigger++
            }
        }
        val profileFilter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
            addAction("android.intent.action.PROFILE_ADDED")
            addAction("android.intent.action.PROFILE_REMOVED")
            addAction("android.intent.action.PROFILE_AVAILABLE")
            addAction("android.intent.action.PROFILE_UNAVAILABLE")
            addAction("android.intent.action.PROFILE_ACCESSIBLE")
            addAction("android.intent.action.PROFILE_INACCESSIBLE")
        }
        ContextCompat.registerReceiver(context, profileReceiver, profileFilter, ContextCompat.RECEIVER_EXPORTED)

        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val myHandle = Process.myUserHandle()
        val launcherAppsCallback = if (launcherApps != null) {
            object : LauncherApps.Callback() {
                private fun handleProfilePackageEvent(user: UserHandle) {
                    if (user != myHandle) {
                        ui.profileRefreshTick++
                        ui.refreshTrigger++
                    }
                }
                override fun onPackageRemoved(packageName: String, user: UserHandle) = handleProfilePackageEvent(user)
                override fun onPackageAdded(packageName: String, user: UserHandle) = handleProfilePackageEvent(user)
                override fun onPackageChanged(packageName: String, user: UserHandle) = handleProfilePackageEvent(user)
                override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = handleProfilePackageEvent(user)
                override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = handleProfilePackageEvent(user)
            }.also { cb ->
                runCatching { launcherApps.registerCallback(cb, Handler(Looper.getMainLooper())) }
            }
        } else {
            null
        }

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { context.unregisterReceiver(profileReceiver) }
            if (launcherApps != null && launcherAppsCallback != null) {
                runCatching { launcherApps.unregisterCallback(launcherAppsCallback) }
            }
        }
    }

    LaunchedEffect(context, resumeTick, ui.profileRefreshTick) {
        val latestProfiles = UserProfileRepository.loadProfiles(context)
        val prevProfiles = ui.deviceProfiles
        ui.deviceProfiles = latestProfiles
        if (prevProfiles.isNotEmpty() && prevProfiles != latestProfiles) {
            ui.refreshTrigger++
        }
    }

    LaunchedEffect(context) {
        for (signal in packageEventSignal) {
            delay(150L)
            while (isActive) {
                val batch = synchronized(pendingPackageEvents) {
                    if (pendingPackageEvents.isEmpty()) {
                        emptyMap()
                    } else {
                        LinkedHashMap(pendingPackageEvents).also { pendingPackageEvents.clear() }
                    }
                }
                if (batch.isEmpty()) break
                if (ui.allApps.isEmpty()) {
                    ui.refreshTrigger++
                    ui.widgetPackageRefreshEpoch++
                    break
                }

                val activeIconStyle = latestIconStyle
                val currentSnapshot = stateHolder.state
                fun hasWidgetForPackage(pkg: String): Boolean {
                    val prefix = "$pkg/"
                    return currentSnapshot.pages.any { page ->
                        page.items.any { it is HomeItem.Widget && it.providerComponent?.startsWith(prefix) == true }
                    } || currentSnapshot.folders.values.any { folder ->
                        folder.widgets.any { it.providerComponent?.startsWith(prefix) == true }
                    } || currentSnapshot.smartHubWidgets.any { hw ->
                        hw.slots.any { it.providerComponent?.startsWith(prefix) == true }
                    } || currentSnapshot.pinnedShortcuts.values.any { sc ->
                        sc.popupWidgetProvider?.startsWith(prefix) == true
                    }
                }

                var currentApps = ui.allApps
                var anyAppsChanged = false
                var activeIconPackTouched = false
                var shouldRefreshWidgets = false
                val activePackPkg = activeIconStyle.iconPackPackage
                val updatedPackages = HashSet<String>()
                val updatedWidgetPackages = HashSet<String>()

                for ((pkg, event) in batch) {
                    if (activePackPkg.isNotBlank() && pkg == activePackPkg) {
                        IconPackRepository.invalidateCache(pkg)
                        activeIconPackTouched = true
                    }
                    val existingForPkg = currentApps.filter { it.packageName == pkg && it.isPersonalProfile }
                    val hasPlacedWidget = hasWidgetForPackage(pkg)
                    when (event) {
                        PendingPackageEvent.Removed -> {
                            AppRepository.evictPackageCache(pkg)
                            updatedPackages.add(pkg)
                            if (existingForPkg.isNotEmpty()) {
                                currentApps = currentApps.filterNot { it.packageName == pkg && it.isPersonalProfile }
                                anyAppsChanged = true
                                shouldRefreshWidgets = true
                            }
                            if (hasPlacedWidget) {
                                shouldRefreshWidgets = true
                                updatedWidgetPackages.add(pkg)
                            }
                            LauncherLogger.d(
                                "LauncherData",
                                "PACKAGE_REMOVED evicted pkg=$pkg (removed ${existingForPkg.size} launcher activities)"
                            )
                        }
                        PendingPackageEvent.Added -> {
                            val reloadedForPkg = AppRepository.loadLaunchableAppsForPackage(
                                context = context,
                                packageName = pkg,
                                iconShape = activeIconStyle.iconShape,
                                reshapeLegacyIcons = activeIconStyle.reshapeLegacyIcons,
                                normalizeIconSizes = activeIconStyle.normalizeIconSizes,
                                iconPackPackage = activeIconStyle.iconPackPackage,
                                changedComponents = null,
                                existingPackageApps = existingForPkg
                            )
                            updatedPackages.add(pkg)
                            if (reloadedForPkg != null && (existingForPkg.isNotEmpty() || reloadedForPkg.isNotEmpty())) {
                                currentApps = (currentApps.filterNot { it.packageName == pkg && it.isPersonalProfile } + reloadedForPkg)
                                    .sortedBy { it.label.lowercase() }
                                anyAppsChanged = true
                                shouldRefreshWidgets = true
                            }
                            if (hasPlacedWidget) {
                                shouldRefreshWidgets = true
                                updatedWidgetPackages.add(pkg)
                            }
                            LauncherLogger.d(
                                "LauncherData",
                                "PACKAGE_ADDED reloaded pkg=$pkg (${reloadedForPkg?.size ?: 0} launcher activities)"
                            )
                        }
                        is PendingPackageEvent.Changed -> {
                            val reloadedForPkg = AppRepository.loadLaunchableAppsForPackage(
                                context = context,
                                packageName = pkg,
                                iconShape = activeIconStyle.iconShape,
                                reshapeLegacyIcons = activeIconStyle.reshapeLegacyIcons,
                                normalizeIconSizes = activeIconStyle.normalizeIconSizes,
                                iconPackPackage = activeIconStyle.iconPackPackage,
                                changedComponents = event.components,
                                existingPackageApps = existingForPkg
                            )
                            if (reloadedForPkg != null) {
                                updatedPackages.add(pkg)
                                shouldRefreshWidgets = true
                                if (existingForPkg.isNotEmpty() || reloadedForPkg.isNotEmpty()) {
                                    currentApps = (currentApps.filterNot { it.packageName == pkg && it.isPersonalProfile } + reloadedForPkg)
                                        .sortedBy { it.label.lowercase() }
                                    anyAppsChanged = true
                                }
                                if (hasPlacedWidget) {
                                    updatedWidgetPackages.add(pkg)
                                }
                                LauncherLogger.d(
                                    "LauncherData",
                                    "PACKAGE_CHANGED reloaded pkg=$pkg (${reloadedForPkg.size} launcher activities)"
                                )
                            } else if (hasPlacedWidget) {
                                shouldRefreshWidgets = true
                                updatedWidgetPackages.add(pkg)
                            } else if (event.components == null) {
                                shouldRefreshWidgets = true
                            }
                        }
                    }
                }

                if (anyAppsChanged) {
                    ContactsRepository.invalidateSearchCache()
                    val customizedApps = applyAppCustomizations(
                        apps = currentApps,
                        customLabels = latestAppCustomization.customAppLabels,
                        searchAliases = latestAppCustomization.appSearchAliases
                    )
                    ui.allApps = customizedApps
                    stateHolder.reconcileInstalledApps(customizedApps)
                }
                val latestShortcuts = stateHolder.state.pinnedShortcuts
                if (updatedPackages.isNotEmpty() && latestShortcuts.values.any { it.packageName in updatedPackages }) {
                    ui.shortcutIcons = AppRepository.loadPinnedShortcutIcons(
                        context = context,
                        shortcuts = latestShortcuts,
                        iconShape = activeIconStyle.iconShape,
                        reshapeLegacyIcons = activeIconStyle.reshapeLegacyIcons,
                        normalizeIconSizes = activeIconStyle.normalizeIconSizes
                    )
                }
                updatedWidgetPackages.forEach { pkg ->
                    ui.widgetPackageEpochs[pkg] = (ui.widgetPackageEpochs[pkg] ?: 0) + 1
                }
                if (activeIconPackTouched) {
                    ui.refreshTrigger++
                }
                if (shouldRefreshWidgets) {
                    ui.widgetPackageRefreshEpoch++
                }

                val hasMore = synchronized(pendingPackageEvents) { pendingPackageEvents.isNotEmpty() }
                if (hasMore) {
                    delay(150L)
                } else {
                    break
                }
            }
        }
    }

    LaunchedEffect(
        ui.refreshTrigger,
        iconStyle
    ) {
        if (ui.refreshTrigger > 0) {
            delay(150L)
        }
        val loadedApps = AppRepository.loadLaunchableApps(
            context = context,
            iconShape = iconStyle.iconShape,
            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
            normalizeIconSizes = iconStyle.normalizeIconSizes,
            iconPackPackage = iconStyle.iconPackPackage
        )
        val customizedApps = applyAppCustomizations(
            apps = loadedApps,
            customLabels = latestAppCustomization.customAppLabels,
            searchAliases = latestAppCustomization.appSearchAliases
        )
        ui.allApps = customizedApps
        stateHolder.reconcileInstalledApps(customizedApps)
        LauncherLogger.d(
            "LauncherData",
            "Loaded ${customizedApps.size} apps (shape=${iconStyle.iconShape.storageKey} reshape=${iconStyle.reshapeLegacyIcons} norm=${iconStyle.normalizeIconSizes})"
        )
    }

    LaunchedEffect(appCustomization) {
        if (ui.allApps.isEmpty()) return@LaunchedEffect
        val updated = applyAppCustomizations(
            apps = ui.allApps,
            customLabels = appCustomization.customAppLabels,
            searchAliases = appCustomization.appSearchAliases
        )
        if (updated != ui.allApps) {
            ui.allApps = updated
        }
    }

    LaunchedEffect(
        ui.refreshTrigger,
        pinnedShortcuts,
        iconStyle
    ) {
        ui.shortcutIcons = AppRepository.loadPinnedShortcutIcons(
            context = context,
            shortcuts = pinnedShortcuts,
            iconShape = iconStyle.iconShape,
            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
            normalizeIconSizes = iconStyle.normalizeIconSizes
        )
    }

    LaunchedEffect(
        cachedContacts,
        hasContactsPermission,
        iconStyle.iconShape,
        permissionTick
    ) {
        ui.cachedContactPhotos = ContactsRepository.loadContactPhotos(
            context = context,
            contacts = cachedContacts,
            iconShape = iconStyle.iconShape
        )
    }
}

@Composable
private fun LauncherSearchAndPickerEffects(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appWidgetManager: AppWidgetManager,
    hasContactsPermission: Boolean,
    resumeTick: Int,
    permissionTick: Int
) {
    val context = LocalContext.current
    val iconStyle = stateHolder.iconStyleSlice
    LaunchedEffect(
        ui.isDrawerOpen,
        ui.drawerSearchQuery,
        iconStyle,
        ui.refreshTrigger,
        ui.widgetPackageRefreshEpoch,
        resumeTick
    ) {
        val q = ui.drawerSearchQuery.trim()
        if (!ui.isDrawerOpen || q.isEmpty()) {
            ui.appShortcutSearchResults = emptyList()
            return@LaunchedEffect
        }
        delay(90L)
        ui.appShortcutSearchResults = AppRepository.searchAppShortcuts(
            context = context,
            query = q,
            iconShape = iconStyle.iconShape,
            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
            normalizeIconSizes = iconStyle.normalizeIconSizes
        )
    }

    LaunchedEffect(
        ui.isDrawerOpen,
        ui.drawerSearchQuery,
        hasContactsPermission,
        iconStyle.iconShape,
        ui.refreshTrigger,
        ui.widgetPackageRefreshEpoch,
        resumeTick,
        permissionTick
    ) {
        val q = ui.drawerSearchQuery.trim()
        if (!ui.isDrawerOpen || q.isEmpty() || !hasContactsPermission) {
            ui.contactSearchResults = emptyList()
            return@LaunchedEffect
        }
        delay(100L)
        ui.contactSearchResults = ContactsRepository.searchContacts(
            context = context,
            query = q,
            iconShape = iconStyle.iconShape
        )
    }

    val activeAppMenu by remember(ui) { derivedStateOf { ui.activeAppMenuTarget } }
    LaunchedEffect(activeAppMenu?.app?.key) {
        val target = activeAppMenu
        if (target == null) {
            ui.appMenuShortcuts = emptyList()
            ui.appMenuCreateShortcuts = emptyList()
            ui.appMenuWidgets = emptyList()
        } else {
            ui.hasShortcutPermission = AppRepository.hasShortcutPermission(context)
            val (shortcuts, createShortcuts, widgets) = withContext(Dispatchers.IO) {
                coroutineScope {
                    val scDeferred = async {
                        AppRepository.loadAppShortcuts(
                            context = context,
                            app = target.app,
                            iconShape = iconStyle.iconShape,
                            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                            normalizeIconSizes = iconStyle.normalizeIconSizes
                        )
                    }
                    val createDeferred = async {
                        AppRepository.loadCreateShortcutsForPackage(
                            context = context,
                            packageName = target.app.packageName,
                            iconShape = iconStyle.iconShape,
                            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                            normalizeIconSizes = iconStyle.normalizeIconSizes
                        )
                    }
                    val widgetsDeferred = async {
                        WidgetRepository.loadWidgetsForPackage(context, appWidgetManager, target.app.packageName)
                    }
                    Triple(scDeferred.await(), createDeferred.await(), widgetsDeferred.await())
                }
            }
            if (ui.activeAppMenuTarget?.app?.key == target.app.key) {
                ui.appMenuShortcuts = shortcuts
                ui.appMenuCreateShortcuts = createShortcuts
                ui.appMenuWidgets = widgets
            }
        }
    }

    val widgetPickerDest by remember(ui) {
        derivedStateOf { ui.findDialog<LauncherDialog.WidgetPicker>()?.destination }
    }
    LaunchedEffect(widgetPickerDest) {
        if (widgetPickerDest != null) {
            ui.isLoadingWidgets = true
            ui.availableWidgets = WidgetRepository.loadAvailableWidgets(context, appWidgetManager)
            ui.isLoadingWidgets = false
        } else {
            ui.isLoadingWidgets = false
            if (ui.availableWidgets.isNotEmpty()) {
                ui.availableWidgets = emptyList()
            }
        }
    }

    val shortcutPickerDest by remember(ui) {
        derivedStateOf { ui.findDialog<LauncherDialog.ShortcutPicker>()?.destination }
    }
    LaunchedEffect(shortcutPickerDest) {
        if (shortcutPickerDest != null) {
            ui.isLoadingShortcuts = true
            ui.shortcutPickerHasHostPerm = AppRepository.hasShortcutPermission(context)
            ui.availableAppShortcuts = AppRepository.loadAllAvailableAppShortcuts(
                context = context,
                iconShape = iconStyle.iconShape,
                reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                normalizeIconSizes = iconStyle.normalizeIconSizes
            )
            ui.availableCreateShortcuts = AppRepository.loadCreateShortcutActivities(
                context = context,
                iconShape = iconStyle.iconShape,
                reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                normalizeIconSizes = iconStyle.normalizeIconSizes
            )
            ui.isLoadingShortcuts = false
        } else {
            ui.isLoadingShortcuts = false
            if (ui.availableAppShortcuts.isNotEmpty()) {
                ui.availableAppShortcuts = emptyList()
            }
            if (ui.availableCreateShortcuts.isNotEmpty()) {
                ui.availableCreateShortcuts = emptyList()
            }
        }
    }

    val contactPickerDest by remember(ui) {
        derivedStateOf { ui.findDialog<LauncherDialog.ContactPicker>()?.destination }
    }
    LaunchedEffect(
        contactPickerDest,
        hasContactsPermission,
        permissionTick,
        resumeTick,
        iconStyle.iconShape
    ) {
        if (contactPickerDest != null && hasContactsPermission) {
            ui.isLoadingContacts = true
            ui.availableContacts = ContactsRepository.loadAllContacts(
                context = context,
                iconShape = iconStyle.iconShape
            )
            ui.isLoadingContacts = false
        } else if (contactPickerDest == null) {
            ui.isLoadingContacts = false
            if (ui.availableContacts.isNotEmpty()) {
                ui.availableContacts = emptyList()
            }
        }
    }
}
