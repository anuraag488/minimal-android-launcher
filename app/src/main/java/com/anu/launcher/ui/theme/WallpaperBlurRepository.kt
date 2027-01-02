package com.anu.launcher.ui.theme

import androidx.compose.ui.layout.onPlaced

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Stable
import android.Manifest
import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.HardwareRenderer
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.os.Build
import android.os.Environment
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.model.ThemeAppearanceConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import java.util.concurrent.atomic.AtomicInteger

@Immutable
data class WallpaperBlurBackdrop(
    val imageBitmap: ImageBitmap,
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val grainEnabled: Boolean = true
)

@Stable
class WallpaperBlurRenderState(
    initialEnabled: Boolean = false,
    initialGrainEnabled: Boolean = false,
    initialCurrent: WallpaperBlurBackdrop? = null,
    initialPrevious: WallpaperBlurBackdrop? = null,
    val progressProvider: () -> Float = { 1f }
) {
    var isEnabled by mutableStateOf(initialEnabled)
    var grainEnabled by mutableStateOf(initialGrainEnabled)
    var current by mutableStateOf(initialCurrent)
    var previous by mutableStateOf(initialPrevious)
}

enum class WallpaperBlurStatus {
    DISABLED,
    ACTIVE,
    PERMISSION_REQUIRED,
    LIVE_WALLPAPER,
    UNAVAILABLE
}

@Stable
class WallpaperBlurScrollContext(
    val windowOrigin: () -> Offset,
    val scrollOffsetYPx: () -> Float,
    val pagerOffsetPx: () -> Float = { 0f },
    val isScrolling: () -> Boolean = { false }
)

private class BlurCoordsHolder {
    var coords: LayoutCoordinates? = null
}

val LocalWallpaperBlurRenderState = staticCompositionLocalOf { WallpaperBlurRenderState() }
val LocalWallpaperBlurStatus = staticCompositionLocalOf { WallpaperBlurStatus.DISABLED }
val LocalParentHasWallpaperBlur = compositionLocalOf { false }
val LocalWallpaperBlurScrollContext = compositionLocalOf<WallpaperBlurScrollContext?> { null }

object WallpaperBlurRepository {

    private const val TAG = "WallpaperBlurRepo"
    private const val DOWNSAMPLE_FACTOR = 4
    private const val GRAIN_TILE_SIZE = 128

