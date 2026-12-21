package com.anu.launcher.ui.components

import android.graphics.Matrix
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import com.anu.launcher.data.LauncherLogger
import com.anu.launcher.model.IconShapeOption
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

private const val ICON_SHAPE_TAG = "IconShapeUtils"
private val squircleUnitPathLock = Any()
private var cachedSquircleUnitPath: AndroidPath? = null

/**
 * Returns true when [iconComposeShape] produces a native Compose convex Outline
 * suitable for hardware shadow elevation across all supported Android versions.
 */
fun isConvexIconShape(shape: IconShapeOption): Boolean = when (shape) {
    IconShapeOption.CIRCLE,
    IconShapeOption.ROUNDED_SQUARE,
    IconShapeOption.TEARDROP,
    IconShapeOption.SQUARE -> true
    IconShapeOption.SYSTEM,
    IconShapeOption.SQUIRCLE -> false
}

private fun getOrBuildSquircleUnitPathCopy(): AndroidPath {
    synchronized(squircleUnitPathLock) {
        val existing = cachedSquircleUnitPath
        if (existing != null) return AndroidPath(existing)
        val built = AndroidPath().apply {
            val half = 0.5f
            val exponent = 2.0 / 4.2 // Smooth continuous superellipse
            val steps = 72
            for (i in 0..steps) {
                val theta = (2.0 * PI * i) / steps
                val ct = cos(theta)
                val st = sin(theta)
                val x = (half + half * sign(ct) * abs(ct).pow(exponent)).toFloat()
                val y = (half + half * sign(st) * abs(st).pow(exponent)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        cachedSquircleUnitPath = built
        return AndroidPath(built)
    }
}

/**
 * Builds an [AndroidPath] for [shape] fitting a [sizePx] x [sizePx] square.
 * Shared by both Bitmap icon rendering (adaptive & reshaped legacy icons)
 * and Compose [iconComposeShape] so folders, shortcuts, and app icons match cleanly.
 */
fun createIconMaskPath(shape: IconShapeOption, sizePx: Float): AndroidPath {
    val s = if (sizePx.isFinite()) sizePx.coerceAtLeast(1f) else 1f
    val path = AndroidPath()

    when (shape) {
        IconShapeOption.SYSTEM -> {
            val systemMask = runCatching {
                val mask = AdaptiveIconDrawable(null, null).iconMask
                if (mask != null && !mask.isEmpty) {
                    val copy = AndroidPath(mask)
                    val bounds = RectF()
                    copy.computeBounds(bounds, true)
                    val scaleBase = maxOf(bounds.width(), bounds.height())
                        .takeIf { it.isFinite() && it > 1f } ?: 100f
                    val scale = s / scaleBase
                    val scaledW = bounds.width() * scale
                    val scaledH = bounds.height() * scale
                    val matrix = Matrix().apply {
                        postTranslate(-bounds.left, -bounds.top)
                        postScale(scale, scale)
                        postTranslate((s - scaledW) / 2f, (s - scaledH) / 2f)
                    }
                    copy.transform(matrix)
                    copy
                } else {
                    null
                }
            }.onFailure { err ->
                LauncherLogger.w(ICON_SHAPE_TAG, "Failed to read system icon mask", err)
            }.getOrNull()

            if (systemMask != null) {
                return systemMask
            }
            val r = s * 0.24f
            path.addRoundRect(RectF(0f, 0f, s, s), r, r, AndroidPath.Direction.CW)
        }

        IconShapeOption.CIRCLE -> {
            path.addOval(RectF(0f, 0f, s, s), AndroidPath.Direction.CW)
        }

        IconShapeOption.SQUIRCLE -> {
            val scaled = getOrBuildSquircleUnitPathCopy()
            val matrix = Matrix().apply { setScale(s, s) }
            scaled.transform(matrix)
            return scaled
        }

        IconShapeOption.ROUNDED_SQUARE -> {
            val r = s * 0.24f
            path.addRoundRect(RectF(0f, 0f, s, s), r, r, AndroidPath.Direction.CW)
        }

        IconShapeOption.TEARDROP -> {
            val round = s * 0.50f
            val corner = s * 0.14f
            val radii = floatArrayOf(
                round, round,   // top-left
                round, round,   // top-right
                corner, corner, // bottom-right
                round, round    // bottom-left
            )
            path.addRoundRect(RectF(0f, 0f, s, s), radii, AndroidPath.Direction.CW)
        }

        IconShapeOption.SQUARE -> {
            val r = s * 0.08f
            path.addRoundRect(RectF(0f, 0f, s, s), r, r, AndroidPath.Direction.CW)
        }
    }

    return path
}

/**
 * Compose [Shape] corresponding to [IconShapeOption].
 * Uses native [CircleShape] / [RoundedCornerShape] where possible to avoid offscreen
 * GenericShape border bitmaps and hardware shadow outline issues.
 */
fun iconComposeShape(shape: IconShapeOption): Shape = when (shape) {
    IconShapeOption.CIRCLE -> CircleShape
    IconShapeOption.ROUNDED_SQUARE -> RoundedCornerShape(percent = 24)
    IconShapeOption.SQUARE -> RoundedCornerShape(percent = 8)
    IconShapeOption.TEARDROP -> RoundedCornerShape(
        topStartPercent = 50,
        topEndPercent = 50,
        bottomEndPercent = 14,
        bottomStartPercent = 50
    )
    IconShapeOption.SYSTEM,
    IconShapeOption.SQUIRCLE -> GenericShape { size, _ ->
        val dim = minOf(size.width, size.height)
        if (!dim.isFinite() || dim <= 0.5f) return@GenericShape
        val dx = (size.width - dim) / 2f
        val dy = (size.height - dim) / 2f
        val androidPath = createIconMaskPath(shape, dim)
        if (dx != 0f || dy != 0f) {
            androidPath.offset(dx, dy)
        }
        addPath(androidPath.asComposePath())
    }
}
