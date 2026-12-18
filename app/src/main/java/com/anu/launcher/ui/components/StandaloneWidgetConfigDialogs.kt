package com.anu.launcher.ui.components

import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.data.LauncherStateHolder
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette

internal enum class WidgetConfigEditorTab(val label: String, val iconRes: Int) {
    THIS_WIDGET("This Widget", R.drawable.ic_edit),
    SHARED_SETTINGS("Shared Settings", R.drawable.ic_settings)
}

@Composable
internal fun WidgetConfigEditorBottomBar(
    selectedTab: WidgetConfigEditorTab,
    onSelectTab: (WidgetConfigEditorTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WidgetConfigEditorTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) palette.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) palette.primary else androidx.compose.ui.graphics.Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 8.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(tab.iconRes),
                    contentDescription = null,
                    tint = if (selected) palette.onPrimaryContainer else palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsWidgetConfigDialog(
    widget: HomeItem.NotificationsWidget,
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    iconShape: IconShapeOption,
    globalShowCardHeader: Boolean,
    globalHideCardBackground: Boolean,
    globalGroupByApp: Boolean,
    globalMaxVisibleCount: Int,
    globalIncludePackages: List<String>,
    globalExcludePackages: List<String>,
    onOpenNotificationHistory: () -> Unit = {},
    onOpenAllNotificationSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
        showCardHeaderOverride: Boolean?,
        hideCardBackgroundOverride: Boolean?,
        groupNotificationsOverride: Boolean?,
        maxVisibleCountOverride: Int?,
        includePackagesOverride: List<String>?,
        excludePackagesOverride: List<String>?
    ) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val sharedSettings = stateHolder.state.settings
    var activeTab by remember(widget.id) { mutableStateOf(WidgetConfigEditorTab.THIS_WIDGET) }
    var showPreviewStudio by remember(widget.id) { mutableStateOf(false) }
    var showHeaderOv by remember(widget.id) { mutableStateOf(widget.showCardHeaderOverride) }
    var hideBgOv by remember(widget.id) { mutableStateOf(widget.hideCardBackgroundOverride) }
    var groupOv by remember(widget.id) { mutableStateOf(widget.groupNotificationsOverride) }
    var useCustomMaxVisible by remember(widget.id) { mutableStateOf(widget.maxVisibleCountOverride != null) }
    var customMaxVisible by remember(widget.id) {
        mutableStateOf(widget.maxVisibleCountOverride ?: globalMaxVisibleCount)
    }
    var useCustomAppFilters by remember(widget.id) {
        mutableStateOf(
            widget.notificationIncludePackagesOverride != null ||
                widget.notificationExcludePackagesOverride != null
        )
    }
    var customIncludePkgs by remember(widget.id) {
        mutableStateOf(widget.notificationIncludePackagesOverride ?: globalIncludePackages)
    }
    var customExcludePkgs by remember(widget.id) {
        mutableStateOf(widget.notificationExcludePackagesOverride ?: globalExcludePackages)
    }
    var showIncludePicker by remember(widget.id) { mutableStateOf(false) }
    var showExcludePicker by remember(widget.id) { mutableStateOf(false) }
    var includeSearch by remember(widget.id) { mutableStateOf("") }
    var excludeSearch by remember(widget.id) { mutableStateOf("") }

    val uniqueApps = remember(allApps) {
        allApps.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.86f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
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
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Customize Notifications Widget",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Override appearance, grouping & app filters for this widget only",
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
            Spacer(modifier = Modifier.height(8.dp))

            if (activeTab == WidgetConfigEditorTab.SHARED_SETTINGS) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Applies across Smart Hub and all Notifications widgets (saves immediately)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )

                    SettingToggleRow(
                        title = "Hide ongoing & non-clearable notifications",
                        subtitle = "Hide persistent & foreground items (media stays visible)",
                        checked = sharedSettings.hideOngoingNotifications,
                        onCheckedChange = { stateHolder.setHideOngoingNotifications(it) }
                    )

                    SettingToggleRow(
                        title = "Show Notifications header bar (default)",
                        subtitle = "Global default when a widget does not override it",
                        checked = sharedSettings.showNotificationCardHeader,
                        onCheckedChange = { stateHolder.setShowNotificationCardHeader(it) }
                    )

                    SettingToggleRow(
                        title = "Auto-collapse container",
                        subtitle = "Start collapsed and fold back after opening or returning Home",
                        checked = sharedSettings.autoCollapseEmptyNotifications && sharedSettings.showNotificationCardHeader,
                        onCheckedChange = { stateHolder.setAutoCollapseEmptyNotifications(it) }
                    )

                    SettingToggleRow(
                        title = "Group notifications by app (default)",
                        subtitle = "Combine multiple alerts from the same app into a group card",
                        checked = sharedSettings.groupNotificationsByApp,
                        onCheckedChange = { stateHolder.setGroupNotificationsByApp(it) }
                    )

                    SettingSliderRow(
                        title = "Max visible notifications (default)",
                        subtitle = "0 = unlimited; extra items show a View all button",
                        value = sharedSettings.notificationMaxVisibleCount,
                        min = NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                        max = NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT,
                        step = 1,
                        valueSuffix = "",
                        onValueChange = { stateHolder.setNotificationMaxVisibleCount(it) }
                    )

                    HorizontalDivider(color = palette.divider)

                    Text(
                        text = "Swipe left action",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    NotificationSwipeActionRow(
                        selected = sharedSettings.notificationSwipeLeftAction,
                        onSelect = { stateHolder.setNotificationSwipeLeftAction(it) }
                    )

                    Text(
                        text = "Swipe right action",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    NotificationSwipeActionRow(
                        selected = sharedSettings.notificationSwipeRightAction,
                        onSelect = { stateHolder.setNotificationSwipeRightAction(it) }
                    )

                    Text(
                        text = "Default snooze duration",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NotificationWidgetConfig.SNOOZE_PRESETS_MINUTES.forEach { mins ->
                            val isSelected = sharedSettings.notificationSnoozeMinutes == mins
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) palette.primary else palette.borderSubtle,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { stateHolder.setNotificationSnoozeMinutes(mins) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = NotificationWidgetConfig.formatSnoozeLabel(mins),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.divider)

                    NotificationAppearanceLivePreviewCard(
                        settings = sharedSettings,
                        showPinStudioButton = true,
                        onOpenPreviewStudio = { showPreviewStudio = true }
                    )

                    NotificationAppearanceControls(
                        stateHolder = stateHolder,
                        includeHeaderToggle = false
                    )

                    HorizontalDivider(color = palette.divider)

                    SettingToggleRow(
                        title = "Record notification history",
                        subtitle = "Keep a local searchable log of received and dismissed alerts",
                        checked = sharedSettings.notificationHistoryEnabled,
                        onCheckedChange = { stateHolder.setNotificationHistoryEnabled(it) }
                    )

                    if (sharedSettings.notificationHistoryEnabled) {
                        SettingSliderRow(
                            title = "History retention limit",
                            subtitle = "Maximum saved notification history entries",
                            value = sharedSettings.notificationHistoryLimit,
                            min = NotificationWidgetConfig.MIN_HISTORY_LIMIT,
                            max = NotificationWidgetConfig.MAX_HISTORY_LIMIT,
                            step = NotificationWidgetConfig.HISTORY_LIMIT_STEP,
                            valueSuffix = "",
                            onValueChange = { limit ->
                                stateHolder.setNotificationHistoryLimit(limit)
                                NotificationHistoryStore.trimToLimit(context, limit)
                            }
                        )
                    }

                    ActionMenuRow(
                        iconRes = R.drawable.ic_history,
                        label = "View notification history",
                        tint = palette.primary
                    ) {
                        onDismiss()
                        onOpenNotificationHistory()
                    }

                    if (onOpenAllNotificationSettings != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_settings,
                            label = "All Notifications & Weather settings",
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onOpenAllNotificationSettings()
                        }
                    }
                }
            } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StandaloneTriStateRow(
                    title = "Header bar",
                    globalLabel = if (globalShowCardHeader) "Global (Show)" else "Global (Hide)",
                    value = showHeaderOv,
                    onChange = { showHeaderOv = it }
                )

                StandaloneTriStateRow(
                    title = "Card background",
                    globalLabel = if (globalHideCardBackground) "Global (Hidden)" else "Global (Shown)",
                    trueLabel = "Hide",
                    falseLabel = "Show",
                    value = hideBgOv,
                    onChange = { hideBgOv = it }
                )

                StandaloneTriStateRow(
                    title = "Group notifications by app",
                    globalLabel = if (globalGroupByApp) "Global (On)" else "Global (Off)",
                    trueLabel = "Group",
                    falseLabel = "Flat",
                    value = groupOv,
                    onChange = { groupOv = it }
                )

                HorizontalDivider(color = palette.divider)
                SettingToggleRow(
                    title = "Custom max visible count",
                    subtitle = if (useCustomMaxVisible) {
                        if (customMaxVisible == 0) "Unlimited notifications in this widget"
                        else "Show up to $customMaxVisible notifications in this widget"
                    } else {
                        "Following global limit (${if (globalMaxVisibleCount == 0) "All" else globalMaxVisibleCount.toString()})"
                    },
                    checked = useCustomMaxVisible,
                    onCheckedChange = { useCustomMaxVisible = it }
                )
                if (useCustomMaxVisible) {
                    SettingSliderRow(
                        title = "Max visible notifications",
                        subtitle = "0 = show all notifications",
                        value = customMaxVisible,
                        min = NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                        max = NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT,
                        step = 1,
                        valueSuffix = "",
                        onValueChange = { customMaxVisible = it }
                    )
                }

                HorizontalDivider(color = palette.divider)
                SettingToggleRow(
                    title = "Custom app filters",
                    subtitle = if (useCustomAppFilters) {
                        buildList {
                            if (customIncludePkgs.isNotEmpty()) add("Only ${customIncludePkgs.size} included")
                            if (customExcludePkgs.isNotEmpty()) add("${customExcludePkgs.size} excluded")
                        }.joinToString(" • ").ifEmpty { "Showing all apps for this widget" }
                    } else {
                        "Following global Notifications include/exclude filters"
                    },
                    checked = useCustomAppFilters,
                    onCheckedChange = { useCustomAppFilters = it }
                )

                if (useCustomAppFilters) {
                    StandaloneAppFilterPickerBlock(
                        title = "Include only apps (${customIncludePkgs.size})",
                        subtitle = "When non-empty, only selected apps appear in this widget",
                        expanded = showIncludePicker,
                        onToggleExpanded = { showIncludePicker = !showIncludePicker },
                        searchQuery = includeSearch,
                        onSearchQueryChange = { includeSearch = it },
                        selectedPackages = customIncludePkgs,
                        uniqueApps = uniqueApps,
                        iconShape = iconShape,
                        onTogglePackage = { pkg ->
                            customIncludePkgs = if (pkg in customIncludePkgs) {
                                customIncludePkgs.filterNot { it == pkg }
                            } else {
                                customExcludePkgs = customExcludePkgs.filterNot { it == pkg }
                                customIncludePkgs + pkg
                            }
                        },
                        onClear = { customIncludePkgs = emptyList() }
                    )

                    StandaloneAppFilterPickerBlock(
                        title = "Exclude apps (${customExcludePkgs.size})",
                        subtitle = "Hide notifications from selected apps in this widget",
                        expanded = showExcludePicker,
                        onToggleExpanded = { showExcludePicker = !showExcludePicker },
                        searchQuery = excludeSearch,
                        onSearchQueryChange = { excludeSearch = it },
                        selectedPackages = customExcludePkgs,
                        uniqueApps = uniqueApps,
                        iconShape = iconShape,
                        onTogglePackage = { pkg ->
                            customExcludePkgs = if (pkg in customExcludePkgs) {
                                customExcludePkgs.filterNot { it == pkg }
                            } else {
                                customIncludePkgs = customIncludePkgs.filterNot { it == pkg }
                                customExcludePkgs + pkg
                            }
                        },
                        onClear = { customExcludePkgs = emptyList() }
                    )
                }
            }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeTab == WidgetConfigEditorTab.THIS_WIDGET) {
                    TextButton(
                        onClick = {
                            showHeaderOv = null
                            hideBgOv = null
                            groupOv = null
                            useCustomMaxVisible = false
                            customMaxVisible = globalMaxVisibleCount
                            useCustomAppFilters = false
                            customIncludePkgs = globalIncludePackages
                            customExcludePkgs = globalExcludePackages
                        }
                    ) {
                        Text("Reset to global", color = palette.textSecondary)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            onSave(
                                showHeaderOv,
                                hideBgOv,
                                groupOv,
                                if (useCustomMaxVisible) customMaxVisible else null,
                                if (useCustomAppFilters) customIncludePkgs else null,
                                if (useCustomAppFilters) customExcludePkgs else null
                            )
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
            Spacer(modifier = Modifier.height(6.dp))
            WidgetConfigEditorBottomBar(
                selectedTab = activeTab,
                onSelectTab = { activeTab = it }
            )
        }
    }

    if (showPreviewStudio) {
        NotificationAppearancePreviewStudioDialog(
            stateHolder = stateHolder,
            onDismiss = { showPreviewStudio = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDrawerWidgetConfigDialog(
    widget: HomeItem.AppDrawerWidget,
    stateHolder: LauncherStateHolder,
    globalLayoutStyle: DrawerLayoutStyle,
    globalColumns: Int,
    globalSearchBarPosition: DrawerSearchBarPosition,
    globalShowBottomBar: Boolean,
    globalShowSections: Boolean,
    globalHiddenSections: Set<DrawerSectionOption>,
    globalHideHomeApps: Boolean,
    globalAzRailPosition: DrawerAzRailPosition,
    onOpenAllDrawerSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
        layoutStyleOverride: DrawerLayoutStyle?,
        columnsOverride: Int?,
        searchBarPositionOverride: DrawerSearchBarPosition?,
        showBottomBarOverride: Boolean?,
        showSectionsOverride: Boolean?,
        hiddenSectionsOverride: Set<DrawerSectionOption>?,
        hideHomeAppsOverride: Boolean?,
        azRailPositionOverride: DrawerAzRailPosition?
    ) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val sharedSettings = stateHolder.state.settings
    var activeTab by remember(widget.id) { mutableStateOf(WidgetConfigEditorTab.THIS_WIDGET) }
    var layoutStyleOv by remember(widget.id) { mutableStateOf(widget.layoutStyleOverride) }
    var columnsOv by remember(widget.id) { mutableStateOf(widget.columnsOverride) }
    var searchPosOv by remember(widget.id) { mutableStateOf(widget.searchBarPositionOverride) }
    var showBottomBarOv by remember(widget.id) { mutableStateOf(widget.showBottomBarOverride) }
    var showSectionsOv by remember(widget.id) { mutableStateOf(widget.showSectionsOverride) }
    var useCustomHiddenSections by remember(widget.id) { mutableStateOf(widget.hiddenSectionsOverride != null) }
    var customHiddenSections by remember(widget.id) {
        mutableStateOf(widget.hiddenSectionsOverride ?: globalHiddenSections)
    }
    var hideHomeAppsOv by remember(widget.id) { mutableStateOf(widget.hideHomeAppsOverride) }
    var azRailOv by remember(widget.id) { mutableStateOf(widget.azRailPositionOverride) }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.86f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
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
                            painter = painterResource(R.drawable.ic_apps),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Customize App Drawer Widget",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Override layout, columns, bar & sections for this widget only",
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
            Spacer(modifier = Modifier.height(8.dp))

            if (activeTab == WidgetConfigEditorTab.SHARED_SETTINGS) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Applies across main App Drawer, Smart Hub App Drawer, and App Drawer widgets (saves immediately)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )

                    StandaloneChoiceRow(
                        title = "Layout style (default)",
                        selected = sharedSettings.drawerLayoutStyle,
                        options = listOf(
                            DrawerLayoutStyle.ICON_GRID to DrawerLayoutStyle.ICON_GRID.label,
                            DrawerLayoutStyle.COMPACT_CHIPS to DrawerLayoutStyle.COMPACT_CHIPS.label
                        ),
                        onSelect = { stateHolder.setDrawerLayoutStyle(it) }
                    )

                    StandaloneChoiceRow(
                        title = "Grid columns (default)",
                        selected = sharedSettings.drawerColumns,
                        options = (HomeGridConfig.MIN_DRAWER_COLUMNS..HomeGridConfig.MAX_DRAWER_COLUMNS).map { it to "$it" },
                        onSelect = { stateHolder.setDrawerColumns(it) }
                    )

                    SettingToggleRow(
                        title = "Show control bar (default)",
                        subtitle = "Display Search, Sort, Filter & Menu controls in App Drawer",
                        checked = sharedSettings.showDrawerBottomBar,
                        onCheckedChange = { stateHolder.setShowDrawerBottomBar(it) }
                    )

                    if (sharedSettings.showDrawerBottomBar) {
                        StandaloneChoiceRow(
                            title = "Search & bar position (default)",
                            selected = sharedSettings.drawerSearchBarPosition,
                            options = listOf(
                                DrawerSearchBarPosition.TOP to DrawerSearchBarPosition.TOP.label,
                                DrawerSearchBarPosition.BOTTOM to DrawerSearchBarPosition.BOTTOM.label
                            ),
                            onSelect = { stateHolder.setDrawerSearchBarPosition(it) }
                        )
                    }

                    StandaloneChoiceRow(
                        title = "A–Z fast-scroll rail / pad (default)",
                        selected = sharedSettings.drawerAzRailPosition,
                        options = DrawerAzRailPosition.entries.map { it to it.label },
                        onSelect = { stateHolder.setDrawerAzRailPosition(it) }
                    )

                    SettingToggleRow(
                        title = "Show section headers (default)",
                        subtitle = "Display Pinned, Folders, Most Used & All Apps headers",
                        checked = sharedSettings.showDrawerSections,
                        onCheckedChange = { stateHolder.setShowDrawerSections(it) }
                    )

                    SettingToggleRow(
                        title = "Hide Home screen apps (default)",
                        subtitle = "Hide apps already placed on Home from App Drawer",
                        checked = sharedSettings.hideHomeAppsInDrawer,
                        onCheckedChange = { stateHolder.setHideHomeAppsInDrawer(it) }
                    )

                    SettingSliderRow(
                        title = "Smart Hub App Drawer height",
                        subtitle = "Height of the embedded App Drawer section inside Smart Hub",
                        value = sharedSettings.smartHubAppDrawerHeightDp,
                        min = NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
                        max = NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP,
                        step = NotificationWidgetConfig.SMART_HUB_DRAWER_HEIGHT_STEP_DP,
                        valueSuffix = "dp",
                        onValueChange = { stateHolder.setSmartHubAppDrawerHeightDp(it) }
                    )

                    if (onOpenAllDrawerSettings != null) {
                        HorizontalDivider(color = palette.divider)
                        ActionMenuRow(
                            iconRes = R.drawable.ic_settings,
                            label = "All App Drawer settings",
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onOpenAllDrawerSettings()
                        }
                    }
                }
            } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StandaloneChoiceRow(
                    title = "Layout style",
                    selected = layoutStyleOv,
                    options = listOf(
                        null to "Global (${globalLayoutStyle.label})",
                        DrawerLayoutStyle.ICON_GRID to DrawerLayoutStyle.ICON_GRID.label,
                        DrawerLayoutStyle.COMPACT_CHIPS to DrawerLayoutStyle.COMPACT_CHIPS.label
                    ),
                    onSelect = { layoutStyleOv = it }
                )

                StandaloneChoiceRow(
                    title = "Grid columns",
                    selected = columnsOv,
                    options = listOf(null to "Global ($globalColumns)") +
                        (HomeGridConfig.MIN_DRAWER_COLUMNS..HomeGridConfig.MAX_DRAWER_COLUMNS).map { it to "$it" },
                    onSelect = { columnsOv = it }
                )

                StandaloneTriStateRow(
                    title = "Show control bar",
                    globalLabel = if (globalShowBottomBar) "Global (Show)" else "Global (Hide)",
                    value = showBottomBarOv,
                    onChange = { showBottomBarOv = it }
                )

                if (showBottomBarOv ?: globalShowBottomBar) {
                    StandaloneChoiceRow(
                        title = "Search & bar position",
                        selected = searchPosOv,
                        options = listOf(
                            null to "Global (${globalSearchBarPosition.label})",
                            DrawerSearchBarPosition.TOP to DrawerSearchBarPosition.TOP.label,
                            DrawerSearchBarPosition.BOTTOM to DrawerSearchBarPosition.BOTTOM.label
                        ),
                        onSelect = { searchPosOv = it }
                    )
                }

                StandaloneChoiceRow(
                    title = "A–Z fast-scroll rail / pad",
                    selected = azRailOv,
                    options = listOf(null to "Global (${globalAzRailPosition.label})") +
                        DrawerAzRailPosition.entries.map { it to it.label },
                    onSelect = { azRailOv = it }
                )

                StandaloneTriStateRow(
                    title = "Show section headers",
                    globalLabel = if (globalShowSections) "Global (Show)" else "Global (Hide)",
                    value = showSectionsOv,
                    onChange = { showSectionsOv = it }
                )

                StandaloneTriStateRow(
                    title = "Hide Home screen apps",
                    globalLabel = if (globalHideHomeApps) "Global (Hide)" else "Global (Show all)",
                    trueLabel = "Hide",
                    falseLabel = "Show all",
                    value = hideHomeAppsOv,
                    onChange = { hideHomeAppsOv = it }
                )

                HorizontalDivider(color = palette.divider)
                SettingToggleRow(
                    title = "Custom visible sections",
                    subtitle = if (useCustomHiddenSections) {
                        val visibleCount = DrawerSectionOption.DEFAULT_ORDER.size - customHiddenSections.size
                        "$visibleCount of ${DrawerSectionOption.DEFAULT_ORDER.size} sections shown in this widget"
                    } else {
                        "Following global App Drawer section visibility"
                    },
                    checked = useCustomHiddenSections,
                    onCheckedChange = { useCustomHiddenSections = it }
                )

                if (useCustomHiddenSections) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DrawerSectionOption.DEFAULT_ORDER.forEach { sec ->
                            val isVisible = sec !in customHiddenSections
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isVisible) palette.primaryContainer else palette.cardSurfaceElevated)
                                    .border(
                                        width = if (isVisible) 1.25.dp else 0.75.dp,
                                        color = if (isVisible) palette.primary else palette.borderSubtle,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        customHiddenSections = if (isVisible) {
                                            customHiddenSections + sec
                                        } else {
                                            customHiddenSections - sec
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = sec.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isVisible) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isVisible) palette.onPrimaryContainer else palette.textMuted
                                )
                            }
                        }
                    }
                }
            }

            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeTab == WidgetConfigEditorTab.THIS_WIDGET) {
                    TextButton(
                        onClick = {
                            layoutStyleOv = null
                            columnsOv = null
                            searchPosOv = null
                            showBottomBarOv = null
                            showSectionsOv = null
                            useCustomHiddenSections = false
                            customHiddenSections = globalHiddenSections
                            hideHomeAppsOv = null
                            azRailOv = null
                        }
                    ) {
                        Text("Reset to global", color = palette.textSecondary)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            onSave(
                                layoutStyleOv,
                                columnsOv,
                                searchPosOv,
                                showBottomBarOv,
                                showSectionsOv,
                                if (useCustomHiddenSections) customHiddenSections else null,
                                hideHomeAppsOv,
                                azRailOv
                            )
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
            Spacer(modifier = Modifier.height(6.dp))
            WidgetConfigEditorBottomBar(
                selectedTab = activeTab,
                onSelectTab = { activeTab = it }
            )
        }
    }
}

