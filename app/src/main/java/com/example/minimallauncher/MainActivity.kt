package com.example.minimallauncher

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.minimallauncher.data.AppRepository
import com.example.minimallauncher.data.LauncherStateHolder
import com.example.minimallauncher.data.LauncherStorage
import com.example.minimallauncher.model.ActiveDrag
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.FolderLocation
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.WidgetProviderItem
import com.example.minimallauncher.ui.components.AppOptionsDialog
import com.example.minimallauncher.ui.components.CreateOrEditFolderAppsDialog
import com.example.minimallauncher.ui.components.DragFloatingPreview
import com.example.minimallauncher.ui.components.FolderOpenDialog
import com.example.minimallauncher.ui.components.FolderOptionsDialog
import com.example.minimallauncher.ui.components.RenameFolderDialog
import com.example.minimallauncher.ui.components.WidgetPickerDialog
import com.example.minimallauncher.ui.screens.AppDrawerOverlay
import com.example.minimallauncher.ui.screens.HomeScreen
import com.example.minimallauncher.ui.theme.MinimalLauncherTheme
import com.example.minimallauncher.widget.LauncherAppWidgetHost
import com.example.minimallauncher.widget.WidgetRepository
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: LauncherAppWidgetHost
    private lateinit var stateHolder: LauncherStateHolder

    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetHeightDp: Int = 180
    private var pendingProviderInfo: AppWidgetProviderInfo? = null

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = pendingWidgetId
        val provider = pendingProviderInfo
        val heightDp = pendingWidgetHeightDp
        if (result.resultCode == RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && provider != null) {
            configureOrCompleteWidget(widgetId, provider, heightDp)
        } else {
            cleanupPendingWidget()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = LauncherAppWidgetHost(this, LauncherAppWidgetHost.HOST_ID)
        stateHolder = LauncherStateHolder(
            storage = LauncherStorage(this),
            onDeleteWidgetId = { widgetId ->
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            }
        )

        setContent {
            MinimalLauncherTheme {
                LauncherRoot(
                    stateHolder = stateHolder,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    onRequestAddWidget = ::startWidgetBindFlow,
                    onLaunchApp = ::launchApp,
                    onOpenAppInfo = ::openAppInfo,
                    onUninstallApp = ::uninstallApp,
                    onShowToast = ::showToast
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onStop() {
        super.onStop()
        runCatching { appWidgetHost.stopListening() }
    }

    @Deprecated("Required for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val widgetId = pendingWidgetId
            val heightDp = pendingWidgetHeightDp
            clearPendingReferences()
            if (resultCode == RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                stateHolder.addWidgetToHome(widgetId, heightDp)
                showToast("Widget added to Home")
            } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            }
        }
    }

    private fun startWidgetBindFlow(item: WidgetProviderItem) {
        val widgetId = appWidgetHost.allocateAppWidgetId()
        pendingWidgetId = widgetId
        pendingProviderInfo = item.providerInfo
        pendingWidgetHeightDp = item.defaultHeightDp

        val allowed = appWidgetManager.bindAppWidgetIdIfAllowed(
            widgetId,
            item.providerInfo.provider
        )
        if (allowed) {
            configureOrCompleteWidget(widgetId, item.providerInfo, item.defaultHeightDp)
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, item.providerInfo.provider)
            }
            runCatching {
                bindWidgetLauncher.launch(intent)
            }.onFailure {
                cleanupPendingWidget()
                showToast("Unable to bind widget")
            }
        }
    }

    private fun configureOrCompleteWidget(
        widgetId: Int,
        providerInfo: AppWidgetProviderInfo,
        heightDp: Int
    ) {
        val isConfigOptional = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (providerInfo.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
        } else {
            false
        }

        if (providerInfo.configure != null && !isConfigOptional) {
            runCatching {
                appWidgetHost.startAppWidgetConfigureActivityForResult(
                    this,
                    widgetId,
                    0,
                    REQUEST_CONFIGURE_WIDGET,
                    null
                )
            }.onFailure {
                clearPendingReferences()
                stateHolder.addWidgetToHome(widgetId, heightDp)
                showToast("Widget added to Home")
            }
        } else {
            clearPendingReferences()
            stateHolder.addWidgetToHome(widgetId, heightDp)
            showToast("Widget added to Home")
        }
    }

    private fun cleanupPendingWidget() {
        val widgetId = pendingWidgetId
        clearPendingReferences()
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
        }
    }

    private fun clearPendingReferences() {
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingProviderInfo = null
    }

    private fun launchApp(app: AppInfo) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        runCatching { startActivity(intent) }
    }

    private fun openAppInfo(app: AppInfo) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", app.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun uninstallApp(app: AppInfo) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:${app.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val REQUEST_CONFIGURE_WIDGET = 4001
    }
}

