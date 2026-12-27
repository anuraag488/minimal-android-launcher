package com.anu.launcher.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.util.LruCache
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.HomeTextColorMode
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeRoleSeedAdjustment
import com.anu.launcher.model.ThemeToneSlot
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.materialkolor.Contrast
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.dynamicColorScheme
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.materialkolor.ktx.from
import com.materialkolor.ktx.harmonize
import com.materialkolor.ktx.toneColor
import com.materialkolor.palettes.TonalPalette
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

internal data class TonalSeeds(
    val primary: Color,
    val secondaryOverride: Color? = null,
    val tertiaryOverride: Color? = null,
    val neutralTint: Color = primary,
    val isMonochrome: Boolean = false
)

internal val DefaultDarkSeeds = TonalSeeds(
    primary = Color(0xFF5B9BFF),
    neutralTint = Color(0xFF6B84A8)
)

private val DefaultLightSeeds = TonalSeeds(
    primary = Color(0xFF2563EB),
    neutralTint = Color(0xFF5D708A)
)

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

private fun ThemeSchemeStyleOption.toPaletteStyle(tertiarySeed: Color?): PaletteStyle = when (this) {
    ThemeSchemeStyleOption.TONAL_SPOT -> PaletteStyle.TonalSpot
    ThemeSchemeStyleOption.EXPRESSIVE -> PaletteStyle.Expressive
    ThemeSchemeStyleOption.VIBRANT -> PaletteStyle.Vibrant
    ThemeSchemeStyleOption.FIDELITY -> PaletteStyle.Fidelity
    ThemeSchemeStyleOption.CONTENT -> PaletteStyle.Content
    ThemeSchemeStyleOption.NEUTRAL -> PaletteStyle.Neutral
    ThemeSchemeStyleOption.RAINBOW -> PaletteStyle.Rainbow
    ThemeSchemeStyleOption.FRUIT_SALAD -> PaletteStyle.FruitSalad
    ThemeSchemeStyleOption.CMF -> PaletteStyle.Cmf(tertiarySeedColor = tertiarySeed)
}

private fun resolveWallpaperSeeds(
    swatches: List<Color>,
    selectedIndex: Int,
    isDark: Boolean
): TonalSeeds {
    if (swatches.isEmpty()) return if (isDark) DefaultDarkSeeds else DefaultLightSeeds
    val safeIdx = selectedIndex.coerceIn(0, swatches.lastIndex)
    val rawPrimary = swatches[safeIdx]
    val pLch = ColorMath.toOklch(rawPrimary)
    val isNeutralWallpaper = pLch.c < 0.025f

    val others = swatches.filterIndexed { idx, col ->
        idx != safeIdx && ColorMath.toOklch(col).c >= 0.025f
    }
    val rawSecondary = others.getOrNull(0)
    val rawTertiary = others.getOrNull(1)

    return TonalSeeds(
        primary = rawPrimary,
        secondaryOverride = if (isNeutralWallpaper) null else rawSecondary,
        tertiaryOverride = if (isNeutralWallpaper) null else rawTertiary,
        neutralTint = rawPrimary,
        isMonochrome = isNeutralWallpaper
    )
}

internal fun resolveSeedsForConfig(
    accent: ThemeAccentOption,
    customAccentColorArgb: Int,
    wallpaperSwatchIndex: Int,
    isTransparentMode: Boolean,
    isDark: Boolean,
    wallpaperSwatches: List<Color>
): TonalSeeds {
    val wallpaperSeeds = resolveWallpaperSeeds(wallpaperSwatches, wallpaperSwatchIndex, isDark)
    val defaultSeeds = if (isDark) DefaultDarkSeeds else DefaultLightSeeds

    return when (accent) {
        ThemeAccentOption.MATERIAL_YOU, ThemeAccentOption.WALLPAPER -> wallpaperSeeds
        ThemeAccentOption.CUSTOM -> {
            val customSeed = Color(customAccentColorArgb or (0xFF shl 24))
            val isNeutralCustom = ColorMath.toOklch(customSeed).c < 0.02f
            val neutralSeed = if (isTransparentMode && wallpaperSwatches.isNotEmpty()) {
                wallpaperSeeds.neutralTint
            } else {
                customSeed
            }
            TonalSeeds(
                primary = customSeed,
                neutralTint = neutralSeed,
                isMonochrome = isNeutralCustom
            )
        }
        ThemeAccentOption.MONO -> TonalSeeds(
            primary = if (isDark) Color(0xFFE6EAF2) else Color(0xFF1A202C),
            neutralTint = Color(0xFF808896),
            isMonochrome = true
        )
        else -> {
            val rawArgb = if (isDark) accent.darkPrimaryArgb else accent.lightPrimaryArgb
            val primarySeed = rawArgb?.let { Color(it) } ?: defaultSeeds.primary
            val neutralSeed = if (isTransparentMode && wallpaperSwatches.isNotEmpty()) {
                wallpaperSeeds.neutralTint
            } else {
                primarySeed
            }
            TonalSeeds(
                primary = primarySeed,
                neutralTint = neutralSeed,
                isMonochrome = false
            )
        }
    }
}

private fun applySurfaceTintIntensity(
    scheme: ColorScheme,
    neutralTint: Color,
    isDark: Boolean,
    isAmoled: Boolean,
    isMonochrome: Boolean,
    surfaceTint: ThemeSurfaceTintOption
): ColorScheme {
    if (isMonochrome || surfaceTint == ThemeSurfaceTintOption.SUBTLE) {
        return scheme
    }
    val neutralChroma = if (isAmoled && isDark) {
        when (surfaceTint) {
            ThemeSurfaceTintOption.NEUTRAL -> 0.002f
            ThemeSurfaceTintOption.SUBTLE -> 0.006f
            ThemeSurfaceTintOption.TINTED -> 0.022f
            ThemeSurfaceTintOption.RICH -> 0.038f
        }
    } else {
        when (surfaceTint) {
            ThemeSurfaceTintOption.NEUTRAL -> 0.003f
            ThemeSurfaceTintOption.SUBTLE -> 0.018f
            ThemeSurfaceTintOption.TINTED -> 0.038f
            ThemeSurfaceTintOption.RICH -> 0.062f
        }
    }
    val neutralRamp = TonalRamp(hue = ColorMath.toOklch(neutralTint).h, baseChroma = neutralChroma)
    return if (isDark) {
        val amoledTintMix = when (surfaceTint) {
            ThemeSurfaceTintOption.NEUTRAL -> 0f
            ThemeSurfaceTintOption.SUBTLE -> 0f
            ThemeSurfaceTintOption.TINTED -> 0.42f
            ThemeSurfaceTintOption.RICH -> 0.78f
        }
        fun amoledElevated(baseHex: Color, toneVal: Int): Color =
            if (amoledTintMix > 0f) ColorMath.mixOklab(baseHex, neutralRamp.tone(toneVal), amoledTintMix) else baseHex
        scheme.copy(
            background = if (isAmoled) Color.Black else neutralRamp.tone(11),
            surface = if (isAmoled) Color.Black else neutralRamp.tone(14),
            surfaceDim = if (isAmoled) Color.Black else neutralRamp.tone(10),
            surfaceBright = if (isAmoled) neutralRamp.tone(24) else neutralRamp.tone(28),
            surfaceContainerLowest = if (isAmoled) Color.Black else neutralRamp.tone(9),
            surfaceContainerLow = if (isAmoled) amoledElevated(Color(0xFF0A0C10), 10) else neutralRamp.tone(17),
            surfaceContainer = if (isAmoled) amoledElevated(Color(0xFF101319), 14) else neutralRamp.tone(20),
            surfaceContainerHigh = if (isAmoled) amoledElevated(Color(0xFF171B24), 19) else neutralRamp.tone(24),
            surfaceContainerHighest = if (isAmoled) amoledElevated(Color(0xFF1F2430), 24) else neutralRamp.tone(29),
            surfaceVariant = if (isAmoled) amoledElevated(Color(0xFF171B24), 19) else neutralRamp.tone(24)
        )
    } else {
        scheme.copy(
            background = neutralRamp.tone(95),
            surface = neutralRamp.tone(96),
            surfaceDim = neutralRamp.tone(89),
            surfaceBright = neutralRamp.tone(98),
            surfaceContainerLowest = neutralRamp.tone(98),
            surfaceContainerLow = neutralRamp.tone(94),
            surfaceContainer = neutralRamp.tone(92),
            surfaceContainerHigh = neutralRamp.tone(89),
            surfaceContainerHighest = neutralRamp.tone(85),
            surfaceVariant = neutralRamp.tone(89)
        )
    }
}

/**
 * Generates a complete Material 3 [ColorScheme] via MaterialKolor's HCT [PaletteStyle] engine
 * (or [PaletteStyle.Monochrome] for neutral palettes), optionally pinned by Material 3 key colors
 * ([ThemeColorOverrides]) so every surface, container, outline, and text tone is computed cleanly.
 */
internal fun buildTonalColorScheme(
    seeds: TonalSeeds,
    isDark: Boolean,
    isAmoled: Boolean,
    contrast: ThemeContrastOption,
    surfaceTint: ThemeSurfaceTintOption = ThemeSurfaceTintOption.SUBTLE,
    schemeStyle: ThemeSchemeStyleOption = ThemeSchemeStyleOption.TONAL_SPOT
): ColorScheme {
    val contrastValue = when (contrast) {
        ThemeContrastOption.STANDARD -> Contrast.Default.value
        ThemeContrastOption.MEDIUM -> Contrast.Medium.value
        ThemeContrastOption.HIGH -> Contrast.High.value
    }
    val style = if (seeds.isMonochrome) {
        PaletteStyle.Monochrome
    } else {
        schemeStyle.toPaletteStyle(tertiarySeed = seeds.tertiaryOverride)
    }
    val useSecondaryOverride = !seeds.isMonochrome && schemeStyle == ThemeSchemeStyleOption.TONAL_SPOT
    val useTertiaryOverride = !seeds.isMonochrome &&
        (schemeStyle == ThemeSchemeStyleOption.TONAL_SPOT || schemeStyle == ThemeSchemeStyleOption.CMF)
    val base = dynamicColorScheme(
        seedColor = seeds.primary,
        isDark = isDark,
        isAmoled = isAmoled,
        secondary = if (useSecondaryOverride) seeds.secondaryOverride else null,
        tertiary = if (useTertiaryOverride) seeds.tertiaryOverride else null,
        style = style,
        contrastLevel = contrastValue
    )
    return applySurfaceTintIntensity(
        scheme = base,
        neutralTint = seeds.neutralTint,
        isDark = isDark,
        isAmoled = isAmoled,
        isMonochrome = seeds.isMonochrome,
        surfaceTint = surfaceTint
    )
}

