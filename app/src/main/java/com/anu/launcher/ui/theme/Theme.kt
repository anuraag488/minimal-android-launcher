package com.anu.launcher.ui.theme

import androidx.compose.ui.platform.LocalWindowInfo
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.ThemeMotionStyleOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeOption
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.materialkolor.Contrast
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.dynamicColorScheme
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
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

@Immutable
data class LauncherPalette(
    val isDark: Boolean,
    val isTransparentTheme: Boolean,
    val homeUsesDarkText: Boolean,
    val extractedWallpaperColors: List<Color>,
    // Brand & semantic accents
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color = Color.White,
    val secondaryContainer: Color = Color(0xFF1E3A3A),
    val onSecondaryContainer: Color = Color(0xFFD6F5EC),
    val tertiary: Color,
    val onTertiary: Color = Color.White,
    val tertiaryContainer: Color = Color(0xFF3A2E1E),
    val onTertiaryContainer: Color = Color(0xFFFDE68A),
    val danger: Color,
    val onDanger: Color = Color.White,
    val dangerContainer: Color,
    val errorContainer: Color = Color(0xFF4C1D24),
    val onErrorContainer: Color = Color(0xFFFFDAD6),
    val warning: Color,
    val onWarning: Color = Color.White,
    val warningContainer: Color,
    val onWarningContainer: Color = Color(0xFFFDE68A),
    val success: Color = Color(0xFF16A34A),
    val onSuccess: Color = Color.White,
    val successContainer: Color = Color(0x3816A34A),
    val onSuccessContainer: Color = Color(0xFF4ADE80),
    // Surfaces & overlays
    val scrimOverlayLight: Color,
    val homeScrimTop: Color,
    val homeScrimCenter: Color,
    val homeScrimBottom: Color,
    val drawerBackground: Color,
    val dialogSurface: Color,
    val cardSurface: Color,
    val cardSurfaceElevated: Color,
    val cardSurfaceSubtle: Color,
    val mediaRowSurface: Color,
    val outgoingBubbleSurface: Color,
    val outgoingBubbleBorder: Color,
    // Text & icons on themed surfaces (Drawer, Dialogs, Notification card, Menus)
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textHint: Color,
    // Text & icons directly over Home wallpaper
    val homeTextPrimary: Color,
    val homeTextMuted: Color,
    val homeTextShadow: Color,
    val homeDotActive: Color,
    val homeDotInactive: Color,
    // Borders & dividers
    val borderSubtle: Color,
    val borderStrong: Color,
    val divider: Color,
    // Folder icon, lock icon & widget chrome
    val folderIconSurface: Color,
    val folderIconBorder: Color,
    val pillBackground: Color,
    // Refined tonal & glass metadata
    val contrastLevel: ThemeContrastOption = ThemeContrastOption.STANDARD,
    val glassSpecularTop: Color = Color.Transparent,
    val glassSpecularBottom: Color = Color.Transparent,
    val glassRimTop: Color = Color.Transparent,
    val glassRimMid: Color = Color.Transparent,
    val glassRimBottom: Color = Color.Transparent
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun buildLauncherShapes(cornerRadiusDp: Int): Shapes {
    val r = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    return Shapes(
        extraSmall = RoundedCornerShape((r * 0.36f).roundToInt().dp),
        small = RoundedCornerShape((r * 0.55f).roundToInt().dp),
        medium = RoundedCornerShape((r * 0.78f).roundToInt().dp),
        large = RoundedCornerShape(r.dp),
        extraLarge = RoundedCornerShape((r * 1.18f).roundToInt().coerceAtMost(32).dp),
        largeIncreased = RoundedCornerShape((r * 1.10f).roundToInt().coerceAtMost(28).dp),
        extraLargeIncreased = RoundedCornerShape((r * 1.35f).roundToInt().coerceAtMost(36).dp),
        extraExtraLarge = RoundedCornerShape((r * 1.65f).roundToInt().coerceAtMost(44).dp)
    )
}

internal fun fontFamilyForStyle(style: ThemeFontStyleOption): FontFamily = when (style) {
    ThemeFontStyleOption.SYSTEM -> FontFamily.Default
    ThemeFontStyleOption.SANS -> FontFamily.SansSerif
    ThemeFontStyleOption.SERIF -> FontFamily.Serif
    ThemeFontStyleOption.MONO -> FontFamily.Monospace
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun buildLauncherTypography(fontStyle: ThemeFontStyleOption): Typography {
    val family = fontFamilyForStyle(fontStyle)
    val displayLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Light,
        fontSize = 56.sp,
        lineHeight = 62.sp,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = "tnum"
    )
    val displayMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    )
    val displaySmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.4).sp
    )
    val headlineLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.4).sp
    )
    val headlineMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.35).sp
    )
    val headlineSmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.35).sp
    )
    val titleLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.25).sp
    )
    val titleMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp
    )
    val titleSmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp
    )
    val bodyLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp
    )
    val bodyMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.5.sp,
        letterSpacing = 0.1.sp
    )
    val bodySmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.15.sp
    )
    val labelLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    )
    val labelMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    )
    val labelSmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp
    )
    return Typography(
        displayLarge = displayLarge,
        displayMedium = displayMedium,
        displaySmall = displaySmall,
        headlineLarge = headlineLarge,
        headlineMedium = headlineMedium,
        headlineSmall = headlineSmall,
        titleLarge = titleLarge,
        titleMedium = titleMedium,
        titleSmall = titleSmall,
        bodyLarge = bodyLarge,
        bodyMedium = bodyMedium,
        bodySmall = bodySmall,
        labelLarge = labelLarge,
        labelMedium = labelMedium,
        labelSmall = labelSmall,
        displayLargeEmphasized = displayLarge.copy(fontWeight = FontWeight.Medium),
        displayMediumEmphasized = displayMedium.copy(fontWeight = FontWeight.SemiBold),
        displaySmallEmphasized = displaySmall.copy(fontWeight = FontWeight.SemiBold),
        headlineLargeEmphasized = headlineLarge.copy(fontWeight = FontWeight.Bold),
        headlineMediumEmphasized = headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmallEmphasized = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLargeEmphasized = titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMediumEmphasized = titleMedium.copy(fontWeight = FontWeight.Bold),
        titleSmallEmphasized = titleSmall.copy(fontWeight = FontWeight.SemiBold),
        bodyLargeEmphasized = bodyLarge.copy(fontWeight = FontWeight.Medium),
        bodyMediumEmphasized = bodyMedium.copy(fontWeight = FontWeight.Medium),
        bodySmallEmphasized = bodySmall.copy(fontWeight = FontWeight.Medium),
        labelLargeEmphasized = labelLarge.copy(fontWeight = FontWeight.Bold),
        labelMediumEmphasized = labelMedium.copy(fontWeight = FontWeight.Bold),
        labelSmallEmphasized = labelSmall.copy(fontWeight = FontWeight.Bold)
    )
}

