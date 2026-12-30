package com.anu.launcher.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.resetHomeItemFreeform
import com.anu.launcher.data.resizeHomeItemFreeform
import com.anu.launcher.model.FreeformRect
import com.anu.launcher.model.HomeItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.PillShape
import kotlin.math.roundToInt

/**
 * Precision X / Y / W / H sheet for any Home item (Widget, Built-in Card, Folder, App, Shortcut, Contact).
 * Provides live sliders, fine -/+ steppers, quick alignment actions, magnetic snap toggle,
 * and one-tap jump to direct 8-handle resize mode.
 */
@Composable
internal fun HomeItemPositionSizeSheetDialog(
    item: HomeItem,
    itemLabel: String,
    pageIndex: Int,
    viewportHeightDp: Float,
    stateHolder: LauncherStateHolder,
    onOpenResizeHandles: () -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val state = stateHolder.state
    val page = state.pages.getOrNull(pageIndex)
    val safeViewportDp = viewportHeightDp.coerceAtLeast(320f)
    val rect = item.resolvedFreeformRect(state.subColumns, state.subRows, safeViewportDp)
    val minW = item.minFreeformWidthPct(state.subColumns)
    val minH = item.minFreeformHeightDp()
    val constrainedToViewport = item.pinMode.isPinned || page?.verticalScrollEnabled != true
    val maxHeightDp = if (constrainedToViewport) safeViewportDp else 1400f
    val maxYDp = if (constrainedToViewport) {
        (safeViewportDp - rect.heightDp).coerceAtLeast(0f)
    } else {
        maxOf(safeViewportDp, rect.yDp + 500f).coerceAtMost(FreeformRect.MAX_Y_DP)
    }
    val maxXPct = (100f - rect.widthPct).coerceAtLeast(0f)
    val snapOn = state.settings.freeformSnapEnabled
    val xStep = if (snapOn) 2f else 1f
    val yStep = if (snapOn) 4f else 2f

    fun applyRect(next: FreeformRect) {
        stateHolder.resizeHomeItemFreeform(item.id, next, safeViewportDp)
    }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Position & size",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$itemLabel • ${rect.xPct.roundToInt()}%, ${rect.yDp.roundToInt()}dp • ${rect.widthPct.roundToInt()}%×${rect.heightDp.roundToInt()}dp",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Close",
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
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick alignment & sizing pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickLayoutPill("Full width") {
                        applyRect(rect.copy(xPct = 0f, widthPct = 100f))
                    }
                    QuickLayoutPill("Center X") {
                        applyRect(rect.copy(xPct = ((100f - rect.widthPct) * 0.5f).coerceAtLeast(0f)))
                    }
                    QuickLayoutPill("Half width") {
                        val w = 50f.coerceAtLeast(minW)
                        applyRect(rect.copy(xPct = rect.xPct.coerceAtMost(100f - w), widthPct = w))
                    }
                    QuickLayoutPill("Top 0dp") {
                        applyRect(rect.copy(yDp = 0f))
                    }
                    QuickLayoutPill("Bottom") {
                        val bottomY = (safeViewportDp - rect.heightDp).coerceAtLeast(0f)
                        applyRect(rect.copy(yDp = bottomY))
                    }
                    if (item.freeformRect != null) {
                        QuickLayoutPill("Reset to grid") {
                            stateHolder.resetHomeItemFreeform(item.id)
                            onShowToast("Reset '$itemLabel' to grid bounds")
                        }
                    }
                }

                PositionAxisControlRow(
                    label = "X position",
                    valueText = "${rect.xPct.roundToInt()}%",
                    value = rect.xPct,
                    min = 0f,
                    max = maxXPct.coerceAtLeast(1f),
                    enabled = maxXPct >= 0.5f,
                    step = xStep,
                    onChange = { nextX ->
                        applyRect(rect.copy(xPct = nextX.coerceIn(0f, maxXPct)))
                    }
                )

                PositionAxisControlRow(
                    label = "Y position",
                    valueText = "${rect.yDp.roundToInt()}dp",
                    value = rect.yDp,
                    min = 0f,
                    max = maxYDp.coerceAtLeast(1f),
                    enabled = maxYDp >= 1f,
                    step = yStep,
                    onChange = { nextY ->
                        applyRect(rect.copy(yDp = nextY.coerceIn(0f, maxYDp)))
                    }
                )

                PositionAxisControlRow(
                    label = "Width",
                    valueText = "${rect.widthPct.roundToInt()}%",
                    value = rect.widthPct,
                    min = minW,
                    max = 100f,
                    enabled = 100f > minW,
                    step = xStep,
                    onChange = { nextW ->
                        val w = nextW.coerceIn(minW, 100f)
                        applyRect(rect.copy(xPct = rect.xPct.coerceAtMost(100f - w), widthPct = w))
                    }
                )

                PositionAxisControlRow(
                    label = "Height",
                    valueText = "${rect.heightDp.roundToInt()}dp",
                    value = rect.heightDp,
                    min = minH,
                    max = maxHeightDp.coerceAtLeast(minH + 1f),
                    enabled = maxHeightDp > minH,
                    step = if (snapOn) 8f else 4f,
                    onChange = { nextH ->
                        val h = nextH.coerceIn(minH, maxHeightDp)
                        val clampedY = if (constrainedToViewport) rect.yDp.coerceAtMost((safeViewportDp - h).coerceAtLeast(0f)) else rect.yDp
                        applyRect(rect.copy(yDp = clampedY, heightDp = h))
                    }
                )

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Magnetic snap guides",
                    subtitle = "Snap edges & centers to page lines and neighboring items while dragging or resizing",
                    checked = snapOn,
                    onCheckedChange = { enabled ->
                        stateHolder.updateSettings { copy(freeformSnapEnabled = enabled) }
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onOpenResizeHandles()
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_resize),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Drag handles")
                }
                TextButton(onClick = onDismiss) {
                    Text("Done", color = palette.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun QuickLayoutPill(
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .clip(PillShape)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, PillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun PositionAxisControlRow(
    label: String,
    valueText: String,
    value: Float,
    min: Float,
    max: Float,
    enabled: Boolean,
    step: Float,
    onChange: (Float) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val safeMax = max.coerceAtLeast(min + 0.01f)
    val clamped = value.coerceIn(min, safeMax)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onChange((clamped - step).coerceIn(min, safeMax)) },
                enabled = enabled && clamped > min + 0.05f,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_remove),
                    contentDescription = "Decrease $label",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            IconButton(
                onClick = { onChange((clamped + step).coerceIn(min, safeMax)) },
                enabled = enabled && clamped < safeMax - 0.05f,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = "Increase $label",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Slider(
            value = clamped,
            onValueChange = { raw ->
                val snapped = (raw / step).roundToInt() * step
                onChange(snapped.coerceIn(min, safeMax))
            },
            valueRange = min..safeMax,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = palette.primary,
                activeTrackColor = palette.primary,
                inactiveTrackColor = palette.borderSubtle
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