internal fun tuneDynamicColorScheme(
    base: ColorScheme,
    isDark: Boolean,
    isAmoled: Boolean,
    contrast: ThemeContrastOption,
    surfaceTint: ThemeSurfaceTintOption
): ColorScheme {
    if (
        contrast == ThemeContrastOption.STANDARD &&
        !isAmoled &&
        surfaceTint == ThemeSurfaceTintOption.SUBTLE
    ) {
        return base
    }
    val dynamicSeeds = TonalSeeds(
        primary = base.primary,
        secondaryOverride = base.secondary,
        tertiaryOverride = base.tertiary,
        neutralTint = base.primary,
        isMonochrome = ColorMath.toOklch(base.primary).c < 0.02f
    )
    val tuned = buildTonalColorScheme(
        seeds = dynamicSeeds,
        isDark = isDark,
        isAmoled = isAmoled,
        contrast = contrast,
        surfaceTint = surfaceTint
    )
    val surfaceAdjusted = when {
        isAmoled && isDark -> base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceBright = tuned.surfaceBright,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = tuned.surfaceContainerLow,
            surfaceContainer = tuned.surfaceContainer,
            surfaceContainerHigh = tuned.surfaceContainerHigh,
            surfaceContainerHighest = tuned.surfaceContainerHighest,
            surfaceVariant = tuned.surfaceContainerHigh
        )
        surfaceTint != ThemeSurfaceTintOption.SUBTLE -> base.copy(
            background = tuned.background,
            surface = tuned.surface,
            surfaceDim = tuned.surfaceDim,
            surfaceBright = tuned.surfaceBright,
            surfaceContainerLowest = tuned.surfaceContainerLowest,
            surfaceContainerLow = tuned.surfaceContainerLow,
            surfaceContainer = tuned.surfaceContainer,
            surfaceContainerHigh = tuned.surfaceContainerHigh,
            surfaceContainerHighest = tuned.surfaceContainerHighest,
            surfaceVariant = tuned.surfaceVariant
        )
        else -> base
    }
    val minRatio = when (contrast) {
        ThemeContrastOption.STANDARD -> 4.5f
        ThemeContrastOption.MEDIUM -> 5.6f
        ThemeContrastOption.HIGH -> 7.0f
    }
    val onSurfTarget = if (contrast == ThemeContrastOption.HIGH) 13.0f else 10.5f

    fun tuneAccentGroup(
        accent: Color,
        container: Color,
        onContainer: Color,
        amoledMix: Float
    ): HarmonizedSemanticRoles {
        val adjAccent = ColorMath.ensureContrast(accent, surfaceAdjusted.surfaceContainer, minRatio, preferLighter = isDark)
        val adjCont = if (isAmoled && isDark) {
            ColorMath.mixOklab(Color(0xFF0E1117), adjAccent, amoledMix)
        } else {
            container
        }
        val adjOnCont = ColorMath.ensureContrast(onContainer, adjCont, minRatio, preferLighter = isDark)
        return HarmonizedSemanticRoles(
            main = adjAccent,
            onMain = ColorMath.bestOnColor(adjAccent),
            container = adjCont,
            onContainer = adjOnCont
        )
    }

    val primaryRoles = tuneAccentGroup(surfaceAdjusted.primary, surfaceAdjusted.primaryContainer, surfaceAdjusted.onPrimaryContainer, 0.28f)
    val secondaryRoles = tuneAccentGroup(surfaceAdjusted.secondary, surfaceAdjusted.secondaryContainer, surfaceAdjusted.onSecondaryContainer, 0.26f)
    val tertiaryRoles = tuneAccentGroup(surfaceAdjusted.tertiary, surfaceAdjusted.tertiaryContainer, surfaceAdjusted.onTertiaryContainer, 0.26f)
    val errorRoles = tuneAccentGroup(surfaceAdjusted.error, surfaceAdjusted.errorContainer, surfaceAdjusted.onErrorContainer, 0.28f)
    return surfaceAdjusted.copy(
        primary = primaryRoles.main,
        onPrimary = primaryRoles.onMain,
        primaryContainer = primaryRoles.container,
        onPrimaryContainer = primaryRoles.onContainer,
        secondary = secondaryRoles.main,
        onSecondary = secondaryRoles.onMain,
        secondaryContainer = secondaryRoles.container,
        onSecondaryContainer = secondaryRoles.onContainer,
        tertiary = tertiaryRoles.main,
        onTertiary = tertiaryRoles.onMain,
        tertiaryContainer = tertiaryRoles.container,
        onTertiaryContainer = tertiaryRoles.onContainer,
        error = errorRoles.main,
        onError = errorRoles.onMain,
        errorContainer = errorRoles.container,
        onErrorContainer = errorRoles.onContainer,
        onSurface = ColorMath.ensureContrast(surfaceAdjusted.onSurface, surfaceAdjusted.surface, onSurfTarget, preferLighter = isDark),
        onSurfaceVariant = ColorMath.ensureContrast(surfaceAdjusted.onSurfaceVariant, surfaceAdjusted.surfaceContainer, minRatio, preferLighter = isDark)
    )
}

private data class HarmonizedSemanticRoles(
    val main: Color,
    val onMain: Color,
    val container: Color,
    val onContainer: Color
)

private val SemanticSuccessSeed = Color(0xFF16A34A)
private val SemanticWarningSeed = Color(0xFFD97706)

private fun buildHarmonizedSemanticRoles(
    baseSeed: Color,
    harmonizeWith: Color,
    isDark: Boolean,
    isTransparent: Boolean,
    glassAnchor: Color,
    containerAlpha: Float,
    backdrop: Color,
    minRatio: Float
): HarmonizedSemanticRoles {
    val harmonizedSeed = baseSeed.harmonize(harmonizeWith)
    val tonal = TonalPalette.from(harmonizedSeed)
    val mainRaw = tonal.toneColor(if (isDark) 78 else 40)
    val main = ColorMath.ensureContrast(
        foreground = mainRaw,
        background = backdrop,
        minRatio = minRatio,
        preferLighter = isDark
    )
    val onMain = ColorMath.bestOnColor(main)
    val container = if (isTransparent) {
        if (isDark) {
            ColorMath.mixOklab(glassAnchor, main, 0.30f).copy(alpha = containerAlpha)
        } else {
            ColorMath.mixOklab(Color.White, main, 0.22f).copy(alpha = containerAlpha)
        }
    } else {
        val tonalCont = tonal.toneColor(if (isDark) 26 else 90)
        if (isDark) tonalCont.copy(alpha = containerAlpha) else tonalCont
    }
    val containerOpaque = ColorMath.compositeOver(container, backdrop)
    val onContainerRaw = tonal.toneColor(if (isDark) 90 else 18)
    val onContainer = ColorMath.ensureContrast(
        foreground = onContainerRaw,
        background = containerOpaque,
        minRatio = minRatio,
        preferLighter = isDark
    )
    return HarmonizedSemanticRoles(
        main = main,
        onMain = onMain,
        container = container,
        onContainer = onContainer
    )
}

private fun scaleSurfaceAlpha(
    baseAlpha: Float,
    opacityPercent: Int,
    minAlpha: Float = 0.28f
): Float {
    val clamped = opacityPercent.coerceIn(
        ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
    )
    if (clamped >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) return 1f
    if (clamped == 0 && minAlpha == 0f) return 0f
    val factor = clamped / ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT.toFloat()
    return (baseAlpha * factor).coerceIn(minAlpha, 1f)
}

