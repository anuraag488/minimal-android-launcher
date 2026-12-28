package com.anu.launcher.feature.settings
import com.anu.launcher.core.ui.SettingsGroupSubheader
import com.anu.launcher.LauncherCommand
import com.anu.launcher.LocalLauncherDispatch
import com.anu.launcher.core.ui.ActionMenuRow
import com.anu.launcher.core.ui.BoundSettingSliderRow
import com.anu.launcher.core.ui.CollapsibleSettingsSection
import com.anu.launcher.core.ui.GridStepperRow
import com.anu.launcher.core.ui.IconShapePickerGrid
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.core.ui.SettingsSegmentedOptionRow

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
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
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.IconButton
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.data.moveDrawerSection
import com.anu.launcher.data.resetDrawerSectionsToDefaults
import com.anu.launcher.data.toggleDrawerSectionHidden
import com.anu.launcher.model.DrawerBrowseSection
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.data.moveIconBadgeOrder
import com.anu.launcher.data.resetIconBadgesToDefaults
import com.anu.launcher.data.setBadgeCorner

@Composable
internal fun IconsAppearanceSettingsSection(
    stateHolder: LauncherStateHolder,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val settings = stateHolder.state.settings
    val palette = LocalLauncherPalette.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_apps,
        title = "Icons, Chips & Badges",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Icons", addTopDivider = false)
        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "Icon size",
            subtitle = "Scale icons across Home, Drawer, and Folders (auto-fits cell width)",
            value = settings.iconSizePercent,
            min = IconAppearanceConfig.MIN_SIZE_PERCENT,
            max = IconAppearanceConfig.MAX_SIZE_PERCENT,
            step = IconAppearanceConfig.SIZE_STEP_PERCENT,
            valueSuffix = "%"
        ) { copy(iconSizePercent = it) }

        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "Icon label size",
            subtitle = "Adjust app, folder, shortcut, and contact label text size everywhere",
            value = settings.iconLabelSizeSp,
            min = IconAppearanceConfig.MIN_LABEL_SIZE_SP,
            max = IconAppearanceConfig.MAX_LABEL_SIZE_SP,
            step = IconAppearanceConfig.LABEL_SIZE_STEP_SP,
            valueSuffix = "sp"
        ) { copy(iconLabelSizeSp = it) }

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Icon label background",
            subtitle = "Show a subtle rounded backdrop behind app, folder, shortcut, and contact labels",
            checked = settings.showIconLabelBackground,
            onCheckedChange = { stateHolder.updateSettings { copy(showIconLabelBackground = it) } }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Icon shape",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))

        IconShapePickerGrid(
            selectedShape = settings.iconShape,
            onSelectShape = { stateHolder.updateSettings { copy(iconShape = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))

        SettingToggleRow(
            title = "Normalize icon sizes",
            subtitle = "Balance visual size across adaptive apps, padded icons, legacy icons, shortcuts, and folders",
            checked = settings.normalizeIconSizes,
            onCheckedChange = { stateHolder.updateSettings { copy(normalizeIconSizes = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Reshape legacy icons",
            subtitle = "Clip or place older non-adaptive icons onto a matching shaped plate so every icon shares the same shape",
            checked = settings.reshapeLegacyIcons,
            onCheckedChange = { stateHolder.updateSettings { copy(reshapeLegacyIcons = it) } }
        )

        SettingsGroupSubheader("Compact Chips")
        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "Compact chip size",
            subtitle = "Scale compact chips across App Drawer, Frequent & Items widgets",
            value = settings.compactChipSizePercent,
            min = CompactChipConfig.MIN_SIZE_PERCENT,
            max = CompactChipConfig.MAX_SIZE_PERCENT,
            step = CompactChipConfig.SIZE_STEP_PERCENT,
            valueSuffix = "%",
            debounce = false,
            sanitize = CompactChipConfig::sanitizeSizePercent
        ) { copy(compactChipSizePercent = it) }

        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "Compact chip corner radius",
            subtitle = "Roundness of compact chips across App Drawer, Frequent & Items widgets",
            value = settings.compactChipCornerRadiusDp,
            min = CompactChipConfig.MIN_CORNER_RADIUS_DP,
            max = CompactChipConfig.MAX_CORNER_RADIUS_DP,
            step = CompactChipConfig.CORNER_RADIUS_STEP_DP,
            valueSuffix = "dp",
            debounce = false,
            sanitize = CompactChipConfig::sanitizeCornerRadiusDp
        ) { copy(compactChipCornerRadiusDp = it) }

        SettingsGroupSubheader("Badges & Pills")
        Text(
            text = "Resize favourite, count, link & shortcut pills, reorder chip pills, pick icon tile corners, and toggle shortcut owner badges",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingToggleRow(
            title = "Show shortcut owner badge",
            subtitle = "Display the parent app / shortcut badge on pinned shortcut icons and compact chips",
            checked = settings.showShortcutOwnerBadge,
            onCheckedChange = { stateHolder.updateSettings { copy(showShortcutOwnerBadge = it) } }
        )

        Spacer(modifier = Modifier.height(8.dp))

        val orderedBadges = remember(settings.iconBadgeOrder) {
            IconBadgeType.sanitizeOrder(settings.iconBadgeOrder)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(palette.cardSurfaceSubtle)
                .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Pill order (compact chips) & corner (icon tiles)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary
            )
            orderedBadges.forEachIndexed { idx, badge ->
                val currentCorner = when (badge) {
                    IconBadgeType.PIN -> settings.pinBadgeCorner
                    IconBadgeType.COUNT -> settings.countBadgeCorner
                    IconBadgeType.LINK -> settings.linkBadgeCorner
                    IconBadgeType.SHORTCUT -> settings.shortcutBadgeCorner
                }
                val badgeIconRes = when (badge) {
                    IconBadgeType.PIN -> R.drawable.ic_star
                    IconBadgeType.COUNT -> R.drawable.ic_notifications
                    IconBadgeType.LINK -> R.drawable.ic_link
                    IconBadgeType.SHORTCUT -> R.drawable.ic_shortcut
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(badgeIconRes),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = badge.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BadgeCornerPosition.entries.forEach { corner ->
                            val isSel = corner == currentCorner
                            Box(
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(if (isSel) palette.primaryContainer else palette.cardSurfaceElevated)
                                    .border(
                                        width = if (isSel) 1.dp else 0.75.dp,
                                        color = if (isSel) palette.primary else palette.borderSubtle,
                                        shape = MaterialTheme.shapes.extraSmall
                                    )
                                    .clickable { stateHolder.setBadgeCorner(badge, corner) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = corner.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSel) palette.onPrimaryContainer else palette.textMuted
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { stateHolder.moveIconBadgeOrder(badge, -1) },
                        enabled = idx > 0,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_up),
                            contentDescription = "Move ${badge.label} earlier",
                            tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    IconButton(
                        onClick = { stateHolder.moveIconBadgeOrder(badge, +1) },
                        enabled = idx < orderedBadges.lastIndex,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_down),
                            contentDescription = "Move ${badge.label} later",
                            tint = if (idx < orderedBadges.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "Badge & pill size",
            subtitle = "Scale favourite, count, link & shortcut pills on icon tiles and compact chips",
            value = settings.iconBadgeSizePercent,
            min = IconBadgeConfig.MIN_SIZE_PERCENT,
            max = IconBadgeConfig.MAX_SIZE_PERCENT,
            step = IconBadgeConfig.SIZE_STEP_PERCENT,
            valueSuffix = "%",
            debounce = false,
            sanitize = IconBadgeConfig::sanitizeSizePercent
        ) { copy(iconBadgeSizePercent = it) }

        val isCustomBadges = settings.iconBadgeSizePercent != IconBadgeConfig.DEFAULT_SIZE_PERCENT ||
            orderedBadges != IconBadgeType.DEFAULT_ORDER ||
            settings.pinBadgeCorner != IconBadgeConfig.DEFAULT_PIN_CORNER ||
            settings.countBadgeCorner != IconBadgeConfig.DEFAULT_COUNT_CORNER ||
            settings.linkBadgeCorner != IconBadgeConfig.DEFAULT_LINK_CORNER ||
            settings.shortcutBadgeCorner != IconBadgeConfig.DEFAULT_SHORTCUT_CORNER ||
            !settings.showShortcutOwnerBadge

        if (isCustomBadges) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { stateHolder.resetIconBadgesToDefaults() }) {
                    Text("Reset badges & pills", color = palette.primary)
                }
            }
        }
    }
}

@Composable
internal fun AppDrawerSettingsSection(
    stateHolder: LauncherStateHolder,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val dispatch = LocalLauncherDispatch.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val favouritesCount = launcherState.orderedPinnedDrawerItemTokens().size
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_apps,
        title = "App Drawer",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("View Type & Layout", addTopDivider = false)
        Text(
            text = "App Drawer view type",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Grid shows standard folder icons; App Library renders large interactive folder cards with direct-launch items",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingsSegmentedOptionRow(
            options = DrawerViewType.entries,
            selected = settings.drawerViewType,
            labelOf = { it.label },
            onSelect = { stateHolder.updateSettings { copy(drawerViewType = it) } }
        )
        if (settings.drawerViewType == DrawerViewType.APP_LIBRARY) {
            Spacer(modifier = Modifier.height(8.dp))
            SettingsSegmentedOptionRow(
                options = listOf(2, 3),
                selected = settings.appLibraryFolderColumns.coerceIn(2, 3),
                labelOf = { "$it columns" },
                onSelect = { cols -> stateHolder.updateSettings { copy(appLibraryFolderColumns = cols) } }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        SettingToggleRow(
            title = "One-handed App Drawer",
            subtitle = "Open App Drawer in the lower part of the screen with a top handle for easy thumb reach",
            checked = settings.drawerOneHandedEnabled,
            onCheckedChange = { stateHolder.updateSettings { copy(drawerOneHandedEnabled = it) } }
        )
        if (settings.drawerOneHandedEnabled) {
            Spacer(modifier = Modifier.height(6.dp))
            BoundSettingSliderRow(
                stateHolder = stateHolder,
                title = "One-handed drawer height",
                subtitle = "Initial height of the App Drawer sheet before expanding to full screen",
                value = settings.drawerOneHandedHeightPercent,
                min = DrawerLayoutConfig.MIN_ONE_HANDED_HEIGHT_PERCENT,
                max = DrawerLayoutConfig.MAX_ONE_HANDED_HEIGHT_PERCENT,
                step = DrawerLayoutConfig.ONE_HANDED_HEIGHT_STEP_PERCENT,
                valueSuffix = "%",
                debounce = false
            ) { copy(drawerOneHandedHeightPercent = it) }

            Spacer(modifier = Modifier.height(6.dp))
            SettingToggleRow(
                title = "Expand to full screen on scroll",
                subtitle = "Scrolling through apps automatically expands the drawer to full height (or drag/tap handle manually)",
                checked = settings.drawerOneHandedExpandOnScroll,
                onCheckedChange = { stateHolder.updateSettings { copy(drawerOneHandedExpandOnScroll = it) } }
            )
        }

        SettingsGroupSubheader("Search & Keyboard")
        Text(
            text = "Search keyboard",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Use Android's system keyboard or an instant built-in QWERTY / T9 keypad",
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
            text = "Search bar position",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Place the search input & controls at the top or bottom for one-handed reach",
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

        Spacer(modifier = Modifier.height(8.dp))
        ActionMenuRow(
            iconRes = R.drawable.ic_edit,
            label = "Customize drawer control bar (${com.anu.launcher.model.DrawerBarTokens.sanitize(settings.drawerBarTokens).size} buttons)",
            tint = palette.primary
        ) {
            onDismiss()
            dispatch(LauncherCommand.OpenDrawerBarEditor)
        }

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Hide menu bar in App Drawer widget",
            subtitle = "Hide the Search, Sort, Filter & Menu bar inside the embedded Home App Drawer widget",
            checked = settings.hideAppDrawerWidgetMenuBar,
            onCheckedChange = { stateHolder.updateSettings { copy(hideAppDrawerWidgetMenuBar = it) } }
        )

        Spacer(modifier = Modifier.height(8.dp))
        GridStepperRow(
            title = "App Drawer grid columns",
            value = settings.drawerColumns,
            min = HomeGridConfig.MIN_DRAWER_COLUMNS,
            max = HomeGridConfig.MAX_DRAWER_COLUMNS,
            onChange = { stateHolder.updateClampedInt(it, HomeGridConfig.MIN_DRAWER_COLUMNS, HomeGridConfig.MAX_DRAWER_COLUMNS) { copy(drawerColumns = it) } }
        )

        Spacer(modifier = Modifier.height(8.dp))
        BoundSettingSliderRow(
            stateHolder = stateHolder,
            title = "A–Z pad width",
            subtitle = "Adjust width of the floating A–Z letter pad for easier one-handed reach",
            value = settings.drawerAzPadWidthPercent,
            min = DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
            max = DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT,
            step = DrawerLayoutConfig.AZ_PAD_WIDTH_STEP_PERCENT,
            valueSuffix = "%",
            debounce = false
        ) { copy(drawerAzPadWidthPercent = it) }

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Dim background when A–Z pad opens",
            subtitle = "Darken the backdrop behind the floating A–Z pad while sliding over letters",
            checked = settings.drawerAzPadDimBackground,
            onCheckedChange = { stateHolder.updateSettings { copy(drawerAzPadDimBackground = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Reset sort to Smart on Back",
            subtitle = "Pressing Back while sorted by Name, Installed, or Updated returns to Smart sections",
            checked = settings.resetDrawerSortOnBack,
            onCheckedChange = { stateHolder.updateSettings { copy(resetDrawerSortOnBack = it) } }
        )

        SettingsGroupSubheader("App Drawer Sections")
        SettingToggleRow(
            title = "Show sections in App Drawer",
            subtitle = "Display section headers in App Drawer (turn off to hide headers while retaining your section order)",
            checked = settings.showDrawerSections,
            onCheckedChange = { stateHolder.updateSettings { copy(showDrawerSections = it) } }
        )

        val orderedDrawerSections = remember(settings.drawerSectionOrder) {
            DrawerBrowseSection.sanitizeOrder(settings.drawerSectionOrder)
        }
        val hiddenDrawerSectionSet = remember(settings.hiddenDrawerSections) {
            settings.hiddenDrawerSections.toSet()
        }
        if (settings.showDrawerSections) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Order & visibility (hide or reorder sections)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                orderedDrawerSections.forEachIndexed { idx, section ->
                    val isHidden = section in hiddenDrawerSectionSet
                    val iconRes = when (section) {
                        DrawerBrowseSection.NOTIFICATIONS -> R.drawable.ic_notifications
                        DrawerBrowseSection.FAVOURITES -> R.drawable.ic_star
                        DrawerBrowseSection.FREQUENT -> R.drawable.ic_history
                        DrawerBrowseSection.NEWLY_INSTALLED -> R.drawable.ic_add
                        DrawerBrowseSection.FOLDERS -> R.drawable.ic_folder
                        DrawerBrowseSection.APPS -> R.drawable.ic_apps
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { stateHolder.toggleDrawerSectionHidden(section) }
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = if (isHidden) palette.textHint.copy(alpha = 0.45f) else palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHidden) "${section.label} (Hidden)" else section.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isHidden) FontWeight.Normal else FontWeight.Medium,
                            color = if (isHidden) palette.textMuted else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { stateHolder.toggleDrawerSectionHidden(section) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                painter = painterResource(if (isHidden) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                contentDescription = if (isHidden) "Show ${section.label}" else "Hide ${section.label}",
                                tint = if (isHidden) palette.textMuted else palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { stateHolder.moveDrawerSection(section, -1) },
                            enabled = idx > 0,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_up),
                                contentDescription = "Move ${section.label} up",
                                tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(
                            onClick = { stateHolder.moveDrawerSection(section, +1) },
                            enabled = idx < orderedDrawerSections.lastIndex,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_down),
                                contentDescription = "Move ${section.label} down",
                                tint = if (idx < orderedDrawerSections.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        val isCustomDrawerSections = !settings.showDrawerSections ||
            orderedDrawerSections != DrawerBrowseSection.DEFAULT_ORDER ||
            settings.hiddenDrawerSections.isNotEmpty()
        if (isCustomDrawerSections) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { stateHolder.resetDrawerSectionsToDefaults() }) {
                    Text("Reset drawer sections", color = palette.primary)
                }
            }
        }

        if (favouritesCount >= 2) {
            Spacer(modifier = Modifier.height(8.dp))
            ActionMenuRow(
                iconRes = R.drawable.ic_drag_handle,
                label = "Reorder favourites ($favouritesCount)",
                tint = palette.primary
            ) {
                onDismiss()
                dispatch(LauncherCommand.OpenReorderFavourites)
            }
        }
    }
}

@Composable
internal fun NotificationsSettingsSection(
    stateHolder: LauncherStateHolder,
    @Suppress("UNUSED_PARAMETER") uiCallbacks: LauncherSettingsUiCallbacks,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val dispatch = LocalLauncherDispatch.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val enabledRulesCount = launcherState.notificationRules.count { it.enabled }

    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_notifications,
        title = "Notifications & Weather",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Notifications", addTopDivider = false)
        val notifSettingsLabel = buildString {
            append("Notifications widget & filter settings")
            val tags = buildList {
                if (settings.notificationIncludePackages.isNotEmpty()) add("only ${settings.notificationIncludePackages.size}")
                if (settings.notificationExcludePackages.isNotEmpty()) add("${settings.notificationExcludePackages.size} hidden")
            }
            if (tags.isNotEmpty()) append(" (${tags.joinToString(", ")})")
        }
        ActionMenuRow(
            iconRes = R.drawable.ic_notifications,
            label = notifSettingsLabel,
            tint = palette.primary
        ) {
            onDismiss()
            dispatch(LauncherCommand.OpenNotificationsSectionSettings)
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_filter_list,
            label = if (enabledRulesCount > 0) {
                "Notification rules ($enabledRulesCount active)"
            } else {
                "Notification rules & auto-OTP"
            }
        ) {
            onDismiss()
            dispatch(LauncherCommand.OpenNotificationRules)
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_history,
            label = "Notification history"
        ) {
            onDismiss()
            dispatch(LauncherCommand.OpenNotificationHistory)
        }

        SettingsGroupSubheader("App Badges & Tap")
        SettingToggleRow(
            title = "Show notification count badges",
            subtitle = "Show numeric counts on app & folder icons (obeys rules) and show notified apps in App Drawer",
            checked = settings.showNotificationBadges,
            onCheckedChange = { stateHolder.updateSettings { copy(showNotificationBadges = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show notification dialog on app tap",
            subtitle = "Tapping an app with active notifications opens its notifications with swipe actions & a Launch button",
            checked = settings.openNotificationDialogOnAppTap,
            onCheckedChange = { stateHolder.updateSettings { copy(openNotificationDialogOnAppTap = it) } }
        )

        SettingsGroupSubheader("Weather & Calendar")
        val wcLabel = buildString {
            append("Weather & Calendar settings")
            val tags = buildList {
                if (settings.showWeatherWidget) add(if (settings.weatherUseFahrenheit) "°F" else "°C")
                if (settings.showCalendarWidget) add("${settings.calendarEventCount} events")
            }
            if (tags.isNotEmpty()) append(" (${tags.joinToString(", ")})")
        }
        ActionMenuRow(
            iconRes = R.drawable.ic_weather,
            label = wcLabel,
            tint = palette.primary
        ) {
            onDismiss()
            dispatch(LauncherCommand.OpenWeatherCalendarSectionSettings)
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_settings,
            label = "Weather provider, API key & forecast"
        ) {
            onDismiss()
            dispatch(LauncherCommand.ConfigureWeather)
        }
    }
}


