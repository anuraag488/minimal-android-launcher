package com.anu.launcher.feature.themeeditor
import com.anu.launcher.core.ui.ExpressiveConnectedButtonGroup
import com.anu.launcher.core.ui.ExpressiveOptionChip
import com.anu.launcher.core.ui.SettingSliderRow
import com.anu.launcher.core.ui.launcherOutlinedTextFieldColors

import com.anu.launcher.ui.theme.PillShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.ThemeMotionStyleOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LocalWallpaperBlurRenderState
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import com.anu.launcher.ui.theme.LocalHomePreviewPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.fontFamilyForStyle
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import kotlin.math.roundToInt
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.toArgb
import com.anu.launcher.model.ThemeSchemeStyleOption

internal enum class ThemeSurfaceStyle(val label: String) {
    SOLID("Solid"),
    TRANSLUCENT("Translucent"),
    FROSTED_GLASS("Frosted Glass");

    fun displayLabel(isDark: Boolean, useAmoledInDarkMode: Boolean): String = when (this) {
        FROSTED_GLASS -> if (isDark && useAmoledInDarkMode) "Smoked Glass" else "Frosted Glass"
        SOLID -> if (isDark && useAmoledInDarkMode) "AMOLED Solid" else "Solid"
        TRANSLUCENT -> if (isDark && useAmoledInDarkMode) "AMOLED" else "Translucent"
    }
}

@Stable
internal class ThemeSurfaceStyleState(
    val style: ThemeSurfaceStyle,
    val lightOpacity: Int,
    val darkOpacity: Int,
    val maxTranslucentOpacity: Int,
    val recordTranslucentOpacity: (Int) -> Unit,
    val selectStyle: (ThemeSurfaceStyle) -> Unit
)

@Composable
internal fun rememberThemeSurfaceStyleState(
    stateHolder: LauncherStateHolder,
    isDark: Boolean,
    onBeforeStyleChange: (() -> Unit)? = null
): ThemeSurfaceStyleState {
    val settings = stateHolder.state.settings
    val maxTranslucentOpacity = ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT -
        ThemeAppearanceConfig.SURFACE_OPACITY_STEP_PERCENT
    val lightOpacity = settings.resolvedSurfaceOpacityPercent(isDark = false)
    val darkOpacity = settings.resolvedSurfaceOpacityPercent(isDark = true)
    val activeOpacity = if (isDark) darkOpacity else lightOpacity
    var lastTranslucentOpacity by rememberSaveable {
        mutableIntStateOf(
            if (!settings.transparentSurfaces && activeOpacity < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                activeOpacity
            } else {
                ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT
            }
        )
    }
    val isSolidForMode = when (settings.themeMode) {
        ThemeModeOption.LIGHT -> lightOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        ThemeModeOption.DARK -> darkOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        ThemeModeOption.SYSTEM -> lightOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT &&
            darkOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
    }
    val style = when {
        settings.transparentSurfaces -> ThemeSurfaceStyle.FROSTED_GLASS
        isSolidForMode -> ThemeSurfaceStyle.SOLID
        else -> ThemeSurfaceStyle.TRANSLUCENT
    }
    return ThemeSurfaceStyleState(
        style = style,
        lightOpacity = lightOpacity,
        darkOpacity = darkOpacity,
        maxTranslucentOpacity = maxTranslucentOpacity,
        recordTranslucentOpacity = { next ->
            if (style == ThemeSurfaceStyle.TRANSLUCENT && next < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                lastTranslucentOpacity = next
            }
        },
        selectStyle = { nextStyle ->
            if (nextStyle != style) {
                onBeforeStyleChange?.invoke()
                when (nextStyle) {
                    ThemeSurfaceStyle.SOLID -> {
                        if (!settings.transparentSurfaces && activeOpacity < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                            lastTranslucentOpacity = activeOpacity
                        }
                        stateHolder.updateSettings {
                            copy(
                                transparentSurfaces = false,
                                surfaceOpacityPercent = ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT,
                                lightThemeAdjustments = lightThemeAdjustments.copy(surfaceOpacityPercent = null),
                                darkThemeAdjustments = darkThemeAdjustments.copy(surfaceOpacityPercent = null),
                                widgetBlurEnabled = false
                            )
                        }
                    }
                    ThemeSurfaceStyle.TRANSLUCENT -> {
                        val restored = lastTranslucentOpacity.coerceIn(
                            ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                            maxTranslucentOpacity
                        )
                        stateHolder.updateSettings {
                            copy(
                                transparentSurfaces = false,
                                surfaceOpacityPercent = restored,
                                lightThemeAdjustments = lightThemeAdjustments.copy(
                                    surfaceOpacityPercent = lightThemeAdjustments.surfaceOpacityPercent
                                        ?.coerceAtMost(maxTranslucentOpacity)
                                ),
                                darkThemeAdjustments = darkThemeAdjustments.copy(
                                    surfaceOpacityPercent = darkThemeAdjustments.surfaceOpacityPercent
                                        ?.coerceAtMost(maxTranslucentOpacity)
                                )
                            )
                        }
                    }
                    ThemeSurfaceStyle.FROSTED_GLASS -> {
                        if (!settings.transparentSurfaces && activeOpacity < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                            lastTranslucentOpacity = activeOpacity
                        }
                        stateHolder.updateSettings {
                            copy(transparentSurfaces = true)
                        }
                    }
                }
            }
        }
    )
}