internal fun buildPaletteFromColorScheme(
    scheme: ColorScheme,
    isDark: Boolean,
    isAmoled: Boolean,
    isTransparentTheme: Boolean = false,
    homeUsesDarkText: Boolean,
    wallpaperIsBright: Boolean = homeUsesDarkText,
    surfaceOpacityPercent: Int,
    contrast: ThemeContrastOption = ThemeContrastOption.STANDARD,
    surfaceTint: ThemeSurfaceTintOption = ThemeSurfaceTintOption.SUBTLE,
    preferWallpaperGlassTint: Boolean = true,
    selectedWallpaperSwatchIndex: Int = 0,
    extractedWallpaperColors: List<Color>,
    colorOverrides: ThemeColorOverrides = ThemeColorOverrides(),
    primaryTextOpacityPercent: Int? = null,
    secondaryTextOpacityPercent: Int? = null,
    homeTextOpacityPercent: Int? = null,
    homeTextColorMode: HomeTextColorMode = HomeTextColorMode.AUTO,
    homeTextShadowStrengthPercent: Int? = null,
    keyPrimarySeedOverride: Color? = null,
    keySecondarySeedOverride: Color? = null,
    keyTertiarySeedOverride: Color? = null
): LauncherPalette {
    val contrastBoost = when (contrast) {
        ThemeContrastOption.STANDARD -> 0f
        ThemeContrastOption.MEDIUM -> 0.08f
        ThemeContrastOption.HIGH -> 0.16f
    }
    val minContrastRatio = when (contrast) {
        ThemeContrastOption.STANDARD -> 4.5f
        ThemeContrastOption.MEDIUM -> 5.6f
        ThemeContrastOption.HIGH -> 7.0f
    }
    val useDarkHomeInk = when (homeTextColorMode) {
        HomeTextColorMode.AUTO -> !isDark && homeUsesDarkText
        HomeTextColorMode.LIGHT -> false
        HomeTextColorMode.DARK -> true
    }
    val homeScrimTop = when {
        useDarkHomeInk -> Color(0x22FFFFFF)
        isDark -> Color(0x52000000)
        else -> Color(0x36000000)
    }
    val homeScrimCenter = when {
        useDarkHomeInk -> Color(0x06FFFFFF)
        isDark -> Color(0x16000000)
        else -> Color(0x10000000)
    }
    val homeScrimBottom = when {
        useDarkHomeInk -> Color(0x1CFFFFFF)
        isDark -> Color(0x48000000)
        else -> Color(0x2E000000)
    }
    val homeTextPrimary = if (useDarkHomeInk) Color(0xFF0B1120) else Color.White
    val homeTextMuted = if (useDarkHomeInk) Color(0xFF334155) else Color(0xFFE2E8F0)
    val homeTextShadow = if (useDarkHomeInk) Color(0x66FFFFFF) else Color(0xB8000000)
    val homeDotActive = if (useDarkHomeInk) Color(0xFF0B1120) else Color.White
    val homeDotInactive = if (useDarkHomeInk) Color(0x520B1120) else Color(0x6EFFFFFF)

    val neutralKeySeed = if (scheme.surfaceContainer == Color.Black) scheme.surfaceContainerHigh else scheme.surfaceContainer
    val neutralVariantKeySeed = scheme.onSurfaceVariant
    val wallpaperPolarityMismatch = (isDark && wallpaperIsBright) || (!isDark && !wallpaperIsBright)

    if (isTransparentTheme) {
        val glassTintColor = if (preferWallpaperGlassTint) {
            extractedWallpaperColors.getOrNull(
                selectedWallpaperSwatchIndex.coerceIn(0, (extractedWallpaperColors.size - 1).coerceAtLeast(0))
            ) ?: scheme.primary
        } else {
            scheme.primary
        }
        val darkGlassTintWeight = when (surfaceTint) {
            ThemeSurfaceTintOption.NEUTRAL -> if (isAmoled) 0.01f else 0.03f
            ThemeSurfaceTintOption.SUBTLE -> if (isAmoled) 0.05f else 0.14f
            ThemeSurfaceTintOption.TINTED -> if (isAmoled) 0.13f else 0.26f
            ThemeSurfaceTintOption.RICH -> if (isAmoled) 0.22f else 0.38f
        }
        val lightGlassTintWeight = when (surfaceTint) {
            ThemeSurfaceTintOption.NEUTRAL -> 0.02f
            ThemeSurfaceTintOption.SUBTLE -> 0.10f
            ThemeSurfaceTintOption.TINTED -> 0.20f
            ThemeSurfaceTintOption.RICH -> 0.28f
        }
        val glassAnchor = if (isDark) {
            val darkBase = if (isAmoled) Color.Black else Color(0xFF0A0E17)
            ColorMath.mixOklab(darkBase, glassTintColor, darkGlassTintWeight)
        } else {
            ColorMath.mixOklab(Color(0xFFF6F8FC), glassTintColor, lightGlassTintWeight)
        }

        val rawFrost = surfaceOpacityPercent.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        ) / 100f
        // Smooth perceptually balanced frost curve so 0% is ultra-clear and 100% stays luminous glass;
        // add an adaptive opacity lift when glass theme polarity opposes wallpaper brightness
        val easedFrost = ColorMath.smoothstep(rawFrost) * 0.78f + rawFrost * 0.22f
        val glassMismatchLift = if (wallpaperPolarityMismatch && surfaceOpacityPercent > 0) {
            (0.24f * (0.45f + 0.55f * easedFrost)).coerceIn(0f, 0.24f)
        } else {
            0f
        }
        fun glassAlpha(minA: Float, maxA: Float): Float =
            (minA + (maxA - minA) * easedFrost + contrastBoost * 0.65f + glassMismatchLift).coerceIn(0f, 0.92f)

        val drawerGlassAlpha = if (isDark) glassAlpha(0.28f, 0.72f) else glassAlpha(0.38f, 0.78f)
        val dialogGlassAlpha = if (isDark) glassAlpha(0.46f, 0.84f) else glassAlpha(0.56f, 0.88f)
        val cardElevGlassAlpha = if (isDark) glassAlpha(0.22f, 0.58f) else glassAlpha(0.34f, 0.70f)
        val cardSubtleGlassAlpha = if (isDark) glassAlpha(0.14f, 0.42f) else glassAlpha(0.24f, 0.54f)
        val folderGlassAlpha = if (isDark) glassAlpha(0.18f, 0.48f) else glassAlpha(0.28f, 0.58f)
        val pillGlassAlpha = if (isDark) glassAlpha(0.30f, 0.66f) else glassAlpha(0.42f, 0.76f)
        val accentGlassAlpha = if (isDark) glassAlpha(0.46f, 0.82f) else glassAlpha(0.60f, 0.88f)
        val semanticGlassAlpha = if (isDark) glassAlpha(0.42f, 0.76f) else glassAlpha(0.56f, 0.84f)

        val assumedWallpaper = when {
            isDark && wallpaperIsBright -> Color(0xFFE2E8F0)
            isDark && isAmoled -> Color(0xFF090B10)
            isDark -> Color(0xFF1A202C)
            !isDark && !wallpaperIsBright -> Color(0xFF1E293B)
            else -> Color(0xFFDCE3EE)
        }
        val effectiveBackdrop = ColorMath.compositeOver(
            glassAnchor.copy(alpha = cardElevGlassAlpha),
            assumedWallpaper
        )

        fun buildGlassAccentRoles(
            rawAccent: Color,
            darkMix: Float,
            lightMix: Float,
            containerAlpha: Float
        ): HarmonizedSemanticRoles {
            val main = ColorMath.ensureContrast(rawAccent, effectiveBackdrop, minContrastRatio, preferLighter = isDark)
            val container = if (isDark) {
                ColorMath.mixOklab(glassAnchor, main, darkMix).copy(alpha = containerAlpha)
            } else {
                ColorMath.mixOklab(Color.White, main, lightMix).copy(alpha = containerAlpha)
            }
            val containerOpaque = ColorMath.compositeOver(container, effectiveBackdrop)
            val onContainer = ColorMath.ensureContrast(
                foreground = if (isDark) ColorMath.mixOklab(main, Color.White, 0.76f) else ColorMath.mixOklab(main, Color(0xFF0A0F1A), 0.52f),
                background = containerOpaque,
                minRatio = minContrastRatio,
                preferLighter = isDark
            )
            return HarmonizedSemanticRoles(
                main = main,
                onMain = ColorMath.bestOnColor(main),
                container = container,
                onContainer = onContainer
            )
        }

        val primaryRoles = buildGlassAccentRoles(scheme.primary, darkMix = 0.34f, lightMix = 0.20f, containerAlpha = accentGlassAlpha)
        val secondaryRoles = buildGlassAccentRoles(scheme.secondary, darkMix = 0.32f, lightMix = 0.19f, containerAlpha = accentGlassAlpha)
        val tertiaryRoles = buildGlassAccentRoles(scheme.tertiary, darkMix = 0.32f, lightMix = 0.19f, containerAlpha = accentGlassAlpha)
        val dangerRoles = buildGlassAccentRoles(scheme.error, darkMix = 0.32f, lightMix = 0.20f, containerAlpha = semanticGlassAlpha)
        val glassDangerPillFill = TonalPalette.from(scheme.error).toneColor(40)
        val glassDangerPillBg = glassDangerPillFill.copy(alpha = 0.88f)
        val glassOnDangerPill = ColorMath.bestOnColor(glassDangerPillFill)
        val warningRoles = buildHarmonizedSemanticRoles(
            baseSeed = SemanticWarningSeed,
            harmonizeWith = primaryRoles.main,
            isDark = isDark,
            isTransparent = true,
            glassAnchor = glassAnchor,
            containerAlpha = semanticGlassAlpha,
            backdrop = effectiveBackdrop,
            minRatio = minContrastRatio
        )
        val successRoles = buildHarmonizedSemanticRoles(
            baseSeed = SemanticSuccessSeed,
            harmonizeWith = primaryRoles.main,
            isDark = isDark,
            isTransparent = true,
            glassAnchor = glassAnchor,
            containerAlpha = semanticGlassAlpha,
            backdrop = effectiveBackdrop,
            minRatio = minContrastRatio
        )

        val glassContrastMix = (contrastBoost * 3.5f).coerceIn(0f, 1f)
        val textPrimary = if (isDark) Color(0xFFF8FAFC) else Color(0xFF090F1C)
        val rawGlassSecondary = if (isDark) {
            ColorMath.mixOklab(Color(0xFFE8EFF8), Color(0xFFF8FAFC), glassContrastMix).copy(alpha = 1f)
        } else {
            ColorMath.mixOklab(Color(0xFF162235), Color(0xFF090F1C), glassContrastMix).copy(alpha = 1f)
        }
        val rawGlassMuted = if (isDark) {
            ColorMath.mixOklab(Color(0xFFD4DFEC), Color(0xFFE8EFF8), glassContrastMix).copy(alpha = 1f)
        } else {
            ColorMath.mixOklab(Color(0xFF27364B), Color(0xFF162235), glassContrastMix).copy(alpha = 1f)
        }
        val rawGlassHint = if (isDark) {
            ColorMath.mixOklab(Color(0xFFB8C7D9), Color(0xFFD4DFEC), glassContrastMix).copy(alpha = 1f)
        } else {
            ColorMath.mixOklab(Color(0xFF38485E), Color(0xFF27364B), glassContrastMix).copy(alpha = 1f)
        }
        val textSecondary = ColorMath.ensureContrast(rawGlassSecondary, effectiveBackdrop, minContrastRatio, preferLighter = isDark).copy(alpha = 1f)
        val textMuted = ColorMath.ensureContrast(rawGlassMuted, effectiveBackdrop, minContrastRatio, preferLighter = isDark).copy(alpha = 1f)
        val textHint = ColorMath.ensureContrast(rawGlassHint, effectiveBackdrop, minContrastRatio, preferLighter = isDark).copy(alpha = 1f)

        val specularTop = if (isDark) {
            val baseSheen = if (isAmoled) 0.08f else 0.14f
            ColorMath.mixOklab(Color.White, primaryRoles.main, 0.14f).copy(alpha = (baseSheen + contrastBoost * 0.25f).coerceAtMost(0.24f))
        } else {
            Color.White.copy(alpha = (0.48f + contrastBoost * 0.25f).coerceAtMost(0.64f))
        }
        val specularBottom = if (isDark) {
            ColorMath.mixOklab(glassAnchor, Color.Black, 0.24f).copy(alpha = 0.18f)
        } else {
            ColorMath.mixOklab(glassAnchor, primaryRoles.main, 0.08f).copy(alpha = 0.10f)
        }
        val rimTop = if (isDark) {
            Color.White.copy(alpha = (0.34f + contrastBoost * 0.9f).coerceAtMost(0.62f))
        } else {
            Color.White.copy(alpha = (0.86f + contrastBoost * 0.4f).coerceAtMost(0.96f))
        }
        val rimMid = if (isDark) {
            Color.White.copy(alpha = (0.15f + contrastBoost * 0.55f).coerceAtMost(0.32f))
        } else {
            Color.White.copy(alpha = (0.44f + contrastBoost * 0.4f).coerceAtMost(0.62f))
        }
        val rimBottom = if (isDark) {
            Color.White.copy(alpha = (0.09f + contrastBoost * 0.45f).coerceAtMost(0.24f))
        } else {
            Color(0xFF0F172A).copy(alpha = (0.14f + contrastBoost * 0.55f).coerceAtMost(0.30f))
        }

        return LauncherPalette(
            isDark = isDark,
            isTransparentTheme = true,
            homeUsesDarkText = useDarkHomeInk,
            extractedWallpaperColors = extractedWallpaperColors,
            primary = primaryRoles.main,
            onPrimary = primaryRoles.onMain,
            primaryContainer = primaryRoles.container,
            onPrimaryContainer = primaryRoles.onContainer,
            secondary = secondaryRoles.main,
            onSecondary = secondaryRoles.onMain,
            secondaryContainer = secondaryRoles.container,
            onSecondaryContainer = secondaryRoles.onContainer,
            tertiary = tertiaryRoles.main,
            onTertiary = tertiaryRoles.onMain,
            tertiaryContainer = tertiaryRoles.container,
            onTertiaryContainer = tertiaryRoles.onContainer,
            danger = dangerRoles.main,
            onDanger = dangerRoles.onMain,
            dangerContainer = glassDangerPillBg,
            onDangerContainer = glassOnDangerPill,
            errorContainer = dangerRoles.container,
            onErrorContainer = dangerRoles.onContainer,
            warning = warningRoles.main,
            warningContainer = warningRoles.container,
            onWarningContainer = warningRoles.onContainer,
            success = successRoles.main,
            onSuccess = successRoles.onMain,
            successContainer = successRoles.container,
            onSuccessContainer = successRoles.onContainer,
            scrimOverlayLight = if (isDark) Color(0x42000000) else Color(0x280F172A),
            homeScrimTop = homeScrimTop,
            homeScrimCenter = homeScrimCenter,
            homeScrimBottom = homeScrimBottom,
            drawerBackground = glassAnchor.copy(alpha = drawerGlassAlpha),
            dialogSurface = glassAnchor.copy(alpha = dialogGlassAlpha),
            cardSurface = Color.Transparent,
            cardSurfaceElevated = glassAnchor.copy(alpha = cardElevGlassAlpha),
            cardSurfaceSubtle = glassAnchor.copy(alpha = cardSubtleGlassAlpha),
            mediaRowSurface = ColorMath.mixOklab(glassAnchor, primaryRoles.main, if (isDark) 0.16f else 0.11f)
                .copy(alpha = (cardElevGlassAlpha + 0.10f).coerceAtMost(0.86f)),
            outgoingBubbleSurface = primaryRoles.container.copy(alpha = (cardElevGlassAlpha + 0.24f).coerceIn(0.66f, 0.92f)),
            outgoingBubbleBorder = primaryRoles.main.copy(alpha = (0.50f + contrastBoost).coerceAtMost(0.85f)),
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            textMuted = textMuted,
            textHint = textHint,
            homeTextPrimary = homeTextPrimary,
            homeTextMuted = homeTextMuted,
            homeTextShadow = homeTextShadow,
            homeDotActive = homeDotActive,
            homeDotInactive = homeDotInactive,
            borderSubtle = if (isDark) {
                Color.White.copy(alpha = (0.24f + contrastBoost * 0.85f).coerceAtMost(0.46f))
            } else {
                Color.White.copy(alpha = (0.56f + contrastBoost * 0.65f).coerceAtMost(0.82f))
            },
            borderStrong = if (isDark) {
                Color.White.copy(alpha = (0.44f + contrastBoost * 0.95f).coerceAtMost(0.72f))
            } else {
                Color.White.copy(alpha = (0.80f + contrastBoost * 0.55f).coerceAtMost(0.95f))
            },
            divider = if (isDark) {
                Color.White.copy(alpha = (0.17f + contrastBoost * 0.55f).coerceAtMost(0.34f))
            } else {
                Color(0xFF0F172A).copy(alpha = (0.15f + contrastBoost * 0.50f).coerceAtMost(0.30f))
            },
            folderIconSurface = glassAnchor.copy(alpha = folderGlassAlpha),
            folderIconBorder = if (isDark) {
                Color.White.copy(alpha = (0.30f + contrastBoost * 0.8f).coerceAtMost(0.55f))
            } else {
                Color.White.copy(alpha = (0.64f + contrastBoost * 0.6f).coerceAtMost(0.86f))
            },
            pillBackground = glassAnchor.copy(alpha = pillGlassAlpha),
            contrastLevel = contrast,
            glassSpecularTop = specularTop,
            glassSpecularBottom = specularBottom,
            glassRimTop = rimTop,
            glassRimMid = rimMid,
            glassRimBottom = rimBottom,
            keyPrimarySeed = keyPrimarySeedOverride ?: scheme.primary,
            keySecondarySeed = keySecondarySeedOverride ?: scheme.secondary,
            keyTertiarySeed = keyTertiarySeedOverride ?: scheme.tertiary,
            keyNeutralSeed = neutralKeySeed,
            keyNeutralVariantSeed = neutralVariantKeySeed,
            keyErrorSeed = scheme.error
        ).let { baseGlass ->
            val withSlots = if (colorOverrides.isEmpty) baseGlass else applySlotToneOverridesToPalette(baseGlass, colorOverrides)
            applyGlobalTextOpacities(
                palette = withSlots,
                primaryTextOpacityPercent = primaryTextOpacityPercent,
                secondaryTextOpacityPercent = secondaryTextOpacityPercent,
                homeTextOpacityPercent = homeTextOpacityPercent,
                homeTextShadowStrengthPercent = homeTextShadowStrengthPercent
            )
        }
    }

    // Refined tonal non-transparent surfaces derived directly from M3 tonal container roles
    val surfaceBase = if (isAmoled) Color.Black else scheme.surface
    val surfaceElev = when {
        isAmoled -> scheme.surfaceContainer
        isDark -> scheme.surfaceContainerHigh
        scheme.surfaceContainerLowest == Color.White ->
            ColorMath.mixOklab(scheme.surfaceContainerLowest, scheme.surfaceContainerLow, 0.38f)
        else -> scheme.surfaceContainerLowest
    }
    val surfaceSubtle = if (isAmoled) scheme.surfaceContainerLow else scheme.surfaceContainer
    val onSurf = scheme.onSurface

    val tonalMismatchLift = if (
        wallpaperPolarityMismatch &&
        surfaceOpacityPercent > 0 &&
        surfaceOpacityPercent < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
    ) {
        0.16f
    } else {
        0f
    }
    fun liftMismatchAlpha(alpha: Float): Float =
        if (alpha <= 0.001f || alpha >= 0.999f) alpha else (alpha + tonalMismatchLift).coerceAtMost(0.96f)

    val cardAlpha = liftMismatchAlpha(scaleSurfaceAlpha(if (isAmoled) 0.86f else if (isDark) 0.78f else 0.90f, surfaceOpacityPercent, minAlpha = 0f))
    val elevAlpha = liftMismatchAlpha(scaleSurfaceAlpha(if (isAmoled) 0.92f else if (isDark) 0.88f else 0.96f, surfaceOpacityPercent, minAlpha = 0.28f))
    val subtleAlpha = liftMismatchAlpha(scaleSurfaceAlpha(if (isAmoled) 0.82f else if (isDark) 0.66f else 0.86f, surfaceOpacityPercent, minAlpha = 0.22f))
    val drawerAlpha = liftMismatchAlpha(scaleSurfaceAlpha(if (isAmoled) 0.97f else if (isDark) 0.93f else 0.95f, surfaceOpacityPercent, minAlpha = 0.64f))
    val dialogAlpha = scaleSurfaceAlpha(if (isAmoled) 0.99f else if (isDark) 0.97f else 0.99f, surfaceOpacityPercent, minAlpha = 0.88f)
    val folderAlpha = liftMismatchAlpha(scaleSurfaceAlpha(if (isAmoled) 0.76f else if (isDark) 0.60f else 0.84f, surfaceOpacityPercent, minAlpha = 0.20f))

    val mediaBase = ColorMath.mixOklab(surfaceElev, scheme.primaryContainer, if (isDark) 0.40f else 0.50f)

    val borderSubtleAlpha = (when {
        isAmoled -> 0.22f
        isDark -> 0.16f
        else -> 0.13f
    } + contrastBoost * 0.9f).coerceAtMost(0.45f)
    val borderStrongAlpha = (when {
        isAmoled -> 0.40f
        isDark -> 0.34f
        else -> 0.28f
    } + contrastBoost).coerceAtMost(0.68f)
    val dividerAlpha = (when {
        isAmoled -> 0.17f
        isDark -> 0.13f
        else -> 0.11f
    } + contrastBoost * 0.6f).coerceAtMost(0.32f)

    val semanticTonalAlpha = if (isDark) 0.88f else 1f
    val tonalWarningRoles = buildHarmonizedSemanticRoles(
        baseSeed = SemanticWarningSeed,
        harmonizeWith = scheme.primary,
        isDark = isDark,
        isTransparent = false,
        glassAnchor = surfaceElev,
        containerAlpha = semanticTonalAlpha,
        backdrop = surfaceElev,
        minRatio = minContrastRatio
    )
    val tonalSuccessRoles = buildHarmonizedSemanticRoles(
        baseSeed = SemanticSuccessSeed,
        harmonizeWith = scheme.primary,
        isDark = isDark,
        isTransparent = false,
        glassAnchor = surfaceElev,
        containerAlpha = semanticTonalAlpha,
        backdrop = surfaceElev,
        minRatio = minContrastRatio
    )
    val tonalDangerPillFill = TonalPalette.from(scheme.error).toneColor(40)
    val tonalDangerPillBg = tonalDangerPillFill.copy(alpha = 0.88f)
    val tonalOnDangerPill = ColorMath.bestOnColor(tonalDangerPillFill)
    val opaqueOnSurf = onSurf.copy(alpha = 1f)
    val opaqueOnSurfVariant = scheme.onSurfaceVariant.copy(alpha = 1f)
    // Worst-case card surface for contrast: lightest card in Dark mode, darkest card in Light mode
    val worstSurfaceRef = if (isDark) surfaceElev.copy(alpha = 1f) else surfaceSubtle.copy(alpha = 1f)
    val tonalTextPrimary = ColorMath.ensureContrast(
        foreground = opaqueOnSurf,
        background = worstSurfaceRef,
        minRatio = maxOf(minContrastRatio, 7.0f),
        preferLighter = isDark
    ).copy(alpha = 1f)
    val rawTonalSecondary = ColorMath.mixOklab(
        opaqueOnSurfVariant,
        tonalTextPrimary,
        (contrastBoost * 2.5f).coerceIn(0f, 0.55f)
    ).copy(alpha = 1f)
    val rawTonalMuted = ColorMath.mixOklab(
        opaqueOnSurfVariant,
        worstSurfaceRef,
        (0.12f - contrastBoost * 0.7f).coerceIn(0f, 0.14f)
    ).copy(alpha = 1f)
    val rawTonalHint = ColorMath.mixOklab(
        opaqueOnSurfVariant,
        worstSurfaceRef,
        (0.22f - contrastBoost * 1.0f).coerceIn(0.04f, 0.24f)
    ).copy(alpha = 1f)
    val tonalTextSecondary = ColorMath.ensureContrast(
        foreground = rawTonalSecondary,
        background = worstSurfaceRef,
        minRatio = maxOf(minContrastRatio, 5.2f),
        preferLighter = isDark
    ).copy(alpha = 1f)
    val tonalTextMuted = ColorMath.ensureContrast(
        foreground = rawTonalMuted,
        background = worstSurfaceRef,
        minRatio = maxOf(minContrastRatio, 4.7f),
        preferLighter = isDark
    ).copy(alpha = 1f)
    val tonalTextHint = ColorMath.ensureContrast(
        foreground = rawTonalHint,
        background = worstSurfaceRef,
        minRatio = minContrastRatio,
        preferLighter = isDark
    ).copy(alpha = 1f)
    return LauncherPalette(
        isDark = isDark,
        isTransparentTheme = false,
        homeUsesDarkText = useDarkHomeInk,
        extractedWallpaperColors = extractedWallpaperColors,
        primary = scheme.primary,
        onPrimary = scheme.onPrimary,
        primaryContainer = if (isDark) scheme.primaryContainer.copy(alpha = 0.88f) else scheme.primaryContainer,
        onPrimaryContainer = scheme.onPrimaryContainer,
        secondary = scheme.secondary,
        onSecondary = scheme.onSecondary,
        secondaryContainer = if (isDark) scheme.secondaryContainer.copy(alpha = 0.88f) else scheme.secondaryContainer,
        onSecondaryContainer = scheme.onSecondaryContainer,
        tertiary = scheme.tertiary,
        onTertiary = scheme.onTertiary,
        tertiaryContainer = if (isDark) scheme.tertiaryContainer.copy(alpha = 0.88f) else scheme.tertiaryContainer,
        onTertiaryContainer = scheme.onTertiaryContainer,
        danger = scheme.error,
        onDanger = scheme.onError,
        dangerContainer = tonalDangerPillBg,
        onDangerContainer = tonalOnDangerPill,
        errorContainer = if (isDark) scheme.errorContainer.copy(alpha = 0.88f) else scheme.errorContainer,
        onErrorContainer = scheme.onErrorContainer,
        warning = tonalWarningRoles.main,
        warningContainer = tonalWarningRoles.container,
        onWarningContainer = tonalWarningRoles.onContainer,
        success = tonalSuccessRoles.main,
        onSuccess = tonalSuccessRoles.onMain,
        successContainer = tonalSuccessRoles.container,
        onSuccessContainer = tonalSuccessRoles.onContainer,
        scrimOverlayLight = if (isDark) Color(0x5A000000) else Color(0x420F172A),
        homeScrimTop = homeScrimTop,
        homeScrimCenter = homeScrimCenter,
        homeScrimBottom = homeScrimBottom,
        drawerBackground = surfaceBase.copy(alpha = drawerAlpha),
        dialogSurface = surfaceBase.copy(alpha = dialogAlpha),
        cardSurface = surfaceBase.copy(alpha = cardAlpha),
        cardSurfaceElevated = surfaceElev.copy(alpha = elevAlpha),
        cardSurfaceSubtle = surfaceSubtle.copy(alpha = subtleAlpha),
        mediaRowSurface = mediaBase.copy(alpha = elevAlpha),
        outgoingBubbleSurface = scheme.primaryContainer.copy(alpha = if (isDark) 0.84f else 0.95f),
        outgoingBubbleBorder = scheme.primary.copy(alpha = (0.48f + contrastBoost).coerceAtMost(0.82f)),
        textPrimary = tonalTextPrimary,
        textSecondary = tonalTextSecondary,
        textMuted = tonalTextMuted,
        textHint = tonalTextHint,
        homeTextPrimary = homeTextPrimary,
        homeTextMuted = homeTextMuted,
        homeTextShadow = homeTextShadow,
        homeDotActive = homeDotActive,
        homeDotInactive = homeDotInactive,
        borderSubtle = scheme.onSurfaceVariant.copy(alpha = borderSubtleAlpha),
        borderStrong = scheme.onSurfaceVariant.copy(alpha = borderStrongAlpha),
        divider = scheme.onSurfaceVariant.copy(alpha = dividerAlpha),
        folderIconSurface = surfaceBase.copy(alpha = folderAlpha),
        folderIconBorder = scheme.onSurfaceVariant.copy(alpha = (borderSubtleAlpha + 0.12f).coerceAtMost(0.54f)),
        pillBackground = scheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f),
        contrastLevel = contrast,
        keyPrimarySeed = keyPrimarySeedOverride ?: scheme.primary,
        keySecondarySeed = keySecondarySeedOverride ?: scheme.secondary,
        keyTertiarySeed = keyTertiarySeedOverride ?: scheme.tertiary,
        keyNeutralSeed = neutralKeySeed,
        keyNeutralVariantSeed = neutralVariantKeySeed,
        keyErrorSeed = scheme.error
    ).let { baseTonal ->
        val withSlots = if (colorOverrides.isEmpty) baseTonal else applySlotToneOverridesToPalette(baseTonal, colorOverrides)
        applyGlobalTextOpacities(
            palette = withSlots,
            primaryTextOpacityPercent = primaryTextOpacityPercent,
            secondaryTextOpacityPercent = secondaryTextOpacityPercent,
            homeTextOpacityPercent = homeTextOpacityPercent,
            homeTextShadowStrengthPercent = homeTextShadowStrengthPercent
        )
    }
}

