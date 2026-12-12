package com.anu.launcher

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Build
import android.os.PowerManager
import android.util.DisplayMetrics
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherRepository
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.data.toImageBitmap
import com.anu.launcher.data.toShapedIconBitmap
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.model.WidgetProviderItem
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.LauncherAccessibilityService
import com.anu.launcher.service.LegacyPinShortcutHub
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationRuleEngine
import com.anu.launcher.ui.components.AppDrawerWidgetHostBridge
import com.anu.launcher.ui.components.LocalAppDrawerWidgetHostBridge
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.LocalIconLabelSizeSp
import com.anu.launcher.ui.components.LocalShowIconLabelBackground
import com.anu.launcher.ui.components.LocalLauncherFolders
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.ui.components.LocalIsLauncherStarted
import com.anu.launcher.ui.components.LocalWidgetThemeEpoch
import com.anu.launcher.ui.components.LocalNotificationCardBehavior
import com.anu.launcher.ui.components.LocalNotificationCardQuickHubBridge
import com.anu.launcher.ui.components.NotificationCardQuickHubBridge
import com.anu.launcher.ui.components.buildNotificationCardAzPadRows
import com.anu.launcher.ui.components.LocalNotificationBadgesByPackage
import com.anu.launcher.ui.components.NotificationBadgeInfo
import com.anu.launcher.ui.components.LocalWeatherDisplayOptions
import com.anu.launcher.ui.components.NotificationCardBehaviorConfig
import com.anu.launcher.ui.components.NotificationSnoozeStore
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.WeatherDisplayOptions
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.screens.ActiveAzPadOverlayState
import com.anu.launcher.ui.screens.AppDrawerOverlay
import com.anu.launcher.ui.screens.DrawerAzPadOverlay
import com.anu.launcher.ui.screens.HomeScreen
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.LauncherAppWidgetHost
import com.anu.launcher.widget.WidgetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal data class FolderContextTarget(
    val folderId: String,
    val location: FolderLocation,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null,
    val parentFolderId: String? = null,
    val touchPosition: Offset? = null
)

internal data class AppMenuTarget(
    val app: AppInfo,
    val homeItemId: String?,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null
)

internal data class PinnedShortcutMenuTarget(
    val shortcutId: String,
    val homeItemId: String?,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val isMostUsedOnly: Boolean = false,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null
)

internal data class ContactMenuTarget(
    val contact: CachedContact,
    val homeItemId: String? = null,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val isMostUsedOnly: Boolean = false,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null
)

internal class LauncherActivityCallbacks(
    val onRequestAddWidget: (WidgetProviderItem, WidgetDestination) -> Unit,
    val onRequestCreateShortcutActivity: (CreateShortcutActivityItem, PinDestination) -> Unit,
    val onRequestRebindWidget: (String, WidgetDestination) -> Unit,
    val onOpenWidgetSettings: (Int) -> Unit,
    val onUpdateSystemBarAppearance: (lightStatusBarIcons: Boolean, lightNavBarIcons: Boolean) -> Unit,
    val onUpdateWindowBackdropBlur: (blurRadiusPx: Int) -> Unit = {},
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchShortcut: (AppShortcutItem) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onDismissSystemPinRequest: () -> Unit,
    val onAcceptSystemPinRequest: (LauncherApps.PinItemRequest, PinDestination) -> Unit,
    val onOpenAppInfo: (AppInfo) -> Unit,
    val onUninstallApp: (AppInfo) -> Unit,
    val onChangeWallpaper: () -> Unit,
    val onOpenDefaultHomeSettings: () -> Unit,
    val onRestartLauncher: () -> Unit,
    val onBackupLayout: () -> Unit,
    val onRestoreLayout: () -> Unit,
    val onExportDebugLogs: () -> Unit,
    val onExportErrorLogs: () -> Unit,
    val onClearCrashLog: () -> Unit,
    val onRequestLocationPermission: () -> Unit,
    val onRequestCalendarPermission: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onRequestCreateContact: (PinDestination?) -> Unit,
    val onOpenContact: (CachedContact) -> Unit,
    val onDialContact: (String) -> Unit,
    val onMessageContact: (String) -> Unit,
    val onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    val onOpenCalendarApp: () -> Unit,
    val onOpenWeatherDetails: (String?) -> Unit,
    val onOpenNotificationAccessSettings: () -> Unit,
    val onOpenAccessibilitySettings: () -> Unit,
    val onOpenNotification: (ActiveNotificationItem) -> Unit,
    val onTriggerNotificationAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    val onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    val onLockScreen: () -> Unit,
    val onShowToast: (String) -> Unit
)

internal class LauncherUiState {
    var allApps by mutableStateOf<List<AppInfo>>(emptyList())
    var refreshTrigger by mutableIntStateOf(0)

    var isDrawerOpen by mutableStateOf(false)
    var drawerAutoFocusSearch by mutableStateOf(false)
    var drawerSearchQuery by mutableStateOf("")
    var drawerAzFilterLetter by mutableStateOf<String?>(null)
    var drawerFilterMode by mutableStateOf(DrawerFilterMode.ALL)
    val widgetSearchQueries = mutableStateMapOf<String, String>()
    val widgetAzFilterLetters = mutableStateMapOf<String, String>()
    val widgetFilterModes = mutableStateMapOf<String, DrawerFilterMode>()
    var focusedDrawerWidgetId by mutableStateOf<String?>(null)
    var activeWidgetAzPadOverlay by mutableStateOf<ActiveAzPadOverlayState?>(null)
    var resizingWidgetId by mutableStateOf<String?>(null)
    var widgetMenuTargetId by mutableStateOf<String?>(null)

    var activeDrag by mutableStateOf<ActiveDrag?>(null)
    var rootSize by mutableStateOf(IntSize.Zero)
    // Plain maps/floats (not Compose snapshot state) so scroll-time onGloballyPositioned
    // updates NEVER trigger LauncherRoot/HomeScreen/AppDrawerOverlay recompositions.
    val pageGridBounds = HashMap<Int, Rect>()
    val pageScrollOffsetsPx = HashMap<Int, Float>()
    val pageScrollControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    val drawerWidgetScrollControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    val homeTileBounds = HashMap<String, Rect>()
    val drawerTileBounds = HashMap<String, Rect>()
    val topPagePillBounds = HashMap<String, Rect>()
    var topActionRowBottomY: Float = 0f
    var drawerTopY: Float = 0f
    var lastTouchRootPos: Offset? = null

    var isHomeMenuOpen by mutableStateOf(false)
    var isHomeAddItemPickerOpen by mutableStateOf(false)
    var pickerAutoSelectToken by mutableStateOf<Pair<Int, String>?>(null)

    fun emitPickerAutoSelect(token: String) {
        val nextTick = (pickerAutoSelectToken?.first ?: 0) + 1
        pickerAutoSelectToken = nextTick to token
    }
    var isSettingsOpen by mutableStateOf(false)
    var initialSettingsSection by mutableStateOf<LauncherSettingsSection?>(null)

    fun openSettings(section: LauncherSettingsSection? = null) {
        initialSettingsSection = section
        isSettingsOpen = true
    }
    var isWeatherConfigOpen by mutableStateOf(false)
    var isNotificationRulesOpen by mutableStateOf(false)
    var notificationRuleEditorSeed by mutableStateOf<RuleEditorSheetSeed?>(null)
    var isNotificationContainersOpen by mutableStateOf(false)
    var editingNotificationContainer by mutableStateOf<NotificationCardItemContainer?>(null)
    var isCreatingNotificationContainer by mutableStateOf(false)
    var configuringNotificationCardId by mutableStateOf<String?>(null)
    var isSnoozedQueueOpen by mutableStateOf(false)
    var appNotificationDialogTarget by mutableStateOf<AppInfo?>(null)
    var isAllNotificationsDialogOpen by mutableStateOf(false)
    var isNotificationHistoryOpen by mutableStateOf(false)
    var isReorderPinnedDrawerOpen by mutableStateOf(false)
    var openFolderStack by mutableStateOf<List<FolderContextTarget>>(emptyList())
    var openFolderTarget: FolderContextTarget?
        get() = openFolderStack.lastOrNull()
        set(value) {
            openFolderStack = if (value == null) emptyList() else listOf(value)
        }
    var folderOptionsTarget by mutableStateOf<FolderContextTarget?>(null)
    var renameFolderId by mutableStateOf<String?>(null)
    var manageAppsFolderId by mutableStateOf<String?>(null)
    var folderSettingsFolderId by mutableStateOf<String?>(null)
    var pendingReorderFolderId by mutableStateOf<String?>(null)
    var creatingFolderLocation by mutableStateOf<FolderLocation?>(null)
    var creatingSubfolderParentId by mutableStateOf<String?>(null)
    var movingFolderToParentId by mutableStateOf<String?>(null)

    fun pushNestedFolder(childFolderId: String) {
        val current = openFolderStack.lastOrNull() ?: return
        if (openFolderStack.any { it.folderId == childFolderId }) return
        openFolderStack = openFolderStack + FolderContextTarget(
            folderId = childFolderId,
            location = current.location,
            anchorRect = current.anchorRect,
            parentFolderId = current.folderId,
            touchPosition = lastTouchRootPos ?: current.touchPosition
        )
    }

    fun popFolder() {
        if (openFolderStack.isNotEmpty()) {
            openFolderStack = openFolderStack.dropLast(1)
        }
    }
    var movingWidgetToFolderId by mutableStateOf<String?>(null)
    var shortcutMenuTarget by mutableStateOf<PinnedShortcutMenuTarget?>(null)
    var contactMenuTarget by mutableStateOf<ContactMenuTarget?>(null)
    var pendingDeleteFolderId by mutableStateOf<String?>(null)
    var pendingDeleteShortcutId by mutableStateOf<String?>(null)
    var pendingDeleteContactLookupKey by mutableStateOf<String?>(null)
    var pendingRemovePageIndex by mutableStateOf<Int?>(null)
    var shortcutIcons by mutableStateOf<Map<String, ImageBitmap?>>(emptyMap())
    var cachedContactPhotos by mutableStateOf<Map<String, ImageBitmap?>>(emptyMap())
    var appShortcutSearchResults by mutableStateOf<List<AvailableAppShortcutItem>>(emptyList())
    var pendingPinSearchShortcut by mutableStateOf<AvailableAppShortcutItem?>(null)
    var contactSearchResults by mutableStateOf<List<ContactInfo>>(emptyList())

    var weatherRefreshTick by mutableIntStateOf(0)
    var lastHandledWeatherRefreshTick by mutableIntStateOf(0)
    var weatherScheduleTick by mutableIntStateOf(0)
    var weatherState by mutableStateOf<WeatherUiState>(WeatherUiState.MissingApiKey)
    var lastWeatherFetchKey by mutableStateOf("")
    var upcomingCalendarEvents by mutableStateOf<List<UpcomingCalendarEvent>>(emptyList())

    var appMenuTarget by mutableStateOf<AppMenuTarget?>(null)
    var appMenuShortcuts by mutableStateOf<List<AppShortcutItem>>(emptyList())
    var appMenuCreateShortcuts by mutableStateOf<List<CreateShortcutActivityItem>>(emptyList())
    var appMenuWidgets by mutableStateOf<List<WidgetProviderItem>>(emptyList())
    var hasShortcutPermission by mutableStateOf(false)

    var widgetPickerDestination by mutableStateOf<WidgetDestination?>(null)
    var availableWidgets by mutableStateOf<List<WidgetProviderItem>>(emptyList())
    var isLoadingWidgets by mutableStateOf(false)

    var shortcutPickerDestination by mutableStateOf<PinDestination?>(null)
    var availableAppShortcuts by mutableStateOf<List<AvailableAppShortcutItem>>(emptyList())
    var availableCreateShortcuts by mutableStateOf<List<CreateShortcutActivityItem>>(emptyList())
    var isLoadingShortcuts by mutableStateOf(false)
    var shortcutPickerHasHostPerm by mutableStateOf(false)

    var contactPickerDestination by mutableStateOf<PinDestination?>(null)
    var availableContacts by mutableStateOf<List<ContactInfo>>(emptyList())
    var isLoadingContacts by mutableStateOf(false)

    fun dismissImmediateOverlays() {
        appMenuTarget = null
        folderOptionsTarget = null
        shortcutMenuTarget = null
        contactMenuTarget = null
        widgetMenuTargetId = null
    }

    private fun closestDrawerRect(candidates: List<Rect?>, touchPos: Offset?): Rect? {
        val valid = candidates.filterNotNull()
        if (valid.isEmpty()) return touchPos?.let { Rect(it.x - 42f, it.y - 42f, it.x + 42f, it.y + 42f) }
        if (touchPos == null || valid.size == 1) return valid.first()
        return valid.minByOrNull { r ->
            val dx = r.center.x - touchPos.x
            val dy = r.center.y - touchPos.y
            dx * dx + dy * dy
        }
    }

