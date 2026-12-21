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
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.model.SmartHubSearchPosition
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartHubBuiltinWidget
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.ui.theme.WallpaperBlurRepository

@Composable
fun SmartHubConfigDialog(
    card: HomeItem.SmartHub,
    stateHolder: LauncherStateHolder,
    allContainers: List<SmartHubItemContainer>,
    allHubWidgets: List<SmartHubWidget> = emptyList(),
    allHubBuiltins: List<SmartHubBuiltinWidget> = emptyList(),
    useBuiltinEntities: Boolean = false,
    onSaveBuiltinIdsOverride: ((List<String>?) -> Unit)? = null,
    globalShowNotifications: Boolean,
    globalShowWeatherCalendar: Boolean,
    globalShowAppDrawer: Boolean = false,
    globalHideBackground: Boolean = false,
    globalBlurBackground: Boolean = true,
    globalSectionOrder: List<String> = emptyList(),
    onOpenAllSmartHubSettings: (() -> Unit)? = null,
    onRequestWallpaperBlurPermission: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onManageGlobalContainers: () -> Unit,
    onSave: (
        showNotificationsOverride: Boolean?,
        showWeatherCalendarOverride: Boolean?,
        showAppDrawerOverride: Boolean?,
        hideBackgroundOverride: Boolean?,
        blurBackgroundOverride: Boolean?,
        searchPositionOverride: SmartHubSearchPosition?,
        enabledContainerIdsOverride: List<String>?,
        enabledHubWidgetIdsOverride: List<String>?,
        sectionOrderOverride: List<String>?
    ) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val sharedSettings = stateHolder.state.settings
    var activeTab by remember(card.id) { mutableStateOf(WidgetConfigEditorTab.THIS_WIDGET) }

    var showNotifOv by remember(card.id) { mutableStateOf(card.showNotificationsOverride) }
    var showWcOv by remember(card.id) { mutableStateOf(card.showWeatherCalendarOverride) }
    var showAppDrawerOv by remember(card.id) { mutableStateOf(card.showAppDrawerOverride) }
    var hideBgOv by remember(card.id) { mutableStateOf(card.hideBackgroundOverride) }
    var blurBgOv by remember(card.id) { mutableStateOf(card.blurBackgroundOverride) }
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
    var useCustomBuiltins by remember(card.id) { mutableStateOf(card.enabledBuiltinIdsOverride != null) }
    var selectedBuiltinIds by remember(card.id) {
        mutableStateOf(
            card.enabledBuiltinIdsOverride ?: allHubBuiltins.filter { it.enabled }.map { it.id }
        )
    }
    var useCustomOrder by remember(card.id) { mutableStateOf(card.sectionOrderOverride != null) }
    var customSectionOrder by remember(card.id) {
        mutableStateOf(
            SmartHubSectionKeys.sanitizeOrder(
                rawOrder = card.sectionOrderOverride ?: globalSectionOrder,
                containerIds = allContainers.map { it.id },
                widgetIds = allHubWidgets.map { it.id },
                builtinIds = if (useBuiltinEntities) allHubBuiltins.map { it.id } else emptyList(),
                includeLegacyBuiltins = !useBuiltinEntities
            )
        )
    }

    val containersById = remember(allContainers) { allContainers.associateBy { it.id } }
    val widgetsById = remember(allHubWidgets) { allHubWidgets.associateBy { it.id } }
    val builtinsById = remember(allHubBuiltins) { allHubBuiltins.associateBy { it.id } }

    val activeContainerIds = remember(useCustomContainers, selectedContainerIds, allContainers) {
        if (useCustomContainers) selectedContainerIds.toSet()
        else allContainers.filter { it.enabled }.mapTo(HashSet()) { it.id }
    }
    val activeWidgetIds = remember(useCustomWidgets, selectedHubWidgetIds, allHubWidgets) {
        if (useCustomWidgets) selectedHubWidgetIds.toSet()
        else allHubWidgets.filter { it.enabled }.mapTo(HashSet()) { it.id }
    }
    val activeBuiltinIds = remember(useCustomBuiltins, selectedBuiltinIds, allHubBuiltins) {
        if (useCustomBuiltins) selectedBuiltinIds.toSet()
        else allHubBuiltins.filter { it.enabled }.mapTo(HashSet()) { it.id }
    }
    val effectiveShowNotif = showNotifOv ?: globalShowNotifications
    val effectiveShowWc = showWcOv ?: globalShowWeatherCalendar
    val effectiveShowAppDrawer = showAppDrawerOv ?: globalShowAppDrawer

    val visibleOrderedTokens = remember(
        customSectionOrder,
        allContainers,
        allHubWidgets,
        allHubBuiltins,
        useBuiltinEntities,
        activeContainerIds,
        activeWidgetIds,
        activeBuiltinIds,
        effectiveShowNotif,
        effectiveShowWc,
        effectiveShowAppDrawer
    ) {
        SmartHubSectionKeys.sanitizeOrder(
            rawOrder = customSectionOrder,
            containerIds = allContainers.map { it.id },
            widgetIds = allHubWidgets.map { it.id },
            builtinIds = if (useBuiltinEntities) allHubBuiltins.map { it.id } else emptyList(),
            includeLegacyBuiltins = !useBuiltinEntities
        ).filter { tok ->
            when {
                useBuiltinEntities && SmartHubSectionKeys.builtinIdFrom(tok) != null ->
                    SmartHubSectionKeys.builtinIdFrom(tok) in activeBuiltinIds
                !useBuiltinEntities && tok == SmartHubSectionKeys.WEATHER_CALENDAR -> effectiveShowWc
                !useBuiltinEntities && tok == SmartHubSectionKeys.NOTIFICATIONS -> effectiveShowNotif
                !useBuiltinEntities && tok == SmartHubSectionKeys.APP_DRAWER -> effectiveShowAppDrawer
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
            widgetIds = allHubWidgets.map { it.id },
            builtinIds = if (useBuiltinEntities) allHubBuiltins.map { it.id } else emptyList(),
            includeLegacyBuiltins = !useBuiltinEntities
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
                            tint = palette.onPrimaryContainer,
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
                        onCheckedChange = { stateHolder.updateSettings { copy(collapseAutoCollapseContainersOnBack = it) } }
                    )

                    SettingToggleRow(
                        title = "Stick container headers while scrolling",
                        subtitle = "Keep container and expanded group headers pinned at the top until scrolled past",
                        checked = sharedSettings.smartHubStickyContainerHeaders,
                        onCheckedChange = { stateHolder.updateSettings { copy(smartHubStickyContainerHeaders = it) } }
                    )

                    SettingToggleRow(
                        title = "Pin scrolled headers collapsed at top",
                        subtitle = "Keep scrolled-past container headers pinned collapsed at the top of Smart Hub",
                        checked = sharedSettings.smartHubPinCollapsedScrolledHeaders,
                        onCheckedChange = { stateHolder.updateSettings { copy(smartHubPinCollapsedScrolledHeaders = it) } }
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

                    if (!sharedSettings.hideSmartHubBackground) {
                        SettingSliderRow(
                            title = "Smart Hub card padding",
                            subtitle = "Inner padding around content inside Smart Hub (0dp = flush edges)",
                            value = sharedSettings.smartHubPaddingDp,
                            min = NotificationWidgetConfig.MIN_CARD_PADDING_DP,
                            max = NotificationWidgetConfig.MAX_CARD_PADDING_DP,
                            step = NotificationWidgetConfig.CARD_PADDING_STEP_DP,
                            valueSuffix = "dp",
                            onValueChange = { stateHolder.setSmartHubPaddingDp(it) }
                        )
                    }

                    SettingToggleRow(
                        title = "Hide Smart Hub background (default)",
                        subtitle = "Remove the outer Smart Hub frame & border when not overridden per hub",
                        checked = sharedSettings.hideSmartHubBackground,
                        onCheckedChange = { stateHolder.updateSettings { copy(hideSmartHubBackground = it) } }
                    )

                    SettingToggleRow(
                        title = "Blur Smart Hub (default)",
                        subtitle = if (sharedSettings.widgetBlurEnabled) {
                            "Apply vibrant wallpaper blur behind Smart Hub and its section cards"
                        } else {
                            "Apply vibrant wallpaper blur behind Smart Hub (enabling turns on Vibrant wallpaper blur)"
                        },
                        checked = sharedSettings.blurSmartHubBackground && sharedSettings.widgetBlurEnabled,
                        onCheckedChange = { enabled ->
                            stateHolder.updateSettings {
                                if (enabled) copy(blurSmartHubBackground = true, widgetBlurEnabled = true)
                                else copy(blurSmartHubBackground = false)
                            }
                            if (enabled && !WallpaperBlurRepository.hasWallpaperReadAccess(context)) {
                                onRequestWallpaperBlurPermission?.invoke()
                            }
                        }
                    )

                    HorizontalDivider(color = palette.divider)

                    Text(
                        text = "Floating Search button (default)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    SharedFloatingSearchControls(
                        settings = sharedSettings,
                        stateHolder = stateHolder,
                        forceShowGestures = searchPosOv != null && searchPosOv != SmartHubSearchPosition.OFF,
                        compactPositionButtons = true
                    )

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

                    if (useBuiltinEntities) {
                        SettingToggleRow(
                            title = "Custom Built-in Widgets",
                            subtitle = if (useCustomBuiltins) {
                                "Choose which built-in widgets appear in this Smart Hub"
                            } else {
                                "Showing all globally enabled built-in widgets (${allHubBuiltins.count { it.enabled }})"
                            },
                            checked = useCustomBuiltins,
                            onCheckedChange = { useCustomBuiltins = it }
                        )
                        if (useCustomBuiltins) {
                            if (allHubBuiltins.isEmpty()) {
                                TextButton(
                                    onClick = {
                                        onDismiss()
                                        onManageGlobalContainers()
                                    }
                                ) {
                                    Text("Add Built-in Widgets →", color = palette.primary)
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
                                    allHubBuiltins.forEach { bw ->
                                        val isSel = bw.id in selectedBuiltinIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    selectedBuiltinIds = if (isSel) {
                                                        selectedBuiltinIds - bw.id
                                                    } else {
                                                        selectedBuiltinIds + bw.id
                                                    }
                                                }
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isSel,
                                                onCheckedChange = { checked ->
                                                    selectedBuiltinIds = if (checked) {
                                                        (selectedBuiltinIds + bw.id).distinct()
                                                    } else {
                                                        selectedBuiltinIds - bw.id
                                                    }
                                                }
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = bw.title,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = palette.textPrimary
                                                )
                                                Text(
                                                    text = SmartHubBuiltinRegistry[bw.type].summary(bw, sharedSettings),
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
                    } else {
                        StandaloneTriStateRow(
                            title = "Weather & Calendar widget",
                            globalLabel = if (globalShowWeatherCalendar) "Global (On)" else "Global (Off)",
                            trueLabel = "Show",
                            falseLabel = "Hide",
                            value = showWcOv,
                            onChange = { showWcOv = it }
                        )

                        StandaloneTriStateRow(
                            title = "Notifications widget",
                            globalLabel = if (globalShowNotifications) "Global (On)" else "Global (Off)",
                            trueLabel = "Show",
                            falseLabel = "Hide",
                            value = showNotifOv,
                            onChange = { showNotifOv = it }
                        )

                        StandaloneTriStateRow(
                            title = "App Drawer widget",
                            globalLabel = if (globalShowAppDrawer) "Global (On)" else "Global (Off)",
                            trueLabel = "Show",
                            falseLabel = "Hide",
                            value = showAppDrawerOv,
                            onChange = { showAppDrawerOv = it }
                        )
                    }

                    HorizontalDivider(color = palette.divider)

                    StandaloneTriStateRow(
                        title = "Outer Smart Hub background",
                        globalLabel = if (globalHideBackground) "Global (Hidden)" else "Global (Shown)",
                        trueLabel = "Hide",
                        falseLabel = "Show",
                        value = hideBgOv,
                        onChange = { hideBgOv = it }
                    )

                    StandaloneTriStateRow(
                        title = "Smart Hub blur",
                        globalLabel = if (globalBlurBackground && sharedSettings.widgetBlurEnabled) "Global (On)" else "Global (Off)",
                        trueLabel = "On",
                        falseLabel = "Off",
                        value = blurBgOv,
                        onChange = { next -> blurBgOv = next }
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Floating Search button",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        val posOptions: List<Pair<SmartHubSearchPosition?, String>> = listOf(
                            null to "Global",
                            SmartHubSearchPosition.OFF to "Off",
                            SmartHubSearchPosition.BOTTOM_LEFT to "Left",
                            SmartHubSearchPosition.BOTTOM_CENTER to "Center",
                            SmartHubSearchPosition.BOTTOM_RIGHT to "Right"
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
                                    widgetIds = allHubWidgets.map { it.id },
                                    builtinIds = if (useBuiltinEntities) allHubBuiltins.map { it.id } else emptyList(), /* config_order_toggle_builtins_v6 */
                                    includeLegacyBuiltins = !useBuiltinEntities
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
                                    SmartHubSectionKeys.builtinIdFrom(tok) != null ->
                                        builtinsById[SmartHubSectionKeys.builtinIdFrom(tok)]?.title ?: "Built-in"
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
                            showNotifOv = null
                            showWcOv = null
                            showAppDrawerOv = null
                            hideBgOv = null
                            blurBgOv = null
                            searchPosOv = null
                            useCustomContainers = false
                            selectedContainerIds = allContainers.filter { it.enabled }.map { it.id }
                            useCustomWidgets = false
                            selectedHubWidgetIds = allHubWidgets.filter { it.enabled }.map { it.id }
                            useCustomBuiltins = false
                            selectedBuiltinIds = allHubBuiltins.filter { it.enabled }.map { it.id }
                            useCustomOrder = false
                            customSectionOrder = SmartHubSectionKeys.sanitizeOrder(
                                rawOrder = globalSectionOrder,
                                containerIds = allContainers.map { it.id },
                                widgetIds = allHubWidgets.map { it.id },
                                builtinIds = if (useBuiltinEntities) allHubBuiltins.map { it.id } else emptyList(),
                                includeLegacyBuiltins = !useBuiltinEntities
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
                            if (useBuiltinEntities) {
                                onSaveBuiltinIdsOverride?.invoke(if (useCustomBuiltins) selectedBuiltinIds else null)
                            }
                            onSave(
                                showNotifOv,
                                showWcOv,
                                showAppDrawerOv,
                                hideBgOv,
                                blurBgOv,
                                searchPosOv,
                                if (useCustomContainers) selectedContainerIds else null,
                                if (useCustomWidgets) selectedHubWidgetIds else null,
                                if (useCustomOrder) customSectionOrder else null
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