private fun applyGlobalTextOpacities(
    palette: LauncherPalette,
    primaryTextOpacityPercent: Int?,
    secondaryTextOpacityPercent: Int?,
    homeTextOpacityPercent: Int?,
    homeTextShadowStrengthPercent: Int?
): LauncherPalette {
    if (
        primaryTextOpacityPercent == null &&
        secondaryTextOpacityPercent == null &&
        homeTextOpacityPercent == null &&
        homeTextShadowStrengthPercent == null
    ) {
        return palette
    }
    var out = palette
    primaryTextOpacityPercent?.let { pct ->
        val a = pct.coerceIn(
            ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
        ) / 100f
        out = out.copy(textPrimary = out.textPrimary.copy(alpha = a))
    }
    secondaryTextOpacityPercent?.let { pct ->
        val secA = pct.coerceIn(
            ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
        ) / 100f
        out = out.copy(
            textSecondary = out.textSecondary.copy(alpha = secA),
            textMuted = out.textMuted.copy(alpha = secA),
            textHint = out.textHint.copy(alpha = secA)
        )
    }
    val homeAlphaFactor = homeTextOpacityPercent?.let { pct ->
        pct.coerceIn(
            ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
        ) / 100f
    } ?: 1f
    if (homeTextOpacityPercent != null) {
        out = out.copy(
            homeTextPrimary = out.homeTextPrimary.copy(alpha = homeAlphaFactor),
            homeTextMuted = out.homeTextMuted.copy(alpha = homeAlphaFactor),
            homeTextShadow = out.homeTextShadow.copy(alpha = (out.homeTextShadow.alpha * homeAlphaFactor).coerceIn(0f, 1f))
        )
    }
    homeTextShadowStrengthPercent?.let { pct ->
        val shadowA = (pct.coerceIn(
            ThemeAppearanceConfig.MIN_HOME_TEXT_SHADOW_PERCENT,
            ThemeAppearanceConfig.MAX_HOME_TEXT_SHADOW_PERCENT
        ) / 100f) * homeAlphaFactor
        out = out.copy(
            homeTextShadow = if (shadowA <= 0.001f) Color.Transparent else out.homeTextShadow.copy(alpha = shadowA.coerceIn(0f, 1f))
        )
    }
    return out
}

