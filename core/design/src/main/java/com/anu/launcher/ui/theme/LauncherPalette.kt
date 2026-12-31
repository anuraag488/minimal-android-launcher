package com.anu.launcher.ui.theme

import android.graphics.BlurMaskFilter
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.anu.launcher.model.LauncherSurfaceTarget
import kotlin.math.abs
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeContrastOption

val PillShape: RoundedCornerShape = RoundedCornerShape(999.dp)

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
    val onDangerContainer: Color = Color.White,
    val errorContainer: Color = Color(0xFF4C1D24),
    val onErrorContainer: Color = Color(0xFFFFDAD6),
    val warning: Color,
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
    val glassRimBottom: Color = Color.Transparent,
    // Key color palette seeds used by Theme Editor & per-surface tonal overrides
    val keyPrimarySeed: Color = Color(0xFF5B9BFF),
    val keySecondarySeed: Color = Color(0xFF6B84A8),
    val keyTertiarySeed: Color = Color(0xFF8B5CF6),
    val keyNeutralSeed: Color = Color(0xFF6B84A8),
    val keyNeutralVariantSeed: Color = Color(0xFF6B84A8),
    val keyErrorSeed: Color = Color(0xFFEF4444)
) {
    fun keySeedFor(role: ThemeColorRole): Color = when (role) {
        ThemeColorRole.PRIMARY -> keyPrimarySeed
        ThemeColorRole.SECONDARY -> keySecondarySeed
        ThemeColorRole.TERTIARY -> keyTertiarySeed
        ThemeColorRole.NEUTRAL -> keyNeutralSeed
        ThemeColorRole.NEUTRAL_VARIANT -> keyNeutralVariantSeed
        ThemeColorRole.ERROR -> keyErrorSeed
    }
}

val LocalLauncherCornerRadiusDp = staticCompositionLocalOf { NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP }
val LocalLauncherIconShape = staticCompositionLocalOf { IconShapeOption.SYSTEM }
val LocalSurfaceColorOverrides = staticCompositionLocalOf { LauncherSurfaceColorOverrides() }
val LocalBaseFontScale = staticCompositionLocalOf { 1f }
val LocalWallpaperIsBright = staticCompositionLocalOf { false }
val LocalIs24HourFormat = staticCompositionLocalOf { false }

fun resolveSurfaceCornerRadiusDp(
    target: LauncherSurfaceTarget,
    fallbackDp: Int,
    overrides: LauncherSurfaceColorOverrides
): Int = (overrides.forTarget(target).cornerRadiusDp ?: fallbackDp).coerceIn(
    NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
    NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
)

@Composable
fun rememberSurfaceCornerRadiusDp(
    target: LauncherSurfaceTarget,
    fallbackDp: Int = LocalLauncherCornerRadiusDp.current
): Int {
    val overrideDp = LocalSurfaceColorOverrides.current.forTarget(target).cornerRadiusDp
    return (overrideDp ?: fallbackDp).coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
}

/**
 * Applies a per-surface text size scale relative to [LocalBaseFontScale] so nested overlays
 * (menus inside folders, sheets inside widgets) never double-scale.
 */
@Composable
fun ProvideSurfaceTextScale(
    target: LauncherSurfaceTarget,
    extraScale: Float = 1f,
    content: @Composable () -> Unit
) {
    val currentDensity = LocalDensity.current
    val baseFontScale = LocalBaseFontScale.current
    val surfaceScalePct = LocalSurfaceColorOverrides.current.forTarget(target).textScalePercent
    val surfaceFactor = if (surfaceScalePct != null) {
        surfaceScalePct.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_TEXT_SCALE_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_TEXT_SCALE_PERCENT
        ) / 100f
    } else {
        1f
    }
    val targetFontScale = (baseFontScale * surfaceFactor * extraScale).coerceIn(0.5f, 3.0f)
    if (abs(currentDensity.fontScale - targetFontScale) < 0.001f) {
        content()
    } else {
        val scaledDensity = remember(currentDensity.density, targetFontScale) {
            Density(density = currentDensity.density, fontScale = targetFontScale)
        }
        CompositionLocalProvider(LocalDensity provides scaledDensity, content = content)
    }
}