private data class TonalSeeds(
    val primary: Color,
    val secondaryOverride: Color? = null,
    val tertiaryOverride: Color? = null,
    val neutralTint: Color = primary,
    val isMonochrome: Boolean = false
)

private val DefaultDarkSeeds = TonalSeeds(
    primary = Color(0xFF5B9BFF),
    neutralTint = Color(0xFF6B84A8)
)

private val DefaultLightSeeds = TonalSeeds(
    primary = Color(0xFF2563EB),
    neutralTint = Color(0xFF5D708A)
)

private fun readWallpaperColors(context: Context): WallpaperColors? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
    return runCatching {
        WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
    }.getOrNull()
}

private fun extractWallpaperSwatchList(wallpaperColors: WallpaperColors?): List<Color> {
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

private fun doesWallpaperSupportDarkText(wallpaperColors: WallpaperColors?): Boolean {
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

private fun mergeWallpaperSwatches(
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
    systemSwatches.firstOrNull()?.let { addIfDistinct(it) }
    quantizedSwatches.forEach { addIfDistinct(it) }
    systemSwatches.drop(1).forEach { addIfDistinct(it) }
    return merged
}

@SuppressLint("MissingPermission")
private suspend fun extractQuantizedWallpaperSwatches(context: Context): List<Color> =
    withContext(Dispatchers.IO) {
        if (!WallpaperBlurRepository.hasWallpaperReadAccess(context)) {
            return@withContext emptyList()
        }
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            if (wm.wallpaperInfo != null) return@runCatching emptyList()
            val drawable = wm.drawable ?: return@runCatching emptyList()
            val sampleSize = 64
            val bmp = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, sampleSize, sampleSize)
                drawable.draw(canvas)
                val pixels = IntArray(sampleSize * sampleSize)
                bmp.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
                val quantized = QuantizerCelebi.quantize(pixels, 32)
                if (quantized.isEmpty()) {
                    emptyList()
                } else {
                    Score.score(
                        colorsToPopulation = quantized,
                        desired = ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT
                    ).map { argb -> Color(argb or (0xFF shl 24)) }
                }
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

private fun resolveSeedsForConfig(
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
            background = neutralRamp.tone(96),
            surface = neutralRamp.tone(97),
            surfaceDim = neutralRamp.tone(90),
            surfaceBright = neutralRamp.tone(99),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = neutralRamp.tone(95),
            surfaceContainer = neutralRamp.tone(93),
            surfaceContainerHigh = neutralRamp.tone(90),
            surfaceContainerHighest = neutralRamp.tone(86),
            surfaceVariant = neutralRamp.tone(90)
        )
    }
}

/**
 * Generates a complete Material 3 [ColorScheme] via MaterialKolor's HCT [PaletteStyle] engine
 * (or [PaletteStyle.Monochrome] for neutral palettes), with optional [ThemeSurfaceTintOption] tuning.
 */
