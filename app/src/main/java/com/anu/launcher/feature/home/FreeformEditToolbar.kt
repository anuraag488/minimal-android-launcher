package com.anu.launcher.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.R
import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.ui.theme.outerElevationShadow
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Total Launcher-style floating precision toolbar shown while resizing/editing any Home item
 * (widget, built-in widget, folder, app icon, shortcut, or contact).
 * Supports press-and-hold auto-repeat on nudge/size buttons, Undo/Redo history, and a tappable
 * coordinate readout that opens a live slider + numeric bounds editor.
 */
@Composable
internal fun BoxScope.FreeformEditToolbar(
    itemKey: String = "",
    bounds: FreeformBounds,
    minWFrac: Float = FreeformConfig.MIN_ICON_W_FRAC,
    minHDp: Float = FreeformConfig.MIN_ICON_H_DP,
    viewportHeightDp: Float = FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP,
    maxBottomDp: Float = FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP,
    snapStepDp: Int,
    dockAtTop: Boolean,
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    canBringToFront: Boolean,
    canSendToBack: Boolean,
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onNudge: (dxDp: Float, dyDp: Float, dwDp: Float, dhDp: Float, recordHistory: Boolean) -> Unit,
    onSetBounds: (FreeformBounds) -> Unit = {},
    onCommitHistory: (FreeformBounds) -> Unit = {},
    onCycleSnapDp: () -> Unit,
    onBringToFront: () -> Unit,
    onSendToBack: () -> Unit,
    onDone: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val step = snapStepDp.toFloat().coerceAtLeast(1f)
    val latestBounds by rememberUpdatedState(bounds)

    var showManualEditor by remember(itemKey) { mutableStateOf(false) }
    var gestureStartBounds by remember(itemKey) { mutableStateOf<FreeformBounds?>(null) }

    val xPct = (bounds.xFrac * 100f).roundToInt().coerceIn(0, 100)
    val yInt = bounds.yDp.roundToInt().coerceAtLeast(0)
    val sizeSummary = FreeformConfig.formatBoundsSummary(bounds)

    fun startRepeatGesture() {
        gestureStartBounds = latestBounds
    }

    fun stepNudge(dx: Float = 0f, dy: Float = 0f, dw: Float = 0f, dh: Float = 0f) {
        onNudge(dx, dy, dw, dh, false)
    }

    fun endRepeatGesture() {
        val before = gestureStartBounds
        gestureStartBounds = null
        if (before != null && latestBounds != before) {
            onCommitHistory(before)
        }
    }

    val containerModifier = if (dockAtTop && !showManualEditor) {
        Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    } else {
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    }

    val barShape = MaterialTheme.shapes.large
    val useOpaqueBarShadow = !palette.isTransparentTheme && palette.dialogSurface.alpha >= 0.99f
    Surface(
        modifier = containerModifier
            .fillMaxWidth()
            .then(
                if (!useOpaqueBarShadow) {
                    Modifier.outerElevationShadow(
                        elevation = 10.dp,
                        shape = barShape,
                        isDark = palette.isDark,
                        isTransparentTheme = palette.isTransparentTheme
                    )
                } else {
                    Modifier
                }
            ),
        shape = barShape,
        color = if (useOpaqueBarShadow) palette.dialogSurface else palette.dialogSurface.copy(alpha = 0.96f),
        shadowElevation = if (useOpaqueBarShadow) 10.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.borderSubtle, barShape)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Row 1: Tappable live coordinates + Undo/Redo + Done
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(
                            if (showManualEditor) palette.primaryContainer else palette.cardSurfaceSubtle
                        )
                        .border(
                            width = 0.75.dp,
                            color = if (showManualEditor) palette.primary else palette.borderSubtle,
                            shape = MaterialTheme.shapes.medium
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (showManualEditor) focusManager.clearFocus()
                            showManualEditor = !showManualEditor
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "X ${xPct}% • Y ${yInt}dp",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 13.sp,
                            color = if (showManualEditor) palette.onPrimaryContainer else palette.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = sizeSummary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 13.sp,
                            color = if (showManualEditor) palette.onPrimaryContainer.copy(alpha = 0.85f) else palette.textSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                ToolbarIconBtn(
                    iconRes = R.drawable.ic_undo,
                    contentDescription = "Undo resize",
                    enabled = canUndo,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUndo()
                    }
                )
                ToolbarIconBtn(
                    iconRes = R.drawable.ic_redo,
                    contentDescription = "Redo resize",
                    enabled = canRedo,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRedo()
                    }
                )
                Row(
                    modifier = Modifier
                        .clip(PillShape)
                        .background(palette.primary)
                        .clickable {
                            focusManager.clearFocus()
                            onDone()
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = "Done editing",
                        tint = palette.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimary
                    )
                }
            }

            // Expandable manual bounds editor (sliders + direct numeric inputs)
            AnimatedVisibility(visible = showManualEditor) {
                FreeformManualBoundsEditor(
                    bounds = bounds,
                    minWFrac = minWFrac,
                    minHDp = minHDp,
                    viewportHeightDp = viewportHeightDp,
                    maxBottomDp = maxBottomDp,
                    onSetBounds = onSetBounds,
                    onCommitHistory = onCommitHistory
                )
            }

            // Row 2: Snap cycler + Layer buttons + Hold-to-repeat Position & Size nudge controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(PillShape)
                        .background(palette.pillBackground)
                        .border(0.75.dp, palette.borderSubtle, PillShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCycleSnapDp()
                        }
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Snap ${snapStepDp}dp",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.primary
                    )
                }
                if (canBringToFront) {
                    ToolbarIconBtn(
                        iconRes = R.drawable.ic_arrow_up,
                        contentDescription = "Bring to front",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBringToFront()
                        }
                    )
                }
                if (canSendToBack) {
                    ToolbarIconBtn(
                        iconRes = R.drawable.ic_arrow_down,
                        contentDescription = "Send to back",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSendToBack()
                        }
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
                NudgeChip("←", ::startRepeatGesture, { stepNudge(dx = -step) }, ::endRepeatGesture)
                NudgeChip("↑", ::startRepeatGesture, { stepNudge(dy = -step) }, ::endRepeatGesture)
                NudgeChip("↓", ::startRepeatGesture, { stepNudge(dy = step) }, ::endRepeatGesture)
                NudgeChip("→", ::startRepeatGesture, { stepNudge(dx = step) }, ::endRepeatGesture)
                Spacer(modifier = Modifier.width(4.dp))
                NudgeChip("W−", ::startRepeatGesture, { stepNudge(dw = -step) }, ::endRepeatGesture)
                NudgeChip("W+", ::startRepeatGesture, { stepNudge(dw = step) }, ::endRepeatGesture)
                NudgeChip("H−", ::startRepeatGesture, { stepNudge(dh = -step) }, ::endRepeatGesture)
                NudgeChip("H+", ::startRepeatGesture, { stepNudge(dh = step) }, ::endRepeatGesture)
            }
        }
    }
}

