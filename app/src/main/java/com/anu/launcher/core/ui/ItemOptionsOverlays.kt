package com.anu.launcher.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.ui.theme.LocalLauncherPalette

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PinnedShortcutOptionsOverlay(
    shortcut: PinnedShortcut,
    icon: ImageBitmap?,
    parentAppIcon: ImageBitmap?,
    parentAppLabel: String? = null,
    onOpenParentApp: (() -> Unit)? = null,
    onOpenInStore: (() -> Unit)? = null,
    iconShape: IconShapeOption,
    isOnHomeContext: Boolean,
    isInDrawerContext: Boolean = false,
    isAlreadyInDrawer: Boolean = false,
    isFrequentOnly: Boolean = false,
    isPointerStillDown: Boolean,
    anchorRect: Rect? = null,
    touchPosition: Offset? = null,
    folders: List<LauncherFolder>,
    currentPageIndex: Int = 0,
    defaultFolderLocation: FolderLocation = if (isOnHomeContext) FolderLocation.HOME else FolderLocation.DRAWER,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)? = null,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onMoveToHome: (() -> Unit)?,
    onAddToDrawer: (() -> Unit)? = null,
    onMoveToFolder: (String) -> Unit,
    onRemove: () -> Unit,
    onDeleteEverywhere: (() -> Unit)? = null,
    isPinnedInDrawer: Boolean = false,
    onTogglePinInDrawer: (() -> Unit)? = null,
    onReorderPinnedItems: (() -> Unit)? = null,
    isHiddenInDrawer: Boolean = false,
    onToggleHideInDrawer: (() -> Unit)? = null,
    onResetUsage: (() -> Unit)? = null,
    onOpenAccessibilitySettings: (() -> Unit)? = null,
    onOpenNotificationAccessSettings: (() -> Unit)? = null,
    onResize: (() -> Unit)? = null,
    onBringToFront: (() -> Unit)? = null,
    onSendToBack: (() -> Unit)? = null,
    isEditLocked: Boolean = false
) {
    var pickingFolder by remember(shortcut.id) { mutableStateOf(false) }

    val palette = LocalLauncherPalette.current
    AnchoredFrostedPopupCard(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        touchPosition = touchPosition,
        maxPopupWidth = 290.dp,
        contentPadding = 16.dp,
        onDismiss = onDismiss
    ) {
                ContextMenuHeaderRow(
                    title = shortcut.label,
                    subtitle = when {
                        isPointerStillDown -> "Lift to select • Drag to move"
                        LauncherBuiltinShortcuts.isPopupWidget(shortcut) -> "Popup widget"
                        LauncherBuiltinShortcuts.resolveAction(shortcut) != null -> "Launcher action"
                        LauncherBuiltinShortcuts.isBuiltin(shortcut) -> "Launcher shortcut"
                        else -> shortcut.packageName.ifBlank { "Pinned shortcut" }
                    },
                    isPointerStillDown = isPointerStillDown,
                    onClick = { onDismiss(); onOpen() }
                ) {
                    PinnedShortcutIcon(shortcut, icon, parentAppIcon, size = 40.dp, iconShape = iconShape)
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (pickingFolder) {
                    InlineFolderPickerPanel(
                        headerLabel = "Move shortcut to folder",
                        confirmActionLabel = "Create & Move",
                        folders = folders,
                        defaultLocation = defaultFolderLocation,
                        currentPageIndex = currentPageIndex,
                        onCreateFolder = onCreateFolder,
                        onSelectFolder = { folder -> onMoveToFolder(folder.id); onDismiss() },
                        onBack = { pickingFolder = false }
                    )
                } else {
                    val resolvedAction = LauncherBuiltinShortcuts.resolveAction(shortcut)
                    val isPopupWidget = LauncherBuiltinShortcuts.isPopupWidget(shortcut)
                    ActionMenuRow(
                        iconRes = when {
                            isPopupWidget -> R.drawable.ic_widgets
                            resolvedAction != null -> launcherActionIconRes(resolvedAction)
                            else -> R.drawable.ic_shortcut
                        },
                        label = when {
                            isPopupWidget -> "Open popup widget"
                            resolvedAction != null -> resolvedAction.label
                            else -> "Open shortcut"
                        }
                    ) {
                        onDismiss()
                        onOpen()
                    }
                    if (resolvedAction?.needsAccessibility == true && onOpenAccessibilitySettings != null) {
                        ActionMenuRow(R.drawable.ic_settings, "Enable Accessibility service") {
                            onDismiss()
                            onOpenAccessibilitySettings()
                        }
                    }
                    if (resolvedAction?.needsNotificationAccess == true && onOpenNotificationAccessSettings != null) {
                        ActionMenuRow(R.drawable.ic_settings, "Enable Notification Access") {
                            onDismiss()
                            onOpenNotificationAccessSettings()
                        }
                    }
                    if (onOpenParentApp != null && !parentAppLabel.isNullOrBlank()) {
                        ActionMenuRow(R.drawable.ic_apps, "Open $parentAppLabel") {
                            onDismiss()
                            onOpenParentApp()
                        }
                    }
                    if (onOpenInStore != null) {
                        ActionMenuRow(R.drawable.ic_store, "Open in store") {
                            onDismiss()
                            onOpenInStore()
                        }
                    }
                    if (!isEditLocked) {
                        if (!isOnHomeContext && onMoveToHome != null) {
                            ActionMenuRow(
                                R.drawable.ic_home,
                                "Pin to Home Screen"
                            ) {
                                onDismiss()
                                onMoveToHome()
                            }
                        }
                        if (!isInDrawerContext && !isAlreadyInDrawer && onAddToDrawer != null) {
                            ActionMenuRow(R.drawable.ic_apps, "Add to App Drawer") {
                                onDismiss()
                                onAddToDrawer()
                            }
                        }
                        if (onResize != null) {
                            ActionMenuRow(R.drawable.ic_resize, "Resize & move", tint = palette.primary) {
                                onDismiss()
                                onResize()
                            }
                        }
                        if (onBringToFront != null) {
                            ActionMenuRow(R.drawable.ic_arrow_up, "Bring to front") {
                                onDismiss()
                                onBringToFront()
                            }
                        }
                        if (onSendToBack != null) {
                            ActionMenuRow(R.drawable.ic_arrow_down, "Send to back") {
                                onDismiss()
                                onSendToBack()
                            }
                        }
                        if ((isOnHomeContext || isInDrawerContext || isFrequentOnly) && (folders.isNotEmpty() || onCreateFolder != null)) {
                            ActionMenuRow(R.drawable.ic_folder_add, "Move to folder") {
                                pickingFolder = true
                            }
                        }
                        if (onTogglePinInDrawer != null) {
                            ActionMenuRow(
                                iconRes = R.drawable.ic_star,
                                label = if (isPinnedInDrawer) "Remove from Favourites" else "Add to Favourites",
                                tint = if (isPinnedInDrawer) palette.primary else palette.textPrimary
                            ) {
                                onDismiss()
                                onTogglePinInDrawer()
                            }
                        }
                        if (isPinnedInDrawer && onReorderPinnedItems != null) {
                            ActionMenuRow(
                                iconRes = R.drawable.ic_drag_handle,
                                label = "Reorder favourites",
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
                        if (onResetUsage != null) {
                            ActionMenuRow(
                                iconRes = R.drawable.ic_refresh,
                                label = "Reset usage",
                                tint = palette.warning
                            ) {
                                onDismiss()
                                onResetUsage()
                            }
                        }
                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        if (!isInDrawerContext || onDeleteEverywhere == null) {
                            ActionMenuRow(
                                iconRes = if (onDeleteEverywhere != null) R.drawable.ic_close else R.drawable.ic_delete,
                                label = "Remove",
                                tint = if (onDeleteEverywhere != null) palette.warning else palette.danger,
                                requireDoubleConfirm = true,
                                confirmLabel = "Tap again to remove"
                            ) {
                                onDismiss()
                                onRemove()
                            }
                        }
                        if (onDeleteEverywhere != null) {
                            ActionMenuRow(
                                iconRes = R.drawable.ic_delete,
                                label = "Delete",
                                tint = palette.danger,
                                requireDoubleConfirm = true,
                                confirmLabel = "Tap again to delete"
                            ) {
                                onDismiss()
                                onDeleteEverywhere()
                            }
                        }
                    }
                }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ContactOptionsOverlay(
    contact: CachedContact,
    photo: ImageBitmap?,
    iconShape: IconShapeOption,
    isOnHomeContext: Boolean = false,
    isInDrawerContext: Boolean = false,
    isInFolderContext: Boolean = false,
    isAlreadyInDrawer: Boolean = false,
    isPointerStillDown: Boolean = false,
    anchorRect: Rect? = null,
    touchPosition: Offset? = null,
    folders: List<LauncherFolder> = emptyList(),
    currentPageIndex: Int = 0,
    defaultFolderLocation: FolderLocation = if (isOnHomeContext) FolderLocation.HOME else FolderLocation.DRAWER,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)? = null,
    defaultActionLabel: String? = null,
    onChooseAction: (() -> Unit)? = null,
    onClearDefaultAction: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onOpenContact: () -> Unit,
    onDial: (() -> Unit)?,
    onMessage: (() -> Unit)?,
    onPinOrMoveToHome: (() -> Unit)? = null,
    onAddToDrawer: (() -> Unit)? = null,
    onMoveToFolder: ((String) -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onDeleteEverywhere: (() -> Unit)? = null,
    isPinnedInDrawer: Boolean = false,
    onTogglePinInDrawer: (() -> Unit)? = null,
    onReorderPinnedItems: (() -> Unit)? = null,
    isHiddenInDrawer: Boolean = false,
    onToggleHideInDrawer: (() -> Unit)? = null,
    onResetUsage: (() -> Unit)? = null,
    onResize: (() -> Unit)? = null,
    onBringToFront: (() -> Unit)? = null,
    onSendToBack: (() -> Unit)? = null,
    isEditLocked: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    var pickingFolder by remember(contact.lookupKey) { mutableStateOf(false) }

    AnchoredFrostedPopupCard(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        touchPosition = touchPosition,
        maxPopupWidth = 296.dp,
        contentPadding = 16.dp,
        onDismiss = onDismiss
    ) {
                ContextMenuHeaderRow(
                    title = contact.displayName,
                    subtitle = when {
                        isPointerStillDown -> "Lift to select • Drag to move"
                        !contact.primaryPhone.isNullOrBlank() -> contact.primaryPhone.orEmpty()
                        else -> "Contact"
                    },
                    isPointerStillDown = isPointerStillDown,
                    subtitleMutedColor = palette.textMuted,
                    onClick = { onDismiss(); onOpenContact() }
                ) {
                    ContactAvatarIcon(contact.displayName, photo, size = 42.dp, iconShape = iconShape, showBadge = false)
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (pickingFolder && onMoveToFolder != null) {
                    InlineFolderPickerPanel(
                        headerLabel = if (isOnHomeContext || isInFolderContext) "Move contact to folder" else "Add contact to folder",
                        confirmActionLabel = if (isOnHomeContext || isInFolderContext) "Create & Move" else "Create & Add",
                        folders = folders,
                        defaultLocation = defaultFolderLocation,
                        currentPageIndex = currentPageIndex,
                        onCreateFolder = onCreateFolder,
                        onSelectFolder = { folder -> onMoveToFolder(folder.id); onDismiss() },
                        onBack = { pickingFolder = false }
                    )
                } else {
                    if (onChooseAction != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_apps,
                            label = if (defaultActionLabel != null) "Choose action…" else "All actions…",
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onChooseAction()
                        }
                    }
                    if (defaultActionLabel != null && onClearDefaultAction != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_star,
                            label = "Clear default ($defaultActionLabel)",
                            tint = palette.textSecondary
                        ) {
                            onDismiss()
                            onClearDefaultAction()
                        }
                    }
                    ActionMenuRow(
                        iconRes = R.drawable.ic_person,
                        label = "Open in Contacts"
                    ) {
                        onDismiss()
                        onOpenContact()
                    }
                    if (onDial != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_call,
                            label = "Dial ${contact.primaryPhone.orEmpty()}",
                            tint = palette.secondary
                        ) {
                            onDismiss()
                            onDial()
                        }
                    }
                    if (onMessage != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_message,
                            label = "Send message",
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onMessage()
                        }
                    }

                    val hasPlacementActions = !isEditLocked && (
                        onResize != null ||
                            onBringToFront != null ||
                            onSendToBack != null ||
                            (!isOnHomeContext && onPinOrMoveToHome != null) ||
                            (!isInDrawerContext && !isAlreadyInDrawer && onAddToDrawer != null) ||
                            (onMoveToFolder != null && (folders.isNotEmpty() || onCreateFolder != null)) ||
                            onTogglePinInDrawer != null
                        )

                    if (hasPlacementActions) {
                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    if (!isEditLocked && onResize != null) {
                        ActionMenuRow(R.drawable.ic_resize, "Resize & move", tint = palette.primary) {
                            onDismiss()
                            onResize()
                        }
                    }
                    if (!isEditLocked && onBringToFront != null) {
                        ActionMenuRow(R.drawable.ic_arrow_up, "Bring to front") {
                            onDismiss()
                            onBringToFront()
                        }
                    }
                    if (!isEditLocked && onSendToBack != null) {
                        ActionMenuRow(R.drawable.ic_arrow_down, "Send to back") {
                            onDismiss()
                            onSendToBack()
                        }
                    }

                    if (!isEditLocked && !isOnHomeContext && onPinOrMoveToHome != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_home,
                            label = "Pin to Home Screen"
                        ) {
                            onDismiss()
                            onPinOrMoveToHome()
                        }
                    }
                    if (!isEditLocked && !isInDrawerContext && !isAlreadyInDrawer && onAddToDrawer != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_apps,
                            label = "Add to App Drawer"
                        ) {
                            onDismiss()
                            onAddToDrawer()
                        }
                    }
                    if (!isEditLocked && onMoveToFolder != null && (folders.isNotEmpty() || onCreateFolder != null)) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_folder_add,
                            label = if (isOnHomeContext || isInFolderContext) "Move to folder" else "Add to folder"
                        ) {
                            pickingFolder = true
                        }
                    }
                    if (!isEditLocked && onTogglePinInDrawer != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_star,
                            label = if (isPinnedInDrawer) "Remove from Favourites" else "Add to Favourites",
                            tint = if (isPinnedInDrawer) palette.primary else palette.textPrimary
                        ) {
                            onDismiss()
                            onTogglePinInDrawer()
                        }
                    }
                    if (!isEditLocked && isPinnedInDrawer && onReorderPinnedItems != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_drag_handle,
                            label = "Reorder favourites",
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onReorderPinnedItems()
                        }
                    }
                    if (!isEditLocked && onToggleHideInDrawer != null) {
                        ActionMenuRow(
                            iconRes = if (isHiddenInDrawer) R.drawable.ic_visibility else R.drawable.ic_visibility_off,
                            label = if (isHiddenInDrawer) "Unhide in App Drawer" else "Hide from App Drawer",
                            tint = if (isHiddenInDrawer) palette.primary else palette.warning
                        ) {
                            onDismiss()
                            onToggleHideInDrawer()
                        }
                    }

                    if (!isEditLocked && (onRemove != null || onDeleteEverywhere != null)) {
                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        if (onRemove != null && (!isInDrawerContext || onDeleteEverywhere == null)) {
                            ActionMenuRow(
                                iconRes = if (onDeleteEverywhere != null) R.drawable.ic_close else R.drawable.ic_delete,
                                label = "Remove",
                                tint = if (onDeleteEverywhere != null) palette.warning else palette.danger,
                                requireDoubleConfirm = true,
                                confirmLabel = "Tap again to remove"
                            ) {
                                onDismiss()
                                onRemove()
                            }
                        }
                        if (onDeleteEverywhere != null) {
                            ActionMenuRow(
                                iconRes = R.drawable.ic_delete,
                                label = "Delete",
                                tint = palette.danger,
                                requireDoubleConfirm = true,
                                confirmLabel = "Tap again to delete"
                            ) {
                                onDismiss()
                                onDeleteEverywhere()
                            }
                        }
                    }

                    if (onResetUsage != null) {
                        if (onRemove == null && onDeleteEverywhere == null) {
                            HorizontalDivider(
                                color = palette.divider,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        ActionMenuRow(
                            iconRes = R.drawable.ic_refresh,
                            label = "Reset usage",
                            tint = palette.warning
                        ) {
                            onDismiss()
                            onResetUsage()
                        }
                    }
                }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ContextMenuHeaderRow(
    title: String,
    subtitle: String,
    isPointerStillDown: Boolean,
    subtitleMutedColor: androidx.compose.ui.graphics.Color = LocalLauncherPalette.current.textHint,
    onClick: (() -> Unit)? = null,
    leadingIcon: @Composable () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(
                if (onClick != null) Modifier.clickable(enabled = !isPointerStillDown, onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leadingIcon()
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isPointerStillDown) palette.primary else subtitleMutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun InlineFolderPickerPanel(
    headerLabel: String,
    confirmActionLabel: String,
    folders: List<LauncherFolder>,
    defaultLocation: FolderLocation,
    currentPageIndex: Int,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)?,
    onSelectFolder: (LauncherFolder) -> Unit,
    onBack: () -> Unit,
    alreadyInsidePredicate: (LauncherFolder) -> Boolean = { false },
    showTopSpacer: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    if (showTopSpacer) Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = palette.divider)
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = headerLabel,
        style = MaterialTheme.typography.labelMedium,
        color = palette.primary,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
    )
    FolderPickerWithCreateSection(
        folders = folders,
        defaultLocation = defaultLocation,
        currentPageIndex = currentPageIndex,
        confirmActionLabel = confirmActionLabel,
        alreadyInsidePredicate = alreadyInsidePredicate,
        onSelectFolder = onSelectFolder,
        onCreateFolder = onCreateFolder,
        listMaxHeight = 240.dp
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        TextButton(onClick = onBack) {
            Text("Back", color = palette.textSecondary)
        }
    }
}


