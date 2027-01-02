package com.anu.launcher.feature.drawer

import com.anu.launcher.ui.theme.PillShape
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.outerElevationShadow
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration

internal const val AZ_PAD_ALL_SENTINEL = "__ALL__"

data class DrawerAzPadCell(
    val label: String,
    val hasMatches: Boolean
)

sealed interface AzPadHitResult {
    data object NotLaidOut : AzPadHitResult
    data object OutsidePad : AzPadHitResult
    data object InsideEmpty : AzPadHitResult
    data class Cell(val cell: DrawerAzPadCell) : AzPadHitResult
}

class DrawerAzPadBoundsHolder {
    var padRect: Rect? = null
    val cellRects = HashMap<String, Rect>()

    fun clear() {
        padRect = null
        cellRects.clear()
    }

    fun hitTest(rootPos: Offset, rows: List<List<DrawerAzPadCell>>, gapSlopPx: Float): AzPadHitResult {
        val rect = padRect ?: return AzPadHitResult.NotLaidOut
        if (rows.isEmpty() || rect.width <= 0f || rect.height <= 0f) return AzPadHitResult.NotLaidOut
        if (!rect.contains(rootPos)) return AzPadHitResult.OutsidePad

        var bestCell: DrawerAzPadCell? = null
        var bestDistSq = gapSlopPx * gapSlopPx
        for (row in rows) {
            for (cell in row) {
                val cRect = cellRects[cell.label] ?: continue
                if (cRect.contains(rootPos)) {
                    return AzPadHitResult.Cell(cell)
                }
                val dx = when {
                    rootPos.x < cRect.left -> cRect.left - rootPos.x
                    rootPos.x > cRect.right -> rootPos.x - cRect.right
                    else -> 0f
                }
                val dy = when {
                    rootPos.y < cRect.top -> cRect.top - rootPos.y
                    rootPos.y > cRect.bottom -> rootPos.y - cRect.bottom
                    else -> 0f
                }
                val dSq = dx * dx + dy * dy
                if (dSq <= bestDistSq) {
                    bestDistSq = dSq
                    bestCell = cell
                }
            }
        }
        return if (bestCell != null) AzPadHitResult.Cell(bestCell) else AzPadHitResult.InsideEmpty
    }
}

data class ActiveAzPadOverlayState(
    val rows: List<List<DrawerAzPadCell>>,
    val hoveredLabel: String?,
    val activeAzLetter: String?,
    val anchorButtonRect: Rect?,
    val boundsHolder: DrawerAzPadBoundsHolder
)

/**
 * Tracks finger movement across an active A–Z pad overlay until pointer release or cancellation,
 * updating hover/cancel state and returning the selected letter (or null if cancelled).
 */
internal suspend fun AwaitPointerEventScope.trackAzPadSelection(
    pointerId: PointerId,
    pass: PointerEventPass,
    azBoundsHolder: DrawerAzPadBoundsHolder,
    anchorRect: Rect?,
    gapSlopPx: Float,
    haptic: HapticFeedback,
    readCoords: () -> LayoutCoordinates?,
    readRows: () -> List<List<DrawerAzPadCell>>,
    onUpdateOverlay: (ActiveAzPadOverlayState) -> Unit
): String? {
    var hoveredLetter: String? = null
    var hasEnteredPad = false

    while (true) {
        val event = awaitPointerEvent(pass)
        val change = event.changes.firstOrNull { it.id == pointerId }
        if (change == null || !change.pressed) {
            change?.consume()
            break
        }
        change.consume()
        val coords = readCoords()
        if (coords == null || !coords.isAttached) continue
        val rootPos = coords.localToRoot(change.position)
        val rows = readRows()
        when (val hit = azBoundsHolder.hitTest(rootPos, rows, gapSlopPx)) {
            AzPadHitResult.NotLaidOut -> Unit
            is AzPadHitResult.Cell -> {
                hasEnteredPad = true
                if (hit.cell.hasMatches && hoveredLetter != hit.cell.label) {
                    hoveredLetter = hit.cell.label
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateOverlay(
                        ActiveAzPadOverlayState(
                            rows = rows,
                            hoveredLabel = hoveredLetter,
                            activeAzLetter = hoveredLetter,
                            anchorButtonRect = anchorRect,
                            boundsHolder = azBoundsHolder
                        )
                    )
                }
            }
            AzPadHitResult.InsideEmpty -> {
                hasEnteredPad = true
            }
            AzPadHitResult.OutsidePad -> {
                val padRect = azBoundsHolder.padRect
                val swipedAway = padRect != null && (
                    rootPos.x < padRect.left ||
                        rootPos.x > padRect.right ||
                        rootPos.y < padRect.top ||
                        (anchorRect != null && rootPos.y > anchorRect.bottom)
                    )
                if ((hasEnteredPad || swipedAway) && hoveredLetter != AZ_PAD_ALL_SENTINEL) {
                    hoveredLetter = AZ_PAD_ALL_SENTINEL
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateOverlay(
                        ActiveAzPadOverlayState(
                            rows = rows,
                            hoveredLabel = AZ_PAD_ALL_SENTINEL,
                            activeAzLetter = null,
                            anchorButtonRect = anchorRect,
                            boundsHolder = azBoundsHolder
                        )
                    )
                }
            }
        }
    }
    return hoveredLetter?.takeIf { it != AZ_PAD_ALL_SENTINEL }
}

