package com.anu.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.WidgetProviderItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import androidx.compose.ui.graphics.Shape

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppLongPressMenuOverlay(
    app: AppInfo,
    shortcuts: List<AppShortcutItem>,
    createShortcuts: List<CreateShortcutActivityItem> = emptyList(),
    appWidgets: List<WidgetProviderItem> = emptyList(),
    hasShortcutPermission: Boolean,
    isOnHomeContext: Boolean,
    inUserFolderName: String?,
    isPointerStillDown: Boolean,
    anchorRect: Rect? = null,
    touchPosition: Offset? = null,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    folders: List<LauncherFolder>,
    currentPageIndex: Int = 0,
    defaultFolderLocation: FolderLocation = if (isOnHomeContext) FolderLocation.HOME else FolderLocation.DRAWER,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)? = null,
    onDismiss: () -> Unit,
    onLaunchApp: (() -> Unit)? = null,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onPinShortcutToHome: (AppShortcutItem) -> Unit,
    onPinShortcutToDrawer: (AppShortcutItem) -> Unit,
    onPinShortcutToFolder: (AppShortcutItem, String) -> Unit,
    onCreateShortcut: (CreateShortcutActivityItem, PinDestination) -> Unit = { _, _ -> },
    onAddWidgetToHome: (WidgetProviderItem) -> Unit = {},
    onAddWidgetToFolder: (WidgetProviderItem, String) -> Unit = { _, _ -> },
    onPinOrRemoveHome: () -> Unit,
    onRemoveFromCurrentFolder: (() -> Unit)?,
    onAddToFolder: (String) -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    isPinnedInDrawer: Boolean = false,
    onTogglePinInDrawer: (() -> Unit)? = null,
    onReorderPinnedItems: (() -> Unit)? = null,
    isHiddenInDrawer: Boolean = false,
    onToggleHideInDrawer: (() -> Unit)? = null,
    hasCustomLabelOrAliases: Boolean = false,
    onEditLabelAndAliases: (() -> Unit)? = null,
    isLockedApp: Boolean = false,
    onToggleLockApp: (() -> Unit)? = null,
    onRemoveFromRecentSearches: (() -> Unit)? = null,
    isEditLocked: Boolean = false
) {
    var pickingFolder by remember(app.key) { mutableStateOf(false) }
    var pickingFolderForShortcut by remember(app.key) { mutableStateOf<AppShortcutItem?>(null) }
    var pickingFolderForCreateShortcut by remember(app.key) { mutableStateOf<CreateShortcutActivityItem?>(null) }
    var pickingFolderForWidget by remember(app.key) { mutableStateOf<WidgetProviderItem?>(null) }
    var showingWidgets by remember(app.key) { mutableStateOf(false) }

    val palette = LocalLauncherPalette.current
    val popupShape = MaterialTheme.shapes.large
    val itemIconShape = remember(iconShape) { iconComposeShape(iconShape) }
    val scrollState = rememberScrollState()
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        touchPosition = touchPosition,
        maxPopupWidth = 304.dp,
        maxPopupHeightFraction = 0.96f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier.fillMaxWidth(),
            shape = popupShape,
            color = Color.Transparent,
            shadowElevation = if (palette.isTransparentTheme) 0.dp else 16.dp
        ) {
            Column(
                modifier = Modifier
                    .wallpaperBlurBackdrop(shape = popupShape, ignoreParentBlur = true)
                    .frostedGlassSurface(
                        palette = palette,
                        shape = popupShape,
                        surfaceColor = palette.dialogSurface,
                        borderWidth = 1.dp,
                        elevatedSheen = true
                    )
                    .verticalScroll(scrollState, enabled = scrollState.maxValue > 0)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .then(
                            if (onLaunchApp != null) {
                                Modifier.clickable(enabled = !isPointerStillDown) {
                                    onDismiss()
                                    onLaunchApp()
                                }
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIconImage(app = app, size = 40.dp, iconShape = iconShape)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = LocalLauncherPalette.current.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isPointerStillDown -> "Lift to select • Drag to move"
                                !app.isPersonalProfile && app.hasCustomLabel -> "${app.profileType.label} • ${app.originalLabel}"
                                !app.isPersonalProfile -> "${app.profileType.label} • ${app.packageName}"
                                app.hasCustomLabel -> "${app.originalLabel} • ${app.packageName}"
                                else -> app.packageName
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPointerStillDown) LocalLauncherPalette.current.primary else LocalLauncherPalette.current.textHint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (
                    pickingFolder ||
                    pickingFolderForShortcut != null ||
                    pickingFolderForCreateShortcut != null ||
                    pickingFolderForWidget != null
                ) {
                    AppLongPressFolderPickerSection(
                        app = app,
                        targetShortcut = pickingFolderForShortcut,
                        targetCreate = pickingFolderForCreateShortcut,
                        targetWidget = pickingFolderForWidget,
                        folders = folders,
                        defaultFolderLocation = defaultFolderLocation,
                        currentPageIndex = currentPageIndex,
                        onCreateFolder = onCreateFolder,
                        onPinShortcutToFolder = onPinShortcutToFolder,
                        onCreateShortcut = onCreateShortcut,
                        onAddWidgetToFolder = onAddWidgetToFolder,
                        onAddToFolder = onAddToFolder,
                        onBack = {
                            pickingFolder = false
                            pickingFolderForShortcut = null
                            pickingFolderForCreateShortcut = null
                            pickingFolderForWidget = null
                        },
                        onDismiss = onDismiss
                    )
                } else if (showingWidgets && appWidgets.isNotEmpty()) {
                    AppLongPressWidgetsSection(
                        appWidgets = appWidgets,
                        itemIconShape = itemIconShape,
                        folders = folders,
                        onCreateFolder = onCreateFolder,
                        onAddWidgetToHome = onAddWidgetToHome,
                        onPickFolderForWidget = { pickingFolderForWidget = it },
                        onBack = { showingWidgets = false },
                        onDismiss = onDismiss
                    )
                } else {
                    AppLongPressMainActionsSection(
                        shortcuts = shortcuts,
                        createShortcuts = createShortcuts,
                        appWidgets = appWidgets,
                        hasShortcutPermission = hasShortcutPermission,
                        isOnHomeContext = isOnHomeContext,
                        inUserFolderName = inUserFolderName,
                        itemIconShape = itemIconShape,
                        folders = folders,
                        currentPageIndex = currentPageIndex,
                        isPinnedInDrawer = isPinnedInDrawer,
                        isHiddenInDrawer = isHiddenInDrawer,
                        hasCustomLabelOrAliases = hasCustomLabelOrAliases,
                        isLockedApp = isLockedApp,
                        isEditLocked = isEditLocked,
                        onCreateFolder = onCreateFolder,
                        onPinOrRemoveHome = onPinOrRemoveHome,
                        onRemoveFromCurrentFolder = onRemoveFromCurrentFolder,
                        onPickFolderForApp = { pickingFolder = true },
                        onShowWidgets = { showingWidgets = true },
                        onAppInfo = onAppInfo,
                        onUninstall = onUninstall,
                        onTogglePinInDrawer = onTogglePinInDrawer,
                        onReorderPinnedItems = onReorderPinnedItems,
                        onToggleHideInDrawer = onToggleHideInDrawer,
                        onEditLabelAndAliases = onEditLabelAndAliases,
                        onToggleLockApp = onToggleLockApp,
                        onLaunchShortcut = onLaunchShortcut,
                        onPinShortcutToHome = onPinShortcutToHome,
                        onPinShortcutToDrawer = onPinShortcutToDrawer,
                        onPickFolderForShortcut = { pickingFolderForShortcut = it },
                        onCreateShortcut = onCreateShortcut,
                        onPickFolderForCreateShortcut = { pickingFolderForCreateShortcut = it },
                        onRemoveFromRecentSearches = onRemoveFromRecentSearches,
                        onDismiss = onDismiss
                    )
                }
            }
        }
    }
}

