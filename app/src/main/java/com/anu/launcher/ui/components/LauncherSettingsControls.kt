package com.anu.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import kotlin.math.roundToInt
import kotlin.math.abs

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CollapsibleSettingsSection(
    iconRes: Int,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val sectionShape = MaterialTheme.shapes.medium
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(sectionShape)
            .background(if (expanded) palette.cardSurface else palette.cardSurfaceSubtle)
            .border(
                width = 1.dp,
                color = if (expanded) palette.primary.copy(alpha = 0.45f) else palette.borderSubtle,
                shape = sectionShape
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(rememberLauncherIconShape())
                    .background(if (expanded) palette.primaryContainer else palette.cardSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (expanded) palette.onPrimaryContainer else palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = if (expanded) palette.primary else palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
            ) {
                HorizontalDivider(color = palette.divider)
                Spacer(modifier = Modifier.height(10.dp))
                content()
            }
        }
    }
}

@Composable
internal fun LauncherSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        thumbContent = if (checked) {
            {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
        } else {
            null
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun <T> ExpressiveConnectedButtonGroup(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    unselectedSurface: Color = LocalLauncherPalette.current.cardSurfaceSubtle
) {
    val palette = LocalLauncherPalette.current
    val baseRadius = LocalLauncherCornerRadiusDp.current
    val sharpShapes = remember {
        val sq = RoundedCornerShape(0.dp)
        ToggleButtonShapes(shape = sq, pressedShape = sq, checkedShape = sq)
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selected
            val shapes = when {
                baseRadius == 0 -> sharpShapes
                options.size == 1 -> ToggleButtonDefaults.shapesFor(ButtonDefaults.MinHeight)
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = isSelected,
                onCheckedChange = { onSelect(option) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                shapes = shapes,
                colors = ToggleButtonDefaults.colors(
                    containerColor = unselectedSurface,
                    contentColor = palette.textPrimary,
                    checkedContainerColor = palette.primaryContainer,
                    checkedContentColor = palette.onPrimaryContainer
                ),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) palette.primary else palette.borderSubtle
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
            ) {
                Text(
                    text = labelOf(option),
                    style = if (isSelected) MaterialTheme.typography.labelMediumEmphasized else MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal data class SplitButtonMenuOption(
    val label: String,
    val iconRes: Int,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LauncherSplitActionButton(
    primaryLabel: String,
    primaryIconRes: Int,
    onPrimaryClick: () -> Unit,
    menuOptions: List<SplitButtonMenuOption>,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    var expanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "split_btn_chevron"
    )
    val tonalColors = ButtonDefaults.filledTonalButtonColors(
        containerColor = palette.primaryContainer,
        contentColor = palette.onPrimaryContainer
    )
    Box(modifier = modifier) {
        SplitButtonLayout(
            leadingButton = {
                SplitButtonDefaults.TonalLeadingButton(
                    onClick = onPrimaryClick,
                    colors = tonalColors
                ) {
                    Icon(
                        painter = painterResource(primaryIconRes),
                        contentDescription = null,
                        modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize)
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            trailingButton = {
                SplitButtonDefaults.TonalTrailingButton(
                    checked = expanded,
                    onCheckedChange = { expanded = it },
                    colors = tonalColors
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_down),
                        contentDescription = "More $primaryLabel options",
                        modifier = Modifier
                            .size(SplitButtonDefaults.TrailingIconSize)
                            .graphicsLayer { rotationZ = chevronRotation }
                    )
                }
            }
        )
        LauncherPopupMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            alignment = Alignment.BottomEnd
        ) {
            menuOptions.forEach { opt ->
                LauncherPopupMenuItem(
                    text = opt.label,
                    iconRes = opt.iconRes,
                    onClick = {
                        expanded = false
                        opt.onClick()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpressiveOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    unselectedSurface: Color = LocalLauncherPalette.current.cardSurfaceSubtle,
    horizontalPadding: Dp = 6.dp,
    verticalPadding: Dp = 8.dp,
    compactText: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val baseRadius = LocalLauncherCornerRadiusDp.current
    val chipRadius by animateDpAsState(
        targetValue = if (baseRadius == 0) {
            0.dp
        } else if (selected) {
            (baseRadius * 0.9f).roundToInt().coerceIn(8, 22).dp
        } else {
            (baseRadius * 0.52f).roundToInt().coerceIn(4, 13).dp
        },
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "expr_chip_radius"
    )
    val chipBg by animateColorAsState(
        targetValue = if (selected) palette.primaryContainer else unselectedSurface,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "expr_chip_bg"
    )
    val chipBorder by animateColorAsState(
        targetValue = if (selected) palette.primary else palette.borderSubtle,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "expr_chip_border"
    )
    val chipShape = RoundedCornerShape(chipRadius)
    Box(
        modifier = modifier
            .clip(chipShape)
            .background(chipBg)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = chipBorder,
                shape = chipShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = if (compactText) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) palette.onPrimaryContainer else if (compactText) palette.textSecondary else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun <T> SettingsSegmentedOptionRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 4.dp
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            ExpressiveOptionChip(
                label = labelOf(option),
                selected = option == selected,
                onClick = { onSelect(option) },
                unselectedSurface = palette.cardSurfaceElevated,
                horizontalPadding = horizontalPadding,
                verticalPadding = 8.dp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsFilterChip(
    label: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val baseRadius = LocalLauncherCornerRadiusDp.current
    val chipRadius by animateDpAsState(
        targetValue = if (baseRadius == 0) {
            0.dp
        } else if (selected) {
            (baseRadius * 0.9f).roundToInt().coerceIn(8, 22).dp
        } else {
            (baseRadius * 0.52f).roundToInt().coerceIn(4, 13).dp
        },
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "filter_chip_radius"
    )
    val chipBg by animateColorAsState(
        targetValue = if (selected) palette.primaryContainer else palette.cardSurfaceElevated,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "filter_chip_bg"
    )
    val chipBorder by animateColorAsState(
        targetValue = if (selected) palette.primary else palette.borderSubtle,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "filter_chip_border"
    )
    val chipShape = RoundedCornerShape(chipRadius)
    Row(
        modifier = modifier
            .clip(chipShape)
            .background(chipBg)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = chipBorder,
                shape = chipShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(if (selected) R.drawable.ic_check else iconRes),
            contentDescription = null,
            tint = if (selected) palette.onPrimaryContainer else palette.textMuted,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun GridStepperRow(
    title: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    valueSuffix: String = "",
    displayValue: String? = null,
    onDecrease: (() -> Unit)? = null,
    onIncrease: (() -> Unit)? = null,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = LocalLauncherPalette.current.textPrimary
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    if (value > min) {
                        if (onDecrease != null) onDecrease() else onChange((value - step).coerceAtLeast(min))
                    }
                },
                enabled = value > min,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_remove),
                    contentDescription = "Decrease $title",
                    tint = if (value > min) LocalLauncherPalette.current.textPrimary else LocalLauncherPalette.current.borderSubtle,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = displayValue ?: "$value$valueSuffix",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = LocalLauncherPalette.current.primary,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
            IconButton(
                onClick = {
                    if (value < max) {
                        if (onIncrease != null) onIncrease() else onChange((value + step).coerceAtMost(max))
                    }
                },
                enabled = value < max,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = "Increase $title",
                    tint = if (value < max) LocalLauncherPalette.current.textPrimary else LocalLauncherPalette.current.borderSubtle,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingSliderRow(
    title: String,
    subtitle: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    valueSuffix: String = "dp",
    onValueChange: (Int) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val safeStep = step.coerceAtLeast(1)
    val totalSteps = (((max - min) / safeStep) - 1).coerceAtLeast(0)
    val clampedInitial = value.coerceIn(min, max)
    val sliderState = remember(min, max, totalSteps) {
        SliderState(
            value = clampedInitial.toFloat(),
            steps = totalSteps,
            trackRange = min.toFloat()..max.toFloat()
        )
    }
    LaunchedEffect(clampedInitial) {
        if (abs(sliderState.value - clampedInitial.toFloat()) >= safeStep * 0.5f) {
            sliderState.value = clampedInitial.toFloat()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.pillBackground)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "$value$valueSuffix",
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = palette.primary
                )
            }
        }
        Slider(
            state = sliderState,
            onValueChange = { raw ->
                sliderState.value = raw
                val snapped = min + (((raw - min) / safeStep).roundToInt() * safeStep)
                val clamped = snapped.coerceIn(min, max)
                if (clamped != value) {
                    onValueChange(clamped)
                }
            },
            colors = SliderDefaults.colors(
                thumbColor = palette.primary,
                activeTrackColor = palette.primary,
                inactiveTrackColor = palette.borderSubtle,
                activeTickColor = palette.onPrimary.copy(alpha = 0.5f),
                inactiveTickColor = palette.textHint.copy(alpha = 0.4f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = LocalLauncherPalette.current.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LocalLauncherPalette.current.textMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        LauncherSwitch(
            checked = checked,
            onCheckedChange = null
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun IconShapePickerGrid(
    selectedShape: IconShapeOption,
    onSelectShape: (IconShapeOption) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val baseRadius = LocalLauncherCornerRadiusDp.current
    val rows = remember { IconShapeOption.entries.chunked(3) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowShapes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowShapes.forEach { option ->
                    val isSelected = option == selectedShape
                    val previewShape = remember(option) { iconComposeShape(option) }
                    val tileRadius by animateDpAsState(
                        targetValue = if (baseRadius == 0) {
                            0.dp
                        } else if (isSelected) {
                            (baseRadius * 0.9f).roundToInt().coerceIn(8, 22).dp
                        } else {
                            (baseRadius * 0.55f).roundToInt().coerceIn(4, 14).dp
                        },
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        label = "icon_shape_tile_radius"
                    )
                    val tileBg by animateColorAsState(
                        targetValue = if (isSelected) palette.primaryContainer else palette.cardSurfaceSubtle,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "icon_shape_tile_bg"
                    )
                    val tileBorder by animateColorAsState(
                        targetValue = if (isSelected) palette.primary else palette.borderSubtle,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "icon_shape_tile_border"
                    )
                    val tileShape = RoundedCornerShape(tileRadius)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(tileShape)
                            .background(tileBg)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = tileBorder,
                                shape = tileShape
                            )
                            .clickable { onSelectShape(option) }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(previewShape)
                                .background(if (isSelected) LocalLauncherPalette.current.primary else LocalLauncherPalette.current.textHint)
                                .border(1.dp, if (isSelected) LocalLauncherPalette.current.textPrimary else LocalLauncherPalette.current.borderStrong, previewShape)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) LocalLauncherPalette.current.textPrimary else LocalLauncherPalette.current.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

internal fun formatHomeGestureLabel(
    action: HomeGestureAction,
    target: String,
    appsByKey: Map<String, AppInfo>,
    pinnedShortcuts: Map<String, PinnedShortcut>
): String = when (action) {
    HomeGestureAction.NONE -> "Off"
    HomeGestureAction.LAUNCH_APP -> {
        val label = appsByKey[target]?.label
        if (!label.isNullOrBlank()) "App: $label" else "App"
    }
    HomeGestureAction.LAUNCH_SHORTCUT -> {
        val label = pinnedShortcuts[target]?.label
        if (!label.isNullOrBlank()) "Shortcut: $label" else "Shortcut"
    }
    else -> action.label
}

@Composable
internal fun GestureActionPickerSection(
    title: String,
    subtitle: String,
    selectedAction: HomeGestureAction,
    currentValueLabel: String,
    launcherActions: List<HomeGestureAction>,
    onSelectOff: () -> Unit,
    onPickApp: () -> Unit,
    onPickShortcut: () -> Unit,
    onSelectLauncherAction: (HomeGestureAction) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var showLauncherActions by remember { mutableStateOf(false) }
    val isLauncherActionSelected = selectedAction != HomeGestureAction.NONE &&
        selectedAction != HomeGestureAction.LAUNCH_APP &&
        selectedAction != HomeGestureAction.LAUNCH_SHORTCUT

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (selectedAction == HomeGestureAction.NONE) palette.cardSurfaceSubtle
                        else palette.primaryContainer
                    )
                    .border(
                        width = 0.75.dp,
                        color = if (selectedAction == HomeGestureAction.NONE) palette.borderSubtle else palette.primary.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = currentValueLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selectedAction == HomeGestureAction.NONE) palette.textMuted else palette.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ExpressiveOptionChip(
                label = "Off",
                selected = selectedAction == HomeGestureAction.NONE,
                onClick = {
                    showLauncherActions = false
                    onSelectOff()
                },
                unselectedSurface = palette.cardSurfaceElevated,
                horizontalPadding = 10.dp
            )
            ExpressiveOptionChip(
                label = "App",
                selected = selectedAction == HomeGestureAction.LAUNCH_APP,
                onClick = {
                    showLauncherActions = false
                    onPickApp()
                },
                unselectedSurface = palette.cardSurfaceElevated,
                horizontalPadding = 10.dp
            )
            ExpressiveOptionChip(
                label = "Shortcut",
                selected = selectedAction == HomeGestureAction.LAUNCH_SHORTCUT,
                onClick = {
                    showLauncherActions = false
                    onPickShortcut()
                },
                unselectedSurface = palette.cardSurfaceElevated,
                horizontalPadding = 10.dp
            )
            ExpressiveOptionChip(
                label = if (showLauncherActions) "Launcher action ▴" else "Launcher action",
                selected = isLauncherActionSelected || showLauncherActions,
                onClick = { showLauncherActions = !showLauncherActions },
                unselectedSurface = palette.cardSurfaceElevated,
                horizontalPadding = 10.dp
            )
        }
        AnimatedVisibility(
            visible = showLauncherActions,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.primary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Choose launcher action:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    launcherActions.forEach { action ->
                        ExpressiveOptionChip(
                            label = action.label,
                            selected = action == selectedAction,
                            onClick = {
                                onSelectLauncherAction(action)
                                showLauncherActions = false
                            },
                            unselectedSurface = palette.cardSurfaceElevated,
                            horizontalPadding = 10.dp,
                            verticalPadding = 5.dp,
                            compactText = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun NotificationSwipeActionRow(
    selected: NotificationSwipeAction,
    onSelect: (NotificationSwipeAction) -> Unit
) {
    val palette = LocalLauncherPalette.current
    ExpressiveConnectedButtonGroup(
        options = NotificationSwipeAction.entries,
        selected = selected,
        labelOf = { it.label },
        onSelect = onSelect,
        unselectedSurface = palette.cardSurfaceElevated
    )
}

@Composable
internal fun <T : Any> ReorderableHandleColumn(
    items: List<T>,
    keyOf: (T) -> Any,
    onReorder: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    rowSpacing: Dp = 6.dp,
    handleHitWidth: Dp = 48.dp,
    rowContent: @Composable (index: Int, item: T, isDragging: Boolean, rowModifier: Modifier) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val rowGapPx = with(density) { rowSpacing.toPx() }
    val handleHitWidthPx = with(density) { handleHitWidth.toPx() }
    var localOrder by remember { mutableStateOf(items) }
    var draggingItem by remember { mutableStateOf<T?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableIntStateOf(0) }
    val latestItems by rememberUpdatedState(items)
    val latestOnReorder by rememberUpdatedState(onReorder)

    LaunchedEffect(items) {
        if (draggingItem == null) {
            localOrder = items
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(rowGapPx, handleHitWidthPx, layoutDirection) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val fromStartX = if (layoutDirection == LayoutDirection.Rtl) {
                        size.width - down.position.x
                    } else {
                        down.position.x
                    }
                    if (fromStartX > handleHitWidthPx || localOrder.size < 2) {
                        return@awaitEachGesture
                    }
                    val stepPx = (rowHeightPx + rowGapPx).coerceAtLeast(44f)
                    val startIdx = (down.position.y / stepPx).toInt().coerceIn(0, localOrder.lastIndex)
                    val targetItem = localOrder[startIdx]
                    down.consume()

                    var curIdx = startIdx
                    val startY = down.position.y
                    draggingItem = targetItem
                    dragOffsetY = 0f
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            val totalDeltaY = change.position.y - startY
                            var visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                            while (visualY > stepPx * 0.5f && curIdx < localOrder.lastIndex) {
                                val mutable = localOrder.toMutableList()
                                mutable.add(curIdx + 1, mutable.removeAt(curIdx))
                                localOrder = mutable
                                curIdx++
                                visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            while (visualY < -stepPx * 0.5f && curIdx > 0) {
                                val mutable = localOrder.toMutableList()
                                mutable.add(curIdx - 1, mutable.removeAt(curIdx))
                                localOrder = mutable
                                curIdx--
                                visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            val minVisual = -(curIdx * stepPx) - stepPx * 0.2f
                            val maxVisual = ((localOrder.lastIndex - curIdx) * stepPx) + stepPx * 0.2f
                            dragOffsetY = visualY.coerceIn(minVisual, maxVisual)
                        }
                    } finally {
                        draggingItem = null
                        dragOffsetY = 0f
                        if (localOrder != latestItems) {
                            latestOnReorder(localOrder)
                        }
                    }
                }
            },
        verticalArrangement = Arrangement.spacedBy(rowSpacing)
    ) {
        localOrder.forEachIndexed { idx, item ->
            key(keyOf(item)) {
                val isDragging = draggingItem == item
                val rowMod = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 2f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragging) dragOffsetY else 0f
                        scaleX = if (isDragging) 1.02f else 1f
                        scaleY = if (isDragging) 1.02f else 1f
                    }
                    .onSizeChanged { if (it.height > 0) rowHeightPx = it.height }
                rowContent(idx, item, isDragging, rowMod)
            }
        }
    }
}