private val tonalPaletteCacheLock = Any()
private val tonalPaletteCache = LruCache<Int, TonalPalette>(32)

internal data class TunedColorSchemeResult(
    val scheme: ColorScheme,
    val primarySeed: Color,
    val secondarySeed: Color,
    val tertiarySeed: Color
)

internal fun resolveAdjustedRoleSeedColor(
    baseSeed: Color,
    adjustment: ThemeRoleSeedAdjustment
): Color {
    if (adjustment.isEmpty) return baseSeed
    val baseLch = ColorMath.toOklch(baseSeed.copy(alpha = 1f))
    val targetHue = (adjustment.hueDegrees?.toFloat() ?: baseLch.h).let { ((it % 360f) + 360f) % 360f }
    val chromaPct = (adjustment.chromaPercent ?: ThemeAppearanceConfig.DEFAULT_SEED_CHROMA_PERCENT)
        .coerceIn(ThemeAppearanceConfig.MIN_SEED_CHROMA_PERCENT, ThemeAppearanceConfig.MAX_SEED_CHROMA_PERCENT)
    if (chromaPct == 0) {
        return ColorMath.fromOklch(l = 0.55f, c = 0f, h = 0f)
    }
    val baseChroma = if (baseLch.c < 0.025f) 0.14f else baseLch.c
    val targetChroma = (baseChroma * (chromaPct / 100f)).coerceIn(0f, 0.32f)
    return ColorMath.fromOklch(l = 0.56f, c = targetChroma, h = targetHue)
}