    private class CachedWallpaperCrop(
        val key: String,
        val bitmap: Bitmap
    ) {
        private val refCount = AtomicInteger(1)

        fun tryAcquire(): Boolean {
            while (true) {
                val current = refCount.get()
                if (current <= 0) return false
                if (refCount.compareAndSet(current, current + 1)) return true
            }
        }

        fun release() {
            if (refCount.decrementAndGet() == 0 && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private data class CachedBlurredBackdrop(
        val key: String,
        val backdrop: WallpaperBlurBackdrop
    )

    private val cropLock = Any()
    private val cacheGeneration = AtomicInteger(0)

    @Volatile
    private var cachedCrop: CachedWallpaperCrop? = null

    private data class CachedPreviewThumbnail(
        val key: String,
        val imageBitmap: ImageBitmap
    )

    @Volatile
    private var cachedBackdrop: CachedBlurredBackdrop? = null

    @Volatile
    private var cachedPreviewThumb: CachedPreviewThumbnail? = null

    @Volatile
    private var cachedGrainBrush: ShaderBrush? = null

    fun invalidateCache() {
        cacheGeneration.incrementAndGet()
        val oldCrop = synchronized(cropLock) {
            cachedCrop.also { cachedCrop = null }
        }
        oldCrop?.release()
        cachedBackdrop = null
        cachedPreviewThumb = null
        cachedGrainBrush = null
    }

    fun clearPreviewThumbnailCache() {
        cachedPreviewThumb = null
    }

    /**
     * Loads a compact center-cropped preview thumbnail of the user's current static wallpaper
     * for the Theme Editor preview canvas, returning null cleanly when permission is missing
     * or a live wallpaper is active.
     */
    @SuppressLint("MissingPermission")
    suspend fun loadWallpaperPreviewThumbnail(context: Context): ImageBitmap? {
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            val wm = runCatching { WallpaperManager.getInstance(appCtx) }.getOrNull()
                ?: return@withContext null
            val isLive = runCatching { wm.wallpaperInfo != null }.getOrDefault(false)
            if (isLive || !hasWallpaperReadAccess(appCtx)) {
                cachedPreviewThumb = null
                return@withContext null
            }
            val wallpaperId = runCatching { wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(-1)
            val startGen = cacheGeneration.get()
            val thumbKey = "thumb:$wallpaperId:$startGen"
            cachedPreviewThumb?.takeIf { it.key == thumbKey }?.let { return@withContext it.imageBitmap }

            val acquiredCrop = synchronized(cropLock) {
                cachedCrop
                    ?.takeIf { !it.bitmap.isRecycled && (wallpaperId < 0 || it.key.startsWith("id:$wallpaperId|")) }
                    ?.takeIf { it.tryAcquire() }
            }
            val fromCrop = if (acquiredCrop != null) {
                try {
                    runCatching {
                        acquiredCrop.bitmap.copy(Bitmap.Config.ARGB_8888, false)?.asImageBitmap()
                    }.getOrNull()
                } finally {
                    acquiredCrop.release()
                }
            } else {
                null
            }
            if (fromCrop != null) {
                if (cacheGeneration.get() == startGen) {
                    cachedPreviewThumb = CachedPreviewThumbnail(thumbKey, fromCrop)
                }
                return@withContext fromCrop
            }

            val drawable = try {
                wm.drawable
            } catch (_: SecurityException) {
                return@withContext null
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                return@withContext null
            } ?: return@withContext null

            val rendered = runCatching {
                renderCenterCroppedWallpaper(drawable, 360, 260)?.asImageBitmap()
            }.getOrNull() ?: return@withContext null

            if (cacheGeneration.get() == startGen) {
                cachedPreviewThumb = CachedPreviewThumbnail(thumbKey, rendered)
            }
            rendered
        }
    }

    /**
     * Returns true when either READ_EXTERNAL_STORAGE (e.g., granted via ADB/App Manager/Shizuku
     * or Android <= 12 runtime dialog) OR All Files Access (MANAGE_EXTERNAL_STORAGE on Android 11+)
     * is granted.
     */
    fun hasWallpaperReadAccess(context: Context): Boolean {
        val hasReadExternal = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        if (hasReadExternal) return true
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
    }

    private val grainLock = Any()

    fun getFrostGrainBrush(): ShaderBrush? {
        cachedGrainBrush?.let { return it }
        return synchronized(grainLock) {
            cachedGrainBrush?.let { return@synchronized it }
            val created = runCatching {
                val bmp = Bitmap.createBitmap(GRAIN_TILE_SIZE, GRAIN_TILE_SIZE, Bitmap.Config.ARGB_8888)
                val pixels = IntArray(GRAIN_TILE_SIZE * GRAIN_TILE_SIZE)
                var seed = 0x51A7F3C9
                for (idx in pixels.indices) {
                    // Two-tap triangular distribution for smooth, non-grid filmic frost grain
                    seed = seed * 1664525 + 1013904223
                    val u1 = (seed ushr 24) and 0xFF
                    seed = seed * 1664525 + 1013904223
                    val u2 = (seed ushr 24) and 0xFF
                    val v = (u1 + u2) ushr 1
                    val shade = if (v >= 128) 255 else 0
                    val alpha = (abs(v - 128) * 2).coerceIn(0, 255)
                    pixels[idx] = (alpha shl 24) or (shade shl 16) or (shade shl 8) or shade
                }
                bmp.setPixels(pixels, 0, GRAIN_TILE_SIZE, 0, 0, GRAIN_TILE_SIZE, GRAIN_TILE_SIZE)
                ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
            }.getOrNull()
            cachedGrainBrush = created
            created
        }
    }

    fun resolveDisplaySizePx(context: Context): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = context.getSystemService(WindowManager::class.java)
            val bounds = runCatching { wm?.currentWindowMetrics?.bounds }.getOrNull()
                ?: runCatching { wm?.maximumWindowMetrics?.bounds }.getOrNull()
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() to bounds.height()
            }
        }
        val dm = context.resources.displayMetrics
        return dm.widthPixels.coerceAtLeast(1) to dm.heightPixels.coerceAtLeast(1)
    }