private fun buildTonalColorScheme(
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

private fun tuneDynamicColorScheme(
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
            surfaceVariant = tuned.surfaceContainerHigh,
            primaryContainer = ColorMath.mixOklab(Color(0xFF0E1117), base.primary, 0.28f),
            secondaryContainer = ColorMath.mixOklab(Color(0xFF0E1117), base.secondary, 0.26f),
            tertiaryContainer = ColorMath.mixOklab(Color(0xFF0E1117), base.tertiary, 0.26f)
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
    val adjPrimary = ColorMath.ensureContrast(surfaceAdjusted.primary, surfaceAdjusted.surfaceContainer, minRatio, preferLighter = isDark)
    val adjPrimaryCont = if (isAmoled && isDark) {
        ColorMath.mixOklab(Color(0xFF0E1117), adjPrimary, 0.28f)
    } else {
        surfaceAdjusted.primaryContainer
    }
    val adjOnPrimaryCont = ColorMath.ensureContrast(
        surfaceAdjusted.onPrimaryContainer,
        adjPrimaryCont,
        minRatio,
        preferLighter = isDark
    )
    val adjSecondary = ColorMath.ensureContrast(surfaceAdjusted.secondary, surfaceAdjusted.surfaceContainer, minRatio, preferLighter = isDark)
    val adjSecondaryCont = if (isAmoled && isDark) {
        ColorMath.mixOklab(Color(0xFF0E1117), adjSecondary, 0.26f)
    } else {
        surfaceAdjusted.secondaryContainer
    }
    val adjOnSecondaryCont = ColorMath.ensureContrast(
        surfaceAdjusted.onSecondaryContainer,
        adjSecondaryCont,
        minRatio,
        preferLighter = isDark
    )
    val adjTertiary = ColorMath.ensureContrast(surfaceAdjusted.tertiary, surfaceAdjusted.surfaceContainer, minRatio, preferLighter = isDark)
    val adjTertiaryCont = if (isAmoled && isDark) {
        ColorMath.mixOklab(Color(0xFF0E1117), adjTertiary, 0.26f)
    } else {
        surfaceAdjusted.tertiaryContainer
    }
    val adjOnTertiaryCont = ColorMath.ensureContrast(
        surfaceAdjusted.onTertiaryContainer,
        adjTertiaryCont,
        minRatio,
        preferLighter = isDark
    )
    val adjError = ColorMath.ensureContrast(surfaceAdjusted.error, surfaceAdjusted.surfaceContainer, minRatio, preferLighter = isDark)
    val adjErrorCont = if (isAmoled && isDark) {
        ColorMath.mixOklab(Color(0xFF0E1117), adjError, 0.28f)
    } else {
        surfaceAdjusted.errorContainer
    }
    val adjOnErrorCont = ColorMath.ensureContrast(
        surfaceAdjusted.onErrorContainer,
        adjErrorCont,
        minRatio,
        preferLighter = isDark
    )
    return surfaceAdjusted.copy(
        primary = adjPrimary,
        onPrimary = ColorMath.bestOnColor(adjPrimary),
        primaryContainer = adjPrimaryCont,
        onPrimaryContainer = adjOnPrimaryCont,
        secondary = adjSecondary,
        onSecondary = ColorMath.bestOnColor(adjSecondary),
        secondaryContainer = adjSecondaryCont,
        onSecondaryContainer = adjOnSecondaryCont,
        tertiary = adjTertiary,
        onTertiary = ColorMath.bestOnColor(adjTertiary),
        tertiaryContainer = adjTertiaryCont,
        onTertiaryContainer = adjOnTertiaryCont,
        error = adjError,
        onError = ColorMath.bestOnColor(adjError),
        errorContainer = adjErrorCont,
        onErrorContainer = adjOnErrorCont,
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
    if (clamped == 0 && minAlpha == 0f) return 0f
    val factor = clamped / ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT.toFloat()
    return (baseAlpha * factor).coerceIn(minAlpha, 1f)
}

private fun buildPaletteFromColorScheme(
    scheme: ColorScheme,
    isDark: Boolean,
    isAmoled: Boolean,
    isTransparentTheme: Boolean = false,
    homeUsesDarkText: Boolean,
    surfaceOpacityPercent: Int,
    contrast: ThemeContrastOption = ThemeContrastOption.STANDARD,
    surfaceTint: ThemeSurfaceTintOption = ThemeSurfaceTintOption.SUBTLE,
    preferWallpaperGlassTint: Boolean = true,
    selectedWallpaperSwatchIndex: Int = 0,
    extractedWallpaperColors: List<Color>
): LauncherPalette {
    val contrastBoost = when (contrast) {
        ThemeContrastOption.STANDARD -> 0f
        ThemeContrastOption.MEDIUM -> 0.08f
        ThemeContrastOption.HIGH -> 0.16f
    }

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
        // Smooth perceptually balanced frost curve so 0% is ultra-clear and 100% stays luminous glass
        val easedFrost = ColorMath.smoothstep(rawFrost) * 0.78f + rawFrost * 0.22f
        fun glassAlpha(minA: Float, maxA: Float): Float =
            (minA + (maxA - minA) * easedFrost + contrastBoost * 0.65f).coerceIn(0f, 0.92f)

        val drawerGlassAlpha = if (isDark) glassAlpha(0.28f, 0.72f) else glassAlpha(0.38f, 0.78f)
        val dialogGlassAlpha = if (isDark) glassAlpha(0.46f, 0.84f) else glassAlpha(0.56f, 0.88f)
        val cardElevGlassAlpha = if (isDark) glassAlpha(0.22f, 0.58f) else glassAlpha(0.34f, 0.70f)
        val cardSubtleGlassAlpha = if (isDark) glassAlpha(0.14f, 0.42f) else glassAlpha(0.24f, 0.54f)
        val folderGlassAlpha = if (isDark) glassAlpha(0.18f, 0.48f) else glassAlpha(0.28f, 0.58f)
        val pillGlassAlpha = if (isDark) glassAlpha(0.30f, 0.66f) else glassAlpha(0.42f, 0.76f)

        val effectiveBackdrop = ColorMath.compositeOver(
            glassAnchor.copy(alpha = cardElevGlassAlpha.coerceAtLeast(0.42f)),
            if (isDark) (if (isAmoled) Color(0xFF090B10) else Color(0xFF1A202C)) else Color(0xFFDCE3EE)
        )
        val minAccent = when (contrast) {
            ThemeContrastOption.STANDARD -> 4.5f
            ThemeContrastOption.MEDIUM -> 5.6f
            ThemeContrastOption.HIGH -> 7.0f
        }
        val primary = ColorMath.ensureContrast(scheme.primary, effectiveBackdrop, minAccent, preferLighter = isDark)
        val secondary = ColorMath.ensureContrast(scheme.secondary, effectiveBackdrop, minAccent, preferLighter = isDark)
        val tertiary = ColorMath.ensureContrast(scheme.tertiary, effectiveBackdrop, minAccent, preferLighter = isDark)

        val primaryCont = if (isDark) {
            ColorMath.mixOklab(glassAnchor, primary, 0.34f).copy(alpha = glassAlpha(0.46f, 0.82f))
        } else {
            ColorMath.mixOklab(Color.White, primary, 0.20f).copy(alpha = glassAlpha(0.60f, 0.88f))
        }
        val primaryContOpaque = ColorMath.compositeOver(primaryCont, effectiveBackdrop)
        val onPrimaryCont = ColorMath.ensureContrast(
            foreground = if (isDark) ColorMath.mixOklab(primary, Color.White, 0.76f) else ColorMath.mixOklab(primary, Color(0xFF0A0F1A), 0.52f),
            background = primaryContOpaque,
            minRatio = minAccent,
            preferLighter = isDark
        )

        val textPrimary = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0B1120)
        val textSecondary = if (isDark) {
            Color(0xFFE5ECF6).copy(alpha = (0.90f + contrastBoost * 0.5f).coerceAtMost(1f))
        } else {
            Color(0xFF1E293B).copy(alpha = (0.92f + contrastBoost * 0.4f).coerceAtMost(1f))
        }
        val textMuted = if (isDark) {
            Color(0xFFCBD5E1).copy(alpha = (0.82f + contrastBoost * 0.7f).coerceAtMost(0.96f))
        } else {
            Color(0xFF334155).copy(alpha = (0.82f + contrastBoost * 0.7f).coerceAtMost(0.96f))
        }
        val textHint = if (isDark) {
            Color(0xFF94A3B8).copy(alpha = (0.76f + contrastBoost * 0.7f).coerceAtMost(0.92f))
        } else {
            Color(0xFF475569).copy(alpha = (0.74f + contrastBoost * 0.7f).coerceAtMost(0.90f))
        }

        val specularTop = if (isDark) {
            val baseSheen = if (isAmoled) 0.08f else 0.14f
            ColorMath.mixOklab(Color.White, primary, 0.14f).copy(alpha = (baseSheen + contrastBoost * 0.25f).coerceAtMost(0.24f))
        } else {
            Color.White.copy(alpha = (0.48f + contrastBoost * 0.25f).coerceAtMost(0.64f))
        }
        val specularBottom = if (isDark) {
            ColorMath.mixOklab(glassAnchor, Color.Black, 0.24f).copy(alpha = 0.18f)
        } else {
            ColorMath.mixOklab(glassAnchor, primary, 0.08f).copy(alpha = 0.10f)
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

        val secondaryCont = if (isDark) {
            ColorMath.mixOklab(glassAnchor, secondary, 0.32f).copy(alpha = glassAlpha(0.46f, 0.82f))
        } else {
            ColorMath.mixOklab(Color.White, secondary, 0.19f).copy(alpha = glassAlpha(0.60f, 0.88f))
        }
        val secondaryContOpaque = ColorMath.compositeOver(secondaryCont, effectiveBackdrop)
        val onSecondaryCont = ColorMath.ensureContrast(
            foreground = if (isDark) ColorMath.mixOklab(secondary, Color.White, 0.76f) else ColorMath.mixOklab(secondary, Color(0xFF0A0F1A), 0.52f),
            background = secondaryContOpaque,
            minRatio = minAccent,
            preferLighter = isDark
        )
        val tertiaryCont = if (isDark) {
            ColorMath.mixOklab(glassAnchor, tertiary, 0.32f).copy(alpha = glassAlpha(0.46f, 0.82f))
        } else {
            ColorMath.mixOklab(Color.White, tertiary, 0.19f).copy(alpha = glassAlpha(0.60f, 0.88f))
        }
        val tertiaryContOpaque = ColorMath.compositeOver(tertiaryCont, effectiveBackdrop)
        val onTertiaryCont = ColorMath.ensureContrast(
            foreground = if (isDark) ColorMath.mixOklab(tertiary, Color.White, 0.76f) else ColorMath.mixOklab(tertiary, Color(0xFF0A0F1A), 0.52f),
            background = tertiaryContOpaque,
            minRatio = minAccent,
            preferLighter = isDark
        )
        val semanticGlassAlpha = if (isDark) glassAlpha(0.42f, 0.76f) else glassAlpha(0.56f, 0.84f)
        val dangerColor = ColorMath.ensureContrast(scheme.error, effectiveBackdrop, minAccent, preferLighter = isDark)
        val errorCont = if (isDark) {
            ColorMath.mixOklab(glassAnchor, dangerColor, 0.32f).copy(alpha = semanticGlassAlpha)
        } else {
            ColorMath.mixOklab(Color.White, dangerColor, 0.20f).copy(alpha = semanticGlassAlpha)
        }
        val errorContOpaque = ColorMath.compositeOver(errorCont, effectiveBackdrop)
        val onErrorCont = ColorMath.ensureContrast(
            foreground = if (isDark) ColorMath.mixOklab(dangerColor, Color.White, 0.76f) else ColorMath.mixOklab(dangerColor, Color(0xFF0A0F1A), 0.52f),
            background = errorContOpaque,
            minRatio = minAccent,
            preferLighter = isDark
        )
        val warningRoles = buildHarmonizedSemanticRoles(
            baseSeed = SemanticWarningSeed,
            harmonizeWith = primary,
            isDark = isDark,
            isTransparent = true,
            glassAnchor = glassAnchor,
            containerAlpha = semanticGlassAlpha,
            backdrop = effectiveBackdrop,
            minRatio = minAccent
        )
        val successRoles = buildHarmonizedSemanticRoles(
            baseSeed = SemanticSuccessSeed,
            harmonizeWith = primary,
            isDark = isDark,
            isTransparent = true,
            glassAnchor = glassAnchor,
            containerAlpha = semanticGlassAlpha,
            backdrop = effectiveBackdrop,
            minRatio = minAccent
        )
        return LauncherPalette(
            isDark = isDark,
            isTransparentTheme = true,
            homeUsesDarkText = homeUsesDarkText,
            extractedWallpaperColors = extractedWallpaperColors,
            primary = primary,
            onPrimary = ColorMath.bestOnColor(primary),
            primaryContainer = primaryCont,
            onPrimaryContainer = onPrimaryCont,
            secondary = secondary,
            onSecondary = ColorMath.bestOnColor(secondary),
            secondaryContainer = secondaryCont,
            onSecondaryContainer = onSecondaryCont,
            tertiary = tertiary,
            onTertiary = ColorMath.bestOnColor(tertiary),
            tertiaryContainer = tertiaryCont,
            onTertiaryContainer = onTertiaryCont,
            danger = dangerColor,
            onDanger = ColorMath.bestOnColor(dangerColor),
            dangerContainer = Color(0xE0DC2626),
            errorContainer = errorCont,
            onErrorContainer = onErrorCont,
            warning = warningRoles.main,
            onWarning = warningRoles.onMain,
            warningContainer = warningRoles.container,
            onWarningContainer = warningRoles.onContainer,
            success = successRoles.main,
            onSuccess = successRoles.onMain,
            successContainer = successRoles.container,
            onSuccessContainer = successRoles.onContainer,
            scrimOverlayLight = if (isDark) Color(0x42000000) else Color(0x280F172A),
            homeScrimTop = when {
                isDark -> Color(0x52000000)
                homeUsesDarkText -> Color(0x22FFFFFF)
                else -> Color(0x36000000)
            },
            homeScrimCenter = when {
                isDark -> Color(0x16000000)
                homeUsesDarkText -> Color(0x06FFFFFF)
                else -> Color(0x10000000)
            },
            homeScrimBottom = when {
                isDark -> Color(0x48000000)
                homeUsesDarkText -> Color(0x1CFFFFFF)
                else -> Color(0x2E000000)
            },
            drawerBackground = glassAnchor.copy(alpha = drawerGlassAlpha),
            dialogSurface = glassAnchor.copy(alpha = dialogGlassAlpha),
            cardSurface = Color.Transparent,
            cardSurfaceElevated = glassAnchor.copy(alpha = cardElevGlassAlpha),
            cardSurfaceSubtle = glassAnchor.copy(alpha = cardSubtleGlassAlpha),
            mediaRowSurface = ColorMath.mixOklab(glassAnchor, primary, if (isDark) 0.16f else 0.11f)
                .copy(alpha = (cardElevGlassAlpha + 0.10f).coerceAtMost(0.86f)),
            outgoingBubbleSurface = primaryCont.copy(alpha = (cardElevGlassAlpha + 0.24f).coerceIn(0.66f, 0.92f)),
            outgoingBubbleBorder = primary.copy(alpha = (0.50f + contrastBoost).coerceAtMost(0.85f)),
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            textMuted = textMuted,
            textHint = textHint,
            homeTextPrimary = if (!isDark && homeUsesDarkText) Color(0xFF0B1120) else Color.White,
            homeTextMuted = if (!isDark && homeUsesDarkText) Color(0xA60B1120) else Color(0xC2FFFFFF),
            homeTextShadow = if (!isDark && homeUsesDarkText) Color(0x66FFFFFF) else Color(0xB8000000),
            homeDotActive = if (!isDark && homeUsesDarkText) Color(0xFF0B1120) else Color.White,
            homeDotInactive = if (!isDark && homeUsesDarkText) Color(0x520B1120) else Color(0x6EFFFFFF),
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
            glassRimBottom = rimBottom
        )
    }

    // Refined tonal non-transparent surfaces derived directly from M3 tonal container roles
    val surfaceBase = if (isAmoled) Color.Black else scheme.surface
    val surfaceElev = if (isAmoled) scheme.surfaceContainer else if (isDark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val surfaceSubtle = if (isAmoled) scheme.surfaceContainerLow else scheme.surfaceContainer
    val onSurf = scheme.onSurface

    val cardAlpha = scaleSurfaceAlpha(if (isAmoled) 0.86f else if (isDark) 0.78f else 0.90f, surfaceOpacityPercent, minAlpha = 0f)
    val elevAlpha = scaleSurfaceAlpha(if (isAmoled) 0.92f else if (isDark) 0.88f else 0.96f, surfaceOpacityPercent, minAlpha = 0.28f)
    val subtleAlpha = scaleSurfaceAlpha(if (isAmoled) 0.82f else if (isDark) 0.66f else 0.86f, surfaceOpacityPercent, minAlpha = 0.22f)
    val drawerAlpha = scaleSurfaceAlpha(if (isAmoled) 0.97f else if (isDark) 0.93f else 0.95f, surfaceOpacityPercent, minAlpha = 0.64f)
    val dialogAlpha = scaleSurfaceAlpha(if (isAmoled) 0.99f else if (isDark) 0.97f else 0.99f, surfaceOpacityPercent, minAlpha = 0.88f)
    val folderAlpha = scaleSurfaceAlpha(if (isAmoled) 0.76f else if (isDark) 0.60f else 0.84f, surfaceOpacityPercent, minAlpha = 0.20f)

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

    val tonalSuccessMinRatio = when (contrast) {
        ThemeContrastOption.STANDARD -> 4.5f
        ThemeContrastOption.MEDIUM -> 5.6f
        ThemeContrastOption.HIGH -> 7.0f
    }
    val semanticTonalAlpha = if (isDark) 0.88f else 1f
    val tonalWarningRoles = buildHarmonizedSemanticRoles(
        baseSeed = SemanticWarningSeed,
        harmonizeWith = scheme.primary,
        isDark = isDark,
        isTransparent = false,
        glassAnchor = surfaceElev,
        containerAlpha = semanticTonalAlpha,
        backdrop = surfaceElev,
        minRatio = tonalSuccessMinRatio
    )
    val tonalSuccessRoles = buildHarmonizedSemanticRoles(
        baseSeed = SemanticSuccessSeed,
        harmonizeWith = scheme.primary,
        isDark = isDark,
        isTransparent = false,
        glassAnchor = surfaceElev,
        containerAlpha = semanticTonalAlpha,
        backdrop = surfaceElev,
        minRatio = tonalSuccessMinRatio
    )
    return LauncherPalette(
        isDark = isDark,
        isTransparentTheme = false,
        homeUsesDarkText = homeUsesDarkText,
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
        dangerContainer = Color(0xE0DC2626),
        errorContainer = if (isDark) scheme.errorContainer.copy(alpha = 0.88f) else scheme.errorContainer,
        onErrorContainer = scheme.onErrorContainer,
        warning = tonalWarningRoles.main,
        onWarning = tonalWarningRoles.onMain,
        warningContainer = tonalWarningRoles.container,
        onWarningContainer = tonalWarningRoles.onContainer,
        success = tonalSuccessRoles.main,
        onSuccess = tonalSuccessRoles.onMain,
        successContainer = tonalSuccessRoles.container,
        onSuccessContainer = tonalSuccessRoles.onContainer,
        scrimOverlayLight = if (isDark) Color(0x5A000000) else Color(0x420F172A),
        homeScrimTop = when {
            isDark -> Color(0x52000000)
            homeUsesDarkText -> Color(0x22FFFFFF)
            else -> Color(0x36000000)
        },
        homeScrimCenter = when {
            isDark -> Color(0x16000000)
            homeUsesDarkText -> Color(0x06FFFFFF)
            else -> Color(0x10000000)
        },
        homeScrimBottom = when {
            isDark -> Color(0x48000000)
            homeUsesDarkText -> Color(0x1CFFFFFF)
            else -> Color(0x2E000000)
        },
        drawerBackground = surfaceBase.copy(alpha = drawerAlpha),
        dialogSurface = surfaceBase.copy(alpha = dialogAlpha),
        cardSurface = surfaceBase.copy(alpha = cardAlpha),
        cardSurfaceElevated = surfaceElev.copy(alpha = elevAlpha),
        cardSurfaceSubtle = surfaceSubtle.copy(alpha = subtleAlpha),
        mediaRowSurface = mediaBase.copy(alpha = elevAlpha),
        outgoingBubbleSurface = scheme.primaryContainer.copy(alpha = if (isDark) 0.84f else 0.95f),
        outgoingBubbleBorder = scheme.primary.copy(alpha = (0.48f + contrastBoost).coerceAtMost(0.82f)),
        textPrimary = onSurf,
        textSecondary = scheme.onSurfaceVariant.copy(alpha = (0.94f + contrastBoost * 0.3f).coerceAtMost(1f)),
        textMuted = scheme.onSurfaceVariant.copy(alpha = (0.76f + contrastBoost * 0.8f).coerceAtMost(0.95f)),
        textHint = onSurf.copy(alpha = (0.50f + contrastBoost * 0.85f).coerceAtMost(0.74f)),
        homeTextPrimary = if (!isDark && homeUsesDarkText) Color(0xFF0B1120) else Color.White,
        homeTextMuted = if (!isDark && homeUsesDarkText) Color(0xA60B1120) else Color(0xC2FFFFFF),
        homeTextShadow = if (!isDark && homeUsesDarkText) Color(0x66FFFFFF) else Color(0xB8000000),
        homeDotActive = if (!isDark && homeUsesDarkText) Color(0xFF0B1120) else Color.White,
        homeDotInactive = if (!isDark && homeUsesDarkText) Color(0x520B1120) else Color(0x6EFFFFFF),
        borderSubtle = onSurf.copy(alpha = borderSubtleAlpha),
        borderStrong = onSurf.copy(alpha = borderStrongAlpha),
        divider = onSurf.copy(alpha = dividerAlpha),
        folderIconSurface = surfaceBase.copy(alpha = folderAlpha),
        folderIconBorder = onSurf.copy(alpha = (borderSubtleAlpha + 0.12f).coerceAtMost(0.54f)),
        pillBackground = scheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f),
        contrastLevel = contrast
    )
}

val LocalLauncherCornerRadiusDp = staticCompositionLocalOf { NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP }
val LocalLauncherIconShape = staticCompositionLocalOf { IconShapeOption.SYSTEM }

val LocalLauncherPalette = staticCompositionLocalOf {
    val defaultScheme = buildTonalColorScheme(
        seeds = DefaultDarkSeeds,
        isDark = true,
        isAmoled = false,
        contrast = ThemeContrastOption.STANDARD
    )
    buildPaletteFromColorScheme(
        scheme = defaultScheme,
        isDark = true,
        isAmoled = false,
        homeUsesDarkText = false,
        surfaceOpacityPercent = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
        contrast = ThemeContrastOption.STANDARD,
        extractedWallpaperColors = emptyList()
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MinimalLauncherTheme(
    themeMode: ThemeModeOption = ThemeModeOption.DARK,
    transparentSurfaces: Boolean = false,
    useAmoledInSystemDark: Boolean = false,
    themeAccent: ThemeAccentOption = ThemeAccentOption.COBALT,
    themeSchemeStyle: ThemeSchemeStyleOption = ThemeSchemeStyleOption.TONAL_SPOT,
    customAccentColorArgb: Int = ThemeAppearanceConfig.DEFAULT_CUSTOM_ACCENT_COLOR_ARGB,
    wallpaperSwatchIndex: Int = 0,
    themeContrast: ThemeContrastOption = ThemeContrastOption.STANDARD,
    themeSurfaceTint: ThemeSurfaceTintOption = ThemeSurfaceTintOption.SUBTLE,
    themeMotionStyle: ThemeMotionStyleOption = ThemeMotionStyleOption.EXPRESSIVE,
    themeFontStyle: ThemeFontStyleOption = ThemeFontStyleOption.SYSTEM,
    surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    widgetBlurEnabled: Boolean = false,
    widgetBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP,
    widgetBlurVibrancyPercent: Int = ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT,
    widgetBlurGrainEnabled: Boolean = true,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    themeRefreshTick: Int = 0,
    resumeTick: Int = 0,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val containerSize = LocalWindowInfo.current.containerSize
    val systemDark = isSystemInDarkTheme()
    var wallpaperTick by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            val listener = WallpaperManager.OnColorsChangedListener { _, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    WallpaperBlurRepository.invalidateCache()
                    wallpaperTick++
                }
            }
            if (wm != null) {
                runCatching {
                    wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
                }
            }
            onDispose {
                if (wm != null) {
                    runCatching { wm.removeOnColorsChangedListener(listener) }
                }
            }
        } else {
            onDispose {}
        }
    }

    val isTransparentTheme = transparentSurfaces
    val wallpaperColors = remember(context, wallpaperTick, themeRefreshTick) {
        readWallpaperColors(context)
    }
    val systemWallpaperSwatches = remember(wallpaperColors) {
        extractWallpaperSwatchList(wallpaperColors)
    }
    var quantizedWallpaperSwatches by remember { mutableStateOf<List<Color>>(emptyList()) }
    LaunchedEffect(context, wallpaperTick, themeRefreshTick, resumeTick) {
        quantizedWallpaperSwatches = extractQuantizedWallpaperSwatches(context)
    }
    val extractedSwatches = remember(systemWallpaperSwatches, quantizedWallpaperSwatches) {
        mergeWallpaperSwatches(
            systemSwatches = systemWallpaperSwatches,
            quantizedSwatches = quantizedWallpaperSwatches
        )
    }
    val wallpaperIsBright = remember(wallpaperColors) {
        doesWallpaperSupportDarkText(wallpaperColors)
    }
    val isDark = when (themeMode) {
        ThemeModeOption.DARK -> true
        ThemeModeOption.LIGHT -> false
        ThemeModeOption.SYSTEM -> systemDark
    }
    val isAmoled = isDark && useAmoledInSystemDark
    val homeUsesDarkText = remember(isDark, wallpaperIsBright) {
        !isDark && wallpaperIsBright
    }

    val colorScheme = remember(
        isDark,
        isAmoled,
        isTransparentTheme,
        themeAccent,
        themeSchemeStyle,
        customAccentColorArgb,
        wallpaperSwatchIndex,
        themeContrast,
        themeSurfaceTint,
        wallpaperTick,
        themeRefreshTick,
        extractedSwatches
    ) {
        if (
            themeAccent == ThemeAccentOption.MATERIAL_YOU &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            val dynamicBase = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (themeSchemeStyle == ThemeSchemeStyleOption.TONAL_SPOT) {
                tuneDynamicColorScheme(
                    base = dynamicBase,
                    isDark = isDark,
                    isAmoled = isAmoled,
                    contrast = themeContrast,
                    surfaceTint = themeSurfaceTint
                )
            } else {
                val dynamicSeeds = TonalSeeds(
                    primary = dynamicBase.primary,
                    secondaryOverride = dynamicBase.secondary,
                    tertiaryOverride = dynamicBase.tertiary,
                    neutralTint = dynamicBase.primary,
                    isMonochrome = ColorMath.toOklch(dynamicBase.primary).c < 0.02f
                )
                buildTonalColorScheme(
                    seeds = dynamicSeeds,
                    isDark = isDark,
                    isAmoled = isAmoled,
                    contrast = themeContrast,
                    surfaceTint = themeSurfaceTint,
                    schemeStyle = themeSchemeStyle
                )
            }
        } else {
            val seeds = resolveSeedsForConfig(
                accent = themeAccent,
                customAccentColorArgb = customAccentColorArgb,
                wallpaperSwatchIndex = wallpaperSwatchIndex,
                isTransparentMode = isTransparentTheme,
                isDark = isDark,
                wallpaperSwatches = extractedSwatches
            )
            buildTonalColorScheme(
                seeds = seeds,
                isDark = isDark,
                isAmoled = isAmoled,
                contrast = themeContrast,
                surfaceTint = themeSurfaceTint,
                schemeStyle = themeSchemeStyle
            )
        }
    }

    val preferWallpaperGlassTint = themeAccent == ThemeAccentOption.WALLPAPER
    val palette = remember(
        colorScheme,
        isDark,
        isAmoled,
        isTransparentTheme,
        homeUsesDarkText,
        surfaceOpacityPercent,
        themeContrast,
        themeSurfaceTint,
        preferWallpaperGlassTint,
        wallpaperSwatchIndex,
        extractedSwatches
    ) {
        buildPaletteFromColorScheme(
            scheme = colorScheme,
            isDark = isDark,
            isAmoled = isAmoled,
            isTransparentTheme = isTransparentTheme,
            homeUsesDarkText = homeUsesDarkText,
            surfaceOpacityPercent = surfaceOpacityPercent,
            contrast = themeContrast,
            surfaceTint = themeSurfaceTint,
            preferWallpaperGlassTint = preferWallpaperGlassTint,
            selectedWallpaperSwatchIndex = wallpaperSwatchIndex,
            extractedWallpaperColors = extractedSwatches
        )
    }

    val systemReducedMotion = remember(context, resumeTick, themeRefreshTick) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val activeMotionScheme = remember(themeMotionStyle, systemReducedMotion) {
        if (systemReducedMotion || themeMotionStyle == ThemeMotionStyleOption.STANDARD) {
            MotionScheme.standard()
        } else {
            MotionScheme.expressive()
        }
    }

    val blurCrossfade = remember { Animatable(1f) }
    val blurRenderState = remember {
        WallpaperBlurRenderState(progressProvider = { blurCrossfade.value })
    }
    var widgetBlurStatus by remember {
        mutableStateOf(if (widgetBlurEnabled) WallpaperBlurStatus.UNAVAILABLE else WallpaperBlurStatus.DISABLED)
    }
    LaunchedEffect(
        widgetBlurEnabled,
        if (widgetBlurEnabled) widgetBlurRadiusDp else 0,
        if (widgetBlurEnabled) widgetBlurVibrancyPercent else 0,
        if (widgetBlurEnabled) widgetBlurGrainEnabled else false,
        if (widgetBlurEnabled) wallpaperTick else 0,
        if (widgetBlurEnabled) themeRefreshTick else 0,
        if (widgetBlurEnabled) resumeTick else 0,
        if (widgetBlurEnabled) containerSize.width else 0,
        if (widgetBlurEnabled) containerSize.height else 0
    ) {
        if (!widgetBlurEnabled) {
            blurRenderState.isEnabled = false
            blurRenderState.grainEnabled = false
            blurRenderState.previous = null
            blurRenderState.current = null
            blurCrossfade.snapTo(1f)
            WallpaperBlurRepository.invalidateCache()
            widgetBlurStatus = WallpaperBlurStatus.DISABLED
            return@LaunchedEffect
        }
        if (blurRenderState.current != null) {
            delay(80L)
        }
        val (loaded, status) = WallpaperBlurRepository.loadBlurredWallpaper(
            context = context,
            enabled = true,
            blurRadiusDp = widgetBlurRadiusDp,
            vibrancyPercent = widgetBlurVibrancyPercent,
            grainEnabled = widgetBlurGrainEnabled,
            wallpaperVersionKey = wallpaperTick
        )
        widgetBlurStatus = status
        val oldBackdrop = blurRenderState.current
        if (loaded == null) {
            blurRenderState.isEnabled = false
            blurRenderState.grainEnabled = false
            blurRenderState.previous = null
            blurRenderState.current = null
            blurCrossfade.snapTo(1f)
            return@LaunchedEffect
        }
        blurRenderState.isEnabled = true
        blurRenderState.grainEnabled = widgetBlurGrainEnabled
        if (oldBackdrop === loaded && blurRenderState.previous == null) {
            return@LaunchedEffect
        }
        if (oldBackdrop != null && oldBackdrop !== loaded) {
            blurRenderState.previous = oldBackdrop
            blurRenderState.current = loaded
            blurCrossfade.snapTo(0f)
            blurCrossfade.animateTo(
                targetValue = 1f,
                animationSpec = activeMotionScheme.slowEffectsSpec()
            )
            blurRenderState.previous = null
        } else {
            blurRenderState.previous = null
            blurRenderState.current = loaded
            blurCrossfade.snapTo(1f)
        }
    }

    val safeCornerRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val dynamicShapes = remember(safeCornerRadiusDp) { buildLauncherShapes(safeCornerRadiusDp) }
    val dynamicTypography = remember(themeFontStyle) { buildLauncherTypography(themeFontStyle) }
    val rippleConfiguration = remember(palette.primary, palette.isDark, palette.isTransparentTheme) {
        val rippleColor = if (palette.isTransparentTheme && palette.isDark) {
            ColorMath.mixOklab(Color.White, palette.primary, 0.35f)
        } else {
            palette.primary
        }
        RippleConfiguration(color = rippleColor)
    }
    val resolvedColorScheme = remember(colorScheme, palette) {
        if (palette.isTransparentTheme) {
            colorScheme.copy(
                primary = palette.primary,
                onPrimary = palette.onPrimary,
                primaryContainer = palette.primaryContainer,
                onPrimaryContainer = palette.onPrimaryContainer,
                secondary = palette.secondary,
                onSecondary = palette.onSecondary,
                secondaryContainer = palette.secondaryContainer,
                onSecondaryContainer = palette.onSecondaryContainer,
                tertiary = palette.tertiary,
                onTertiary = palette.onTertiary,
                tertiaryContainer = palette.tertiaryContainer,
                onTertiaryContainer = palette.onTertiaryContainer,
                error = palette.danger,
                onError = palette.onDanger,
                errorContainer = palette.errorContainer,
                onErrorContainer = palette.onErrorContainer,
                onSurface = palette.textPrimary,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.borderStrong,
                outlineVariant = palette.borderSubtle
            )
        } else {
            colorScheme
        }
    }

    CompositionLocalProvider(
        LocalLauncherPalette provides palette,
        LocalLauncherCornerRadiusDp provides safeCornerRadiusDp,
        LocalLauncherIconShape provides iconShape,
        LocalRippleConfiguration provides rippleConfiguration,
        LocalWallpaperBlurRenderState provides blurRenderState,
        LocalWallpaperBlurStatus provides widgetBlurStatus
    ) {
        MaterialExpressiveTheme(
            colorScheme = resolvedColorScheme,
            motionScheme = activeMotionScheme,
            shapes = dynamicShapes,
            typography = dynamicTypography,
            content = content
        )
    }
}

