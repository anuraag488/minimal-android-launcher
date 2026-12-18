package com.anu.launcher.ui.components

import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.data.LauncherStateHolder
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.ui.theme.LocalLauncherPalette

@Composable
fun NotificationCardHubConfigDialog(
    card: HomeItem.NotificationCard,
    stateHolder: LauncherStateHolder,
    allContainers: List<NotificationCardItemContainer>,
    allHubWidgets: List<SmartHubWidget> = emptyList(),
    allApps: List<AppInfo> = emptyList(),
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    globalShowNotifications: Boolean,
    globalPinNotifications: Boolean = false,
    globalShowCardHeader: Boolean = true,
    globalShowWeatherCalendar: Boolean,
    globalShowAppDrawer: Boolean = false,
    globalPinWeatherCalendar: Boolean,
    globalHideCardBackground: Boolean = false,
    globalSearchPosition: NotificationCardSearchPosition,
    globalSectionOrder: List<String> = emptyList(),
    globalIncludePackages: List<String> = emptyList(),
    globalExcludePackages: List<String> = emptyList(),
    globalGroupByApp: Boolean = false,
    globalMaxVisibleCount: Int = NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT,
    onOpenAllSmartHubSettings: (() -> Unit)? = null,
    onOpenWeatherCalendarSettings: (() -> Unit)? = null,
    onOpenNotificationsSettings: (() -> Unit)? = null,
    onOpenAppDrawerSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onManageGlobalContainers: () -> Unit,
    onSave: (
        showNotificationsOverride: Boolean?,
        pinNotificationsOverride: Boolean?,
        showCardHeaderOverride: Boolean?,
        showWeatherCalendarOverride: Boolean?,
        pinWeatherCalendarOverride: Boolean?,
        showAppDrawerOverride: Boolean?,
        hideCardBackgroundOverride: Boolean?,
        searchPositionOverride: NotificationCardSearchPosition?,
        enabledContainerIdsOverride: List<String>?,
        enabledHubWidgetIdsOverride: List<String>?,
        sectionOrderOverride: List<String>?,
        notificationIncludePackagesOverride: List<String>?,
        notificationExcludePackagesOverride: List<String>?,
        groupNotificationsOverride: Boolean?,
        maxVisibleCountOverride: Int?
    ) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val sharedSettings = stateHolder.state.settings
    var activeTab by remember(card.id) { mutableStateOf(WidgetConfigEditorTab.THIS_WIDGET) }
    var showNotifOv by remember(card.id) { mutableStateOf(card.showNotificationsOverride) }
    var showWcOv by remember(card.id) { mutableStateOf(card.showWeatherCalendarOverride) }
    var showAppDrawerOv by remember(card.id) { mutableStateOf(card.showAppDrawerOverride) }
    var pinNotifOv by remember(card.id) { mutableStateOf(card.pinNotificationsOverride) }
    var showHeaderOv by remember(card.id) { mutableStateOf(card.showCardHeaderOverride) }
    var groupNotifOv by remember(card.id) { mutableStateOf(card.groupNotificationsOverride) }
    var useCustomMaxVisible by remember(card.id) { mutableStateOf(card.maxVisibleCountOverride != null) }
    var customMaxVisible by remember(card.id) {
        mutableStateOf(card.maxVisibleCountOverride ?: globalMaxVisibleCount)
    }
    var pinWcOv by remember(card.id) { mutableStateOf(card.pinWeatherCalendarOverride) }
    var hideBgOv by remember(card.id) { mutableStateOf(card.hideCardBackgroundOverride) }
    var searchPosOv by remember(card.id) { mutableStateOf(card.searchPositionOverride) }
    var useCustomContainers by remember(card.id) { mutableStateOf(card.enabledContainerIdsOverride != null) }
    var selectedContainerIds by remember(card.id) {
        mutableStateOf(
            card.enabledContainerIdsOverride ?: allContainers.filter { it.enabled }.map { it.id }
        )
    }
    var useCustomWidgets by remember(card.id) { mutableStateOf(card.enabledHubWidgetIdsOverride != null) }
    var selectedHubWidgetIds by remember(card.id) {
        mutableStateOf(
            card.enabledHubWidgetIdsOverride ?: allHubWidgets.filter { it.enabled }.map { it.id }
        )
    }
    var useCustomOrder by remember(card.id) { mutableStateOf(card.sectionOrderOverride != null) }
    var customSectionOrder by remember(card.id) {
        mutableStateOf(
            SmartHubSectionKeys.sanitizeOrder(
                rawOrder = card.sectionOrderOverride ?: globalSectionOrder,
                containerIds = allContainers.map { it.id },
                widgetIds = allHubWidgets.map { it.id }
            )
        )
    }
    var useCustomAppFilters by remember(card.id) {
        mutableStateOf(
            card.notificationIncludePackagesOverride != null ||
                card.notificationExcludePackagesOverride != null
        )
    }
    var customIncludePkgs by remember(card.id) {
        mutableStateOf(card.notificationIncludePackagesOverride ?: globalIncludePackages)
    }
    var customExcludePkgs by remember(card.id) {
        mutableStateOf(card.notificationExcludePackagesOverride ?: globalExcludePackages)
    }
    var showIncludePicker by remember(card.id) { mutableStateOf(false) }
    var showExcludePicker by remember(card.id) { mutableStateOf(false) }
    var includeSearch by remember(card.id) { mutableStateOf("") }
    var excludeSearch by remember(card.id) { mutableStateOf("") }

    val uniqueApps = remember(allApps) {
        allApps.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
    val containersById = remember(allContainers) { allContainers.associateBy { it.id } }
    val widgetsById = remember(allHubWidgets) { allHubWidgets.associateBy { it.id } }

    val activeContainerIds = remember(useCustomContainers, selectedContainerIds, allContainers) {
        if (useCustomContainers) selectedContainerIds.toSet()
        else allContainers.filter { it.enabled }.mapTo(HashSet()) { it.id }
    }
    val activeWidgetIds = remember(useCustomWidgets, selectedHubWidgetIds, allHubWidgets) {
        if (useCustomWidgets) selectedHubWidgetIds.toSet()
        else allHubWidgets.filter { it.enabled }.mapTo(HashSet()) { it.id }
    }
    val effectiveShowNotif = showNotifOv ?: globalShowNotifications
    val effectiveShowWc = showWcOv ?: globalShowWeatherCalendar
    val effectiveShowAppDrawer = showAppDrawerOv ?: globalShowAppDrawer

    val visibleOrderedTokens = remember(
        customSectionOrder,
        allContainers,
        allHubWidgets,
        activeContainerIds,
        activeWidgetIds,
        effectiveShowNotif,
        effectiveShowWc,
        effectiveShowAppDrawer
    ) {
        SmartHubSectionKeys.sanitizeOrder(
            rawOrder = customSectionOrder,
            containerIds = allContainers.map { it.id },
            widgetIds = allHubWidgets.map { it.id }
        ).filter { tok ->
            when {
                tok == SmartHubSectionKeys.WEATHER_CALENDAR -> effectiveShowWc
                tok == SmartHubSectionKeys.NOTIFICATIONS -> effectiveShowNotif
                tok == SmartHubSectionKeys.APP_DRAWER -> effectiveShowAppDrawer
                SmartHubSectionKeys.containerIdFrom(tok) != null ->
                    SmartHubSectionKeys.containerIdFrom(tok) in activeContainerIds
                SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                    SmartHubSectionKeys.widgetIdFrom(tok) in activeWidgetIds
                else -> false
            }
        }
    }

    fun moveVisibleToken(token: String, delta: Int) {
        val visible = visibleOrderedTokens
        val visIdx = visible.indexOf(token)
        val targetVisIdx = visIdx + delta
        if (visIdx < 0 || targetVisIdx !in visible.indices) return
        val neighborToken = visible[targetVisIdx]
        val full = SmartHubSectionKeys.sanitizeOrder(
            rawOrder = customSectionOrder,
            containerIds = allContainers.map { it.id },
            widgetIds = allHubWidgets.map { it.id }
        ).toMutableList()
        val idxA = full.indexOf(token)
        val idxB = full.indexOf(neighborToken)
        if (idxA >= 0 && idxB >= 0) {
            full[idxA] = neighborToken
            full[idxB] = token
            customSectionOrder = full
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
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
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Customize This Smart Hub",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Configure style, Floating Search, order & per-hub options",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            if (activeTab == WidgetConfigEditorTab.SHARED_SETTINGS) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 500.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Shared defaults across Smart Hub, Notifications & App Drawer widgets (saves immediately)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )

                    Text(
                        text = "Built-in Smart Hub sections (defaults)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )

                    SettingToggleRow(
                        title = "Show Weather & Calendar",
                        subtitle = "Global default for Smart Hub cards",
                        checked = sharedSettings.showWeatherCalendarCard,
                        onCheckedChange = { stateHolder.setShowWeatherCalendarCard(it) }
                    )
                    if (sharedSettings.showWeatherCalendarCard) {
                        SettingToggleRow(
                            title = "Pin Weather & Calendar at top",
                            subtitle = "Keep fixed while scrolling other Smart Hub sections",
                            checked = sharedSettings.pinWeatherCalendarInNotificationCard,
                            onCheckedChange = { stateHolder.setPinWeatherCalendarInNotificationCard(it) }
                        )
                    }

                    SettingToggleRow(
                        title = "Show Notifications",
                        subtitle = "Global default for Smart Hub cards",
                        checked = sharedSettings.showNotificationsInNotificationCard,
                        onCheckedChange = { stateHolder.setShowNotificationsInNotificationCard(it) }
                    )
                    if (sharedSettings.showNotificationsInNotificationCard) {
                        SettingToggleRow(
                            title = "Pin Notifications at top",
                            subtitle = "Keep fixed while scrolling other Smart Hub sections",
                            checked = sharedSettings.pinNotificationsInSmartHub,
                            onCheckedChange = { stateHolder.setPinNotificationsInSmartHub(it) }
                        )
                    }

                    SettingToggleRow(
                        title = "Show App Drawer in Smart Hub",
                        subtitle = "Embed App Drawer section inside Smart Hub by default",
                        checked = sharedSettings.showAppDrawerInSmartHub,
                        onCheckedChange = { stateHolder.setShowAppDrawerInSmartHub(it) }
                    )
                    if (sharedSettings.showAppDrawerInSmartHub) {
                        SettingSliderRow(
                            title = "Smart Hub App Drawer height",
                            subtitle = "Height of the embedded App Drawer section",
                            value = sharedSettings.smartHubAppDrawerHeightDp,
                            min = NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
                            max = NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP,
                            step = NotificationWidgetConfig.SMART_HUB_DRAWER_HEIGHT_STEP_DP,
                            valueSuffix = "dp",
                            onValueChange = { stateHolder.setSmartHubAppDrawerHeightDp(it) }
                        )
                    }

                    HorizontalDivider(color = palette.divider)

                    Text(
                        text = "Shared Notifications defaults",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )

                    SettingToggleRow(
                        title = "Show Notifications header bar",
                        subtitle = "Display count, history, clear all & collapse toggle",
                        checked = sharedSettings.showNotificationCardHeader,
                        onCheckedChange = { stateHolder.setShowNotificationCardHeader(it) }
                    )
                    SettingToggleRow(
                        title = "Group notifications by app",
                        subtitle = "Combine multiple alerts from the same app",
                        checked = sharedSettings.groupNotificationsByApp,
                        onCheckedChange = { stateHolder.setGroupNotificationsByApp(it) }
                    )
                    SettingToggleRow(
                        title = "Hide ongoing & non-clearable notifications",
                        subtitle = "Hide persistent & foreground alerts (media stays visible)",
                        checked = sharedSettings.hideOngoingNotifications,
                        onCheckedChange = { stateHolder.setHideOngoingNotifications(it) }
                    )
                    SettingToggleRow(
                        title = "Auto-collapse Notifications container",
                        subtitle = "Start collapsed and fold back after opening or returning Home",
                        checked = sharedSettings.autoCollapseEmptyNotifications && sharedSettings.showNotificationCardHeader,
                        onCheckedChange = { stateHolder.setAutoCollapseEmptyNotifications(it) }
                    )
                    SettingSliderRow(
                        title = "Max visible notifications",
                        subtitle = "0 = unlimited; extra items show a View all button",
                        value = sharedSettings.notificationMaxVisibleCount,
                        min = NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                        max = NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT,
                        step = 1,
                        valueSuffix = "",
                        onValueChange = { stateHolder.setNotificationMaxVisibleCount(it) }
                    )

                    Text(
                        text = "Swipe left action",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    NotificationSwipeActionRow(
                        selected = sharedSettings.notificationSwipeLeftAction,
                        onSelect = { stateHolder.setNotificationSwipeLeftAction(it) }
                    )
                    Text(
                        text = "Swipe right action",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    NotificationSwipeActionRow(
                        selected = sharedSettings.notificationSwipeRightAction,
                        onSelect = { stateHolder.setNotificationSwipeRightAction(it) }
                    )

                    HorizontalDivider(color = palette.divider)

                    Text(
                        text = "Shared App Drawer defaults",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )

                    StandaloneChoiceRow(
                        title = "Drawer layout style",
                        selected = sharedSettings.drawerLayoutStyle,
                        options = listOf(
                            DrawerLayoutStyle.ICON_GRID to DrawerLayoutStyle.ICON_GRID.label,
                            DrawerLayoutStyle.COMPACT_CHIPS to DrawerLayoutStyle.COMPACT_CHIPS.label
                        ),
                        onSelect = { stateHolder.setDrawerLayoutStyle(it) }
                    )
                    StandaloneChoiceRow(
                        title = "Drawer columns",
                        selected = sharedSettings.drawerColumns,
                        options = (HomeGridConfig.MIN_DRAWER_COLUMNS..HomeGridConfig.MAX_DRAWER_COLUMNS).map { it to "$it" },
                        onSelect = { stateHolder.setDrawerColumns(it) }
                    )
                    SettingToggleRow(
                        title = "Show Drawer control bar",
                        subtitle = "Display Search, Sort, Filter & Menu controls",
                        checked = sharedSettings.showDrawerBottomBar,
                        onCheckedChange = { stateHolder.setShowDrawerBottomBar(it) }
                    )
                    StandaloneChoiceRow(
                        title = "A–Z fast-scroll rail / pad",
                        selected = sharedSettings.drawerAzRailPosition,
                        options = DrawerAzRailPosition.entries.map { it to it.label },
                        onSelect = { stateHolder.setDrawerAzRailPosition(it) }
                    )

                    HorizontalDivider(color = palette.divider)

                    if (onOpenNotificationsSettings != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_notifications,
                            label = "Notifications appearance, filters & history",
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onOpenNotificationsSettings()
                        }
                    }
                    if (onOpenWeatherCalendarSettings != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_weather,
                            label = "Weather & Calendar settings",
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onOpenWeatherCalendarSettings()
                        }
                    }
                    if (onOpenAppDrawerSettings != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_apps,
                            label = "App Drawer settings",
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onOpenAppDrawerSettings()
                        }
                    }
                    if (onOpenAllSmartHubSettings != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_settings,
                            label = "All Smart Hub settings",
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onOpenAllSmartHubSettings()
                        }
                    }
                }
            } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionMenuRow(
                    iconRes = R.drawable.ic_apps,
                    label = "Manage sections, built-in widgets & containers",
                    tint = palette.primary
                ) {
                    onDismiss()
                    onManageGlobalContainers()
                }

                if (effectiveShowNotif) {
                    StandaloneTriStateRow(
                        title = "Pin Notifications at top",
                        globalLabel = if (globalPinNotifications) "Global (Pin)" else "Global (Normal)",
                        trueLabel = "Pin",
                        falseLabel = "Normal",
                        value = pinNotifOv,
                        onChange = { pinNotifOv = it }
                    )

                    StandaloneTriStateRow(
                        title = "Notifications header bar",
                        globalLabel = if (globalShowCardHeader) "Global (Show)" else "Global (Hide)",
                        value = showHeaderOv,
                        onChange = { showHeaderOv = it }
                    )

                    StandaloneTriStateRow(
                        title = "Group notifications by app",
                        globalLabel = if (globalGroupByApp) "Global (On)" else "Global (Off)",
                        trueLabel = "Group",
                        falseLabel = "Flat",
                        value = groupNotifOv,
                        onChange = { groupNotifOv = it }
                    )

                    SettingToggleRow(
                        title = "Custom max visible notifications",
                        subtitle = if (useCustomMaxVisible) {
                            if (customMaxVisible == 0) "Unlimited notifications in this Smart Hub"
                            else "Show up to $customMaxVisible notifications in this Smart Hub"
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
                }

                if (effectiveShowWc) {
                    StandaloneTriStateRow(
                        title = "Pin Weather & Calendar at top",
                        globalLabel = if (globalPinWeatherCalendar) "Global (Pin)" else "Global (Normal)",
                        trueLabel = "Pin",
                        falseLabel = "Normal",
                        value = pinWcOv,
                        onChange = { pinWcOv = it }
                    )
                }

                StandaloneTriStateRow(
                    title = "Outer Smart Hub background",
                    globalLabel = if (globalHideCardBackground) "Global (Hidden)" else "Global (Shown)",
                    trueLabel = "Hide",
                    falseLabel = "Show",
                    value = hideBgOv,
                    onChange = { hideBgOv = it }
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Floating Search button",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    val posOptions: List<Pair<NotificationCardSearchPosition?, String>> = listOf(
                        null to "Global",
                        NotificationCardSearchPosition.OFF to "Off",
                        NotificationCardSearchPosition.BOTTOM_LEFT to "Left",
                        NotificationCardSearchPosition.BOTTOM_CENTER to "Center",
                        NotificationCardSearchPosition.BOTTOM_RIGHT to "Right"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        posOptions.forEach { (opt, lbl) ->
                            val sel = searchPosOv == opt
                            Box(
                                modifier = Modifier
                                    .weight(if (opt == null) 1.5f else 1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                    .border(
                                        width = if (sel) 1.5.dp else 1.dp,
                                        color = if (sel) palette.primary else palette.borderSubtle,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { searchPosOv = opt }
                                    .padding(vertical = 7.dp, horizontal = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (sel) palette.onPrimaryContainer else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Per-Hub Section Order override
                HorizontalDivider(color = palette.divider)
                SettingToggleRow(
                    title = "Custom section order",
                    subtitle = if (useCustomOrder) {
                        "Arrange sections independently for this Smart Hub"
                    } else {
                        "Following global Smart Hub section order"
                    },
                    checked = useCustomOrder,
                    onCheckedChange = { enabled ->
                        useCustomOrder = enabled
                        if (enabled) {
                            customSectionOrder = SmartHubSectionKeys.sanitizeOrder(
                                rawOrder = customSectionOrder,
                                containerIds = allContainers.map { it.id },
                                widgetIds = allHubWidgets.map { it.id }
                            )
                        }
                    }
                )
                if (useCustomOrder && visibleOrderedTokens.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        visibleOrderedTokens.forEachIndexed { idx, tok ->
                            val rowTitle = when {
                                tok == SmartHubSectionKeys.WEATHER_CALENDAR -> "Weather & Calendar"
                                tok == SmartHubSectionKeys.NOTIFICATIONS -> "Notifications"
                                tok == SmartHubSectionKeys.APP_DRAWER -> "App Drawer"
                                SmartHubSectionKeys.containerIdFrom(tok) != null ->
                                    containersById[SmartHubSectionKeys.containerIdFrom(tok)]?.title ?: "Container"
                                SmartHubSectionKeys.widgetIdFrom(tok) != null ->
                                    widgetsById[SmartHubSectionKeys.widgetIdFrom(tok)]?.title ?: "Widget"
                                else -> tok
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. $rowTitle",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { moveVisibleToken(tok, -1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = "Move up",
                                        tint = if (idx > 0) palette.textPrimary else palette.textHint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { moveVisibleToken(tok, +1) },
                                    enabled = idx < visibleOrderedTokens.lastIndex,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_down),
                                        contentDescription = "Move down",
                                        tint = if (idx < visibleOrderedTokens.lastIndex) palette.textPrimary else palette.textHint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Per-Hub Notification App Filter override
                if (effectiveShowNotif && uniqueApps.isNotEmpty()) {
                    HorizontalDivider(color = palette.divider)
                    SettingToggleRow(
                        title = "Custom notification app filter",
                        subtitle = if (useCustomAppFilters) {
                            "Filter which apps' notifications appear in this Smart Hub (e.g. Work vs Personal)"
                        } else {
                            val incN = globalIncludePackages.size
                            val excN = globalExcludePackages.size
                            if (incN == 0 && excN == 0) "Following global filter (All apps)"
                            else "Following global filter ($incN included, $excN excluded)"
                        },
                        checked = useCustomAppFilters,
                        onCheckedChange = { useCustomAppFilters = it }
                    )
                    if (useCustomAppFilters) {
                        StandaloneAppFilterPickerBlock(
                            title = if (customIncludePkgs.isNotEmpty()) {
                                "Include apps (only ${customIncludePkgs.size} selected)"
                            } else {
                                "Include apps (All apps)"
                            },
                            subtitle = "Only notifications from selected apps appear in this hub",
                            expanded = showIncludePicker,
                            onToggleExpanded = { showIncludePicker = !showIncludePicker },
                            searchQuery = includeSearch,
                            onSearchQueryChange = { includeSearch = it },
                            selectedPackages = customIncludePkgs,
                            uniqueApps = uniqueApps,
                            iconShape = iconShape,
                            onTogglePackage = { pkg ->
                                customIncludePkgs = if (pkg in customIncludePkgs) {
                                    customIncludePkgs - pkg
                                } else {
                                    customExcludePkgs = customExcludePkgs - pkg
                                    (customIncludePkgs + pkg).distinct()
                                }
                            },
                            onClear = { customIncludePkgs = emptyList() }
                        )

                        StandaloneAppFilterPickerBlock(
                            title = if (customExcludePkgs.isNotEmpty()) {
                                "Exclude apps (${customExcludePkgs.size} hidden)"
                            } else {
                                "Exclude apps (None)"
                            },
                            subtitle = "Hide notifications from selected apps in this hub",
                            expanded = showExcludePicker,
                            onToggleExpanded = { showExcludePicker = !showExcludePicker },
                            searchQuery = excludeSearch,
                            onSearchQueryChange = { excludeSearch = it },
                            selectedPackages = customExcludePkgs,
                            uniqueApps = uniqueApps,
                            iconShape = iconShape,
                            onTogglePackage = { pkg ->
                                customExcludePkgs = if (pkg in customExcludePkgs) {
                                    customExcludePkgs - pkg
                                } else {
                                    customIncludePkgs = customIncludePkgs - pkg
                                    (customExcludePkgs + pkg).distinct()
                                }
                            },
                            onClear = { customExcludePkgs = emptyList() }
                        )
                    }
                }

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Custom Quick Containers",
                    subtitle = if (useCustomContainers) {
                        "Choose which Quick Containers appear in this Smart Hub"
                    } else {
                        "Showing all globally enabled containers (${allContainers.count { it.enabled }})"
                    },
                    checked = useCustomContainers,
                    onCheckedChange = { useCustomContainers = it }
                )

                if (useCustomContainers) {
                    if (allContainers.isEmpty()) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onManageGlobalContainers()
                            }
                        ) {
                            Text("Create Quick Containers →", color = palette.primary)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            allContainers.forEach { container ->
                                val isSel = container.id in selectedContainerIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedContainerIds = if (isSel) {
                                                selectedContainerIds - container.id
                                            } else {
                                                selectedContainerIds + container.id
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSel,
                                        onCheckedChange = { checked ->
                                            selectedContainerIds = if (checked) {
                                                (selectedContainerIds + container.id).distinct()
                                            } else {
                                                selectedContainerIds - container.id
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = container.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = container.sources.joinToString(" + ") { it.label } + " • " + container.style.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)
                SettingToggleRow(
                    title = "Custom Free-Grid Canvases",
                    subtitle = if (useCustomWidgets) {
                        "Choose which Free-Grid Canvases appear in this Smart Hub"
                    } else {
                        "Showing all globally enabled canvases (${allHubWidgets.count { it.enabled }})"
                    },
                    checked = useCustomWidgets,
                    onCheckedChange = { useCustomWidgets = it }
                )
                if (useCustomWidgets) {
                    if (allHubWidgets.isEmpty()) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onManageGlobalContainers()
                            }
                        ) {
                            Text("Create Free-Grid Canvas →", color = palette.primary)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            allHubWidgets.forEach { hw ->
                                val isSel = hw.id in selectedHubWidgetIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedHubWidgetIds = if (isSel) {
                                                selectedHubWidgetIds - hw.id
                                            } else {
                                                selectedHubWidgetIds + hw.id
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSel,
                                        onCheckedChange = { checked ->
                                            selectedHubWidgetIds = if (checked) {
                                                (selectedHubWidgetIds + hw.id).distinct()
                                            } else {
                                                selectedHubWidgetIds - hw.id
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = hw.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.textPrimary
                                        )
                                        val sizeLbl = if (hw.dynamicCanvasHeight) "${hw.gridColumns} cols, Auto" else "${hw.gridColumns}×${hw.gridRows}"
                                        Text(
                                            text = "Free-Grid Canvas • $sizeLbl (${hw.slots.size}w, ${hw.canvasIcons.size} icons)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                }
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
                            showNotifOv = null
                            showWcOv = null
                            showAppDrawerOv = null
                            pinNotifOv = null
                            showHeaderOv = null
                            pinWcOv = null
                            hideBgOv = null
                            searchPosOv = null
                            useCustomContainers = false
                            selectedContainerIds = allContainers.filter { it.enabled }.map { it.id }
                            useCustomWidgets = false
                            selectedHubWidgetIds = allHubWidgets.filter { it.enabled }.map { it.id }
                            useCustomOrder = false
                            customSectionOrder = SmartHubSectionKeys.sanitizeOrder(
                                rawOrder = globalSectionOrder,
                                containerIds = allContainers.map { it.id },
                                widgetIds = allHubWidgets.map { it.id }
                            )
                            groupNotifOv = null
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
                                showNotifOv,
                                pinNotifOv,
                                showHeaderOv,
                                showWcOv,
                                pinWcOv,
                                showAppDrawerOv,
                                hideBgOv,
                                searchPosOv,
                                if (useCustomContainers) selectedContainerIds else null,
                                if (useCustomWidgets) selectedHubWidgetIds else null,
                                if (useCustomOrder) customSectionOrder else null,
                                if (useCustomAppFilters) customIncludePkgs else null,
                                if (useCustomAppFilters) customExcludePkgs else null,
                                groupNotifOv,
                                if (useCustomMaxVisible) customMaxVisible else null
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


