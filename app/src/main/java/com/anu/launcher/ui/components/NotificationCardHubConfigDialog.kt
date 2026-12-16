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
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.SmartHubWidget
import com.anu.launcher.ui.theme.LocalLauncherPalette

@Composable
fun NotificationCardHubConfigDialog(
    card: HomeItem.NotificationCard,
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
        notificationExcludePackagesOverride: List<String>?
    ) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var showNotifOv by remember(card.id) { mutableStateOf(card.showNotificationsOverride) }
    var pinNotifOv by remember(card.id) { mutableStateOf(card.pinNotificationsOverride) }
    var showHeaderOv by remember(card.id) { mutableStateOf(card.showCardHeaderOverride) }
    var showWcOv by remember(card.id) { mutableStateOf(card.showWeatherCalendarOverride) }
    var pinWcOv by remember(card.id) { mutableStateOf(card.pinWeatherCalendarOverride) }
    var showAppDrawerOv by remember(card.id) { mutableStateOf(card.showAppDrawerOverride) }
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
                            text = "Override sections, order, style, filters, containers & widgets for this Smart Hub only",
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HubTriStateRow(
                    title = "Notifications section",
                    globalLabel = if (globalShowNotifications) "Global (On)" else "Global (Off)",
                    value = showNotifOv,
                    onChange = { showNotifOv = it }
                )

                if (effectiveShowNotif) {
                    HubTriStateRow(
                        title = "Pin Notifications at top",
                        globalLabel = if (globalPinNotifications) "Global (Pin)" else "Global (Normal)",
                        trueLabel = "Pin",
                        falseLabel = "Normal",
                        value = pinNotifOv,
                        onChange = { pinNotifOv = it }
                    )

                    HubTriStateRow(
                        title = "Notifications header bar",
                        globalLabel = if (globalShowCardHeader) "Global (Show)" else "Global (Hide)",
                        value = showHeaderOv,
                        onChange = { showHeaderOv = it }
                    )
                }

                HubTriStateRow(
                    title = "Weather & Calendar card",
                    globalLabel = if (globalShowWeatherCalendar) "Global (On)" else "Global (Off)",
                    value = showWcOv,
                    onChange = { showWcOv = it }
                )

                if (effectiveShowWc) {
                    HubTriStateRow(
                        title = "Pin Weather & Calendar at top",
                        globalLabel = if (globalPinWeatherCalendar) "Global (Pin)" else "Global (Normal)",
                        trueLabel = "Pin",
                        falseLabel = "Normal",
                        value = pinWcOv,
                        onChange = { pinWcOv = it }
                    )
                }

                HubTriStateRow(
                    title = "App Drawer widget",
                    globalLabel = if (globalShowAppDrawer) "Global (On)" else "Global (Off)",
                    value = showAppDrawerOv,
                    onChange = { showAppDrawerOv = it }
                )

                HubTriStateRow(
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
                        null to "Global (${globalSearchPosition.label})",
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
                                    text = if (opt == null) "Global" else lbl,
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showIncludePicker = !showIncludePicker }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (customIncludePkgs.isNotEmpty()) {
                                            "Include apps (only ${customIncludePkgs.size} selected)"
                                        } else {
                                            "Include apps (All apps)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Only notifications from selected apps appear in this hub",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                                Icon(
                                    painter = painterResource(if (showIncludePicker) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (showIncludePicker) {
                                val incSet = customIncludePkgs.toSet()
                                val filtered = remember(uniqueApps, includeSearch, incSet) {
                                    val q = includeSearch.trim()
                                    if (q.isEmpty()) {
                                        uniqueApps.sortedByDescending { it.packageName in incSet }
                                    } else {
                                        uniqueApps.mapNotNull { app ->
                                            val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                                            if (rank >= 0) app to rank else null
                                        }.sortedWith(
                                            compareBy<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.label.lowercase() }
                                        ).map { it.first }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = includeSearch,
                                        onValueChange = { includeSearch = it },
                                        placeholder = { Text("Search apps to include…") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (customIncludePkgs.isNotEmpty()) {
                                        TextButton(onClick = { customIncludePkgs = emptyList() }) {
                                            Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 150.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    filtered.take(80).forEach { app ->
                                        val sel = app.packageName in incSet
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    customIncludePkgs = if (sel) customIncludePkgs - app.packageName
                                                    else (customIncludePkgs + app.packageName).distinct()
                                                }
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = sel,
                                                onCheckedChange = { checked ->
                                                    customIncludePkgs = if (checked) (customIncludePkgs + app.packageName).distinct()
                                                    else customIncludePkgs - app.packageName
                                                }
                                            )
                                            AppIconImage(app = app, size = 20.dp, iconShape = iconShape)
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

                            HorizontalDivider(color = palette.divider)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showExcludePicker = !showExcludePicker }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (customExcludePkgs.isNotEmpty()) {
                                            "Exclude apps (${customExcludePkgs.size} hidden)"
                                        } else {
                                            "Exclude apps (None)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Hide notifications from selected apps in this hub",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                                Icon(
                                    painter = painterResource(if (showExcludePicker) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (showExcludePicker) {
                                val excSet = customExcludePkgs.toSet()
                                val filtered = remember(uniqueApps, excludeSearch, excSet) {
                                    val q = excludeSearch.trim()
                                    if (q.isEmpty()) {
                                        uniqueApps.sortedByDescending { it.packageName in excSet }
                                    } else {
                                        uniqueApps.mapNotNull { app ->
                                            val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                                            if (rank >= 0) app to rank else null
                                        }.sortedWith(
                                            compareBy<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.label.lowercase() }
                                        ).map { it.first }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = excludeSearch,
                                        onValueChange = { excludeSearch = it },
                                        placeholder = { Text("Search apps to exclude…") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (customExcludePkgs.isNotEmpty()) {
                                        TextButton(onClick = { customExcludePkgs = emptyList() }) {
                                            Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 150.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    filtered.take(80).forEach { app ->
                                        val sel = app.packageName in excSet
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    customExcludePkgs = if (sel) customExcludePkgs - app.packageName
                                                    else (customExcludePkgs + app.packageName).distinct()
                                                }
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = sel,
                                                onCheckedChange = { checked ->
                                                    customExcludePkgs = if (checked) (customExcludePkgs + app.packageName).distinct()
                                                    else customExcludePkgs - app.packageName
                                                }
                                            )
                                            AppIconImage(app = app, size = 20.dp, iconShape = iconShape)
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

                if (allHubWidgets.isNotEmpty()) {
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
                        showNotifOv = null
                        pinNotifOv = null
                        showHeaderOv = null
                        showWcOv = null
                        pinWcOv = null
                        showAppDrawerOv = null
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

@Composable
private fun HubTriStateRow(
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
            val options: List<Pair<Boolean?, String>> = listOf(
                null to globalLabel,
                true to trueLabel,
                false to falseLabel
            )
            options.forEach { (opt, lbl) ->
                val sel = value == opt
                Box(
                    modifier = Modifier
                        .weight(if (opt == null) 1.4f else 1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) palette.primaryContainer else palette.cardSurfaceSubtle)
                        .border(
                            width = if (sel) 1.5.dp else 1.dp,
                            color = if (sel) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onChange(opt) }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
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
}
