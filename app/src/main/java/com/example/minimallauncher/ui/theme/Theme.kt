package com.example.minimallauncher.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.minimallauncher.model.BlurConfig
import com.example.minimallauncher.model.FontStyleOption
import com.example.minimallauncher.model.ThemeAccentOption
import com.example.minimallauncher.model.ThemeAppearanceConfig
import com.example.minimallauncher.model.ThemeModeOption
import com.example.minimallauncher.model.WallpaperThemeVariant
import java.io.File

@Immutable
data class LauncherPalette(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val isWallpaperBased: Boolean,
    val homeUsesDarkText: Boolean,
    val frostedGlassEnabled: Boolean,
    val blurRadiusDp: Int,
    // Brand & semantic accents
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val tertiary: Color,
    val danger: Color,
    val dangerContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    // Surfaces & overlays
    val scrimOverlay: Color,
    val scrimOverlayLight: Color,
    val homeScrim: Color,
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
    val systemBarColor: Color,
    // Frosted glass sheen & specular rim tokens
    val glassSheenTop: Color,
    val glassSheenBottom: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    // Text & icons on themed surfaces (Drawer, Dialogs, Notification card, Menus)
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textHint: Color,
    // Text & icons directly over Home wallpaper
    val homeTextPrimary: Color,
    val homeTextSecondary: Color,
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
    val widgetIdleSurface: Color,
    val widgetIdleBorder: Color,
    val pillBackground: Color,
    val pillActiveBackground: Color
)

/**
 * Applies a frosted glass material (translucent base + subtle top specular sheen + directional
 * highlight rim) when [LauncherPalette.frostedGlassEnabled] is active, or falls back to a clean
 * flat surface when disabled.
 */
fun Modifier.frostedGlassSurface(
    palette: LauncherPalette,
    baseColor: Color,
    shape: Shape,
    borderWidth: Dp = 1.dp,
    overrideBorderColor: Color? = null,
    overlayTintColor: Color? = null
): Modifier {
    val clipped = this
        .clip(shape)
        .background(baseColor)
        .then(if (overlayTintColor != null) Modifier.background(overlayTintColor) else Modifier)

    return if (palette.frostedGlassEnabled) {
        val withSheen = clipped.background(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to palette.glassSheenTop,
                    0.38f to Color.Transparent,
                    1.0f to palette.glassSheenBottom
                )
            )
        )
        if (overrideBorderColor != null) {
            withSheen.border(borderWidth, overrideBorderColor, shape)
        } else {
            withSheen.border(
                width = borderWidth,
                brush = Brush.verticalGradient(
                    colors = listOf(palette.glassBorderTop, palette.glassBorderBottom)
                ),
                shape = shape
            )
        }
    } else {
        clipped.border(borderWidth, overrideBorderColor ?: palette.borderSubtle, shape)
    }
}

object CustomFontStorage {
    private const val CUSTOM_FONT_FILENAME = "custom_launcher_font.ttf"

    fun fontFile(context: Context): File = File(context.filesDir, CUSTOM_FONT_FILENAME)

    fun hasCustomFont(context: Context): Boolean {
        val f = fontFile(context)
        return f.exists() && f.length() > 128L
    }

    fun importFontFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        val displayName = queryDisplayName(context, uri)
            ?.takeIf { it.isNotBlank() }
            ?: "Custom Font"
        val tmpFile = File(context.filesDir, "${CUSTOM_FONT_FILENAME}.tmp")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmpFile.outputStream().use { output ->
                    val copied = input.copyTo(output)
                    require(copied in 128L..(16L * 1024L * 1024L)) {
                        "Invalid font file size"
                    }
                }
            } ?: error("Unable to read selected file")

            // Validate typeface before replacing the active custom font
            val parsed = Typeface.createFromFile(tmpFile)
            require(parsed != null) { "Unsupported font file" }

            val target = fontFile(context)
            if (target.exists()) target.delete()
            if (!tmpFile.renameTo(target)) {
                tmpFile.copyTo(target, overwrite = true)
                tmpFile.delete()
            }
            displayName
        } catch (t: Throwable) {
            tmpFile.delete()
            throw t
        }
    }

    fun loadCustomFontFamily(context: Context): FontFamily? {
        val file = fontFile(context)
        if (!file.exists() || file.length() <= 128L) return null
        return runCatching {
            val tf = Typeface.createFromFile(file)
            FontFamily(tf)
        }.getOrNull()
    }

    fun clearCustomFont(context: Context) {
        runCatching { fontFile(context).delete() }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }
}

