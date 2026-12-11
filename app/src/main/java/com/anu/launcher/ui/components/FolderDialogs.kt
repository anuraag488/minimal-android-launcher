package com.anu.launcher.ui.components

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.AppUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderItemOrderKeys
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.FolderWidget
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedEntry
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.LauncherAppWidgetHost

@Composable
fun PickFolderForWidgetDialog(
    folders: List<LauncherFolder>,
    currentPageIndex: Int = 0,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)? = null,
    onDismiss: () -> Unit,
    onSelectFolder: (LauncherFolder) -> Unit
) {
    val palette = LocalLauncherPalette.current
    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.70f
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.move_to_folder),
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            FolderPickerWithCreateSection(
                folders = folders,
                defaultLocation = FolderLocation.HOME,
                currentPageIndex = currentPageIndex,
                confirmActionLabel = "Create & Move",
                onSelectFolder = { folder ->
                    onSelectFolder(folder)
                    onDismiss()
                },
                onCreateFolder = onCreateFolder,
                listMaxHeight = 280.dp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
fun PickExistingFolderDialog(
    title: String,
    subtitle: String,
    folders: List<LauncherFolder>,
    emptyMessage: String = "No eligible folders available.",
    onDismiss: () -> Unit,
    onSelectFolder: (LauncherFolder) -> Unit
) {
    val palette = LocalLauncherPalette.current
    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.68f
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (folders.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(folders, key = { it.id }) { candidate ->
                        val itemCount = candidate.appKeys.size +
                            candidate.childFolderIds.size +
                            candidate.shortcutIds.size +
                            candidate.contactLookupKeys.size
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .clickable {
                                    onSelectFolder(candidate)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_folder),
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$itemCount item${if (itemCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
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
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
fun FolderSettingsDialog(
    folder: LauncherFolder,
    isSmart: Boolean,
    defaultFolderColumns: Int,
    defaultFolderRows: Int = FolderGridConfig.DEFAULT_ROWS,
    defaultFolderSortMode: FolderSortMode,
    defaultShowFolderSections: Boolean,
    uninstalledRememberedApps: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onUpdateFolderSettings: (gridColumns: Int?, gridRows: Int?, sortMode: FolderSortMode?, showSections: Boolean?) -> Unit,
    onStartReorder: (() -> Unit)? = null,
    onForgetUninstalledApp: (appKey: String) -> Unit = {},
    onOpenGlobalSettings: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    var gridCols by remember(folder.id, folder.gridColumns) { mutableStateOf(folder.gridColumns) }
    var gridRows by remember(folder.id, folder.gridRows) { mutableStateOf(folder.gridRows) }
    var sortMode by remember(folder.id, folder.sortMode) { mutableStateOf(folder.sortMode) }
    var showSections by remember(folder.id, folder.showSections) { mutableStateOf(folder.showSections) }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.84f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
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
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Folder Settings",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(12.dp))

            // 1. Folder Grid Columns (+/- stepper, 0 = Auto)
            val currentColsForStep = FolderGridConfig.sanitizeColumns(gridCols ?: defaultFolderColumns)
            FolderGridStepperRow(
                title = "Folder grid columns",
                subtitle = if (gridCols == null) {
                    "Following global default (${FolderGridConfig.formatColumnsShort(defaultFolderColumns)}) • 0 = Auto"
                } else {
                    "Per-folder override • 0 = Auto (matches drawer columns)"
                },
                displayValue = if (gridCols == null) {
                    FolderGridConfig.formatColumnsValue(defaultFolderColumns)
                } else {
                    FolderGridConfig.formatColumnsValue(gridCols!!)
                },
                isOverridden = gridCols != null,
                canDecrease = currentColsForStep > FolderGridConfig.AUTO_COLUMNS,
                canIncrease = currentColsForStep < FolderGridConfig.MAX_COLUMNS,
                onDecrease = {
                    val next = FolderGridConfig.stepColumns(currentColsForStep, -1)
                    gridCols = next
                    onUpdateFolderSettings(next, gridRows, sortMode, showSections)
                },
                onIncrease = {
                    val next = FolderGridConfig.stepColumns(currentColsForStep, +1)
                    gridCols = next
                    onUpdateFolderSettings(next, gridRows, sortMode, showSections)
                },
                onResetDefault = {
                    gridCols = null
                    onUpdateFolderSettings(null, gridRows, sortMode, showSections)
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 1b. Folder Grid Rows (+/- stepper, 0 = Auto)
            val currentRowsForStep = FolderGridConfig.sanitizeRows(gridRows ?: defaultFolderRows)
            FolderGridStepperRow(
                title = "Folder grid rows",
                subtitle = if (gridRows == null) {
                    "Following global default (${FolderGridConfig.formatRowsLabel(defaultFolderRows)}) • 0 = Auto"
                } else {
                    "Per-folder override • 0 = Auto (fits screen height)"
                },
                displayValue = if (gridRows == null) {
                    FolderGridConfig.formatRowsValue(defaultFolderRows)
                } else {
                    FolderGridConfig.formatRowsValue(gridRows!!)
                },
                isOverridden = gridRows != null,
                canDecrease = currentRowsForStep > FolderGridConfig.AUTO_ROWS,
                canIncrease = currentRowsForStep < FolderGridConfig.MAX_ROWS,
                onDecrease = {
                    val next = FolderGridConfig.stepRows(currentRowsForStep, -1)
                    gridRows = next
                    onUpdateFolderSettings(gridCols, next, sortMode, showSections)
                },
                onIncrease = {
                    val next = FolderGridConfig.stepRows(currentRowsForStep, +1)
                    gridRows = next
                    onUpdateFolderSettings(gridCols, next, sortMode, showSections)
                },
                onResetDefault = {
                    gridRows = null
                    onUpdateFolderSettings(gridCols, null, sortMode, showSections)
                }
            )

            if (!isSmart) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Sort items by",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "Order subfolders, apps, shortcuts & contacts inside this folder",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FolderSettingPill(
                        label = "Default (${defaultFolderSortMode.label})",
                        selected = sortMode == null,
                        onClick = {
                            sortMode = null
                            onUpdateFolderSettings(gridCols, gridRows, null, showSections)
                        }
                    )
                    FolderSortMode.entries.forEach { mode ->
                        FolderSettingPill(
                            label = mode.label,
                            selected = sortMode == mode,
                            onClick = {
                                sortMode = mode
                                onUpdateFolderSettings(gridCols, gridRows, mode, showSections)
                            }
                        )
                    }
                }

                if (onStartReorder != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ActionMenuRow(
                        iconRes = R.drawable.ic_drag_handle,
                        label = "Reorder items (User-defined)",
                        tint = palette.primary
                    ) {
                        onDismiss()
                        onStartReorder()
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Show sections inside folder",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "Group Subfolders, Apps, Shortcuts, and Contacts with headers",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val defaultSecLabel = if (defaultShowFolderSections) "Default (On)" else "Default (Off)"
                    FolderSettingPill(
                        label = defaultSecLabel,
                        selected = showSections == null,
                        onClick = {
                            showSections = null
                            onUpdateFolderSettings(gridCols, gridRows, sortMode, null)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FolderSettingPill(
                        label = "On",
                        selected = showSections == true,
                        onClick = {
                            showSections = true
                            onUpdateFolderSettings(gridCols, gridRows, sortMode, true)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FolderSettingPill(
                        label = "Off",
                        selected = showSections == false,
                        onClick = {
                            showSections = false
                            onUpdateFolderSettings(gridCols, gridRows, sortMode, false)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (uninstalledRememberedApps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = palette.divider)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Remembered uninstalled apps (${uninstalledRememberedApps.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Automatically restored to this folder when reinstalled. Tap × to forget.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        uninstalledRememberedApps.forEach { (appKey, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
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
                                        text = appKey.substringBefore('/'),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onForgetUninstalledApp(appKey) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = "Forget $label",
                                        tint = palette.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val isNotifFolder = SmartFolders.isNotificationsFolder(folder.id)
                val effectiveDefaultSmartSort = if (defaultFolderSortMode == FolderSortMode.NAME) {
                    FolderSortMode.NAME
                } else {
                    FolderSortMode.USAGE
                }
                val smartUsageLabel = if (isNotifFolder) "Recent" else FolderSortMode.USAGE.label
                val defaultSmartLabel = if (effectiveDefaultSmartSort == FolderSortMode.NAME) {
                    FolderSortMode.NAME.label
                } else {
                    smartUsageLabel
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (isNotifFolder) "Sort Notifications apps by" else "Sort Most Used items by",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = if (isNotifFolder) {
                        "Order apps by latest notification time or alphabetically"
                    } else {
                        "Follow global folder sort (A–Z or Usage), or pin a specific order for Most Used"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FolderSettingPill(
                        label = "Default ($defaultSmartLabel)",
                        selected = sortMode == null,
                        onClick = {
                            sortMode = null
                            onUpdateFolderSettings(gridCols, gridRows, null, showSections)
                        }
                    )
                    listOf(FolderSortMode.USAGE, FolderSortMode.NAME).forEach { mode ->
                        FolderSettingPill(
                            label = if (mode == FolderSortMode.USAGE) smartUsageLabel else mode.label,
                            selected = sortMode == mode,
                            onClick = {
                                sortMode = mode
                                onUpdateFolderSettings(gridCols, gridRows, mode, showSections)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenGlobalSettings()
                    }
                ) {
                    Text("Global Folder settings", color = palette.primary)
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.done))
                }
            }
        }
    }
}

@Composable
private fun FolderGridStepperRow(
    title: String,
    subtitle: String,
    displayValue: String,
    isOverridden: Boolean,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onResetDefault: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                if (isOverridden) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.primaryContainer)
                            .clickable(onClick = onResetDefault)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDecrease,
                    enabled = canDecrease,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_remove),
                        contentDescription = "Decrease $title",
                        tint = if (canDecrease) palette.textPrimary else palette.borderSubtle,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                IconButton(
                    onClick = onIncrease,
                    enabled = canIncrease,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = "Increase $title",
                        tint = if (canIncrease) palette.textPrimary else palette.borderSubtle,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
    }
}

@Composable
private fun FolderSettingPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.primary else palette.borderSubtle,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * In-window Folder overlay displaying live hosted widgets (if any), nested subfolders, and
 * apps/shortcuts/contacts sorted by Name, Usage, or User-defined order with configurable grid columns.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderOpenOverlay(
    folder: LauncherFolder,
    launcherState: LauncherState,
    isLinked: Boolean,
    location: FolderLocation,
    parentFolderName: String? = null,
    onNavigateBackToParent: (() -> Unit)? = null,
    isDraggingOutOfFolder: Boolean,
    heldFolderTileKey: String? = null,
    anchorRect: Rect? = null,
    touchPosition: Offset? = null,
    smartMostUsedEntries: List<MostUsedEntry> = emptyList(),
    showFolderSections: Boolean = false,
    showSmartFolderSections: Boolean = false,
    defaultFolderColumns: Int = FolderGridConfig.DEFAULT_COLUMNS,
    defaultFolderRows: Int = FolderGridConfig.DEFAULT_ROWS,
    defaultFolderSortMode: FolderSortMode = FolderSortMode.USER_DEFINED,
    iconSizePercent: Int,
    iconShape: IconShapeOption,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContacts: Map<String, CachedContact>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    initialReorderMode: Boolean = false,
    onReorderModeConsumed: () -> Unit = {},
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onOpenSubfolder: (LauncherFolder) -> Unit = {},
    onStartFolderDrag: (DragPayload, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onEndFolderDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelFolderDrag: () -> Unit,
    onRenameClick: () -> Unit,
    onManageAppsClick: () -> Unit,
    onCreateSubfolderClick: (() -> Unit)? = null,
    onAddExistingSubfolderClick: (() -> Unit)? = null,
    onFolderSettingsClick: () -> Unit = {},
    onUpdateCustomOrder: (List<String>) -> Unit = {},
    onAddWidgetClick: () -> Unit,
    onAddShortcutClick: (() -> Unit)? = null,
    onAddContactClick: (() -> Unit)? = null,
    defaultWidgetPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    onResizeFolderWidget: (folderWidgetId: String, deltaDp: Int) -> Unit,
    onOpenFolderWidgetSettings: (appWidgetId: Int) -> Unit,
    onToggleFolderWidgetPadding: (folderWidgetId: String) -> Unit,
    onMoveFolderWidgetToHome: (folderWidgetId: String) -> Unit,
    onRebindFolderWidget: (FolderWidget) -> Unit,
    onRemoveFolderWidget: (folderWidgetId: String) -> Unit,
    onLinkToggle: () -> Unit,
    onDeleteOrUnlinkClick: () -> Unit,
    onDeleteEverywhereClick: (() -> Unit)? = null,
    onResetMostUsedClick: (() -> Unit)? = null,
    hasNotificationAccess: Boolean = true,
    onPreviewAllNotificationsClick: (() -> Unit)? = null,
    onClearAllNotificationsClick: (() -> Unit)? = null,
    onRequestNotificationAccessClick: (() -> Unit)? = null
) {
    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
    val isEditLocked = launcherState.settings.lockLayoutEditing
    val rawColumns = FolderGridConfig.sanitizeColumns(folder.gridColumns ?: defaultFolderColumns)
    val effectiveColumns = if (rawColumns == FolderGridConfig.AUTO_COLUMNS) {
        launcherState.settings.drawerColumns.coerceIn(FolderGridConfig.MIN_COLUMNS, FolderGridConfig.MAX_COLUMNS)
    } else {
        rawColumns
    }
    val effectiveRows = FolderGridConfig.sanitizeRows(folder.gridRows ?: defaultFolderRows)
    val effectiveSortMode = if (isSmart) {
        when (folder.sortMode ?: defaultFolderSortMode) {
            FolderSortMode.NAME -> FolderSortMode.NAME
            else -> FolderSortMode.USAGE
        }
    } else {
        folder.sortMode ?: defaultFolderSortMode
    }
    val orderedSmartEntries = remember(
        isSmart,
        isNotifSmart,
        folder.appKeys,
        smartMostUsedEntries,
        effectiveSortMode,
        appsByKey,
        pinnedShortcuts
    ) {
        if (!isSmart) {
            emptyList()
        } else if (isNotifSmart) {
            val baseApps = folder.appKeys.mapNotNull { appsByKey[it] }
            val ordered = if (effectiveSortMode == FolderSortMode.NAME) {
                baseApps.sortedBy { it.label.lowercase() }
            } else {
                baseApps
            }
            ordered.map { MostUsedEntry.App(it.key) }
        } else if (effectiveSortMode != FolderSortMode.NAME) {
            smartMostUsedEntries
        } else {
            smartMostUsedEntries.sortedBy { entry ->
                when (entry) {
                    is MostUsedEntry.App -> appsByKey[entry.appKey]?.label.orEmpty().lowercase()
                    is MostUsedEntry.Shortcut -> pinnedShortcuts[entry.shortcutId]?.label.orEmpty().lowercase()
                    is MostUsedEntry.Contact -> entry.contact.displayName.lowercase()
                }
            }
        }
    }
    val effectiveShowSections = when {
        isNotifSmart -> false
        isSmart -> showSmartFolderSections
        else -> folder.showSections ?: showFolderSections
    }

    val resolvedAppIconByPackage = remember(appIconByPackage, appsByKey) {
        appIconByPackage.ifEmpty { appsByKey.values.associate { it.packageName to it.icon } }
    }
    val childFolders = remember(folder.childFolderIds, launcherState.folders) {
        folder.childFolderIds.mapNotNull { launcherState.folders[it] }
    }
    val folderApps = remember(folder.appKeys, appsByKey) {
        folder.appKeys.mapNotNull { appsByKey[it] }
    }
    val folderShortcuts = remember(folder.shortcutIds, pinnedShortcuts) {
        folder.shortcutIds.mapNotNull { pinnedShortcuts[it] }
    }
    val folderContacts = remember(folder.contactLookupKeys, cachedContacts) {
        folder.contactLookupKeys.mapNotNull { cachedContacts[it] }
    }
    val uninstalledRememberedCount = remember(folder.appKeys, appsByKey) {
        if (isSmart) 0 else folder.appKeys.count { it !in appsByKey }
    }

    val baseIconDp = when {
        effectiveColumns >= 6 -> 36.dp
        effectiveColumns == 5 -> 40.dp
        effectiveColumns == 3 -> 52.dp
        else -> 46.dp
    }
    val maxIconDp = when {
        effectiveColumns >= 6 -> 52.dp
        effectiveColumns == 5 -> 60.dp
        else -> 76.dp
    }
    val folderIconSize = (baseIconDp * (iconSizePercent / 100f)).coerceIn(28.dp, maxIconDp)

    var editingWidgetId by remember(folder.id) { mutableStateOf<String?>(null) }
    var overflowMenuExpanded by remember(folder.id) { mutableStateOf(false) }
    var isReordering by remember(folder.id, initialReorderMode) { mutableStateOf(initialReorderMode && !isSmart) }
    var selectedReorderToken by remember(folder.id) { mutableStateOf<String?>(null) }
    if (initialReorderMode) {
        onReorderModeConsumed()
    }

    val nowMillis = remember(folder.id, launcherState.appUsageStats) { System.currentTimeMillis() }

    val sortedUnifiedTiles = remember(
        childFolders,
        folderApps,
        folderShortcuts,
        folderContacts,
        effectiveSortMode,
        folder.customItemOrder,
        launcherState.appUsageStats,
        nowMillis
    ) {
        val raw = buildList<RegularFolderTile> {
            childFolders.forEach { add(RegularFolderTile.SubfolderTile(it)) }
            folderApps.forEach { add(RegularFolderTile.AppTile(it)) }
            folderShortcuts.forEach { add(RegularFolderTile.ShortcutTile(it)) }
            folderContacts.forEach { add(RegularFolderTile.ContactTile(it)) }
        }
        sortFolderTiles(
            tiles = raw,
            sortMode = effectiveSortMode,
            customOrder = folder.customItemOrder,
            launcherState = launcherState,
            nowMillis = nowMillis
        )
    }

    val sortedSubfolders = remember(childFolders, effectiveSortMode, folder.customItemOrder, launcherState.appUsageStats, nowMillis) {
        sortFolderTiles(
            tiles = childFolders.map { RegularFolderTile.SubfolderTile(it) },
            sortMode = effectiveSortMode,
            customOrder = folder.customItemOrder,
            launcherState = launcherState,
            nowMillis = nowMillis
        )
    }
    val sortedApps = remember(folderApps, effectiveSortMode, folder.customItemOrder, launcherState.appUsageStats, nowMillis) {
        sortFolderTiles(
            tiles = folderApps.map { RegularFolderTile.AppTile(it) },
            sortMode = effectiveSortMode,
            customOrder = folder.customItemOrder,
            launcherState = launcherState,
            nowMillis = nowMillis
        )
    }
    val sortedShortcuts = remember(folderShortcuts, effectiveSortMode, folder.customItemOrder, launcherState.appUsageStats, nowMillis) {
        sortFolderTiles(
            tiles = folderShortcuts.map { RegularFolderTile.ShortcutTile(it) },
            sortMode = effectiveSortMode,
            customOrder = folder.customItemOrder,
            launcherState = launcherState,
            nowMillis = nowMillis
        )
    }
    val sortedContacts = remember(folderContacts, effectiveSortMode, folder.customItemOrder, launcherState.appUsageStats, nowMillis) {
        sortFolderTiles(
            tiles = folderContacts.map { RegularFolderTile.ContactTile(it) },
            sortMode = effectiveSortMode,
            customOrder = folder.customItemOrder,
            launcherState = launcherState,
            nowMillis = nowMillis
        )
    }

    val moveOrderToken: (String, Int) -> Unit = { token, delta ->
        val currentTokens = sortedUnifiedTiles.map { it.orderToken }.toMutableList()
        val idx = currentTokens.indexOf(token)
        val target = (idx + delta).coerceIn(0, (currentTokens.size - 1).coerceAtLeast(0))
        if (idx >= 0 && idx != target) {
            val moved = currentTokens.removeAt(idx)
            currentTokens.add(target, moved)
            onUpdateCustomOrder(currentTokens)
        }
    }

    val swapOrMoveTokens: (String, String) -> Unit = { fromToken, toToken ->
        val currentTokens = sortedUnifiedTiles.map { it.orderToken }.toMutableList()
        val fromIdx = currentTokens.indexOf(fromToken)
        val toIdx = currentTokens.indexOf(toToken)
        if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
            val moved = currentTokens.removeAt(fromIdx)
            currentTokens.add(toIdx, moved)
            onUpdateCustomOrder(currentTokens)
        }
    }

    val hasAnyContent = if (isSmart) {
        orderedSmartEntries.isNotEmpty()
    } else {
        folder.widgets.isNotEmpty() || sortedUnifiedTiles.isNotEmpty()
    }

    // Keep modifier node structure constant across drag states so active pointerInput is never cancelled
    val overlayPalette = LocalLauncherPalette.current
    val density = LocalDensity.current
    var measuredTileRowHeightPx by remember(folder.id, effectiveColumns, folderIconSize) { mutableIntStateOf(0) }
    val labelLineHeightDp = with(density) {
        val lh = MaterialTheme.typography.labelSmall.lineHeight
        if (lh.isSp) lh.toDp() else 16.dp
    }
    val exactRowHeightDp = if (measuredTileRowHeightPx > 0) {
        with(density) { measuredTileRowHeightPx.toDp() }
    } else {
        // Exact tile height: 6.dp top + folderIconSize + 5.dp spacer + 1-line label + 6.dp bottom
        folderIconSize + 17.dp + labelLineHeightDp
    }
    val folderContentMaxHeightDp = if (effectiveRows in FolderGridConfig.MIN_ROWS..FolderGridConfig.MAX_ROWS) {
        (exactRowHeightDp * effectiveRows + 10.dp * (effectiveRows - 1)).coerceIn(72.dp, 620.dp)
    } else {
        500.dp
    }
    val folderPopupMaxHeightDp = if (effectiveRows in FolderGridConfig.MIN_ROWS..FolderGridConfig.MAX_ROWS) {
        (folderContentMaxHeightDp + 132.dp).coerceIn(200.dp, 740.dp)
    } else {
        620.dp
    }
    val onFirstRowMeasured: (Int) -> Unit = { h ->
        if (h > 0 && h != measuredTileRowHeightPx) {
            measuredTileRowHeightPx = h
        }
    }
    val folderPopupHeightFraction = if (effectiveRows >= 6) 0.84f else 0.74f

    val folderPopupShape = RoundedCornerShape(24.dp)
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = heldFolderTileKey != null,
        centerOnTouch = true,
        touchPosition = touchPosition,
        isHiddenForDrag = isDraggingOutOfFolder,
        maxPopupWidth = 396.dp,
        maxPopupHeightFraction = folderPopupHeightFraction,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier
                .fillMaxWidth()
                .heightIn(max = folderPopupMaxHeightDp),
            shape = folderPopupShape,
            color = Color.Transparent,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .clip(folderPopupShape)
                    .background(overlayPalette.dialogSurface)
                    .border(1.dp, overlayPalette.borderSubtle, folderPopupShape)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (parentFolderName != null && onNavigateBackToParent != null) {
                        IconButton(
                            onClick = {
                                isReordering = false
                                selectedReorderToken = null
                                onNavigateBackToParent()
                            },
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(overlayPalette.cardSurfaceSubtle)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_up),
                                contentDescription = "Back to $parentFolderName",
                                tint = overlayPalette.textPrimary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(-90f)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (parentFolderName != null) {
                            Text(
                                text = parentFolderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = overlayPalette.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = overlayPalette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (heldFolderTileKey != null && !isDraggingOutOfFolder) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Drag out to move • Release for options",
                                style = MaterialTheme.typography.labelSmall,
                                color = overlayPalette.primary,
                                fontWeight = FontWeight.Medium
                            )
                        } else if (isNotifSmart) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(overlayPalette.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_notifications),
                                    contentDescription = null,
                                    tint = overlayPalette.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Live active notifications",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = overlayPalette.onPrimaryContainer
                                )
                            }
                        } else if (isSmart) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(overlayPalette.warningContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_star),
                                    contentDescription = null,
                                    tint = overlayPalette.tertiary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Recency-weighted • 7-day half-life",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = overlayPalette.warning
                                )
                            }
                        } else if (isLinked) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(overlayPalette.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_link),
                                    contentDescription = null,
                                    tint = overlayPalette.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Linked in Home & Drawer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = overlayPalette.primary
                                )
                            }
                        } else if (uninstalledRememberedCount > 0) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "$uninstalledRememberedCount uninstalled app${if (uninstalledRememberedCount == 1) "" else "s"} remembered",
                                style = MaterialTheme.typography.labelSmall,
                                color = overlayPalette.textMuted
                            )
                        }
                    }

                    if (isNotifSmart && onPreviewAllNotificationsClick != null) {
                        Box(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(overlayPalette.primaryContainer)
                                .clickable {
                                    onDismiss()
                                    onPreviewAllNotificationsClick()
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Preview all",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = overlayPalette.onPrimaryContainer
                            )
                        }
                    }

                    Box {
                        val palette = LocalLauncherPalette.current
                        IconButton(
                            onClick = { overflowMenuExpanded = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = stringResource(R.string.more_options),
                                tint = palette.textSecondary
                            )
                        }

                        DropdownMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false }
                        ) {
                            if (isNotifSmart && onPreviewAllNotificationsClick != null) {
                                DropdownMenuItem(
                                    text = { Text("Preview all notifications") },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_notifications),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onDismiss()
                                        onPreviewAllNotificationsClick()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Folder settings") },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_settings),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    isReordering = false
                                    selectedReorderToken = null
                                    onFolderSettingsClick()
                                }
                            )

                            if (!isSmart && !isEditLocked) {
                                if (sortedUnifiedTiles.size >= 2) {
                                    DropdownMenuItem(
                                        text = { Text(if (isReordering) "Finish reordering" else "Reorder items") },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(if (isReordering) R.drawable.ic_check else R.drawable.ic_drag_handle),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            isReordering = !isReordering
                                            selectedReorderToken = null
                                        }
                                    )
                                }
                                HorizontalDivider(color = palette.divider)
                                DropdownMenuItem(
                                    text = { Text("Add / manage apps") },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_add),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onManageAppsClick()
                                    }
                                )
                                if (onCreateSubfolderClick != null) {
                                    DropdownMenuItem(
                                        text = { Text("Create subfolder") },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_folder),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onCreateSubfolderClick()
                                        }
                                    )
                                }
                                if (onAddExistingSubfolderClick != null) {
                                    DropdownMenuItem(
                                        text = { Text("Add existing folder") },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_folder),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onAddExistingSubfolderClick()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.add_widget_to_folder)) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_widgets),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onAddWidgetClick()
                                    }
                                )
                                if (onAddShortcutClick != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.add_shortcut)) },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_shortcut),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onAddShortcutClick()
                                        }
                                    )
                                }
                                if (onAddContactClick != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.add_contact)) },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_person),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onAddContactClick()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Rename folder") },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_edit),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onRenameClick()
                                    }
                                )
                                HorizontalDivider(color = palette.divider)
                            }

                            if (!isEditLocked && !isLinked) {
                                val linkLabel = if (location == FolderLocation.DRAWER) {
                                    if (isSmart) "Pin to Home" else "Link to Home"
                                } else {
                                    if (isSmart) "Show in Drawer" else "Link to Drawer"
                                }
                                val linkIcon = when {
                                    !isSmart -> R.drawable.ic_link
                                    location == FolderLocation.DRAWER -> R.drawable.ic_home
                                    else -> R.drawable.ic_apps
                                }
                                DropdownMenuItem(
                                    text = { Text(linkLabel) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(linkIcon),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onLinkToggle()
                                    }
                                )
                            }

                            if (!isEditLocked && (isLinked || isSmart)) {
                                val unlinkLabel = if (location == FolderLocation.HOME) {
                                    if (isSmart) "Remove from Home" else "Unlink from Home"
                                } else {
                                    if (isSmart) "Hide in Drawer" else "Unlink from Drawer"
                                }
                                DropdownMenuItem(
                                    text = { Text(unlinkLabel, color = palette.danger) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_close),
                                            contentDescription = null,
                                            tint = palette.danger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onDeleteOrUnlinkClick()
                                    }
                                )
                            }

                            if (isNotifSmart && onClearAllNotificationsClick != null && hasAnyContent) {
                                DropdownMenuItem(
                                    text = { Text("Clear all notifications", color = palette.danger) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_delete),
                                            contentDescription = null,
                                            tint = palette.danger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onClearAllNotificationsClick()
                                    }
                                )
                            } else if (isSmart && !isNotifSmart && onResetMostUsedClick != null && hasAnyContent) {
                                DropdownMenuItem(
                                    text = { Text("Reset most-used history", color = palette.danger) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_delete),
                                            contentDescription = null,
                                            tint = palette.danger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onResetMostUsedClick()
                                    }
                                )
                            } else if (!isSmart && !isEditLocked) {
                                val deleteAction = if (!isLinked) onDeleteOrUnlinkClick else onDeleteEverywhereClick
                                if (deleteAction != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (isLinked) "Delete folder everywhere" else "Delete folder",
                                                color = palette.danger
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_delete),
                                                contentDescription = null,
                                                tint = palette.danger,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            deleteAction()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (isReordering && !isSmart) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(overlayPalette.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (selectedReorderToken == null) {
                                "Tap an item, then tap target or ◀ ▶"
                            } else {
                                "Move item with ◀ ▶ or tap destination"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = overlayPalette.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                            maxLines = 2
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selectedReorderToken != null) {
                                IconButton(
                                    onClick = { selectedReorderToken?.let { moveOrderToken(it, -1) } },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = "Move earlier",
                                        tint = overlayPalette.onPrimaryContainer,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .rotate(-90f)
                                    )
                                }
                                IconButton(
                                    onClick = { selectedReorderToken?.let { moveOrderToken(it, +1) } },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = "Move later",
                                        tint = overlayPalette.onPrimaryContainer,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .rotate(90f)
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    isReordering = false
                                    selectedReorderToken = null
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Done", style = MaterialTheme.typography.labelMedium, color = overlayPalette.primary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!hasAnyContent) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isNotifSmart) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (!hasNotificationAccess) {
                                        "Enable Notification Access to see apps with active notifications here."
                                    } else {
                                        "No active notifications right now."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = overlayPalette.textMuted
                                )
                                if (!hasNotificationAccess && onRequestNotificationAccessClick != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onRequestNotificationAccessClick()
                                        }
                                    ) {
                                        Text("Enable Notification Access")
                                    }
                                }
                            }
                        } else if (isSmart) {
                            Text(
                                text = "Launch apps, shortcuts, or contacts and your most-used ones will appear here automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = overlayPalette.textMuted
                            )
                        } else {
                            if (!isEditLocked) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    TextButton(onClick = onManageAppsClick) {
                                        Text("Add apps to folder")
                                    }
                                    if (onCreateSubfolderClick != null) {
                                        TextButton(onClick = onCreateSubfolderClick) {
                                            Text("Create subfolder")
                                        }
                                    }
                                    TextButton(onClick = onAddWidgetClick) {
                                        Text("Add widget to folder")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = folderContentMaxHeightDp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isSmart) {
                            if (effectiveShowSections) {
                                val smartApps = remember(orderedSmartEntries) {
                                    orderedSmartEntries.filterIsInstance<MostUsedEntry.App>()
                                }
                                val smartShortcuts = remember(orderedSmartEntries) {
                                    orderedSmartEntries.filterIsInstance<MostUsedEntry.Shortcut>()
                                }
                                val smartContacts = remember(orderedSmartEntries) {
                                    orderedSmartEntries.filterIsInstance<MostUsedEntry.Contact>()
                                }
                                val sections = buildList<Triple<String, Color, List<MostUsedEntry>>> {
                                    if (smartApps.isNotEmpty()) add(Triple("Apps", overlayPalette.primary, smartApps))
                                    if (smartShortcuts.isNotEmpty()) add(Triple("Shortcuts", overlayPalette.tertiary, smartShortcuts))
                                    if (smartContacts.isNotEmpty()) add(Triple("Contacts", overlayPalette.secondary, smartContacts))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    sections.forEachIndexed { idx, (sectionTitle, accentColor, sectionEntries) ->
                                        if (idx > 0) {
                                            HorizontalDivider(color = overlayPalette.divider)
                                        }
                                        Text(
                                            text = sectionTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accentColor,
                                            modifier = Modifier.padding(start = 2.dp)
                                        )
                                        SmartFolderEntriesGrid(
                                            entries = sectionEntries,
                                            columns = effectiveColumns,
                                            folderId = folder.id,
                                            location = location,
                                            heldFolderTileKey = heldFolderTileKey,
                                            folderIconSize = folderIconSize,
                                            iconShape = iconShape,
                                            appsByKey = appsByKey,
                                            appIconByPackage = resolvedAppIconByPackage,
                                            pinnedShortcuts = pinnedShortcuts,
                                            shortcutIcons = shortcutIcons,
                                            cachedContactPhotos = cachedContactPhotos,
                                            onDismiss = onDismiss,
                                            onLaunchApp = onLaunchApp,
                                            onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                            onOpenContact = onOpenContact,
                                            onStartFolderDrag = onStartFolderDrag,
                                            onFolderDragDelta = onFolderDragDelta,
                                            onEndFolderDrag = onEndFolderDrag,
                                            onCancelFolderDrag = onCancelFolderDrag,
                                            onMeasureFirstRowHeight = onFirstRowMeasured
                                        )
                                    }
                                }
                            } else {
                                SmartFolderEntriesGrid(
                                    entries = orderedSmartEntries,
                                    columns = effectiveColumns,
                                    folderId = folder.id,
                                    location = location,
                                    heldFolderTileKey = heldFolderTileKey,
                                    folderIconSize = folderIconSize,
                                    iconShape = iconShape,
                                    appsByKey = appsByKey,
                                    appIconByPackage = resolvedAppIconByPackage,
                                    pinnedShortcuts = pinnedShortcuts,
                                    shortcutIcons = shortcutIcons,
                                    cachedContactPhotos = cachedContactPhotos,
                                    onDismiss = onDismiss,
                                    onLaunchApp = onLaunchApp,
                                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                    onOpenContact = onOpenContact,
                                    onStartFolderDrag = onStartFolderDrag,
                                    onFolderDragDelta = onFolderDragDelta,
                                    onEndFolderDrag = onEndFolderDrag,
                                    onCancelFolderDrag = onCancelFolderDrag,
                                            onMeasureFirstRowHeight = onFirstRowMeasured
                                )
                            }
                        } else {
                            // Live widgets inside this folder
                            if (folder.widgets.isNotEmpty()) {
                                if (effectiveShowSections) {
                                    Text(
                                        text = "Widgets",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = overlayPalette.primary,
                                        modifier = Modifier.padding(start = 2.dp)
                                    )
                                }
                                folder.widgets.forEach { fw ->
                                    key(fw.id) {
                                        FolderWidgetCard(
                                            folderWidget = fw,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager,
                                            isEditing = editingWidgetId == fw.id,
                                            paddingDp = when (fw.removePadding) {
                                                true -> 0
                                                false -> defaultWidgetPaddingDp.takeIf { it > 0 } ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                                                null -> defaultWidgetPaddingDp
                                            },
                                            onLongPress = { editingWidgetId = fw.id },
                                            onFinishEdit = { editingWidgetId = null },
                                            onResizeDeltaDp = { delta ->
                                                onResizeFolderWidget(fw.id, delta)
                                            },
                                            onWidgetSettingsClick = {
                                                editingWidgetId = null
                                                onOpenFolderWidgetSettings(fw.appWidgetId)
                                            },
                                            onToggleRemovePadding = {
                                                onToggleFolderWidgetPadding(fw.id)
                                            },
                                            onMoveToHome = {
                                                editingWidgetId = null
                                                onMoveFolderWidgetToHome(fw.id)
                                            },
                                            onRebindWidgetClick = { onRebindFolderWidget(fw) },
                                            onRemove = {
                                                if (editingWidgetId == fw.id) editingWidgetId = null
                                                onRemoveFolderWidget(fw.id)
                                            }
                                        )
                                    }
                                }
                                Text(
                                    text = "Long-press a folder widget to resize, move to Home, or remove",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = overlayPalette.textHint
                                )
                                if (effectiveShowSections && sortedUnifiedTiles.isNotEmpty()) {
                                    HorizontalDivider(color = overlayPalette.divider)
                                }
                            }

                            if (sortedUnifiedTiles.isNotEmpty()) {
                                val handleTileTapInReorder: (String) -> Unit = { tappedToken ->
                                    val prev = selectedReorderToken
                                    when {
                                        prev == null -> selectedReorderToken = tappedToken
                                        prev == tappedToken -> selectedReorderToken = null
                                        else -> {
                                            swapOrMoveTokens(prev, tappedToken)
                                            selectedReorderToken = null
                                        }
                                    }
                                }

                                if (effectiveShowSections && !isReordering) {
                                    val tileSections = buildList<Triple<String, Color, List<RegularFolderTile>>> {
                                        if (sortedSubfolders.isNotEmpty()) {
                                            add(Triple("Folders", overlayPalette.primary, sortedSubfolders))
                                        }
                                        if (sortedApps.isNotEmpty()) {
                                            add(Triple("Apps", overlayPalette.primary, sortedApps))
                                        }
                                        if (sortedShortcuts.isNotEmpty()) {
                                            add(Triple("Shortcuts", overlayPalette.tertiary, sortedShortcuts))
                                        }
                                        if (sortedContacts.isNotEmpty()) {
                                            add(Triple("Contacts", overlayPalette.secondary, sortedContacts))
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        tileSections.forEachIndexed { idx, (sectionTitle, accentColor, sectionTiles) ->
                                            if (idx > 0) {
                                                HorizontalDivider(color = overlayPalette.divider)
                                            }
                                            Text(
                                                text = sectionTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accentColor,
                                                modifier = Modifier.padding(start = 2.dp)
                                            )
                                            RegularFolderTilesGrid(
                                                tiles = sectionTiles,
                                                columns = effectiveColumns,
                                                folderId = folder.id,
                                                launcherState = launcherState,
                                                location = location,
                                                heldFolderTileKey = heldFolderTileKey,
                                                isReordering = false,
                                                selectedReorderToken = null,
                                                onReorderTileTap = {},
                                                folderIconSize = folderIconSize,
                                                iconShape = iconShape,
                                                appsByKey = appsByKey,
                                                appIconByPackage = resolvedAppIconByPackage,
                                                pinnedShortcuts = pinnedShortcuts,
                                                shortcutIcons = shortcutIcons,
                                                cachedContacts = cachedContacts,
                                                cachedContactPhotos = cachedContactPhotos,
                                                onDismiss = onDismiss,
                                                onLaunchApp = onLaunchApp,
                                                onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                                onOpenContact = onOpenContact,
                                                onOpenSubfolder = onOpenSubfolder,
                                                onStartFolderDrag = onStartFolderDrag,
                                                onFolderDragDelta = onFolderDragDelta,
                                                onEndFolderDrag = onEndFolderDrag,
                                                onCancelFolderDrag = onCancelFolderDrag,
                                            onMeasureFirstRowHeight = onFirstRowMeasured
                                            )
                                        }
                                    }
                                } else {
                                    RegularFolderTilesGrid(
                                        tiles = sortedUnifiedTiles,
                                        columns = effectiveColumns,
                                        folderId = folder.id,
                                        launcherState = launcherState,
                                        location = location,
                                        heldFolderTileKey = heldFolderTileKey,
                                        isReordering = isReordering,
                                        selectedReorderToken = selectedReorderToken,
                                        onReorderTileTap = handleTileTapInReorder,
                                        folderIconSize = folderIconSize,
                                        iconShape = iconShape,
                                        appsByKey = appsByKey,
                                        appIconByPackage = resolvedAppIconByPackage,
                                        pinnedShortcuts = pinnedShortcuts,
                                        shortcutIcons = shortcutIcons,
                                        cachedContacts = cachedContacts,
                                        cachedContactPhotos = cachedContactPhotos,
                                        onDismiss = onDismiss,
                                        onLaunchApp = onLaunchApp,
                                        onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                        onOpenContact = onOpenContact,
                                        onOpenSubfolder = onOpenSubfolder,
                                        onStartFolderDrag = onStartFolderDrag,
                                        onFolderDragDelta = onFolderDragDelta,
                                        onEndFolderDrag = onEndFolderDrag,
                                        onCancelFolderDrag = onCancelFolderDrag,
                                            onMeasureFirstRowHeight = onFirstRowMeasured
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

private sealed interface RegularFolderTile {
    val orderToken: String
    val sortLabel: String

    data class SubfolderTile(val subfolder: LauncherFolder) : RegularFolderTile {
        override val orderToken: String get() = FolderItemOrderKeys.forFolder(subfolder.id)
        override val sortLabel: String get() = subfolder.name
    }

    data class AppTile(val app: AppInfo) : RegularFolderTile {
        override val orderToken: String get() = FolderItemOrderKeys.forApp(app.key)
        override val sortLabel: String get() = app.label
    }

    data class ShortcutTile(val shortcut: PinnedShortcut) : RegularFolderTile {
        override val orderToken: String get() = FolderItemOrderKeys.forShortcut(shortcut.id)
        override val sortLabel: String get() = shortcut.label
    }

    data class ContactTile(val contact: CachedContact) : RegularFolderTile {
        override val orderToken: String get() = FolderItemOrderKeys.forContact(contact.lookupKey)
        override val sortLabel: String get() = contact.displayName
    }
}

private fun sortFolderTiles(
    tiles: List<RegularFolderTile>,
    sortMode: FolderSortMode,
    customOrder: List<String>,
    launcherState: LauncherState,
    nowMillis: Long
): List<RegularFolderTile> {
    if (tiles.size <= 1) return tiles
    return when (sortMode) {
        FolderSortMode.NAME -> tiles.sortedBy { it.sortLabel.lowercase() }
        FolderSortMode.USAGE -> {
            val stats: Map<String, AppUsageStats> = launcherState.appUsageStats
            tiles.sortedWith(
                compareByDescending<RegularFolderTile> { tile ->
                    when (tile) {
                        is RegularFolderTile.SubfolderTile -> launcherState.folderUsageScoreRecursive(tile.subfolder.id, nowMillis)
                        is RegularFolderTile.AppTile -> stats[tile.app.key]?.effectiveScore(nowMillis) ?: 0.0
                        is RegularFolderTile.ShortcutTile -> stats[MostUsedKeys.forShortcut(tile.shortcut.id)]?.effectiveScore(nowMillis) ?: 0.0
                        is RegularFolderTile.ContactTile -> stats[MostUsedKeys.forContact(tile.contact.lookupKey)]?.effectiveScore(nowMillis) ?: 0.0
                    }
                }.thenBy { it.sortLabel.lowercase() }
            )
        }
        FolderSortMode.USER_DEFINED -> {
            if (customOrder.isEmpty()) {
                tiles
            } else {
                val indexMap = customOrder.withIndex().associate { (i, tok) -> tok to i }
                tiles.withIndex()
                    .sortedWith(
                        compareBy<IndexedValue<RegularFolderTile>> { indexMap[it.value.orderToken] ?: Int.MAX_VALUE }
                            .thenBy { it.index }
                    )
                    .map { it.value }
            }
        }
    }
}

@Composable
private fun RegularFolderTilesGrid(
    tiles: List<RegularFolderTile>,
    columns: Int,
    folderId: String,
    launcherState: LauncherState,
    location: FolderLocation,
    heldFolderTileKey: String?,
    isReordering: Boolean,
    selectedReorderToken: String?,
    onReorderTileTap: (String) -> Unit,
    folderIconSize: Dp,
    iconShape: IconShapeOption,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContacts: Map<String, CachedContact>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onOpenSubfolder: (LauncherFolder) -> Unit,
    onStartFolderDrag: (DragPayload, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onEndFolderDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelFolderDrag: () -> Unit,
    onMeasureFirstRowHeight: ((Int) -> Unit)? = null
) {
    val safeCols = columns.coerceIn(FolderGridConfig.MIN_COLUMNS, FolderGridConfig.MAX_COLUMNS)
    val rows = remember(tiles, safeCols) { tiles.chunked(safeCols) }
    val rowGap = if (safeCols >= 5) 4.dp else 8.dp
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEachIndexed { rowIndex, rowTiles ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (rowIndex == 0 && onMeasureFirstRowHeight != null) {
                            Modifier.onSizeChanged { onMeasureFirstRowHeight(it.height) }
                        } else {
                            Modifier
                        }
                    ),
                horizontalArrangement = Arrangement.spacedBy(rowGap)
            ) {
                rowTiles.forEach { tile ->
                    val isReorderSelected = isReordering && selectedReorderToken == tile.orderToken
                    when (tile) {
                        is RegularFolderTile.SubfolderTile -> {
                            val sub = tile.subfolder
                            val tileKey = "folder_sub:$folderId:${sub.id}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderSubfolder(
                                    parentFolderId = folderId,
                                    childFolderId = sub.id,
                                    fromLocation = location
                                ),
                                isHeld = heldFolderTileKey == tileKey || isReorderSelected,
                                enableDrag = !isReordering,
                                onClick = {
                                    if (isReordering) {
                                        onReorderTileTap(tile.orderToken)
                                    } else {
                                        onOpenSubfolder(sub)
                                    }
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                FolderPreviewIcon(
                                    folder = sub,
                                    appsByKey = appsByKey,
                                    isLinked = launcherState.isFolderLinked(sub.id),
                                    size = folderIconSize,
                                    iconShape = iconShape,
                                    pinnedShortcuts = pinnedShortcuts,
                                    shortcutIcons = shortcutIcons,
                                    cachedContacts = cachedContacts,
                                    cachedContactPhotos = cachedContactPhotos,
                                    allFolders = launcherState.folders,
                                    showNotificationBadge = true
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(sub.name)
                            }
                        }

                        is RegularFolderTile.AppTile -> {
                            val app = tile.app
                            val tileKey = "folder_app:$folderId:${app.key}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderApp(
                                    folderId = folderId,
                                    appKey = app.key,
                                    fromLocation = location,
                                    isSmartFolder = false
                                ),
                                isHeld = heldFolderTileKey == tileKey || isReorderSelected,
                                enableDrag = !isReordering,
                                onClick = {
                                    if (isReordering) {
                                        onReorderTileTap(tile.orderToken)
                                    } else {
                                        onDismiss()
                                        onLaunchApp(app)
                                    }
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                AppIconImage(app = app, size = folderIconSize, iconShape = iconShape, showNotificationBadge = true)
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(app.label)
                            }
                        }

                        is RegularFolderTile.ShortcutTile -> {
                            val sc = tile.shortcut
                            val parentIcon = appIconByPackage[sc.packageName]
                            val tileKey = "folder_sc:$folderId:${sc.id}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderShortcut(
                                    folderId = folderId,
                                    shortcutId = sc.id,
                                    fromLocation = location,
                                    isSmartFolder = false
                                ),
                                isHeld = heldFolderTileKey == tileKey || isReorderSelected,
                                enableDrag = !isReordering,
                                onClick = {
                                    if (isReordering) {
                                        onReorderTileTap(tile.orderToken)
                                    } else {
                                        onDismiss()
                                        onLaunchPinnedShortcut(sc)
                                    }
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                PinnedShortcutIcon(
                                    shortcut = sc,
                                    icon = shortcutIcons[sc.id],
                                    parentAppIcon = parentIcon,
                                    size = folderIconSize,
                                    iconShape = iconShape
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(sc.label)
                            }
                        }

                        is RegularFolderTile.ContactTile -> {
                            val contact = tile.contact
                            val tileKey = "folder_contact:$folderId:${contact.lookupKey}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderContact(
                                    folderId = folderId,
                                    lookupKey = contact.lookupKey,
                                    fromLocation = location,
                                    isSmartFolder = false
                                ),
                                isHeld = heldFolderTileKey == tileKey || isReorderSelected,
                                enableDrag = !isReordering,
                                onClick = {
                                    if (isReordering) {
                                        onReorderTileTap(tile.orderToken)
                                    } else {
                                        onDismiss()
                                        onOpenContact(contact)
                                    }
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = folderIconSize,
                                    iconShape = iconShape
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(contact.displayName)
                            }
                        }
                    }
                }
                repeat(safeCols - rowTiles.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SmartFolderEntriesGrid(
    entries: List<MostUsedEntry>,
    columns: Int,
    folderId: String,
    location: FolderLocation,
    heldFolderTileKey: String?,
    folderIconSize: Dp,
    iconShape: IconShapeOption,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onStartFolderDrag: (DragPayload, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onEndFolderDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelFolderDrag: () -> Unit,
    onMeasureFirstRowHeight: ((Int) -> Unit)? = null
) {
    val safeCols = columns.coerceIn(FolderGridConfig.MIN_COLUMNS, FolderGridConfig.MAX_COLUMNS)
    val rankedRows = remember(entries, safeCols) { entries.chunked(safeCols) }
    val rowGap = if (safeCols >= 5) 4.dp else 8.dp
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rankedRows.forEachIndexed { rowIndex, rowEntries ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (rowIndex == 0 && onMeasureFirstRowHeight != null) {
                            Modifier.onSizeChanged { onMeasureFirstRowHeight(it.height) }
                        } else {
                            Modifier
                        }
                    ),
                horizontalArrangement = Arrangement.spacedBy(rowGap)
            ) {
                rowEntries.forEach { entry ->
                    when (entry) {
                        is MostUsedEntry.App -> {
                            val app = appsByKey[entry.appKey]
                            if (app != null) {
                                val tileKey = "folder_app:$folderId:${app.key}"
                                DraggableFolderTile(
                                    tileKey = tileKey,
                                    payload = DragPayload.FolderApp(
                                        folderId = folderId,
                                        appKey = app.key,
                                        fromLocation = location,
                                        isSmartFolder = true
                                    ),
                                    isHeld = heldFolderTileKey == tileKey,
                                    onClick = {
                                        onDismiss()
                                        onLaunchApp(app)
                                    },
                                    onStartDrag = onStartFolderDrag,
                                    onDragDelta = onFolderDragDelta,
                                    onEndDrag = onEndFolderDrag,
                                    onCancelDrag = onCancelFolderDrag,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AppIconImage(app = app, size = folderIconSize, iconShape = iconShape, showNotificationBadge = true)
                                    Spacer(modifier = Modifier.height(5.dp))
                                    GridTileLabel(app.label)
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        is MostUsedEntry.Shortcut -> {
                            val sc = pinnedShortcuts[entry.shortcutId]
                            if (sc != null) {
                                val parentIcon = appIconByPackage[sc.packageName]
                                val tileKey = "folder_sc:$folderId:${sc.id}"
                                DraggableFolderTile(
                                    tileKey = tileKey,
                                    payload = DragPayload.FolderShortcut(
                                        folderId = folderId,
                                        shortcutId = sc.id,
                                        fromLocation = location,
                                        isSmartFolder = true
                                    ),
                                    isHeld = heldFolderTileKey == tileKey,
                                    onClick = {
                                        onDismiss()
                                        onLaunchPinnedShortcut(sc)
                                    },
                                    onStartDrag = onStartFolderDrag,
                                    onDragDelta = onFolderDragDelta,
                                    onEndDrag = onEndFolderDrag,
                                    onCancelDrag = onCancelFolderDrag,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    PinnedShortcutIcon(
                                        shortcut = sc,
                                        icon = shortcutIcons[sc.id],
                                        parentAppIcon = parentIcon,
                                        size = folderIconSize,
                                        iconShape = iconShape
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    GridTileLabel(sc.label)
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        is MostUsedEntry.Contact -> {
                            val contact = entry.contact
                            val tileKey = "folder_contact:$folderId:${contact.lookupKey}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderContact(
                                    folderId = folderId,
                                    lookupKey = contact.lookupKey,
                                    fromLocation = location,
                                    isSmartFolder = true
                                ),
                                isHeld = heldFolderTileKey == tileKey,
                                onClick = {
                                    onDismiss()
                                    onOpenContact(contact)
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = folderIconSize,
                                    iconShape = iconShape
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(contact.displayName)
                            }
                        }
                    }
                }
                repeat(safeCols - rowEntries.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private class FolderTilePositionHolder {
    var rootPosition: Offset = Offset.Zero
    var tileCoords: LayoutCoordinates? = null
}

@Composable
private fun DraggableFolderTile(
    tileKey: String,
    payload: DragPayload,
    isHeld: Boolean,
    enableDrag: Boolean = true,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalLauncherPalette.current
    val dragSlopPx = with(LocalDensity.current) { 7.dp.toPx() }
    val posHolder = remember(tileKey) { FolderTilePositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStart by rememberUpdatedState(onStartDrag)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onEndDrag)
    val latestCancel by rememberUpdatedState(onCancelDrag)

    Column(
        modifier = modifier
            .onGloballyPositioned { coords ->
                posHolder.tileCoords = coords
                posHolder.rootPosition = coords.positionInRoot()
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (isHeld) palette.primaryContainer.copy(alpha = 0.7f) else Color.Transparent)
            .border(
                width = if (isHeld) 1.5.dp else 0.dp,
                color = if (isHeld) palette.primary else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .then(
                if (enableDrag) {
                    Modifier.pointerInput(tileKey) {
                        var movedDistance = 0f
                        detectDragGesturesAfterLongPress(
                            onDragStart = { localOffset ->
                                movedDistance = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val startRoot = posHolder.tileCoords
                                    ?.takeIf { it.isAttached }
                                    ?.localToRoot(localOffset)
                                    ?: (posHolder.rootPosition + localOffset)
                                latestStart(latestPayload, startRoot)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                movedDistance += dragAmount.getDistance()
                                latestDelta(dragAmount)
                            },
                            onDragEnd = {
                                latestEnd(movedDistance < dragSlopPx)
                            },
                            onDragCancel = {
                                latestCancel()
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
            .padding(vertical = 6.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}

@Composable
fun CreateOrEditFolderAppsDialog(
    title: String,
    initialName: String?,
    allApps: List<AppInfo>,
    initialSelectedKeys: Set<String>,
    rememberedAppLabels: Map<String, String> = emptyMap(),
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (folderName: String, selectedAppKeys: List<String>) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var folderName by remember { mutableStateOf(initialName ?: "") }
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(initialSelectedKeys) }
    val installedKeys = remember(allApps) { allApps.mapTo(HashSet()) { it.key } }
    val preservedUninstalled = remember(selected, installedKeys) {
        selected.filter { it !in installedKeys }
    }

    val filtered = remember(allApps, search) {
        val q = search.trim()
        if (q.isEmpty()) {
            allApps
        } else {
            allApps
                .mapNotNull { app ->
                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                    if (rank >= 0) rank to app else null
                }
                .sortedWith(compareBy<Pair<Int, AppInfo>> { it.first }.thenBy { it.second.label.lowercase() })
                .map { it.second }
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.84f
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )

                if (initialName != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Folder name") },
                        placeholder = { Text("e.g. Social, Work, Tools") }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Filter apps…") }
                )

                if (preservedUninstalled.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val namesPreview = preservedUninstalled
                        .take(3)
                        .joinToString(", ") { k -> rememberedAppLabels[k] ?: k.substringBefore('/') }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.cardSurfaceSubtle)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${preservedUninstalled.size} uninstalled remembered ($namesPreview)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { selected = selected - preservedUninstalled.toSet() },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(24.dp)
                        ) {
                            Text("Forget", style = MaterialTheme.typography.labelSmall, color = palette.danger)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filtered, key = { it.key }) { app ->
                        val isChecked = app.key in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selected = if (isChecked) selected - app.key else selected + app.key
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + app.key else selected - app.key
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AppIconImage(app = app, size = 34.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val installedSelectedCount = selected.count { it in installedKeys }
                    Text(
                        text = if (preservedUninstalled.isNotEmpty()) {
                            "$installedSelectedCount selected (+${preservedUninstalled.size} uninstalled)"
                        } else {
                            "$installedSelectedCount selected"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                    Row {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel))
                        }
                        TextButton(
                            onClick = {
                                val orderedInstalled = allApps
                                    .filter { it.key in selected }
                                    .map { it.key }
                                // Preserve remembered uninstalled app keys so editing a folder never erases them
                                val finalKeys = (orderedInstalled + preservedUninstalled).distinct()
                                onConfirm(folderName.trim().ifEmpty { "Folder" }, finalKeys)
                            }
                        ) {
                            Text(confirmLabel)
                        }
                    }
                }
            }
    }
}

@Composable
fun RenameFolderDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    val palette = LocalLauncherPalette.current

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.44f
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(
                text = "Rename folder",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                TextButton(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isNotEmpty()) onConfirm(trimmed)
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

@Composable
fun FolderOptionsOverlay(
    folder: LauncherFolder,
    location: FolderLocation,
    isLinked: Boolean,
    parentFolderName: String? = null,
    isPointerStillDown: Boolean,
    anchorRect: Rect? = null,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onFolderSettings: (() -> Unit)? = null,
    onCreateSubfolder: (() -> Unit)? = null,
    onMoveToFolder: (() -> Unit)? = null,
    onRemoveFromParentFolder: (() -> Unit)? = null,
    onAddWidget: () -> Unit,
    onAddShortcut: (() -> Unit)? = null,
    onAddContact: (() -> Unit)? = null,
    onRename: () -> Unit,
    onManageApps: () -> Unit,
    onLinkToOther: () -> Unit,
    onUnlinkCurrent: () -> Unit,
    onDeleteEverywhere: () -> Unit,
    onResetMostUsed: (() -> Unit)? = null,
    onPreviewAllNotifications: (() -> Unit)? = null,
    onClearAllNotifications: (() -> Unit)? = null,
    isHiddenInDrawer: Boolean = false,
    onToggleHideInDrawer: (() -> Unit)? = null,
    onRemoveFromRecentSearches: (() -> Unit)? = null,
    isEditLocked: Boolean = false
) {
    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)

    val palette = LocalLauncherPalette.current
    val popupShape = RoundedCornerShape(22.dp)
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        maxPopupWidth = 304.dp,
        maxPopupHeightFraction = 0.68f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier.fillMaxWidth(),
            shape = popupShape,
            color = Color.Transparent,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .clip(popupShape)
                    .background(palette.dialogSurface)
                    .border(1.dp, palette.borderSubtle, popupShape)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitleText = when {
                    isPointerStillDown -> "Lift to select • Drag to move"
                    parentFolderName != null -> "Subfolder inside $parentFolderName"
                    isNotifSmart -> "Live apps with active notifications"
                    isSmart -> "Recency-weighted • 7-day half-life"
                    isLinked -> "Linked between Drawer & Home"
                    else -> null
                }
                if (subtitleText != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSmart && !isNotifSmart && !isPointerStillDown) palette.warning else palette.primary
                    )
                }

                if (!isSmart && !isEditLocked) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.cardSurfaceSubtle)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        QuickIconAction(
                            iconRes = R.drawable.ic_apps,
                            label = "Apps",
                            tint = palette.primary,
                            onClick = {
                                onDismiss()
                                onManageApps()
                            }
                        )
                        if (onAddShortcut != null) {
                            QuickIconAction(
                                iconRes = R.drawable.ic_shortcut,
                                label = "Shortcuts",
                                tint = palette.tertiary,
                                onClick = {
                                    onDismiss()
                                    onAddShortcut()
                                }
                            )
                        }
                        QuickIconAction(
                            iconRes = R.drawable.ic_widgets,
                            label = "Widgets",
                            tint = palette.secondary,
                            onClick = {
                                onDismiss()
                                onAddWidget()
                            }
                        )
                        if (onAddContact != null) {
                            QuickIconAction(
                                iconRes = R.drawable.ic_person,
                                label = "Contact",
                                onClick = {
                                    onDismiss()
                                    onAddContact()
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                ActionMenuRow(R.drawable.ic_folder, "Open folder") { onDismiss(); onOpen() }
                if (isNotifSmart && onPreviewAllNotifications != null) {
                    ActionMenuRow(R.drawable.ic_notifications, "Preview all notifications") {
                        onDismiss()
                        onPreviewAllNotifications()
                    }
                }
                if (onFolderSettings != null) {
                    ActionMenuRow(R.drawable.ic_settings, "Folder settings") { onDismiss(); onFolderSettings() }
                }
                if (!isSmart && !isEditLocked) {
                    ActionMenuRow(R.drawable.ic_edit, "Rename folder") { onDismiss(); onRename() }
                    if (onCreateSubfolder != null) {
                        ActionMenuRow(R.drawable.ic_folder, "Create subfolder") { onDismiss(); onCreateSubfolder() }
                    }
                    if (onMoveToFolder != null) {
                        ActionMenuRow(R.drawable.ic_folder, "Nest inside another folder") { onDismiss(); onMoveToFolder() }
                    }
                }
                if (!isEditLocked && onRemoveFromParentFolder != null && parentFolderName != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_close,
                        label = "Remove from $parentFolderName",
                        tint = palette.warning
                    ) {
                        onDismiss()
                        onRemoveFromParentFolder()
                    }
                }
                if (!isEditLocked && parentFolderName == null) {
                    if (!isLinked) {
                        val linkLabel = if (location == FolderLocation.DRAWER) {
                            if (isSmart) "Pin to Home Screen" else "Link to Home Screen"
                        } else {
                            if (isSmart) "Show in App Drawer" else "Link to App Drawer"
                        }
                        val linkIcon = when {
                            !isSmart -> R.drawable.ic_link
                            location == FolderLocation.DRAWER -> R.drawable.ic_home
                            else -> R.drawable.ic_apps
                        }
                        ActionMenuRow(linkIcon, linkLabel) { onDismiss(); onLinkToOther() }
                    } else {
                        val unlinkLabel = if (location == FolderLocation.HOME) {
                            if (isSmart) "Remove from Home" else "Unlink from Home (keep in Drawer)"
                        } else {
                            if (isSmart) "Hide in App Drawer" else "Unlink from Drawer (keep on Home)"
                        }
                        ActionMenuRow(R.drawable.ic_close, unlinkLabel) { onDismiss(); onUnlinkCurrent() }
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
                if (isNotifSmart && onClearAllNotifications != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = "Clear all notifications",
                        tint = palette.danger
                    ) {
                        onDismiss()
                        onClearAllNotifications()
                    }
                } else if (isSmart && !isNotifSmart && onResetMostUsed != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = "Reset most-used history",
                        tint = palette.danger
                    ) {
                        onDismiss()
                        onResetMostUsed()
                    }
                } else if (!isSmart && !isEditLocked) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = if (isLinked) "Delete folder everywhere" else "Delete folder",
                        tint = palette.danger
                    ) {
                        onDismiss()
                        onDeleteEverywhere()
                    }
                }
                if (onRemoveFromRecentSearches != null) {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    ActionMenuRow(
                        iconRes = R.drawable.ic_close,
                        label = "Remove from recently searched",
                        tint = palette.warning
                    ) {
                        onDismiss()
                        onRemoveFromRecentSearches()
                    }
                }
            }
        }
    }
}
