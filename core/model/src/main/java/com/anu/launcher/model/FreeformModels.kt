package com.anu.launcher.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/**
 * Total Launcher-style freeform placement bounds for any [HomeItem] on a page:
 * - [xFrac], [wFrac] are normalized fractions of the page's usable width (`0f..1f`)
 *   so horizontal layout scales cleanly across DPI/padding/screen-width changes.
 * - [yDp], [hDp] are vertical coordinates in density-independent pixels (`dp`)
 *   so vertically scrollable pages grow naturally without stretching aspect ratios.
 */
@Immutable
@Serializable
data class FreeformBounds(
    val xFrac: Float = 0f,
    val yDp: Float = 0f,
    val wFrac: Float = FreeformConfig.DEFAULT_ICON_W_FRAC,
    val hDp: Float = FreeformConfig.DEFAULT_ICON_H_DP
) {
    val rightFrac: Float get() = (xFrac + wFrac).coerceAtMost(1f)
    val bottomDp: Float get() = yDp + hDp
    val centerXFrac: Float get() = xFrac + wFrac * 0.5f
    val centerYDp: Float get() = yDp + hDp * 0.5f

    fun overlaps(
        other: FreeformBounds,
        marginFrac: Float = 0.002f,
        marginDp: Float = 1f
    ): Boolean {
        return xFrac < other.rightFrac - marginFrac &&
            rightFrac > other.xFrac + marginFrac &&
            yDp < other.bottomDp - marginDp &&
            bottomDp > other.yDp + marginDp
    }

    fun sanitized(
        minWFrac: Float = FreeformConfig.MIN_ICON_W_FRAC,
        minHDp: Float = FreeformConfig.MIN_ICON_H_DP,
        maxBottomDp: Float? = null
    ): FreeformBounds {
        val safeMinW = minWFrac.coerceIn(0.05f, 1f)
        val safeMinH = minHDp.coerceIn(24f, FreeformConfig.MAX_ITEM_H_DP)
        val rawW = if (wFrac.isFinite()) wFrac else safeMinW
        val clampedW = rawW.coerceIn(safeMinW, 1f)
        val rawX = if (xFrac.isFinite()) xFrac else 0f
        val clampedX = rawX.coerceIn(0f, (1f - clampedW).coerceAtLeast(0f))

        val maxH = if (maxBottomDp != null && maxBottomDp.isFinite() && maxBottomDp > safeMinH) {
            minOf(FreeformConfig.MAX_ITEM_H_DP, maxBottomDp)
        } else {
            FreeformConfig.MAX_ITEM_H_DP
        }
        val rawH = if (hDp.isFinite()) hDp else safeMinH
        val clampedH = rawH.coerceIn(safeMinH, maxH)
        val maxY = if (maxBottomDp != null && maxBottomDp.isFinite()) {
            (maxBottomDp - clampedH).coerceAtLeast(0f)
        } else {
            (FreeformConfig.MAX_CANVAS_HEIGHT_DP - clampedH).coerceAtLeast(0f)
        }
        val rawY = if (yDp.isFinite()) yDp else 0f
        val clampedY = rawY.coerceIn(0f, maxY)

        return FreeformBounds(
            xFrac = clampedX,
            yDp = clampedY,
            wFrac = clampedW,
            hDp = clampedH
        )
    }

    fun snapped(stepDp: Float, pageWidthDp: Float): FreeformBounds {
        if (stepDp <= 0.5f || pageWidthDp <= 1f) return this
        val xDp = xFrac * pageWidthDp
        val wDp = wFrac * pageWidthDp
        val snappedXDp = (xDp / stepDp).roundToInt() * stepDp
        val snappedWDp = (wDp / stepDp).roundToInt() * stepDp
        val snappedYDp = (yDp / stepDp).roundToInt() * stepDp
        val snappedHDp = (hDp / stepDp).roundToInt() * stepDp
        return FreeformBounds(
            xFrac = (snappedXDp / pageWidthDp).coerceIn(0f, 1f),
            yDp = snappedYDp.coerceAtLeast(0f),
            wFrac = (snappedWDp / pageWidthDp).coerceIn(0.05f, 1f),
            hDp = snappedHDp.coerceAtLeast(24f)
        )
    }
}

