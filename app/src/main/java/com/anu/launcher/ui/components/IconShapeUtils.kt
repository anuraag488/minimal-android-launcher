package com.anu.launcher.ui.components
import com.anu.launcher.model.CustomIconShapeMode
import com.anu.launcher.model.CustomIconShapeConfig
import androidx.compose.runtime.mutableStateOf
import android.os.Looper
import androidx.compose.ui.graphics.RectangleShape
import android.content.res.Resources

import android.graphics.Matrix
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import com.anu.launcher.data.LauncherLogger
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.theme.LocalLauncherIconShape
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

private fun buildSquircleUnitPath(power: Double = 4.2): AndroidPath = AndroidPath().apply {
    val half = 0.5f
    val safePower = power.coerceIn(2.0, 8.0)
    val exponent = 2.0 / safePower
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

private fun buildCustomCornersUnitPath(config: CustomIconShapeConfig): AndroidPath {
    val safe = config.sanitized()
    if (safe.squircleEnabled) {
        return buildSquircleUnitPath(power = safe.squirclePowerTenths / 10.0)
    }
    return AndroidPath().apply {
        if (safe.uniformCorners) {
            if (safe.cornerRadiusPercent <= 0) {
                addRect(RectF(0f, 0f, 1f, 1f), AndroidPath.Direction.CW)
            } else {
                val r = safe.cornerRadiusPercent / 100f
                addRoundRect(RectF(0f, 0f, 1f, 1f), r, r, AndroidPath.Direction.CW)
            }
        } else {
            val tl = safe.topLeftPercent / 100f
            val tr = safe.topRightPercent / 100f
            val br = safe.bottomRightPercent / 100f
            val bl = safe.bottomLeftPercent / 100f
            val radii = floatArrayOf(tl, tl, tr, tr, br, br, bl, bl)
            addRoundRect(RectF(0f, 0f, 1f, 1f), radii, AndroidPath.Direction.CW)
        }
    }
}

private fun buildCustomPolygonUnitPath(config: CustomIconShapeConfig): AndroidPath {
    val safe = config.sanitized()
    val sides = safe.polygonSides
    val inner = safe.polygonInnerRadiusPercent / 100.0
    val rounding = safe.polygonRoundingPercent / 100f
    val rotRad = Math.toRadians((safe.polygonRotationDegrees - 90).toDouble())
    val isStar = inner < 0.995
    val totalVerts = if (isStar) sides * 2 else sides
    val vx = FloatArray(totalVerts)
    val vy = FloatArray(totalVerts)
    for (i in 0 until totalVerts) {
        val ang = rotRad + (2.0 * PI * i) / totalVerts
        val r = if (!isStar || i % 2 == 0) 1.0 else inner
        vx[i] = (r * cos(ang)).toFloat()
        vy[i] = (r * sin(ang)).toFloat()
    }

    val raw = AndroidPath()
    val t = rounding * 0.48f
    if (t <= 0.001f) {
        raw.moveTo(vx[0], vy[0])
        for (i in 1 until totalVerts) {
            raw.lineTo(vx[i], vy[i])
        }
        raw.close()
    } else {
        for (i in 0 until totalVerts) {
            val prev = (i - 1 + totalVerts) % totalVerts
            val next = (i + 1) % totalVerts
            val cx = vx[i]
            val cy = vy[i]
            val p1x = cx + (vx[prev] - cx) * t
            val p1y = cy + (vy[prev] - cy) * t
            val p2x = cx + (vx[next] - cx) * t
            val p2y = cy + (vy[next] - cy) * t
            if (i == 0) {
                raw.moveTo(p1x, p1y)
            } else {
                raw.lineTo(p1x, p1y)
            }
            raw.quadTo(cx, cy, p2x, p2y)
        }
        raw.close()
    }

    val bounds = RectF()
    raw.computeBounds(bounds, true)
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
    raw.transform(matrix)
    return raw
}

object CustomIconShapeRegistry {
    private val lock = Any()

    @Volatile
    var activeConfig: CustomIconShapeConfig = CustomIconShapeConfig()
        private set

    internal val activeConfigState = mutableStateOf(CustomIconShapeConfig())

    private var cachedSig: String? = null
    private var cachedUnitPath: AndroidPath? = null

    fun update(config: CustomIconShapeConfig) {
        val safe = config.sanitized()
        activeConfig = safe
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (activeConfigState.value != safe) {
                activeConfigState.value = safe
            }
        } else {
            SharedMainHandler.post {
                if (activeConfigState.value != safe) {
                    activeConfigState.value = safe
                }
            }
        }
    }

    fun activeSignature(): String = activeConfig.cacheSignature()

    fun getScaledCopy(
        sizePx: Float,
        config: CustomIconShapeConfig = activeConfig
    ): AndroidPath {
        val safe = config.sanitized()
        val sig = safe.cacheSignature()
        val unitCopy = synchronized(lock) {
            if (cachedSig != sig || cachedUnitPath == null) {
                cachedSig = sig
                cachedUnitPath = runCatching {
                    when (safe.mode) {
                        CustomIconShapeMode.CORNERS -> buildCustomCornersUnitPath(safe)
                        CustomIconShapeMode.POLYGON -> buildCustomPolygonUnitPath(safe)
                    }
                }.onFailure { err ->
                    LauncherLogger.w(ICON_SHAPE_TAG, "Failed to build custom icon path ($sig); falling back", err)
                }.getOrElse {
                    buildRoundedSquareUnitPath()
                }
            }
            AndroidPath(cachedUnitPath!!)
        }
        val scaleMatrix = Matrix().apply { setScale(sizePx, sizePx) }
        unitCopy.transform(scaleMatrix)
        return unitCopy
    }
}

