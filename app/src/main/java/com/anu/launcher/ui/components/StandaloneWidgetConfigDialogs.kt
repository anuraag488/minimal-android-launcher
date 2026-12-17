package com.anu.launcher.ui.components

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsWidgetConfigDialog(
    widget: HomeItem.NotificationsWidget,
    allApps: List<AppInfo>,
    iconShape: IconShapeOption,
    globalShowCardHeader: Boolean,
    globalHideCardBackground: Boolean,
    globalGroupByApp: Boolean,
    globalMaxVisibleCount: Int,
    globalIncludePackages: List<String>,
    globalExcludePackages: List<String>,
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

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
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
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDrawerWidgetConfigDialog(
    widget: HomeItem.AppDrawerWidget,
    globalLayoutStyle: DrawerLayoutStyle,
    globalColumns: Int,
    globalSearchBarPosition: DrawerSearchBarPosition,
    globalShowBottomBar: Boolean,
    globalShowSections: Boolean,
    globalHiddenSections: Set<DrawerSectionOption>,
    globalHideHomeApps: Boolean,
    globalAzRailPosition: DrawerAzRailPosition,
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

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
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
