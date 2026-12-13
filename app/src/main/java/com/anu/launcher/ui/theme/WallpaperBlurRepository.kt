package com.anu.launcher.ui.theme

import android.Manifest
import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import com.anu.launcher.data.LauncherLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
data class WallpaperBlurBackdrop(
    val imageBitmap: ImageBitmap,
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val blurRadiusDp: Int
)

enum class WallpaperBlurStatus {
    DISABLED,
    ACTIVE,
    PERMISSION_REQUIRED,
    LIVE_WALLPAPER,
    UNAVAILABLE
}

val LocalWallpaperBlurBackdrop = staticCompositionLocalOf<WallpaperBlurBackdrop?> { null }
val LocalWallpaperBlurStatus = staticCompositionLocalOf { WallpaperBlurStatus.DISABLED }
val LocalParentHasWallpaperBlur = compositionLocalOf { false }

object WallpaperBlurRepository {

    private const val TAG = "WallpaperBlurRepo"
    private const val DOWNSAMPLE_FACTOR = 4

    private data class CachedWallpaperCrop(
        val key: String,
        val screenWidthPx: Int,
        val screenHeightPx: Int,
        val bitmap: Bitmap
    )

    @Volatile
    private var cachedCrop: CachedWallpaperCrop? = null

    fun invalidateCache() {
        cachedCrop = null
    }

    fun hasWallpaperReadAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun resolveDisplaySizePx(context: Context): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = runCatching {
                context.getSystemService(WindowManager::class.java)?.currentWindowMetrics?.bounds
            }.getOrNull()
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() to bounds.height()
            }
        }
        val dm = context.resources.displayMetrics
        return dm.widthPixels.coerceAtLeast(1) to dm.heightPixels.coerceAtLeast(1)
    }

    @SuppressLint("MissingPermission")
    suspend fun loadBlurredWallpaper(
        context: Context,
        enabled: Boolean,
        blurRadiusDp: Int,
        wallpaperVersionKey: Int
    ): Pair<WallpaperBlurBackdrop?, WallpaperBlurStatus> = withContext(Dispatchers.IO) {
        if (!enabled || blurRadiusDp <= 0) {
            return@withContext null to WallpaperBlurStatus.DISABLED
        }
        val appCtx = context.applicationContext
        val wm = runCatching { WallpaperManager.getInstance(appCtx) }.getOrNull()
            ?: return@withContext null to WallpaperBlurStatus.UNAVAILABLE

        val isLiveWallpaper = runCatching { wm.wallpaperInfo != null }.getOrDefault(false)
        if (isLiveWallpaper) {
            return@withContext null to WallpaperBlurStatus.LIVE_WALLPAPER
        }

        if (!hasWallpaperReadAccess(appCtx)) {
            return@withContext null to WallpaperBlurStatus.PERMISSION_REQUIRED
        }

        val (screenW, screenH) = resolveDisplaySizePx(context)
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val cacheKey = "$wallpaperVersionKey|$screenW|$screenH"

        val baseCrop = cachedCrop?.takeIf { it.key == cacheKey }?.bitmap ?: run {
            val drawable = try {
                wm.drawable
            } catch (_: SecurityException) {
                return@withContext null to WallpaperBlurStatus.PERMISSION_REQUIRED
            } catch (t: Throwable) {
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

            cachedCrop = CachedWallpaperCrop(
                key = cacheKey,
                screenWidthPx = screenW,
                screenHeightPx = screenH,
                bitmap = cropped
            )
            cropped
        }

        val scaledRadius = ((blurRadiusDp * density) / DOWNSAMPLE_FACTOR.toFloat())
            .roundToInt()
            .coerceIn(1, 48)

        val blurredBitmap = runCatching {
            val mutableCopy = baseCrop.copy(Bitmap.Config.ARGB_8888, true)
                ?: return@runCatching null
            stackBlurInPlace(mutableCopy, scaledRadius)
            mutableCopy
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to blur wallpaper bitmap", err)
        }.getOrNull() ?: return@withContext null to WallpaperBlurStatus.UNAVAILABLE

        WallpaperBlurBackdrop(
            imageBitmap = blurredBitmap.asImageBitmap(),
            screenWidthPx = screenW,
            screenHeightPx = screenH,
            blurRadiusDp = blurRadiusDp
        ) to WallpaperBlurStatus.ACTIVE
    }

    private fun renderCenterCroppedWallpaper(
        drawable: android.graphics.drawable.Drawable,
        targetW: Int,
        targetH: Int
    ): Bitmap {
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val rawBmp = drawable.bitmap
            val safeBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && rawBmp.config == Bitmap.Config.HARDWARE) {
                rawBmp.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                rawBmp
            }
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
            } finally {
                if (safeBmp !== rawBmp) {
                    safeBmp.recycle()
                }
            }
            return out
        }

        val intrW = drawable.intrinsicWidth.takeIf { it > 0 } ?: targetW
        val intrH = drawable.intrinsicHeight.takeIf { it > 0 } ?: targetH
        val scale = max(targetW.toFloat() / intrW.toFloat(), targetH.toFloat() / intrH.toFloat())
        val drawnW = (intrW * scale).roundToInt().coerceAtLeast(targetW)
        val drawnH = (intrH * scale).roundToInt().coerceAtLeast(targetH)
        val left = (targetW - drawnW) / 2
        val top = (targetH - drawnH) / 2
        val prevBounds = Rect(drawable.bounds)
        drawable.setBounds(left, top, left + drawnW, top + drawnH)
        drawable.draw(canvas)
        drawable.bounds = prevBounds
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
        val dv = IntArray(256 * divsum)
        for (idx in dv.indices) {
            dv[idx] = idx / divsum
        }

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
                r[yi] = dv[rsum]
                g[yi] = dv[gsum]
                b[yi] = dv[bsum]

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
                pix[yi] = (0xFF000000.toInt()) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]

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
 * Draws the exact screen-aligned blurred system wallpaper slice clipped to [shape] behind
 * built-in launcher widget surfaces. Tracks scroll, page swipes, drag, and resize in draw-phase
 * without triggering recomposition.
 */
@Composable
fun Modifier.wallpaperBlurBackdrop(
    shape: Shape,
    enabled: Boolean = true,
    ignoreParentBlur: Boolean = false
): Modifier {
    if (!enabled) return this
    if (!ignoreParentBlur && LocalParentHasWallpaperBlur.current) return this
    val backdrop = LocalWallpaperBlurBackdrop.current ?: return this
    val rootPosState = remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { coords ->
            val pos = coords.positionInRoot()
            if (rootPosState.value != pos) {
                rootPosState.value = pos
            }
        }
        .clip(shape)
        .drawBehind {
            val topLeft = rootPosState.value
            translate(left = -topLeft.x, top = -topLeft.y) {
                drawImage(
                    image = backdrop.imageBitmap,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(backdrop.screenWidthPx, backdrop.screenHeightPx),
                    filterQuality = FilterQuality.Low
                )
            }
        }
}
