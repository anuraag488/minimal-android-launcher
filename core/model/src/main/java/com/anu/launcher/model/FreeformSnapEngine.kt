package com.anu.launcher.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Resolution-independent freeform bounds for any Home item:
 * - [xPct] & [widthPct] are percentages of the page width (0..100).
 * - [yDp] & [heightDp] are density-independent vertical coordinates in dp.
 */
@Immutable
@Serializable
data class FreeformRect(
    val xPct: Float,
    val yDp: Float,
    val widthPct: Float,
    val heightDp: Float
) {
    val rightPct: Float get() = xPct + widthPct
    val centerXPct: Float get() = xPct + widthPct * 0.5f
    val bottomDp: Float get() = yDp + heightDp
    val centerYDp: Float get() = yDp + heightDp * 0.5f

    fun sanitized(
        minWidthPct: Float = MIN_WIDTH_PCT,
        minHeightDp: Float = MIN_HEIGHT_DP,
        maxBottomDp: Float? = null
    ): FreeformRect {
        val safeMinW = minWidthPct.coerceIn(4f, 100f)
        val safeMinH = minHeightDp.coerceIn(24f, MAX_HEIGHT_DP)
        val safeW = widthPct.takeIf { it.isFinite() }?.coerceIn(safeMinW, 100f) ?: safeMinW
        val safeX = xPct.takeIf { it.isFinite() }?.coerceIn(0f, (100f - safeW).coerceAtLeast(0f)) ?: 0f
        val effectiveMaxH = maxBottomDp?.coerceAtLeast(safeMinH) ?: MAX_HEIGHT_DP
        val safeH = heightDp.takeIf { it.isFinite() }?.coerceIn(safeMinH, effectiveMaxH) ?: safeMinH
        val maxY = if (maxBottomDp != null) (maxBottomDp - safeH).coerceAtLeast(0f) else MAX_Y_DP
        val safeY = yDp.takeIf { it.isFinite() }?.coerceIn(0f, maxY) ?: 0f
        return FreeformRect(safeX, safeY, safeW, safeH)
    }

    fun overlaps(other: FreeformRect): Boolean =
        xPct < other.rightPct - 0.1f &&
            rightPct > other.xPct + 0.1f &&
            yDp < other.bottomDp - 0.5f &&
            bottomDp > other.yDp + 0.5f

    fun nearlyEquals(other: FreeformRect): Boolean =
        abs(xPct - other.xPct) < 0.05f &&
            abs(yDp - other.yDp) < 0.25f &&
            abs(widthPct - other.widthPct) < 0.05f &&
            abs(heightDp - other.heightDp) < 0.25f

    companion object {
        const val MIN_WIDTH_PCT = 10f
        const val MIN_HEIGHT_DP = 40f
        const val MAX_HEIGHT_DP = 2400f
        const val MAX_Y_DP = 6000f
        const val X_STEP_PCT = 2f
        const val Y_STEP_DP = 4f
    }
}

@Immutable
data class FreeformGuides(
    val verticalPct: List<Float> = emptyList(),
    val horizontalDp: List<Float> = emptyList()
) {
    val isEmpty: Boolean get() = verticalPct.isEmpty() && horizontalDp.isEmpty()
}

@Immutable
data class FreeformSnapResult(
    val rect: FreeformRect,
    val guides: FreeformGuides
)

object FreeformSnapEngine {
    const val X_SNAP_THRESHOLD_PCT = 2.4f
    const val Y_SNAP_THRESHOLD_DP = 10f

    private fun roundToStep(value: Float, step: Float): Float =
        (value / step).roundToInt() * step

    private fun buildXAnchors(neighbors: List<FreeformRect>): List<Float> = buildList(3 + neighbors.size * 3) {
        add(0f)
        add(50f)
        add(100f)
        neighbors.forEach { n ->
            add(n.xPct)
            add(n.centerXPct)
            add(n.rightPct)
        }
    }

    private fun buildYAnchors(neighbors: List<FreeformRect>, maxBottomDp: Float?): List<Float> = buildList(2 + neighbors.size * 3) {
        add(0f)
        if (maxBottomDp != null && maxBottomDp > 0f) {
            add(maxBottomDp * 0.5f)
            add(maxBottomDp)
        }
        neighbors.forEach { n ->
            add(n.yDp)
            add(n.centerYDp)
            add(n.bottomDp)
        }
    }