private val CondensedFontFamily: FontFamily by lazy {
    val name = DeviceFontFamilyName("sans-serif-condensed")
    FontFamily(
        Font(name, FontWeight.Light),
        Font(name, FontWeight.Normal),
        Font(name, FontWeight.Medium),
        Font(name, FontWeight.SemiBold),
        Font(name, FontWeight.Bold)
    )
}

private val CasualFontFamily: FontFamily by lazy {
    val name = DeviceFontFamilyName("casual")
    FontFamily(
        Font(name, FontWeight.Normal),
        Font(name, FontWeight.Medium),
        Font(name, FontWeight.SemiBold),
        Font(name, FontWeight.Bold)
    )
}

fun resolveFontFamily(
    context: Context,
    fontStyle: FontStyleOption
): FontFamily = when (fontStyle) {
    FontStyleOption.SYSTEM -> FontFamily.Default
    FontStyleOption.CONDENSED -> CondensedFontFamily
    FontStyleOption.LIGHT -> FontFamily.SansSerif
    FontStyleOption.SERIF -> FontFamily.Serif
    FontStyleOption.MONO -> FontFamily.Monospace
    FontStyleOption.CASUAL -> CasualFontFamily
    FontStyleOption.CUSTOM -> CustomFontStorage.loadCustomFontFamily(context) ?: FontFamily.Default
}

private fun buildLauncherTypography(
    fontFamily: FontFamily,
    fontStyle: FontStyleOption
): Typography {
    val isLight = fontStyle == FontStyleOption.LIGHT
    val isMono = fontStyle == FontStyleOption.MONO
    val isCondensed = fontStyle == FontStyleOption.CONDENSED

    val displayWeight = if (isLight) FontWeight.ExtraLight else FontWeight.Light
    val headingWeight = if (isLight) FontWeight.Normal else FontWeight.SemiBold
    val subheadingWeight = if (isLight) FontWeight.Normal else FontWeight.Medium
    val labelWeight = if (isLight) FontWeight.Normal else FontWeight.Medium

    val tightDelta = when {
        isMono -> (-0.35f)
        isCondensed -> (-0.15f)
        isLight -> 0.2f
        else -> 0f
    }

    return Typography(
        displayLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = displayWeight,
            fontSize = 56.sp,
            lineHeight = 62.sp,
            letterSpacing = (-1.2f + tightDelta).sp
        ),
        displayMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = displayWeight,
            fontSize = 44.sp,
            lineHeight = 50.sp,
            letterSpacing = (-0.8f + tightDelta).sp
        ),
        displaySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = displayWeight,
            fontSize = 36.sp,
            lineHeight = 42.sp,
            letterSpacing = (-0.5f + tightDelta).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = headingWeight,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = (-0.4f + tightDelta).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = headingWeight,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            letterSpacing = (-0.3f + tightDelta).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = headingWeight,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = (-0.25f + tightDelta).sp
        ),
        titleLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = headingWeight,
            fontSize = 19.sp,
            lineHeight = 25.sp,
            letterSpacing = (-0.15f + tightDelta).sp
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = headingWeight,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            letterSpacing = (-0.05f + tightDelta).sp
        ),
        titleSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = subheadingWeight,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            letterSpacing = (0.0f + tightDelta).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            letterSpacing = (0.1f + tightDelta * 0.5f).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            letterSpacing = (0.1f + tightDelta * 0.5f).sp
        ),
        bodySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            letterSpacing = (0.15f + tightDelta * 0.5f).sp
        ),
        labelLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = labelWeight,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
            letterSpacing = (0.1f + tightDelta * 0.5f).sp
        ),
        labelMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = labelWeight,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = (0.2f + tightDelta * 0.5f).sp
        ),
        labelSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = labelWeight,
            fontSize = if (isMono) 10.5.sp else 11.sp,
            lineHeight = 14.sp,
            letterSpacing = (0.2f + tightDelta * 0.5f).sp
        )
    )
}