internal fun applyRoleSeedAdjustmentsToColorScheme(
    scheme: ColorScheme,
    colorOverrides: ThemeColorOverrides,
    isDark: Boolean,
    contrast: ThemeContrastOption
): TunedColorSchemeResult {
    if (!colorOverrides.hasSeedAdjustments) {
        return TunedColorSchemeResult(
            scheme = scheme,
            primarySeed = scheme.primary,
            secondarySeed = scheme.secondary,
            tertiarySeed = scheme.tertiary
        )
    }

    data class RoleQuad(
        val seed: Color,
        val main: Color,
        val onMain: Color,
        val container: Color,
        val onContainer: Color
    )

    fun buildQuad(baseSeed: Color, adj: ThemeRoleSeedAdjustment): RoleQuad {
        val tunedSeed = resolveAdjustedRoleSeedColor(baseSeed, adj)
        val tp = cachedTonalPalette(tunedSeed)
        val (mainT, onMainT, contT, onContT) = when {
            isDark && contrast == ThemeContrastOption.HIGH -> listOf(92, 8, 42, 98)
            isDark && contrast == ThemeContrastOption.MEDIUM -> listOf(86, 14, 36, 94)
            isDark -> listOf(80, 20, 30, 90)
            contrast == ThemeContrastOption.HIGH -> listOf(26, 100, 80, 4)
            contrast == ThemeContrastOption.MEDIUM -> listOf(34, 100, 86, 8)
            else -> listOf(40, 100, 90, 10)
        }
        val minRatio = when (contrast) {
            ThemeContrastOption.HIGH -> 7.0f
            ThemeContrastOption.MEDIUM -> 5.6f
            ThemeContrastOption.STANDARD -> 4.5f
        }
        val main = tp.toneColor(mainT)
        val onMain = ColorMath.ensureContrast(
            foreground = tp.toneColor(onMainT),
            background = main,
            minRatio = minRatio,
            preferLighter = !isDark
        )
        val container = tp.toneColor(contT)
        val onContainer = ColorMath.ensureContrast(
            foreground = tp.toneColor(onContT),
            background = container,
            minRatio = minRatio,
            preferLighter = isDark
        )
        return RoleQuad(tunedSeed, main, onMain, container, onContainer)
    }

    var out = scheme
    var priSeed = scheme.primary
    var secSeed = scheme.secondary
    var terSeed = scheme.tertiary

    val priAdj = colorOverrides.seedFor(ThemeColorRole.PRIMARY)
    if (!priAdj.isEmpty) {
        val q = buildQuad(scheme.primary, priAdj)
        priSeed = q.seed
        out = out.copy(
            primary = q.main,
            onPrimary = q.onMain,
            primaryContainer = q.container,
            onPrimaryContainer = q.onContainer
        )
    }
    val secAdj = colorOverrides.seedFor(ThemeColorRole.SECONDARY)
    if (!secAdj.isEmpty) {
        val q = buildQuad(scheme.secondary, secAdj)
        secSeed = q.seed
        out = out.copy(
            secondary = q.main,
            onSecondary = q.onMain,
            secondaryContainer = q.container,
            onSecondaryContainer = q.onContainer
        )
    }
    val terAdj = colorOverrides.seedFor(ThemeColorRole.TERTIARY)
    if (!terAdj.isEmpty) {
        val q = buildQuad(scheme.tertiary, terAdj)
        terSeed = q.seed
        out = out.copy(
            tertiary = q.main,
            onTertiary = q.onMain,
            tertiaryContainer = q.container,
            onTertiaryContainer = q.onContainer
        )
    }
    return TunedColorSchemeResult(
        scheme = out,
        primarySeed = priSeed,
        secondarySeed = secSeed,
        tertiarySeed = terSeed
    )
}

private fun cachedTonalPalette(seed: Color): TonalPalette {
    val key = seed.toArgb() or (0xFF shl 24)
    synchronized(tonalPaletteCacheLock) {
        tonalPaletteCache.get(key)?.let { return it }
    }
    val created = TonalPalette.from(Color(key))
    synchronized(tonalPaletteCacheLock) {
        tonalPaletteCache.put(key, created)
    }
    return created
}

internal fun LauncherPalette.resolveKeyColorTone(role: ThemeColorRole, tone: Int): Color =
    cachedTonalPalette(keySeedFor(role)).toneColor(tone.coerceIn(0, 100))

private fun applySlotToneOverridesToPalette(
    base: LauncherPalette,
    overrides: ThemeColorOverrides
): LauncherPalette {
    var out = base
    val tones = overrides.slotTones
    if (tones.isEmpty()) return out

    fun toneColorOf(role: ThemeColorRole, tone: Int): Color =
        out.resolveKeyColorTone(role, tone)

    tones[ThemeToneSlot.PRIMARY]?.let { t ->
        val c = toneColorOf(ThemeColorRole.PRIMARY, t)
        out = out.copy(
            primary = c,
            outgoingBubbleBorder = c.copy(alpha = out.outgoingBubbleBorder.alpha),
            pillBackground = if (!out.isTransparentTheme) c.copy(alpha = if (out.isDark) 0.22f else 0.14f) else out.pillBackground
        )
    }
    tones[ThemeToneSlot.ON_PRIMARY]?.let { t ->
        out = out.copy(onPrimary = toneColorOf(ThemeColorRole.PRIMARY, t))
    }
    tones[ThemeToneSlot.PRIMARY_CONTAINER]?.let { t ->
        val c = toneColorOf(ThemeColorRole.PRIMARY, t)
        out = out.copy(
            primaryContainer = c.copy(alpha = out.primaryContainer.alpha),
            outgoingBubbleSurface = c.copy(alpha = out.outgoingBubbleSurface.alpha)
        )
    }
    tones[ThemeToneSlot.ON_PRIMARY_CONTAINER]?.let { t ->
        out = out.copy(onPrimaryContainer = toneColorOf(ThemeColorRole.PRIMARY, t))
    }

    tones[ThemeToneSlot.SECONDARY]?.let { t ->
        out = out.copy(secondary = toneColorOf(ThemeColorRole.SECONDARY, t))
    }
    tones[ThemeToneSlot.ON_SECONDARY]?.let { t ->
        out = out.copy(onSecondary = toneColorOf(ThemeColorRole.SECONDARY, t))
    }
    tones[ThemeToneSlot.SECONDARY_CONTAINER]?.let { t ->
        val c = toneColorOf(ThemeColorRole.SECONDARY, t)
        out = out.copy(secondaryContainer = c.copy(alpha = out.secondaryContainer.alpha))
    }
    tones[ThemeToneSlot.ON_SECONDARY_CONTAINER]?.let { t ->
        out = out.copy(onSecondaryContainer = toneColorOf(ThemeColorRole.SECONDARY, t))
    }

    tones[ThemeToneSlot.TERTIARY]?.let { t ->
        out = out.copy(tertiary = toneColorOf(ThemeColorRole.TERTIARY, t))
    }
    tones[ThemeToneSlot.ON_TERTIARY]?.let { t ->
        out = out.copy(onTertiary = toneColorOf(ThemeColorRole.TERTIARY, t))
    }
    tones[ThemeToneSlot.TERTIARY_CONTAINER]?.let { t ->
        val c = toneColorOf(ThemeColorRole.TERTIARY, t)
        out = out.copy(tertiaryContainer = c.copy(alpha = out.tertiaryContainer.alpha))
    }
    tones[ThemeToneSlot.ON_TERTIARY_CONTAINER]?.let { t ->
        out = out.copy(onTertiaryContainer = toneColorOf(ThemeColorRole.TERTIARY, t))
    }

    tones[ThemeToneSlot.ERROR]?.let { t ->
        out = out.copy(danger = toneColorOf(ThemeColorRole.ERROR, t))
    }
    tones[ThemeToneSlot.ON_ERROR]?.let { t ->
        out = out.copy(onDanger = toneColorOf(ThemeColorRole.ERROR, t))
    }
    tones[ThemeToneSlot.ERROR_CONTAINER]?.let { t ->
        val c = toneColorOf(ThemeColorRole.ERROR, t)
        out = out.copy(errorContainer = c.copy(alpha = out.errorContainer.alpha))
    }
    tones[ThemeToneSlot.ON_ERROR_CONTAINER]?.let { t ->
        out = out.copy(onErrorContainer = toneColorOf(ThemeColorRole.ERROR, t))
    }

    tones[ThemeToneSlot.NEUTRAL_SURFACE]?.let { t ->
        val surf = toneColorOf(ThemeColorRole.NEUTRAL, t)
        val subtleTone = if (t < 50) (t + 5).coerceAtMost(100) else (t - 4).coerceAtLeast(0)
        val subtle = toneColorOf(ThemeColorRole.NEUTRAL, subtleTone)
        out = out.copy(
            drawerBackground = surf.copy(alpha = out.drawerBackground.alpha),
            dialogSurface = surf.copy(alpha = out.dialogSurface.alpha),
            cardSurface = if (out.isTransparentTheme) out.cardSurface else surf.copy(alpha = out.cardSurface.alpha),
            cardSurfaceSubtle = subtle.copy(alpha = out.cardSurfaceSubtle.alpha),
            folderIconSurface = surf.copy(alpha = out.folderIconSurface.alpha)
        )
    }
    tones[ThemeToneSlot.NEUTRAL_ELEVATED]?.let { t ->
        val elev = toneColorOf(ThemeColorRole.NEUTRAL, t)
        val mediaMix = ColorMath.mixOklab(elev, out.primary, if (out.isDark) 0.18f else 0.14f)
        out = out.copy(
            cardSurfaceElevated = elev.copy(alpha = out.cardSurfaceElevated.alpha),
            mediaRowSurface = mediaMix.copy(alpha = out.mediaRowSurface.alpha)
        )
    }
    tones[ThemeToneSlot.NEUTRAL_ON_SURFACE]?.let { t ->
        val txt = toneColorOf(ThemeColorRole.NEUTRAL, t).copy(alpha = 1f)
        val hintTone = if (t >= 50) (t - 26).coerceAtLeast(10) else (t + 28).coerceAtMost(90)
        out = out.copy(
            textPrimary = txt,
            textHint = toneColorOf(ThemeColorRole.NEUTRAL, hintTone).copy(alpha = 1f)
        )
    }

    tones[ThemeToneSlot.NEUTRAL_VARIANT_OUTLINE]?.let { t ->
        val line = toneColorOf(ThemeColorRole.NEUTRAL_VARIANT, t)
        out = out.copy(
            borderSubtle = line.copy(alpha = out.borderSubtle.alpha.coerceAtLeast(0.45f)),
            borderStrong = line.copy(alpha = out.borderStrong.alpha.coerceAtLeast(0.75f)),
            divider = line.copy(alpha = out.divider.alpha.coerceAtLeast(0.32f)),
            folderIconBorder = line.copy(alpha = out.folderIconBorder.alpha.coerceAtLeast(0.55f))
        )
    }
    tones[ThemeToneSlot.NEUTRAL_VARIANT_ON_SURFACE]?.let { t ->
        val sec = toneColorOf(ThemeColorRole.NEUTRAL_VARIANT, t).copy(alpha = 1f)
        val mutedTone = if (t >= 50) (t - 10).coerceAtLeast(10) else (t + 10).coerceAtMost(90)
        val hintTone = if (t >= 50) (t - 20).coerceAtLeast(10) else (t + 20).coerceAtMost(90)
        out = out.copy(
            textSecondary = sec,
            textMuted = toneColorOf(ThemeColorRole.NEUTRAL_VARIANT, mutedTone).copy(alpha = 1f),
            textHint = toneColorOf(ThemeColorRole.NEUTRAL_VARIANT, hintTone).copy(alpha = 1f)
        )
    }

    return out
}