    fun inspectBlurStatus(
        context: Context,
        enabled: Boolean,
        blurRadiusDp: Int
    ): WallpaperBlurStatus {
        if (!enabled || blurRadiusDp <= 0) return WallpaperBlurStatus.DISABLED
        val appCtx = context.applicationContext
        val wm = runCatching { WallpaperManager.getInstance(appCtx) }.getOrNull()
            ?: return WallpaperBlurStatus.UNAVAILABLE
        val isLiveWallpaper = runCatching { wm.wallpaperInfo != null }.getOrDefault(false)
        if (isLiveWallpaper) return WallpaperBlurStatus.LIVE_WALLPAPER
        if (!hasWallpaperReadAccess(appCtx)) return WallpaperBlurStatus.PERMISSION_REQUIRED
        return WallpaperBlurStatus.ACTIVE
    }

    @SuppressLint("MissingPermission")
    suspend fun loadBlurredWallpaper(
        context: Context,
        enabled: Boolean,
        blurRadiusDp: Int,
        vibrancyPercent: Int = ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT,
        grainEnabled: Boolean = true,
        wallpaperVersionKey: Int
    ): Pair<WallpaperBlurBackdrop?, WallpaperBlurStatus> {
        if (!enabled || blurRadiusDp <= 0) {
            return null to WallpaperBlurStatus.DISABLED
        }
        val appCtx = context.applicationContext
        val (screenW, screenH) = resolveDisplaySizePx(context)
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        return withContext(Dispatchers.IO) {
        val genAtStart = cacheGeneration.get()
        val wm = runCatching { WallpaperManager.getInstance(appCtx) }.getOrNull()
            ?: return@withContext null to WallpaperBlurStatus.UNAVAILABLE

        val isLiveWallpaper = runCatching { wm.wallpaperInfo != null }.getOrDefault(false)
        if (isLiveWallpaper) {
            cachedBackdrop = null
            LauncherLogger.d(TAG, "Wallpaper blur skipped: live wallpaper active")
            return@withContext null to WallpaperBlurStatus.LIVE_WALLPAPER
        }

        if (!hasWallpaperReadAccess(appCtx)) {
            cachedBackdrop = null
            LauncherLogger.d(TAG, "Wallpaper blur skipped: missing wallpaper read permission")
            return@withContext null to WallpaperBlurStatus.PERMISSION_REQUIRED
        }
        val systemWallpaperId = runCatching {
            wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        }.getOrDefault(-1)
        val clampedVibrancy = vibrancyPercent.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
            ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT
        )
        val wallpaperKey = if (systemWallpaperId >= 0) {
            "id:$systemWallpaperId"
        } else {
            "ver:$wallpaperVersionKey"
        }
        val backdropCacheKey = "$wallpaperKey|$screenW|$screenH|$blurRadiusDp|$clampedVibrancy|$grainEnabled"
        cachedBackdrop?.takeIf { it.key == backdropCacheKey }?.let { hit ->
            return@withContext hit.backdrop to WallpaperBlurStatus.ACTIVE
        }
        val cacheKey = "$wallpaperKey|$screenW|$screenH"

        val acquiredCrop = synchronized(cropLock) {
            cachedCrop
                ?.takeIf { it.key == cacheKey && !it.bitmap.isRecycled }
                ?.takeIf { it.tryAcquire() }
        }
        val mutableCopy = (if (acquiredCrop != null) {
            try {
                runCatching {
                    acquiredCrop.bitmap.copy(Bitmap.Config.ARGB_8888, true)
                }.getOrNull()
            } finally {
                acquiredCrop.release()
            }
        } else {
            null
        }) ?: run {
            val drawable = try {
                wm.drawable
            } catch (_: SecurityException) {
                return@withContext null to WallpaperBlurStatus.PERMISSION_REQUIRED
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                LauncherLogger.w(TAG, "Unable to read system wallpaper drawable", t)
                return@withContext null to WallpaperBlurStatus.UNAVAILABLE
            } ?: return@withContext null to WallpaperBlurStatus.UNAVAILABLE

            val targetW = (screenW / DOWNSAMPLE_FACTOR).coerceIn(160, 480)
            val targetH = (screenH / DOWNSAMPLE_FACTOR).coerceIn(160, 960)
            val cropped = runCatching {
                renderCenterCroppedWallpaper(drawable, targetW, targetH)
            }.onFailure { err ->
                LauncherLogger.w(TAG, "Failed to render center-cropped wallpaper", err)
            }.getOrNull() ?: return@withContext null to WallpaperBlurStatus.UNAVAILABLE

            val copyForBlur = try {
                cropped.copy(Bitmap.Config.ARGB_8888, true)
            } catch (t: Throwable) {
                if (!cropped.isRecycled) cropped.recycle()
                throw t
            }
            if (copyForBlur == null) {
                if (!cropped.isRecycled) cropped.recycle()
                return@run null
            }

            var oldCropToRelease: CachedWallpaperCrop? = null
            var shouldRecycleCropped = false
            synchronized(cropLock) {
                if (cacheGeneration.get() == genAtStart) {
                    oldCropToRelease = cachedCrop
                    cachedCrop = CachedWallpaperCrop(
                        key = cacheKey,
                        bitmap = cropped
                    )
                } else {
                    shouldRecycleCropped = true
                }
            }
            oldCropToRelease?.release()
            if (shouldRecycleCropped && !cropped.isRecycled) {
                cropped.recycle()
            }
            copyForBlur
        } ?: return@withContext null to WallpaperBlurStatus.UNAVAILABLE

        val scaledRadius = ((blurRadiusDp * density) / DOWNSAMPLE_FACTOR.toFloat())
            .roundToInt()
            .coerceIn(1, 48)

        val processedBitmap = runCatching {
            val gpuResult = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurAndBoostOnGpuApi31(
                    source = mutableCopy,
                    radiusPx = scaledRadius.toFloat(),
                    saturation = clampedVibrancy / 100f
                )
            } else {
                null
            }
            if (gpuResult != null) {
                mutableCopy.recycle()
                gpuResult
            } else {
                stackBlurInPlace(mutableCopy, scaledRadius)
                if (clampedVibrancy != 100) {
                    val boosted = applySaturationBoost(mutableCopy, clampedVibrancy / 100f)
                    mutableCopy.recycle()
                    boosted
                } else {
                    mutableCopy
                }
            }
        }.onFailure { err ->
            if (!mutableCopy.isRecycled) mutableCopy.recycle()
            LauncherLogger.w(TAG, "Failed to blur wallpaper bitmap", err)
        }.getOrNull() ?: return@withContext null to WallpaperBlurStatus.UNAVAILABLE