@Composable
private fun AppLongPressFolderPickerSection(
    app: AppInfo,
    targetShortcut: AppShortcutItem?,
    targetCreate: CreateShortcutActivityItem?,
    targetWidget: WidgetProviderItem?,
    folders: List<LauncherFolder>,
    defaultFolderLocation: FolderLocation,
    currentPageIndex: Int,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)?,
    onPinShortcutToFolder: (AppShortcutItem, String) -> Unit,
    onCreateShortcut: (CreateShortcutActivityItem, PinDestination) -> Unit,
    onAddWidgetToFolder: (WidgetProviderItem, String) -> Unit,
    onAddToFolder: (String) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = LocalLauncherPalette.current.divider)
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = when {
            targetShortcut != null -> "Add '${targetShortcut.label}' to folder"
            targetCreate != null -> "Add '${targetCreate.label}' to folder"
            targetWidget != null -> "Add '${targetWidget.label}' widget to folder"
            else -> "Add to folder"
        },
        style = MaterialTheme.typography.labelMedium,
        color = LocalLauncherPalette.current.primary,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
    )
    FolderPickerWithCreateSection(
        folders = folders,
        defaultLocation = defaultFolderLocation,
        currentPageIndex = currentPageIndex,
        confirmActionLabel = "Create & Add",
        alreadyInsidePredicate = { folder ->
            targetShortcut == null &&
                targetCreate == null &&
                targetWidget == null &&
                app.key in folder.appKeys
        },
        onSelectFolder = { folder ->
            when {
                targetShortcut != null -> onPinShortcutToFolder(targetShortcut, folder.id)
                targetCreate != null -> onCreateShortcut(targetCreate, PinDestination.FolderTarget(folder.id))
                targetWidget != null -> onAddWidgetToFolder(targetWidget, folder.id)
                else -> onAddToFolder(folder.id)
            }
            onDismiss()
        },
        onCreateFolder = onCreateFolder,
        listMaxHeight = 240.dp
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        TextButton(onClick = onBack) {
            Text("Back")
        }
    }
}