fun iconShapeCacheKey(shape: IconShapeOption): String = when (shape) {
    IconShapeOption.CUSTOM -> "custom:${CustomIconShapeRegistry.activeSignature()}"
    else -> shape.storageKey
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

private object SystemIconMaskUnitCache {
    private val lock = Any()
    private var cachedMaskSpec: String? = null
    private var cachedUnitPath: AndroidPath? = null

    private fun readSystemMaskSpec(): String = runCatching {
        val sysRes = Resources.getSystem()
        val id = sysRes.getIdentifier("config_icon_mask", "string", "android")
        if (id != 0) sysRes.getString(id) else ""
    }.getOrDefault("")

    fun getScaledCopy(sizePx: Float): AndroidPath? {
        val spec = readSystemMaskSpec()
        val unitCopy = synchronized(lock) {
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
 * and Compose [iconComposeShape] so folders, shortcuts, and app icons match cleanly.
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
                round, round,   // top-left
                round, round,   // top-right
                corner, corner, // bottom-right
                round, round    // bottom-left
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

        IconShapeOption.CUSTOM -> {
            return CustomIconShapeRegistry.getScaledCopy(s)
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

private fun createGenericIconShape(shape: IconShapeOption): Shape = GenericShape { size, _ ->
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

private val CACHED_ROUNDED_SQUARE_SHAPE: Shape = RoundedCornerShape(percent = 24)
private val CACHED_SQUARE_SHAPE: Shape = RectangleShape
private val CACHED_SOFT_SQUARE_SHAPE: Shape = RoundedCornerShape(percent = 8)
private val CACHED_TEARDROP_SHAPE: Shape = RoundedCornerShape(
    topStartPercent = 50,
    topEndPercent = 50,
    bottomEndPercent = 14,
    bottomStartPercent = 50
)
private val CACHED_SYSTEM_SHAPE: Shape = createGenericIconShape(IconShapeOption.SYSTEM)
private val CACHED_SQUIRCLE_SHAPE: Shape = createGenericIconShape(IconShapeOption.SQUIRCLE)
private val CACHED_COOKIE_SHAPE: Shape = createGenericIconShape(IconShapeOption.COOKIE)
private val CACHED_CLOVER_SHAPE: Shape = createGenericIconShape(IconShapeOption.CLOVER)
private val CACHED_SOFT_BURST_SHAPE: Shape = createGenericIconShape(IconShapeOption.SOFT_BURST)
private val CACHED_SUNNY_SHAPE: Shape = createGenericIconShape(IconShapeOption.SUNNY)
private val CACHED_ARCH_SHAPE: Shape = createGenericIconShape(IconShapeOption.ARCH)
private val CACHED_PENTAGON_SHAPE: Shape = createGenericIconShape(IconShapeOption.PENTAGON)
private val CACHED_CUSTOM_SHAPE: Shape = GenericShape { size, _ ->
    val cfg = CustomIconShapeRegistry.activeConfigState.value
    val dim = minOf(size.width, size.height)
    if (!dim.isFinite() || dim <= 0.5f) return@GenericShape
    val dx = (size.width - dim) / 2f
    val dy = (size.height - dim) / 2f
    val androidPath = CustomIconShapeRegistry.getScaledCopy(dim, cfg)
    if (dx != 0f || dy != 0f) {
        androidPath.offset(dx, dy)
    }
    addPath(androidPath.asComposePath())
}

/**
 * Cached Compose [Shape] corresponding to [IconShapeOption].
 * Uses native [CircleShape] / [RoundedCornerShape] where possible and singleton
 * [GenericShape] instances otherwise to avoid per-recomposition allocations and
 * hardware shadow outline issues.
 */
fun iconComposeShape(shape: IconShapeOption): Shape = when (shape) {
    IconShapeOption.SYSTEM -> CACHED_SYSTEM_SHAPE
    IconShapeOption.CIRCLE -> CircleShape
    IconShapeOption.SQUIRCLE -> CACHED_SQUIRCLE_SHAPE
    IconShapeOption.ROUNDED_SQUARE -> CACHED_ROUNDED_SQUARE_SHAPE
    IconShapeOption.TEARDROP -> CACHED_TEARDROP_SHAPE
    IconShapeOption.SQUARE -> CACHED_SQUARE_SHAPE
    IconShapeOption.SOFT_SQUARE -> CACHED_SOFT_SQUARE_SHAPE
    IconShapeOption.COOKIE -> CACHED_COOKIE_SHAPE
    IconShapeOption.CLOVER -> CACHED_CLOVER_SHAPE
    IconShapeOption.SOFT_BURST -> CACHED_SOFT_BURST_SHAPE
    IconShapeOption.SUNNY -> CACHED_SUNNY_SHAPE
    IconShapeOption.ARCH -> CACHED_ARCH_SHAPE
    IconShapeOption.PENTAGON -> CACHED_PENTAGON_SHAPE
    IconShapeOption.CUSTOM -> CACHED_CUSTOM_SHAPE
}

/**
 * Convenience composable returning the cached [Shape] for the currently active
 * [LocalLauncherIconShape].
 */
@Composable
fun rememberLauncherIconShape(): Shape = iconComposeShape(LocalLauncherIconShape.current)
