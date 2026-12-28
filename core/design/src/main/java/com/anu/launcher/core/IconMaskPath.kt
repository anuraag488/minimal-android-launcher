package com.anu.launcher.core

import android.content.res.Resources
import android.graphics.Matrix
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import com.anu.launcher.model.IconShapeOption
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

private const val ICON_SHAPE_TAG = "IconShapeUtils"
private val unitPathCacheLock = Any()
private val unitPathCache = HashMap<IconShapeOption, AndroidPath>()

private fun buildRoundedSquareUnitPath(radiusFraction: Float = 0.24f): AndroidPath =
    AndroidPath().apply {
        addRoundRect(RectF(0f, 0f, 1f, 1f), radiusFraction, radiusFraction, AndroidPath.Direction.CW)
    }

private fun buildSquircleUnitPath(): AndroidPath = AndroidPath().apply {
    val half = 0.5f
    val exponent = 2.0 / 4.2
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

private fun fitPolygonToUnitPath(
    polygon: androidx.graphics.shapes.RoundedPolygon
): AndroidPath {
    val copy = AndroidPath()
    val cubics = polygon.cubics
    if (cubics.isEmpty()) return buildRoundedSquareUnitPath()
    val first = cubics[0]
    copy.moveTo(first.anchor0X, first.anchor0Y)
    for (i in cubics.indices) {
        val c = cubics[i]
        copy.cubicTo(
            c.control0X, c.control0Y,
            c.control1X, c.control1Y,
            c.anchor1X, c.anchor1Y
        )
    }
    copy.close()
    val bounds = RectF()
    copy.computeBounds(bounds, true)
    val w = bounds.width()
    val h = bounds.height()
    val scaleBase = maxOf(w, h)
    if (!scaleBase.isFinite() || scaleBase <= 0.001f) {
        return buildRoundedSquareUnitPath()
    }
    val scale = 1f / scaleBase
    val scaledW = w * scale
    val scaledH = h * scale
    val matrix = Matrix().apply {
        postTranslate(-bounds.left, -bounds.top)
        postScale(scale, scale)
        postTranslate((1f - scaledW) / 2f, (1f - scaledH) / 2f)
    }
    copy.transform(matrix)
    return copy
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun getOrBuildCachedUnitPathCopy(shape: IconShapeOption): AndroidPath {
    synchronized(unitPathCacheLock) {
        val cached = unitPathCache[shape]
        if (cached != null) return AndroidPath(cached)
        val built = runCatching {
            when (shape) {
                IconShapeOption.SQUIRCLE -> buildSquircleUnitPath()
                IconShapeOption.COOKIE -> fitPolygonToUnitPath(MaterialShapes.Cookie9Sided)
                IconShapeOption.CLOVER -> fitPolygonToUnitPath(MaterialShapes.Clover4Leaf)
                IconShapeOption.SOFT_BURST -> fitPolygonToUnitPath(MaterialShapes.SoftBurst)
                IconShapeOption.SUNNY -> fitPolygonToUnitPath(MaterialShapes.Sunny)
                IconShapeOption.ARCH -> fitPolygonToUnitPath(MaterialShapes.Arch)
                IconShapeOption.PENTAGON -> fitPolygonToUnitPath(MaterialShapes.Pentagon)
                else -> buildRoundedSquareUnitPath()
            }
        }.onFailure { err ->
            LauncherLogger.w(ICON_SHAPE_TAG, "Failed to build icon path for ${shape.storageKey}; falling back", err)
        }.getOrElse {
            buildRoundedSquareUnitPath()
        }
        unitPathCache[shape] = built
        return AndroidPath(built)
    }
}

object SystemIconMaskUnitCache {
    private val lock = Any()
    private var cachedMaskSpec: String? = null
    private var cachedUnitPath: AndroidPath? = null
    private var initialized: Boolean = false

    private fun readSystemMaskSpec(): String = runCatching {
        val sysRes = Resources.getSystem()
        val id = sysRes.getIdentifier("config_icon_mask", "string", "android")
        if (id != 0) sysRes.getString(id) else ""
    }.getOrDefault("")

    fun invalidate() {
        synchronized(lock) {
            initialized = false
        }
    }

    fun getScaledCopy(sizePx: Float): AndroidPath? {
        val unitCopy = synchronized(lock) {
            if (!initialized) {
                initialized = true
                val spec = readSystemMaskSpec()
                if (cachedMaskSpec != spec || cachedUnitPath == null) {
                    cachedMaskSpec = spec
                    cachedUnitPath = runCatching {
                        val mask = AdaptiveIconDrawable(null, null).iconMask
                        if (mask != null && !mask.isEmpty) {
                            val copy = AndroidPath(mask)
                            val bounds = RectF()
                            copy.computeBounds(bounds, true)
                            val scaleBase = maxOf(bounds.width(), bounds.height())
                                .takeIf { it.isFinite() && it > 1f } ?: 100f
                            val scale = 1f / scaleBase
                            val scaledW = bounds.width() * scale
                            val scaledH = bounds.height() * scale
                            val matrix = Matrix().apply {
                                postTranslate(-bounds.left, -bounds.top)
                                postScale(scale, scale)
                                postTranslate((1f - scaledW) / 2f, (1f - scaledH) / 2f)
                            }
                            copy.transform(matrix)
                            copy
                        } else {
                            null
                        }
                    }.onFailure { err ->
                        LauncherLogger.w(ICON_SHAPE_TAG, "Failed to read system icon mask", err)
                    }.getOrNull()
                }
            }
            cachedUnitPath?.let { AndroidPath(it) }
        } ?: return null

        val scaleMatrix = Matrix().apply { setScale(sizePx, sizePx) }
        unitCopy.transform(scaleMatrix)
        return unitCopy
    }
}

/**
 * Builds an [AndroidPath] for [shape] fitting a [sizePx] x [sizePx] square.
 * Shared by both Bitmap icon rendering (adaptive & reshaped legacy icons)
 * and Compose icon shapes so folders, shortcuts, and app icons match cleanly.
 */
fun createIconMaskPath(shape: IconShapeOption, sizePx: Float): AndroidPath {
    val s = if (sizePx.isFinite()) sizePx.coerceAtLeast(1f) else 1f
    val path = AndroidPath()

    when (shape) {
        IconShapeOption.SYSTEM -> {
            SystemIconMaskUnitCache.getScaledCopy(s)?.let { return it }
            val r = s * 0.24f
            path.addRoundRect(RectF(0f, 0f, s, s), r, r, AndroidPath.Direction.CW)
        }

        IconShapeOption.CIRCLE -> {
            path.addOval(RectF(0f, 0f, s, s), AndroidPath.Direction.CW)
        }

        IconShapeOption.ROUNDED_SQUARE -> {
            val r = s * 0.24f
            path.addRoundRect(RectF(0f, 0f, s, s), r, r, AndroidPath.Direction.CW)
        }

        IconShapeOption.TEARDROP -> {
            val round = s * 0.50f
            val corner = s * 0.14f
            val radii = floatArrayOf(
                round, round,
                round, round,
                corner, corner,
                round, round,
            )
            path.addRoundRect(RectF(0f, 0f, s, s), radii, AndroidPath.Direction.CW)
        }

        IconShapeOption.SQUARE -> {
            path.addRect(RectF(0f, 0f, s, s), AndroidPath.Direction.CW)
        }

        IconShapeOption.SOFT_SQUARE -> {
            val r = s * 0.08f
            path.addRoundRect(RectF(0f, 0f, s, s), r, r, AndroidPath.Direction.CW)
        }

        IconShapeOption.SQUIRCLE,
        IconShapeOption.COOKIE,
        IconShapeOption.CLOVER,
        IconShapeOption.SOFT_BURST,
        IconShapeOption.SUNNY,
        IconShapeOption.ARCH,
        IconShapeOption.PENTAGON -> {
            val scaled = getOrBuildCachedUnitPathCopy(shape)
            val matrix = Matrix().apply { setScale(s, s) }
            scaled.transform(matrix)
            return scaled
        }
    }

    return path
}