    fun resolveAnchorRect(payload: DragPayload, touchPos: Offset? = null): Rect? {
        val touchFallback = touchPos?.let { Rect(it.x - 42f, it.y - 42f, it.x + 42f, it.y + 42f) }
        return when (payload) {
            is DragPayload.HomeApp -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.HomeFolder -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.HomePinnedShortcut -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.HomeContact -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.DrawerFolder -> closestDrawerRect(
                listOf(
                    drawerTileBounds["hidden_folder:${payload.folderId}"],
                    drawerTileBounds["folder:${payload.folderId}"],
                    drawerTileBounds["recent_folder:${payload.folderId}"]
                ),
                touchPos
            )
            is DragPayload.DrawerApp -> closestDrawerRect(
                listOf(
                    drawerTileBounds["pinned_app:${payload.appKey}"],
                    drawerTileBounds["notified_app:${payload.appKey}"],
                    drawerTileBounds["most_used_app:${payload.appKey}"],
                    drawerTileBounds["recent_app:${payload.appKey}"],
                    drawerTileBounds["app:${payload.appKey}"]
                ),
                touchPos
            )
            is DragPayload.DrawerShortcut -> closestDrawerRect(
                listOf(
                    drawerTileBounds["pinned_sc:${payload.shortcutId}"],
                    drawerTileBounds["most_used_sc:${payload.shortcutId}"],
                    drawerTileBounds["recent_sc:${payload.shortcutId}"],
                    drawerTileBounds["shortcut:${payload.shortcutId}"]
                ),
                touchPos
            )
            is DragPayload.DrawerContact -> closestDrawerRect(
                listOf(
                    drawerTileBounds["most_used_contact:${payload.lookupKey}"],
                    drawerTileBounds["recent_contact:${payload.lookupKey}"],
                    drawerTileBounds["contact:${payload.lookupKey}"]
                ),
                touchPos
            )
            is DragPayload.FolderApp,
            is DragPayload.FolderShortcut,
            is DragPayload.FolderContact,
            is DragPayload.FolderSubfolder -> touchFallback
            is DragPayload.HomeWidget, is DragPayload.HomeNotificationCard, is DragPayload.HomeAppDrawerWidget -> touchFallback
        }
    }

    fun resolveHomeFolderRect(state: LauncherState, pageIndex: Int, folderId: String): Rect? {
        val ref = state.pages.getOrNull(pageIndex)?.items
            ?.firstOrNull { it is HomeItem.FolderRef && it.folderId == folderId }
            ?: return null
        return homeTileBounds["$pageIndex:${ref.id}"]
    }

    fun showImmediateLongPressOverlay(
        payload: DragPayload,
        stateHolder: LauncherStateHolder,
        appsByKey: Map<String, AppInfo>,
        touchPos: Offset? = null
    ) {
        val anchor = resolveAnchorRect(payload, touchPos)
        val recentIds = stateHolder.state.recentSearchItems
        when (payload) {
            is DragPayload.DrawerFolder -> {
                val recentId = recentIds.firstOrNull { it is RecentSearchItem.Folder && it.folderId == payload.folderId }?.id
                folderOptionsTarget = FolderContextTarget(payload.folderId, FolderLocation.DRAWER, anchor, recentId)
            }
            is DragPayload.HomeFolder -> {
                folderOptionsTarget = FolderContextTarget(payload.folderId, FolderLocation.HOME, anchor)
            }
            is DragPayload.DrawerApp -> {
                val recentId = recentIds.firstOrNull { it is RecentSearchItem.App && it.appKey == payload.appKey }?.id
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(
                        app = app,
                        homeItemId = null,
                        isInDrawer = true,
                        anchorRect = anchor,
                        recentSearchItemId = recentId
                    )
                }
            }
            is DragPayload.DrawerShortcut -> {
                val inDrawer = stateHolder.state.isShortcutInDrawer(payload.shortcutId)
                val recentId = recentIds.firstOrNull { it is RecentSearchItem.Shortcut && it.shortcutId == payload.shortcutId }?.id
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = null,
                    folderId = null,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer,
                    anchorRect = anchor,
                    recentSearchItemId = recentId
                )
            }
            is DragPayload.HomeApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(app = app, homeItemId = payload.itemId, anchorRect = anchor)
                }
            }
            is DragPayload.HomePinnedShortcut -> {
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = payload.itemId,
                    folderId = null,
                    anchorRect = anchor
                )
            }
            is DragPayload.DrawerContact -> {
                val live = stateHolder.state
                val recentId = recentIds.firstOrNull { it is RecentSearchItem.Contact && it.lookupKey == payload.lookupKey }?.id
                live.cachedContacts[payload.lookupKey]?.let { c ->
                    val inDrawer = live.isContactInDrawer(payload.lookupKey)
                    contactMenuTarget = ContactMenuTarget(
                        contact = c,
                        homeItemId = null,
                        folderId = null,
                        isInDrawer = inDrawer,
                        isMostUsedOnly = !inDrawer,
                        anchorRect = anchor,
                        recentSearchItemId = recentId
                    )
                }
            }
            is DragPayload.HomeContact -> {
                stateHolder.state.cachedContacts[payload.lookupKey]?.let { c ->
                    contactMenuTarget = ContactMenuTarget(
                        contact = c,
                        homeItemId = payload.itemId,
                        folderId = null,
                        isInDrawer = false,
                        isMostUsedOnly = false,
                        anchorRect = anchor
                    )
                }
            }
            is DragPayload.FolderApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(
                        app = app,
                        homeItemId = null,
                        folderId = if (payload.isSmartFolder) null else payload.folderId,
                        anchorRect = anchor
                    )
                }
            }
            is DragPayload.FolderShortcut -> {
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = null,
                    folderId = if (payload.isSmartFolder) null else payload.folderId,
                    isInDrawer = false,
                    isMostUsedOnly = payload.isSmartFolder,
                    anchorRect = anchor
                )
            }
            is DragPayload.FolderContact -> {
                stateHolder.state.cachedContacts[payload.lookupKey]?.let { c ->
                    contactMenuTarget = ContactMenuTarget(
                        contact = c,
                        homeItemId = null,
                        folderId = if (payload.isSmartFolder) null else payload.folderId,
                        isInDrawer = false,
                        isMostUsedOnly = payload.isSmartFolder,
                        anchorRect = anchor
                    )
                }
            }
            is DragPayload.FolderSubfolder -> {
                folderOptionsTarget = FolderContextTarget(
                    folderId = payload.childFolderId,
                    location = payload.fromLocation,
                    anchorRect = anchor,
                    parentFolderId = payload.parentFolderId
                )
            }
            is DragPayload.HomeWidget, is DragPayload.HomeNotificationCard, is DragPayload.HomeAppDrawerWidget -> Unit
        }
    }
}

internal fun syncPinnedShortcutsForPkg(
    context: Context,
    stateHolder: LauncherStateHolder,
    pkg: String
) {
    if (pkg.isNotBlank() && pkg != LauncherBuiltinShortcuts.PACKAGE_NAME) {
        AppRepository.syncSystemPinnedShortcutsForPackage(
            context,
            pkg,
            stateHolder.referencedLauncherShortcutIdsForPackage(pkg)
        )
    }
}

