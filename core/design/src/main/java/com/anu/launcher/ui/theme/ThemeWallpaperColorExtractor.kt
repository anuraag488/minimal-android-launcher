package com.anu.launcher.ui.theme
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.anu.launcher.model.ThemeAppearanceConfig
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Volatile
internal var cachedWallpaperColors: WallpaperColors? = null

internal suspend fun readWallpaperColorsAsync(context: Context): WallpaperColors? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
    return withContext(Dispatchers.IO) {
        runCatching {
            WallpaperManager.getInstance(context.applicationContext).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        }.getOrNull()
    }?.also { cachedWallpaperColors = it }
}

internal fun extractWallpaperSwatchList(wallpaperColors: WallpaperColors?): List<Color> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || wallpaperColors == null) {
        return emptyList()
    }
    return buildList {
        add(Color(wallpaperColors.primaryColor.toArgb()))
        wallpaperColors.secondaryColor?.let { c ->
            val col = Color(c.toArgb())
            if (col !in this) add(col)
        }
        wallpaperColors.tertiaryColor?.let { c ->
            val col = Color(c.toArgb())
            if (col !in this) add(col)
        }
    }
}

internal fun doesWallpaperSupportDarkText(wallpaperColors: WallpaperColors?): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || wallpaperColors == null) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val hints = wallpaperColors.colorHints
        if ((hints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0) return true
        if ((hints and WallpaperColors.HINT_SUPPORTS_DARK_THEME) != 0) return false
    }
    val primary = Color(wallpaperColors.primaryColor.toArgb())
    return ColorMath.wcagLuminance(primary) > 0.56f
}

private fun areColorsPerceptuallyClose(a: Color, b: Color): Boolean {
    val aLch = ColorMath.toOklch(a)
    val bLch = ColorMath.toOklch(b)
    val rawDiff = abs(aLch.h - bLch.h)
    val hueDiff = minOf(rawDiff, 360f - rawDiff)
    val lowChroma = aLch.c < 0.03f && bLch.c < 0.03f
    return abs(aLch.l - bLch.l) < 0.08f &&
        abs(aLch.c - bLch.c) < 0.045f &&
        (lowChroma || hueDiff < 16f)
}

internal fun mergeWallpaperSwatches(
    systemSwatches: List<Color>,
    quantizedSwatches: List<Color>,
    maxCount: Int = ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT
): List<Color> {
    val merged = ArrayList<Color>(maxCount)
    fun addIfDistinct(candidate: Color) {
        if (merged.size >= maxCount) return
        if (merged.none { areColorsPerceptuallyClose(it, candidate) }) {
            merged.add(candidate)
        }
    }
    quantizedSwatches.forEach { addIfDistinct(it) }
    systemSwatches.forEach { addIfDistinct(it) }
    return merged
}

private data class QuantizedSwatchCache(
    val key: String?,
    val swatches: List<Color>
)

private val quantizedSwatchGeneration = java.util.concurrent.atomic.AtomicInteger(0)

@Volatile
private var cachedQuantizedWallpaper: QuantizedSwatchCache = QuantizedSwatchCache(null, emptyList())

internal fun invalidateQuantizedWallpaperSwatchCache() {
    quantizedSwatchGeneration.incrementAndGet()
    cachedQuantizedWallpaper = QuantizedSwatchCache(null, emptyList())
}

@SuppressLint("MissingPermission")
internal suspend fun extractQuantizedWallpaperSwatches(
    context: Context,
    wallpaperVersionKey: Int = 0
): List<Color> =
    withContext(Dispatchers.IO) {
        if (!WallpaperBlurRepository.hasWallpaperReadAccess(context)) {
            invalidateQuantizedWallpaperSwatchCache()
            return@withContext emptyList()
        }
        val genAtStart = quantizedSwatchGeneration.get()
        runCatching {
            val wm = WallpaperManager.getInstance(context.applicationContext)
            if (wm.wallpaperInfo != null) {
                invalidateQuantizedWallpaperSwatchCache()
                return@runCatching emptyList()
            }
            val systemWallpaperId = runCatching {
                wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
            }.getOrDefault(-1)
            val cacheKey = if (systemWallpaperId >= 0) {
                "id:$systemWallpaperId"
            } else {
                "ver:$wallpaperVersionKey"
            }
            val currentCache = cachedQuantizedWallpaper
            if (currentCache.key == cacheKey) {
                return@runCatching currentCache.swatches
            }
            val drawable = wm.drawable ?: return@runCatching emptyList()
            val sampleSize = 64
            val bmp = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bmp)
                if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                    val rawBmp = drawable.bitmap
                    val safeBmp = if (rawBmp.config == Bitmap.Config.HARDWARE) {
                        rawBmp.copy(Bitmap.Config.ARGB_8888, false)
                    } else {
                        rawBmp
                    } ?: return@runCatching emptyList()
                    try {
                        canvas.drawBitmap(safeBmp, null, Rect(0, 0, sampleSize, sampleSize), null)
                    } finally {
                        if (safeBmp !== rawBmp) safeBmp.recycle()
                    }
                } else {
                    val prevBounds = Rect(drawable.bounds)
                    try {
                        drawable.setBounds(0, 0, sampleSize, sampleSize)
                        drawable.draw(canvas)
                    } finally {
                        drawable.bounds = prevBounds
                    }
                }
                val pixels = IntArray(sampleSize * sampleSize)
                bmp.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
                val quantized = QuantizerCelebi.quantize(pixels, 32)
                val hasChromaticPixels = quantized.keys.any { argb ->
                    ColorMath.toOklch(Color(argb or (0xFF shl 24))).c >= 0.025f
                }
                val result = if (quantized.isEmpty() || !hasChromaticPixels) {
                    emptyList()
                } else {
                    Score.score(
                        colorsToPopulation = quantized,
                        desired = ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT
                    ).map { argb -> Color(argb or (0xFF shl 24)) }
                }
                if (quantizedSwatchGeneration.get() == genAtStart) {
                    cachedQuantizedWallpaper = QuantizedSwatchCache(cacheKey, result)
                }
                result
            } finally {
                bmp.recycle()
            }
        }.getOrDefault(emptyList())
    }