private val ClassicDarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF071326),
    primaryContainer = Color(0xFF172B4D),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF042F22),
    tertiary = Color(0xFFFBBF24),
    surface = Color(0xFF0E1117),
    onSurface = Color(0xFFF3F6FC),
    surfaceVariant = Color(0xFF1A202C),
    onSurfaceVariant = Color(0xFFC9D2E3),
    background = Color(0xFF090C11),
    onBackground = Color(0xFFF3F6FC),
    outline = Color(0x3DFFFFFF),
    error = Color(0xFFFCA5A5),
    errorContainer = Color(0xFF7F1D1D)
)

private val AmoledDarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF050B14),
    primaryContainer = Color(0xFF142238),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF042F22),
    tertiary = Color(0xFFFBBF24),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF9FAFB),
    surfaceVariant = Color(0xFF111318),
    onSurfaceVariant = Color(0xFFD1D5DB),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF9FAFB),
    outline = Color(0x38FFFFFF),
    error = Color(0xFFFCA5A5),
    errorContainer = Color(0xFF7F1D1D)
)

private val ClassicLightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    tertiary = Color(0xFFD97706),
    surface = Color(0xFFF7F8FB),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE6EAF2),
    onSurfaceVariant = Color(0xFF334155),
    background = Color(0xFFF1F4F9),
    onBackground = Color(0xFF0F172A),
    outline = Color(0x2E0F172A),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2)
)

private fun applyAccentOverride(
    base: ColorScheme,
    accent: ThemeAccentOption,
    isDark: Boolean
): ColorScheme {
    if (accent == ThemeAccentOption.AUTO) return base
    val rawArgb = if (isDark) accent.darkPrimaryArgb else accent.lightPrimaryArgb
    if (rawArgb == null) return base

    val primary = Color(rawArgb)
    return if (isDark) {
        val isMono = accent == ThemeAccentOption.MONO
        val onPrimary = if (isMono) Color(0xFF0B0E14) else Color(0xFF07101C)
        val container = if (isMono) {
            Color(0xFF272B35)
        } else {
            lerp(base.surface, primary, 0.28f)
        }
        val onContainer = if (isMono) Color(0xFFF8FAFC) else lerp(primary, Color.White, 0.65f)
        base.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = onContainer
        )
    } else {
        val isMono = accent == ThemeAccentOption.MONO
        val onPrimary = Color.White
        val container = if (isMono) {
            Color(0xFFE2E6EE)
        } else {
            lerp(Color.White, primary, 0.16f)
        }
        val onContainer = if (isMono) Color(0xFF0F172A) else lerp(primary, Color(0xFF0F172A), 0.35f)
        base.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = onContainer
        )
    }
}

private fun scaleSurfaceAlpha(
    baseAlpha: Float,
    opacityPercent: Int,
    frostedGlassEnabled: Boolean,
    minAlpha: Float = 0.26f
): Float {
    val factor = opacityPercent.coerceIn(
        ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
    ) / ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT.toFloat()
    val glassMul = if (frostedGlassEnabled) 0.88f else 1.0f
    return (baseAlpha * factor * glassMul).coerceIn(minAlpha, 1f)
}