object FreeformConfig {
    /** Reference vertical viewport height used only when migrating legacy grid rows to dp. */
    const val DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP = 720f

    const val DEFAULT_SNAP_DP = 4
    const val MIN_SNAP_DP = 1
    const val MAX_SNAP_DP = 16
    val SNAP_PRESETS_DP = listOf(1, 2, 4, 8, 12, 16)

    const val MIN_ICON_W_FRAC = 0.10f
    const val MIN_ICON_H_DP = 48f
    const val DEFAULT_ICON_W_FRAC = 0.20f
    const val DEFAULT_ICON_H_DP = 90f

    const val MIN_WIDGET_W_FRAC = 0.14f
    const val MIN_WIDGET_H_DP = 44f
    const val MIN_BUILTIN_W_FRAC = 0.20f
    const val MIN_BUILTIN_H_DP = 48f

    const val ENLARGED_FOLDER_MIN_W_FRAC = 0.30f
    const val ENLARGED_FOLDER_MIN_H_DP = 124f

    const val MAX_ITEM_H_DP = 2400f
    const val MAX_CANVAS_HEIGHT_DP = 6400f
    const val EDIT_BOTTOM_BUFFER_DP = 180f

    fun sanitizeSnapDp(value: Int): Int = value.coerceIn(MIN_SNAP_DP, MAX_SNAP_DP)

    fun fromGridRect(
        rect: GridRect,
        subColumns: Int,
        subRows: Int,
        referenceViewportHeightDp: Float = DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
    ): FreeformBounds {
        val safeCols = subColumns.coerceAtLeast(1).toFloat()
        val safeRows = subRows.coerceAtLeast(1).toFloat()
        val subRowDp = referenceViewportHeightDp.coerceAtLeast(240f) / safeRows
        val wFrac = (rect.colSpan.coerceAtLeast(1) / safeCols).coerceIn(0.05f, 1f)
        val xFrac = (rect.col.coerceAtLeast(0) / safeCols).coerceIn(0f, (1f - wFrac).coerceAtLeast(0f))
        val yDp = (rect.row.coerceAtLeast(0) * subRowDp).coerceAtLeast(0f)
        val hDp = (rect.rowSpan.coerceAtLeast(1) * subRowDp).coerceIn(24f, MAX_ITEM_H_DP)
        return FreeformBounds(
            xFrac = xFrac,
            yDp = yDp,
            wFrac = wFrac,
            hDp = hDp
        )
    }

    fun toLegacyGridRect(
        bounds: FreeformBounds,
        subColumns: Int,
        subRows: Int,
        maxSubRows: Int,
        referenceViewportHeightDp: Float = DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
    ): GridRect {
        val safeCols = subColumns.coerceAtLeast(1)
        val safeRows = subRows.coerceAtLeast(1)
        val safeMaxRows = maxSubRows.coerceAtLeast(safeRows)
        val subRowDp = referenceViewportHeightDp.coerceAtLeast(240f) / safeRows.toFloat()

        val cSpan = (bounds.wFrac * safeCols).roundToInt().coerceIn(1, safeCols)
        val col = (bounds.xFrac * safeCols).roundToInt().coerceIn(0, (safeCols - cSpan).coerceAtLeast(0))
        val rSpan = (bounds.hDp / subRowDp).roundToInt().coerceIn(1, safeMaxRows)
        val row = (bounds.yDp / subRowDp).roundToInt().coerceIn(0, (safeMaxRows - rSpan).coerceAtLeast(0))
        return GridRect(col = col, row = row, colSpan = cSpan, rowSpan = rSpan)
    }

    fun formatBoundsSummary(bounds: FreeformBounds): String {
        val wPct = (bounds.wFrac * 100f).roundToInt().coerceIn(1, 100)
        val hInt = bounds.hDp.roundToInt().coerceAtLeast(1)
        return "${wPct}% × ${hInt}dp"
    }
}