@Composable
internal fun ThemeModePickerRow(
    selectedMode: ThemeModeOption,
    onSelectMode: (ThemeModeOption) -> Unit
) {
    ExpressiveConnectedButtonGroup(
        options = ThemeModeOption.entries,
        selected = selectedMode,
        labelOf = { it.label },
        onSelect = onSelectMode
    )
}

@Composable
internal fun ThemeAccentPickerRow(
    selectedAccent: ThemeAccentOption,
    isDark: Boolean,
    customAccentColorArgb: Int,
    wallpaperSwatchIndex: Int,
    onSelectAccent: (ThemeAccentOption) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val supportsMaterialYou = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dynamicPreviewPrimary = remember(context, isDark, supportsMaterialYou) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (isDark) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
            }.getOrNull()
        } else {
            null
        }
    }
    val options = remember(supportsMaterialYou) {
        if (supportsMaterialYou) {
            ThemeAccentOption.entries
        } else {
            ThemeAccentOption.entries.filterNot { it == ThemeAccentOption.MATERIAL_YOU }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selectedAccent
            val swatchArgb = if (isDark) option.darkPrimaryArgb else option.lightPrimaryArgb
            val swatchColor = when {
                option == ThemeAccentOption.MATERIAL_YOU -> dynamicPreviewPrimary ?: palette.primary
                option == ThemeAccentOption.WALLPAPER -> palette.extractedWallpaperColors.getOrNull(
                    wallpaperSwatchIndex.coerceIn(0, (palette.extractedWallpaperColors.size - 1).coerceAtLeast(0))
                ) ?: palette.primary
                option == ThemeAccentOption.CUSTOM -> Color(customAccentColorArgb or (0xFF shl 24))
                swatchArgb != null -> Color(swatchArgb)
                else -> palette.primary
            }
            val accentChipShape = MaterialTheme.shapes.medium
            Column(
                modifier = Modifier
                    .clip(accentChipShape)
                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.primary else palette.borderSubtle,
                        shape = accentChipShape
                    )
                    .clickable { onSelectAccent(option) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(1.dp, palette.borderStrong, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = remember(swatchColor) { ColorMath.bestOnColor(swatchColor) },
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.onPrimaryContainer else palette.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun ThemeSchemeStylePickerRow(
    selectedStyle: ThemeSchemeStyleOption,
    onSelectStyle: (ThemeSchemeStyleOption) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ThemeSchemeStyleOption.entries.forEach { option ->
            ExpressiveOptionChip(
                label = option.label,
                selected = option == selectedStyle,
                onClick = { onSelectStyle(option) },
                unselectedSurface = palette.cardSurfaceElevated,
                horizontalPadding = 11.dp,
                verticalPadding = 7.dp
            )
        }
    }
}

private val QuickCustomSeedSwatches = listOf(
    0xFF6366F1.toInt(),
    0xFF06B6D4.toInt(),
    0xFF10B981.toInt(),
    0xFF84CC16.toInt(),
    0xFFEAB308.toInt(),
    0xFFF97316.toInt(),
    0xFFEF4444.toInt(),
    0xFFEC4899.toInt(),
    0xFFA855F7.toInt(),
    0xFF64748B.toInt()
)

private fun formatArgbAsHex(argb: Int): String =
    String.format("#%06X", argb and 0x00FFFFFF)

private fun parseHexColorOrNull(raw: String): Int? {
    val clean = raw.trim().removePrefix("#")
    if (clean.length != 6) return null
    val rgb = clean.toIntOrNull(16) ?: return null
    return rgb or (0xFF shl 24)
}

@Composable
internal fun CustomAccentColorEditor(
    colorArgb: Int,
    onColorChange: (Int) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val activeColor = remember(colorArgb) { Color(colorArgb or (0xFF shl 24)) }
    val lch = remember(colorArgb) { ColorMath.toOklch(activeColor) }
    val hueDeg = lch.h.roundToInt().coerceIn(0, 360)
    val chromaPercent = ((lch.c / 0.24f) * 100f).roundToInt().coerceIn(5, 100)
    var hexText by remember(colorArgb) { mutableStateOf(formatArgbAsHex(colorArgb)) }
    val isHexValid = parseHexColorOrNull(hexText) != null

    val editorShape = MaterialTheme.shapes.medium
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(editorShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, editorShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(activeColor)
                    .border(1.5.dp, palette.borderStrong, CircleShape)
            )
            OutlinedTextField(
                value = hexText,
                onValueChange = { input ->
                    val filtered = input.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                    hexText = filtered
                    parseHexColorOrNull(filtered)?.let { parsed ->
                        if (parsed != (colorArgb or (0xFF shl 24))) {
                            onColorChange(parsed)
                        }
                    }
                },
                label = { Text("Custom seed hex (#RRGGBB)") },
                singleLine = true,
                isError = hexText.isNotEmpty() && !isHexValid,
                shape = MaterialTheme.shapes.medium,
                colors = launcherOutlinedTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickCustomSeedSwatches.forEach { swatchArgb ->
                val swatchColor = Color(swatchArgb)
                val isSelected = (swatchArgb and 0x00FFFFFF) == (colorArgb and 0x00FFFFFF)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderStrong,
                            shape = CircleShape
                        )
                        .clickable { onColorChange(swatchArgb) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = remember(swatchColor) { ColorMath.bestOnColor(swatchColor) },
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        SettingSliderRow(
            title = "Hue",
            subtitle = "Rotate custom seed color around the color wheel",
            value = hueDeg,
            min = 0,
            max = 360,
            step = 5,
            valueSuffix = "°",
            onValueChange = { nextHue ->
                val nextColor = ColorMath.fromOklch(
                    l = 0.62f,
                    c = (chromaPercent / 100f) * 0.24f,
                    h = nextHue.toFloat()
                )
                onColorChange(nextColor.toArgb() or (0xFF shl 24))
            }
        )

        SettingSliderRow(
            title = "Vividness",
            subtitle = "Adjust custom seed saturation before MaterialKolor builds your tonal ramps",
            value = chromaPercent,
            min = 10,
            max = 100,
            step = 5,
            valueSuffix = "%",
            onValueChange = { nextChromaPct ->
                val nextColor = ColorMath.fromOklch(
                    l = 0.62f,
                    c = (nextChromaPct / 100f) * 0.24f,
                    h = hueDeg.toFloat()
                )
                onColorChange(nextColor.toArgb() or (0xFF shl 24))
            }
        )
    }
}

@Composable
internal fun ThemeContrastPickerRow(
    selectedContrast: ThemeContrastOption,
    onSelectContrast: (ThemeContrastOption) -> Unit
) {
    ExpressiveConnectedButtonGroup(
        options = ThemeContrastOption.entries,
        selected = selectedContrast,
        labelOf = { it.label },
        onSelect = onSelectContrast
    )
}

@Composable
internal fun ThemeSurfaceTintPickerRow(
    selectedTint: ThemeSurfaceTintOption,
    onSelectTint: (ThemeSurfaceTintOption) -> Unit
) {
    ExpressiveConnectedButtonGroup(
        options = ThemeSurfaceTintOption.entries,
        selected = selectedTint,
        labelOf = { it.label },
        onSelect = onSelectTint
    )
}

@Composable
internal fun ThemeMotionStylePickerRow(
    selectedMotionStyle: ThemeMotionStyleOption,
    onSelectMotionStyle: (ThemeMotionStyleOption) -> Unit
) {
    ExpressiveConnectedButtonGroup(
        options = ThemeMotionStyleOption.entries,
        selected = selectedMotionStyle,
        labelOf = { it.label },
        onSelect = onSelectMotionStyle
    )
}

@Composable
internal fun ThemeFontStylePickerRow(
    selectedFontStyle: ThemeFontStyleOption,
    onSelectFontStyle: (ThemeFontStyleOption) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current
    val baseRadius = LocalLauncherCornerRadiusDp.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ThemeFontStyleOption.entries.forEach { option ->
            val isSelected = option == selectedFontStyle
            val chipRadius by animateDpAsState(
                targetValue = if (baseRadius == 0) {
                    0.dp
                } else if (isSelected) {
                    (baseRadius * 0.9f).roundToInt().coerceIn(8, 22).dp
                } else {
                    (baseRadius * 0.52f).roundToInt().coerceIn(4, 13).dp
                },
                animationSpec = transitions.spatialSpec(0.75f),
                label = "font_chip_radius"
            )
            val chipBg by animateColorAsState(
                targetValue = if (isSelected) palette.primaryContainer else palette.cardSurfaceSubtle,
                animationSpec = transitions.effectsSpec(0.75f),
                label = "font_chip_bg"
            )
            val chipBorder by animateColorAsState(
                targetValue = if (isSelected) palette.primary else palette.borderSubtle,
                animationSpec = transitions.effectsSpec(0.75f),
                label = "font_chip_border"
            )
            val chipShape = remember(chipRadius) { RoundedCornerShape(chipRadius) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(chipShape)
                    .background(chipBg)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = chipBorder,
                        shape = chipShape
                    )
                    .clickable { onSelectFontStyle(option) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = fontFamilyForStyle(option)
                    ),
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ThemeLivePreviewCard(
    cornerRadiusDp: Int,
    themeModeLabel: String,
    paletteLabel: String,
    contrastLabel: String
) {
    val palette = LocalHomePreviewPalette.current
    val clampedRadiusDp = cornerRadiusDp.coerceIn(0, 32)
    val cardShape = remember(clampedRadiusDp) { RoundedCornerShape(clampedRadiusDp.dp) }
    val chipShape = remember { PillShape }
    val previewWallpaperBrush = remember(
        palette.extractedWallpaperColors,
        palette.isDark,
        palette.dialogSurface,
        palette.primary,
        palette.secondary,
        palette.tertiary
    ) {
        val c1 = palette.extractedWallpaperColors.getOrNull(0) ?: palette.primary
        val c2 = palette.extractedWallpaperColors.getOrNull(1) ?: palette.secondary
        val c3 = palette.extractedWallpaperColors.getOrNull(2) ?: palette.tertiary
        val backdropBase = palette.dialogSurface.copy(alpha = 1f)
        androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(
                ColorMath.mixOklab(backdropBase, c1, 0.42f),
                ColorMath.mixOklab(backdropBase, c2, 0.36f),
                ColorMath.mixOklab(backdropBase, c3, 0.32f)
            )
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(previewWallpaperBrush)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.large)
            .padding(10.dp)
    ) {
        val hasLiveBlurPreview = LocalWallpaperBlurRenderState.current.current != null
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wallpaperBlurBackdrop(
                    shape = cardShape,
                    enabled = hasLiveBlurPreview,
                    ignoreParentBlur = true
                )
                .frostedGlassSurface(
                    palette = palette,
                    shape = cardShape,
                    surfaceColor = palette.cardSurfaceElevated,
                    borderWidth = 1.dp,
                    elevatedSheen = true
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tonal + Glass Preview",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$themeModeLabel • $paletteLabel • $contrastLabel contrast",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(palette.primary)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Accent",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(palette.primaryContainer)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Primary",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onPrimaryContainer
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(palette.secondaryContainer)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Secondary",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSecondaryContainer
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(palette.tertiaryContainer)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Tertiary",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onTertiaryContainer
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(palette.successContainer)
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "OK",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSuccessContainer
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(palette.warningContainer)
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Warn",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onWarningContainer
                    )
                }
            }
        }
    }
}

@Composable
internal fun ExtractedWallpaperColorsStrip(
    swatches: List<Color>,
    selectedIndex: Int = 0,
    selectable: Boolean = false,
    onSelectIndex: ((Int) -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val safeSelected = selectedIndex.coerceIn(0, (swatches.size - 1).coerceAtLeast(0))
    val stripShape = MaterialTheme.shapes.medium
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(stripShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, stripShape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = when {
                    swatches.isEmpty() -> "No wallpaper colors reported"
                    selectable -> "Wallpaper seed (${safeSelected + 1}/${swatches.size})"
                    else -> "Extracted wallpaper colors (${swatches.size})"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (swatches.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    swatches.forEachIndexed { idx, color ->
                        val isSelected = selectable && idx == safeSelected
                        Box(
                            modifier = Modifier
                                .size(if (selectable) 22.dp else 18.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) palette.primary else palette.borderStrong,
                                    shape = CircleShape
                                )
                                .then(
                                    if (selectable && onSelectIndex != null) {
                                        Modifier.clickable { onSelectIndex(idx) }
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = "Selected wallpaper seed ${idx + 1}",
                                    tint = remember(color) { ColorMath.bestOnColor(color) },
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        if (selectable && swatches.size in 1..3) {
            Text(
                text = "Tap a swatch to switch seed • Grant Wallpaper Blur access for up to 6 extracted wallpaper colors",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textHint
            )
        }
    }
}
