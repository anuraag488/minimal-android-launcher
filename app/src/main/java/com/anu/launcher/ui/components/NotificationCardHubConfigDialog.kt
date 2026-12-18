package com.anu.launcher.ui.components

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
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.FloatingSearchGestureAction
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
    @Suppress("UNUSED_PARAMETER") allApps: List<AppInfo> = emptyList(),
    @Suppress("UNUSED_PARAMETER") iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    globalShowNotifications: Boolean,
    @Suppress("UNUSED_PARAMETER") globalPinNotifications: Boolean = false,
    @Suppress("UNUSED_PARAMETER") globalShowCardHeader: Boolean = true,
    globalShowWeatherCalendar: Boolean,
    globalShowAppDrawer: Boolean = false,
    @Suppress("UNUSED_PARAMETER") globalPinWeatherCalendar: Boolean,
    globalHideCardBackground: Boolean = false,
    @Suppress("UNUSED_PARAMETER") globalSearchPosition: NotificationCardSearchPosition,
    globalSectionOrder: List<String> = emptyList(),
    @Suppress("UNUSED_PARAMETER") globalIncludePackages: List<String> = emptyList(),
    @Suppress("UNUSED_PARAMETER") globalExcludePackages: List<String> = emptyList(),
    @Suppress("UNUSED_PARAMETER") globalGroupByApp: Boolean = false,
    @Suppress("UNUSED_PARAMETER") globalMaxVisibleCount: Int = NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT,
    onOpenAllSmartHubSettings: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onOpenWeatherCalendarSettings: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onOpenNotificationsSettings: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onOpenAppDrawerSettings: (() -> Unit)? = null,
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
    val effectiveShowNotif = card.showNotificationsOverride ?: globalShowNotifications
    val effectiveShowWc = card.showWeatherCalendarOverride ?: globalShowWeatherCalendar
    val effectiveShowAppDrawer = card.showAppDrawerOverride ?: globalShowAppDrawer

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
                            text = if (activeTab == WidgetConfigEditorTab.SHARED_SETTINGS) {
                                "Shared Smart Hub layout, spacing & Floating Search settings"
                            } else {
                                "Configure background, Floating Search, order & sections for this hub"
                            },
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
                        text = "Applies across all Smart Hub widgets (saves immediately)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )

                    SettingToggleRow(
                        title = "Auto-collapse containers on Back press",
                        subtitle = "Pressing Back collapses expanded Smart Hub containers & widgets that have Auto-collapse enabled",
                        checked = sharedSettings.collapseAutoCollapseContainersOnBack,
                        onCheckedChange = { stateHolder.setCollapseAutoCollapseContainersOnBack(it) }
                    )

                    SettingToggleRow(
                        title = "Stick container headers while scrolling",
                        subtitle = "Keep container and expanded group headers pinned at the top until scrolled past",
                        checked = sharedSettings.smartHubStickyContainerHeaders,
                        onCheckedChange = { stateHolder.setSmartHubStickyContainerHeaders(it) }
                    )

                    SettingSliderRow(
                        title = "Smart Hub container spacing",
                        subtitle = "Vertical gap between sections, Quick Containers & Canvases",
                        value = sharedSettings.smartHubContainerSpacingDp,
                        min = NotificationWidgetConfig.MIN_CONTAINER_SPACING_DP,
                        max = NotificationWidgetConfig.MAX_CONTAINER_SPACING_DP,
                        step = NotificationWidgetConfig.CONTAINER_SPACING_STEP_DP,
                        valueSuffix = "dp",
                        onValueChange = { stateHolder.setSmartHubContainerSpacingDp(it) }
                    )

                    if (!sharedSettings.hideNotificationCardBackground) {
                        SettingSliderRow(
                            title = "Smart Hub card padding",
                            subtitle = "Inner padding around content inside Smart Hub (0dp = flush edges)",
                            value = sharedSettings.notificationCardPaddingDp,
                            min = NotificationWidgetConfig.MIN_CARD_PADDING_DP,
                            max = NotificationWidgetConfig.MAX_CARD_PADDING_DP,
                            step = NotificationWidgetConfig.CARD_PADDING_STEP_DP,
                            valueSuffix = "dp",
                            onValueChange = { stateHolder.setNotificationCardPaddingDp(it) }
                        )
                    }

                    SettingToggleRow(
                        title = "Hide Smart Hub background (default)",
                        subtitle = "Remove the outer Smart Hub frame & border when not overridden per hub",
                        checked = sharedSettings.hideNotificationCardBackground,
                        onCheckedChange = { stateHolder.setHideNotificationCardBackground(it) }
                    )

                    HorizontalDivider(color = palette.divider)

                    Text(
                        text = "Floating Search button (default)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NotificationCardSearchPosition.entries.forEach { pos ->
                            val isSelected = pos == sharedSettings.notificationCardSearchPosition
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) palette.primary else palette.borderSubtle,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { stateHolder.setNotificationCardSearchPosition(pos) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (pos) {
                                        NotificationCardSearchPosition.OFF -> "Off"
                                        NotificationCardSearchPosition.BOTTOM_LEFT -> "Left"
                                        NotificationCardSearchPosition.BOTTOM_CENTER -> "Center"
                                        NotificationCardSearchPosition.BOTTOM_RIGHT -> "Right"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (sharedSettings.notificationCardSearchPosition != NotificationCardSearchPosition.OFF ||
                        (searchPosOv != null && searchPosOv != NotificationCardSearchPosition.OFF)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Floating Search gestures",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary
                            )
                            val tapOptions = remember {
                                listOf(
                                    FloatingSearchGestureAction.OFF,
                                    FloatingSearchGestureAction.OPEN_DRAWER,
                                    FloatingSearchGestureAction.OPEN_SEARCH,
                                    FloatingSearchGestureAction.EXPAND_ACTIONS,
                                    FloatingSearchGestureAction.LOCK_SCREEN
                                )
                            }
                            val dragOrHoldOptions = remember { FloatingSearchGestureAction.entries }

                            FloatingSearchGestureRow(
                                label = "Tap",
                                selected = sharedSettings.floatingSearchTapAction,
                                options = tapOptions,
                                onSelect = { stateHolder.setFloatingSearchTapAction(it) }
                            )
                            FloatingSearchGestureRow(
                                label = "Long press",
                                selected = sharedSettings.floatingSearchLongPressAction,
                                options = dragOrHoldOptions,
                                onSelect = { stateHolder.setFloatingSearchLongPressAction(it) }
                            )
                            FloatingSearchGestureRow(
                                label = "Swipe up",
                                selected = sharedSettings.floatingSearchSwipeUpAction,
                                options = dragOrHoldOptions,
                                onSelect = { stateHolder.setFloatingSearchSwipeUpAction(it) }
                            )
                            FloatingSearchGestureRow(
                                label = "Slide left / right",
                                selected = sharedSettings.floatingSearchSlideAction,
                                options = dragOrHoldOptions,
                                onSelect = { stateHolder.setFloatingSearchSlideAction(it) }
                            )

                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Action buttons order (left → right)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary
                            )
                            val orderedExtraButtons = remember(sharedSettings.floatingSearchButtonOrder) {
                                FloatingSearchExtraButton.sanitizeOrder(sharedSettings.floatingSearchButtonOrder)
                            }
                            orderedExtraButtons.forEachIndexed { idx, btn ->
                                val btnIconRes = when (btn) {
                                    FloatingSearchExtraButton.SORT -> R.drawable.ic_sort
                                    FloatingSearchExtraButton.FILTER -> R.drawable.ic_filter_list
                                    FloatingSearchExtraButton.MENU -> R.drawable.ic_more_vert
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(btnIconRes),
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${idx + 1}. ${btn.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { stateHolder.moveFloatingSearchButtonOrder(btn, -1) },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_arrow_up),
                                            contentDescription = "Move ${btn.label} left",
                                            tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { stateHolder.moveFloatingSearchButtonOrder(btn, +1) },
                                        enabled = idx < orderedExtraButtons.lastIndex,
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_arrow_down),
                                            contentDescription = "Move ${btn.label} right",
                                            tint = if (idx < orderedExtraButtons.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (onOpenAllSmartHubSettings != null) {
                        HorizontalDivider(color = palette.divider)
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
                                card.showNotificationsOverride,
                                card.pinNotificationsOverride,
                                card.showCardHeaderOverride,
                                card.showWeatherCalendarOverride,
                                card.pinWeatherCalendarOverride,
                                card.showAppDrawerOverride,
                                hideBgOv,
                                searchPosOv,
                                if (useCustomContainers) selectedContainerIds else null,
                                if (useCustomWidgets) selectedHubWidgetIds else null,
                                if (useCustomOrder) customSectionOrder else null,
                                card.notificationIncludePackagesOverride,
                                card.notificationExcludePackagesOverride,
                                card.groupNotificationsOverride,
                                card.maxVisibleCountOverride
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
