package com.anu.launcher.core.ui

import com.anu.launcher.ui.theme.PillShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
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

        val transitions = LocalLauncherTransitions.current
        AnimatedVisibility(
            visible = expanded,
            enter = transitions.expandEnter(),
            exit = transitions.shrinkExit()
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
    val palette = LocalLauncherPalette.current
    Switch(
        colors = SwitchDefaults.colors(
            checkedThumbColor = palette.onPrimary,
            checkedTrackColor = palette.primary,
            checkedIconColor = palette.primary,
            uncheckedThumbColor = palette.textSecondary,
            uncheckedTrackColor = palette.cardSurfaceElevated,
            uncheckedBorderColor = palette.borderStrong
        ),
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
    val transitions = LocalLauncherTransitions.current
    val baseRadius = LocalLauncherCornerRadiusDp.current
    val chipRadius by animateDpAsState(
        targetValue = if (baseRadius == 0) {
            0.dp
        } else if (selected) {
            (baseRadius * 0.9f).roundToInt().coerceIn(8, 22).dp
        } else {
            (baseRadius * 0.52f).roundToInt().coerceIn(4, 13).dp
        },
        animationSpec = transitions.spatialSpec(0.75f),
        label = "expr_chip_radius"
    )
    val chipBg by animateColorAsState(
        targetValue = if (selected) palette.primaryContainer else unselectedSurface,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "expr_chip_bg"
    )
    val chipBorder by animateColorAsState(
        targetValue = if (selected) palette.primary else palette.borderSubtle,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "expr_chip_border"
    )
    val chipShape = remember(chipRadius) { RoundedCornerShape(chipRadius) }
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
    val isDenseRow = options.size >= 4
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (isDenseRow) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { option ->
            ExpressiveOptionChip(
                label = labelOf(option),
                selected = option == selected,
                onClick = { onSelect(option) },
                unselectedSurface = palette.cardSurfaceElevated,
                horizontalPadding = horizontalPadding,
                verticalPadding = 8.dp,
                compactText = isDenseRow,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RepeatableStepperIconButton(
    iconRes: Int,
    contentDescription: String,
    enabled: Boolean,
    onStep: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnStep by rememberUpdatedState(onStep)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(PillShape)
            .pointerInput(iconRes) {
                val touchSlop = viewConfiguration.touchSlop
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!latestEnabled) return@awaitEachGesture
                        val startPos = down.position
                        var started = false
                        var repeatJob: Job? = null
                        try {
                            repeatJob = launch {
                                delay(90L)
                                started = true
                                latestOnStep()
                                delay(260L)
                                while (latestEnabled) {
                                    latestOnStep()
                                    delay(60L)
                                }
                            }
                            var canceledByScroll = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                if (!started) {
                                    if ((change.position - startPos).getDistance() > touchSlop) {
                                        canceledByScroll = true
                                        repeatJob.cancel()
                                        break
                                    }
                                } else {
                                    change.consume()
                                }
                            }
                            repeatJob.cancel()
                            if (!canceledByScroll && !started && latestEnabled) {
                                latestOnStep()
                            }
                        } finally {
                            repeatJob?.cancel()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = if (enabled) palette.textPrimary else palette.borderSubtle,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun SettingsFilterChip(
    label: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current
    val baseRadius = LocalLauncherCornerRadiusDp.current
    val chipRadius by animateDpAsState(
        targetValue = if (baseRadius == 0) {
            0.dp
        } else if (selected) {
            (baseRadius * 0.9f).roundToInt().coerceIn(8, 22).dp
        } else {
            (baseRadius * 0.52f).roundToInt().coerceIn(4, 13).dp
        },
        animationSpec = transitions.spatialSpec(0.75f),
        label = "filter_chip_radius"
    )
    val chipBg by animateColorAsState(
        targetValue = if (selected) palette.primaryContainer else palette.cardSurfaceElevated,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "filter_chip_bg"
    )
    val chipBorder by animateColorAsState(
        targetValue = if (selected) palette.primary else palette.borderSubtle,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "filter_chip_border"
    )
    val chipShape = remember(chipRadius) { RoundedCornerShape(chipRadius) }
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
            RepeatableStepperIconButton(
                iconRes = R.drawable.ic_remove,
                contentDescription = "Decrease $title",
                enabled = value > min,
                onStep = {
                    if (value > min) {
                        if (onDecrease != null) onDecrease() else onChange((value - step).coerceAtLeast(min))
                    }
                }
            )
            Text(
                text = displayValue ?: "$value$valueSuffix",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = LocalLauncherPalette.current.primary,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
            RepeatableStepperIconButton(
                iconRes = R.drawable.ic_add,
                contentDescription = "Increase $title",
                enabled = value < max,
                onStep = {
                    if (value < max) {
                        if (onIncrease != null) onIncrease() else onChange((value + step).coerceAtMost(max))
                    }
                }
            )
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
    valueFormatter: ((Int) -> String)? = null,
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
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(palette.pillBackground)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = valueFormatter?.invoke(value) ?: "$value$valueSuffix",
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
            .clip(MaterialTheme.shapes.medium)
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

@Composable
internal fun IconShapePickerGrid(
    selectedShape: IconShapeOption,
    onSelectShape: (IconShapeOption) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current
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
                        animationSpec = transitions.spatialSpec(0.75f),
                        label = "icon_shape_tile_radius"
                    )
                    val tileBg by animateColorAsState(
                        targetValue = if (isSelected) palette.primaryContainer else palette.cardSurfaceSubtle,
                        animationSpec = transitions.effectsSpec(0.75f),
                        label = "icon_shape_tile_bg"
                    )
                    val tileBorder by animateColorAsState(
                        targetValue = if (isSelected) palette.primary else palette.borderSubtle,
                        animationSpec = transitions.effectsSpec(0.75f),
                        label = "icon_shape_tile_border"
                    )
                    val tileShape = remember(tileRadius) { RoundedCornerShape(tileRadius) }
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
                                .background(if (isSelected) palette.primary else palette.textHint)
                                .border(1.dp, if (isSelected) palette.onPrimaryContainer else palette.borderStrong, previewShape)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) palette.onPrimaryContainer else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(3 - rowShapes.size) {
                    Spacer(modifier = Modifier.weight(1f))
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
                    .clip(PillShape)
                    .background(
                        if (selectedAction == HomeGestureAction.NONE) palette.cardSurfaceSubtle
                        else palette.primaryContainer
                    )
                    .border(
                        width = 0.75.dp,
                        color = if (selectedAction == HomeGestureAction.NONE) palette.borderSubtle else palette.primary.copy(alpha = 0.55f),
                        shape = PillShape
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
        val gestureTransitions = LocalLauncherTransitions.current
        AnimatedVisibility(
            visible = showLauncherActions,
            enter = gestureTransitions.expandEnter(),
            exit = gestureTransitions.shrinkExit()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.primary.copy(alpha = 0.4f), MaterialTheme.shapes.medium)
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

/**
 * Slider bound directly to [LauncherStateHolder] with automatic bounds clamping/sanitizing
 * and optional save debouncing, eliminating one-line setter methods on [LauncherStateHolder].
 */
@Composable
internal fun BoundSettingSliderRow(
    stateHolder: LauncherStateHolder,
    title: String,
    subtitle: String? = null,
    value: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    valueSuffix: String = "",
    debounce: Boolean = true,
    sanitize: ((Int) -> Int)? = null,
    onAfterChange: ((Int) -> Unit)? = null,
    apply: LauncherSettings.(Int) -> LauncherSettings
) {
    val debounceMs = if (debounce) LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS else 0L
    SettingSliderRow(
        title = title,
        subtitle = subtitle.orEmpty(),
        value = value,
        min = min,
        max = max,
        step = step,
        valueSuffix = valueSuffix,
        onValueChange = { next ->
            val resolved = sanitize?.invoke(next) ?: next.coerceIn(min, max)
            stateHolder.updateSettings(debounceSaveMs = debounceMs) { apply(resolved) }
            onAfterChange?.invoke(resolved)
        }
    )
}

@Composable
internal fun <T> SettingsChoiceChipRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    cornerRadiusDp: Int = 12,
    compact: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(
                        if (isSelected) palette.primaryContainer
                        else if (compact) palette.cardSurfaceSubtle else palette.cardSurfaceElevated
                    )
                    .border(
                        width = if (isSelected) (if (compact) 1.25.dp else 1.5.dp) else (if (compact) 0.75.dp else 1.dp),
                        color = if (isSelected) palette.primary else palette.borderSubtle,
                        shape = shape
                    )
                    .clickable { onSelect(option) }
                    .padding(vertical = if (compact) 7.dp else 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelOf(option),
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.onPrimaryContainer else if (compact) palette.textSecondary else palette.textPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun SettingsStatusBanner(
    iconRes: Int,
    text: String,
    isWarning: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isWarning) palette.warningContainer else palette.cardSurfaceElevated)
            .border(
                width = 0.75.dp,
                color = if (isWarning) palette.warning.copy(alpha = 0.55f) else palette.borderSubtle,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (isWarning) palette.onWarningContainer else palette.secondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isWarning) palette.onWarningContainer else palette.textSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun <T> SettingsSearchPickerDialog(
    title: String,
    searchPlaceholder: String,
    items: List<T>,
    keyOf: (T) -> Any,
    filter: (List<T>, String) -> List<T>,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    headerContent: (@Composable () -> Unit)? = null,
    itemIcon: @Composable (T) -> Unit,
    itemLabel: (T) -> String
) {
    val palette = LocalLauncherPalette.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(items, query) { filter(items, query) }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            PickerSheetHeader(title = title, onClose = onDismiss)
            if (headerContent != null) {
                Spacer(modifier = Modifier.height(6.dp))
                headerContent()
                HorizontalDivider(color = palette.divider)
                Spacer(modifier = Modifier.height(8.dp))
            } else {
                Spacer(modifier = Modifier.height(6.dp))
            }
            PickerSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = searchPlaceholder
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filtered, key = keyOf, contentType = { "picker_row" }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onSelect(item) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        itemIcon(item)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = itemLabel(item),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

internal val DefaultLauncherSettings = LauncherSettings()

@Composable
internal fun SettingsGroupSubheader(
    title: String,
    addTopDivider: Boolean = true
) {
    val palette = LocalLauncherPalette.current
    if (addTopDivider) {
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(10.dp))
    }
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = palette.primary
    )
    Spacer(modifier = Modifier.height(6.dp))
}