        val backdrop = WallpaperBlurBackdrop(
            imageBitmap = processedBitmap.asImageBitmap(),
            screenWidthPx = screenW,
            screenHeightPx = screenH,
            grainEnabled = grainEnabled
        )
        if (cacheGeneration.get() == genAtStart) {
            cachedBackdrop = CachedBlurredBackdrop(
                key = backdropCacheKey,
                backdrop = backdrop
            )
        }
        LauncherLogger.d(
            TAG,
            "Wallpaper blur ready: radius=${blurRadiusDp}dp vibrancy=${clampedVibrancy}% grain=$grainEnabled screen=${screenW}x${screenH} ver=$wallpaperVersionKey wpId=$systemWallpaperId"
        )
        backdrop to WallpaperBlurStatus.ACTIVE
        }
    }

    private fun blurAndBoostOnGpuApi31(
        source: Bitmap,
        radiusPx: Float,
        saturation: Float
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return null
        val usage = HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT
        val imageReader = runCatching {
            ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 1, usage)
        }.getOrNull() ?: return null
        val renderer = HardwareRenderer()
        val renderNode = RenderNode("WallpaperBlurNode")
        return try {
            val blurEffect = AndroidRenderEffect.createBlurEffect(
                radiusPx.coerceAtLeast(1f),
                radiusPx.coerceAtLeast(1f),
                Shader.TileMode.CLAMP
            )
            val combinedEffect = if (abs(saturation - 1f) > 0.01f) {
                val matrix = ColorMatrix().apply { setSaturation(saturation) }
                AndroidRenderEffect.createColorFilterEffect(
                    ColorMatrixColorFilter(matrix),
                    blurEffect
                )
            } else {
                blurEffect
            }
            renderNode.setPosition(0, 0, w, h)
            renderNode.setRenderEffect(combinedEffect)
            val recordingCanvas = renderNode.beginRecording(w, h)
            recordingCanvas.drawBitmap(source, 0f, 0f, null)
            renderNode.endRecording()

            renderer.setContentRoot(renderNode)
            renderer.setSurface(imageReader.surface)
            renderer.createRenderRequest()
                .setWaitForPresent(true)
                .syncAndDraw()

            val image = imageReader.acquireLatestImage() ?: return null
            try {
                val hwBuffer = image.hardwareBuffer ?: return null
                try {
                    val wrapped = Bitmap.wrapHardwareBuffer(hwBuffer, null) ?: return null
                    try {
                        wrapped.copy(Bitmap.Config.ARGB_8888, false)
                    } finally {
                        if (!wrapped.isRecycled) wrapped.recycle()
                    }
                } finally {
                    hwBuffer.close()
                }
            } finally {
                image.close()
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            LauncherLogger.d(TAG, "GPU wallpaper blur unavailable; falling back to StackBlur (${t::class.simpleName})")
            null
        } finally {
            renderNode.discardDisplayList()
            renderer.destroy()
            imageReader.close()
        }
    }

    private fun applySaturationBoost(source: Bitmap, saturation: Float): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val matrix = ColorMatrix().apply { setSaturation(saturation) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    private fun renderCenterCroppedWallpaper(
        drawable: android.graphics.drawable.Drawable,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            val rawBmp = drawable.bitmap
            val safeBmp = if (rawBmp.config == Bitmap.Config.HARDWARE) {
                rawBmp.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            } else {
                rawBmp
            }
            val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            try {
                val srcW = safeBmp.width.coerceAtLeast(1)
                val srcH = safeBmp.height.coerceAtLeast(1)
                val scale = max(targetW.toFloat() / srcW.toFloat(), targetH.toFloat() / srcH.toFloat())
                val drawnW = srcW * scale
                val drawnH = srcH * scale
                val left = (targetW - drawnW) * 0.5f
                val top = (targetH - drawnH) * 0.5f
                canvas.drawBitmap(
                    safeBmp,
                    Rect(0, 0, srcW, srcH),
                    RectF(left, top, left + drawnW, top + drawnH),
                    paint
                )
            } catch (t: Throwable) {
                out.recycle()
                throw t
            } finally {
                if (safeBmp !== rawBmp) {
                    safeBmp.recycle()
                }
            }
            return out
        }

        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val intrW = drawable.intrinsicWidth.takeIf { it > 0 } ?: targetW
        val intrH = drawable.intrinsicHeight.takeIf { it > 0 } ?: targetH
        val scale = max(targetW.toFloat() / intrW.toFloat(), targetH.toFloat() / intrH.toFloat())
        val drawnW = (intrW * scale).roundToInt().coerceAtLeast(targetW)
        val drawnH = (intrH * scale).roundToInt().coerceAtLeast(targetH)
        val left = (targetW - drawnW) / 2
        val top = (targetH - drawnH) / 2
        val prevBounds = Rect(drawable.bounds)
        try {
            drawable.setBounds(left, top, left + drawnW, top + drawnH)
            drawable.draw(canvas)
        } catch (t: Throwable) {
            out.recycle()
            throw t
        } finally {
            drawable.bounds = prevBounds
        }
        return out
    }

    /**
     * Fast O(W*H) separable integer StackBlur (radius-independent) for smooth frosted glass
     * without RenderScript or hardware-bitmap constraints.
     */
    private fun stackBlurInPlace(bitmap: Bitmap, radius: Int) {
        if (radius < 1) return
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 1 || h <= 1) return

        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = radius + radius + 1

        val r = IntArray(wh)
        val g = IntArray(wh)
        val b = IntArray(wh)
        var rsum: Int
        var gsum: Int
        var bsum: Int
        var x: Int
        var y: Int
        var i: Int
        var p: Int
        var yp: Int
        var yi: Int
        var yw = 0
        val vmin = IntArray(max(w, h))

        var divsum = (div + 1) shr 1
        divsum *= divsum

        val stack = Array(div) { IntArray(3) }
        var stackpointer: Int
        var stackstart: Int
        var sir: IntArray
        var rbs: Int
        val r1 = radius + 1
        var routsum: Int
        var goutsum: Int
        var boutsum: Int
        var rinsum: Int
        var ginsum: Int
        var binsum: Int

        yi = 0
        y = 0
        while (y < h) {
            rinsum = 0; ginsum = 0; binsum = 0
            routsum = 0; goutsum = 0; boutsum = 0
            rsum = 0; gsum = 0; bsum = 0
            i = -radius
            while (i <= radius) {
                p = pix[yi + i.coerceIn(0, wm)]
                sir = stack[i + radius]
                sir[0] = (p and 0x00FF0000) shr 16
                sir[1] = (p and 0x0000FF00) shr 8
                sir[2] = p and 0x000000FF
                rbs = r1 - abs(i)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
                i++
            }
            stackpointer = radius
            x = 0
            while (x < w) {
                r[yi] = rsum / divsum
                g[yi] = gsum / divsum
                b[yi] = bsum / divsum

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                stackstart = stackpointer - radius + div
                sir = stack[stackstart % div]
                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (y == 0) {
                    vmin[x] = (x + radius + 1).coerceAtMost(wm)
                }
                p = pix[yw + vmin[x]]
                sir[0] = (p and 0x00FF0000) shr 16
                sir[1] = (p and 0x0000FF00) shr 8
                sir[2] = p and 0x000000FF

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]

                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]

                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]

                yi++
                x++
            }
            yw += w
            y++
        }

        x = 0
        while (x < w) {
            rinsum = 0; ginsum = 0; binsum = 0
            routsum = 0; goutsum = 0; boutsum = 0
            rsum = 0; gsum = 0; bsum = 0
            yp = -radius * w
            i = -radius
            while (i <= radius) {
                yi = max(0, yp) + x
                sir = stack[i + radius]
                sir[0] = r[yi]
                sir[1] = g[yi]
                sir[2] = b[yi]
                rbs = r1 - abs(i)
                rsum += r[yi] * rbs
                gsum += g[yi] * rbs
                bsum += b[yi] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
                if (i < hm) {
                    yp += w
                }
                i++
            }
            yi = x
            stackpointer = radius
            y = 0
            while (y < h) {
                pix[yi] = (0xFF000000.toInt()) or ((rsum / divsum) shl 16) or ((gsum / divsum) shl 8) or (bsum / divsum)

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                stackstart = stackpointer - radius + div
                sir = stack[stackstart % div]
                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (x == 0) {
                    vmin[y] = (y + r1).coerceAtMost(hm) * w
                }
                p = x + vmin[y]
                sir[0] = r[p]
                sir[1] = g[p]
                sir[2] = b[p]

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer]

                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]

                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]

                yi += w
                y++
            }
            x++
        }

        bitmap.setPixels(pix, 0, w, 0, 0, w, h)
    }
}