private fun defaultDarkLauncherPalette(): LauncherPalette {
    val defaultScheme = buildTonalColorScheme(
        seeds = DefaultDarkSeeds,
        isDark = true,
        isAmoled = false,
        contrast = ThemeContrastOption.STANDARD
    )
    return buildPaletteFromColorScheme(
        scheme = defaultScheme,
        isDark = true,
        isAmoled = false,
        homeUsesDarkText = false,
        surfaceOpacityPercent = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
        contrast = ThemeContrastOption.STANDARD,
        extractedWallpaperColors = emptyList()
    )
}

val LocalHomePreviewPalette = staticCompositionLocalOf { defaultDarkLauncherPalette() }

val LocalLauncherPalette = staticCompositionLocalOf { defaultDarkLauncherPalette() }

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

    val hasSubtleBorder = effectiveBorderWidth > 0.dp && palette.borderSubtle.alpha > 0.005f

    if (!palette.isTransparentTheme) {
        return this
            .clip(shape)
            .background(surfaceColor)
            .then(
                if (hasSubtleBorder) {
                    Modifier.border(effectiveBorderWidth, palette.borderSubtle, shape)
                } else {
                    Modifier
                }
            )
    }

    if (surfaceColor.alpha <= 0.005f) {
        return this
            .clip(shape)
            .then(
                if (hasSubtleBorder) {
                    Modifier.border(effectiveBorderWidth, palette.borderSubtle, shape)
                } else {
                    Modifier
                }
            )
    }

    val brushes = resolveGlassSurfaceBrushes(
        palette = palette,
        surfaceColor = surfaceColor,
        elevatedSheen = elevatedSheen
    )
    val hasGlassRim = effectiveBorderWidth > 0.dp && (
        palette.glassRimTop.alpha > 0.005f ||
            palette.glassRimMid.alpha > 0.005f ||
            palette.glassRimBottom.alpha > 0.005f
        )

    return this
        .clip(shape)
        .background(brushes.baseFill)
        .background(brushes.diagonalGlint)
        .then(
            if (hasGlassRim) {
                Modifier.border(effectiveBorderWidth, brushes.rim, shape)
            } else {
                Modifier
            }
        )
}

private data class GlassBrushCacheKey(
    val isDark: Boolean,
    val surfaceColor: Color,
    val primary: Color,
    val specularTop: Color,
    val specularBottom: Color,
    val rimTop: Color,
    val rimMid: Color,
    val rimBottom: Color,
    val elevatedSheen: Boolean
)

private class GlassSurfaceBrushes(
    val baseFill: Brush,
    val diagonalGlint: Brush,
    val rim: Brush
)

private val glassSurfaceBrushCache = LruCache<GlassBrushCacheKey, GlassSurfaceBrushes>(32)

fun clearGlassSurfaceBrushCache() {
    glassSurfaceBrushCache.evictAll()
}

private fun resolveGlassSurfaceBrushes(
    palette: LauncherPalette,
    surfaceColor: Color,
    elevatedSheen: Boolean
): GlassSurfaceBrushes {
    val key = GlassBrushCacheKey(
        isDark = palette.isDark,
        surfaceColor = surfaceColor,
        primary = palette.primary,
        specularTop = palette.glassSpecularTop,
        specularBottom = palette.glassSpecularBottom,
        rimTop = palette.glassRimTop,
        rimMid = palette.glassRimMid,
        rimBottom = palette.glassRimBottom,
        elevatedSheen = elevatedSheen
    )
    glassSurfaceBrushCache.get(key)?.let { return it }

    val fadeFactor = (surfaceColor.alpha / 0.25f).coerceIn(0f, 1f)
    val sheenBoost = (if (elevatedSheen) 1.35f else 1.0f) * fadeFactor
    val topOverlay = palette.glassSpecularTop.copy(
        alpha = (palette.glassSpecularTop.alpha * sheenBoost).coerceAtMost(0.72f)
    )
    val bottomTint = ColorMath.mixOklab(
        surfaceColor,
        palette.glassSpecularBottom.copy(alpha = 1f),
        if (palette.isDark) 0.16f else 0.10f
    ).copy(alpha = (surfaceColor.alpha - (if (palette.isDark) 0.02f else 0.04f) * fadeFactor).coerceAtLeast(0f))

    val created = GlassSurfaceBrushes(
        baseFill = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to ColorMath.compositeOver(topOverlay, surfaceColor).copy(
                    alpha = (surfaceColor.alpha + (if (elevatedSheen) 0.09f else 0.05f) * fadeFactor).coerceAtMost(0.96f)
                ),
                0.42f to surfaceColor,
                1.0f to bottomTint
            )
        ),
        diagonalGlint = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (palette.isDark) (if (elevatedSheen) 0.09f else 0.05f) else (if (elevatedSheen) 0.24f else 0.14f)) * fadeFactor),
                Color.Transparent,
                palette.primary.copy(alpha = (if (palette.isDark) 0.045f else 0.035f) * fadeFactor)
            ),
            start = Offset.Zero,
            end = Offset(900f, 1100f)
        ),
        rim = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to palette.glassRimTop.copy(
                    alpha = (palette.glassRimTop.alpha * if (elevatedSheen) 1.18f else 1f).coerceAtMost(0.98f)
                ),
                0.35f to palette.glassRimMid,
                1.0f to palette.glassRimBottom
            )
        )
    )
    glassSurfaceBrushCache.put(key, created)
    return created
}