@Composable
internal fun StandaloneTriStateRow(
    title: String,
    globalLabel: String,
    value: Boolean?,
    trueLabel: String = "Show",
    falseLabel: String = "Hide",
    onChange: (Boolean?) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf<Pair<Boolean?, String>>(
                null to globalLabel,
                true to trueLabel,
                false to falseLabel
            ).forEach { (opt, lbl) ->
                val isSel = value == opt
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSel) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSel) 1.5.dp else 0.75.dp,
                            color = if (isSel) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onChange(opt) }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSel) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> StandaloneChoiceRow(
    title: String,
    selected: T,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (opt, lbl) ->
                val isSel = selected == opt
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSel) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSel) 1.5.dp else 0.75.dp,
                            color = if (isSel) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelect(opt) }
                        .padding(vertical = 7.dp, horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSel) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun StandaloneAppFilterPickerBlock(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedPackages: List<String>,
    uniqueApps: List<AppInfo>,
    iconShape: IconShapeOption,
    onTogglePackage: (String) -> Unit,
    onClear: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val selectedSet = remember(selectedPackages) { selectedPackages.toSet() }
    val filteredApps = remember(uniqueApps, searchQuery, selectedSet) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            if (selectedSet.isEmpty()) {
                uniqueApps
            } else {
                uniqueApps.sortedWith(
                    compareByDescending<AppInfo> { it.packageName in selectedSet }
                        .thenBy { it.label.lowercase() }
                )
            }
        } else {
            uniqueApps.mapNotNull { app ->
                val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                if (rank >= 0) app to rank else null
            }.sortedWith(
                compareBy<Pair<AppInfo, Int>> { it.second }
                    .thenBy { it.first.label.lowercase() }
            ).map { it.first }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpanded),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
            if (selectedPackages.isNotEmpty()) {
                TextButton(onClick = onClear) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall, color = palette.danger)
                }
            }
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        if (expanded) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                placeholder = { Text("Search apps…", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    val isChecked = app.packageName in selectedSet
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onTogglePackage(app.packageName) }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { onTogglePackage(app.packageName) },
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AppIconImage(
                            app = app,
                            size = 24.dp,
                            iconShape = iconShape,
                            showNotificationBadge = false
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