/**
 * Applies a per-surface Key Color + Tone override to this [LauncherPalette] for a specific
 * launcher surface ([LauncherSurfaceTarget]) while preserving surface opacity/glass alpha and
 * ensuring readable ink when only background is customized.
 */
internal fun LauncherPalette.withSurfaceOverride(
    target: LauncherSurfaceTarget,
    override: SurfaceColorOverride
): LauncherPalette {
    if (override.isEmpty) return this
    var out = this
    override.background?.let { bgRef ->
        val bg = resolveKeyColorTone(bgRef.keyRole, bgRef.tone)
        val bgIsDark = bgRef.tone < 50
        val subtleTone = if (bgIsDark) (bgRef.tone + 5).coerceAtMost(100) else (bgRef.tone - 4).coerceAtLeast(0)
        val elevTone = if (bgIsDark) (bgRef.tone + 9).coerceAtMost(100) else (bgRef.tone + 4).coerceAtMost(100)
        val subtleRgb = resolveKeyColorTone(bgRef.keyRole, subtleTone)
        val elevRgb = resolveKeyColorTone(bgRef.keyRole, elevTone)
        val mediaRgb = ColorMath.mixOklab(elevRgb, out.primary, if (bgIsDark) 0.20f else 0.14f)
        val glassCardAlpha = out.cardSurfaceSubtle.alpha
        out = when (target) {
            LauncherSurfaceTarget.APP_DRAWER -> out.copy(
                drawerBackground = bg.copy(alpha = out.drawerBackground.alpha),
                cardSurface = bg.copy(alpha = out.cardSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
            LauncherSurfaceTarget.DOCK -> out.copy(
                cardSurface = bg.copy(alpha = if (out.isTransparentTheme) glassCardAlpha else out.cardSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
            LauncherSurfaceTarget.FOLDER -> out.copy(
                dialogSurface = bg.copy(alpha = out.dialogSurface.alpha),
                folderIconSurface = bg.copy(alpha = out.folderIconSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
            LauncherSurfaceTarget.WEATHER_CALENDAR -> out.copy(
                cardSurface = bg.copy(alpha = if (out.isTransparentTheme) glassCardAlpha else out.cardSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
            LauncherSurfaceTarget.NOTIFICATIONS -> out.copy(
                cardSurface = bg.copy(alpha = if (out.isTransparentTheme) glassCardAlpha else out.cardSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha),
                mediaRowSurface = mediaRgb.copy(alpha = out.mediaRowSurface.alpha)
            )
            LauncherSurfaceTarget.ITEMS_WIDGET -> out.copy(
                cardSurface = bg.copy(alpha = if (out.isTransparentTheme) glassCardAlpha else out.cardSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
            LauncherSurfaceTarget.MENUS_AND_SHEETS,
            LauncherSurfaceTarget.AZ_PAD,
            LauncherSurfaceTarget.PAGES_OVERVIEW -> out.copy(
                dialogSurface = bg.copy(alpha = out.dialogSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
        }
        // Auto-protect ink & border legibility if user changed background without setting custom text tones
        if (override.text == null && ColorMath.contrastRatio(out.textPrimary, bg) < 4.5f) {
            val autoInk = ColorMath.ensureContrast(
                resolveKeyColorTone(bgRef.keyRole, if (bgIsDark) 92 else 10).copy(alpha = 1f),
                bg,
                minRatio = 7.0f,
                preferLighter = bgIsDark
            ).copy(alpha = 1f)
            val autoSec = ColorMath.ensureContrast(
                resolveKeyColorTone(bgRef.keyRole, if (bgIsDark) 82 else 24).copy(alpha = 1f),
                bg,
                minRatio = 5.2f,
                preferLighter = bgIsDark
            ).copy(alpha = 1f)
            val autoMuted = ColorMath.ensureContrast(
                resolveKeyColorTone(bgRef.keyRole, if (bgIsDark) 72 else 36).copy(alpha = 1f),
                bg,
                minRatio = 4.7f,
                preferLighter = bgIsDark
            ).copy(alpha = 1f)
            val autoHint = ColorMath.ensureContrast(
                resolveKeyColorTone(bgRef.keyRole, if (bgIsDark) 62 else 46).copy(alpha = 1f),
                bg,
                minRatio = 4.5f,
                preferLighter = bgIsDark
            ).copy(alpha = 1f)
            out = out.copy(
                textPrimary = autoInk.copy(alpha = out.textPrimary.alpha),
                textSecondary = if (override.secondaryText == null) autoSec.copy(alpha = out.textSecondary.alpha) else out.textSecondary,
                textMuted = if (override.secondaryText == null) autoMuted.copy(alpha = out.textMuted.alpha) else out.textMuted,
                textHint = if (override.secondaryText == null) autoHint.copy(alpha = out.textHint.alpha) else out.textHint,
                borderSubtle = autoInk.copy(alpha = if (bgIsDark) 0.22f else 0.16f),
                borderStrong = autoInk.copy(alpha = if (bgIsDark) 0.42f else 0.32f),
                divider = autoInk.copy(alpha = if (bgIsDark) 0.16f else 0.12f),
                folderIconBorder = autoInk.copy(alpha = if (bgIsDark) 0.30f else 0.24f)
            )
        }
        // Re-contrast accent & semantic roles when background polarity flips
        if (bgIsDark != out.isDark) {
            val rePrimary = if (override.accentText == null) {
                ColorMath.ensureContrast(out.primary.copy(alpha = 1f), bg, minRatio = 4.5f, preferLighter = bgIsDark)
            } else out.primary
            val reDanger = ColorMath.ensureContrast(out.danger.copy(alpha = 1f), bg, minRatio = 4.5f, preferLighter = bgIsDark)
            val reSuccess = ColorMath.ensureContrast(out.success.copy(alpha = 1f), bg, minRatio = 4.5f, preferLighter = bgIsDark)
            val reWarning = ColorMath.ensureContrast(out.warning.copy(alpha = 1f), bg, minRatio = 4.5f, preferLighter = bgIsDark)
            out = out.copy(
                primary = rePrimary,
                danger = reDanger,
                success = reSuccess,
                warning = reWarning
            )
        }
    }
    override.text?.let { txtRef ->
        val txt = resolveKeyColorTone(txtRef.keyRole, txtRef.tone).copy(alpha = out.textPrimary.alpha)
        out = if (override.secondaryText == null) {
            val lightInk = txtRef.tone >= 50
            val secTone = if (lightInk) (txtRef.tone - 10).coerceAtLeast(10) else (txtRef.tone + 12).coerceAtMost(90)
            val mutedTone = if (lightInk) (txtRef.tone - 20).coerceAtLeast(10) else (txtRef.tone + 24).coerceAtMost(90)
            val hintTone = if (lightInk) (txtRef.tone - 30).coerceAtLeast(10) else (txtRef.tone + 34).coerceAtMost(90)
            out.copy(
                textPrimary = txt,
                textSecondary = resolveKeyColorTone(txtRef.keyRole, secTone).copy(alpha = out.textSecondary.alpha),
                textMuted = resolveKeyColorTone(txtRef.keyRole, mutedTone).copy(alpha = out.textMuted.alpha),
                textHint = resolveKeyColorTone(txtRef.keyRole, hintTone).copy(alpha = out.textHint.alpha)
            )
        } else {
            out.copy(textPrimary = txt)
        }
    }
    override.secondaryText?.let { secRef ->
        val sec = resolveKeyColorTone(secRef.keyRole, secRef.tone).copy(alpha = out.textSecondary.alpha)
        val lightSec = secRef.tone >= 50
        val mutedTone = if (lightSec) (secRef.tone - 10).coerceAtLeast(10) else (secRef.tone + 10).coerceAtMost(90)
        val hintTone = if (lightSec) (secRef.tone - 20).coerceAtLeast(10) else (secRef.tone + 20).coerceAtMost(90)
        out = out.copy(
            textSecondary = sec,
            textMuted = resolveKeyColorTone(secRef.keyRole, mutedTone).copy(alpha = out.textMuted.alpha),
            textHint = resolveKeyColorTone(secRef.keyRole, hintTone).copy(alpha = out.textHint.alpha)
        )
    }
    override.accentText?.let { accRef ->
        val acc = resolveKeyColorTone(accRef.keyRole, accRef.tone)
        val onAcc = ColorMath.bestOnColor(acc)
        val pillBg = acc.copy(alpha = if (out.isDark) 0.22f else 0.14f)
        val containerBackdrop = ColorMath.compositeOver(
            out.primaryContainer,
            out.cardSurfaceElevated.copy(alpha = 1f)
        )
        val safeOnPrimaryContainer = ColorMath.ensureContrast(
            foreground = acc,
            background = containerBackdrop,
            minRatio = 4.5f,
            preferLighter = ColorMath.wcagLuminance(containerBackdrop) < 0.35f
        )
        out = when (target) {
            LauncherSurfaceTarget.WEATHER_CALENDAR,
            LauncherSurfaceTarget.FOLDER,
            LauncherSurfaceTarget.APP_DRAWER,
            LauncherSurfaceTarget.MENUS_AND_SHEETS,
            LauncherSurfaceTarget.PAGES_OVERVIEW -> out.copy(
                primary = acc,
                onPrimary = onAcc,
                secondary = acc,
                onSecondary = onAcc,
                tertiary = acc,
                onTertiary = onAcc,
                onPrimaryContainer = safeOnPrimaryContainer,
                pillBackground = pillBg
            )
            LauncherSurfaceTarget.NOTIFICATIONS -> out.copy(
                primary = acc,
                onPrimary = onAcc,
                onPrimaryContainer = safeOnPrimaryContainer,
                outgoingBubbleBorder = acc.copy(alpha = out.outgoingBubbleBorder.alpha),
                pillBackground = pillBg
            )
            LauncherSurfaceTarget.DOCK,
            LauncherSurfaceTarget.AZ_PAD -> out.copy(
                primary = acc,
                onPrimary = onAcc,
                onPrimaryContainer = safeOnPrimaryContainer,
                pillBackground = pillBg
            )
            LauncherSurfaceTarget.ITEMS_WIDGET -> out.copy(
                primary = acc,
                onPrimary = onAcc,
                pillBackground = pillBg
            )
        }
    }
    override.backgroundOpacityPercent?.let { pct ->
        val bgAlpha = pct.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_OVERRIDE_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_OVERRIDE_OPACITY_PERCENT
        ) / 100f
        fun scaledAlpha(ratio: Float): Float = when {
            bgAlpha <= 0.001f -> 0f
            bgAlpha >= 0.999f -> 1f
            else -> (bgAlpha * ratio).coerceIn(0f, 1f)
        }
        val baseCardRgb = if (out.cardSurface == Color.Transparent) out.cardSurfaceSubtle else out.cardSurface
        out = when (target) {
            LauncherSurfaceTarget.APP_DRAWER -> out.copy(
                drawerBackground = out.drawerBackground.copy(alpha = bgAlpha),
                cardSurface = baseCardRgb.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = scaledAlpha(0.88f)),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(0.95f))
            )
            LauncherSurfaceTarget.DOCK -> out.copy(
                cardSurface = baseCardRgb.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = bgAlpha),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(1.06f))
            )
            LauncherSurfaceTarget.FOLDER -> out.copy(
                dialogSurface = out.dialogSurface.copy(alpha = bgAlpha),
                folderIconSurface = out.folderIconSurface.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = scaledAlpha(0.88f)),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(0.95f))
            )
            LauncherSurfaceTarget.WEATHER_CALENDAR,
            LauncherSurfaceTarget.ITEMS_WIDGET -> out.copy(
                cardSurface = baseCardRgb.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = bgAlpha),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(1.06f))
            )
            LauncherSurfaceTarget.NOTIFICATIONS -> out.copy(
                cardSurface = baseCardRgb.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = bgAlpha),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(1.08f)),
                mediaRowSurface = out.mediaRowSurface.copy(alpha = scaledAlpha(1.12f))
            )
            LauncherSurfaceTarget.MENUS_AND_SHEETS,
            LauncherSurfaceTarget.AZ_PAD,
            LauncherSurfaceTarget.PAGES_OVERVIEW -> out.copy(
                dialogSurface = out.dialogSurface.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = scaledAlpha(0.88f)),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(0.95f))
            )
        }
    }
    override.textOpacityPercent?.let { pct ->
        val a = pct.coerceIn(
            ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
        ) / 100f
        out = if (override.secondaryText == null && override.secondaryTextOpacityPercent == null) {
            out.copy(
                textPrimary = out.textPrimary.copy(alpha = a),
                textSecondary = out.textSecondary.copy(alpha = a),
                textMuted = out.textMuted.copy(alpha = a),
                textHint = out.textHint.copy(alpha = a)
            )
        } else {
            out.copy(textPrimary = out.textPrimary.copy(alpha = a))
        }
    }
    override.secondaryTextOpacityPercent?.let { pct ->
        val a = pct.coerceIn(
            ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
        ) / 100f
        out = out.copy(
            textSecondary = out.textSecondary.copy(alpha = a),
            textMuted = out.textMuted.copy(alpha = a),
            textHint = out.textHint.copy(alpha = a)
        )
    }
    override.accentTextOpacityPercent?.let { pct ->
        val a = pct.coerceIn(
            ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
        ) / 100f
        out = when (target) {
            LauncherSurfaceTarget.WEATHER_CALENDAR,
            LauncherSurfaceTarget.FOLDER,
            LauncherSurfaceTarget.APP_DRAWER,
            LauncherSurfaceTarget.MENUS_AND_SHEETS,
            LauncherSurfaceTarget.PAGES_OVERVIEW -> out.copy(
                primary = out.primary.copy(alpha = a),
                secondary = out.secondary.copy(alpha = a),
                tertiary = out.tertiary.copy(alpha = a),
                onPrimaryContainer = out.onPrimaryContainer.copy(alpha = a)
            )
            LauncherSurfaceTarget.NOTIFICATIONS,
            LauncherSurfaceTarget.DOCK,
            LauncherSurfaceTarget.AZ_PAD -> out.copy(
                primary = out.primary.copy(alpha = a),
                onPrimaryContainer = out.onPrimaryContainer.copy(alpha = a)
            )
            LauncherSurfaceTarget.ITEMS_WIDGET -> out.copy(
                primary = out.primary.copy(alpha = a)
            )
        }
    }
    override.border?.let { bRef ->
        val bCol = resolveKeyColorTone(bRef.keyRole, bRef.tone)
        out = out.copy(
            borderSubtle = bCol.copy(alpha = out.borderSubtle.alpha.coerceAtLeast(0.32f)),
            borderStrong = bCol.copy(alpha = out.borderStrong.alpha.coerceAtLeast(0.52f)),
            divider = bCol.copy(alpha = out.divider.alpha.coerceAtLeast(0.24f)),
            folderIconBorder = bCol.copy(alpha = out.folderIconBorder.alpha.coerceAtLeast(0.38f)),
            glassRimTop = bCol.copy(alpha = out.glassRimTop.alpha.coerceAtLeast(0.42f)),
            glassRimMid = bCol.copy(alpha = out.glassRimMid.alpha.coerceAtLeast(0.28f)),
            glassRimBottom = bCol.copy(alpha = out.glassRimBottom.alpha.coerceAtLeast(0.20f))
        )
    }
    override.borderOpacityPercent?.let { pct ->
        val a = pct.coerceIn(
            ThemeAppearanceConfig.MIN_BORDER_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_BORDER_OPACITY_PERCENT
        ) / 100f
        out = if (a <= 0.001f) {
            out.copy(
                borderSubtle = Color.Transparent,
                borderStrong = Color.Transparent,
                divider = Color.Transparent,
                folderIconBorder = Color.Transparent,
                glassRimTop = Color.Transparent,
                glassRimMid = Color.Transparent,
                glassRimBottom = Color.Transparent
            )
        } else {
            out.copy(
                borderSubtle = out.borderSubtle.copy(alpha = a),
                borderStrong = out.borderStrong.copy(alpha = (a * 1.15f).coerceAtMost(1f)),
                divider = out.divider.copy(alpha = (a * 0.78f).coerceIn(0f, 1f)),
                folderIconBorder = out.folderIconBorder.copy(alpha = a),
                glassRimTop = out.glassRimTop.copy(alpha = a),
                glassRimMid = out.glassRimMid.copy(alpha = (a * 0.72f).coerceIn(0f, 1f)),
                glassRimBottom = out.glassRimBottom.copy(alpha = (a * 0.55f).coerceIn(0f, 1f))
            )
        }
    }
    return out
}

