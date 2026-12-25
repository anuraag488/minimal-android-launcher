package com.anu.launcher.ui.components
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.CompositionLocalProvider

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.CachedContact

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun QuickIconAction(
    iconRes: Int,
    label: String,
    tint: Color = LocalLauncherPalette.current.textPrimary,
    requireDoubleConfirm: Boolean = false,
    confirmLabel: String = "Tap again",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val launcherIconShape = LocalLauncherIconShape.current
    val quickIconShape = remember(launcherIconShape) { iconComposeShape(launcherIconShape) }
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    var armed by remember(label, requireDoubleConfirm) { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(3200L)
            armed = false
        }
    }
    val effectiveTint = if (armed) palette.onDangerContainer else tint
    val shape = MaterialTheme.shapes.small
    val iconContainerBg = when {
        armed -> palette.onDangerContainer.copy(alpha = 0.20f)
        tint == palette.danger -> palette.danger.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
        tint == palette.warning -> palette.warningContainer
        tint == palette.primary -> palette.primaryContainer
        else -> palette.cardSurfaceElevated
    }
    val iconTint = when {
        armed -> palette.onDangerContainer
        tint == palette.warning -> palette.onWarningContainer
        tint == palette.primary -> palette.onPrimaryContainer
        else -> effectiveTint
    }
    Column(
        modifier = modifier
            .clip(shape)
            .then(
                if (armed) {
                    Modifier
                        .background(palette.dangerContainer.copy(alpha = 0.85f))
                        .border(1.dp, palette.danger.copy(alpha = 0.7f), shape)
                } else {
                    Modifier
                }
            )
            .then(
                if (requireDoubleConfirm) {
                    Modifier.combinedClickable(
                        onClick = {
                            if (armed) {
                                armed = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onClick()
                            } else {
                                armed = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onLongClick = {
                            armed = false
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClick()
                        }
                    )
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(quickIconShape)
                .background(iconContainerBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = if (armed) confirmLabel else label,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (armed) confirmLabel else label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (armed) FontWeight.SemiBold else FontWeight.Normal,
            color = effectiveTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ConfirmableDangerIconButton(
    contentDescription: String,
    onConfirm: () -> Unit,
    iconSize: Dp = 16.dp,
    buttonSize: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(3200L)
            armed = false
        }
    }
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .then(
                if (armed) {
                    Modifier
                        .height(buttonSize)
                        .clip(shape)
                        .background(palette.dangerContainer)
                        .border(1.dp, palette.danger, shape)
                        .padding(horizontal = 7.dp)
                } else {
                    Modifier
                        .size(buttonSize)
                        .clip(shape)
                }
            )
            .combinedClickable(
                onClick = {
                    if (armed) {
                        armed = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onConfirm()
                    } else {
                        armed = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
                onLongClick = {
                    armed = false
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onConfirm()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (armed) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = "Tap again to confirm $contentDescription",
                    tint = palette.onDangerContainer,
                    modifier = Modifier.size((iconSize.value - 2f).coerceAtLeast(12f).dp)
                )
                Text(
                    text = "Confirm",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onDangerContainer,
                    maxLines = 1
                )
            }
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_delete),
                contentDescription = contentDescription,
                tint = palette.danger,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun HomeBackgroundMenuDialog(
    currentPageIndex: Int,
    pageCount: Int,
    isPrimaryPage: Boolean,
    isVerticalScrollEnabled: Boolean = false,
    isRemovePaddingEnabled: Boolean = false,
    isOverlapEnabled: Boolean = false,
    isHighlightWidgetBordersEnabled: Boolean = false,
    isEditLocked: Boolean = false,
    onDismiss: () -> Unit,
    onAddItem: () -> Unit,
    onAddWidget: () -> Unit,
    onAddFolder: () -> Unit,
    onAddPageLeft: () -> Unit,
    onAddPageRight: () -> Unit,
    onSetAsPrimaryPage: () -> Unit,
    onToggleVerticalScroll: (Boolean) -> Unit = {},
    onToggleRemovePadding: (Boolean) -> Unit = {},
    onToggleAllowOverlapping: (Boolean) -> Unit = {},
    onToggleHighlightWidgetBorders: (Boolean) -> Unit = {},
    onToggleLockLayoutEditing: (Boolean) -> Unit = {},
    onRemoveCurrentPage: () -> Unit,
    onChangeWallpaper: () -> Unit,
    onOpenThemeEditor: () -> Unit = {},
    onOpenSettings: () -> Unit
) {
    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
                val mainSuffix = if (isPrimaryPage && pageCount > 1) " • Main" else ""
                Text(
                    text = "Home Screen (Page ${currentPageIndex + 1} of $pageCount$mainSuffix)",
                    style = MaterialTheme.typography.titleMedium,
                    color = LocalLauncherPalette.current.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))

                val menuLauncherIconShape = LocalLauncherIconShape.current
                val menuIconShape = remember(menuLauncherIconShape) {
                    iconComposeShape(menuLauncherIconShape)
                }
                val menuPalette = LocalLauncherPalette.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable {
                            onToggleLockLayoutEditing(!isEditLocked)
                            onDismiss()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(menuIconShape)
                                .background(if (isEditLocked) menuPalette.warningContainer else menuPalette.cardSurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lock),
                                contentDescription = null,
                                tint = if (isEditLocked) menuPalette.onWarningContainer else menuPalette.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Lock layout editing",
                                color = LocalLauncherPalette.current.textPrimary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = if (isEditLocked) "Editing locked • External app pins allowed" else "Prevent accidental moves, resizes & removals",
                                color = LocalLauncherPalette.current.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    LauncherSwitch(
                        checked = isEditLocked,
                        onCheckedChange = { locked ->
                            onToggleLockLayoutEditing(locked)
                            onDismiss()
                        }
                    )
                }

                if (!isEditLocked) {
                ActionMenuRow(R.drawable.ic_add, "Add item") {
                    onDismiss()
                    onAddItem()
                }
                ActionMenuRow(R.drawable.ic_widgets, "Add widget") {
                    onDismiss()
                    onAddWidget()
                }
                ActionMenuRow(R.drawable.ic_folder_add, "Create folder") {
                    onDismiss()
                    onAddFolder()
                }
                if (pageCount < HomeGridConfig.MAX_PAGES) {
                    ActionMenuRow(R.drawable.ic_page_add, "Add Grid page to left") {
                        onDismiss()
                        onAddPageLeft()
                    }
                    ActionMenuRow(R.drawable.ic_page_add, "Add Grid page to right") {
                        onDismiss()
                        onAddPageRight()
                    }
                }
                if (!isPrimaryPage && pageCount > 1) {
                    ActionMenuRow(R.drawable.ic_home, "Set as main Home page") {
                        onDismiss()
                        onSetAsPrimaryPage()
                    }
                }
                Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                onToggleVerticalScroll(!isVerticalScrollEnabled)
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(menuIconShape)
                                    .background(if (isVerticalScrollEnabled) menuPalette.primaryContainer else menuPalette.cardSurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_down),
                                    contentDescription = null,
                                    tint = if (isVerticalScrollEnabled) menuPalette.onPrimaryContainer else menuPalette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Vertical scroll on this page",
                                    color = LocalLauncherPalette.current.textPrimary,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "Scroll down to place more icons & widgets",
                                    color = LocalLauncherPalette.current.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        LauncherSwitch(
                            checked = isVerticalScrollEnabled,
                            onCheckedChange = { enabled ->
                                onToggleVerticalScroll(enabled)
                                onDismiss()
                            }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                onToggleRemovePadding(!isRemovePaddingEnabled)
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(menuIconShape)
                                    .background(if (isRemovePaddingEnabled) menuPalette.primaryContainer else menuPalette.cardSurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_resize),
                                    contentDescription = null,
                                    tint = if (isRemovePaddingEnabled) menuPalette.onPrimaryContainer else menuPalette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Remove padding on this page",
                                    color = LocalLauncherPalette.current.textPrimary,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "0dp page margins & widget padding on this page",
                                    color = LocalLauncherPalette.current.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        LauncherSwitch(
                            checked = isRemovePaddingEnabled,
                            onCheckedChange = { enabled ->
                                onToggleRemovePadding(enabled)
                                onDismiss()
                            }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                onToggleAllowOverlapping(!isOverlapEnabled)
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(menuIconShape)
                                    .background(if (isOverlapEnabled) menuPalette.primaryContainer else menuPalette.cardSurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_widgets),
                                    contentDescription = null,
                                    tint = if (isOverlapEnabled) menuPalette.onPrimaryContainer else menuPalette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Allow overlapping",
                                    color = LocalLauncherPalette.current.textPrimary,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "Overlap widgets & place icons over widgets",
                                    color = LocalLauncherPalette.current.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        LauncherSwitch(
                            checked = isOverlapEnabled,
                            onCheckedChange = { enabled ->
                                onToggleAllowOverlapping(enabled)
                                onDismiss()
                            }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                onToggleHighlightWidgetBorders(!isHighlightWidgetBordersEnabled)
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(menuIconShape)
                                    .background(if (isHighlightWidgetBordersEnabled) menuPalette.primaryContainer else menuPalette.cardSurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_resize),
                                    contentDescription = null,
                                    tint = if (isHighlightWidgetBordersEnabled) menuPalette.onPrimaryContainer else menuPalette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Highlight widget borders",
                                    color = LocalLauncherPalette.current.textPrimary,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "Show dashed outlines on Empty & borderless widgets (press Back to clear)",
                                    color = LocalLauncherPalette.current.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        LauncherSwitch(
                            checked = isHighlightWidgetBordersEnabled,
                            onCheckedChange = { enabled ->
                                onToggleHighlightWidgetBorders(enabled)
                                onDismiss()
                            }
                        )
                    }
                if (pageCount > 1) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = "Remove this page",
                        tint = LocalLauncherPalette.current.danger
                    ) {
                        onDismiss()
                        onRemoveCurrentPage()
                    }
                }
                }
                HorizontalDivider(
                    color = LocalLauncherPalette.current.divider,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                ActionMenuRow(R.drawable.ic_wallpaper, "Change wallpaper") {
                    onDismiss()
                    onChangeWallpaper()
                }
                ActionMenuRow(R.drawable.ic_edit, "Theme editor") {
                    onDismiss()
                    onOpenThemeEditor()
                }
                ActionMenuRow(R.drawable.ic_settings, "Launcher settings") {
                    onDismiss()
                    onOpenSettings()
                }
            }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ActionMenuRow(
    iconRes: Int,
    label: String,
    tint: Color = LocalLauncherPalette.current.textPrimary,
    requireDoubleConfirm: Boolean = false,
    confirmLabel: String? = null,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    var armed by remember(label, requireDoubleConfirm) { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(3200L)
            armed = false
        }
    }
    val launcherIconShape = LocalLauncherIconShape.current
    val actionIconShape = remember(launcherIconShape) { iconComposeShape(launcherIconShape) }
    val shape = MaterialTheme.shapes.small
    val effectiveTint = if (armed) palette.onDangerContainer else tint
    val iconContainerBg = when {
        armed -> palette.onDangerContainer.copy(alpha = 0.20f)
        tint == palette.danger -> palette.danger.copy(alpha = if (palette.isDark) 0.16f else 0.12f)
        tint == palette.warning -> palette.warningContainer
        tint == palette.primary -> palette.primaryContainer
        else -> palette.cardSurfaceElevated
    }
    val iconTint = when {
        armed -> palette.onDangerContainer
        tint == palette.warning -> palette.onWarningContainer
        tint == palette.primary -> palette.onPrimaryContainer
        else -> effectiveTint
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (armed) {
                    Modifier
                        .background(palette.dangerContainer.copy(alpha = 0.85f))
                        .border(1.dp, palette.danger.copy(alpha = 0.7f), shape)
                } else {
                    Modifier
                }
            )
            .then(
                if (requireDoubleConfirm) {
                    Modifier.combinedClickable(
                        onClick = {
                            if (armed) {
                                armed = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onClick()
                            } else {
                                armed = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onLongClick = {
                            armed = false
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClick()
                        }
                    )
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(actionIconShape)
                .background(iconContainerBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = if (armed) (confirmLabel ?: "Tap again to confirm") else label,
            color = effectiveTint,
            fontWeight = if (armed) FontWeight.SemiBold else FontWeight.Normal,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (requireDoubleConfirm && !armed) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Hold / 2×",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textHint,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun FolderPickerWithCreateSection(
    folders: List<LauncherFolder>,
    defaultLocation: FolderLocation,
    currentPageIndex: Int,
    confirmActionLabel: String = "Create",
    alreadyInsidePredicate: (LauncherFolder) -> Boolean = { false },
    onSelectFolder: (LauncherFolder) -> Unit,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)? = null,
    listMaxHeight: Dp = 240.dp
) {
    val palette = LocalLauncherPalette.current
    var isCreating by remember(folders.isEmpty(), onCreateFolder != null) {
        mutableStateOf(folders.isEmpty() && onCreateFolder != null)
    }
    var newFolderName by remember { mutableStateOf("") }
    var selectedLocation by remember(defaultLocation) { mutableStateOf(defaultLocation) }

    val submitCreate = {
        val creator = onCreateFolder
        if (creator != null) {
            val resolvedName = newFolderName.trim().ifEmpty { "Folder" }
            val created = creator(resolvedName, selectedLocation)
            newFolderName = ""
            isCreating = false
            onSelectFolder(created)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (onCreateFolder != null) {
            if (!isCreating) {
                ActionMenuRow(
                    iconRes = R.drawable.ic_folder_add,
                    label = "Create new folder",
                    tint = palette.primary,
                    onClick = { isCreating = true }
                )
                if (folders.isNotEmpty()) {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            } else {
                val formShape = MaterialTheme.shapes.medium
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(formShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(1.dp, palette.primary.copy(alpha = 0.45f), formShape)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "New folder",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        placeholder = { Text("Folder name") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitCreate() })
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val locations = listOf(
                            FolderLocation.HOME to "Home (P${currentPageIndex + 1})",
                            FolderLocation.DRAWER to "App Drawer"
                        )
                        locations.forEach { (loc, label) ->
                            val selected = loc == selectedLocation
                            val chipShape = MaterialTheme.shapes.small
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(chipShape)
                                    .background(if (selected) palette.primaryContainer else palette.cardSurfaceElevated)
                                    .border(
                                        width = if (selected) 1.25.dp else 0.75.dp,
                                        color = if (selected) palette.primary else palette.borderSubtle,
                                        shape = chipShape
                                    )
                                    .clickable { selectedLocation = loc }
                                    .padding(vertical = 6.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (folders.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    isCreating = false
                                    newFolderName = ""
                                }
                            ) {
                                Text(stringResource(R.string.cancel))
                            }
                        }
                        TextButton(onClick = submitCreate) {
                            Text(confirmActionLabel, color = palette.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (folders.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }

        if (folders.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = listMaxHeight)
            ) {
                items(folders, key = { it.id }) { folder ->
                    val alreadyIn = alreadyInsidePredicate(folder)
                    ActionMenuRow(
                        iconRes = R.drawable.ic_folder,
                        label = if (alreadyIn) "${folder.name} (already inside)" else folder.name,
                        onClick = { onSelectFolder(folder) }
                    )
                }
            }
        }
    }
}

@Composable
fun ReorderPinnedDrawerItemsDialog(
    orderedTokens: List<String>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContacts: Map<String, CachedContact> = emptyMap(),
    cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    iconShape: IconShapeOption,
    onReorderTokens: (List<String>) -> Unit,
    onUnpinToken: (token: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val rowGapPx = with(density) { 6.dp.toPx() }
    val handleHitWidthPx = with(density) { 48.dp.toPx() }
    val listState = rememberLazyListState()
    val resolvedRows = remember(orderedTokens, appsByKey, pinnedShortcuts, cachedContacts) {
        orderedTokens.mapNotNull { token ->
            val appKey = DrawerPinnedItemKeys.appKeyFrom(token)
            val scId = DrawerPinnedItemKeys.shortcutIdFrom(token)
            val lookupKey = DrawerPinnedItemKeys.contactLookupKeyFrom(token)
            when {
                appKey != null -> appsByKey[appKey]?.let { Triple(token, it as Any, it.label) }
                scId != null -> pinnedShortcuts[scId]?.let { Triple(token, it as Any, it.label) }
                lookupKey != null -> cachedContacts[lookupKey]?.let { Triple(token, it as Any, it.displayName) }
                else -> null
            }
        }
    }
    val resolvedTokenIds = remember(resolvedRows) { resolvedRows.map { it.first } }

    var localTokens by remember { mutableStateOf(resolvedTokenIds) }
    val rowsByToken = remember(resolvedRows) { resolvedRows.associateBy { it.first } }
    var draggingToken by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableIntStateOf(0) }
    val latestResolvedTokens by rememberUpdatedState(resolvedTokenIds)
    val latestOnReorder by rememberUpdatedState(onReorderTokens)

    LaunchedEffect(resolvedTokenIds) {
        if (draggingToken == null) {
            localTokens = resolvedTokenIds
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(rememberLauncherIconShape())
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_star),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Reorder Favourites",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Drag the handle up or down to arrange favourites",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            if (localTokens.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No favourites yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .pointerInput(listState, rowGapPx, handleHitWidthPx, layoutDirection) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val fromStartX = if (layoutDirection == LayoutDirection.Rtl) {
                                    size.width - down.position.x
                                } else {
                                    down.position.x
                                }
                                if (fromStartX > handleHitWidthPx || localTokens.size < 2) {
                                    return@awaitEachGesture
                                }
                                val hitItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                    down.position.y >= info.offset && down.position.y <= info.offset + info.size
                                } ?: return@awaitEachGesture
                                val targetToken = hitItem.key as? String ?: return@awaitEachGesture
                                val startIdx = localTokens.indexOf(targetToken)
                                if (startIdx < 0) return@awaitEachGesture
                                down.consume()

                                val stepPx = (hitItem.size.takeIf { it > 0 }?.toFloat() ?: rowHeightPx.toFloat())
                                    .plus(rowGapPx)
                                    .coerceAtLeast(48f)
                                var curIdx = startIdx
                                val startY = down.position.y
                                draggingToken = targetToken
                                dragOffsetY = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        change.consume()
                                        val totalDeltaY = change.position.y - startY
                                        var visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                        while (visualY > stepPx * 0.5f && curIdx < localTokens.lastIndex) {
                                            val mutable = localTokens.toMutableList()
                                            mutable.add(curIdx + 1, mutable.removeAt(curIdx))
                                            localTokens = mutable
                                            curIdx++
                                            visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        while (visualY < -stepPx * 0.5f && curIdx > 0) {
                                            val mutable = localTokens.toMutableList()
                                            mutable.add(curIdx - 1, mutable.removeAt(curIdx))
                                            localTokens = mutable
                                            curIdx--
                                            visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        val minVisual = -(curIdx * stepPx) - stepPx * 0.2f
                                        val maxVisual = ((localTokens.lastIndex - curIdx) * stepPx) + stepPx * 0.2f
                                        dragOffsetY = visualY.coerceIn(minVisual, maxVisual)
                                    }
                                } finally {
                                    draggingToken = null
                                    dragOffsetY = 0f
                                    if (localTokens != latestResolvedTokens) {
                                        latestOnReorder(localTokens)
                                    }
                                }
                            }
                        },
                    userScrollEnabled = draggingToken == null,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(localTokens.size, key = { localTokens[it] }) { idx ->
                        val token = localTokens[idx]
                        val rowData = rowsByToken[token] ?: return@items
                        val (_, entity, label) = rowData
                        val isDragging = draggingToken == token

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 2f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragging) dragOffsetY else 0f
                                    scaleX = if (isDragging) 1.02f else 1f
                                    scaleY = if (isDragging) 1.02f else 1f
                                }
                                .onSizeChanged { if (it.height > 0) rowHeightPx = it.height }
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isDragging) palette.cardSurfaceElevated else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (isDragging) 1.5.dp else 0.75.dp,
                                    color = if (isDragging) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_drag_handle),
                                    contentDescription = "Drag $label to reorder",
                                    tint = if (isDragging) palette.primary else palette.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "${idx + 1}.",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary,
                                modifier = Modifier.width(22.dp)
                            )
                            when (entity) {
                                is AppInfo -> AppIconImage(
                                    app = entity,
                                    size = 32.dp,
                                    iconShape = iconShape
                                )
                                is PinnedShortcut -> PinnedShortcutIcon(
                                    shortcut = entity,
                                    icon = shortcutIcons[entity.id],
                                    parentAppIcon = appIconByPackage[entity.packageName],
                                    size = 32.dp,
                                    iconShape = iconShape
                                )
                                is CachedContact -> ContactAvatarIcon(
                                    displayName = entity.displayName,
                                    photo = cachedContactPhotos[entity.lookupKey],
                                    size = 32.dp,
                                    iconShape = iconShape,
                                    showBadge = false
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when (entity) {
                                        is AppInfo -> "App"
                                        is PinnedShortcut -> "Shortcut"
                                        is CachedContact -> "Contact"
                                        else -> ""
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                            IconButton(
                                onClick = { onUnpinToken(token) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = "Remove $label from favourites",
                                    tint = palette.danger,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.done))
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteItemDialog(
    title: String,
    itemLabel: String,
    itemSubtitle: String? = null,
    message: String,
    confirmLabel: String = "Delete",
    checkboxLabel: String? = null,
    checkboxChecked: Boolean = false,
    onCheckboxCheckedChange: ((Boolean) -> Unit)? = null,
    previewIcon: @Composable () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val menuOverride = LocalSurfaceColorOverrides.current.menusAndSheets
    val palette = remember(basePalette, menuOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuOverride)
    }
    val dialogShape = menuOverride.cornerRadiusDp?.let {
        RoundedCornerShape(it.coerceIn(0, 32).dp)
    } ?: MaterialTheme.shapes.extraLarge
    val previewShape = MaterialTheme.shapes.medium
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = dialogShape,
                color = Color.Transparent,
                shadowElevation = if (palette.isTransparentTheme) 0.dp else 18.dp
            ) {
                ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                CompositionLocalProvider(LocalLauncherPalette provides palette) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wallpaperBlurBackdrop(shape = dialogShape, ignoreParentBlur = true)
                        .frostedGlassSurface(
                            palette = palette,
                            shape = dialogShape,
                            surfaceColor = palette.dialogSurface,
                            borderWidth = 1.dp,
                            elevatedSheen = true
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(previewShape)
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, previewShape)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        previewIcon()
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = itemLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!itemSubtitle.isNullOrBlank()) {
                                Text(
                                    text = itemSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    if (!checkboxLabel.isNullOrBlank() && onCheckboxCheckedChange != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onCheckboxCheckedChange(!checkboxChecked) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checkboxChecked,
                                onCheckedChange = onCheckboxCheckedChange
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = checkboxLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel))
                        }
                        TextButton(
                            onClick = {
                                onDismiss()
                                onConfirm()
                            }
                        ) {
                            Text(
                                text = confirmLabel,
                                color = palette.danger,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                }
                }
            }
        }
    }
}



@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BackupExportConfirmDialog(
    hasSavedWeatherKey: Boolean,
    onDismiss: () -> Unit,
    onExport: (includeApiKeys: Boolean) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var includeApiKeys by remember { mutableStateOf(false) }
    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(
                text = "Backup layout",
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (hasSavedWeatherKey) {
                    "You have a saved Google Weather API key. Choose whether to include it in this backup file."
                } else {
                    "Choose whether to include Weather API keys in this backup file."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            SettingToggleRow(
                title = "Include Weather API keys",
                subtitle = "Keep off when sharing backups or storing them in cloud drives",
                checked = includeApiKeys,
                onCheckedChange = { includeApiKeys = it }
            )
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.cancel), color = palette.textSecondary)
                }
                FilledTonalButton(
                    onClick = {
                        val withKeys = includeApiKeys
                        onDismiss()
                        onExport(withKeys)
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.primaryContainer,
                        contentColor = palette.onPrimaryContainer
                    )
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_backup),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                    Text(text = "Export backup", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
