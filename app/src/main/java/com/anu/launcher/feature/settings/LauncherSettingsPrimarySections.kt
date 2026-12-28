package com.anu.launcher.feature.settings
import com.anu.launcher.core.ui.ActionMenuRow
import com.anu.launcher.core.ui.BoundSettingSliderRow
import com.anu.launcher.core.ui.CollapsibleSettingsSection
import com.anu.launcher.core.ui.GridStepperRow
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.core.ui.SettingsFilterChip
import com.anu.launcher.core.ui.SettingsSegmentedOptionRow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.FrequentConfig
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.data.clearUsageHistory
import com.anu.launcher.data.setHomeGridSize
import com.anu.launcher.data.setPageRemovePadding
import com.anu.launcher.data.setPageVerticalScrollEnabled
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.FolderPreviewStyle

internal val DefaultLauncherSettings = LauncherSettings()

@Composable
internal fun SettingsGroupSubheader(
    title: String,
    addTopDivider: Boolean = true
) {
    val palette = LocalLauncherPalette.current
    if (addTopDivider) {
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(10.dp))
    }
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = palette.primary
    )
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
internal fun HomeGridSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val homePages = launcherState.pages
    val primaryPageIndex = launcherState.safePrimaryPageIndex
    val palette = LocalLauncherPalette.current
    val isCustomSpacing = settings.homeHorizontalMarginDp != LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP ||
        settings.homeVerticalMarginDp != LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP ||
        settings.iconTilePaddingDp != LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP ||
        settings.widgetPaddingDp != LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_home,
        title = "Home Screen",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Grid & Pages", addTopDivider = false)
        GridStepperRow(
            title = "Home columns",
            value = settings.homeColumns,
            min = HomeGridConfig.MIN_COLUMNS,
            max = HomeGridConfig.MAX_COLUMNS,
            onChange = { newCols -> stateHolder.setHomeGridSize(newCols, settings.homeRows) }
        )
        GridStepperRow(
            title = "Home rows",
            value = settings.homeRows,
            min = HomeGridConfig.MIN_ROWS,
            max = HomeGridConfig.MAX_ROWS,
            onChange = { newRows -> stateHolder.setHomeGridSize(settings.homeColumns, newRows) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingToggleRow(
            title = "Lock layout editing",
            subtitle = "Prevent moving, resizing, adding, or removing items on Home, Drawer & Folders (external apps can still request shortcuts & widgets)",
            checked = settings.lockLayoutEditing,
            onCheckedChange = { locked ->
                stateHolder.updateSettings { copy(lockLayoutEditing = locked) }
                uiCallbacks.onShowToast(if (locked) "Layout editing locked" else "Layout editing unlocked")
            }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Sub-grid positioning (0.5 cell)",
            subtitle = "Place icons & folders on half-cell steps; widgets always support 0.5-cell sub-grid resizing",
            checked = settings.subGridPositioning,
            onCheckedChange = { stateHolder.updateSettings { copy(subGridPositioning = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Allow overlapping",
            subtitle = "Place, move, and resize widgets or icons on top of other widgets (use Bring to front / Send to back in widget menu)",
            checked = settings.allowOverlappingWidgets,
            onCheckedChange = { stateHolder.updateSettings { copy(allowOverlappingWidgets = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show page indicator",
            subtitle = "Display page indicator dots at the bottom of multi-page Home screens",
            checked = settings.showPageIndicator,
            onCheckedChange = { stateHolder.updateSettings { copy(showPageIndicator = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Auto-remove empty pages",
            subtitle = "Automatically delete Home pages once all items are moved or removed from them",
            checked = settings.autoRemoveEmptyPages,
            onCheckedChange = { stateHolder.setAutoRemoveEmptyPages(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Reset view on returning to launcher",
            subtitle = "Close open drawer, folders & dialogs and return to main Home page & top scroll when coming back from another app",
            checked = settings.resetViewOnReturnToLauncher,
            onCheckedChange = { stateHolder.updateSettings { copy(resetViewOnReturnToLauncher = it) } }
        )

        if (homePages.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Vertical scroll per page",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = "Allow individual Home pages to scroll vertically for extra rows of apps & widgets",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                homePages.forEachIndexed { idx, page ->
                    key(page.id) {
                    val mainTag = if (idx == primaryPageIndex && homePages.size > 1) " (Main)" else ""
                    SettingToggleRow(
                        title = "Page ${idx + 1}$mainTag",
                        subtitle = if (page.verticalScrollEnabled) "Scrolls vertically" else "Fixed single screen",
                        checked = page.verticalScrollEnabled,
                        onCheckedChange = { enabled -> stateHolder.setPageVerticalScrollEnabled(idx, enabled) }
                    )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Remove padding per page",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = "Set 0dp page margins & widget padding on individual Home pages (individual widgets can still override)",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                homePages.forEachIndexed { idx, page ->
                    key(page.id) {
                    val mainTag = if (idx == primaryPageIndex && homePages.size > 1) " (Main)" else ""
                    SettingToggleRow(
                        title = "Page ${idx + 1}$mainTag",
                        subtitle = if (page.removePadding) "Edge-to-edge (0dp margins & widgets)" else "Uses global margins & widget padding",
                        checked = page.removePadding,
                        onCheckedChange = { enabled -> stateHolder.setPageRemovePadding(idx, enabled) }
                    )
                    }
                }
            }
        }

        SettingsGroupSubheader("Margins & Padding")
        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "Home side margin",
            subtitle = "Left & right edge padding on Home pages",
            value = settings.homeHorizontalMarginDp,
            min = LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP,
            max = LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP,
            step = 2,
            valueSuffix = "dp"
        ) { copy(homeHorizontalMarginDp = it) }

        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "Home top & bottom margin",
            subtitle = "Vertical edge padding on Home pages",
            value = settings.homeVerticalMarginDp,
            min = LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
            max = LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP,
            step = 2,
            valueSuffix = "dp"
        ) { copy(homeVerticalMarginDp = it) }

        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "Icon tile padding",
            subtitle = "Inner spacing around icons & labels on Home and Drawer",
            value = settings.iconTilePaddingDp,
            min = LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
            max = LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP,
            step = 1,
            valueSuffix = "dp"
        ) { copy(iconTilePaddingDp = it) }

        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "Widget padding",
            subtitle = "Transparent outer spacing around Home, Folder, and built-in widgets (0dp = edge-to-edge)",
            value = settings.widgetPaddingDp,
            min = LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            max = LayoutSpacingConfig.MAX_WIDGET_PADDING_DP,
            step = 1,
            valueSuffix = "dp"
        ) { copy(widgetPaddingDp = it) }

        if (isCustomSpacing) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = {
                    stateHolder.resetLayoutSpacing()
                    uiCallbacks.onShowToast("Margins & padding reset to defaults")
                }) {
                    Text("Reset spacing to defaults", color = palette.primary)
                }
            }
        }
    }
}

@Composable
internal fun FoldersSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val settings = stateHolder.state.settings
    val palette = LocalLauncherPalette.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_folder,
        title = "Folders & Smart Lists",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Folders", addTopDivider = false)
        Text(
            text = "Folder icon style",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "2×2 or 3×3 compact icons, or App Library cards in App Drawer & Items widgets (plus resizable adaptive folder cards on Home pages)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        SettingsSegmentedOptionRow(
            options = FolderPreviewStyle.entries,
            selected = settings.folderPreviewStyle,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(folderPreviewStyle = it) } }
        )
        if (settings.folderPreviewStyle == FolderPreviewStyle.APP_LIBRARY) {
            Spacer(modifier = Modifier.height(8.dp))
            SettingsSegmentedOptionRow(
                options = listOf(2, 3),
                selected = settings.appLibraryFolderColumns.coerceIn(2, 3),
                labelOf = { "$it columns" },
                onSelect = { cols -> stateHolder.updateSettings { copy(appLibraryFolderColumns = cols) } }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        GridStepperRow(
            title = "Folder grid columns",
            value = settings.folderColumns,
            min = FolderGridConfig.AUTO_COLUMNS,
            max = FolderGridConfig.MAX_COLUMNS,
            displayValue = FolderGridConfig.formatColumnsValue(settings.folderColumns),
            onDecrease = {
                stateHolder.updateSanitizedInt(FolderGridConfig.stepColumns(settings.folderColumns, -1), FolderGridConfig::sanitizeColumns) { copy(folderColumns = it) }
            },
            onIncrease = {
                stateHolder.updateSanitizedInt(FolderGridConfig.stepColumns(settings.folderColumns, +1), FolderGridConfig::sanitizeColumns) { copy(folderColumns = it) }
            },
            onChange = { stateHolder.updateSanitizedInt(it, FolderGridConfig::sanitizeColumns) { copy(folderColumns = it) } }
        )
        Text(
            text = "0 = Auto (matches App Drawer columns)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )

        Spacer(modifier = Modifier.height(8.dp))

        GridStepperRow(
            title = "Folder grid rows",
            value = settings.folderRows,
            min = FolderGridConfig.AUTO_ROWS,
            max = FolderGridConfig.MAX_ROWS,
            displayValue = FolderGridConfig.formatRowsValue(settings.folderRows),
            onDecrease = {
                stateHolder.updateSanitizedInt(FolderGridConfig.stepRows(settings.folderRows, -1), FolderGridConfig::sanitizeRows) { copy(folderRows = it) }
            },
            onIncrease = {
                stateHolder.updateSanitizedInt(FolderGridConfig.stepRows(settings.folderRows, +1), FolderGridConfig::sanitizeRows) { copy(folderRows = it) }
            },
            onChange = { stateHolder.updateSanitizedInt(it, FolderGridConfig::sanitizeRows) { copy(folderRows = it) } }
        )
        Text(
            text = "0 = Auto (fits up to screen height); otherwise scrolls vertically",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Default folder sort order",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Order items inside folders (can also be overridden per folder via 3-dot → Folder settings)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        SettingsSegmentedOptionRow(
            options = FolderSortMode.entries,
            selected = settings.folderSortMode,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(folderSortMode = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(8.dp))

        SettingToggleRow(
            title = "Show sections in folders",
            subtitle = "Separate Widgets, Folders, Apps, Shortcuts, and Contacts with headers and dividers inside folders",
            checked = settings.showFolderSections,
            onCheckedChange = { stateHolder.updateSettings { copy(showFolderSections = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show sections in Frequent folder",
            subtitle = "Group Frequent smart folder items into Folders, Apps, Shortcuts, and Contacts sections",
            checked = settings.showFrequentFolderSections,
            onCheckedChange = { stateHolder.updateSettings { copy(showFrequentFolderSections = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(10.dp))

        Spacer(modifier = Modifier.height(8.dp))

        SettingToggleRow(
            title = "Enable Frequent smart folder",
            subtitle = "Auto-updated Frecency smart folder (available in App Drawer, Search & Home)",
            checked = settings.showFrequentFolderInDrawer,
            onCheckedChange = { stateHolder.updateSettings { copy(showFrequentFolderInDrawer = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Enable Notifications smart folder",
            subtitle = "Live Notifications smart folder containing apps with active notifications",
            checked = settings.showNotificationsFolderInDrawer,
            onCheckedChange = { stateHolder.updateSettings { copy(showNotificationsFolderInDrawer = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Enable Other smart folder",
            subtitle = "Auto-updated Other smart folder containing apps not placed in any user folder",
            checked = settings.showOtherAppsFolderInDrawer,
            onCheckedChange = { stateHolder.updateSettings { copy(showOtherAppsFolderInDrawer = it) } }
        )

        SettingsGroupSubheader("Frequent (Frecency)")
        Text(
            text = "Include in Frequent",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Choose which item types appear in Frequent (App Drawer & Smart Folder, ranked by frequency + recency)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsFilterChip(
                label = "Apps",
                iconRes = R.drawable.ic_apps,
                selected = settings.frequentIncludeApps,
                onClick = { stateHolder.updateSettings { copy(frequentIncludeApps = !frequentIncludeApps) } },
                modifier = Modifier.weight(1f)
            )
            SettingsFilterChip(
                label = "Shortcuts",
                iconRes = R.drawable.ic_shortcut,
                selected = settings.frequentIncludeShortcuts,
                onClick = { stateHolder.updateSettings { copy(frequentIncludeShortcuts = !frequentIncludeShortcuts) } },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsFilterChip(
                label = "Contacts",
                iconRes = R.drawable.ic_person,
                selected = settings.frequentIncludeContacts,
                onClick = { stateHolder.updateSettings { copy(frequentIncludeContacts = !frequentIncludeContacts) } },
                modifier = Modifier.weight(1f)
            )
            SettingsFilterChip(
                label = "Folders",
                iconRes = R.drawable.ic_folder,
                selected = settings.frequentIncludeFolders,
                onClick = { stateHolder.updateSettings { copy(frequentIncludeFolders = !frequentIncludeFolders) } },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val autoDrawerCount = settings.drawerColumns * FrequentConfig.DRAWER_MAX_ROWS
        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = if (settings.frequentDrawerLimit == FrequentConfig.DRAWER_LIMIT_AUTO) {
                "App Drawer limit (Auto • $autoDrawerCount)"
            } else {
                "App Drawer limit"
            },
            subtitle = "Maximum items shown in the App Drawer Frequent section (0 = Auto 2 rows)",
            value = settings.frequentDrawerLimit,
            min = FrequentConfig.MIN_DRAWER_LIMIT,
            max = FrequentConfig.MAX_DRAWER_LIMIT,
            step = FrequentConfig.DRAWER_LIMIT_STEP,
            valueSuffix = if (settings.frequentDrawerLimit == FrequentConfig.DRAWER_LIMIT_AUTO) " (Auto)" else " items",
            debounce = false,
            sanitize = FrequentConfig::sanitizeDrawerLimit
        ) { copy(frequentDrawerLimit = it) }

        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "Frequent folder limit",
            subtitle = "Maximum items shown inside the Frequent smart folder",
            value = settings.frequentFolderLimit,
            min = SmartFolders.MIN_FOLDER_LIMIT,
            max = SmartFolders.MAX_FOLDER_LIMIT,
            step = SmartFolders.FOLDER_LIMIT_STEP,
            valueSuffix = " items",
            debounce = false
        ) { copy(frequentFolderLimit = it) }

        ActionMenuRow(
            iconRes = R.drawable.ic_refresh,
            label = "Reset frequent history",
            tint = palette.danger
        ) {
            stateHolder.clearUsageHistory()
            uiCallbacks.onShowToast("Frequent history cleared")
        }
    }
}