/**
 * Draws a soft, Material-style outer-only elevation drop shadow (ambient + downward key shadow)
 * clipped strictly OUTSIDE [shape] via [ClipOp.Difference].
 *
 * Unlike native RenderNode elevation, this never bleeds dark shadow through translucent or
 * transparent frosted-glass card interiors while preserving crisp elevation depth in every theme.
 */
fun Modifier.outerElevationShadow(
    elevation: Dp,
    shape: Shape,
    isDark: Boolean,
    isTransparentTheme: Boolean = false,
    alphaProvider: (() -> Float)? = null
): Modifier {
    if (elevation <= 0.dp) return this
    return this.drawWithCache {
        if (size.width <= 0f || size.height <= 0f) {
            return@drawWithCache onDrawBehind {}
        }
        val outline = shape.createOutline(size, layoutDirection, this)
        val composePath = Path().apply { addOutline(outline) }
        val androidPath = composePath.asAndroidPath()

        val elevPx = elevation.toPx()
        val ambientBlurPx = (elevPx * 0.72f).coerceIn(2f, 36f)
        val ambientOffsetY = (elevPx * 0.12f).coerceIn(0.5f, 4f)
        val keyBlurPx = (elevPx * 1.15f).coerceIn(4f, 52f)
        val keyOffsetY = (elevPx * 0.36f).coerceIn(1.5f, 12f)

        val ambientBaseAlpha = when {
            isTransparentTheme && isDark -> 0.22f
            isTransparentTheme -> 0.11f
            isDark -> 0.28f
            else -> 0.12f
        }
        val keyBaseAlpha = when {
            isTransparentTheme && isDark -> 0.32f
            isTransparentTheme -> 0.16f
            isDark -> 0.40f
            else -> 0.18f
        }

        val ambientPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.FILL
            color = AndroidColor.BLACK
            maskFilter = BlurMaskFilter(ambientBlurPx, BlurMaskFilter.Blur.NORMAL)
        }
        val keyPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.FILL
            color = AndroidColor.BLACK
            maskFilter = BlurMaskFilter(keyBlurPx, BlurMaskFilter.Blur.NORMAL)
        }

        onDrawBehind {
            val mult = (alphaProvider?.invoke() ?: 1f).coerceIn(0f, 1f)
            if (mult <= 0.005f) return@onDrawBehind
            clipPath(composePath, clipOp = ClipOp.Difference) {
                drawIntoCanvas { canvas ->
                    val nc = canvas.nativeCanvas
                    ambientPaint.alpha = (ambientBaseAlpha * mult * 255f).toInt().coerceIn(0, 255)
                    nc.save()
                    nc.translate(0f, ambientOffsetY)
                    nc.drawPath(androidPath, ambientPaint)
                    nc.restore()

                    keyPaint.alpha = (keyBaseAlpha * mult * 255f).toInt().coerceIn(0, 255)
                    nc.save()
                    nc.translate(0f, keyOffsetY)
                    nc.drawPath(androidPath, keyPaint)
                    nc.restore()
                }
            }
        }
    }
}