private fun buildPaletteFromColorScheme(
    scheme: ColorScheme,
    isDark: Boolean,
    isAmoled: Boolean,
    isWallpaperBased: Boolean,
    homeUsesDarkText: Boolean,
    surfaceOpacityPercent: Int,
    frostedGlassEnabled: Boolean,
    blurRadiusDp: Int
): LauncherPalette {
    val surfaceBase = if (isAmoled) Color.Black else scheme.surface
    val surfaceElev = when {
        isAmoled -> Color(0xFF0C0E13)
        isDark -> lerp(scheme.surface, scheme.surfaceVariant, 0.72f)
        else -> lerp(scheme.surface, Color.White, 0.72f)
    }
    val surfaceSubtle = when {
        isAmoled -> Color(0xFF14171F)
        isDark -> lerp(scheme.surface, scheme.surfaceVariant, 0.50f)
        else -> lerp(scheme.surface, scheme.surfaceVariant, 0.55f)
    }
    val onSurf = scheme.onSurface

    val cardAlpha = scaleSurfaceAlpha(if (isAmoled) 0.80f else if (isDark) 0.70f else 0.84f, surfaceOpacityPercent, frostedGlassEnabled, minAlpha = 0.26f)
    val elevAlpha = scaleSurfaceAlpha(if (isAmoled) 0.86f else if (isDark) 0.80f else 0.92f, surfaceOpacityPercent, frostedGlassEnabled, minAlpha = 0.32f)
    val subtleAlpha = scaleSurfaceAlpha(if (isAmoled) 0.74f else if (isDark) 0.54f else 0.78f, surfaceOpacityPercent, frostedGlassEnabled, minAlpha = 0.24f)
    val drawerAlpha = scaleSurfaceAlpha(if (isAmoled) 0.90f else if (isDark) 0.84f else 0.86f, surfaceOpacityPercent, frostedGlassEnabled, minAlpha = 0.54f)
    val dialogAlpha = scaleSurfaceAlpha(if (isAmoled) 0.94f else if (isDark) 0.91f else 0.94f, surfaceOpacityPercent, frostedGlassEnabled, minAlpha = 0.74f)
    val folderAlpha = scaleSurfaceAlpha(if (isAmoled) 0.68f else if (isDark) 0.52f else 0.78f, surfaceOpacityPercent, frostedGlassEnabled, minAlpha = 0.26f)

    val mediaBase = lerp(surfaceElev, scheme.primaryContainer, if (isDark) 0.42f else 0.58f)

    val glassSheenTop = when {
        isAmoled -> Color.White.copy(alpha = 0.10f)
        isDark -> Color.White.copy(alpha = 0.13f)
        else -> Color.White.copy(alpha = 0.52f)
    }
    val glassSheenBottom = when {
        isAmoled -> Color.White.copy(alpha = 0.02f)
        isDark -> Color.Black.copy(alpha = 0.10f)
        else -> Color(0xFF0F172A).copy(alpha = 0.04f)
    }
    val glassBorderTop = when {
        isAmoled -> Color.White.copy(alpha = 0.28f)
        isDark -> Color.White.copy(alpha = 0.26f)
        else -> Color.White.copy(alpha = 0.78f)
    }
    val glassBorderBottom = when {
        isAmoled -> Color.White.copy(alpha = 0.09f)
        isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color(0xFF0F172A).copy(alpha = 0.14f)
    }

    return LauncherPalette(
        isDark = isDark,
        isAmoled = isAmoled,
        isWallpaperBased = isWallpaperBased,
        homeUsesDarkText = homeUsesDarkText,
        frostedGlassEnabled = frostedGlassEnabled,
        blurRadiusDp = blurRadiusDp,
        primary = scheme.primary,
        onPrimary = scheme.onPrimary,
        primaryContainer = if (isDark) scheme.primaryContainer.copy(alpha = 0.82f) else scheme.primaryContainer,
        onPrimaryContainer = scheme.onPrimaryContainer,
        secondary = scheme.secondary,
        tertiary = scheme.tertiary,
        danger = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626),
        dangerContainer = Color(0xDDDC2626),
        warning = if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309),
        warningContainer = if (isDark) Color(0x33D97706) else Color(0x33F59E0B),
        scrimOverlay = if (isDark) Color(0x80000000) else Color(0x550F172A),
        scrimOverlayLight = if (isDark) Color(0x4D000000) else Color(0x380F172A),
        homeScrim = when {
            isDark -> Color(0x28000000)
            homeUsesDarkText -> Color(0x10FFFFFF)
            else -> Color(0x1C000000)
        },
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
        outgoingBubbleSurface = scheme.primaryContainer.copy(alpha = if (isDark) 0.80f else 0.94f),
        outgoingBubbleBorder = scheme.primary.copy(alpha = 0.45f),
        systemBarColor = Color.Black,
        glassSheenTop = glassSheenTop,
        glassSheenBottom = glassSheenBottom,
        glassBorderTop = glassBorderTop,
        glassBorderBottom = glassBorderBottom,
        textPrimary = onSurf,
        textSecondary = onSurf.copy(alpha = if (isDark) 0.84f else 0.78f),
        textMuted = onSurf.copy(alpha = if (isDark) 0.64f else 0.60f),
        textHint = onSurf.copy(alpha = if (isDark) 0.48f else 0.48f),
        homeTextPrimary = if (!isDark && homeUsesDarkText) Color(0xFF0F172A) else Color.White,
        homeTextSecondary = if (!isDark && homeUsesDarkText) Color(0xCC0F172A) else Color(0xDDFFFFFF),
        homeTextMuted = if (!isDark && homeUsesDarkText) Color(0x990F172A) else Color(0xB3FFFFFF),
        homeTextShadow = if (!isDark && homeUsesDarkText) Color(0x55FFFFFF) else Color(0xAA000000),
        homeDotActive = if (!isDark && homeUsesDarkText) Color(0xFF0F172A) else Color.White,
        homeDotInactive = if (!isDark && homeUsesDarkText) Color(0x4D0F172A) else Color(0x66FFFFFF),
        borderSubtle = onSurf.copy(alpha = if (isAmoled) 0.19f else if (isDark) 0.15f else 0.12f),
        borderStrong = onSurf.copy(alpha = if (isAmoled) 0.36f else if (isDark) 0.32f else 0.26f),
        divider = onSurf.copy(alpha = if (isAmoled) 0.15f else if (isDark) 0.12f else 0.10f),
        folderIconSurface = surfaceBase.copy(alpha = folderAlpha),
        folderIconBorder = onSurf.copy(alpha = if (isAmoled) 0.28f else if (isDark) 0.24f else 0.20f),
        widgetIdleSurface = if (isDark) Color(0x20000000) else Color(0x30FFFFFF),
        widgetIdleBorder = onSurf.copy(alpha = if (isDark) 0.14f else 0.15f),
        pillBackground = scheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f),
        pillActiveBackground = scheme.primary.copy(alpha = if (isDark) 0.65f else 1f)
    )
}