@Composable
internal fun LauncherRoot(
    stateHolder: LauncherStateHolder,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    callbacks: LauncherActivityCallbacks,
    pendingSystemPinRequest: LauncherApps.PinItemRequest?,
    resumeTick: Int,
    themeConfigTick: Int = 0,
    isActivityStarted: Boolean,
    permissionTick: Int
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val launcherState = stateHolder.state
    val palette = LocalLauncherPalette.current
    val ui = remember { LauncherUiState() }

    val pagerState = rememberPagerState(
        initialPage = launcherState.safePrimaryPageIndex,
        pageCount = { launcherState.pages.size.coerceAtLeast(1) }
    )

    LaunchedEffect(launcherState.pages.size) {
        val maxPage = (launcherState.pages.size - 1).coerceAtLeast(0)
        if (pagerState.currentPage > maxPage) {
            pagerState.scrollToPage(maxPage)
        }
    }

    val isEditLocked = launcherState.settings.lockLayoutEditing
    LaunchedEffect(isEditLocked) {
        if (isEditLocked) {
            ui.resizingWidgetId = null
            ui.widgetMenuTargetId = null
            ui.activeDrag = null
        }
    }

    LaunchedEffect(ui.isDrawerOpen) {
        if (ui.isDrawerOpen) {
            ui.activeWidgetAzPadOverlay = null
        } else {
            ui.drawerAzFilterLetter = null
            ui.drawerFilterMode = DrawerFilterMode.ALL
        }
    }

    val pendingLegacyPinRequest by LegacyPinShortcutHub.pendingRequest.collectAsState()
    val activeNotifications by NotificationHub.notifications.collectAsState()
    LaunchedEffect(
        activeNotifications,
        launcherState.settings.notificationHistoryEnabled,
        launcherState.settings.notificationHistoryLimit,
        launcherState.settings.hideOngoingNotifications,
        launcherState.notificationRules
    ) {
        val nowMs = System.currentTimeMillis()
        val skipHistoryRules = launcherState.notificationRules
            .filter { it.enabled && it.actionSkipHistory }
            .map { it.copy(actionPinToTop = true) }
        val hideOngoing = launcherState.settings.hideOngoingNotifications
        val historyEligible = activeNotifications.filter { notif ->
            if (hideOngoing && (notif.isOngoing || !notif.isClearable)) {
                return@filter false
            }
            if (skipHistoryRules.isNotEmpty()) {
                val shouldSkip = NotificationRuleEngine.evaluateDisplay(
                    notification = notif,
                    rules = skipHistoryRules,
                    nowMillis = nowMs
                ).isPinned
                if (shouldSkip) return@filter false
            }
            true
        }
        val activeKeySet = activeNotifications.mapTo(HashSet()) { it.key }
        NotificationSnoozeStore.pruneExpiredOrReappeared(activeKeySet, nowMs)
        val enabledRules = launcherState.notificationRules.filter { it.enabled }
        val ruleMatchesByKey = if (enabledRules.isEmpty()) {
            emptyMap()
        } else {
            buildMap<String, Pair<String, String>> {
                historyEligible.forEach { notif ->
                    val matchedNames = mutableListOf<String>()
                    val matchedActions = LinkedHashSet<String>()
                    enabledRules.forEach { rule ->
                        val isMatch = NotificationRuleEngine.evaluateDisplay(
                            notification = notif,
                            rules = listOf(rule.copy(actionPinToTop = true)),
                            nowMillis = nowMs
                        ).isPinned
                        if (isMatch) {
                            matchedNames.add(rule.name)
                            if (rule.actionPinToTop) matchedActions.add("Pin")
                            if (rule.actionHighlight) matchedActions.add("Highlight")
                            if (rule.actionAutoCopyOtp) matchedActions.add("OTP")
                            if (rule.actionAutoTap) matchedActions.add("Auto-tap")
                            if (rule.actionSnooze) {
                                matchedActions.add("Snooze")
                                NotificationSnoozeStore.recordSnooze(notif, rule.snoozeDurationMinutes)
                            }
                            if (rule.actionAutoDismiss) matchedActions.add("Dismiss")
                            if (rule.actionIncludeInCard) matchedActions.add("Show")
                        }
                    }
                    if (matchedNames.isNotEmpty()) {
                        put(notif.key, matchedNames.joinToString(", ") to matchedActions.joinToString(", "))
                    }
                }
            }
        }
        NotificationHistoryStore.syncActiveNotifications(
            context = context,
            activeItems = historyEligible,
            enabled = launcherState.settings.notificationHistoryEnabled,
            maxEntries = launcherState.settings.notificationHistoryLimit,
            allActiveKeys = activeKeySet,
            ruleMatchesByKey = ruleMatchesByKey
        )
    }

    LaunchedEffect(NotificationSnoozeStore.entries.size) {
        while (NotificationSnoozeStore.entries.isNotEmpty()) {
            delay(15_000L)
            NotificationSnoozeStore.pruneExpiredOrReappeared(
                NotificationHub.notifications.value.mapTo(HashSet()) { it.key }
            )
        }
    }
    val visibleNotifications = remember(
        activeNotifications,
        launcherState.settings.hideOngoingNotifications,
        launcherState.notificationRules,
        resumeTick
    ) {
        val decorated = if (launcherState.notificationRules.isEmpty()) {
            activeNotifications
        } else {
            val nowMs = System.currentTimeMillis()
            activeNotifications.map { notif ->
                val eval = NotificationRuleEngine.evaluateDisplay(
                    notification = notif,
                    rules = launcherState.notificationRules,
                    nowMillis = nowMs
                )
                notif.copy(
                    isRulePinned = eval.isPinned,
                    ruleHighlightColorArgb = eval.highlightColorArgb,
                    isRuleForceIncluded = eval.forceIncludeInCard
                )
            }
        }
        val filtered = if (launcherState.settings.hideOngoingNotifications) {
            decorated.filter {
                it.isMedia || (it.isClearable && !it.isOngoing) || it.isRuleForceIncluded
            }
        } else {
            decorated
        }
        filtered.sortedWith(
            compareByDescending<ActiveNotificationItem> { it.isRulePinned }
                .thenByDescending { it.isMedia }
                .thenByDescending { it.postTime }
        )
    }
    val hiddenOngoingCount = (activeNotifications.size - visibleNotifications.size).coerceAtLeast(0)
    val hasNotificationAccess = remember(resumeTick, activeNotifications) {
        NotificationHub.hasNotificationAccess(context)
    }
    val hasLockAccessibility = remember(resumeTick) {
        LauncherAccessibilityService.isServiceEnabled(context)
    }
    val hasCalendarPermission = remember(resumeTick, permissionTick) {
        CalendarRepository.hasCalendarPermission(context)
    }
    val hasLocationPermission = remember(resumeTick, permissionTick) {
        WeatherRepository.hasLocationPermission(context)
    }
    val hasContactsPermission = remember(resumeTick, permissionTick) {
        ContactsRepository.hasContactsPermission(context)
    }

    val appsByKey = remember(ui.allApps) { ui.allApps.associateBy { it.key } }
    val notifiedAppKeys = remember(visibleNotifications, ui.allApps) {
        if (visibleNotifications.isEmpty()) {
            emptyList()
        } else {
            val latestByPkg = HashMap<String, Long>()
            visibleNotifications.forEach { n ->
                val prev = latestByPkg[n.packageName] ?: 0L
                if (n.postTime > prev) latestByPkg[n.packageName] = n.postTime
            }
            ui.allApps
                .filter { it.packageName in latestByPkg }
                .distinctBy { it.packageName }
                .sortedWith(
                    compareByDescending<AppInfo> { latestByPkg[it.packageName] ?: 0L }
                        .thenBy { it.label.lowercase() }
                )
                .map { it.key }
        }
    }
    val appIconByPackage = remember(ui.allApps) { ui.allApps.associate { it.packageName to it.icon } }
    val tileDragThresholdPx = with(density) { 10.dp.toPx() }
    val folderDragThresholdPx = with(density) { 7.dp.toPx() }
    val widgetDragThresholdPx = with(density) { 4.dp.toPx() }
    val resolveDragThresholdPx: (DragPayload) -> Float = { payload ->
        when (payload) {
            is DragPayload.HomeWidget, is DragPayload.HomeNotificationCard, is DragPayload.HomeAppDrawerWidget -> widgetDragThresholdPx
            is DragPayload.FolderApp, is DragPayload.FolderShortcut, is DragPayload.FolderContact, is DragPayload.FolderSubfolder -> folderDragThresholdPx
            else -> tileDragThresholdPx
        }
    }

    LauncherDataEffects(
        ui = ui,
        stateHolder = stateHolder,
        launcherState = launcherState,
        appWidgetManager = appWidgetManager,
        callbacks = callbacks,
        isActivityStarted = isActivityStarted,
        resumeTick = resumeTick,
        permissionTick = permissionTick,
        hasLocationPermission = hasLocationPermission,
        hasCalendarPermission = hasCalendarPermission,
        hasContactsPermission = hasContactsPermission
    )

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(pagerState.currentPage) {
        ui.activeWidgetAzPadOverlay = null
        if (ui.focusedDrawerWidgetId != null) {
            ui.focusedDrawerWidgetId = null
            keyboardController?.hide()
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(launcherState.pages) {
        val activeWidgetIds = launcherState.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.AppDrawerWidget>()
            .mapTo(HashSet()) { it.id }
        ui.widgetSearchQueries.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.widgetSearchQueries.remove(id)
        }
        ui.widgetAzFilterLetters.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.widgetAzFilterLetters.remove(id)
        }
        ui.widgetFilterModes.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.widgetFilterModes.remove(id)
        }
        ui.drawerWidgetScrollControllers.keys.toList().forEach { id ->
            if (id !in activeWidgetIds) ui.drawerWidgetScrollControllers.remove(id)
        }
        val activePageIds = launcherState.pages.mapTo(HashSet()) { it.id }
        ui.pageScrollControllers.keys.toList().forEach { pid ->
            if (pid !in activePageIds) ui.pageScrollControllers.remove(pid)
        }
    }

    BackHandler(enabled = true) {
        val currentPage = launcherState.pages.getOrNull(pagerState.currentPage)
        val currentPageDrawerWidgets = currentPage
            ?.items
            ?.filterIsInstance<HomeItem.AppDrawerWidget>()
            .orEmpty()
        val activeSearchWidgetId = currentPageDrawerWidgets.firstOrNull {
            !ui.widgetSearchQueries[it.id].isNullOrEmpty()
        }?.id
        val activeAzWidgetId = currentPageDrawerWidgets.firstOrNull {
            !ui.widgetAzFilterLetters[it.id].isNullOrEmpty()
        }?.id
        val activeFilteredWidgetId = currentPageDrawerWidgets.firstOrNull {
            val m = ui.widgetFilterModes[it.id]
            m != null && m != DrawerFilterMode.ALL
        }?.id
        val scrolledDrawerWidgetAction = currentPageDrawerWidgets.firstNotNullOfOrNull { widget ->
            val controller = ui.drawerWidgetScrollControllers[widget.id]
            if (controller != null && controller.first()) controller.second else null
        }
        val scrolledVerticalPageAction = currentPage
            ?.takeIf { it.verticalScrollEnabled }
            ?.let { page ->
                val controller = ui.pageScrollControllers[page.id]
                if (controller != null && controller.first()) controller.second else null
            }

        when {
            ui.activeDrag != null -> {
                ui.activeDrag = null
                ui.dismissImmediateOverlays()
            }
            ui.activeWidgetAzPadOverlay != null -> ui.activeWidgetAzPadOverlay = null
            ui.widgetMenuTargetId != null -> ui.widgetMenuTargetId = null
            ui.contactMenuTarget != null -> ui.contactMenuTarget = null
            ui.shortcutMenuTarget != null -> ui.shortcutMenuTarget = null
            ui.appMenuTarget != null -> ui.appMenuTarget = null
            ui.folderOptionsTarget != null -> ui.folderOptionsTarget = null
            ui.openFolderStack.size > 1 -> ui.popFolder()
            ui.openFolderTarget != null -> ui.openFolderTarget = null
            ui.resizingWidgetId != null -> ui.resizingWidgetId = null
            ui.drawerSearchQuery.isNotEmpty() -> ui.drawerSearchQuery = ""
            ui.drawerAzFilterLetter != null -> ui.drawerAzFilterLetter = null
            ui.drawerFilterMode != DrawerFilterMode.ALL -> ui.drawerFilterMode = DrawerFilterMode.ALL
            ui.isDrawerOpen &&
                launcherState.settings.resetDrawerSortOnBack &&
                launcherState.settings.drawerSortMode != DrawerSortMode.SMART -> {
                stateHolder.setDrawerSortMode(DrawerSortMode.SMART)
            }
            ui.isDrawerOpen -> {
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = false
            }
            activeSearchWidgetId != null -> {
                ui.widgetSearchQueries.remove(activeSearchWidgetId)
                ui.focusedDrawerWidgetId = null
                keyboardController?.hide()
                focusManager.clearFocus()
            }
            ui.focusedDrawerWidgetId != null -> {
                ui.focusedDrawerWidgetId = null
                keyboardController?.hide()
                focusManager.clearFocus()
            }
            activeAzWidgetId != null -> {
                ui.widgetAzFilterLetters.remove(activeAzWidgetId)
            }
            activeFilteredWidgetId != null -> {
                ui.widgetFilterModes.remove(activeFilteredWidgetId)
            }
            currentPageDrawerWidgets.isNotEmpty() &&
                launcherState.settings.resetDrawerSortOnBack &&
                launcherState.settings.drawerSortMode != DrawerSortMode.SMART -> {
                stateHolder.setDrawerSortMode(DrawerSortMode.SMART)
            }
            scrolledDrawerWidgetAction != null -> {
                scrolledDrawerWidgetAction()
            }
            scrolledVerticalPageAction != null -> {
                scrolledVerticalPageAction()
            }
            pagerState.currentPage != launcherState.safePrimaryPageIndex -> scope.launch {
                pagerState.animateScrollToPage(launcherState.safePrimaryPageIndex)
            }
        }
    }

    val topZoneHeightPx = with(density) { 96.dp.toPx() }
    val effectiveTopRemoveBottomY = if (ui.topActionRowBottomY > 0f) ui.topActionRowBottomY + with(density) { 6.dp.toPx() } else topZoneHeightPx
    val topChromeBlockY = maxOf(effectiveTopRemoveBottomY, with(density) { 148.dp.toPx() })

    LaunchedEffect(ui.activeDrag == null) {
        if (ui.activeDrag == null) {
            ui.topPagePillBounds.clear()
            ui.topActionRowBottomY = 0f
        }
    }

    // Edge-hover auto page switching while dragging over the Home Screen.
    // Generous 42dp edge strip so thumbs don't fight system back gesture or phone case edges.
    val edgeMarginPx = with(density) { 42.dp.toPx() }
    val deepBezelPx = with(density) { 22.dp.toPx() }
    val edgePushDeltaPx = with(density) { 6.dp.toPx() }
    val dragEdgeDirection = remember(ui.activeDrag, ui.rootSize, edgeMarginPx, deepBezelPx, edgePushDeltaPx, topChromeBlockY) {
        val drag = ui.activeDrag
        val width = ui.rootSize.width.toFloat()
        if (drag == null || !drag.isOverHomeCanvas || width <= 0f || drag.currentPosition.y < topChromeBlockY) {
            0
        } else if (drag.currentPosition.x < edgeMarginPx) {
            val startedInLeftEdge = drag.startPosition.x < edgeMarginPx
            val pushedIntentionally = drag.currentPosition.x <= deepBezelPx ||
                (drag.startPosition.x - drag.currentPosition.x) >= edgePushDeltaPx
            if (!startedInLeftEdge || pushedIntentionally) -1 else 0
        } else if (drag.currentPosition.x > width - edgeMarginPx) {
            val startedInRightEdge = drag.startPosition.x > width - edgeMarginPx
            val pushedIntentionally = drag.currentPosition.x >= width - deepBezelPx ||
                (drag.currentPosition.x - drag.startPosition.x) >= edgePushDeltaPx
            if (!startedInRightEdge || pushedIntentionally) +1 else 0
        } else {
            0
        }
    }

    val latestPages by rememberUpdatedState(launcherState.pages)
    LaunchedEffect(dragEdgeDirection) {
        if (dragEdgeDirection == 0) return@LaunchedEffect
        while (true) {
            val pagesNow = latestPages
            val pageCount = pagesNow.size.coerceAtLeast(1)
            val current = pagerState.settledPage.coerceIn(0, pageCount - 1)
            val isCreatingNewPage = (dragEdgeDirection < 0 && current == 0) ||
                (dragEdgeDirection > 0 && current >= pageCount - 1)
            if (isCreatingNewPage && pagesNow.getOrNull(current)?.items.isNullOrEmpty()) {
                break
            }
            delay(if (isCreatingNewPage) 750L else 360L)
            val livePages = latestPages
            val liveCount = livePages.size.coerceAtLeast(1)
            val liveCurrent = pagerState.settledPage.coerceIn(0, liveCount - 1)
            if (dragEdgeDirection < 0) {
                if (liveCurrent > 0) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pagerState.animateScrollToPage(liveCurrent - 1)
                } else if (liveCount < 8 && livePages.getOrNull(0)?.items?.isNotEmpty() == true) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    stateHolder.addHomePageAtLeft()
                    ui.activeDrag = ui.activeDrag?.let { active ->
                        active.copy(payload = shiftHomePayloadPageIndex(active.payload, +1))
                    }
                    callbacks.onShowToast("Added page on left")
                    // Let keyed HorizontalPager shift old Page 1 to index 1, then glide onto the new Page 0
                    delay(16L)
                    pagerState.animateScrollToPage(0)
                    break
                } else {
                    break
                }
            } else if (dragEdgeDirection > 0) {
                if (liveCurrent < liveCount - 1) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pagerState.animateScrollToPage(liveCurrent + 1)
                } else if (liveCount < 8 && livePages.getOrNull(liveCurrent)?.items?.isNotEmpty() == true) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val newIdx = stateHolder.addHomePage()
                    pagerState.animateScrollToPage(newIdx)
                    break
                } else {
                    break
                }
            }
        }
    }
    val drawerDropExtraPx = with(density) { 88.dp.toPx() }
    val getDrawerHomeDropY: () -> Float = { maxOf(effectiveTopRemoveBottomY, ui.drawerTopY + drawerDropExtraPx) }
    val currentPageIndex = pagerState.currentPage.coerceIn(0, (launcherState.pages.size - 1).coerceAtLeast(0))

    val activeDrag = ui.activeDrag
    val hoverTarget = if (activeDrag == null || !activeDrag.hasEnteredDragMode) {
        null
    } else {
        computeHoverTarget(
            drag = activeDrag,
            state = launcherState,
            stateHolder = stateHolder,
            currentPageIndex = currentPageIndex,
            rootSize = ui.rootSize,
            topZoneHeightPx = effectiveTopRemoveBottomY,
            drawerHomeDropY = getDrawerHomeDropY(),
            gridBounds = ui.pageGridBounds[-1] ?: ui.pageGridBounds[currentPageIndex],
            pageScrollY = ui.pageScrollOffsetsPx[currentPageIndex] ?: 0f,
            homeTileBounds = ui.homeTileBounds,
            drawerTileBounds = ui.drawerTileBounds,
            topPagePillBounds = ui.topPagePillBounds
        )
    }

    // Hovering briefly over a page pill in the Top Page Drop Bar switches to that page
    // so the user can either release immediately (quick move) or drop onto an exact cell.
    val hoveredTopPageIndex = (hoverTarget as? HoverTarget.TopPageDropZone)?.pageIndex
    LaunchedEffect(hoveredTopPageIndex) {
        val targetIdx = hoveredTopPageIndex ?: return@LaunchedEffect
        if (targetIdx == pagerState.currentPage) return@LaunchedEffect
        delay(320L)
        if (targetIdx in latestPages.indices && targetIdx != pagerState.currentPage) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            pagerState.animateScrollToPage(targetIdx)
        }
    }

    val draggedHomeItemId = when (val payload = ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload) {
        is DragPayload.HomeApp -> payload.itemId
        is DragPayload.HomeFolder -> payload.itemId
        is DragPayload.HomeWidget -> payload.itemId
        is DragPayload.HomeNotificationCard -> payload.itemId
        is DragPayload.HomeAppDrawerWidget -> payload.itemId
        is DragPayload.HomePinnedShortcut -> payload.itemId
        is DragPayload.HomeContact -> payload.itemId
        else -> null
    }
    val draggedDrawerAppKey = (ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload as? DragPayload.DrawerApp)?.appKey
    val draggedDrawerShortcutId = (ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload as? DragPayload.DrawerShortcut)?.shortcutId
    val draggedDrawerContactLookupKey = (ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload as? DragPayload.DrawerContact)?.lookupKey

    val onEndDragAction: (Boolean) -> Unit = { wasShortLongPress ->
        handleLauncherDragEnd(
            wasShortLongPress = wasShortLongPress,
            ui = ui,
            context = context,
            stateHolder = stateHolder,
            pagerState = pagerState,
            scope = scope,
            appsByKey = appsByKey,
            topZoneHeightPx = effectiveTopRemoveBottomY,
            drawerHomeDropY = getDrawerHomeDropY(),
            callbacks = callbacks
        )
    }

    val weatherDisplayOptions = remember(
        launcherState.settings.weatherShowFeelsLike,
        launcherState.settings.weatherShowHighLow,
        launcherState.settings.weatherShowHumidity,
        launcherState.settings.weatherShowPrecipitation,
        launcherState.settings.weatherShowWind,
        launcherState.settings.weatherShowSunrise,
        launcherState.settings.weatherShowSunset
    ) {
        WeatherDisplayOptions(
            showFeelsLike = launcherState.settings.weatherShowFeelsLike,
            showHighLow = launcherState.settings.weatherShowHighLow,
            showHumidity = launcherState.settings.weatherShowHumidity,
            showPrecipitation = launcherState.settings.weatherShowPrecipitation,
            showWind = launcherState.settings.weatherShowWind,
            showSunrise = launcherState.settings.weatherShowSunrise,
            showSunset = launcherState.settings.weatherShowSunset
        )
    }

    val triggerHomeGestureAction: (HomeGestureAction) -> Unit = { action ->
        when (action) {
            HomeGestureAction.NONE -> Unit
            HomeGestureAction.LOCK_SCREEN -> callbacks.onLockScreen()
            HomeGestureAction.OPEN_DRAWER -> {
                ui.resizingWidgetId = null
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            }
            HomeGestureAction.OPEN_SEARCH -> {
                ui.resizingWidgetId = null
                ui.drawerSearchQuery = ""
                ui.drawerAutoFocusSearch = true
                ui.isDrawerOpen = true
            }
            HomeGestureAction.OPEN_SETTINGS -> {
                ui.resizingWidgetId = null
                ui.isSettingsOpen = true
            }
        }
    }

    val homeSwipeUpCallback: (() -> Unit)? =
        if (launcherState.settings.swipeUpHomeAction != HomeGestureAction.NONE) {
            { triggerHomeGestureAction(launcherState.settings.swipeUpHomeAction) }
        } else {
            null
        }
    val homeSwipeDownCallback: (() -> Unit)? =
        if (launcherState.settings.swipeDownHomeAction != HomeGestureAction.NONE) {
            { triggerHomeGestureAction(launcherState.settings.swipeDownHomeAction) }
        } else {
            null
        }

    val notificationCardBehavior = remember(
        launcherState.settings.showNotificationsInNotificationCard,
        launcherState.settings.showWeatherCalendarCard,
        launcherState.settings.pinWeatherCalendarInNotificationCard,
        launcherState.settings.notificationSwipeLeftAction,
        launcherState.settings.notificationSwipeRightAction,
        launcherState.settings.notificationSnoozeMinutes,
        launcherState.settings.swipeUpHomeAction,
        launcherState.settings.swipeDownHomeAction,
        launcherState.settings.showWidgetBorders,
        launcherState.settings.notificationTextScalePercent,
        launcherState.settings.notificationItemSpacingDp,
        launcherState.settings.notificationCardPaddingDp,
        launcherState.settings.showNotificationCardHeader,
        launcherState.settings.notificationMaxVisibleCount,
        launcherState.settings.autoCollapseEmptyNotifications,
        launcherState.settings.groupNotificationsByApp,
        NotificationSnoozeStore.entries.size
    ) {
        NotificationCardBehaviorConfig(
            showNotifications = launcherState.settings.showNotificationsInNotificationCard,
            showWeatherCalendarCard = launcherState.settings.showWeatherCalendarCard,
            pinWeatherCalendarAtTop = launcherState.settings.pinWeatherCalendarInNotificationCard,
            swipeLeftAction = launcherState.settings.notificationSwipeLeftAction,
            swipeRightAction = launcherState.settings.notificationSwipeRightAction,
            defaultSnoozeMinutes = launcherState.settings.notificationSnoozeMinutes,
            onSnoozeNotification = { key, mins ->
                val targetNotif = NotificationHub.notifications.value.firstOrNull { it.key == key }
                val ok = NotificationHub.snooze(key, mins.toLong() * 60_000L)
                if (ok) {
                    if (targetNotif != null) {
                        NotificationSnoozeStore.recordSnooze(targetNotif, mins)
                    }
                    callbacks.onShowToast("Snoozed for ${NotificationWidgetConfig.formatSnoozeLabel(mins)}")
                } else {
                    callbacks.onShowToast("Unable to snooze notification")
                }
            },
            onSwipeUpHome = homeSwipeUpCallback,
            onSwipeDownHome = homeSwipeDownCallback,
            showWidgetBorders = launcherState.settings.showWidgetBorders,
            textScalePercent = launcherState.settings.notificationTextScalePercent,
            itemSpacingDp = launcherState.settings.notificationItemSpacingDp,
            cardPaddingDp = launcherState.settings.notificationCardPaddingDp,
            showCardHeader = launcherState.settings.showNotificationCardHeader,
            maxVisibleCount = launcherState.settings.notificationMaxVisibleCount,
            autoCollapseWhenEmpty = launcherState.settings.autoCollapseEmptyNotifications,
            groupNotificationsByApp = launcherState.settings.groupNotificationsByApp,
            snoozedCount = NotificationSnoozeStore.entries.size,
            onOpenSnoozedQueue = {
                ui.openFolderTarget = null
                ui.isSnoozedQueueOpen = true
            },
            onOpenNotificationHistory = {
                ui.openFolderTarget = null
                ui.isNotificationHistoryOpen = true
            },
            onOpenNotificationRules = {
                ui.openFolderTarget = null
                ui.isNotificationRulesOpen = true
            },
            onOpenAllNotifications = {
                ui.openFolderTarget = null
                ui.isAllNotificationsDialogOpen = true
            },
            onOpenSettings = {
                ui.openFolderTarget = null
                ui.openSettings(LauncherSettingsSection.NOTIFICATIONS)
            }
        )
    }

    LaunchedEffect(visibleNotifications) {
        NotificationUiRuntimeStore.pruneSeenNotifications(visibleNotifications)
    }

    val notificationBadgesByPackage by remember(
        visibleNotifications,
        launcherState.settings.showNotificationBadges
    ) {
        derivedStateOf {
            if (!launcherState.settings.showNotificationBadges || visibleNotifications.isEmpty()) {
                emptyMap()
            } else {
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
                grouped
            }
        }
    }

    val launchOrPreviewApp: (AppInfo) -> Unit = { app ->
        val appNotifs = visibleNotifications.filter { it.packageName == app.packageName }
        if (launcherState.settings.openNotificationDialogOnAppTap && appNotifs.isNotEmpty()) {
            NotificationUiRuntimeStore.markNotificationsSeen(appNotifs)
            ui.appNotificationDialogTarget = app
        } else {
            ui.openFolderTarget = null
            ui.isDrawerOpen = false
            ui.drawerAutoFocusSearch = false
            ui.drawerSearchQuery = ""
            stateHolder.recordAppLaunch(app.key)
            callbacks.onLaunchApp(app)
        }
    }

    val isDraggingOverHomeGlobal = ui.activeDrag?.isOverHomeCanvas == true
    val isDraggingDrawerAppInDrawerGlobal = ui.activeDrag?.let {
        val p = it.payload
        it.hasEnteredDragMode && !it.promotedToHome && (
            p is DragPayload.DrawerApp ||
                p is DragPayload.DrawerShortcut ||
                p is DragPayload.DrawerContact ||
                (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
                (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
                (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER) ||
                (p is DragPayload.FolderSubfolder && p.fromLocation == FolderLocation.DRAWER)
            )
    } == true

    val latestLaunchOrPreviewApp by rememberUpdatedState(launchOrPreviewApp)
    val latestOnEndDragAction by rememberUpdatedState(onEndDragAction)
    val latestGetDrawerHomeDropY by rememberUpdatedState(getDrawerHomeDropY)
    val latestAppsByKey by rememberUpdatedState(appsByKey)
    val latestHomeSwipeDown by rememberUpdatedState(homeSwipeDownCallback)
    val latestHomeSwipeUp by rememberUpdatedState(homeSwipeUpCallback)

    val appDrawerWidgetBridge = remember(
        ui.isDrawerOpen,
        hasContactsPermission,
        resumeTick,
        isDraggingOverHomeGlobal,
        isDraggingDrawerAppInDrawerGlobal,
        draggedDrawerAppKey,
        draggedDrawerShortcutId,
        draggedDrawerContactLookupKey,
        hoverTarget,
        homeSwipeDownCallback != null,
        homeSwipeUpCallback != null
    ) {
        AppDrawerWidgetHostBridge(
            isFullDrawerOpen = ui.isDrawerOpen,
            hasContactsPermission = hasContactsPermission,
            refreshKey = resumeTick,
            getWidgetSearchQuery = { id -> ui.widgetSearchQueries[id].orEmpty() },
            onWidgetSearchQueryChange = { id, q ->
                if (q.isEmpty()) ui.widgetSearchQueries.remove(id) else ui.widgetSearchQueries[id] = q
            },
            getWidgetAzLetter = { id -> ui.widgetAzFilterLetters[id] },
            onWidgetAzLetterChange = { id, letter ->
                if (letter.isNullOrEmpty()) ui.widgetAzFilterLetters.remove(id) else ui.widgetAzFilterLetters[id] = letter
            },
            getWidgetFilterMode = { id -> ui.widgetFilterModes[id] ?: DrawerFilterMode.ALL },
            onWidgetSelectFilterMode = { id, mode ->
                if (mode == DrawerFilterMode.ALL) {
                    ui.widgetFilterModes.remove(id)
                } else {
                    ui.widgetAzFilterLetters.remove(id)
                    ui.widgetFilterModes[id] = mode
                }
            },
            onSelectSortMode = { mode -> stateHolder.setDrawerSortMode(mode) },
            isDraggingOverHome = isDraggingOverHomeGlobal,
            isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawerGlobal,
            draggedAppKey = draggedDrawerAppKey,
            draggedShortcutId = draggedDrawerShortcutId,
            draggedContactLookupKey = draggedDrawerContactLookupKey,
            hoverTarget = hoverTarget,
            onRegisterDrawerBounds = { key, rect -> ui.drawerTileBounds[key] = rect },
            onUnregisterDrawerBounds = { key -> ui.drawerTileBounds.remove(key) },
            onRegisterDrawerTopY = { topY -> ui.drawerTopY = topY },
            onCreateDrawerFolder = { ui.creatingFolderLocation = FolderLocation.DRAWER },
            onReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
            onAddDrawerShortcut = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
            onAddDrawerContact = { ui.contactPickerDestination = PinDestination.DrawerTarget },
            onCreateContact = { callbacks.onRequestCreateContact(null) },
            onOpenSettings = { ui.isSettingsOpen = true },
            onBackupLayout = callbacks.onBackupLayout,
            onRestoreLayout = callbacks.onRestoreLayout,
            onRequestContactsPermission = callbacks.onRequestContactsPermission,
            onLaunchApp = { app, wasSearch ->
                if (wasSearch) {
                    stateHolder.recordRecentSearchItem(RecentSearchItem.App(app.key))
                }
                latestLaunchOrPreviewApp(app)
            },
            onLaunchPinnedShortcut = { sc, wasSearch ->
                if (wasSearch) {
                    stateHolder.recordRecentSearchItem(RecentSearchItem.Shortcut(sc.id))
                }
                stateHolder.recordShortcutLaunch(sc.id)
                when {
                    LauncherBuiltinShortcuts.isLockScreen(sc) -> callbacks.onLockScreen()
                    LauncherBuiltinShortcuts.isAllNotifications(sc) -> {
                        ui.openFolderTarget = null
                        ui.isAllNotificationsDialogOpen = true
                    }
                    LauncherBuiltinShortcuts.isNotificationHistory(sc) -> {
                        ui.openFolderTarget = null
                        ui.isNotificationHistoryOpen = true
                    }
                    else -> callbacks.onLaunchPinnedShortcut(sc)
                }
            },
            onLaunchAvailableShortcut = { item, wasSearch ->
                val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                val savedId = stateHolder.recordAppShortcutLaunch(cached)
                if (wasSearch) {
                    stateHolder.recordRecentSearchItem(RecentSearchItem.Shortcut(savedId))
                }
                if (!AppRepository.launchShortcutInfo(context, item.shortcutInfo)) {
                    callbacks.onShowToast("Unable to open shortcut")
                }
            },
            onPinAvailableShortcut = { item -> ui.pendingPinSearchShortcut = item },
            onOpenContact = { contact, wasSearch ->
                if (wasSearch) {
                    stateHolder.recordRecentSearchContact(contact)
                }
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
            },
            onDialContact = { contact, wasSearch ->
                if (wasSearch) {
                    stateHolder.recordRecentSearchContact(contact)
                }
                stateHolder.recordContactInteraction(contact)
                val phone = contact.primaryPhone
                if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onDialContact(phone)
            },
            onMessageContact = { contact, wasSearch ->
                if (wasSearch) {
                    stateHolder.recordRecentSearchContact(contact)
                }
                stateHolder.recordContactInteraction(contact)
                val phone = contact.primaryPhone
                if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onMessageContact(phone)
            },
            onLongPressContact = { contact ->
                val live = stateHolder.state
                val inDrawer = live.isContactInDrawer(contact.lookupKey)
                ui.contactMenuTarget = ContactMenuTarget(
                    contact = contact,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in live.appUsageStats)
                )
            },
            onFolderClick = { folder, wasSearch ->
                if (wasSearch) {
                    stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                }
                val anchor = ui.drawerTileBounds["folder:${folder.id}"] ?: ui.drawerTileBounds["recent_folder:${folder.id}"]
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.lastTouchRootPos
                )
            },
            onLongPressRecentSearchItem = { recentItem, anchorRect ->
                val live = stateHolder.state
                when (recentItem) {
                    is RecentSearchItem.App -> {
                        latestAppsByKey[recentItem.appKey]?.let { app ->
                            ui.appMenuTarget = AppMenuTarget(
                                app = app,
                                homeItemId = null,
                                isInDrawer = true,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                    }
                    is RecentSearchItem.Folder -> {
                        ui.folderOptionsTarget = FolderContextTarget(
                            folderId = recentItem.folderId,
                            location = FolderLocation.DRAWER,
                            anchorRect = anchorRect,
                            recentSearchItemId = recentItem.id
                        )
                    }
                    is RecentSearchItem.Shortcut -> {
                        val inDrawer = live.isShortcutInDrawer(recentItem.shortcutId)
                        ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                            shortcutId = recentItem.shortcutId,
                            homeItemId = null,
                            folderId = null,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer,
                            anchorRect = anchorRect,
                            recentSearchItemId = recentItem.id
                        )
                    }
                    is RecentSearchItem.Contact -> {
                        live.cachedContacts[recentItem.lookupKey]?.let { contact ->
                            val inDrawer = live.isContactInDrawer(contact.lookupKey)
                            ui.contactMenuTarget = ContactMenuTarget(
                                contact = contact,
                                isInDrawer = inDrawer,
                                isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in live.appUsageStats),
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                    }
                }
            },
            onClearRecentSearches = {
                stateHolder.clearRecentSearchItems()
                callbacks.onShowToast("Recent searches cleared")
            },
            onStartDrag = { payload, startPos ->
                if (!stateHolder.state.settings.lockLayoutEditing) {
                    ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = resolveDragThresholdPx(payload))
                }
                ui.showImmediateLongPressOverlay(payload, stateHolder, latestAppsByKey, startPos)
            },
            onDragDelta = { delta ->
                ui.activeDrag = ui.activeDrag?.let { current ->
                    val nextPos = current.currentPosition + delta
                    val nextDist = current.totalDistancePx + delta.getDistance()
                    val isPromotableDrawerItem =
                        current.payload is DragPayload.DrawerApp ||
                            current.payload is DragPayload.DrawerShortcut ||
                            current.payload is DragPayload.DrawerContact
                    val shouldPromote = current.promotedToHome ||
                        (isPromotableDrawerItem && nextDist >= current.dragThresholdPx && nextPos.y < latestGetDrawerHomeDropY())
                    val next = current.copy(
                        currentPosition = nextPos,
                        totalDistancePx = nextDist,
                        promotedToHome = shouldPromote
                    )
                    if (next.hasEnteredDragMode) {
                        ui.dismissImmediateOverlays()
                    }
                    next
                }
            },
            onEndDrag = { wasShort -> latestOnEndDragAction(wasShort) },
            onCancelDrag = {
                val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                ui.activeDrag = null
                if (wasDragging) {
                    ui.dismissImmediateOverlays()
                    stateHolder.pruneEmptyPagesIfEnabled()
                }
            },
            onSwipeDownAtTop = if (homeSwipeDownCallback != null) ({ latestHomeSwipeDown?.invoke() }) else null,
            onSwipeUpAtBottom = if (homeSwipeUpCallback != null) ({ latestHomeSwipeUp?.invoke() }) else null,
            onWidgetSearchFocusChange = { widgetId, focused ->
                if (focused) {
                    ui.focusedDrawerWidgetId = widgetId
                } else if (ui.focusedDrawerWidgetId == widgetId) {
                    ui.focusedDrawerWidgetId = null
                }
            },
            onUpdateWidgetAzPadOverlay = { overlayState ->
                ui.activeWidgetAzPadOverlay = overlayState
            },
            onRegisterWidgetScrollController = { widgetId, isScrolled, scrollToTop ->
                ui.drawerWidgetScrollControllers[widgetId] = isScrolled to scrollToTop
            },
            onUnregisterWidgetScrollController = { widgetId ->
                ui.drawerWidgetScrollControllers.remove(widgetId)
            }
        )
    }

    val isAnyGlassOverlayOpen = ui.isDrawerOpen ||
        ui.openFolderTarget != null ||
        ui.appMenuTarget != null ||
        ui.folderOptionsTarget != null ||
        ui.shortcutMenuTarget != null ||
        ui.contactMenuTarget != null ||
        ui.widgetMenuTargetId != null ||
        ui.activeWidgetAzPadOverlay != null ||
        ui.isHomeMenuOpen ||
        ui.isHomeAddItemPickerOpen ||
        ui.isSettingsOpen ||
        ui.isWeatherConfigOpen ||
        ui.isNotificationRulesOpen ||
        ui.notificationRuleEditorSeed != null ||
        ui.isNotificationContainersOpen ||
        ui.editingNotificationContainer != null ||
        ui.isCreatingNotificationContainer ||
        ui.configuringNotificationCardId != null ||
        ui.isSnoozedQueueOpen ||
        ui.appNotificationDialogTarget != null ||
        ui.isAllNotificationsDialogOpen ||
        ui.isNotificationHistoryOpen ||
        ui.isReorderPinnedDrawerOpen ||
        ui.renameFolderId != null ||
        ui.manageAppsFolderId != null ||
        ui.folderSettingsFolderId != null ||
        ui.creatingFolderLocation != null ||
        ui.creatingSubfolderParentId != null ||
        ui.movingFolderToParentId != null ||
        ui.movingWidgetToFolderId != null ||
        ui.widgetPickerDestination != null ||
        ui.shortcutPickerDestination != null ||
        ui.contactPickerDestination != null ||
        ui.pendingPinSearchShortcut != null ||
        ui.pendingDeleteFolderId != null ||
        ui.pendingDeleteShortcutId != null ||
        ui.pendingDeleteContactLookupKey != null ||
        ui.pendingRemovePageIndex != null ||
        pendingSystemPinRequest != null ||
        pendingLegacyPinRequest != null

    val targetGlassBlurDp = if (
        launcherState.settings.themeMode == ThemeModeOption.TRANSPARENT &&
        launcherState.settings.glassBlurRadiusDp > 0 &&
        isAnyGlassOverlayOpen &&
        !isDraggingOverHomeGlobal
    ) {
        launcherState.settings.glassBlurRadiusDp.dp
    } else {
        0.dp
    }
    val animatedHomeBlurDp by animateDpAsState(
        targetValue = targetGlassBlurDp,
        animationSpec = tween(durationMillis = 160),
        label = "transparent_home_blur"
    )
    val targetWindowBlurPx = with(density) { (targetGlassBlurDp * 1.35f).toPx().roundToInt() }
    LaunchedEffect(targetWindowBlurPx) {
        callbacks.onUpdateWindowBackdropBlur(targetWindowBlurPx)
    }

    val anyNotifCardHasSearch = remember(launcherState.settings.notificationCardSearchPosition, launcherState.pages) {
        launcherState.settings.notificationCardSearchPosition != NotificationCardSearchPosition.OFF ||
            launcherState.pages.any { p ->
                p.items.any {
                    it is HomeItem.NotificationCard &&
                        it.searchPositionOverride != null &&
                        it.searchPositionOverride != NotificationCardSearchPosition.OFF
                }
            }
    }
    val notifCardAzPadRows = remember(
        anyNotifCardHasSearch,
        ui.allApps,
        launcherState.drawerFolderIds,
        launcherState.drawerShortcutIds,
        launcherState.drawerContactLookupKeys
    ) {
        if (!anyNotifCardHasSearch) {
            emptyList()
        } else {
            buildNotificationCardAzPadRows(launcherState, ui.allApps)
        }
    }

    val notificationCardQuickHubBridge = remember(
        launcherState,
        ui.allApps,
        appsByKey,
        appIconByPackage,
        ui.shortcutIcons,
        ui.cachedContactPhotos,
        visibleNotifications,
        notifCardAzPadRows
    ) {
        val addedCount = launcherState.drawerShortcutIds.size + launcherState.drawerContactLookupKeys.size
        val hiddenCount = launcherState.hiddenDrawerItemKeys.size
        NotificationCardQuickHubBridge(
            launcherState = launcherState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            notifications = visibleNotifications,
            searchPosition = launcherState.settings.notificationCardSearchPosition,
            containers = launcherState.notificationCardContainers,
            azPadRows = notifCardAzPadRows,
            foldersCount = launcherState.drawerFolderIds.size,
            addedItemsCount = addedCount,
            hiddenItemsCount = hiddenCount,
            hasReorderablePinnedItems = launcherState.orderedPinnedDrawerItemTokens().size >= 2,
            onLaunchApp = { app -> latestLaunchOrPreviewApp(app) },
            onLongPressApp = { app, anchor ->
                ui.appMenuTarget = AppMenuTarget(
                    app = app,
                    homeItemId = null,
                    isInDrawer = true,
                    anchorRect = anchor
                )
            },
            onLaunchShortcut = { sc ->
                stateHolder.recordShortcutLaunch(sc.id)
                when {
                    LauncherBuiltinShortcuts.isLockScreen(sc) -> callbacks.onLockScreen()
                    LauncherBuiltinShortcuts.isAllNotifications(sc) -> {
                        ui.openFolderTarget = null
                        ui.isAllNotificationsDialogOpen = true
                    }
                    LauncherBuiltinShortcuts.isNotificationHistory(sc) -> {
                        ui.openFolderTarget = null
                        ui.isNotificationHistoryOpen = true
                    }
                    else -> callbacks.onLaunchPinnedShortcut(sc)
                }
            },
            onLongPressShortcut = { sc, anchor ->
                val inDrawer = stateHolder.state.isShortcutInDrawer(sc.id)
                ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = sc.id,
                    homeItemId = null,
                    folderId = null,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer,
                    anchorRect = anchor
                )
            },
            onOpenContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
            },
            onLongPressContact = { contact, anchor ->
                val live = stateHolder.state
                val inDrawer = live.isContactInDrawer(contact.lookupKey)
                ui.contactMenuTarget = ContactMenuTarget(
                    contact = contact,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in live.appUsageStats),
                    anchorRect = anchor
                )
            },
            onOpenFolder = { folder, anchor ->
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.lastTouchRootPos
                )
            },
            onLongPressFolder = { folder, anchor ->
                ui.folderOptionsTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor
                )
            },
            onOpenDrawerSearch = {
                ui.resizingWidgetId = null
                ui.drawerSearchQuery = ""
                ui.drawerAzFilterLetter = null
                ui.drawerFilterMode = DrawerFilterMode.ALL
                ui.drawerAutoFocusSearch = true
                ui.isDrawerOpen = true
            },
            onOpenDrawerWithAzLetter = { letter ->
                ui.resizingWidgetId = null
                ui.drawerSearchQuery = ""
                ui.drawerFilterMode = DrawerFilterMode.ALL
                ui.drawerAzFilterLetter = letter
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            },
            onUpdateAzPadOverlay = { overlay ->
                ui.activeWidgetAzPadOverlay = overlay
            },
            onSelectSortModeAndOpenDrawer = { mode ->
                stateHolder.setDrawerSortMode(mode)
                ui.resizingWidgetId = null
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            },
            onSelectFilterModeAndOpenDrawer = { mode ->
                ui.resizingWidgetId = null
                ui.drawerAzFilterLetter = null
                ui.drawerFilterMode = mode
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            },
            onCreateDrawerFolder = { ui.creatingFolderLocation = FolderLocation.DRAWER },
            onReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
            onAddDrawerShortcut = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
            onAddDrawerContact = { ui.contactPickerDestination = PinDestination.DrawerTarget },
            onCreateContact = { callbacks.onRequestCreateContact(null) },
            onOpenSettings = { ui.openSettings(LauncherSettingsSection.NOTIFICATIONS) },
            onBackupLayout = callbacks.onBackupLayout,
            onRestoreLayout = callbacks.onRestoreLayout,
            onManageContainers = { ui.isNotificationContainersOpen = true }
        )
    }

    CompositionLocalProvider(
        LocalWeatherDisplayOptions provides weatherDisplayOptions,
        LocalLauncherFolders provides launcherState.folders,
        LocalNotificationCardBehavior provides notificationCardBehavior,
        LocalNotificationCardQuickHubBridge provides notificationCardQuickHubBridge,
        LocalNotificationBadgesByPackage provides notificationBadgesByPackage,
        LocalIconLabelSizeSp provides launcherState.settings.iconLabelSizeSp,
        LocalShowIconLabelBackground provides launcherState.settings.showIconLabelBackground,
        LocalAppDrawerWidgetHostBridge provides appDrawerWidgetBridge,
        LocalIsLauncherStarted provides isActivityStarted,
        LocalWidgetThemeEpoch provides themeConfigTick
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { ui.rootSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    ui.lastTouchRootPos = down.position
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && animatedHomeBlurDp > 0.5.dp) {
                        Modifier.blur(
                            radius = animatedHomeBlurDp,
                            edgeTreatment = BlurredEdgeTreatment.Unbounded
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
        HomeScreen(
            state = launcherState,
            pagerState = pagerState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            notifications = visibleNotifications,
            hiddenOngoingCount = hiddenOngoingCount,
            hasNotificationAccess = hasNotificationAccess,
            weatherState = ui.weatherState,
            hasCalendarPermission = hasCalendarPermission,
            upcomingCalendarEvents = ui.upcomingCalendarEvents,
            resizingWidgetId = ui.resizingWidgetId,
            draggedHomeItemId = draggedHomeItemId,
            hoverTarget = hoverTarget,
            isDropTargetActive = ui.activeDrag?.isOverHomeCanvas == true && hoverTarget != HoverTarget.BottomCancelZone,
            isDragActive = ui.activeDrag?.hasEnteredDragMode == true,
            dragPositionY = ui.activeDrag?.takeIf { it.isOverHomeCanvas }?.currentPosition?.y,
            onRegisterGridBounds = { pageIdx, rect -> ui.pageGridBounds[pageIdx] = rect },
            onRegisterPageScrollY = { pageIdx, scrollY -> ui.pageScrollOffsetsPx[pageIdx] = scrollY },
            onRegisterPageScrollController = { pageId, isScrolled, scrollToTop ->
                ui.pageScrollControllers[pageId] = isScrolled to scrollToTop
            },
            onUnregisterPageScrollController = { pageId ->
                ui.pageScrollControllers.remove(pageId)
            },
            onRegisterTileBounds = { pageIdx, itemId, rect -> ui.homeTileBounds["$pageIdx:$itemId"] = rect },
            onUnregisterTileBounds = { pageIdx, itemId -> ui.homeTileBounds.remove("$pageIdx:$itemId") },
            onDoubleTapEmptySpace = {
                when (launcherState.settings.doubleTapHomeAction) {
                    HomeGestureAction.NONE -> Unit
                    HomeGestureAction.LOCK_SCREEN -> callbacks.onLockScreen()
                    HomeGestureAction.OPEN_DRAWER -> {
                        ui.resizingWidgetId = null
                        ui.drawerAutoFocusSearch = false
                        ui.isDrawerOpen = true
                    }
                    HomeGestureAction.OPEN_SEARCH -> {
                        ui.resizingWidgetId = null
                        ui.drawerSearchQuery = ""
                        ui.drawerAutoFocusSearch = true
                        ui.isDrawerOpen = true
                    }
                    HomeGestureAction.OPEN_SETTINGS -> {
                        ui.resizingWidgetId = null
                        ui.isSettingsOpen = true
                    }
                }
            },
            onLongPressEmptySpace = { ui.isHomeMenuOpen = true },
            onSwipeUpHome = {
                when (launcherState.settings.swipeUpHomeAction) {
                    HomeGestureAction.NONE -> Unit
                    HomeGestureAction.LOCK_SCREEN -> callbacks.onLockScreen()
                    HomeGestureAction.OPEN_DRAWER -> {
                        ui.resizingWidgetId = null
                        ui.drawerAutoFocusSearch = false
                        ui.isDrawerOpen = true
                    }
                    HomeGestureAction.OPEN_SEARCH -> {
                        ui.resizingWidgetId = null
                        ui.drawerSearchQuery = ""
                        ui.drawerAutoFocusSearch = true
                        ui.isDrawerOpen = true
                    }
                    HomeGestureAction.OPEN_SETTINGS -> {
                        ui.resizingWidgetId = null
                        ui.isSettingsOpen = true
                    }
                }
            },
            onSwipeDownHome = {
                when (launcherState.settings.swipeDownHomeAction) {
                    HomeGestureAction.NONE -> Unit
                    HomeGestureAction.LOCK_SCREEN -> callbacks.onLockScreen()
                    HomeGestureAction.OPEN_DRAWER -> {
                        ui.resizingWidgetId = null
                        ui.drawerAutoFocusSearch = false
                        ui.isDrawerOpen = true
                    }
                    HomeGestureAction.OPEN_SEARCH -> {
                        ui.resizingWidgetId = null
                        ui.drawerSearchQuery = ""
                        ui.drawerAutoFocusSearch = true
                        ui.isDrawerOpen = true
                    }
                    HomeGestureAction.OPEN_SETTINGS -> {
                        ui.resizingWidgetId = null
                        ui.isSettingsOpen = true
                    }
                }
            },
            onLaunchApp = { app ->
                launchOrPreviewApp(app)
            },
            onLaunchPinnedShortcut = { sc ->
                stateHolder.recordShortcutLaunch(sc.id)
                when {
                    LauncherBuiltinShortcuts.isLockScreen(sc) -> callbacks.onLockScreen()
                    LauncherBuiltinShortcuts.isAllNotifications(sc) -> {
                        ui.openFolderTarget = null
                        ui.isAllNotificationsDialogOpen = true
                    }
                    LauncherBuiltinShortcuts.isNotificationHistory(sc) -> {
                        ui.openFolderTarget = null
                        ui.isNotificationHistoryOpen = true
                    }
                    else -> callbacks.onLaunchPinnedShortcut(sc)
                }
            },
            onOpenContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
            },
            onFolderClick = { folder ->
                val anchor = ui.resolveHomeFolderRect(launcherState, currentPageIndex, folder.id)
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.HOME,
                    anchorRect = anchor,
                    touchPosition = ui.lastTouchRootPos
                )
            },
            onStartHomeDrag = { payload, startPos ->
                if (isEditLocked) {
                    ui.resizingWidgetId = null
                    ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
                } else {
                    if (payload !is DragPayload.HomeWidget && payload !is DragPayload.HomeNotificationCard && payload !is DragPayload.HomeAppDrawerWidget) {
                        ui.resizingWidgetId = null
                    }
                    ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = resolveDragThresholdPx(payload))
                    ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
                }
            },
            onHomeDragDelta = { delta ->
                ui.activeDrag = ui.activeDrag?.let { current ->
                    val nextDist = current.totalDistancePx + delta.getDistance()
                    val next = current.copy(
                        currentPosition = current.currentPosition + delta,
                        totalDistancePx = nextDist
                    )
                    if (next.hasEnteredDragMode) {
                        ui.dismissImmediateOverlays()
                    }
                    next
                }
            },
            onEndHomeDrag = onEndDragAction,
            onCancelHomeDrag = {
                val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                ui.activeDrag = null
                if (wasDragging) {
                    ui.dismissImmediateOverlays()
                    stateHolder.pruneEmptyPagesIfEnabled()
                }
            },
            onLongPressWidget = { widgetId ->
                if (isEditLocked) {
                    callbacks.onShowToast("Layout editing is locked")
                } else {
                    ui.dismissImmediateOverlays()
                    ui.resizingWidgetId = null
                    ui.widgetMenuTargetId = widgetId
                }
            },
            onFinishResizeWidget = { ui.resizingWidgetId = null },
            onResizeWidgetSpan = { id, newColSpan, newRowSpan ->
                if (!stateHolder.resizeWidgetSpan(id, newColSpan, newRowSpan)) {
                    callbacks.onShowToast("Not enough grid space to resize")
                }
            },
            onResizeWidgetRect = { id, newRect -> stateHolder.resizeWidgetRect(id, newRect) },
            onOpenWidgetSettings = { appWidgetId ->
                ui.resizingWidgetId = null
                callbacks.onOpenWidgetSettings(appWidgetId)
            },
            onToggleHomeWidgetPadding = { itemId -> stateHolder.toggleHomeWidgetPadding(itemId) },
            onMoveWidgetToFolderClick = { widgetItemId -> ui.movingWidgetToFolderId = widgetItemId },
            onRebindHomeWidgetClick = { widgetItem ->
                widgetItem.providerComponent?.let { comp ->
                    callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindHomeWidget(widgetItem.id))
                }
            },
            onRemoveHomeItem = { id ->
                if (ui.resizingWidgetId == id) ui.resizingWidgetId = null
                NotificationUiRuntimeStore.clearCard(context, id)
                stateHolder.removeHomeItem(id)
            },
            onRefreshWeather = { ui.weatherRefreshTick++ },
            onConfigureWeather = { ui.isWeatherConfigOpen = true },
            onRequestLocationPermission = callbacks.onRequestLocationPermission,
            onOpenWeatherDetails = {
                val loc = (ui.weatherState as? WeatherUiState.Loaded)?.snapshot?.locationName
                callbacks.onOpenWeatherDetails(loc)
            },
            onRequestCalendarPermission = callbacks.onRequestCalendarPermission,
            onOpenCalendarEvent = callbacks.onOpenCalendarEvent,
            onOpenCalendarApp = callbacks.onOpenCalendarApp,
            onRequestNotificationAccess = callbacks.onOpenNotificationAccessSettings,
            onOpenNotification = callbacks.onOpenNotification,
            onTriggerNotificationAction = callbacks.onTriggerNotificationAction,
            onSendDirectReply = callbacks.onSendDirectReply,
            onDismissNotification = { key -> NotificationHub.dismiss(key) },
            onCreateRuleFromNotification = { notif ->
                ui.notificationRuleEditorSeed = RuleEditorSheetSeed(fromNotification = notif)
            },
            onClearAllClearableNotifications = { NotificationHub.clearAllClearable() },
            onClickFolderInWidget = { folder, anchor ->
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.lastTouchRootPos
                )
            }
        )
        }

        if (ui.isDrawerOpen) {
            val isDraggingOverHome = ui.activeDrag?.isOverHomeCanvas == true
            val isDraggingDrawerAppInDrawer = ui.activeDrag?.let {
                val p = it.payload
                it.hasEnteredDragMode && !it.promotedToHome && (
                    p is DragPayload.DrawerApp ||
                        p is DragPayload.DrawerShortcut ||
                        p is DragPayload.DrawerContact ||
                        (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
                        (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
                        (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER) ||
                        (p is DragPayload.FolderSubfolder && p.fromLocation == FolderLocation.DRAWER)
                    )
            } == true

            AppDrawerOverlay(
                state = launcherState,
                allApps = ui.allApps,
                appsByKey = appsByKey,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                appShortcutSearchResults = ui.appShortcutSearchResults,
                contactSearchResults = ui.contactSearchResults,
                hasContactsPermission = hasContactsPermission,
                notifications = visibleNotifications,
                searchQuery = ui.drawerSearchQuery,
                selectedAzLetter = ui.drawerAzFilterLetter,
                filterMode = ui.drawerFilterMode,
                onSelectFilterMode = { mode ->
                    ui.drawerFilterMode = mode
                    if (mode != DrawerFilterMode.ALL) ui.drawerAzFilterLetter = null
                },
                onSelectSortMode = { mode -> stateHolder.setDrawerSortMode(mode) },
                autoFocusSearch = ui.drawerAutoFocusSearch,
                refreshKey = resumeTick,
                isDraggingOverHome = isDraggingOverHome,
                isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawer,
                draggedAppKey = draggedDrawerAppKey,
                draggedShortcutId = draggedDrawerShortcutId,
                draggedContactLookupKey = draggedDrawerContactLookupKey,
                hoverTarget = hoverTarget,
                onSearchAutoFocusConsumed = { ui.drawerAutoFocusSearch = false },
                onRegisterDrawerBounds = { key, rect -> ui.drawerTileBounds[key] = rect },
                onUnregisterDrawerBounds = { key -> ui.drawerTileBounds.remove(key) },
                onRegisterDrawerTopY = { topY -> ui.drawerTopY = topY },
                onSearchQueryChange = { q ->
                    ui.drawerSearchQuery = q
                    if (q.isNotBlank()) ui.drawerAzFilterLetter = null
                },
                onSelectAzLetter = { ui.drawerAzFilterLetter = it },
                onClose = {
                    ui.drawerSearchQuery = ""
                    ui.drawerAutoFocusSearch = false
                    ui.isDrawerOpen = false
                },
                onCreateDrawerFolder = { ui.creatingFolderLocation = FolderLocation.DRAWER },
                onReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
                onAddDrawerShortcut = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
                onAddDrawerContact = { ui.contactPickerDestination = PinDestination.DrawerTarget },
                onCreateContact = { callbacks.onRequestCreateContact(null) },
                onOpenSettings = { ui.isSettingsOpen = true },
                onBackupLayout = callbacks.onBackupLayout,
                onRestoreLayout = callbacks.onRestoreLayout,
                onRequestContactsPermission = callbacks.onRequestContactsPermission,
                onLaunchApp = { app ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.App(app.key))
                    }
                    launchOrPreviewApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.Shortcut(sc.id))
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordShortcutLaunch(sc.id)
                    when {
                        LauncherBuiltinShortcuts.isLockScreen(sc) -> callbacks.onLockScreen()
                        LauncherBuiltinShortcuts.isAllNotifications(sc) -> {
                            ui.openFolderTarget = null
                            ui.isAllNotificationsDialogOpen = true
                        }
                        LauncherBuiltinShortcuts.isNotificationHistory(sc) -> {
                            ui.openFolderTarget = null
                            ui.isNotificationHistoryOpen = true
                        }
                        else -> callbacks.onLaunchPinnedShortcut(sc)
                    }
                },
                onLaunchAvailableShortcut = { item ->
                    val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                    val savedId = stateHolder.recordAppShortcutLaunch(cached)
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.Shortcut(savedId))
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    if (!AppRepository.launchShortcutInfo(context, item.shortcutInfo)) {
                        callbacks.onShowToast("Unable to open shortcut")
                    }
                },
                onPinAvailableShortcut = { item -> ui.pendingPinSearchShortcut = item },
                onOpenContact = { contact ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchContact(contact)
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    callbacks.onOpenContact(contact)
                },
                onDialContact = { contact ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchContact(contact)
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    val phone = contact.primaryPhone
                    if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onDialContact(phone)
                },
                onMessageContact = { contact ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchContact(contact)
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    val phone = contact.primaryPhone
                    if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onMessageContact(phone)
                },
                onLongPressContact = { contact ->
                    val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                    ui.contactMenuTarget = ContactMenuTarget(
                        contact = contact,
                        isInDrawer = inDrawer,
                        isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats)
                    )
                },
                onFolderClick = { folder ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                    }
                    val anchor = ui.drawerTileBounds["folder:${folder.id}"] ?: ui.drawerTileBounds["recent_folder:${folder.id}"]
                    ui.openFolderTarget = FolderContextTarget(
                        folderId = folder.id,
                        location = FolderLocation.DRAWER,
                        anchorRect = anchor,
                        touchPosition = ui.lastTouchRootPos
                    )
                },
                onLongPressRecentSearchItem = { recentItem, anchorRect ->
                    when (recentItem) {
                        is RecentSearchItem.App -> {
                            appsByKey[recentItem.appKey]?.let { app ->
                                ui.appMenuTarget = AppMenuTarget(
                                    app = app,
                                    homeItemId = null,
                                    isInDrawer = true,
                                    anchorRect = anchorRect,
                                    recentSearchItemId = recentItem.id
                                )
                            }
                        }
                        is RecentSearchItem.Folder -> {
                            ui.folderOptionsTarget = FolderContextTarget(
                                folderId = recentItem.folderId,
                                location = FolderLocation.DRAWER,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                        is RecentSearchItem.Shortcut -> {
                            val inDrawer = launcherState.isShortcutInDrawer(recentItem.shortcutId)
                            ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                                shortcutId = recentItem.shortcutId,
                                homeItemId = null,
                                folderId = null,
                                isInDrawer = inDrawer,
                                isMostUsedOnly = !inDrawer,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                        is RecentSearchItem.Contact -> {
                            launcherState.cachedContacts[recentItem.lookupKey]?.let { contact ->
                                val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                                ui.contactMenuTarget = ContactMenuTarget(
                                    contact = contact,
                                    isInDrawer = inDrawer,
                                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats),
                                    anchorRect = anchorRect,
                                    recentSearchItemId = recentItem.id
                                )
                            }
                        }
                    }
                },
                onClearRecentSearches = {
                    stateHolder.clearRecentSearchItems()
                    callbacks.onShowToast("Recent searches cleared")
                },
                onStartDrag = { payload, startPos ->
                    if (!isEditLocked) {
                        ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = resolveDragThresholdPx(payload))
                    }
                    ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
                },
                onDragDelta = { delta ->
                    ui.activeDrag = ui.activeDrag?.let { current ->
                        val nextPos = current.currentPosition + delta
                        val nextDist = current.totalDistancePx + delta.getDistance()
                        val isPromotableDrawerItem =
                            current.payload is DragPayload.DrawerApp ||
                                current.payload is DragPayload.DrawerShortcut ||
                                current.payload is DragPayload.DrawerContact
                        val shouldPromote = current.promotedToHome ||
                            (isPromotableDrawerItem && nextDist >= current.dragThresholdPx && nextPos.y < getDrawerHomeDropY())
                        val next = current.copy(
                            currentPosition = nextPos,
                            totalDistancePx = nextDist,
                            promotedToHome = shouldPromote
                        )
                        if (next.hasEnteredDragMode) {
                            ui.dismissImmediateOverlays()
                        }
                        next
                    }
                },
                onEndDrag = onEndDragAction,
                onCancelDrag = {
                    val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                    ui.activeDrag = null
                    if (wasDragging) {
                        ui.dismissImmediateOverlays()
                        stateHolder.pruneEmptyPagesIfEnabled()
                    }
                }
            )
        }

        if (!launcherState.settings.transparentStatusBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(Color.Black)
            )
        }

        if (!launcherState.settings.transparentNavigationBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsBottomHeight(WindowInsets.navigationBars)
                    .background(Color.Black)
            )
        }

        ui.activeWidgetAzPadOverlay?.let { padState ->
            if (!ui.isDrawerOpen) {
                DrawerAzPadOverlay(
                    rows = padState.rows,
                    hoveredLabel = padState.hoveredLabel,
                    activeAzLetter = padState.activeAzLetter,
                    anchorButtonRect = padState.anchorButtonRect,
                    boundsHolder = padState.boundsHolder,
                    dimBackground = launcherState.settings.drawerAzPadDimBackground,
                    widthPercent = launcherState.settings.drawerAzPadWidthPercent,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (dragEdgeDirection != 0) {
            val canHopExisting = (dragEdgeDirection < 0 && currentPageIndex > 0) ||
                (dragEdgeDirection > 0 && currentPageIndex < launcherState.pages.lastIndex)
            val currentPageHasItems = launcherState.pages.getOrNull(currentPageIndex)?.items?.isNotEmpty() == true
            val canCreateNew = !canHopExisting && launcherState.pages.size < 8 && currentPageHasItems
            if (canHopExisting || canCreateNew) {
                val edgeShape = if (dragEdgeDirection < 0) {
                    RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
                } else {
                    RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
                }
                Box(
                    modifier = Modifier
                        .align(if (dragEdgeDirection < 0) Alignment.CenterStart else Alignment.CenterEnd)
                        .width(34.dp)
                        .height(112.dp)
                        .clip(edgeShape)
                        .background(palette.primary.copy(alpha = 0.90f))
                        .border(1.5.dp, palette.onPrimary.copy(alpha = 0.8f), edgeShape)
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            canCreateNew -> "+"
                            dragEdgeDirection < 0 -> "‹P$currentPageIndex"
                            else -> "P${currentPageIndex + 2}›"
                        },
                        color = palette.onPrimary,
                        fontSize = if (canCreateNew) 22.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        LauncherDragChromeOverlay(
            ui = ui,
            launcherState = launcherState,
            currentPageIndex = currentPageIndex,
            hoverTarget = hoverTarget,
            appsByKey = appsByKey,
            notifiedAppKeys = notifiedAppKeys,
            resumeTick = resumeTick
        )

        LauncherInWindowOverlays(
            ui = ui,
            stateHolder = stateHolder,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            resolveDragThresholdPx = resolveDragThresholdPx,
            currentPageIndex = currentPageIndex,
            getTopZoneHeightPx = getDrawerHomeDropY,
            notifiedAppKeys = notifiedAppKeys,
            hasNotificationAccess = hasNotificationAccess,
            hasLockAccessibility = hasLockAccessibility,
            resumeTick = resumeTick,
            callbacks = callbacks,
            onLaunchOrPreviewApp = launchOrPreviewApp,
            onEndDrag = onEndDragAction
        )
    }
    }

    LauncherDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        pagerState = pagerState,
        scope = scope,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        currentPageIndex = currentPageIndex,
        pendingSystemPinRequest = pendingSystemPinRequest,
        pendingLegacyPinRequest = pendingLegacyPinRequest,
        hasNotificationAccess = hasNotificationAccess,
        hasLockAccessibility = hasLockAccessibility,
        hasLocationPermission = hasLocationPermission,
        hasContactsPermission = hasContactsPermission,
        allActiveNotifications = activeNotifications,
        visibleNotifications = visibleNotifications,
        callbacks = callbacks
    )
}

@Composable
private fun LauncherDataEffects(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    launcherState: LauncherState,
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
    val palette = LocalLauncherPalette.current

    LaunchedEffect(launcherState.notificationRules) {
        NotificationHub.updateRules(launcherState.notificationRules)
    }

    val hasNotificationCardOnHome = remember(launcherState.pages) {
        launcherState.pages.any { page -> page.items.any { it is HomeItem.NotificationCard } }
    }
    val anyNotificationCardShowsWeatherCalendar = remember(
        launcherState.pages,
        launcherState.settings.showWeatherCalendarCard
    ) {
        launcherState.pages.any { page ->
            page.items.any {
                it is HomeItem.NotificationCard &&
                    (it.showWeatherCalendarOverride ?: launcherState.settings.showWeatherCalendarCard)
            }
        }
    }

    val weatherRefreshIntervalMs = WeatherRepository.refreshIntervalMillis(
        launcherState.settings.weatherUpdateIntervalMinutes
    )

    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val isScreenInteractive: () -> Boolean = {
        powerManager?.isInteractive != false
    }
    val sunEventBufferMs = 60_000L

    // Schedule automatic weather refresh on the configured interval (measured from last fetch,
    // including manual refreshes) and 1 minute after sunrise/sunset to flip day/night icons.
    // Strictly pauses when the activity is stopped or the screen is off.
    LaunchedEffect(
        isActivityStarted,
        hasNotificationCardOnHome,
        anyNotificationCardShowsWeatherCalendar,
        launcherState.settings.showWeatherInNotificationCard,
        launcherState.settings.weatherApiKey,
        weatherRefreshIntervalMs,
        ui.weatherState
    ) {
        if (
            !isActivityStarted ||
            !isScreenInteractive() ||
            !hasNotificationCardOnHome ||
            !anyNotificationCardShowsWeatherCalendar ||
            !launcherState.settings.showWeatherInNotificationCard
        ) {
            return@LaunchedEffect
        }
        if (launcherState.settings.weatherApiKey.isBlank()) return@LaunchedEffect
        val loaded = (ui.weatherState as? WeatherUiState.Loaded)?.snapshot ?: return@LaunchedEffect
        val nowMs = System.currentTimeMillis()
        val elapsed = (nowMs - loaded.fetchedAtMillis).coerceAtLeast(0L)
        var remaining = (weatherRefreshIntervalMs - elapsed).coerceAtLeast(1_000L)

        // Also wake 1 minute after today's sunrise or sunset if it arrives sooner than the interval
        listOfNotNull(loaded.sunriseEpochMillis, loaded.sunsetEpochMillis).forEach { sunMs ->
            val triggerAt = sunMs + sunEventBufferMs
            if (loaded.fetchedAtMillis < triggerAt) {
                val untilSun = (triggerAt - nowMs).coerceAtLeast(1_000L)
                if (untilSun < remaining) remaining = untilSun
            }
        }

        delay(remaining)
        if (isActivityStarted && isScreenInteractive()) {
            ui.weatherScheduleTick++
        }
    }

    val includeSunTimes = launcherState.settings.weatherShowSunrise || launcherState.settings.weatherShowSunset

    LaunchedEffect(
        isActivityStarted,
        hasNotificationCardOnHome,
        anyNotificationCardShowsWeatherCalendar,
        launcherState.settings.showWeatherInNotificationCard,
        launcherState.settings.weatherApiKey,
        launcherState.settings.weatherUseFahrenheit,
        launcherState.settings.weatherManualLocation,
        includeSunTimes,
        weatherRefreshIntervalMs,
        hasLocationPermission,
        ui.weatherRefreshTick,
        ui.weatherScheduleTick,
        resumeTick
    ) {
        val settings = launcherState.settings
        if (!isActivityStarted || !isScreenInteractive() || !hasNotificationCardOnHome || !anyNotificationCardShowsWeatherCalendar || !settings.showWeatherInNotificationCard) {
            return@LaunchedEffect
        }

        val configKey = "${settings.weatherApiKey}|${settings.weatherUseFahrenheit}|${settings.weatherManualLocation}|$hasLocationPermission|$includeSunTimes"
        val prevSnapshot = when (val cur = ui.weatherState) {
            is WeatherUiState.Loaded -> cur.snapshot
            is WeatherUiState.Error -> cur.previous
            is WeatherUiState.Loading -> cur.previous
            else -> null
        }

        val nowMs = System.currentTimeMillis()
        val isManualRefresh = ui.weatherRefreshTick != ui.lastHandledWeatherRefreshTick
        val isConfigChanged = configKey != ui.lastWeatherFetchKey
        val crossedSunBoundary = prevSnapshot != null && listOfNotNull(
            prevSnapshot.sunriseEpochMillis,
            prevSnapshot.sunsetEpochMillis
        ).any { sunMs ->
            val triggerAt = sunMs + sunEventBufferMs
            prevSnapshot.fetchedAtMillis < triggerAt && nowMs >= triggerAt
        }
        val isStale = prevSnapshot == null ||
            (nowMs - prevSnapshot.fetchedAtMillis) >= weatherRefreshIntervalMs ||
            crossedSunBoundary

        if (
            !isManualRefresh &&
            !isConfigChanged &&
            !isStale &&
            ui.weatherState is WeatherUiState.Loaded
        ) {
            return@LaunchedEffect
        }

        ui.lastHandledWeatherRefreshTick = ui.weatherRefreshTick

        if (settings.weatherApiKey.isBlank()) {
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.MissingApiKey
            return@LaunchedEffect
        }

        if (settings.weatherManualLocation.isBlank() && !hasLocationPermission) {
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.NeedsLocation
            return@LaunchedEffect
        }

        ui.lastWeatherFetchKey = configKey
        ui.weatherState = WeatherUiState.Loading(previous = if (isConfigChanged) null else prevSnapshot)
        ui.weatherState = WeatherRepository.fetchCurrentWeather(
            context = context,
            apiKey = settings.weatherApiKey,
            useFahrenheit = settings.weatherUseFahrenheit,
            manualLocation = settings.weatherManualLocation,
            previous = if (isConfigChanged) null else prevSnapshot,
            forceFreshLocation = isManualRefresh,
            includeSunTimes = includeSunTimes
        )
    }

    LaunchedEffect(
        hasNotificationCardOnHome,
        anyNotificationCardShowsWeatherCalendar,
        launcherState.settings.showCalendarInNotificationCard,
        launcherState.settings.calendarEventCount,
        hasCalendarPermission,
        resumeTick,
        permissionTick
    ) {
        if (!hasNotificationCardOnHome || !anyNotificationCardShowsWeatherCalendar || !launcherState.settings.showCalendarInNotificationCard || !hasCalendarPermission) {
            ui.upcomingCalendarEvents = emptyList()
            return@LaunchedEffect
        }
        ui.upcomingCalendarEvents = CalendarRepository.loadUpcomingEvents(
            context = context,
            limit = launcherState.settings.calendarEventCount
        )
    }

    val lightStatusBarIcons = when {
        !launcherState.settings.transparentStatusBar -> false
        ui.isDrawerOpen && launcherState.settings.drawerHeightPercent >= 100 -> !palette.isDark
        else -> palette.homeUsesDarkText
    }
    val lightNavBarIcons = when {
        !launcherState.settings.transparentNavigationBar -> false
        ui.isDrawerOpen -> !palette.isDark
        else -> palette.homeUsesDarkText
    }
    LaunchedEffect(lightStatusBarIcons, lightNavBarIcons) {
        callbacks.onUpdateSystemBarAppearance(lightStatusBarIcons, lightNavBarIcons)
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                ui.refreshTrigger++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    LaunchedEffect(
        ui.refreshTrigger,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons,
        launcherState.settings.normalizeIconSizes
    ) {
        val loadedApps = AppRepository.loadLaunchableApps(
            context = context,
            iconShape = launcherState.settings.iconShape,
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
            normalizeIconSizes = launcherState.settings.normalizeIconSizes
        )
        ui.allApps = loadedApps
        stateHolder.reconcileInstalledApps(loadedApps)
    }

    LaunchedEffect(
        ui.refreshTrigger,
        launcherState.pinnedShortcuts,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons,
        launcherState.settings.normalizeIconSizes
    ) {
        ui.shortcutIcons = AppRepository.loadPinnedShortcutIcons(
            context = context,
            shortcuts = launcherState.pinnedShortcuts,
            iconShape = launcherState.settings.iconShape,
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
            normalizeIconSizes = launcherState.settings.normalizeIconSizes
        )
    }

    LaunchedEffect(
        launcherState.cachedContacts,
        hasContactsPermission,
        launcherState.settings.iconShape,
        resumeTick
    ) {
        ui.cachedContactPhotos = ContactsRepository.loadContactPhotos(
            context = context,
            contacts = launcherState.cachedContacts,
            iconShape = launcherState.settings.iconShape
        )
    }

    LaunchedEffect(
        ui.isDrawerOpen,
        ui.drawerSearchQuery,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons,
        launcherState.settings.normalizeIconSizes,
        ui.refreshTrigger,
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
            iconShape = launcherState.settings.iconShape,
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
            normalizeIconSizes = launcherState.settings.normalizeIconSizes
        )
    }

    LaunchedEffect(
        ui.isDrawerOpen,
        ui.drawerSearchQuery,
        hasContactsPermission,
        launcherState.settings.iconShape,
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
            iconShape = launcherState.settings.iconShape
        )
    }

    LaunchedEffect(ui.appMenuTarget) {
        val target = ui.appMenuTarget
        if (target == null) {
            ui.appMenuShortcuts = emptyList()
            ui.appMenuCreateShortcuts = emptyList()
            ui.appMenuWidgets = emptyList()
        } else {
            ui.hasShortcutPermission = AppRepository.hasShortcutPermission(context)
            val (shortcuts, createShortcuts, widgets) = withContext(Dispatchers.IO) {
                val sc = AppRepository.loadAppShortcuts(
                    context = context,
                    app = target.app,
                    iconShape = launcherState.settings.iconShape,
                    reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                    normalizeIconSizes = launcherState.settings.normalizeIconSizes
                )
                val createSc = loadCreateShortcutsForPackage(
                    context = context,
                    packageName = target.app.packageName,
                    iconShape = launcherState.settings.iconShape,
                    reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                    normalizeIconSizes = launcherState.settings.normalizeIconSizes
                )
                val w = loadWidgetsForPackage(context, appWidgetManager, target.app.packageName)
                Triple(sc, createSc, w)
            }
            if (ui.appMenuTarget?.app?.key == target.app.key) {
                ui.appMenuShortcuts = shortcuts
                ui.appMenuCreateShortcuts = createShortcuts
                ui.appMenuWidgets = widgets
            }
        }
    }

    LaunchedEffect(ui.widgetPickerDestination) {
        if (ui.widgetPickerDestination != null) {
            ui.isLoadingWidgets = true
            ui.availableWidgets = WidgetRepository.loadAvailableWidgets(context, appWidgetManager)
            ui.isLoadingWidgets = false
        }
    }

    LaunchedEffect(ui.shortcutPickerDestination) {
        if (ui.shortcutPickerDestination != null) {
            ui.isLoadingShortcuts = true
            ui.shortcutPickerHasHostPerm = AppRepository.hasShortcutPermission(context)
            ui.availableAppShortcuts = AppRepository.loadAllAvailableAppShortcuts(
                context = context,
                iconShape = launcherState.settings.iconShape,
                reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                normalizeIconSizes = launcherState.settings.normalizeIconSizes
            )
            ui.availableCreateShortcuts = AppRepository.loadCreateShortcutActivities(
                context = context,
                iconShape = launcherState.settings.iconShape,
                reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                normalizeIconSizes = launcherState.settings.normalizeIconSizes
            )
            ui.isLoadingShortcuts = false
        }
    }

    LaunchedEffect(
        ui.contactPickerDestination,
        hasContactsPermission,
        permissionTick,
        resumeTick,
        launcherState.settings.iconShape
    ) {
        if (ui.contactPickerDestination != null && hasContactsPermission) {
            ui.isLoadingContacts = true
            ui.availableContacts = ContactsRepository.loadAllContacts(
                context = context,
                iconShape = launcherState.settings.iconShape
            )
            ui.isLoadingContacts = false
        } else if (ui.contactPickerDestination == null) {
            ui.availableContacts = emptyList()
        }
    }
}

