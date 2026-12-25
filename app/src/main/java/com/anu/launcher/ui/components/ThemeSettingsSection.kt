package com.anu.launcher.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.resetThemeAndSurfacesToDefaults
import com.anu.launcher.data.updateModeSurfaceOpacityPercent
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalWallpaperBlurStatus
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.ui.theme.WallpaperBlurStatus

private enum class ThemeSurfaceStyle(val label: String) {
    SOLID("Solid"),
    TRANSLUCENT("Translucent"),
    FROSTED_GLASS("Frosted Glass")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ThemeAndSystemBarsSettingsSection(
    stateHolder: LauncherStateHolder,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenThemeEditor: () -> Unit = {},
    onRequestWallpaperBlurPermission: () -> Unit = {},
    onShowToast: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val settings = stateHolder.state.settings
    val palette = LocalLauncherPalette.current
    val widgetBlurStatus = LocalWallpaperBlurStatus.current
    val themeDefaults = DefaultLauncherSettings

    val maxTranslucentOpacity = ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT -
        ThemeAppearanceConfig.SURFACE_OPACITY_STEP_PERCENT
    val lightSurfaceOpacity = settings.resolvedSurfaceOpacityPercent(isDark = false)
    val darkSurfaceOpacity = settings.resolvedSurfaceOpacityPercent(isDark = true)
    val activeSurfaceOpacity = if (palette.isDark) darkSurfaceOpacity else lightSurfaceOpacity
    var lastTranslucentOpacity by rememberSaveable {
        mutableIntStateOf(
            if (!settings.transparentSurfaces && activeSurfaceOpacity < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                activeSurfaceOpacity
            } else {
                ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT
            }
        )
    }
    val isSolidForMode = when (settings.themeMode) {
        ThemeModeOption.LIGHT -> lightSurfaceOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        ThemeModeOption.DARK -> darkSurfaceOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        ThemeModeOption.SYSTEM -> lightSurfaceOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT &&
            darkSurfaceOpacity >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
    }
    val surfaceStyle = when {
        settings.transparentSurfaces -> ThemeSurfaceStyle.FROSTED_GLASS
        isSolidForMode -> ThemeSurfaceStyle.SOLID
        else -> ThemeSurfaceStyle.TRANSLUCENT
    }
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }

    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_wallpaper,
        title = "Theme & Surfaces",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        val previewSurfaceLabel = buildString {
            append(settings.themeMode.label)
            append(" • ")
            when (surfaceStyle) {
                ThemeSurfaceStyle.FROSTED_GLASS ->
                    append(if (palette.isDark && settings.useAmoledInDarkMode) "Smoked glass" else "Frosted glass")
                ThemeSurfaceStyle.SOLID ->
                    append(if (palette.isDark && settings.useAmoledInDarkMode) "AMOLED solid" else "Solid")
                ThemeSurfaceStyle.TRANSLUCENT ->
                    append(if (palette.isDark && settings.useAmoledInDarkMode) "AMOLED" else "Translucent")
            }
        }
        val previewPaletteLabel = if (
            settings.themeAccent != ThemeAccentOption.MONO &&
            settings.themeSchemeStyle != ThemeSchemeStyleOption.TONAL_SPOT
        ) {
            "${settings.themeAccent.label} (${settings.themeSchemeStyle.label})"
        } else {
            settings.themeAccent.label
        }
        ThemeLivePreviewCard(
            cornerRadiusDp = settings.cardCornerRadiusDp,
            themeModeLabel = previewSurfaceLabel,
            paletteLabel = previewPaletteLabel,
            contrastLabel = settings.themeContrast.label
        )

        Spacer(modifier = Modifier.height(8.dp))
        val lightCount = settings.lightThemeAdjustments.overrideCount
        val darkCount = settings.darkThemeAdjustments.overrideCount
        val sharedCount = settings.surfaceColorOverrides.sharedMetricsOverrideCount
        val editorBadge = buildList {
            if (lightCount > 0) add("Light $lightCount")
            if (darkCount > 0) add("Dark $darkCount")
            if (sharedCount > 0) add("Layout $sharedCount")
        }.joinToString(" • ").ifEmpty { "Light & Dark Colors, Borders, Opacity & Text" }
        ActionMenuRow(
            iconRes = R.drawable.ic_edit,
            label = "Open Theme Editor ($editorBadge)",
            tint = palette.primary,
            onClick = onOpenThemeEditor
        )