private fun buildLegacyWallpaperColorScheme(
    wallpaperColors: WallpaperColors?,
    isDark: Boolean
): ColorScheme {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || wallpaperColors == null) {
        return if (isDark) ClassicDarkColorScheme else ClassicLightColorScheme
    }
    val rawPrimary = Color(wallpaperColors.primaryColor.toArgb())
    val rawSecondary = wallpaperColors.secondaryColor?.let { Color(it.toArgb()) } ?: rawPrimary
    val rawTertiary = wallpaperColors.tertiaryColor?.let { Color(it.toArgb()) } ?: rawSecondary

    return if (isDark) {
        val primary = lerp(rawPrimary, Color.White, 0.38f)
        val secondary = lerp(rawSecondary, Color.White, 0.42f)
        val surface = lerp(Color(0xFF0B0E14), rawPrimary, 0.10f)
        val surfaceVariant = lerp(Color(0xFF171D28), rawPrimary, 0.16f)
        val primaryContainer = lerp(Color(0xFF1A2436), rawPrimary, 0.42f)
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF0B0E14),
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFFF8FAFC),
            secondary = secondary,
            onSecondary = Color(0xFF0B0E14),
            tertiary = lerp(rawTertiary, Color.White, 0.45f),
            surface = surface,
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = Color(0xFFDCE2EC),
            background = surface,
            onBackground = Color(0xFFF8FAFC),
            outline = Color(0x40FFFFFF),
            error = Color(0xFFFCA5A5),
            errorContainer = Color(0xFF7F1D1D)
        )
    } else {
        val primary = lerp(rawPrimary, Color(0xFF0F172A), 0.28f)
        val secondary = lerp(rawSecondary, Color(0xFF0F172A), 0.25f)
        val surface = lerp(Color(0xFFF8F9FC), rawPrimary, 0.07f)
        val surfaceVariant = lerp(Color(0xFFE7ECF4), rawPrimary, 0.13f)
        val primaryContainer = lerp(Color.White, rawPrimary, 0.20f)
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFF0F172A),
            secondary = secondary,
            onSecondary = Color.White,
            tertiary = lerp(rawTertiary, Color(0xFF0F172A), 0.25f),
            surface = surface,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = Color(0xFF334155),
            background = surface,
            onBackground = Color(0xFF0F172A),
            outline = Color(0x2E0F172A),
            error = Color(0xFFDC2626),
            errorContainer = Color(0xFFFEE2E2)
        )
    }
}