private fun loadWidgetsForPackage(
    context: Context,
    appWidgetManager: AppWidgetManager,
    packageName: String
): List<WidgetProviderItem> {
    if (packageName.isBlank()) return emptyList()
    val pm = context.packageManager
    val density = context.resources.displayMetrics.density
    val providers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching { appWidgetManager.getInstalledProvidersForPackage(packageName, null) }
            .getOrElse { appWidgetManager.installedProviders.filter { it.provider.packageName == packageName } }
    } else {
        appWidgetManager.installedProviders.filter { it.provider.packageName == packageName }
    }
    if (providers.isEmpty()) return emptyList()
    val appName = runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    return providers.map { info ->
        val label = runCatching { info.loadLabel(pm).trim() }.getOrDefault("").ifEmpty { appName }
        val minWidthDp = (info.minWidth / density).coerceAtLeast(60f)
        val minHeightDp = (info.minHeight / density).coerceAtLeast(60f)
        val defaultHeightDp = (minHeightDp.toInt() + 24).coerceIn(110, 320)
        val colSpan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
            info.targetCellWidth.coerceIn(1, HomeGridConfig.MAX_COLUMNS)
        } else {
            ceil(minWidthDp / 85.0).toInt().coerceIn(2, HomeGridConfig.DEFAULT_COLUMNS)
        }
        val rowSpan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
            info.targetCellHeight.coerceIn(1, HomeGridConfig.MAX_ROWS)
        } else {
            ceil(minHeightDp / 95.0).toInt().coerceIn(1, 4)
        }
        val preview = runCatching {
            val d = info.loadPreviewImage(context, DisplayMetrics.DENSITY_MEDIUM)
                ?: info.loadIcon(context, DisplayMetrics.DENSITY_MEDIUM)
            d?.toImageBitmap(128)
        }.getOrNull()
        WidgetProviderItem(
            providerInfo = info,
            label = label,
            appName = appName,
            defaultHeightDp = defaultHeightDp,
            defaultColSpan = colSpan,
            defaultRowSpan = rowSpan,
            preview = preview
        )
    }.sortedBy { it.label.lowercase() }
}

