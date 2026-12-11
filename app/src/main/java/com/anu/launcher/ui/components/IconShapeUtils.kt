package com.anu.launcher.ui.components

import android.graphics.Matrix
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import com.anu.launcher.model.IconShapeOption
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Builds an [AndroidPath] for [shape] fitting a [sizePx] x [sizePx] square.
 * Shared by both Bitmap icon rendering (adaptive & reshaped legacy icons)
 * and Compose [iconComposeShape] so folders, shortcuts, and app icons match cleanly.
 */
fun createIconMaskPath(shape: IconShapeOption, sizePx: Float): AndroidPath {
    val s = sizePx.coerceAtLeast(1f)
    val path = AndroidPath()

    when (shape) {
        IconShapeOption.SYSTEM -> {
            val systemMask = runCatching {
                val mask = AdaptiveIconDrawable(null, null).iconMask
                if (mask != null && !mask.isEmpty) {
                    val copy = AndroidPath(mask)
                    val bounds = RectF()
                    copy.computeBounds(bounds, true)
                    val scaleBase = maxOf(bounds.width(), bounds.height()).takeIf { it > 1f } ?: 100f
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
            val half = s / 2f
            val exponent = 2.0 / 4.2 // Smooth continuous superellipse
            val steps = 72
            for (i in 0..steps) {
                val theta = (2.0 * PI * i) / steps
                val ct = cos(theta)
                val st = sin(theta)
                val x = (half + half * sign(ct) * abs(ct).pow(exponent)).toFloat()
                val y = (half + half * sign(st) * abs(st).pow(exponent)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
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
 */
fun iconComposeShape(shape: IconShapeOption): Shape {
    return GenericShape { size, _ ->
        val dim = minOf(size.width, size.height).coerceAtLeast(1f)
        val dx = (size.width - dim) / 2f
        val dy = (size.height - dim) / 2f
        val androidPath = createIconMaskPath(shape, dim)
        if (dx != 0f || dy != 0f) {
            androidPath.offset(dx, dy)
        }
        addPath(androidPath.asComposePath())
    }
}