        // ------------------------------------------------------------------
        // 1. Brightness Mode
        // ------------------------------------------------------------------
        SettingsGroupSubheader("Brightness & Color", addTopDivider = false)
        ThemeModePickerRow(
            selectedMode = settings.themeMode,
            onSelectMode = { stateHolder.updateSettings { copy(themeMode = it) } }
        )

        if (settings.themeMode != ThemeModeOption.LIGHT) {
            Spacer(modifier = Modifier.height(6.dp))
            SettingToggleRow(
                title = "AMOLED black in dark mode",
                subtitle = if (surfaceStyle == ThemeSurfaceStyle.FROSTED_GLASS) {
                    "Deepens dark glass into pure-black smoked glass"
                } else {
                    "Use pure black OLED surfaces whenever dark mode is active"
                },
                checked = settings.useAmoledInDarkMode,
                onCheckedChange = { stateHolder.updateSettings { copy(useAmoledInDarkMode = it) } }
            )
        }

        // ------------------------------------------------------------------
        // 2. Color Palette
        // ------------------------------------------------------------------
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Color palette",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = when (settings.themeAccent) {
                ThemeAccentOption.MATERIAL_YOU -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    "Follows Android system Material You dynamic colors"
                } else {
                    "Extracts dynamic colors from your wallpaper"
                }
                ThemeAccentOption.WALLPAPER -> "Pick from up to 6 colors extracted from your wallpaper"
                ThemeAccentOption.CUSTOM -> "Pick any custom accent color"
                ThemeAccentOption.MONO -> "Clean neutral monochrome palette"
                else -> "Material 3 palette built from ${settings.themeAccent.label}"
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        ThemeAccentPickerRow(
            selectedAccent = settings.themeAccent,
            isDark = palette.isDark,
            customAccentColorArgb = settings.customAccentColorArgb,
            wallpaperSwatchIndex = settings.wallpaperSwatchIndex,
            onSelectAccent = { stateHolder.updateSettings { copy(themeAccent = it) } }
        )
        if (settings.themeAccent == ThemeAccentOption.CUSTOM) {
            Spacer(modifier = Modifier.height(8.dp))
            CustomAccentColorEditor(
                colorArgb = settings.customAccentColorArgb,
                onColorChange = { nextArgb ->
                    stateHolder.updateSettings { copy(customAccentColorArgb = nextArgb) }
                }
            )
        }
        if (
            settings.themeAccent == ThemeAccentOption.WALLPAPER ||
            (settings.transparentSurfaces && palette.extractedWallpaperColors.isNotEmpty())
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            ExtractedWallpaperColorsStrip(
                swatches = palette.extractedWallpaperColors,
                selectedIndex = settings.wallpaperSwatchIndex,
                selectable = settings.themeAccent == ThemeAccentOption.WALLPAPER,
                onSelectIndex = { idx ->
                    stateHolder.updateSettings { copy(wallpaperSwatchIndex = idx) }
                }
            )
        }

        // ------------------------------------------------------------------
        // 3. Surface Style (Unified 3-way: Solid / Translucent / Frosted Glass)
        // ------------------------------------------------------------------
        SettingsGroupSubheader("Surface Style")
        ExpressiveConnectedButtonGroup(
            options = ThemeSurfaceStyle.entries,
            selected = surfaceStyle,
            labelOf = { it.label },
            onSelect = { nextStyle ->
                when (nextStyle) {
                    ThemeSurfaceStyle.SOLID -> {
                        if (!settings.transparentSurfaces && activeSurfaceOpacity < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                            lastTranslucentOpacity = activeSurfaceOpacity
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
                        if (!settings.transparentSurfaces && activeSurfaceOpacity < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                            lastTranslucentOpacity = activeSurfaceOpacity
                        }
                        stateHolder.updateSettings {
                            copy(transparentSurfaces = true)
                        }
                    }
                }
            }
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = when (surfaceStyle) {
                ThemeSurfaceStyle.SOLID ->
                    "Opaque Material 3 cards, drawer, folders & dialogs with no see-through blur"
                ThemeSurfaceStyle.TRANSLUCENT ->
                    "Tonal Material 3 surfaces with adjustable opacity so your wallpaper shows through"
                ThemeSurfaceStyle.FROSTED_GLASS ->
                    "Layered glossy frosted glass with specular sheen and optional live backdrop blur"
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )

        if (surfaceStyle != ThemeSurfaceStyle.SOLID) {
            Spacer(modifier = Modifier.height(8.dp))
            val isFrost = surfaceStyle == ThemeSurfaceStyle.FROSTED_GLASS
            val showLightSlider = settings.themeMode != ThemeModeOption.DARK
            val showDarkSlider = settings.themeMode != ThemeModeOption.LIGHT
            val allowFullRange = isFrost || (showLightSlider && showDarkSlider)
            val sliderMax = if (allowFullRange) {
                ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
            } else {
                maxTranslucentOpacity
            }
            if (showLightSlider) {
                val lightVal = lightSurfaceOpacity.coerceIn(
                    ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                    sliderMax
                )
                SettingSliderRow(
                    title = if (isFrost) "Light glass frost density" else "Light surface opacity",
                    subtitle = if (isFrost) {
                        "Frosted glass tint in Light mode (0% = ultra clear)"
                    } else {
                        "Surface opacity in Light mode (0% = clear)"
                    },
                    value = lightVal,
                    min = ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                    max = sliderMax,
                    step = ThemeAppearanceConfig.SURFACE_OPACITY_STEP_PERCENT,
                    valueSuffix = "%",
                    onValueChange = { next ->
                        if (surfaceStyle == ThemeSurfaceStyle.TRANSLUCENT && next < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                            lastTranslucentOpacity = next
                        }
                        stateHolder.updateModeSurfaceOpacityPercent(
                            isDark = false,
                            opacityPercent = next,
                            debounceSaveMs = LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS
                        )
                    }
                )
            }
            if (showDarkSlider) {
                val darkVal = darkSurfaceOpacity.coerceIn(
                    ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                    sliderMax
                )
                SettingSliderRow(
                    title = if (isFrost) "Dark glass frost density" else "Dark surface opacity",
                    subtitle = if (isFrost) {
                        "Frosted glass tint in Dark mode (0% = ultra clear)"
                    } else {
                        "Surface opacity in Dark mode (0% = clear)"
                    },
                    value = darkVal,
                    min = ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                    max = sliderMax,
                    step = ThemeAppearanceConfig.SURFACE_OPACITY_STEP_PERCENT,
                    valueSuffix = "%",
                    onValueChange = { next ->
                        if (surfaceStyle == ThemeSurfaceStyle.TRANSLUCENT && next < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                            lastTranslucentOpacity = next
                        }
                        stateHolder.updateModeSurfaceOpacityPercent(
                            isDark = true,
                            opacityPercent = next,
                            debounceSaveMs = LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        SettingSliderRow(
            title = "Corner radius",
            subtitle = "Roundness of cards, widgets, folders, dialogs & search bars (0dp = sharp)",
            value = settings.cardCornerRadiusDp,
            min = NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            max = NotificationWidgetConfig.MAX_CORNER_RADIUS_DP,
            step = NotificationWidgetConfig.CORNER_RADIUS_STEP_DP,
            valueSuffix = "dp",
            onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_CORNER_RADIUS_DP, NotificationWidgetConfig.MAX_CORNER_RADIUS_DP, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(cardCornerRadiusDp = it) } }
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingToggleRow(
            title = if (surfaceStyle == ThemeSurfaceStyle.FROSTED_GLASS) "Frosted glass widget frames" else "Show widget borders",
            subtitle = if (surfaceStyle == ThemeSurfaceStyle.FROSTED_GLASS) {
                "Wrap built-in widgets in a subtle frosted glass rim"
            } else {
                "Display subtle outlines around built-in widgets"
            },
            checked = settings.showWidgetBorders,
            onCheckedChange = { stateHolder.updateSettings { copy(showWidgetBorders = it) } }
        )

        SettingsGroupSubheader("Animations")
        SettingSliderRow(
            title = "Transition animation duration",
            subtitle = "Duration for App Drawer, Folders, Pages, Menus & Popups (0 = disabled)",
            value = settings.transitionDurationMs,
            min = ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS,
            max = ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS,
            step = ThemeAppearanceConfig.TRANSITION_DURATION_STEP_MS,
            valueSuffix = "ms",
            valueFormatter = { ms -> if (ms <= 0) "Off" else "${ms}ms" },
            onValueChange = {
                stateHolder.updateClampedInt(
                    it,
                    ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS,
                    ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS,
                    LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS
                ) { copy(transitionDurationMs = it) }
            }
        )

        // ------------------------------------------------------------------
        // 4. Unified Blur Section (Hidden in Solid mode where surfaces are opaque)
        // ------------------------------------------------------------------
        if (surfaceStyle != ThemeSurfaceStyle.SOLID) {
            SettingsGroupSubheader("Blur")
            SettingToggleRow(
                title = "Blur wallpaper inside cards",
                subtitle = "Blurs your static wallpaper inside Built-in Widgets, App Drawer, Folders, A–Z Pad & Menus",
                checked = settings.widgetBlurEnabled,
                onCheckedChange = { enabled ->
                    stateHolder.updateSettings { copy(widgetBlurEnabled = enabled) }
                    if (enabled && !WallpaperBlurRepository.hasWallpaperReadAccess(context)) {
                        onRequestWallpaperBlurPermission()
                    }
                }
            )
            if (settings.widgetBlurEnabled) {
                when (widgetBlurStatus) {
                    WallpaperBlurStatus.PERMISSION_REQUIRED -> {
                        Spacer(modifier = Modifier.height(6.dp))
                        ActionMenuRow(
                            iconRes = R.drawable.ic_wallpaper,
                            label = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                "Grant All Files Access (or READ_EXTERNAL_STORAGE via ADB/App Manager)"
                            } else {
                                "Grant Storage permission to read system wallpaper"
                            },
                            tint = palette.warning,
                            onClick = onRequestWallpaperBlurPermission
                        )
                    }
                    WallpaperBlurStatus.LIVE_WALLPAPER -> {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Live wallpaper active — card wallpaper blur requires a static wallpaper.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textHint
                        )
                    }
                    else -> Unit
                }
                Spacer(modifier = Modifier.height(4.dp))
                SettingSliderRow(
                    title = "Card wallpaper blur radius",
                    subtitle = "Blur strength for your wallpaper inside built-in surfaces",
                    value = settings.widgetBlurRadiusDp,
                    min = ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
                    max = ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP,
                    step = ThemeAppearanceConfig.WIDGET_BLUR_STEP_DP,
                    valueSuffix = "dp",
                    onValueChange = { stateHolder.updateClampedInt(it, ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP, ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(widgetBlurRadiusDp = it) } }
                )
            }

            if (surfaceStyle == ThemeSurfaceStyle.FROSTED_GLASS) {
                Spacer(modifier = Modifier.height(8.dp))
                SettingSliderRow(
                    title = "Blur Home screen behind popups",
                    subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        "Live blur on Home icons & widgets behind open Folders, Drawer, Menus & Dialogs (0dp = off)"
                    } else {
                        "Requires Android 12+ for live backdrop blur"
                    },
                    value = settings.glassBlurRadiusDp,
                    min = ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
                    max = ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP,
                    step = ThemeAppearanceConfig.GLASS_BLUR_STEP_DP,
                    valueSuffix = "dp",
                    onValueChange = { stateHolder.updateClampedInt(it, ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP, ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(glassBlurRadiusDp = it) } }
                )
                if (settings.glassBlurRadiusDp > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingToggleRow(
                        title = "Blur Home screen behind Folders",
                        subtitle = "Off = blur inside the folder popup only",
                        checked = settings.blurBehindFolder,
                        onCheckedChange = { stateHolder.updateSettings { copy(blurBehindFolder = it) } }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingToggleRow(
                        title = "Blur Home screen behind Search",
                        subtitle = "Off = blur inside the Search overlay only",
                        checked = settings.blurBehindAppDrawer,
                        onCheckedChange = { stateHolder.updateSettings { copy(blurBehindAppDrawer = it) } }
                    )
                }
            }
        }

        // ------------------------------------------------------------------
        // 5. Expandable Advanced Tuning (Power-user palette, typography, motion,
        //    blur polish & system bars)
        // ------------------------------------------------------------------
        Spacer(modifier = Modifier.height(12.dp))
        val advancedSummary = remember(
            settings.themeAccent,
            settings.themeSchemeStyle,
            settings.themeContrast,
            settings.themeSurfaceTint,
            settings.themeFontStyle,
            settings.themeMotionStyle,
            settings.widgetBlurEnabled,
            settings.widgetBlurVibrancyPercent,
            settings.widgetBlurGrainEnabled,
            settings.transparentStatusBar,
            settings.transparentNavigationBar
        ) {
            val activeTweaks = buildList {
                if (settings.themeAccent != ThemeAccentOption.MONO && settings.themeSchemeStyle != themeDefaults.themeSchemeStyle) {
                    add(settings.themeSchemeStyle.label)
                }
                if (settings.themeContrast != themeDefaults.themeContrast) {
                    add("${settings.themeContrast.label} contrast")
                }
                if (settings.themeSurfaceTint != themeDefaults.themeSurfaceTint) {
                    add("${settings.themeSurfaceTint.label} tint")
                }
                if (settings.themeFontStyle != themeDefaults.themeFontStyle) {
                    add("${settings.themeFontStyle.label} font")
                }
                if (settings.themeMotionStyle != themeDefaults.themeMotionStyle) {
                    add("${settings.themeMotionStyle.label} motion")
                }
                if (settings.widgetBlurEnabled && settings.widgetBlurVibrancyPercent != themeDefaults.widgetBlurVibrancyPercent) {
                    add("${settings.widgetBlurVibrancyPercent}% vibrancy")
                }
                if (settings.widgetBlurEnabled && !settings.widgetBlurGrainEnabled) {
                    add("No grain")
                }
                if (!settings.transparentStatusBar || !settings.transparentNavigationBar) {
                    add("Solid system bars")
                }
            }
            if (activeTweaks.isEmpty()) {
                "Color style, contrast, tint, font, motion & system bars"
            } else {
                activeTweaks.joinToString(" • ")
            }
        }
        val advancedCardShape = MaterialTheme.shapes.medium
        val advancedIconShape = rememberLauncherIconShape()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(advancedCardShape)
                .background(palette.cardSurfaceSubtle)
                .border(
                    width = 1.dp,
                    color = if (advancedExpanded) palette.primary.copy(alpha = 0.4f) else palette.borderSubtle,
                    shape = advancedCardShape
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { advancedExpanded = !advancedExpanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(advancedIconShape)
                        .background(if (advancedExpanded) palette.primaryContainer else palette.cardSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = null,
                        tint = if (advancedExpanded) palette.onPrimaryContainer else palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Advanced tuning",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = advancedSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    painter = painterResource(if (advancedExpanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                    contentDescription = if (advancedExpanded) "Collapse advanced tuning" else "Expand advanced tuning",
                    tint = if (advancedExpanded) palette.primary else palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            val sectionTransitions = LocalLauncherTransitions.current
            AnimatedVisibility(
                visible = advancedExpanded,
                enter = sectionTransitions.expandEnter(),
                exit = sectionTransitions.shrinkExit()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                ) {
                    HorizontalDivider(color = palette.divider)
                    Spacer(modifier = Modifier.height(10.dp))

                    if (settings.themeAccent != ThemeAccentOption.MONO) {
                        Text(
                            text = "Color scheme style",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = settings.themeSchemeStyle.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ThemeSchemeStylePickerRow(
                            selectedStyle = settings.themeSchemeStyle,
                            onSelectStyle = { stateHolder.updateSettings { copy(themeSchemeStyle = it) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Text(
                        text = "Contrast level",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Boosts text, accent & border legibility",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ThemeContrastPickerRow(
                        selectedContrast = settings.themeContrast,
                        onSelectContrast = { stateHolder.updateSettings { copy(themeContrast = it) } }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Surface tint intensity",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "How much accent or wallpaper color tints cards & drawer surfaces",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ThemeSurfaceTintPickerRow(
                        selectedTint = settings.themeSurfaceTint,
                        onSelectTint = { stateHolder.updateSettings { copy(themeSurfaceTint = it) } }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Font style",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ThemeFontStylePickerRow(
                        selectedFontStyle = settings.themeFontStyle,
                        onSelectFontStyle = { stateHolder.updateSettings { copy(themeFontStyle = it) } }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Motion style",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Expressive uses emphasized spring & deceleration curves; Standard uses calmer linear-damped motion",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ThemeMotionStylePickerRow(
                        selectedMotionStyle = settings.themeMotionStyle,
                        onSelectMotionStyle = { stateHolder.updateSettings { copy(themeMotionStyle = it) } }
                    )

                    if (surfaceStyle != ThemeSurfaceStyle.SOLID && settings.widgetBlurEnabled) {
                        SettingsGroupSubheader("Wallpaper Blur Polish")
                        SettingSliderRow(
                            title = "Glass vibrancy",
                            subtitle = "Boosts wallpaper saturation through blurred cards (100% = neutral)",
                            value = settings.widgetBlurVibrancyPercent,
                            min = ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
                            max = ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT,
                            step = ThemeAppearanceConfig.GLASS_VIBRANCY_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = { stateHolder.updateClampedInt(it, ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT, ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(widgetBlurVibrancyPercent = it) } }
                        )
                        SettingToggleRow(
                            title = "Subtle frost grain",
                            subtitle = "Adds fine acrylic texture over blurred glass to prevent banding",
                            checked = settings.widgetBlurGrainEnabled,
                            onCheckedChange = { stateHolder.updateSettings { copy(widgetBlurGrainEnabled = it) } }
                        )
                    }

                    SettingsGroupSubheader("System Bars")
                    SettingToggleRow(
                        title = "Transparent status bar",
                        subtitle = "Show wallpaper behind the top status bar (off = solid black bar)",
                        checked = settings.transparentStatusBar,
                        onCheckedChange = { stateHolder.updateSettings { copy(transparentStatusBar = it) } }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingToggleRow(
                        title = "Transparent navigation bar",
                        subtitle = "Show wallpaper behind the bottom navigation bar (off = solid black bar)",
                        checked = settings.transparentNavigationBar,
                        onCheckedChange = { stateHolder.updateSettings { copy(transparentNavigationBar = it) } }
                    )
                }
            }
        }

        val isCustomThemeAndSurfaces = settings.themeMode != themeDefaults.themeMode ||
            settings.transparentSurfaces != themeDefaults.transparentSurfaces ||
            settings.useAmoledInDarkMode != themeDefaults.useAmoledInDarkMode ||
            settings.themeAccent != themeDefaults.themeAccent ||
            settings.themeSchemeStyle != themeDefaults.themeSchemeStyle ||
            settings.customAccentColorArgb != themeDefaults.customAccentColorArgb ||
            settings.wallpaperSwatchIndex != themeDefaults.wallpaperSwatchIndex ||
            settings.themeContrast != themeDefaults.themeContrast ||
            settings.themeSurfaceTint != themeDefaults.themeSurfaceTint ||
            settings.themeMotionStyle != themeDefaults.themeMotionStyle ||
            settings.transitionDurationMs != themeDefaults.transitionDurationMs ||
            settings.themeFontStyle != themeDefaults.themeFontStyle ||
            settings.themeTextScalePercent != themeDefaults.themeTextScalePercent ||
            settings.themePrimaryTextOpacityPercent != themeDefaults.themePrimaryTextOpacityPercent ||
            settings.themeSecondaryTextOpacityPercent != themeDefaults.themeSecondaryTextOpacityPercent ||
            settings.homeTextOpacityPercent != themeDefaults.homeTextOpacityPercent ||
            settings.surfaceOpacityPercent != themeDefaults.surfaceOpacityPercent ||
            settings.glassBlurRadiusDp != themeDefaults.glassBlurRadiusDp ||
            settings.blurBehindFolder != themeDefaults.blurBehindFolder ||
            settings.blurBehindAppDrawer != themeDefaults.blurBehindAppDrawer ||
            settings.cardCornerRadiusDp != themeDefaults.cardCornerRadiusDp ||
            settings.showWidgetBorders != themeDefaults.showWidgetBorders ||
            settings.widgetBlurEnabled != themeDefaults.widgetBlurEnabled ||
            settings.widgetBlurRadiusDp != themeDefaults.widgetBlurRadiusDp ||
            settings.widgetBlurVibrancyPercent != themeDefaults.widgetBlurVibrancyPercent ||
            settings.widgetBlurGrainEnabled != themeDefaults.widgetBlurGrainEnabled ||
            settings.transparentStatusBar != themeDefaults.transparentStatusBar ||
            settings.transparentNavigationBar != themeDefaults.transparentNavigationBar ||
            !settings.themeColorOverrides.isEmpty ||
            !settings.surfaceColorOverrides.isEmpty ||
            !settings.lightThemeAdjustments.isEmpty ||
            !settings.darkThemeAdjustments.isEmpty

        Spacer(modifier = Modifier.height(8.dp))
        ActionMenuRow(
            iconRes = R.drawable.ic_refresh,
            label = if (isCustomThemeAndSurfaces) {
                "Reset theme & surfaces to defaults"
            } else {
                "Theme & surfaces (at defaults)"
            },
            tint = if (isCustomThemeAndSurfaces) palette.primary else palette.textMuted
        ) {
            if (isCustomThemeAndSurfaces) {
                stateHolder.resetThemeAndSurfacesToDefaults()
                onShowToast("Theme & surfaces reset to defaults")
            } else {
                onShowToast("Theme & surfaces are already at defaults")
            }
        }
    }
}