@Composable
private fun FreeformManualBoundsEditor(
    bounds: FreeformBounds,
    minWFrac: Float,
    minHDp: Float,
    viewportHeightDp: Float,
    maxBottomDp: Float,
    onSetBounds: (FreeformBounds) -> Unit,
    onCommitHistory: (FreeformBounds) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val latestBounds by rememberUpdatedState(bounds)
    var editStartBounds by remember { mutableStateOf<FreeformBounds?>(null) }

    val safeMinWPct = (minWFrac * 100f).roundToInt().coerceIn(5, 100)
    val safeMinHDp = minHDp.roundToInt().coerceAtLeast(24)
    val safeMaxBottomDp = maxBottomDp.coerceAtLeast(safeMinHDp.toFloat())
    val maxAllowedHDp = minOf(FreeformConfig.MAX_ITEM_H_DP, safeMaxBottomDp)
        .roundToInt()
        .coerceAtLeast(safeMinHDp)

    val wPct = (bounds.wFrac * 100f).roundToInt().coerceIn(safeMinWPct, 100)
    val maxXPct = (100 - wPct).coerceAtLeast(0)
    val xPct = (bounds.xFrac * 100f).roundToInt().coerceIn(0, maxXPct)

    val hDpInt = bounds.hDp.roundToInt().coerceIn(safeMinHDp, maxAllowedHDp)
    val maxAllowedYDp = (safeMaxBottomDp - hDpInt).roundToInt().coerceAtLeast(0)
    val yDpInt = bounds.yDp.roundToInt().coerceIn(0, maxAllowedYDp)

    // Keep slider ranges ergonomic on tall scrollable canvases while freezing range mid-drag
    // so SliderState is not recreated while the user is actively dragging Y or H.
    val targetSliderMaxYDp = minOf(
        maxAllowedYDp,
        maxOf(viewportHeightDp.roundToInt(), yDpInt + 320)
    ).coerceAtLeast(yDpInt)
    val targetSliderMaxHDp = minOf(
        maxAllowedHDp,
        maxOf(viewportHeightDp.roundToInt(), hDpInt + 160)
    ).coerceAtLeast(maxOf(safeMinHDp, hDpInt))
    var sliderMaxYDp by remember { mutableIntStateOf(targetSliderMaxYDp) }
    var sliderMaxHDp by remember { mutableIntStateOf(targetSliderMaxHDp) }
    if (editStartBounds == null) {
        sliderMaxYDp = targetSliderMaxYDp
        sliderMaxHDp = targetSliderMaxHDp
    }

    fun applyEditPreview(next: FreeformBounds) {
        if (editStartBounds == null) {
            editStartBounds = latestBounds
        }
        onSetBounds(next)
    }

    fun finishEdit() {
        val before = editStartBounds
        editStartBounds = null
        if (before != null && latestBounds != before) {
            onCommitHistory(before)
        }
    }

    fun commitTextValue(next: FreeformBounds) {
        val before = editStartBounds ?: latestBounds
        editStartBounds = null
        if (next != latestBounds) {
            onSetBounds(next)
        }
        if (next != before) {
            onCommitHistory(before)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 220.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(bottom = 4.dp))

        ManualMetricSliderRow(
            label = "X",
            suffix = "%",
            value = xPct,
            min = 0,
            max = maxXPct,
            sliderMax = maxXPct,
            onSliderChange = { nextX ->
                applyEditPreview(latestBounds.copy(xFrac = (nextX / 100f).coerceIn(0f, 1f)))
            },
            onSliderFinished = ::finishEdit,
            onTextPreview = { nextX ->
                applyEditPreview(latestBounds.copy(xFrac = (nextX.coerceIn(0, maxXPct) / 100f)))
            },
            onTextCommit = { nextX ->
                commitTextValue(latestBounds.copy(xFrac = (nextX.coerceIn(0, maxXPct) / 100f)))
            }
        )

        ManualMetricSliderRow(
            label = "Y",
            suffix = "dp",
            value = yDpInt,
            min = 0,
            max = maxAllowedYDp,
            sliderMax = sliderMaxYDp,
            onSliderChange = { nextY ->
                applyEditPreview(latestBounds.copy(yDp = nextY.toFloat().coerceAtLeast(0f)))
            },
            onSliderFinished = ::finishEdit,
            onTextPreview = { nextY ->
                applyEditPreview(latestBounds.copy(yDp = nextY.coerceIn(0, maxAllowedYDp).toFloat()))
            },
            onTextCommit = { nextY ->
                commitTextValue(latestBounds.copy(yDp = nextY.coerceIn(0, maxAllowedYDp).toFloat()))
            }
        )

        ManualMetricSliderRow(
            label = "W",
            suffix = "%",
            value = wPct,
            min = safeMinWPct,
            max = 100,
            sliderMax = 100,
            onSliderChange = { nextW ->
                val clampedWFrac = (nextW.coerceIn(safeMinWPct, 100) / 100f)
                val clampedXFrac = latestBounds.xFrac.coerceIn(0f, (1f - clampedWFrac).coerceAtLeast(0f))
                applyEditPreview(latestBounds.copy(xFrac = clampedXFrac, wFrac = clampedWFrac))
            },
            onSliderFinished = ::finishEdit,
            onTextPreview = { nextW ->
                val clampedWFrac = (nextW.coerceIn(safeMinWPct, 100) / 100f)
                val clampedXFrac = latestBounds.xFrac.coerceIn(0f, (1f - clampedWFrac).coerceAtLeast(0f))
                applyEditPreview(latestBounds.copy(xFrac = clampedXFrac, wFrac = clampedWFrac))
            },
            onTextCommit = { nextW ->
                val clampedWFrac = (nextW.coerceIn(safeMinWPct, 100) / 100f)
                val clampedXFrac = latestBounds.xFrac.coerceIn(0f, (1f - clampedWFrac).coerceAtLeast(0f))
                commitTextValue(latestBounds.copy(xFrac = clampedXFrac, wFrac = clampedWFrac))
            }
        )

        ManualMetricSliderRow(
            label = "H",
            suffix = "dp",
            value = hDpInt,
            min = safeMinHDp,
            max = maxAllowedHDp,
            sliderMax = sliderMaxHDp,
            onSliderChange = { nextH ->
                val clampedH = nextH.coerceIn(safeMinHDp, maxAllowedHDp).toFloat()
                val clampedY = latestBounds.yDp.coerceIn(0f, (safeMaxBottomDp - clampedH).coerceAtLeast(0f))
                applyEditPreview(latestBounds.copy(yDp = clampedY, hDp = clampedH))
            },
            onSliderFinished = ::finishEdit,
            onTextPreview = { nextH ->
                val clampedH = nextH.coerceIn(safeMinHDp, maxAllowedHDp).toFloat()
                val clampedY = latestBounds.yDp.coerceIn(0f, (safeMaxBottomDp - clampedH).coerceAtLeast(0f))
                applyEditPreview(latestBounds.copy(yDp = clampedY, hDp = clampedH))
            },
            onTextCommit = { nextH ->
                val clampedH = nextH.coerceIn(safeMinHDp, maxAllowedHDp).toFloat()
                val clampedY = latestBounds.yDp.coerceIn(0f, (safeMaxBottomDp - clampedH).coerceAtLeast(0f))
                commitTextValue(latestBounds.copy(yDp = clampedY, hDp = clampedH))
            }
        )

        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ManualMetricSliderRow(
    label: String,
    suffix: String,
    value: Int,
    min: Int,
    max: Int,
    sliderMax: Int,
    onSliderChange: (Int) -> Unit,
    onSliderFinished: () -> Unit,
    onTextPreview: (Int) -> Unit,
    onTextCommit: (Int) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val focusManager = LocalFocusManager.current
    val textFieldState = rememberTextFieldState(initialText = value.toString())
    val latestValue by rememberUpdatedState(value)
    val latestMin by rememberUpdatedState(min)
    val latestMax by rememberUpdatedState(max)
    val latestOnTextPreview by rememberUpdatedState(onTextPreview)
    val latestOnTextCommit by rememberUpdatedState(onTextCommit)
    var isTextFocused by remember { mutableStateOf(false) }

    LaunchedEffect(value) {
        val target = value.toString()
        if (!isTextFocused && textFieldState.text.toString() != target) {
            textFieldState.setTextAndPlaceCursorAtEnd(target)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { current ->
            if (!isTextFocused) return@collect
            val parsed = current.toIntOrNull()
            if (parsed != null && parsed in latestMin..latestMax && parsed != latestValue) {
                latestOnTextPreview(parsed)
            }
        }
    }

    val safeSliderMax = maxOf(min, sliderMax)
    val sliderEnabled = safeSliderMax > min
    val sliderRange = if (sliderEnabled) min.toFloat()..safeSliderMax.toFloat() else min.toFloat()..(min + 1).toFloat()
    val clampedSliderValue = value.coerceIn(min, safeSliderMax).toFloat()
    val sliderState = remember(min, safeSliderMax) {
        SliderState(
            value = clampedSliderValue,
            trackRange = sliderRange
        )
    }
    LaunchedEffect(clampedSliderValue, sliderState) {
        if (abs(sliderState.value - clampedSliderValue) >= 0.5f) {
            sliderState.value = clampedSliderValue
        }
    }

    fun commitTextEdit(clearFocus: Boolean) {
        val parsed = textFieldState.text.toString().toIntOrNull()
        val committed = (parsed ?: latestValue).coerceIn(latestMin, latestMax)
        val committedStr = committed.toString()
        if (textFieldState.text.toString() != committedStr) {
            textFieldState.setTextAndPlaceCursorAtEnd(committedStr)
        }
        latestOnTextCommit(committed)
        if (clearFocus) {
            focusManager.clearFocus()
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textSecondary,
            modifier = Modifier.width(18.dp)
        )
        Slider(
            state = sliderState,
            onValueChange = { raw ->
                sliderState.value = raw
                val rounded = raw.roundToInt().coerceIn(min, safeSliderMax)
                val roundedStr = rounded.toString()
                if (textFieldState.text.toString() != roundedStr) {
                    textFieldState.setTextAndPlaceCursorAtEnd(roundedStr)
                }
                onSliderChange(rounded)
            },
            onValueChangeFinished = onSliderFinished,
            enabled = sliderEnabled,
            colors = SliderDefaults.colors(
                thumbColor = palette.primary,
                activeTrackColor = palette.primary,
                inactiveTrackColor = palette.borderSubtle
            ),
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
        )
        val inputShape = MaterialTheme.shapes.small
        Row(
            modifier = Modifier
                .width(68.dp)
                .height(28.dp)
                .clip(inputShape)
                .background(palette.cardSurfaceSubtle)
                .border(0.75.dp, palette.borderSubtle, inputShape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                state = textFieldState,
                lineLimits = TextFieldLineLimits.SingleLine,
                inputTransformation = InputTransformation {
                    val raw = asCharSequence()
                    val filtered = buildString(4) {
                        for (i in 0 until raw.length) {
                            val ch = raw[i]
                            if (ch.isDigit()) {
                                append(ch)
                                if (length == 4) break
                            }
                        }
                    }
                    if (raw.toString() != filtered) {
                        replace(0, length, filtered)
                    }
                },
                textStyle = MaterialTheme.typography.labelSmall.copy(
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End
                ),
                cursorBrush = SolidColor(palette.primary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                onKeyboardAction = { commitTextEdit(clearFocus = true) },
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focusState ->
                        val wasFocused = isTextFocused
                        isTextFocused = focusState.isFocused
                        if (wasFocused && !focusState.isFocused) {
                            commitTextEdit(clearFocus = false)
                        }
                    }
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = suffix,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
    }
}

@Composable
private fun ToolbarIconBtn(
    iconRes: Int,
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(PillShape)
            .background(palette.cardSurfaceElevated)
            .border(0.75.dp, palette.borderSubtle, PillShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = palette.textPrimary,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun NudgeChip(
    label: String,
    onPressStart: () -> Unit,
    onStep: () -> Unit,
    onPressEnd: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val latestOnStart by rememberUpdatedState(onPressStart)
    val latestOnStep by rememberUpdatedState(onStep)
    val latestOnEnd by rememberUpdatedState(onPressEnd)
    var isPressed by remember { mutableStateOf(false) }

    val chipShape = MaterialTheme.shapes.medium
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(chipShape)
            .background(if (isPressed) palette.primaryContainer else palette.cardSurfaceElevated)
            .border(
                width = if (isPressed) 1.dp else 0.75.dp,
                color = if (isPressed) palette.primary else palette.borderSubtle,
                shape = chipShape
            )
            .pointerInput(label) {
                val touchSlop = viewConfiguration.touchSlop
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position
                        isPressed = true
                        var started = false
                        var repeatJob: Job? = null
                        try {
                            repeatJob = launch {
                                delay(90L)
                                started = true
                                latestOnStart()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnStep()
                                delay(240L)
                                while (true) {
                                    latestOnStep()
                                    delay(55L)
                                }
                            }
                            var canceledByScroll = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    break
                                }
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
                            if (!canceledByScroll && !started) {
                                started = true
                                latestOnStart()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnStep()
                            }
                        } finally {
                            repeatJob?.cancel()
                            isPressed = false
                            if (started) {
                                latestOnEnd()
                            }
                        }
                    }
                }
            }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (isPressed) palette.onPrimaryContainer else palette.textPrimary
        )
    }
}

/**
 * Compact banner shown when global Resize Mode is active without a specific item selected yet.
 */
@Composable
internal fun BoxScope.ResizeModeBanner(
    onDone: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val barShape = MaterialTheme.shapes.large
    val useOpaqueBarShadow = !palette.isTransparentTheme && palette.dialogSurface.alpha >= 0.99f
    Surface(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .fillMaxWidth()
            .then(
                if (!useOpaqueBarShadow) {
                    Modifier.outerElevationShadow(
                        elevation = 10.dp,
                        shape = barShape,
                        isDark = palette.isDark,
                        isTransparentTheme = palette.isTransparentTheme
                    )
                } else {
                    Modifier
                }
            ),
        shape = barShape,
        color = if (useOpaqueBarShadow) palette.dialogSurface else palette.dialogSurface.copy(alpha = 0.96f),
        shadowElevation = if (useOpaqueBarShadow) 10.dp else 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.borderSubtle, barShape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_resize),
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Resize mode • Tap any item to edit",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .clip(PillShape)
                    .background(palette.primary)
                    .clickable(onClick = onDone)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = "Exit resize mode",
                    tint = palette.onPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onPrimary
                )
            }
        }
    }
}