/**
 * Produces an opaque, crisp solid-surface variant of this palette for dedicated full-screen
 * activities (such as [com.anu.launcher.LauncherSettingsActivity]) where no live wallpaper sits
 * behind the window, while preserving all accent colors, text hierarchy, and per-role overrides.
 */
internal fun LauncherPalette.toSolidSurfacePalette(): LauncherPalette {
    val baseBg = dialogSurface.copy(alpha = 1f)
    val liftTarget = if (isDark) Color.White else Color.Black
    val cardSolid = if (cardSurface.alpha > 0.05f) {
        ColorMath.compositeOver(cardSurface, baseBg)
    } else {
        ColorMath.mixOklab(baseBg, liftTarget, if (isDark) 0.045f else 0.025f)
    }
    val subtleSolid = ColorMath.mixOklab(
        ColorMath.compositeOver(cardSurfaceSubtle, baseBg),
        liftTarget,
        if (isDark) 0.055f else 0.03f
    )
    val elevSolid = ColorMath.mixOklab(
        ColorMath.compositeOver(cardSurfaceElevated, baseBg),
        liftTarget,
        if (isDark) 0.065f else 0.05f
    )
    val subtleBorder = if (isTransparentTheme) textPrimary.copy(alpha = if (isDark) 0.16f else 0.14f) else borderSubtle
    val strongBorder = if (isTransparentTheme) textPrimary.copy(alpha = if (isDark) 0.32f else 0.28f) else borderStrong
    val divColor = if (isTransparentTheme) textPrimary.copy(alpha = if (isDark) 0.12f else 0.11f) else divider
    return copy(
        isTransparentTheme = false,
        dialogSurface = baseBg,
        drawerBackground = baseBg,
        cardSurface = cardSolid,
        cardSurfaceSubtle = subtleSolid,
        cardSurfaceElevated = elevSolid,
        mediaRowSurface = ColorMath.compositeOver(mediaRowSurface, baseBg),
        outgoingBubbleSurface = ColorMath.compositeOver(outgoingBubbleSurface, baseBg),
        primaryContainer = ColorMath.compositeOver(primaryContainer, baseBg),
        secondaryContainer = ColorMath.compositeOver(secondaryContainer, baseBg),
        tertiaryContainer = ColorMath.compositeOver(tertiaryContainer, baseBg),
        dangerContainer = ColorMath.compositeOver(dangerContainer, baseBg),
        warningContainer = ColorMath.compositeOver(warningContainer, baseBg),
        successContainer = ColorMath.compositeOver(successContainer, baseBg),
        errorContainer = ColorMath.compositeOver(errorContainer, baseBg),
        pillBackground = ColorMath.compositeOver(pillBackground, baseBg),
        borderSubtle = subtleBorder,
        borderStrong = strongBorder,
        divider = divColor
    )
}