internal fun buildAzPadGridRowsFromLabels(labels: List<String>): List<List<DrawerAzPadCell>> {
    if (labels.isEmpty()) return emptyList()
    val presentLetters = BooleanArray(26)
    val leadingDigits = BooleanArray(10)
    var hasLeadingSymbol = false
    labels.forEach { rawLabel ->
        val trimmed = rawLabel.trimStart()
        val first = trimmed.firstOrNull()
        if (first != null) {
            when {
                first in '0'..'9' -> leadingDigits[first - '0'] = true
                !first.isLetter() -> hasLeadingSymbol = true
            }
        }
        for (ch in trimmed) {
            val up = ch.uppercaseChar()
            if (up in 'A'..'Z') {
                presentLetters[up - 'A'] = true
            }
        }
    }
    fun letterRow(chars: CharRange): List<DrawerAzPadCell> = chars.map { c ->
        DrawerAzPadCell(label = c.toString(), hasMatches = presentLetters[c - 'A'])
    }
    return buildList {
        val activeDigits = ('0'..'9').filter { d -> leadingDigits[d - '0'] }
        if (activeDigits.isNotEmpty()) {
            add(activeDigits.map { d -> DrawerAzPadCell(label = d.toString(), hasMatches = true) })
        }
        add(letterRow('A'..'G'))
        add(letterRow('H'..'N'))
        add(letterRow('O'..'U'))
        val row4 = buildList {
            for (c in 'V'..'Z') {
                add(DrawerAzPadCell(label = c.toString(), hasMatches = presentLetters[c - 'A']))
            }
            if (hasLeadingSymbol) {
                add(DrawerAzPadCell(label = "#", hasMatches = true))
            }
        }
        add(row4)
    }
}