@Composable
private fun AppLongPressWidgetsSection(
    appWidgets: List<WidgetProviderItem>,
    itemIconShape: Shape,
    folders: List<LauncherFolder>,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)?,
    onAddWidgetToHome: (WidgetProviderItem) -> Unit,
    onPickFolderForWidget: (WidgetProviderItem) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = LocalLauncherPalette.current.divider)
    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Widgets (${appWidgets.size})",
            style = MaterialTheme.typography.labelMedium,
            color = palette.primary
        )
        Text(
            text = "Tap to add to Home",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textHint
        )
    }
    Spacer(modifier = Modifier.height(6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        appWidgets.forEach { wItem ->
            val widgetRowShape = MaterialTheme.shapes.small
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(widgetRowShape)
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, widgetRowShape)
                    .clickable {
                        onAddWidgetToHome(wItem)
                        onDismiss()
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (wItem.preview != null) {
                    Image(
                        bitmap = wItem.preview,
                        contentDescription = wItem.label,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(itemIconShape)
                            .background(palette.cardSurfaceElevated)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(itemIconShape)
                            .background(palette.cardSurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_widgets),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = wItem.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${wItem.defaultColSpan}×${wItem.defaultRowSpan} cells",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = {
                        onAddWidgetToHome(wItem)
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(30.dp)
                        .clip(itemIconShape)
                        .background(palette.cardSurfaceElevated)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_home),
                        contentDescription = "Add widget to Home",
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (folders.isNotEmpty() || onCreateFolder != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { onPickFolderForWidget(wItem) },
                        modifier = Modifier
                            .size(30.dp)
                            .clip(itemIconShape)
                            .background(palette.cardSurfaceElevated)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_folder_add),
                            contentDescription = "Add widget to folder",
                            tint = palette.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        TextButton(onClick = onBack) {
            Text("Back")
        }
    }
}

@Composable
private fun AppLongPressMainActionsSection(
    shortcuts: List<AppShortcutItem>,
    createShortcuts: List<CreateShortcutActivityItem>,
    appWidgets: List<WidgetProviderItem>,
    hasShortcutPermission: Boolean,
    isOnHomeContext: Boolean,
    inUserFolderName: String?,
    itemIconShape: Shape,
    folders: List<LauncherFolder>,
    currentPageIndex: Int,
    isPinnedInDrawer: Boolean,
    isHiddenInDrawer: Boolean,
    hasCustomLabelOrAliases: Boolean,
    isLockedApp: Boolean,
    isEditLocked: Boolean,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)?,
    onPinOrRemoveHome: () -> Unit,
    onRemoveFromCurrentFolder: (() -> Unit)?,
    onPickFolderForApp: () -> Unit,
    onShowWidgets: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onTogglePinInDrawer: (() -> Unit)?,
    onReorderPinnedItems: (() -> Unit)?,
    onToggleHideInDrawer: (() -> Unit)?,
    onEditLabelAndAliases: (() -> Unit)?,
    onToggleLockApp: (() -> Unit)?,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onPinShortcutToHome: (AppShortcutItem) -> Unit,
    onPinShortcutToDrawer: (AppShortcutItem) -> Unit,
    onPickFolderForShortcut: (AppShortcutItem) -> Unit,
    onCreateShortcut: (CreateShortcutActivityItem, PinDestination) -> Unit,
    onPickFolderForCreateShortcut: (CreateShortcutActivityItem) -> Unit,
    onRemoveFromRecentSearches: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Spacer(modifier = Modifier.height(14.dp))
    val quickActions = buildList {
        if (!isEditLocked) {
            add(
                QuickIconActionSpec(
                    iconRes = if (isOnHomeContext) R.drawable.ic_close else R.drawable.ic_home,
                    label = if (isOnHomeContext) "Remove" else "To Home",
                    tint = if (isOnHomeContext) palette.warning else palette.textPrimary,
                    requireDoubleConfirm = isOnHomeContext,
                    confirmLabel = "Tap again",
                    onClick = {
                        onPinOrRemoveHome()
                        onDismiss()
                    }
                )
            )
            if (onRemoveFromCurrentFolder != null && inUserFolderName != null) {
                add(
                    QuickIconActionSpec(
                        iconRes = R.drawable.ic_remove,
                        label = "Remove",
                        tint = palette.warning,
                        requireDoubleConfirm = true,
                        confirmLabel = "Tap again",
                        onClick = {
                            onRemoveFromCurrentFolder()
                            onDismiss()
                        }
                    )
                )
            }
            if (folders.isNotEmpty() || onCreateFolder != null) {
                add(
                    QuickIconActionSpec(
                        iconRes = R.drawable.ic_folder_add,
                        label = "Folder",
                        tint = palette.textPrimary,
                        onClick = onPickFolderForApp
                    )
                )
            }
            if (appWidgets.isNotEmpty()) {
                add(
                    QuickIconActionSpec(
                        iconRes = R.drawable.ic_widgets,
                        label = "Widgets",
                        tint = palette.primary,
                        onClick = onShowWidgets
                    )
                )
            }
        }
        add(
            QuickIconActionSpec(
                iconRes = R.drawable.ic_info,
                label = "Info",
                tint = palette.textPrimary,
                onClick = {
                    onAppInfo()
                    onDismiss()
                }
            )
        )
        add(
            QuickIconActionSpec(
                iconRes = R.drawable.ic_delete,
                label = "Uninstall",
                tint = palette.danger,
                requireDoubleConfirm = true,
                confirmLabel = "Tap again",
                onClick = {
                    onUninstall()
                    onDismiss()
                }
            )
        )
    }
    val actionRows = if (quickActions.size <= 4) {
        listOf(quickActions)
    } else {
        quickActions.chunked(3)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        actionRows.forEach { rowActions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                rowActions.forEach { action ->
                    QuickIconAction(
                        iconRes = action.iconRes,
                        label = action.label,
                        tint = action.tint,
                        requireDoubleConfirm = action.requireDoubleConfirm,
                        confirmLabel = action.confirmLabel,
                        onClick = action.onClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (!isEditLocked && (onEditLabelAndAliases != null || onToggleLockApp != null || onTogglePinInDrawer != null || onToggleHideInDrawer != null)) {
        Spacer(modifier = Modifier.height(6.dp))
        if (onEditLabelAndAliases != null) {
            ActionMenuRow(
                iconRes = R.drawable.ic_edit,
                label = if (hasCustomLabelOrAliases) "Rename & aliases (Custom)" else "Rename & search aliases",
                tint = if (hasCustomLabelOrAliases) palette.primary else palette.textPrimary
            ) {
                onDismiss()
                onEditLabelAndAliases()
            }
        }
        if (onToggleLockApp != null) {
            ActionMenuRow(
                iconRes = R.drawable.ic_lock,
                label = if (isLockedApp) "Unlock app (Locked)" else "Lock app",
                tint = if (isLockedApp) palette.primary else palette.textPrimary
            ) {
                onDismiss()
                onToggleLockApp()
            }
        }
        if (onTogglePinInDrawer != null) {
            ActionMenuRow(
                iconRes = R.drawable.ic_pin,
                label = if (isPinnedInDrawer) "Unpin from App Drawer" else "Pin in App Drawer",
                tint = if (isPinnedInDrawer) palette.primary else palette.textPrimary
            ) {
                onDismiss()
                onTogglePinInDrawer()
            }
        }
        if (isPinnedInDrawer && onReorderPinnedItems != null) {
            ActionMenuRow(
                iconRes = R.drawable.ic_drag_handle,
                label = "Reorder pinned items",
                tint = palette.primary
            ) {
                onDismiss()
                onReorderPinnedItems()
            }
        }
        if (onToggleHideInDrawer != null) {
            ActionMenuRow(
                iconRes = if (isHiddenInDrawer) R.drawable.ic_visibility else R.drawable.ic_visibility_off,
                label = if (isHiddenInDrawer) "Unhide in App Drawer" else "Hide from App Drawer",
                tint = if (isHiddenInDrawer) palette.primary else palette.warning
            ) {
                onDismiss()
                onToggleHideInDrawer()
            }
        }
    }
    AppLongPressShortcutsSection(
        shortcuts = shortcuts,
        createShortcuts = createShortcuts,
        hasShortcutPermission = hasShortcutPermission,
        itemIconShape = itemIconShape,
        folders = folders,
        currentPageIndex = currentPageIndex,
        isEditLocked = isEditLocked,
        onCreateFolder = onCreateFolder,
        onLaunchShortcut = onLaunchShortcut,
        onPinShortcutToHome = onPinShortcutToHome,
        onPinShortcutToDrawer = onPinShortcutToDrawer,
        onPickFolderForShortcut = onPickFolderForShortcut,
        onCreateShortcut = onCreateShortcut,
        onPickFolderForCreateShortcut = onPickFolderForCreateShortcut,
        onDismiss = onDismiss
    )

    if (onRemoveFromRecentSearches != null) {
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(4.dp))
        ActionMenuRow(
            iconRes = R.drawable.ic_close,
            label = "Remove from recently used",
            tint = palette.warning
        ) {
            onDismiss()
            onRemoveFromRecentSearches()
        }
    }
}

@Composable
private fun AppLongPressShortcutsSection(
    shortcuts: List<AppShortcutItem>,
    createShortcuts: List<CreateShortcutActivityItem>,
    hasShortcutPermission: Boolean,
    itemIconShape: Shape,
    folders: List<LauncherFolder>,
    currentPageIndex: Int,
    isEditLocked: Boolean,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)?,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onPinShortcutToHome: (AppShortcutItem) -> Unit,
    onPinShortcutToDrawer: (AppShortcutItem) -> Unit,
    onPickFolderForShortcut: (AppShortcutItem) -> Unit,
    onCreateShortcut: (CreateShortcutActivityItem, PinDestination) -> Unit,
    onPickFolderForCreateShortcut: (CreateShortcutActivityItem) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    if (shortcuts.isNotEmpty() || createShortcuts.isNotEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = LocalLauncherPalette.current.divider)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Shortcuts",
            style = MaterialTheme.typography.labelSmall,
            color = LocalLauncherPalette.current.textMuted,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            shortcuts.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable {
                            onDismiss()
                            onLaunchShortcut(item)
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.icon != null) {
                        Image(
                            bitmap = item.icon,
                            contentDescription = item.label,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(itemIconShape)
                                .background(palette.cardSurfaceElevated)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(itemIconShape)
                                .background(palette.cardSurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_shortcut),
                                contentDescription = null,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isEditLocked) {
                        IconButton(
                            onClick = {
                                onPinShortcutToHome(item)
                                onDismiss()
                            },
                            modifier = Modifier
                                .size(30.dp)
                                .clip(itemIconShape)
                                .background(palette.cardSurfaceElevated)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_home),
                                contentDescription = "Pin shortcut to Home",
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = {
                                onPinShortcutToDrawer(item)
                                onDismiss()
                            },
                            modifier = Modifier
                                .size(30.dp)
                                .clip(itemIconShape)
                                .background(palette.cardSurfaceElevated)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_apps),
                                contentDescription = "Add shortcut to App Drawer",
                                tint = palette.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (folders.isNotEmpty() || onCreateFolder != null) {
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = { onPickFolderForShortcut(item) },
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(itemIconShape)
                                    .background(palette.cardSurfaceElevated)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_folder_add),
                                    contentDescription = "Add shortcut to folder",
                                    tint = palette.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!isEditLocked) createShortcuts.forEach { createItem ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable {
                            onDismiss()
                            onCreateShortcut(createItem, PinDestination.HomePageTarget(currentPageIndex))
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (createItem.icon != null) {
                        Image(
                            bitmap = createItem.icon,
                            contentDescription = createItem.label,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(itemIconShape)
                                .background(palette.cardSurfaceElevated)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(itemIconShape)
                                .background(palette.cardSurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = null,
                                tint = palette.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = createItem.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            onCreateShortcut(createItem, PinDestination.HomePageTarget(currentPageIndex))
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(30.dp)
                            .clip(itemIconShape)
                            .background(palette.cardSurfaceElevated)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_home),
                            contentDescription = "Add shortcut to Home",
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            onCreateShortcut(createItem, PinDestination.DrawerTarget)
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(30.dp)
                            .clip(itemIconShape)
                            .background(palette.cardSurfaceElevated)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_apps),
                            contentDescription = "Add shortcut to App Drawer",
                            tint = palette.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (folders.isNotEmpty() || onCreateFolder != null) {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = { onPickFolderForCreateShortcut(createItem) },
                            modifier = Modifier
                                .size(30.dp)
                                .clip(itemIconShape)
                                .background(palette.cardSurfaceElevated)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_folder_add),
                                contentDescription = "Add shortcut to folder",
                                tint = palette.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    } else if (!hasShortcutPermission) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Set Minimal Launcher as your default Home app to view app shortcuts.",
            style = MaterialTheme.typography.labelSmall,
            color = LocalLauncherPalette.current.textHint,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}

private data class QuickIconActionSpec(
    val iconRes: Int,
    val label: String,
    val tint: Color,
    val requireDoubleConfirm: Boolean = false,
    val confirmLabel: String = "Tap again",
    val onClick: () -> Unit
)