/**
 * Draws the exact screen-aligned vibrant blurred system wallpaper slice + optional subtle frost
 * grain clipped to [shape]. Supports smooth draw-phase cross-fade transitions when the wallpaper
 * or blur settings change, and aligns accurately inside both the main window and floating Popup/Dialog windows.
 */
@Composable
fun Modifier.wallpaperBlurBackdrop(
    shape: Shape,
    enabled: Boolean = true,
    ignoreParentBlur: Boolean = false
): Modifier {
    if (!enabled) return this
    if (!ignoreParentBlur && LocalParentHasWallpaperBlur.current) return this
    val renderState = LocalWallpaperBlurRenderState.current
    if (!renderState.isEnabled) return this
    val scrollCtx = LocalWallpaperBlurScrollContext.current
    val grainRequested = renderState.grainEnabled
    val grainBrush = remember(grainRequested) {
        if (grainRequested) WallpaperBlurRepository.getFrostGrainBrush() else null
    }
    val isDark = LocalLauncherPalette.current.isDark

    val trackingModifier: Modifier
    val resolveTopLeft: () -> Offset
    val isActivelyScrolling: () -> Boolean

    if (scrollCtx != null) {
        // Fast scroll-aware path: zero onGloballyPositioned subtree walks and zero per-frame JNI calls.
        val coordsHolder = remember { BlurCoordsHolder() }
        trackingModifier = Modifier.onPlaced { coords -> coordsHolder.coords = coords }
        resolveTopLeft = {
            // Read scroll & pager offsets so Compose invalidates only drawBehind during scroll/swipe.
            val scrollY = scrollCtx.scrollOffsetYPx()
            val pagerX = scrollCtx.pagerOffsetPx()
            val c = coordsHolder.coords
            if ((scrollY.isNaN() && pagerX.isNaN()) || c == null || !c.isAttached) {
                Offset.Unspecified
            } else {
                val winOrigin = scrollCtx.windowOrigin()
                val posInWindow = c.positionInWindow()
                Offset(winOrigin.x + posInWindow.x, winOrigin.y + posInWindow.y)
            }
        }
        isActivelyScrolling = scrollCtx.isScrolling
    } else {
        val view = LocalView.current
        val screenPosState = remember { mutableStateOf(Offset.Unspecified) }
        val windowLoc = remember { IntArray(2) }
        trackingModifier = Modifier.onGloballyPositioned { coords ->
            if (!coords.isAttached) return@onGloballyPositioned
            view.getLocationOnScreen(windowLoc)
            val posInWindow = coords.positionInWindow()
            val screenPos = Offset(
                x = windowLoc[0].toFloat() + posInWindow.x,
                y = windowLoc[1].toFloat() + posInWindow.y
            )
            if (screenPosState.value != screenPos) {
                screenPosState.value = screenPos
            }
        }
        resolveTopLeft = { screenPosState.value }
        isActivelyScrolling = { false }
    }

    return this
        .then(trackingModifier)
        .clip(shape)
        .drawBehind {
            if (!enabled) return@drawBehind
            val prev = renderState.previous
            val curr = renderState.current
            if (curr == null && prev == null) return@drawBehind
            val topLeft = resolveTopLeft()
            if (topLeft == Offset.Unspecified) return@drawBehind
            val progress = renderState.progressProvider().coerceIn(0f, 1f)

            fun drawCroppedBackdrop(backdrop: WallpaperBlurBackdrop, layerAlpha: Float) {
                val bmp = backdrop.imageBitmap
                val bmpW = bmp.width
                val bmpH = bmp.height
                val screenW = backdrop.screenWidthPx.coerceAtLeast(1)
                val screenH = backdrop.screenHeightPx.coerceAtLeast(1)
                if (bmpW <= 0 || bmpH <= 0 || size.width <= 0f || size.height <= 0f) return

                val scaleX = bmpW.toFloat() / screenW.toFloat()
                val scaleY = bmpH.toFloat() / screenH.toFloat()
                val srcLeft = floor(topLeft.x * scaleX).toInt().coerceIn(0, bmpW)
                val srcTop = floor(topLeft.y * scaleY).toInt().coerceIn(0, bmpH)
                val srcRight = ceil((topLeft.x + size.width) * scaleX).toInt().coerceIn(0, bmpW)
                val srcBottom = ceil((topLeft.y + size.height) * scaleY).toInt().coerceIn(0, bmpH)
                val srcW = srcRight - srcLeft
                val srcH = srcBottom - srcTop
                if (srcW <= 0 || srcH <= 0) return

                val dstLeft = (srcLeft / scaleX - topLeft.x).roundToInt()
                val dstTop = (srcTop / scaleY - topLeft.y).roundToInt()
                val dstRight = (srcRight / scaleX - topLeft.x).roundToInt()
                val dstBottom = (srcBottom / scaleY - topLeft.y).roundToInt()
                val dstW = (dstRight - dstLeft).coerceAtLeast(1)
                val dstH = (dstBottom - dstTop).coerceAtLeast(1)

                drawImage(
                    image = bmp,
                    srcOffset = IntOffset(srcLeft, srcTop),
                    srcSize = IntSize(srcW, srcH),
                    dstOffset = IntOffset(dstLeft, dstTop),
                    dstSize = IntSize(dstW, dstH),
                    alpha = layerAlpha,
                    filterQuality = FilterQuality.Low
                )
            }

            if (prev != null && progress < 0.999f) {
                drawCroppedBackdrop(prev, 1f)
            }
            if (curr != null) {
                val currAlpha = if (prev != null) progress else 1f
                if (currAlpha > 0.001f) {
                    drawCroppedBackdrop(curr, currAlpha)
                }
            }

            val showGrain = curr?.grainEnabled ?: prev?.grainEnabled ?: false
            if (showGrain && grainBrush != null && !isActivelyScrolling()) {
                drawRect(
                    brush = grainBrush,
                    alpha = if (isDark) 0.045f else 0.032f
                )
            }
        }
}