/**
 * Applies a layered physical Frosted Glass finish (ambient tinted body + diagonal specular sheen +
 * top-lit luminous rim border) when [LauncherPalette.isTransparentTheme] is active, and crisp
 * tonal surface styling otherwise.
 */
fun Modifier.frostedGlassSurface(
    palette: LauncherPalette,
    shape: Shape,
    surfaceColor: Color = palette.dialogSurface,
    borderWidth: Dp = 1.dp,
    elevatedSheen: Boolean = false
): Modifier {
    val effectiveBorderWidth = if (borderWidth > 0.dp && palette.contrastLevel == ThemeContrastOption.HIGH) {
        maxOf(borderWidth, 1.25.dp)
    } else {
        borderWidth
    }

    if (!palette.isTransparentTheme) {
        return this
            .clip(shape)
            .background(surfaceColor)
            .then(
                if (effectiveBorderWidth > 0.dp) {
                    Modifier.border(effectiveBorderWidth, palette.borderSubtle, shape)
                } else {
                    Modifier
                }
            )
    }

    val sheenBoost = if (elevatedSheen) 1.35f else 1.0f
    val topOverlay = palette.glassSpecularTop.copy(
        alpha = (palette.glassSpecularTop.alpha * sheenBoost).coerceAtMost(0.72f)
    )
    val midBase = surfaceColor
    val bottomTint = ColorMath.mixOklab(
        surfaceColor,
        palette.glassSpecularBottom.copy(alpha = 1f),
        if (palette.isDark) 0.16f else 0.10f
    ).copy(alpha = (surfaceColor.alpha - if (palette.isDark) 0.02f else 0.04f).coerceAtLeast(0.12f))

    val baseFillBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to ColorMath.compositeOver(topOverlay, surfaceColor).copy(
                alpha = (surfaceColor.alpha + if (elevatedSheen) 0.09f else 0.05f).coerceAtMost(0.94f)
            ),
            0.42f to midBase,
            1.0f to bottomTint
        )
    )
    val diagonalGlintBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (palette.isDark) (if (elevatedSheen) 0.09f else 0.05f) else (if (elevatedSheen) 0.24f else 0.14f)),
            Color.Transparent,
            palette.primary.copy(alpha = if (palette.isDark) 0.045f else 0.035f)
        ),
        start = Offset.Zero,
        end = Offset(900f, 1100f)
    )
    val rimBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to palette.glassRimTop.copy(
                alpha = (palette.glassRimTop.alpha * if (elevatedSheen) 1.18f else 1f).coerceAtMost(0.98f)
            ),
            0.35f to palette.glassRimMid,
            1.0f to palette.glassRimBottom
        )
    )

    return this
        .clip(shape)
        .background(baseFillBrush)
        .background(diagonalGlintBrush)
        .then(
            if (effectiveBorderWidth > 0.dp) {
                Modifier.border(effectiveBorderWidth, rimBrush, shape)
            } else {
                Modifier
            }
        )
}