    fun snapMove(
        desired: FreeformRect,
        neighbors: List<FreeformRect>,
        maxBottomDp: Float?,
        snapEnabled: Boolean
    ): FreeformSnapResult {
        val clamped = desired.sanitized(minWidthPct = 4f, minHeightDp = 24f, maxBottomDp = maxBottomDp)
        if (!snapEnabled) {
            val raw = clamped.copy(
                xPct = roundToStep(clamped.xPct, 0.5f),
                yDp = roundToStep(clamped.yDp, 1f)
            ).sanitized(minWidthPct = 4f, minHeightDp = 24f, maxBottomDp = maxBottomDp)
            return FreeformSnapResult(raw, FreeformGuides())
        }

        val vGuides = mutableListOf<Float>()
        val hGuides = mutableListOf<Float>()

        val xAnchors = buildXAnchors(neighbors)
        var bestDx = Float.MAX_VALUE
        var snappedGuideX: Float? = null
        val xPoints = floatArrayOf(clamped.xPct, clamped.centerXPct, clamped.rightPct)
        for (anchor in xAnchors) {
            for (pt in xPoints) {
                val delta = anchor - pt
                if (abs(delta) <= X_SNAP_THRESHOLD_PCT && abs(delta) < abs(bestDx)) {
                    val candidateX = clamped.xPct + delta
                    if (candidateX >= -0.01f && candidateX + clamped.widthPct <= 100.01f) {
                        bestDx = delta
                        snappedGuideX = anchor
                    }
                }
            }
        }
        val finalX = if (snappedGuideX != null) {
            vGuides.add(snappedGuideX)
            (clamped.xPct + bestDx).coerceIn(0f, (100f - clamped.widthPct).coerceAtLeast(0f))
        } else {
            roundToStep(clamped.xPct, FreeformRect.X_STEP_PCT).coerceIn(0f, (100f - clamped.widthPct).coerceAtLeast(0f))
        }

        val yAnchors = buildYAnchors(neighbors, maxBottomDp)
        var bestDy = Float.MAX_VALUE
        var snappedGuideY: Float? = null
        val yPoints = floatArrayOf(clamped.yDp, clamped.centerYDp, clamped.bottomDp)
        val maxTop = if (maxBottomDp != null) (maxBottomDp - clamped.heightDp).coerceAtLeast(0f) else FreeformRect.MAX_Y_DP
        for (anchor in yAnchors) {
            for (pt in yPoints) {
                val delta = anchor - pt
                if (abs(delta) <= Y_SNAP_THRESHOLD_DP && abs(delta) < abs(bestDy)) {
                    val candidateY = clamped.yDp + delta
                    if (candidateY >= -0.5f && candidateY <= maxTop + 0.5f) {
                        bestDy = delta
                        snappedGuideY = anchor
                    }
                }
            }
        }
        val finalY = if (snappedGuideY != null) {
            hGuides.add(snappedGuideY)
            (clamped.yDp + bestDy).coerceIn(0f, maxTop)
        } else {
            roundToStep(clamped.yDp, FreeformRect.Y_STEP_DP).coerceIn(0f, maxTop)
        }

        val out = FreeformRect(finalX, finalY, clamped.widthPct, clamped.heightDp)
            .sanitized(minWidthPct = 4f, minHeightDp = 24f, maxBottomDp = maxBottomDp)
        return FreeformSnapResult(out, FreeformGuides(vGuides.distinct(), hGuides.distinct()))
    }

    fun snapResize(
        desired: FreeformRect,
        affectsLeft: Boolean,
        affectsTop: Boolean,
        affectsRight: Boolean,
        affectsBottom: Boolean,
        minWidthPct: Float,
        minHeightDp: Float,
        maxBottomDp: Float?,
        neighbors: List<FreeformRect>,
        snapEnabled: Boolean
    ): FreeformSnapResult {
        var left = desired.xPct
        var right = desired.rightPct
        var top = desired.yDp
        var bottom = desired.bottomDp

        val vGuides = mutableListOf<Float>()
        val hGuides = mutableListOf<Float>()

        fun snapAxisEdge(
            value: Float,
            anchors: List<Float>,
            threshold: Float,
            step: Float,
            minBound: Float,
            maxBound: Float,
            guidesOut: MutableList<Float>
        ): Float {
            val clampedVal = value.coerceIn(minBound, maxBound)
            if (!snapEnabled) return roundToStep(clampedVal, if (step >= 4f) 1f else 0.5f).coerceIn(minBound, maxBound)
            var bestAnchor: Float? = null
            var bestDist = threshold + 0.001f
            for (a in anchors) {
                if (a < minBound - 0.01f || a > maxBound + 0.01f) continue
                val d = abs(a - clampedVal)
                if (d < bestDist) {
                    bestDist = d
                    bestAnchor = a
                }
            }
            return if (bestAnchor != null) {
                guidesOut.add(bestAnchor)
                bestAnchor.coerceIn(minBound, maxBound)
            } else {
                roundToStep(clampedVal, step).coerceIn(minBound, maxBound)
            }
        }

        val xAnchors = buildXAnchors(neighbors)
        val yAnchors = buildYAnchors(neighbors, maxBottomDp)
        val maxYEdge = maxBottomDp ?: (FreeformRect.MAX_Y_DP + FreeformRect.MAX_HEIGHT_DP)

        if (affectsLeft) {
            val maxLeft = (right - minWidthPct).coerceAtLeast(0f)
            left = snapAxisEdge(left, xAnchors, X_SNAP_THRESHOLD_PCT, FreeformRect.X_STEP_PCT, 0f, maxLeft, vGuides)
        }
        if (affectsRight) {
            val minRight = (left + minWidthPct).coerceAtMost(100f)
            right = snapAxisEdge(right, xAnchors, X_SNAP_THRESHOLD_PCT, FreeformRect.X_STEP_PCT, minRight, 100f, vGuides)
        }
        if (affectsTop) {
            val maxTop = (bottom - minHeightDp).coerceAtLeast(0f)
            top = snapAxisEdge(top, yAnchors, Y_SNAP_THRESHOLD_DP, FreeformRect.Y_STEP_DP, 0f, maxTop, hGuides)
        }
        if (affectsBottom) {
            val minBottom = (top + minHeightDp).coerceAtMost(maxYEdge)
            val maxBottom = (top + FreeformRect.MAX_HEIGHT_DP).coerceAtMost(maxYEdge)
            bottom = snapAxisEdge(bottom, yAnchors, Y_SNAP_THRESHOLD_DP, FreeformRect.Y_STEP_DP, minBottom, maxBottom, hGuides)
        }

        val out = FreeformRect(
            xPct = left,
            yDp = top,
            widthPct = (right - left).coerceAtLeast(minWidthPct),
            heightDp = (bottom - top).coerceAtLeast(minHeightDp)
        ).sanitized(minWidthPct = minWidthPct, minHeightDp = minHeightDp, maxBottomDp = maxBottomDp)

        return FreeformSnapResult(out, FreeformGuides(vGuides.distinct(), hGuides.distinct()))
    }
}