private fun loadCreateShortcutsForPackage(
    context: Context,
    packageName: String,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    reshapeLegacyIcons: Boolean = false,
    normalizeIconSizes: Boolean = true
): List<CreateShortcutActivityItem> {
    if (packageName.isBlank()) return emptyList()
    val pm = context.packageManager
    val queryIntent = Intent(Intent.ACTION_CREATE_SHORTCUT).setPackage(packageName)
    val resolved = runCatching { pm.queryIntentActivities(queryIntent, 0) }.getOrDefault(emptyList())
    if (resolved.isEmpty()) return emptyList()
    val appName = runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)
    return resolved.mapNotNull { ri ->
        val actInfo = ri.activityInfo ?: return@mapNotNull null
        if (!actInfo.exported) return@mapNotNull null
        val label = runCatching { ri.loadLabel(pm).toString().trim() }.getOrDefault("").ifEmpty { appName }
        val icon = runCatching {
            ri.loadIcon(pm).toShapedIconBitmap(
                sizePx = 96,
                iconShape = iconShape,
                reshapeLegacy = reshapeLegacyIcons,
                normalizeSize = normalizeIconSizes
            )
        }.getOrNull()
        CreateShortcutActivityItem(
            label = label,
            appName = appName,
            packageName = actInfo.packageName,
            activityName = actInfo.name,
            icon = icon
        )
    }.sortedBy { it.label.lowercase() }
}