private fun readWallpaperColors(context: Context): WallpaperColors? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
    return runCatching {
        WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
    }.getOrNull()
}

private fun doesWallpaperSupportDarkText(wallpaperColors: WallpaperColors?): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || wallpaperColors == null) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return (wallpaperColors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
    }
    val argb = wallpaperColors.primaryColor.toArgb()
    val r = android.graphics.Color.red(argb)
    val g = android.graphics.Color.green(argb)
    val b = android.graphics.Color.blue(argb)
    val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    return luminance > 0.72
}

val LocalLauncherPalette = staticCompositionLocalOf {
    buildPaletteFromColorScheme(
        scheme = ClassicDarkColorScheme,
        isDark = true,
        isAmoled = false,
        isWallpaperBased = false,
        homeUsesDarkText = false,
        surfaceOpacityPercent = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
        frostedGlassEnabled = true,
        blurRadiusDp = BlurConfig.DEFAULT_BLUR_RADIUS_DP
    )
}

@Composable
fun MinimalLauncherTheme(
    themeMode: ThemeModeOption = ThemeModeOption.DARK,
    wallpaperVariant: WallpaperThemeVariant = WallpaperThemeVariant.SYSTEM,
    themeAccent: ThemeAccentOption = ThemeAccentOption.AUTO,
    surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    frostedGlassEnabled: Boolean = true,
    blurRadiusDp: Int = BlurConfig.DEFAULT_BLUR_RADIUS_DP,
    fontStyle: FontStyleOption = FontStyleOption.SYSTEM,
    customFontRevision: Int = 0,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    var wallpaperTick by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            val listener = WallpaperManager.OnColorsChangedListener { _, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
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

    val isAmoled = themeMode == ThemeModeOption.AMOLED
    val isDark = when (themeMode) {
        ThemeModeOption.DARK, ThemeModeOption.AMOLED -> true
        ThemeModeOption.LIGHT -> false
        ThemeModeOption.SYSTEM -> systemDark
        ThemeModeOption.WALLPAPER -> when (wallpaperVariant) {
            WallpaperThemeVariant.SYSTEM -> systemDark
            WallpaperThemeVariant.LIGHT -> false
            WallpaperThemeVariant.DARK -> true
        }
    }

    val isWallpaperMode = themeMode == ThemeModeOption.WALLPAPER
    val wallpaperColors = remember(context, wallpaperTick) {
        readWallpaperColors(context)
    }
    val homeUsesDarkText = remember(isDark, wallpaperColors) {
        !isDark && doesWallpaperSupportDarkText(wallpaperColors)
    }

    val colorScheme = remember(isDark, isAmoled, isWallpaperMode, themeAccent, wallpaperTick, wallpaperColors) {
        val base = when {
            isWallpaperMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            isWallpaperMode -> buildLegacyWallpaperColorScheme(wallpaperColors, isDark)
            isAmoled -> AmoledDarkColorScheme
            isDark -> ClassicDarkColorScheme
            else -> ClassicLightColorScheme
        }
        applyAccentOverride(base = base, accent = themeAccent, isDark = isDark)
    }

    val palette = remember(
        colorScheme,
        isDark,
        isAmoled,
        isWallpaperMode,
        homeUsesDarkText,
        surfaceOpacityPercent,
        frostedGlassEnabled,
        blurRadiusDp
    ) {
        buildPaletteFromColorScheme(
            scheme = colorScheme,
            isDark = isDark,
            isAmoled = isAmoled,
            isWallpaperBased = isWallpaperMode,
            homeUsesDarkText = homeUsesDarkText,
            surfaceOpacityPercent = surfaceOpacityPercent,
            frostedGlassEnabled = frostedGlassEnabled,
            blurRadiusDp = blurRadiusDp
        )
    }

    val resolvedTypography = remember(fontStyle, customFontRevision) {
        val family = resolveFontFamily(context, fontStyle)
        buildLauncherTypography(fontFamily = family, fontStyle = fontStyle)
    }

    CompositionLocalProvider(LocalLauncherPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = resolvedTypography,
            content = content
        )
    }
}
