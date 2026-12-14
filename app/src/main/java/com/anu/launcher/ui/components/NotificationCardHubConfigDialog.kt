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
import com.anu.launcher.model.HomeItem
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.model.SmartHubWidget

@Composable
fun NotificationCardHubConfigDialog(
    card: HomeItem.NotificationCard,
    allContainers: List<NotificationCardItemContainer>,
    allHubWidgets: List<SmartHubWidget> = emptyList(),
    globalShowNotifications: Boolean,
    globalShowWeatherCalendar: Boolean,
    globalPinWeatherCalendar: Boolean,
    globalSearchPosition: NotificationCardSearchPosition,
    onDismiss: () -> Unit,
    onManageGlobalContainers: () -> Unit,
    onSave: (
        showNotificationsOverride: Boolean?,
        showWeatherCalendarOverride: Boolean?,
        pinWeatherCalendarOverride: Boolean?,
        searchPositionOverride: NotificationCardSearchPosition?,
        enabledContainerIdsOverride: List<String>?,
        enabledHubWidgetIdsOverride: List<String>?
    ) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var showNotifOv by remember(card.id) { mutableStateOf(card.showNotificationsOverride) }
    var showWcOv by remember(card.id) { mutableStateOf(card.showWeatherCalendarOverride) }
    var pinWcOv by remember(card.id) { mutableStateOf(card.pinWeatherCalendarOverride) }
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
                            text = "Override sections, containers & widgets for this Smart Hub instance only",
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
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HubTriStateRow(
                    title = "Notifications section",
                    globalLabel = if (globalShowNotifications) "Global (On)" else "Global (Off)",
                    value = showNotifOv,
                    onChange = { showNotifOv = it }
                )

                HubTriStateRow(
                    title = "Weather & Calendar card",
                    globalLabel = if (globalShowWeatherCalendar) "Global (On)" else "Global (Off)",
                    value = showWcOv,
                    onChange = { showWcOv = it }
                )

                HubTriStateRow(
                    title = "Pin Weather & Calendar at top",
                    globalLabel = if (globalPinWeatherCalendar) "Global (On)" else "Global (Off)",
                    value = pinWcOv,
                    onChange = { pinWcOv = it }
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

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Custom Quick Item Containers",
                    subtitle = if (useCustomContainers) {
                        "Choose exactly which containers appear in this widget"
                    } else {
                        "Showing all globally enabled containers (${allContainers.count { it.enabled }})"
                    },
                    checked = useCustomContainers,
                    onCheckedChange = { useCustomContainers = it }
                )

                if (useCustomContainers) {
                    if (allContainers.isEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "No containers created yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onManageGlobalContainers()
                                }
                            ) {
                                Text("Create containers", color = palette.primary)
                            }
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
                        title = "Custom 3rd-Party Widgets",
                        subtitle = if (useCustomWidgets) {
                            "Choose which 3rd-party widgets appear in this Smart Hub"
                        } else {
                            "Showing all globally enabled widgets (${allHubWidgets.count { it.enabled }})"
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
                                        Text(
                                            text = when {
                                                hw.isCanvasGrid -> {
                                                    val sizeLbl = if (hw.dynamicCanvasHeight) "${hw.gridColumns} cols, Auto" else "${hw.gridColumns}×${hw.gridRows}"
                                                    "Free-Grid Canvas • $sizeLbl (${hw.slots.size}w, ${hw.canvasIcons.size} icons)"
                                                }
                                                hw.slots.size == 1 -> "Widget container • ${hw.slots.first().heightDp}dp"
                                                else -> "Widget container • ${hw.slots.size} widgets"
                                            },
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
                        showWcOv = null
                        pinWcOv = null
                        searchPosOv = null
                        useCustomContainers = false
                        selectedContainerIds = allContainers.filter { it.enabled }.map { it.id }
                        useCustomWidgets = false
                        selectedHubWidgetIds = allHubWidgets.filter { it.enabled }.map { it.id }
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
                                showWcOv,
                                pinWcOv,
                                searchPosOv,
                                if (useCustomContainers) selectedContainerIds else null,
                                if (useCustomWidgets) selectedHubWidgetIds else null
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
                true to "Show",
                false to "Hide"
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