@Composable
internal fun DrawerAzPadOverlay(
    rows: List<List<DrawerAzPadCell>>,
    hoveredLabel: String? = null,
    activeAzLetter: String?,
    anchorButtonRect: Rect?,
    boundsHolder: DrawerAzPadBoundsHolder,
    dimBackground: Boolean = false,
    widthPercent: Int = DrawerLayoutConfig.DEFAULT_AZ_PAD_WIDTH_PERCENT,
    hoveredLabelProvider: (() -> String?)? = null,
    modifier: Modifier = Modifier
) {
    val basePalette = LocalLauncherPalette.current
    val azPadOverride = LocalSurfaceColorOverrides.current.azPad
    val palette = remember(basePalette, azPadOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.AZ_PAD, azPadOverride)
    }
    val density = LocalDensity.current
    val statusTopPx = WindowInsets.statusBars.getTop(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val bottomInsetPx = maxOf(navBottomPx, imeBottomPx)
    val sideMarginPx = with(density) { 10.dp.roundToPx() }
    val verticalMarginPx = with(density) { 10.dp.roundToPx() }
    val anchorGapPx = with(density) { 6.dp.roundToPx() }
    val maxPadWidthPx = with(density) { 416.dp.roundToPx() }
    val minPadWidthPx = with(density) { 216.dp.roundToPx() }
    val clampedWidthPct = widthPercent.coerceIn(
        DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
        DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT
    )
    val showPillBelow = anchorButtonRect != null &&
        anchorButtonRect.top < (statusTopPx + with(density) { 240.dp.toPx() })
    val defaultPadShape = MaterialTheme.shapes.large
    val padShape = remember(azPadOverride.cornerRadiusDp, defaultPadShape) {
        azPadOverride.cornerRadiusDp?.let {
            RoundedCornerShape(it.coerceIn(0, 32).dp)
        } ?: defaultPadShape
    }
    val readHoveredLabel: () -> String? = hoveredLabelProvider ?: { hoveredLabel }

    val padSurfaceColor = palette.dialogSurface
    val hasCustomAzBorder = azPadOverride.border != null || azPadOverride.borderOpacityPercent != null
    val padBorderColor = if (hasCustomAzBorder) palette.borderSubtle else palette.primary.copy(alpha = 0.45f)
    val padCellActiveBg = palette.cardSurfaceSubtle
    val padCellTextColor = palette.textPrimary
    val padCellInactiveTextColor = remember(palette.textHint, palette.dialogSurface) {
        ColorMath.mixOklab(
            palette.textHint.copy(alpha = 1f),
            palette.dialogSurface.copy(alpha = 1f),
            0.55f
        ).copy(alpha = 1f)
    }
    val padIdlePillTextColor = palette.textSecondary

    LaunchedEffect(rows, boundsHolder) {
        val validLabels = HashSet<String>()
        rows.forEach { row -> row.forEach { validLabels.add(it.label) } }
        boundsHolder.cellRects.keys.retainAll(validLabels)
    }

    val transitions = LocalLauncherTransitions.current
    val enterProgress = remember { Animatable(if (transitions.enabled) 0f else 1f) }
    val enterLiftPx = with(density) { 8.dp.toPx() }
    LaunchedEffect(Unit) {
        if (transitions.enabled) {
            enterProgress.animateTo(1f, animationSpec = transitions.enterSpec(0.68f))
        } else {
            enterProgress.snapTo(1f)
        }
    }

    DisposableEffect(boundsHolder) {
        onDispose {
            boundsHolder.clear()
        }
    }

    Layout(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (dimBackground) {
                    val scrimBase = palette.scrimOverlayLight
                    val scrimMaxAlpha = if (palette.isDark) 0.54f else 0.34f
                    Modifier.drawBehind {
                        val p = enterProgress.value.coerceIn(0f, 1f)
                        if (p > 0.001f) {
                            drawRect(color = scrimBase.copy(alpha = scrimMaxAlpha * p))
                        }
                    }
                } else {
                    Modifier
                }
            ),
        content = {
            ProvideSurfaceTextScale(LauncherSurfaceTarget.AZ_PAD) {
            com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = enterProgress.value.coerceIn(0f, 1f)
                        val s = 0.95f + 0.05f * p
                        scaleX = s
                        scaleY = s
                        alpha = p
                        translationY = enterLiftPx * (1f - p)
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                @Composable
                fun PadGridCard() {
                    val useOpaquePadShadow = !palette.isTransparentTheme && padSurfaceColor.alpha >= 0.99f
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!useOpaquePadShadow) {
                                    Modifier.outerElevationShadow(
                                        elevation = 14.dp,
                                        shape = padShape,
                                        isDark = palette.isDark,
                                        isTransparentTheme = palette.isTransparentTheme
                                    )
                                } else {
                                    Modifier
                                }
                            ),
                        shape = padShape,
                        color = if (useOpaquePadShadow) padSurfaceColor else Color.Transparent,
                        shadowElevation = if (useOpaquePadShadow) 16.dp else 0.dp
                    ) {
                        val padDensity = LocalDensity.current
                        val padScreenCfg = LocalConfiguration.current
                        var padInnerWidthPx by remember { mutableIntStateOf(0) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .wallpaperBlurBackdrop(
                                    shape = padShape,
                                    ignoreParentBlur = true
                                )
                                .frostedGlassSurface(
                                    palette = palette,
                                    shape = padShape,
                                    surfaceColor = padSurfaceColor,
                                    borderWidth = if (palette.isTransparentTheme) 1.dp else 0.dp,
                                    elevatedSheen = true
                                )
                                .then(
                                    if (palette.isTransparentTheme || padBorderColor.alpha <= 0.005f) {
                                        Modifier
                                    } else {
                                        Modifier.border(1.dp, padBorderColor, padShape)
                                    }
                                )
                                .onPlaced { coords ->
                                    boundsHolder.padRect = coords.boundsInRoot()
                                }
                                .padding(if (clampedWidthPct <= 75) 6.dp else 8.dp)
                                .onSizeChanged { if (it.width > 0 && it.width != padInnerWidthPx) padInnerWidthPx = it.width }
                        ) {
                            val padInnerWidth = if (padInnerWidthPx > 0) {
                                with(padDensity) { padInnerWidthPx.toDp() }
                            } else {
                                (padScreenCfg.screenWidthDp.dp * (clampedWidthPct / 100f) - 16.dp).coerceAtLeast(180.dp)
                            }
                            val isCompactPad = padInnerWidth < 270.dp
                            val cellGap = if (isCompactPad) 3.dp else 4.dp
                            val fixedCellWidth = ((padInnerWidth - cellGap * 6) / 7f).coerceAtLeast(22.dp)
                            val basePadRadiusDp = azPadOverride.cornerRadiusDp?.coerceIn(0, 32)
                                ?: com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp.current.coerceIn(0, 32)
                            val cellShape = remember(isCompactPad, basePadRadiusDp) {
                                val cellRadius = (basePadRadiusDp * (if (isCompactPad) 0.55f else 0.65f))
                                    .roundToInt()
                                    .coerceIn(0, if (isCompactPad) 10 else 12)
                                RoundedCornerShape(cellRadius.dp)
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(cellGap)
                            ) {
                                rows.forEach { row ->
                                    val isWideDigitRow = row.size > 7
                                    val rowCellWidth = if (isWideDigitRow) {
                                        ((padInnerWidth - cellGap * (row.size - 1)) / row.size.toFloat()).coerceAtLeast(18.dp)
                                    } else {
                                        fixedCellWidth
                                    }
                                    val rowHeight = when {
                                        isWideDigitRow && isCompactPad -> 34.dp
                                        isWideDigitRow -> 38.dp
                                        isCompactPad -> 38.dp
                                        else -> 44.dp
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(rowHeight),
                                        horizontalArrangement = Arrangement.spacedBy(cellGap, Alignment.CenterHorizontally)
                                    ) {
                                        row.forEach { cell ->
                                            AzPadCellTile(
                                                cell = cell,
                                                activeAzLetter = activeAzLetter,
                                                readHoveredLabel = readHoveredLabel,
                                                rowCellWidth = rowCellWidth,
                                                isCompactPad = isCompactPad,
                                                isWideDigitRow = isWideDigitRow,
                                                cellShape = cellShape,
                                                padCellActiveBg = padCellActiveBg,
                                                padCellTextColor = padCellTextColor,
                                                padCellInactiveTextColor = padCellInactiveTextColor,
                                                boundsHolder = boundsHolder
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showPillBelow) {
                    PadGridCard()
                    Spacer(modifier = Modifier.height(8.dp))
                    AzPadStatusPill(
                        readHoveredLabel = readHoveredLabel,
                        clampedWidthPct = clampedWidthPct,
                        padSurfaceColor = padSurfaceColor,
                        padBorderColor = padBorderColor,
                        padIdlePillTextColor = padIdlePillTextColor
                    )
                } else {
                    AzPadStatusPill(
                        readHoveredLabel = readHoveredLabel,
                        clampedWidthPct = clampedWidthPct,
                        padSurfaceColor = padSurfaceColor,
                        padBorderColor = padBorderColor,
                        padIdlePillTextColor = padIdlePillTextColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PadGridCard()
                }
            }
            }
            }
        }
    ) { measurables, constraints ->
        val containerW = constraints.maxWidth.coerceAtLeast(1)
        val containerH = constraints.maxHeight.coerceAtLeast(1)
        val safeTop = (statusTopPx + verticalMarginPx).coerceIn(0, (containerH - 1).coerceAtLeast(0))
        val safeBottom = (containerH - bottomInsetPx - verticalMarginPx)
            .coerceIn((safeTop + 1).coerceAtMost(containerH), containerH)
        val maxFullW = (containerW - sideMarginPx * 2).coerceAtLeast(1).coerceAtMost(maxPadWidthPx)
        val availW = (maxFullW * (clampedWidthPct / 100f)).roundToInt()
            .coerceIn(minOf(minPadWidthPx, maxFullW), maxFullW)
        val availH = (safeBottom - safeTop).coerceAtLeast(1)

        val placeable = measurables.firstOrNull()?.measure(
            Constraints(minWidth = 0, maxWidth = availW, minHeight = 0, maxHeight = availH)
        ) ?: return@Layout layout(containerW, containerH) {}
        val popW = placeable.width
        val popH = placeable.height
        val maxX = (containerW - sideMarginPx - popW).coerceAtLeast(sideMarginPx)
        val placeX = if (anchorButtonRect != null) {
            (anchorButtonRect.center.x - popW / 2f).roundToInt().coerceIn(sideMarginPx, maxX)
        } else {
            ((containerW - popW) / 2).coerceIn(sideMarginPx, maxX)
        }

        val placeY = if (anchorButtonRect != null) {
            val aboveY = (anchorButtonRect.top - anchorGapPx - popH).roundToInt()
            val belowY = (anchorButtonRect.bottom + anchorGapPx).roundToInt()
            when {
                aboveY >= safeTop -> aboveY
                belowY + popH <= safeBottom -> belowY
                else -> aboveY.coerceIn(safeTop, (safeBottom - popH).coerceAtLeast(safeTop))
            }
        } else {
            val fallbackBottomGap = with(density) { 64.dp.roundToPx() }
            (safeBottom - fallbackBottomGap - popH).coerceIn(safeTop, (safeBottom - popH).coerceAtLeast(safeTop))
        }

        layout(containerW, containerH) {
            placeable.placeRelative(placeX, placeY)
        }
    }
}

@Composable
private fun AzPadStatusPill(
    readHoveredLabel: () -> String?,
    clampedWidthPct: Int,
    padSurfaceColor: Color,
    padBorderColor: Color,
    padIdlePillTextColor: Color
) {
    val palette = LocalLauncherPalette.current
    val hoveredLabel = readHoveredLabel()
    val isAllHovered = hoveredLabel == AZ_PAD_ALL_SENTINEL
    val isLetterHovered = hoveredLabel != null && !isAllHovered
    val pillShape = PillShape

    val pillColor = if (isLetterHovered || isAllHovered) palette.primaryContainer else padSurfaceColor
    val useOpaquePillShadow = !palette.isTransparentTheme && pillColor.alpha >= 0.99f
    Surface(
        shape = pillShape,
        color = pillColor,
        shadowElevation = if (useOpaquePillShadow) 8.dp else 0.dp,
        modifier = Modifier
            .height(34.dp)
            .then(
                if (!useOpaquePillShadow) {
                    Modifier.outerElevationShadow(
                        elevation = 8.dp,
                        shape = pillShape,
                        isDark = palette.isDark,
                        isTransparentTheme = palette.isTransparentTheme
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .border(
                    width = if (isLetterHovered || isAllHovered) 1.5.dp else 1.dp,
                    color = if (isLetterHovered || isAllHovered) palette.primary else padBorderColor,
                    shape = pillShape
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when {
                    isAllHovered -> "Cancel"
                    isLetterHovered -> hoveredLabel.orEmpty()
                    clampedWidthPct <= 75 -> "Slide letters • Outside = cancel"
                    else -> "Slide over letters • Outside to cancel"
                },
                style = if (isLetterHovered) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
                fontWeight = if (isLetterHovered || isAllHovered) FontWeight.Bold else FontWeight.Medium,
                color = if (isLetterHovered || isAllHovered) palette.onPrimaryContainer else padIdlePillTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AzPadCellTile(
    cell: DrawerAzPadCell,
    activeAzLetter: String?,
    readHoveredLabel: () -> String?,
    rowCellWidth: Dp,
    isCompactPad: Boolean,
    isWideDigitRow: Boolean,
    cellShape: RoundedCornerShape,
    padCellActiveBg: Color,
    padCellTextColor: Color,
    padCellInactiveTextColor: Color,
    boundsHolder: DrawerAzPadBoundsHolder
) {
    val palette = LocalLauncherPalette.current
    val isHoveredState = remember(cell.label, readHoveredLabel) {
        androidx.compose.runtime.derivedStateOf { readHoveredLabel() == cell.label }
    }
    val isHovered = isHoveredState.value
    val isSelected = !isHovered && activeAzLetter == cell.label
    val bgColor = when {
        isHovered -> palette.primary
        isSelected -> palette.primaryContainer
        cell.hasMatches -> padCellActiveBg
        else -> Color.Transparent
    }
    val textColor = when {
        isHovered -> palette.onPrimary
        isSelected -> palette.onPrimaryContainer
        cell.hasMatches -> padCellTextColor
        else -> padCellInactiveTextColor
    }
    Box(
        modifier = Modifier
            .width(rowCellWidth)
            .fillMaxHeight()
            .onPlaced { coords ->
                boundsHolder.cellRects[cell.label] = coords.boundsInRoot()
            }
            .clip(cellShape)
            .background(bgColor)
            .then(
                if (isSelected || isHovered) {
                    Modifier.border(
                        width = if (isHovered) 1.5.dp else 1.dp,
                        color = palette.primary,
                        shape = cellShape
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = cell.label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = when {
                    isHovered && isCompactPad -> 15.sp
                    isHovered -> 17.sp
                    isWideDigitRow && isCompactPad -> 11.sp
                    isWideDigitRow -> 13.sp
                    isCompactPad -> 13.5.sp
                    else -> 15.sp
                },
                fontWeight = when {
                    isHovered || isSelected -> FontWeight.Bold
                    cell.hasMatches -> FontWeight.SemiBold
                    else -> FontWeight.Normal
                }
            ),
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
