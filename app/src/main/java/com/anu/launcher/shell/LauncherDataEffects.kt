package com.anu.launcher.shell
import com.anu.launcher.core.runQuietly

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
import com.anu.launcher.core.LauncherLogger
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import com.anu.launcher.data.reconcileInstalledApps
import androidx.compose.runtime.derivedStateOf
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Process
import android.os.UserHandle
import com.anu.launcher.data.UserProfileRepository
import android.database.ContentObserver
import android.provider.ContactsContract
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.anu.launcher.data.syncRefreshedCachedContacts
import android.os.UserManager
import com.anu.launcher.model.AppInfo
import com.anu.launcher.core.SharedMainHandler
import com.anu.launcher.LauncherContainer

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
    systemTimeChangeTick: Int = 0,
    permissionTick: Int,
    hasLocationPermission: Boolean,
    hasCalendarPermission: Boolean,
    hasContactsPermission: Boolean
) {
    val context = LocalContext.current
    val powerManager = remember(context) {
        context.applicationContext.getSystemService(PowerManager::class.java)
    }
    val isScreenInteractive: () -> Boolean = {
        powerManager?.isInteractive != false
    }

    LauncherNotificationConfigSyncEffect(
        stateHolder = stateHolder,
        isActivityStarted = isActivityStarted
    )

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
        systemTimeChangeTick = systemTimeChangeTick,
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
        isActivityStarted = isActivityStarted,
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
    stateHolder: LauncherStateHolder,
    isActivityStarted: Boolean
) {
    val notifConfig = stateHolder.notificationConfigSlice
    LaunchedEffect(notifConfig) {
        NotificationHub.updateConfig(
            newRules = notifConfig.rules,
            historyEnabled = notifConfig.historyEnabled,
            historyLimit = notifConfig.historyLimit,
            hideOngoing = notifConfig.hideOngoingNotifications,
            monitoringEnabled = notifConfig.monitoringEnabled
        )
    }
    DisposableEffect(isActivityStarted) {
        NotificationHub.setLauncherForeground(isActivityStarted)
        onDispose {
            if (isActivityStarted) {
                NotificationHub.setLauncherForeground(false)
            }
        }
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
        ui.isDrawerOpen -> !palette.isDark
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
    isActivityStarted: Boolean,
    hasContactsPermission: Boolean,
    resumeTick: Int,
    permissionTick: Int
) {
    val context = LocalContext.current
    val iconStyle = stateHolder.iconStyleSlice
    val pinnedShortcuts = stateHolder.pinnedShortcutsSlice
    val cachedContacts = stateHolder.cachedContactsSlice
    val appCtx = context.applicationContext
    val pendingPackageEvents = remember(appCtx) { LinkedHashMap<Pair<String, Long>, PendingPackageEvent>() }
    val packageEventSignal = remember(appCtx) { Channel<Unit>(Channel.CONFLATED) }
    val latestIconStyle by rememberUpdatedState(iconStyle)
    var shortcutChangeTick by remember { mutableIntStateOf(0) }

    fun enqueuePackageEvent(pkg: String, userSerial: Long, incoming: PendingPackageEvent) {
        if (pkg.isBlank()) return
        val eventKey = pkg to userSerial
        synchronized(pendingPackageEvents) {
            val existing = pendingPackageEvents[eventKey]
            pendingPackageEvents[eventKey] = when {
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

    DisposableEffect(appCtx) {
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
        ContextCompat.registerReceiver(appCtx, profileReceiver, profileFilter, ContextCompat.RECEIVER_NOT_EXPORTED)

        // Single event-driven LauncherApps.Callback handles Personal, Work, Clone, and Private Space
        val launcherApps = appCtx.getSystemService(LauncherApps::class.java)
        val userManager = appCtx.getSystemService(UserManager::class.java)
        val myHandle = Process.myUserHandle()
        val launcherAppsCallback = if (launcherApps != null) {
            object : LauncherApps.Callback() {
                private fun enqueueForUser(pkg: String, user: UserHandle, event: PendingPackageEvent) {
                    if (pkg.isBlank() || pkg == appCtx.packageName) return
                    val isPersonal = user == myHandle
                    val serial = if (isPersonal) {
                        -1L
                    } else {
                        runCatching { userManager?.getSerialNumberForUser(user) }.getOrNull() ?: -1L
                    }
                    if (!isPersonal && serial < 0L) {
                        ui.profileRefreshTick++
                        ui.refreshTrigger++
                        return
                    }
                    enqueuePackageEvent(pkg, serial, event)
                }

                override fun onPackageRemoved(packageName: String, user: UserHandle) =
                    enqueueForUser(packageName, user, PendingPackageEvent.Removed)

                override fun onPackageAdded(packageName: String, user: UserHandle) =
                    enqueueForUser(packageName, user, PendingPackageEvent.Added)

                override fun onPackageChanged(packageName: String, user: UserHandle) =
                    enqueueForUser(packageName, user, PendingPackageEvent.Changed(null))

                override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
                    packageNames.forEach { pkg -> enqueueForUser(pkg, user, PendingPackageEvent.Changed(null)) }
                }

                override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
                    val ev = if (replacing) PendingPackageEvent.Changed(null) else PendingPackageEvent.Removed
                    packageNames.forEach { pkg -> enqueueForUser(pkg, user, ev) }
                }

                override fun onShortcutsChanged(
                    packageName: String,
                    shortcuts: List<ShortcutInfo>,
                    user: UserHandle
                ) {
                    AppRepository.evictShortcutIconsForPackage(packageName)
                    LauncherContainer.from(appCtx).invalidateShortcutIcons()
                    if (stateHolder.state.pinnedShortcuts.values.any { it.packageName == packageName }) {
                        shortcutChangeTick++
                    }
                }
            }.also { cb ->
                runQuietly { launcherApps.registerCallback(cb, SharedMainHandler) }
            }
        } else {
            null
        }

        onDispose {
            packageEventSignal.close()
            runQuietly { appCtx.unregisterReceiver(profileReceiver) }
            if (launcherApps != null && launcherAppsCallback != null) {
                runQuietly { launcherApps.unregisterCallback(launcherAppsCallback) }
            }
        }
    }

    LaunchedEffect(appCtx, ui.profileRefreshTick) {
        val latestProfiles = withContext(Dispatchers.IO) {
            UserProfileRepository.loadProfiles(appCtx)
        }
        val prevProfiles = ui.deviceProfiles
        ui.deviceProfiles = latestProfiles
        if (prevProfiles.isNotEmpty() && prevProfiles != latestProfiles) {
            ui.refreshTrigger++
        }
    }

    LaunchedEffect(appCtx) {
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
                    } || currentSnapshot.pinnedShortcuts.values.any { sc ->
                        sc.popupWidgetProvider?.startsWith(prefix) == true
                    }
                }

                var currentApps = ui.allApps
                var anyAppsChanged = false
                var shouldRefreshWidgets = false
                val updatedPackages = HashSet<String>()
                val updatedWidgetPackages = HashSet<String>()

                for ((eventKey, event) in batch) {
                    val (pkg, userSerial) = eventKey
                    val isPersonalEvent = userSerial < 0L
                    fun matchesTargetProfile(app: AppInfo): Boolean =
                        app.packageName == pkg && if (isPersonalEvent) {
                            app.isPersonalProfile
                        } else {
                            !app.isPersonalProfile && app.userSerialNumber == userSerial
                        }

                    val safeEvent = event ?: continue
                    val existingForPkg = currentApps.filter(::matchesTargetProfile)
                    val hasPlacedWidget = isPersonalEvent && hasWidgetForPackage(pkg)
                    when (safeEvent) {
                        PendingPackageEvent.Removed -> {
                            AppRepository.evictPackageCache(pkg, userSerial)
                            NotificationHub.evictPackageCaches(pkg)
                            updatedPackages.add(pkg)
                            if (existingForPkg.isNotEmpty()) {
                                currentApps = currentApps.filterNot(::matchesTargetProfile)
                                anyAppsChanged = true
                                if (isPersonalEvent) shouldRefreshWidgets = true
                            }
                            if (hasPlacedWidget) {
                                shouldRefreshWidgets = true
                                updatedWidgetPackages.add(pkg)
                            } else if (isPersonalEvent) {
                                ui.widgetPackageEpochs.remove(pkg)
                            }
                            LauncherLogger.d(
                                "LauncherData",
                                "PACKAGE_REMOVED evicted pkg=$pkg user=$userSerial (removed ${existingForPkg.size} launcher activities)"
                            )
                        }
                        PendingPackageEvent.Added -> {
                            NotificationHub.evictPackageCaches(pkg)
                            val reloadedForPkg = AppRepository.loadLaunchableAppsForPackage(
                                context = appCtx,
                                packageName = pkg,
                                iconShape = activeIconStyle.iconShape,
                                reshapeLegacyIcons = activeIconStyle.reshapeLegacyIcons,
                                normalizeIconSizes = activeIconStyle.normalizeIconSizes,
                                iconRenderDp = activeIconStyle.iconRenderDp,
                                userSerialNumber = userSerial,
                                changedComponents = null,
                                existingPackageApps = existingForPkg
                            )
                            updatedPackages.add(pkg)
                            if (reloadedForPkg != null && (existingForPkg.isNotEmpty() || reloadedForPkg.isNotEmpty())) {
                                currentApps = currentApps.filterNot(::matchesTargetProfile) + reloadedForPkg
                                anyAppsChanged = true
                                if (isPersonalEvent) shouldRefreshWidgets = true
                            }
                            if (hasPlacedWidget) {
                                shouldRefreshWidgets = true
                                updatedWidgetPackages.add(pkg)
                            }
                            LauncherLogger.d(
                                "LauncherData",
                                "PACKAGE_ADDED reloaded pkg=$pkg user=$userSerial (${reloadedForPkg?.size ?: 0} launcher activities)"
                            )
                        }
                        is PendingPackageEvent.Changed -> {
                            if (safeEvent.components == null) {
                                NotificationHub.evictPackageCaches(pkg)
                            }
                            val reloadedForPkg = AppRepository.loadLaunchableAppsForPackage(
                                context = appCtx,
                                packageName = pkg,
                                iconShape = activeIconStyle.iconShape,
                                reshapeLegacyIcons = activeIconStyle.reshapeLegacyIcons,
                                normalizeIconSizes = activeIconStyle.normalizeIconSizes,
                                iconRenderDp = activeIconStyle.iconRenderDp,
                                userSerialNumber = userSerial,
                                changedComponents = safeEvent.components,
                                existingPackageApps = existingForPkg
                            )
                            if (reloadedForPkg != null) {
                                updatedPackages.add(pkg)
                                if (isPersonalEvent) {
                                    shouldRefreshWidgets = true
                                }
                                if (existingForPkg.isNotEmpty() || reloadedForPkg.isNotEmpty()) {
                                    currentApps = currentApps.filterNot(::matchesTargetProfile) + reloadedForPkg
                                    anyAppsChanged = true
                                }
                                if (hasPlacedWidget) {
                                    updatedWidgetPackages.add(pkg)
                                }
                                LauncherLogger.d(
                                    "LauncherData",
                                    "PACKAGE_CHANGED reloaded pkg=$pkg user=$userSerial (${reloadedForPkg.size} launcher activities)"
                                )
                            } else if (hasPlacedWidget) {
                                shouldRefreshWidgets = true
                                updatedWidgetPackages.add(pkg)
                            } else if (isPersonalEvent && safeEvent.components == null) {
                                shouldRefreshWidgets = true
                            }
                        }
                    }
                }

                if (anyAppsChanged) {
                    currentApps = currentApps.sortedBy { it.label.lowercase() }
                    ContactsRepository.invalidateSearchCache()
                    ui.allApps = currentApps
                    LauncherContainer.from(appCtx).updateInstalledApps(currentApps, activeIconStyle)
                    stateHolder.reconcileInstalledApps(currentApps)
                }
                val latestShortcuts = stateHolder.state.pinnedShortcuts
                if (updatedPackages.isNotEmpty() && latestShortcuts.values.any { it.packageName in updatedPackages }) {
                    val reloadedIcons = AppRepository.loadPinnedShortcutIcons(
                        context = appCtx,
                        shortcuts = latestShortcuts,
                        iconShape = activeIconStyle.iconShape,
                        reshapeLegacyIcons = activeIconStyle.reshapeLegacyIcons,
                        normalizeIconSizes = activeIconStyle.normalizeIconSizes,
                        iconRenderDp = activeIconStyle.iconRenderDp
                    )
                    ui.shortcutIcons = reloadedIcons
                    LauncherContainer.from(appCtx).updateShortcutIcons(
                        icons = reloadedIcons,
                        shortcutKeys = latestShortcuts.keys,
                        iconStyle = activeIconStyle
                    )
                }
                updatedWidgetPackages.forEach { pkg ->
                    ui.widgetPackageEpochs[pkg] = (ui.widgetPackageEpochs[pkg] ?: 0) + 1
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
        if (ui.refreshTrigger == 0 && ui.allApps.isEmpty()) {
            val cached = LauncherContainer.from(appCtx).installedAppsFlow.value
            if (cached.apps.isNotEmpty() && cached.iconStyle == iconStyle) {
                ui.allApps = cached.apps
                stateHolder.reconcileInstalledApps(cached.apps)
                return@LaunchedEffect
            }
        }
        if (ui.refreshTrigger > 0 || ui.allApps.isNotEmpty()) {
            delay(150L)
        }
        val loadedApps = AppRepository.loadLaunchableApps(
            context = appCtx,
            iconShape = iconStyle.iconShape,
            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
            normalizeIconSizes = iconStyle.normalizeIconSizes,
            iconRenderDp = iconStyle.iconRenderDp
        )
        ui.allApps = loadedApps
        LauncherContainer.from(appCtx).updateInstalledApps(loadedApps, iconStyle)
        stateHolder.reconcileInstalledApps(loadedApps)
        LauncherLogger.d(
            "LauncherData",
            "Loaded ${loadedApps.size} apps (shape=${iconStyle.iconShape.storageKey} reshape=${iconStyle.reshapeLegacyIcons} norm=${iconStyle.normalizeIconSizes} renderDp=${iconStyle.iconRenderDp})"
        )
    }

    LaunchedEffect(
        ui.refreshTrigger,
        pinnedShortcuts,
        shortcutChangeTick,
        iconStyle
    ) {
        if (ui.refreshTrigger == 0 && shortcutChangeTick == 0 && ui.shortcutIcons.isEmpty()) {
            val cached = LauncherContainer.from(appCtx).shortcutIconsFlow.value
            if (
                cached.iconStyle == iconStyle &&
                cached.shortcutKeys == pinnedShortcuts.keys &&
                (pinnedShortcuts.isEmpty() || cached.icons.isNotEmpty())
            ) {
                ui.shortcutIcons = cached.icons
                return@LaunchedEffect
            }
        }
        val loadedShortcutIcons = AppRepository.loadPinnedShortcutIcons(
            context = appCtx,
            shortcuts = pinnedShortcuts,
            iconShape = iconStyle.iconShape,
            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
            normalizeIconSizes = iconStyle.normalizeIconSizes,
            iconRenderDp = iconStyle.iconRenderDp
        )
        ui.shortcutIcons = loadedShortcutIcons
        LauncherContainer.from(appCtx).updateShortcutIcons(
            icons = loadedShortcutIcons,
            shortcutKeys = pinnedShortcuts.keys,
            iconStyle = iconStyle
        )
    }

    var contactsObserverTick by remember { mutableIntStateOf(0) }
    DisposableEffect(appCtx, isActivityStarted, hasContactsPermission) {
        if (!isActivityStarted || !hasContactsPermission) {
            return@DisposableEffect onDispose {}
        }
        val resolver = appCtx.contentResolver
        val contactChangeRunnable = Runnable {
            ContactsRepository.invalidateSearchCache()
            contactsObserverTick++
        }
        val observer = object : ContentObserver(SharedMainHandler) {
            override fun onChange(selfChange: Boolean) {
                SharedMainHandler.removeCallbacks(contactChangeRunnable)
                SharedMainHandler.postDelayed(contactChangeRunnable, 400L)
            }
        }
        val registered = runCatching {
            resolver.registerContentObserver(
                ContactsContract.Contacts.CONTENT_URI,
                true,
                observer
            )
            true
        }.getOrDefault(false)
        onDispose {
            SharedMainHandler.removeCallbacks(contactChangeRunnable)
            if (registered) {
                runQuietly { resolver.unregisterContentObserver(observer) }
            }
        }
    }

    val cachedContactKeys = remember(cachedContacts) { cachedContacts.keys.toSet() }
    LaunchedEffect(
        cachedContactKeys,
        hasContactsPermission,
        permissionTick,
        contactsObserverTick
    ) {
        if (cachedContactKeys.isEmpty() || !hasContactsPermission) return@LaunchedEffect
        val refreshed = ContactsRepository.refreshCachedContacts(
            context = appCtx,
            contacts = stateHolder.state.cachedContacts
        )
        if (refreshed.isNotEmpty()) {
            stateHolder.syncRefreshedCachedContacts(refreshed)
        }
    }

    LaunchedEffect(
        cachedContacts,
        hasContactsPermission,
        iconStyle.iconShape,
        permissionTick,
        contactsObserverTick
    ) {
        val loadedPhotos = if (cachedContacts.isEmpty() || !hasContactsPermission) {
            emptyMap()
        } else {
            ContactsRepository.loadContactPhotos(
                context = appCtx,
                contacts = cachedContacts,
                iconShape = iconStyle.iconShape
            )
        }
        if (loadedPhotos != ui.cachedContactPhotos) {
            ui.cachedContactPhotos = loadedPhotos
        }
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
    val appCtx = remember(context) { context.applicationContext }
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
            if (ui.appShortcutSearchResults.isNotEmpty()) {
                ui.appShortcutSearchResults = emptyList()
            }
            return@LaunchedEffect
        }
        delay(90L)
        ui.appShortcutSearchResults = AppRepository.searchAppShortcuts(
            context = appCtx,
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
            if (ui.contactSearchResults.isNotEmpty()) {
                ui.contactSearchResults = emptyList()
            }
            return@LaunchedEffect
        }
        delay(100L)
        ui.contactSearchResults = ContactsRepository.searchContacts(
            context = appCtx,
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
            ui.hasShortcutPermission = AppRepository.hasShortcutPermission(appCtx)
            val (shortcuts, createShortcuts, widgets) = withContext(Dispatchers.IO) {
                coroutineScope {
                    val scDeferred = async {
                        AppRepository.loadAppShortcuts(
                            context = appCtx,
                            app = target.app,
                            iconShape = iconStyle.iconShape,
                            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                            normalizeIconSizes = iconStyle.normalizeIconSizes
                        )
                    }
                    val createDeferred = async {
                        AppRepository.loadCreateShortcutsForPackage(
                            context = appCtx,
                            packageName = target.app.packageName,
                            iconShape = iconStyle.iconShape,
                            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                            normalizeIconSizes = iconStyle.normalizeIconSizes
                        )
                    }
                    val widgetsDeferred = async {
                        WidgetRepository.loadWidgetsForPackage(appCtx, appWidgetManager, target.app.packageName)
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
            try {
                ui.availableWidgets = WidgetRepository.loadAvailableWidgets(appCtx, appWidgetManager)
            } finally {
                ui.isLoadingWidgets = false
            }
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
            try {
                ui.shortcutPickerHasHostPerm = AppRepository.hasShortcutPermission(appCtx)
                val (appShortcuts, createShortcuts) = coroutineScope {
                    val scDeferred = async {
                        AppRepository.loadAllAvailableAppShortcuts(
                            context = appCtx,
                            iconShape = iconStyle.iconShape,
                            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                            normalizeIconSizes = iconStyle.normalizeIconSizes
                        )
                    }
                    val createDeferred = async {
                        AppRepository.loadCreateShortcutActivities(
                            context = appCtx,
                            iconShape = iconStyle.iconShape,
                            reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                            normalizeIconSizes = iconStyle.normalizeIconSizes
                        )
                    }
                    scDeferred.await() to createDeferred.await()
                }
                ui.availableAppShortcuts = appShortcuts
                ui.availableCreateShortcuts = createShortcuts
            } finally {
                ui.isLoadingShortcuts = false
            }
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
            try {
                ui.availableContacts = ContactsRepository.loadAllContacts(
                    context = appCtx,
                    iconShape = iconStyle.iconShape
                )
            } finally {
                ui.isLoadingContacts = false
            }
        } else if (contactPickerDest == null) {
            ui.isLoadingContacts = false
            if (ui.availableContacts.isNotEmpty()) {
                ui.availableContacts = emptyList()
            }
        }
    }
}