private data class FolderContextTarget(
    val folderId: String,
    val location: FolderLocation
)

private data class AppOptionsTarget(
    val app: AppInfo,
    val homeItemId: String?
)

@Composable
private fun LauncherRoot(
    stateHolder: LauncherStateHolder,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onRequestAddWidget: (WidgetProviderItem) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onOpenAppInfo: (AppInfo) -> Unit,
    onUninstallApp: (AppInfo) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val launcherState = stateHolder.state

    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var isDrawerOpen by remember { mutableStateOf(false) }
    var drawerSearchQuery by remember { mutableStateOf("") }
    var isHomeEditMode by remember { mutableStateOf(false) }

    // Drag-from-drawer-to-home state
    var activeDrag by remember { mutableStateOf<ActiveDrag?>(null) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    // Dialog states
    var openFolderTarget by remember { mutableStateOf<FolderContextTarget?>(null) }
    var folderOptionsTarget by remember { mutableStateOf<FolderContextTarget?>(null) }
    var renameFolderId by remember { mutableStateOf<String?>(null) }
    var manageAppsFolderId by remember { mutableStateOf<String?>(null) }
    var creatingFolderLocation by remember { mutableStateOf<FolderLocation?>(null) }
    var appOptionsTarget by remember { mutableStateOf<AppOptionsTarget?>(null) }

    // Widget picker state
    var isWidgetPickerOpen by remember { mutableStateOf(false) }
    var availableWidgets by remember { mutableStateOf<List<WidgetProviderItem>>(emptyList()) }
    var isLoadingWidgets by remember { mutableStateOf(false) }

    val appsByKey = remember(allApps) { allApps.associateBy { it.key } }

    // Reload apps whenever packages are installed, removed, or changed
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshTrigger++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(refreshTrigger) {
        allApps = AppRepository.loadLaunchableApps(context)
    }

    LaunchedEffect(isWidgetPickerOpen) {
        if (isWidgetPickerOpen) {
            isLoadingWidgets = true
            availableWidgets = WidgetRepository.loadAvailableWidgets(context, appWidgetManager)
            isLoadingWidgets = false
        }
    }

    // Back press closes drawer, exits edit mode, or stays cleanly on Home
    BackHandler(enabled = true) {
        when {
            activeDrag != null -> activeDrag = null
            drawerSearchQuery.isNotEmpty() -> drawerSearchQuery = ""
            isDrawerOpen -> isDrawerOpen = false
            isHomeEditMode -> isHomeEditMode = false
        }
    }

    val isDraggingToHome = activeDrag?.hasEnteredDropMode == true
    val isOverCancelZone = activeDrag?.let { drag ->
        drag.hasEnteredDropMode && rootSize.height > 0 && drag.currentPosition.y > rootSize.height * 0.84f
    } ?: false

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootSize = it }
    ) {
        HomeScreen(
            state = launcherState,
            appsByKey = appsByKey,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            isEditMode = isHomeEditMode,
            isDropTargetActive = isDraggingToHome && !isOverCancelZone,
            onToggleEditMode = { isHomeEditMode = !isHomeEditMode },
            onAddWidgetClick = { isWidgetPickerOpen = true },
            onAddHomeFolderClick = { creatingFolderLocation = FolderLocation.HOME },
            onOpenDrawer = {
                isHomeEditMode = false
                isDrawerOpen = true
            },
            onLaunchApp = onLaunchApp,
            onAppLongClick = { homeShortcut, app ->
                appOptionsTarget = AppOptionsTarget(app = app, homeItemId = homeShortcut.id)
            },
            onFolderClick = { folder ->
                openFolderTarget = FolderContextTarget(folder.id, FolderLocation.HOME)
            },
            onFolderLongClick = { folder ->
                folderOptionsTarget = FolderContextTarget(folder.id, FolderLocation.HOME)
            },
            onRemoveHomeItem = { itemId -> stateHolder.removeHomeItem(itemId) },
            onMoveWidget = { itemId, delta -> stateHolder.moveWidget(itemId, delta) },
            onResizeWidget = { itemId, deltaDp -> stateHolder.resizeWidget(itemId, deltaDp) }
        )

        if (isDrawerOpen) {
            AppDrawerOverlay(
                state = launcherState,
                allApps = allApps,
                appsByKey = appsByKey,
                searchQuery = drawerSearchQuery,
                isDraggingToHome = isDraggingToHome,
                onSearchQueryChange = { drawerSearchQuery = it },
                onClose = {
                    drawerSearchQuery = ""
                    isDrawerOpen = false
                },
                onCreateDrawerFolder = { creatingFolderLocation = FolderLocation.DRAWER },
                onLaunchApp = { app ->
                    isDrawerOpen = false
                    drawerSearchQuery = ""
                    onLaunchApp(app)
                },
                onFolderClick = { folder ->
                    openFolderTarget = FolderContextTarget(folder.id, FolderLocation.DRAWER)
                },
                onStartDrag = { payload, startPos ->
                    activeDrag = ActiveDrag(payload = payload, currentPosition = startPos)
                },
                onDragDelta = { delta ->
                    activeDrag = activeDrag?.let { current ->
                        current.copy(
                            currentPosition = current.currentPosition + delta,
                            totalDistancePx = current.totalDistancePx + delta.getDistance()
                        )
                    }
                },
                onEndDrag = { wasShortLongPress ->
                    val drag = activeDrag
                    activeDrag = null
                    if (drag == null) return@AppDrawerOverlay

                    if (wasShortLongPress) {
                        // Long press without drag -> open options dialog
                        when (val payload = drag.payload) {
                            is DragPayload.DrawerFolder -> {
                                folderOptionsTarget = FolderContextTarget(
                                    folderId = payload.folderId,
                                    location = FolderLocation.DRAWER
                                )
                            }
                            is DragPayload.DrawerApp -> {
                                appsByKey[payload.appKey]?.let { app ->
                                    appOptionsTarget = AppOptionsTarget(app = app, homeItemId = null)
                                }
                            }
                        }
                    } else if (!(rootSize.height > 0 && drag.currentPosition.y > rootSize.height * 0.84f)) {
                        // Dropped onto Home Screen!
                        when (val payload = drag.payload) {
                            is DragPayload.DrawerFolder -> {
                                val folder = launcherState.folders[payload.folderId]
                                val linked = stateHolder.linkFolderToHome(payload.folderId)
                                isDrawerOpen = false
                                drawerSearchQuery = ""
                                if (linked && folder != null) {
                                    onShowToast("Linked '${folder.name}' to Home Screen")
                                } else if (folder != null) {
                                    onShowToast("'${folder.name}' is already linked on Home")
                                }
                            }
                            is DragPayload.DrawerApp -> {
                                val app = appsByKey[payload.appKey]
                                val added = stateHolder.addAppToHome(payload.appKey)
                                isDrawerOpen = false
                                drawerSearchQuery = ""
                                if (added && app != null) {
                                    onShowToast("Pinned '${app.label}' to Home Screen")
                                } else if (app != null) {
                                    onShowToast("'${app.label}' is already on Home")
                                }
                            }
                        }
                    }
                },
                onCancelDrag = { activeDrag = null }
            )
        }

        // Cancel drop zone + floating drag preview while dragging from Drawer to Home
        activeDrag?.let { drag ->
            if (drag.hasEnteredDropMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isOverCancelZone) Color(0xDDDC2626) else Color(0xBB1F2937))
                        .border(
                            width = 1.5.dp,
                            color = if (isOverCancelZone) Color.White else Color(0x66FFFFFF),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = if (isOverCancelZone) "Release to cancel" else "Drag here to cancel",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }

                DragFloatingPreview(
                    payload = drag.payload,
                    folders = launcherState.folders,
                    appsByKey = appsByKey,
                    modifier = Modifier.offset {
                        IntOffset(
                            x = (drag.currentPosition.x - 180f).roundToInt().coerceAtLeast(16),
                            y = (drag.currentPosition.y - 120f).roundToInt().coerceAtLeast(16)
                        )
                    }
                )
            }
        }
    }

    // Open folder popup
    openFolderTarget?.let { target ->
        val folder = launcherState.folders[target.folderId]
        if (folder == null) {
            openFolderTarget = null
        } else {
            val isLinked = launcherState.isFolderLinked(folder.id)
            FolderOpenDialog(
                folder = folder,
                isLinked = isLinked,
                location = target.location,
                appsByKey = appsByKey,
                onDismiss = { openFolderTarget = null },
                onLaunchApp = { app ->
                    isDrawerOpen = false
                    onLaunchApp(app)
                },
                onRenameClick = { renameFolderId = folder.id },
                onManageAppsClick = { manageAppsFolderId = folder.id },
                onLinkToggle = {
                    if (target.location == FolderLocation.DRAWER) {
                        if (stateHolder.linkFolderToHome(folder.id)) {
                            onShowToast("Linked '${folder.name}' to Home Screen")
                        }
                    } else {
                        if (stateHolder.linkFolderToDrawer(folder.id)) {
                            onShowToast("Linked '${folder.name}' to App Drawer")
                        }
                    }
                },
                onDeleteOrUnlinkClick = {
                    openFolderTarget = null
                    if (isLinked) {
                        if (target.location == FolderLocation.HOME) {
                            stateHolder.unlinkFolderFromHome(folder.id)
                            onShowToast("Unlinked '${folder.name}' from Home")
                        } else {
                            stateHolder.unlinkFolderFromDrawer(folder.id)
                            onShowToast("Unlinked '${folder.name}' from Drawer")
                        }
                    } else {
                        stateHolder.deleteFolderEverywhere(folder.id)
                    }
                }
            )
        }
    }

    // Folder context options menu
    folderOptionsTarget?.let { target ->
        val folder = launcherState.folders[target.folderId]
        if (folder == null) {
            folderOptionsTarget = null
        } else {
            FolderOptionsDialog(
                folder = folder,
                location = target.location,
                isLinked = launcherState.isFolderLinked(folder.id),
                onDismiss = { folderOptionsTarget = null },
                onOpen = { openFolderTarget = target },
                onRename = { renameFolderId = folder.id },
                onManageApps = { manageAppsFolderId = folder.id },
                onLinkToOther = {
                    if (target.location == FolderLocation.DRAWER) {
                        if (stateHolder.linkFolderToHome(folder.id)) {
                            onShowToast("Linked '${folder.name}' to Home Screen")
                        }
                    } else {
                        if (stateHolder.linkFolderToDrawer(folder.id)) {
                            onShowToast("Linked '${folder.name}' to App Drawer")
                        }
                    }
                },
                onUnlinkCurrent = {
                    if (target.location == FolderLocation.HOME) {
                        stateHolder.unlinkFolderFromHome(folder.id)
                        onShowToast("Unlinked from Home")
                    } else {
                        stateHolder.unlinkFolderFromDrawer(folder.id)
                        onShowToast("Unlinked from Drawer")
                    }
                },
                onDeleteEverywhere = {
                    stateHolder.deleteFolderEverywhere(folder.id)
                    onShowToast("Deleted '${folder.name}'")
                }
            )
        }
    }

    // Create new folder (Home or Drawer)
    creatingFolderLocation?.let { location ->
        CreateOrEditFolderAppsDialog(
            title = if (location == FolderLocation.DRAWER) "New Drawer Folder" else "New Home Folder",
            initialName = "",
            allApps = allApps,
            initialSelectedKeys = emptySet(),
            confirmLabel = "Create",
            onDismiss = { creatingFolderLocation = null },
            onConfirm = { name, selectedKeys ->
                if (location == FolderLocation.DRAWER) {
                    stateHolder.createDrawerFolder(name, selectedKeys)
                } else {
                    stateHolder.createHomeFolder(name, selectedKeys)
                }
                creatingFolderLocation = null
            }
        )
    }

    // Manage apps inside an existing folder (syncs both Home & Drawer if linked)
    manageAppsFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            manageAppsFolderId = null
        } else {
            CreateOrEditFolderAppsDialog(
                title = "Apps in ${folder.name}",
                initialName = null,
                allApps = allApps,
                initialSelectedKeys = folder.appKeys.toSet(),
                confirmLabel = "Save",
                onDismiss = { manageAppsFolderId = null },
                onConfirm = { _, selectedKeys ->
                    stateHolder.updateFolderApps(folderId, selectedKeys)
                    manageAppsFolderId = null
                }
            )
        }
    }

    // Rename folder (syncs both Home & Drawer if linked)
    renameFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            renameFolderId = null
        } else {
            RenameFolderDialog(
                currentName = folder.name,
                onDismiss = { renameFolderId = null },
                onConfirm = { newName ->
                    stateHolder.renameFolder(folderId, newName)
                    renameFolderId = null
                }
            )
        }
    }

    // App options dialog
    appOptionsTarget?.let { target ->
        AppOptionsDialog(
            app = target.app,
            isOnHomeContext = target.homeItemId != null,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            onDismiss = { appOptionsTarget = null },
            onPinOrRemoveHome = {
                if (target.homeItemId != null) {
                    stateHolder.removeHomeItem(target.homeItemId)
                } else {
                    val added = stateHolder.addAppToHome(target.app.key)
                    onShowToast(
                        if (added) "Added '${target.app.label}' to Home"
                        else "'${target.app.label}' is already on Home"
                    )
                }
            },
            onAddToFolder = { folderId ->
                stateHolder.addAppToFolder(folderId, target.app.key)
                val folderName = launcherState.folders[folderId]?.name ?: "folder"
                onShowToast("Added to $folderName")
            },
            onAppInfo = { onOpenAppInfo(target.app) },
            onUninstall = { onUninstallApp(target.app) }
        )
    }

    // Widget picker dialog
    if (isWidgetPickerOpen) {
        WidgetPickerDialog(
            widgets = availableWidgets,
            isLoading = isLoadingWidgets,
            onDismiss = { isWidgetPickerOpen = false },
            onSelectWidget = { item ->
                isWidgetPickerOpen = false
                onRequestAddWidget(item)
            }
        )
    }
}
