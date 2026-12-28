package com.anu.launcher.feature.folder
import com.anu.launcher.core.ui.ActionMenuRow
import com.anu.launcher.core.ui.AnchoredFrostedPopupCard
import com.anu.launcher.core.ui.FolderPickerWithCreateSection
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.QuickIconAction
import com.anu.launcher.core.ui.iconComposeShape
import com.anu.launcher.core.ui.launcherOutlinedTextFieldColors
import com.anu.launcher.core.ui.rememberLauncherIconShape

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherIconShape

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.move_to_folder),
                style = MaterialTheme.typography.titleLargeEmphasized,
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
                    Text(stringResource(R.string.cancel), color = palette.textSecondary)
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
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(folders, key = { it.id }, contentType = { "folder_row" }) { candidate ->
                        val itemCount = candidate.appKeys.size +
                            candidate.childFolderIds.size +
                            candidate.shortcutIds.size +
                            candidate.contactLookupKeys.size
                        val rowLauncherIconShape = LocalLauncherIconShape.current
                        val rowIconShape = remember(rowLauncherIconShape) {
                            iconComposeShape(rowLauncherIconShape)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(palette.cardSurfaceSubtle)
                                .clickable {
                                    onSelectFolder(candidate)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(rowIconShape)
                                    .background(palette.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_folder),
                                    contentDescription = null,
                                    tint = palette.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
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
                    Text(stringResource(R.string.cancel), color = palette.textSecondary)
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
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                            .clip(rememberLauncherIconShape())
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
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

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
            // 1. Folder Grid Columns (+/- stepper, 0 = Auto)
            val currentColsForStep = FolderGridConfig.sanitizeColumns(gridCols ?: defaultFolderColumns)
            FolderGridStepperRow(
                title = "Folder grid columns",
                subtitle = if (gridCols == null) {
                    "Following global default (${FolderGridConfig.formatColumnsShort(defaultFolderColumns)}) • 0 = Auto"
                } else {
                    "Per-folder override • 0 = Auto (matches drawer columns)"
                },
                displayValue = FolderGridConfig.formatColumnsValue(gridCols ?: defaultFolderColumns),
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
                displayValue = FolderGridConfig.formatRowsValue(gridRows ?: defaultFolderRows),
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
                            androidx.compose.runtime.key(appKey) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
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
                }
            } else {
                val isNotifFolder = SmartFolders.isNotificationsFolder(folder.id)
                val isOtherFolder = SmartFolders.isOtherAppsFolder(folder.id)
                val effectiveDefaultSmartSort = if (isOtherFolder) {
                    if (defaultFolderSortMode == FolderSortMode.USAGE) FolderSortMode.USAGE else FolderSortMode.NAME
                } else if (defaultFolderSortMode == FolderSortMode.NAME) {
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
                    text = when {
                        isNotifFolder -> "Sort Notifications apps by"
                        isOtherFolder -> "Sort Other apps by"
                        else -> "Sort Frequent items by"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = when {
                        isNotifFolder -> "Order apps by latest notification time or alphabetically"
                        isOtherFolder -> "Order uncategorized apps alphabetically or by most used"
                        else -> "Follow global folder sort (A–Z or Usage), or pin a specific order for Frequent"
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

            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(4.dp))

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
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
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
                        color = palette.onPrimaryContainer,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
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
    val pillShape = MaterialTheme.shapes.small
    Box(
        modifier = modifier
            .clip(pillShape)
            .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.primary else palette.borderSubtle,
                shape = pillShape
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

@Composable
fun RenameFolderDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    val palette = LocalLauncherPalette.current

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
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
                shape = MaterialTheme.shapes.medium,
                colors = launcherOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = palette.textSecondary)
                }
                TextButton(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isNotEmpty()) onConfirm(trimmed)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderOptionsOverlay(
    folder: LauncherFolder,
    location: FolderLocation,
    isLinked: Boolean,
    parentFolderName: String? = null,
    isPointerStillDown: Boolean,
    anchorRect: Rect? = null,
    touchPosition: Offset? = null,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    appsByKey: Map<String, AppInfo> = emptyMap(),
    pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    cachedContacts: Map<String, CachedContact> = emptyMap(),
    cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    allFolders: Map<String, LauncherFolder> = emptyMap(),
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onResizeHomeFolder: (() -> Unit)? = null,
    onFolderSettings: (() -> Unit)? = null,
    onCreateSubfolder: (() -> Unit)? = null,
    onMoveToFolder: (() -> Unit)? = null,
    onRemoveFromParentFolder: (() -> Unit)? = null,
    onAddWidget: () -> Unit,
    onRename: () -> Unit,
    onManageApps: () -> Unit,
    onLinkToOther: () -> Unit,
    onUnlinkCurrent: () -> Unit,
    onDeleteEverywhere: () -> Unit,
    onResetFrequent: (() -> Unit)? = null,
    onPreviewAllNotifications: (() -> Unit)? = null,
    onClearAllNotifications: (() -> Unit)? = null,
    isHiddenInDrawer: Boolean = false,
    onToggleHideInDrawer: (() -> Unit)? = null,
    onRemoveFromFrequent: (() -> Unit)? = null,
    isEditLocked: Boolean = false
) {
    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
    val isOtherSmart = SmartFolders.isOtherAppsFolder(folder.id)

    val palette = LocalLauncherPalette.current
    AnchoredFrostedPopupCard(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        touchPosition = touchPosition,
        maxPopupWidth = 304.dp,
        contentPadding = 14.dp,
        onDismiss = onDismiss
    ) {
                val subtitleText = when {
                    isPointerStillDown -> "Lift to select • Drag to move"
                    parentFolderName != null -> "Subfolder inside $parentFolderName"
                    isNotifSmart -> "Live apps with active notifications"
                    isOtherSmart -> "Uncategorized apps not in any folder"
                    isSmart -> "Recency-weighted • 7-day half-life"
                    isLinked -> "Linked between Drawer & Home"
                    else -> null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(enabled = !isPointerStillDown) {
                            onDismiss()
                            onOpen()
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FolderPreviewIcon(
                        folder = folder,
                        appsByKey = appsByKey,
                        isLinked = isLinked,
                        size = 40.dp,
                        iconShape = iconShape,
                        pinnedShortcuts = pinnedShortcuts,
                        shortcutIcons = shortcutIcons,
                        cachedContacts = cachedContacts,
                        cachedContactPhotos = cachedContactPhotos,
                        allFolders = allFolders.ifEmpty { LocalLauncherFolders.current },
                        showNotificationBadge = false
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitleText != null) {
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSmart && !isNotifSmart && !isPointerStillDown) palette.warning else palette.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!isSmart && !isEditLocked) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(palette.cardSurfaceSubtle)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        QuickIconAction(
                            iconRes = R.drawable.ic_add,
                            label = "Add items",
                            tint = palette.primary,
                            onClick = {
                                onDismiss()
                                onManageApps()
                            }
                        )
                        if (onCreateSubfolder != null) {
                            QuickIconAction(
                                iconRes = R.drawable.ic_folder_add,
                                label = "Subfolder",
                                tint = palette.tertiary,
                                onClick = {
                                    onDismiss()
                                    onCreateSubfolder()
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
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                ActionMenuRow(R.drawable.ic_folder, "Open folder") { onDismiss(); onOpen() }
                if (!isEditLocked && onResizeHomeFolder != null) {
                    ActionMenuRow(R.drawable.ic_resize, "Resize") { onDismiss(); onResizeHomeFolder() }
                }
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
                    if (onMoveToFolder != null) {
                        ActionMenuRow(R.drawable.ic_folder, "Nest inside another folder") { onDismiss(); onMoveToFolder() }
                    }
                }
                if (!isEditLocked && onRemoveFromParentFolder != null && parentFolderName != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_close,
                        label = "Remove",
                        tint = palette.warning,
                        requireDoubleConfirm = true,
                        confirmLabel = "Tap again to remove"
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
                            "Remove"
                        } else {
                            if (isSmart) "Hide in App Drawer" else "Remove"
                        }
                        ActionMenuRow(
                            iconRes = R.drawable.ic_close,
                            label = unlinkLabel,
                            tint = palette.warning,
                            requireDoubleConfirm = true,
                            confirmLabel = "Tap again to remove"
                        ) { onDismiss(); onUnlinkCurrent() }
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
                } else if (isSmart && !isNotifSmart && onResetFrequent != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = "Reset frequent history",
                        tint = palette.danger
                    ) {
                        onDismiss()
                        onResetFrequent()
                    }
                } else if (!isSmart && !isEditLocked) {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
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
                if (onRemoveFromFrequent != null) {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    ActionMenuRow(
                        iconRes = R.drawable.ic_close,
                        label = "Remove from Frequent",
                        tint = palette.warning
                    ) {
                        onDismiss()
                        onRemoveFromFrequent()
                    }
                }
    }
}


