package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.DrawerAzPadPosition
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerControlBarButton
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.RecentlyUsedConfig
import com.anu.launcher.model.RecentlyUsedStyleOption
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.data.clearMostUsedHistory
import com.anu.launcher.data.clearRecentlyUsedItems
import com.anu.launcher.data.resetDrawerBottomBarButtons
import com.anu.launcher.data.resetDrawerSectionOrder
import com.anu.launcher.data.setHomeGridSize
import com.anu.launcher.data.setPageVerticalScrollEnabled
import com.anu.launcher.data.toggleDrawerBottomBarButtonVisibility
import com.anu.launcher.data.toggleDrawerSectionVisibility
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.data.clearAllUsageHistory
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

        SettingsGroupSubheader("Margins & Padding")
        SettingSliderRow(
            title = "Home side margin",
            subtitle = "Left & right edge padding on Home pages",
            value = settings.homeHorizontalMarginDp,
            min = LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP,
            max = LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP,
            step = 2,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setHomeHorizontalMarginDp(it) }
        )

        SettingSliderRow(
            title = "Home top & bottom margin",
            subtitle = "Vertical edge padding on Home pages",
            value = settings.homeVerticalMarginDp,
            min = LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
            max = LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP,
            step = 2,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setHomeVerticalMarginDp(it) }
        )

        SettingSliderRow(
            title = "Icon tile padding",
            subtitle = "Inner spacing around icons & labels on Home and Drawer",
            value = settings.iconTilePaddingDp,
            min = LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
            max = LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP,
            step = 1,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setIconTilePaddingDp(it) }
        )

        SettingSliderRow(
            title = "Widget padding",
            subtitle = "Transparent outer spacing around Home, Folder, and built-in widgets (0dp = edge-to-edge)",
            value = settings.widgetPaddingDp,
            min = LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            max = LayoutSpacingConfig.MAX_WIDGET_PADDING_DP,
            step = 1,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setWidgetPaddingDp(it) }
        )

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
internal fun AppDrawerSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) {
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val pinnedDrawerItemCount = launcherState.orderedPinnedDrawerItemTokens().size
    val palette = LocalLauncherPalette.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_apps,
        title = "App Drawer",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Layout & Scroll", addTopDivider = false)
        Text(
            text = "App Drawer layout",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Display the App Drawer as a classic icon grid or space-saving compact chips",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSegmentedOptionRow(
            options = DrawerLayoutStyle.entries,
            selected = settings.drawerLayoutStyle,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(drawerLayoutStyle = it) } }
        )

        if (settings.drawerLayoutStyle == DrawerLayoutStyle.COMPACT_CHIPS) {
            Spacer(modifier = Modifier.height(6.dp))
            GridStepperRow(
                title = if (settings.drawerCompactChipColumns == CompactChipConfig.AUTO_COLUMNS) {
                    "Chip columns (Auto)"
                } else {
                    "Chip columns"
                },
                value = settings.drawerCompactChipColumns,
                min = CompactChipConfig.AUTO_COLUMNS,
                max = CompactChipConfig.MAX_COLUMNS,
                step = 1,
                onChange = { stateHolder.setDrawerCompactChipColumns(it) }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        GridStepperRow(
            title = if (settings.drawerLayoutStyle == DrawerLayoutStyle.COMPACT_CHIPS) "Drawer columns (Icon grid)" else "Drawer columns",
            value = settings.drawerColumns,
            min = HomeGridConfig.MIN_DRAWER_COLUMNS,
            max = HomeGridConfig.MAX_DRAWER_COLUMNS,
            onChange = { stateHolder.setDrawerColumns(it) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingSliderRow(
            title = "App Drawer height",
            subtitle = "Dock the drawer at the bottom at reduced height for easier thumb reach (100% = full screen)",
            value = settings.drawerHeightPercent,
            min = DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
            max = DrawerLayoutConfig.MAX_HEIGHT_PERCENT,
            step = DrawerLayoutConfig.HEIGHT_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { stateHolder.setDrawerHeightPercent(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Scroll to expand drawer height",
            subtitle = if (settings.drawerHeightPercent < 100) {
                "Smoothly expand compact drawer up to full height while scrolling through apps"
            } else {
                "Applies when App Drawer height is set below 100%"
            },
            checked = settings.drawerScrollToExpandHeight,
            onCheckedChange = { stateHolder.updateSettings { copy(drawerScrollToExpandHeight = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Drawer scroll behavior",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Choose continuous smooth scrolling, row-aligned snapping, or vertical page-by-page snapping",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSegmentedOptionRow(
            options = DrawerScrollMode.entries,
            selected = settings.drawerScrollMode,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(drawerScrollMode = it) } }
        )

        SettingsGroupSubheader("Controls & Navigation")
        SettingToggleRow(
            title = "Show App Drawer bottom bar",
            subtitle = "Display the Search, Sort, Filter & Menu control bar in App Drawer (Search still opens temporarily from gestures)",
            checked = settings.showDrawerBottomBar,
            onCheckedChange = { stateHolder.updateSettings { copy(showDrawerBottomBar = it) } }
        )

        if (settings.showDrawerBottomBar) {
            Spacer(modifier = Modifier.height(10.dp))
            val orderedBarButtons = remember(settings.drawerBottomBarOrder) {
                DrawerControlBarButton.sanitizeOrder(settings.drawerBottomBarOrder)
            }
            val isCustomBarConfig = orderedBarButtons != DrawerControlBarButton.DEFAULT_ORDER ||
                settings.hiddenDrawerBottomBarButtons.isNotEmpty()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bottom bar buttons",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Drag handles to rearrange buttons left → right, or tap the eye icon to hide",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
                if (isCustomBarConfig) {
                    TextButton(
                        onClick = {
                            stateHolder.resetDrawerBottomBarButtons()
                            uiCallbacks.onShowToast("Bottom bar buttons reset to default")
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Reset", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            ReorderableHandleColumn(
                items = orderedBarButtons,
                keyOf = { it },
                onReorder = { stateHolder.setDrawerBottomBarOrder(it) }
            ) { idx, btn, isDragging, rowMod ->
                val isHidden = !settings.isDrawerBottomBarButtonVisible(btn)
                val btnIconRes = when (btn) {
                    DrawerControlBarButton.SEARCH -> R.drawable.ic_search
                    DrawerControlBarButton.SORT -> R.drawable.ic_sort
                    DrawerControlBarButton.FILTER -> R.drawable.ic_filter_list
                    DrawerControlBarButton.MENU -> R.drawable.ic_more_vert
                }
                Row(
                    modifier = rowMod
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                isDragging -> palette.primaryContainer
                                isHidden -> palette.cardSurfaceSubtle
                                else -> palette.cardSurfaceElevated
                            }
                        )
                        .border(
                            width = if (isDragging) 1.5.dp else 0.75.dp,
                            color = if (isDragging) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_drag_handle),
                            contentDescription = "Drag ${btn.label} to reorder",
                            tint = if (isDragging) palette.onPrimaryContainer else palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "${idx + 1}.",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            isDragging -> palette.onPrimaryContainer
                            isHidden -> palette.textHint
                            else -> palette.primary
                        },
                        modifier = Modifier.width(20.dp)
                    )
                    Icon(
                        painter = painterResource(btnIconRes),
                        contentDescription = null,
                        tint = when {
                            isDragging -> palette.onPrimaryContainer
                            isHidden -> palette.textHint
                            else -> palette.textSecondary
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHidden) "${btn.label} (Hidden)" else btn.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            isDragging -> palette.onPrimaryContainer
                            isHidden -> palette.textHint
                            else -> palette.textPrimary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { stateHolder.toggleDrawerBottomBarButtonVisibility(btn) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(if (isHidden) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                            contentDescription = if (isHidden) "Show ${btn.label}" else "Hide ${btn.label}",
                            tint = when {
                                isDragging -> palette.onPrimaryContainer
                                isHidden -> palette.textHint
                                else -> palette.primary
                            },
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        Text(
            text = "Drawer search bar position",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Place the search bar & menu at the bottom of the App Drawer for one-handed reach",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSegmentedOptionRow(
            options = DrawerSearchBarPosition.entries,
            selected = settings.drawerSearchBarPosition,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(drawerSearchBarPosition = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Search keyboard",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Use Android's system keyboard or an instant built-in QWERTY / T9 keypad (with live switcher & T9 app/contact/phone matching)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSegmentedOptionRow(
            options = DrawerKeyboardMode.entries,
            selected = settings.drawerKeyboardMode,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(drawerKeyboardMode = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "A–Z fast-scroll rail",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Scrub along the left/right edge, or choose Pad for a floating search button in App Drawer & widget (tap to search, swipe up/hold for A–Z pad, swipe outside pad for all apps)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSegmentedOptionRow(
            options = DrawerAzRailPosition.entries,
            selected = settings.drawerAzRailPosition,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(drawerAzRailPosition = it) } }
        )

        if (settings.drawerAzRailPosition == DrawerAzRailPosition.PAD) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Controls position (Search, Filter & Menu)",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = "Keep Search / A–Z, Filter, and 3-dot menu buttons together on the left, center, or right",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingsSegmentedOptionRow(
                options = DrawerAzPadPosition.entries,
                selected = settings.drawerAzPadPosition,
                labelOf = { it.label },
                onSelect = { stateHolder.updateSettings { copy(drawerAzPadPosition = it) } }
            )

            Spacer(modifier = Modifier.height(8.dp))
            SettingSliderRow(
                title = "A–Z pad width",
                subtitle = "Adjust width of the floating A–Z letter pad for easier one-handed reach",
                value = settings.drawerAzPadWidthPercent,
                min = DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
                max = DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT,
                step = DrawerLayoutConfig.AZ_PAD_WIDTH_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.setDrawerAzPadWidthPercent(it) }
            )

            Spacer(modifier = Modifier.height(6.dp))
            SettingToggleRow(
                title = "Dim background when pad opens",
                subtitle = "Darken the backdrop behind the floating A–Z pad while sliding over letters",
                checked = settings.drawerAzPadDimBackground,
                onCheckedChange = { stateHolder.updateSettings { copy(drawerAzPadDimBackground = it) } }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Go-to-Top button",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Choose where the floating scroll-to-top button appears when scrolling the App Drawer",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSegmentedOptionRow(
            options = DrawerScrollTopPosition.entries,
            selected = settings.drawerScrollTopPosition,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(drawerScrollTopPosition = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(8.dp))

        SettingToggleRow(
            title = "Reset sort to Smart on Back",
            subtitle = "Pressing Back while sorted by Name, Installed, or Updated returns to Smart sort",
            checked = settings.resetDrawerSortOnBack,
            onCheckedChange = { stateHolder.updateSettings { copy(resetDrawerSortOnBack = it) } }
        )

        SettingsGroupSubheader("Content & Sections")
        SettingToggleRow(
            title = "Hide Home screen items",
            subtitle = "Hide apps, shortcuts & contacts placed on Home pages (and Home folders) from App Drawer, Most Used, and Recently Used (they remain searchable)",
            checked = settings.hideHomeAppsInDrawer,
            onCheckedChange = { stateHolder.updateSettings { copy(hideHomeAppsInDrawer = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show sections in App Drawer",
            subtitle = "Separate Pinned, Folders, Notifications, Most Used, Recently Used, and Other Apps with headers and dividers",
            checked = settings.showDrawerSections,
            onCheckedChange = { stateHolder.updateSettings { copy(showDrawerSections = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
        val orderedDrawerSections = remember(settings.drawerSectionOrder) {
            DrawerSectionOption.sanitizeOrder(settings.drawerSectionOrder)
        }
        val isCustomSectionConfig =
            orderedDrawerSections != DrawerSectionOption.DEFAULT_ORDER ||
                settings.hiddenDrawerSections.isNotEmpty()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "App Drawer section order",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "Drag handles up or down to reorder, or tap the eye icon to hide sections",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
            if (isCustomSectionConfig) {
                TextButton(
                    onClick = {
                        stateHolder.resetDrawerSectionOrder()
                        uiCallbacks.onShowToast("Drawer sections reset to default")
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        ReorderableHandleColumn(
            items = orderedDrawerSections,
            keyOf = { it },
            onReorder = { stateHolder.setDrawerSectionOrder(it) }
        ) { idx, section, isDragging, rowMod ->
            val isHidden = !settings.isDrawerSectionVisible(section)
            val iconRes = when (section) {
                DrawerSectionOption.PINNED -> R.drawable.ic_pin
                DrawerSectionOption.NEWLY_INSTALLED -> R.drawable.ic_add
                DrawerSectionOption.FOLDERS -> R.drawable.ic_folder
                DrawerSectionOption.NOTIFICATIONS -> R.drawable.ic_notifications
                DrawerSectionOption.MOST_USED -> R.drawable.ic_star
                DrawerSectionOption.RECENTLY_USED -> R.drawable.ic_history
                DrawerSectionOption.OTHER_APPS -> R.drawable.ic_apps
            }
            Row(
                modifier = rowMod
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            isDragging -> palette.primaryContainer
                            isHidden -> palette.cardSurfaceSubtle
                            else -> palette.cardSurfaceElevated
                        }
                    )
                    .border(
                        width = if (isDragging) 1.5.dp else 0.75.dp,
                        color = if (isDragging) palette.primary else palette.borderSubtle,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_drag_handle),
                        contentDescription = "Drag ${section.label} to reorder",
                        tint = if (isDragging) palette.onPrimaryContainer else palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "${idx + 1}.",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        isDragging -> palette.onPrimaryContainer
                        isHidden -> palette.textHint
                        else -> palette.primary
                    },
                    modifier = Modifier.width(20.dp)
                )
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = when {
                        isDragging -> palette.onPrimaryContainer
                        isHidden -> palette.textHint
                        else -> palette.textSecondary
                    },
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isHidden) "${section.label} (Hidden)" else section.label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = when {
                        isDragging -> palette.onPrimaryContainer
                        isHidden -> palette.textHint
                        else -> palette.textPrimary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { stateHolder.toggleDrawerSectionVisibility(section) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(if (isHidden) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                        contentDescription = if (isHidden) "Show ${section.label}" else "Hide ${section.label}",
                        tint = when {
                            isDragging -> palette.onPrimaryContainer
                            isHidden -> palette.textHint
                            else -> palette.primary
                        },
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        if (pinnedDrawerItemCount >= 2) {
            Spacer(modifier = Modifier.height(8.dp))
            ActionMenuRow(
                iconRes = R.drawable.ic_drag_handle,
                label = "Reorder pinned items ($pinnedDrawerItemCount)",
                tint = palette.primary
            ) {
                onDismiss()
                uiCallbacks.onOpenReorderPinnedItems()
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show Most Used folder in Drawer",
            subtitle = "Display an auto-updated Most Used smart folder (can also be pinned to Home)",
            checked = settings.showMostUsedFolderInDrawer,
            onCheckedChange = { stateHolder.updateSettings { copy(showMostUsedFolderInDrawer = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show Notifications folder in Drawer",
            subtitle = "Display a live Notifications smart folder containing apps with active notifications (can also be pinned to Home)",
            checked = settings.showNotificationsFolderInDrawer,
            onCheckedChange = { stateHolder.updateSettings { copy(showNotificationsFolderInDrawer = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show Other folder in Drawer",
            subtitle = "Display an auto-updated Other smart folder containing all apps not placed in any user folder (can also be pinned to Home)",
            checked = settings.showOtherAppsFolderInDrawer,
            onCheckedChange = { stateHolder.updateSettings { copy(showOtherAppsFolderInDrawer = it) } }
        )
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
            text = "2×2 or 3×3 compact icons, or App Library cards in App Drawer & Smart Hub (plus resizable adaptive folder cards on Home pages)",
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
                stateHolder.setFolderColumns(FolderGridConfig.stepColumns(settings.folderColumns, -1))
            },
            onIncrease = {
                stateHolder.setFolderColumns(FolderGridConfig.stepColumns(settings.folderColumns, +1))
            },
            onChange = { stateHolder.setFolderColumns(it) }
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
                stateHolder.setFolderRows(FolderGridConfig.stepRows(settings.folderRows, -1))
            },
            onIncrease = {
                stateHolder.setFolderRows(FolderGridConfig.stepRows(settings.folderRows, +1))
            },
            onChange = { stateHolder.setFolderRows(it) }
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
            title = "Show sections in Most Used folder",
            subtitle = "Group Most Used folder items into Apps, Shortcuts, and Contacts sections",
            checked = settings.showMostUsedFolderSections,
            onCheckedChange = { stateHolder.updateSettings { copy(showMostUsedFolderSections = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Hide folder items in App Drawer",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Hide apps, shortcuts, contacts, and nested folders placed inside folders from the App Drawer grid (they remain searchable)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        SettingsSegmentedOptionRow(
            options = HideFolderAppsMode.entries,
            selected = settings.hideFolderAppsMode,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(hideFolderAppsMode = it) } }
        )

        if (settings.hideFolderAppsMode != HideFolderAppsMode.OFF) {
            Spacer(modifier = Modifier.height(8.dp))
            SettingToggleRow(
                title = "Also hide in Drawer Most Used & Recent",
                subtitle = "Prevent hidden folder items from appearing in the App Drawer's Most Used and Recently Used rows",
                checked = settings.hideFolderAppsInDrawerHighlights,
                onCheckedChange = { stateHolder.updateSettings { copy(hideFolderAppsInDrawerHighlights = it) } }
            )
        }

        SettingsGroupSubheader("Most Used")
        Text(
            text = "Include in Most Used",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Choose which item types appear in Most Used (App Drawer & Smart Folder)",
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
                selected = settings.mostUsedIncludeApps,
                onClick = { stateHolder.updateSettings { copy(mostUsedIncludeApps = !mostUsedIncludeApps) } },
                modifier = Modifier.weight(1f)
            )
            SettingsFilterChip(
                label = "Shortcuts",
                iconRes = R.drawable.ic_shortcut,
                selected = settings.mostUsedIncludeShortcuts,
                onClick = { stateHolder.updateSettings { copy(mostUsedIncludeShortcuts = !mostUsedIncludeShortcuts) } },
                modifier = Modifier.weight(1f)
            )
            SettingsFilterChip(
                label = "Contacts",
                iconRes = R.drawable.ic_person,
                selected = settings.mostUsedIncludeContacts,
                onClick = { stateHolder.updateSettings { copy(mostUsedIncludeContacts = !mostUsedIncludeContacts) } },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val autoDrawerCount = settings.drawerColumns * MostUsedConfig.DRAWER_MAX_ROWS
        SettingSliderRow(
            title = if (settings.mostUsedDrawerLimit == MostUsedConfig.DRAWER_LIMIT_AUTO) {
                "App Drawer limit (Auto • $autoDrawerCount)"
            } else {
                "App Drawer limit"
            },
            subtitle = "Maximum items shown in the App Drawer Most Used section (0 = Auto 2 rows)",
            value = settings.mostUsedDrawerLimit,
            min = MostUsedConfig.MIN_DRAWER_LIMIT,
            max = MostUsedConfig.MAX_DRAWER_LIMIT,
            step = MostUsedConfig.DRAWER_LIMIT_STEP,
            valueSuffix = if (settings.mostUsedDrawerLimit == MostUsedConfig.DRAWER_LIMIT_AUTO) " (Auto)" else " items",
            onValueChange = { stateHolder.setMostUsedDrawerLimit(it) }
        )

        SettingSliderRow(
            title = "Most Used folder limit",
            subtitle = "Maximum items shown inside the Most Used smart folder",
            value = settings.mostUsedFolderLimit,
            min = SmartFolders.MIN_FOLDER_LIMIT,
            max = SmartFolders.MAX_FOLDER_LIMIT,
            step = SmartFolders.FOLDER_LIMIT_STEP,
            valueSuffix = " items",
            onValueChange = { stateHolder.setMostUsedFolderLimit(it) }
        )

        ActionMenuRow(
            iconRes = R.drawable.ic_delete,
            label = "Reset most-used history",
            tint = palette.danger
        ) {
            stateHolder.clearMostUsedHistory()
            uiCallbacks.onShowToast("Most-used history cleared")
        }

        SettingsGroupSubheader("Recently Used")
        Text(
            text = "Include in Recently Used",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Choose which item types appear in the App Drawer's Recently Used section",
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
                selected = settings.recentlyUsedIncludeApps,
                onClick = { stateHolder.updateSettings { copy(recentlyUsedIncludeApps = !recentlyUsedIncludeApps) } },
                modifier = Modifier.weight(1f)
            )
            SettingsFilterChip(
                label = "Shortcuts",
                iconRes = R.drawable.ic_shortcut,
                selected = settings.recentlyUsedIncludeShortcuts,
                onClick = { stateHolder.updateSettings { copy(recentlyUsedIncludeShortcuts = !recentlyUsedIncludeShortcuts) } },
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
                selected = settings.recentlyUsedIncludeContacts,
                onClick = { stateHolder.updateSettings { copy(recentlyUsedIncludeContacts = !recentlyUsedIncludeContacts) } },
                modifier = Modifier.weight(1f)
            )
            SettingsFilterChip(
                label = "Folders",
                iconRes = R.drawable.ic_folder,
                selected = settings.recentlyUsedIncludeFolders,
                onClick = { stateHolder.updateSettings { copy(recentlyUsedIncludeFolders = !recentlyUsedIncludeFolders) } },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        SettingSliderRow(
            title = "Recently used items",
            subtitle = "Maximum number of recently used items shown in the App Drawer",
            value = settings.recentlyUsedLimit,
            min = RecentlyUsedConfig.MIN_LIMIT,
            max = RecentlyUsedConfig.MAX_LIMIT,
            step = RecentlyUsedConfig.LIMIT_STEP,
            valueSuffix = " items",
            onValueChange = { stateHolder.setRecentlyUsedLimit(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Recently used layout",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Display as a multi-row icon grid like Most Used, or a compact chip strip (size & radius in Icons, Chips & Badges)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSegmentedOptionRow(
            options = RecentlyUsedStyleOption.entries,
            selected = settings.recentlyUsedStyle,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(recentlyUsedStyle = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))
        ActionMenuRow(
            iconRes = R.drawable.ic_close,
            label = "Clear recently used",
            tint = palette.textSecondary
        ) {
            stateHolder.clearRecentlyUsedItems()
            uiCallbacks.onShowToast("Recently used cleared")
        }

        Spacer(modifier = Modifier.height(4.dp))
        ActionMenuRow(
            iconRes = R.drawable.ic_refresh,
            label = "Reset usage (Most Used & Recently Used)",
            tint = palette.danger
        ) {
            stateHolder.clearAllUsageHistory()
            uiCallbacks.onShowToast("Cleared Most Used & Recently Used history")
        }
    }
}
