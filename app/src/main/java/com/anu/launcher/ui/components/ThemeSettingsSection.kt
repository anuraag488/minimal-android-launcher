package com.anu.launcher.ui.components

import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalWallpaperBlurStatus
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.ui.theme.WallpaperBlurStatus
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.data.resetThemeAndSurfacesToDefaults
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeSchemeStyleOption

@Composable
internal fun ThemeAndSystemBarsSettingsSection(
    stateHolder: LauncherStateHolder,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onRequestWallpaperBlurPermission: () -> Unit = {},
    onShowToast: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val settings = stateHolder.state.settings
    val palette = LocalLauncherPalette.current
    val widgetBlurStatus = LocalWallpaperBlurStatus.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_wallpaper,
        title = "Theme & Surfaces",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Theme & Glass", addTopDivider = false)
        val previewSurfaceLabel = buildString {
            append(settings.themeMode.label)
            if (settings.transparentSurfaces) {
                append(if (palette.isDark && settings.useAmoledInDarkMode) " • Smoked glass" else " • Glass")
            } else if (palette.isDark && settings.useAmoledInDarkMode) {
                append(" • AMOLED")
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
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Surface mode",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Choose System, Light, or Dark surfaces independently of AMOLED, glass transparency, and color palette",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(8.dp))

        ThemeModePickerRow(
            selectedMode = settings.themeMode,
            onSelectMode = { stateHolder.updateSettings { copy(themeMode = it) } }
        )

        if (settings.themeMode != ThemeModeOption.LIGHT) {
            Spacer(modifier = Modifier.height(8.dp))
            SettingToggleRow(
                title = "Use AMOLED black in dark mode",
                subtitle = if (settings.transparentSurfaces) {
                    "Deepens dark frosted glass into pure-black smoked glass"
                } else {
                    "Switch to pure black OLED surfaces whenever dark mode is active"
                },
                checked = settings.useAmoledInDarkMode,
                onCheckedChange = { stateHolder.updateSettings { copy(useAmoledInDarkMode = it) } }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Transparent frosted glass",
            subtitle = "Apply layered frosted glass surfaces across App Drawer, Folders, Smart Hub, Menus & Dialogs",
            checked = settings.transparentSurfaces,
            onCheckedChange = { stateHolder.updateSettings { copy(transparentSurfaces = it) } }
        )

        if (settings.transparentSurfaces) {
            Spacer(modifier = Modifier.height(6.dp))
            SettingSliderRow(
                title = "Backdrop glass blur",
                subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    "Live frosted blur behind App Drawer, Folders, Menus & Dialogs (0dp = crisp)"
                } else {
                    "Requires Android 12+ for hardware backdrop blur"
                },
                value = settings.glassBlurRadiusDp,
                min = ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
                max = ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP,
                step = ThemeAppearanceConfig.GLASS_BLUR_STEP_DP,
                valueSuffix = "dp",
                onValueChange = { stateHolder.setGlassBlurRadiusDp(it) }
            )
            if (settings.glassBlurRadiusDp > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                SettingToggleRow(
                    title = "Blur behind Folders",
                    subtitle = "Blur the Home screen behind open folder popups (off = blur inside folder only)",
                    checked = settings.blurBehindFolder,
                    onCheckedChange = { stateHolder.updateSettings { copy(blurBehindFolder = it) } }
                )
                Spacer(modifier = Modifier.height(4.dp))
                SettingToggleRow(
                    title = "Blur behind App Drawer",
                    subtitle = "Blur the Home screen behind open App Drawer (off = blur inside drawer only)",
                    checked = settings.blurBehindAppDrawer,
                    onCheckedChange = { stateHolder.updateSettings { copy(blurBehindAppDrawer = it) } }
                )
            }
        }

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
                    if (settings.themeSchemeStyle == ThemeSchemeStyleOption.TONAL_SPOT) {
                        "Follows Android 12+ system Material You dynamic colors across any surface"
                    } else {
                        "Seeds MaterialKolor ${settings.themeSchemeStyle.label} from your live Android Material You palette"
                    }
                } else {
                    "Falls back to MaterialKolor ${settings.themeSchemeStyle.label} wallpaper colors on Android 11 and below"
                }
                ThemeAccentOption.WALLPAPER ->
                    "Extracts up to 6 wallpaper colors and builds a Material 3 ${settings.themeSchemeStyle.label} palette (HCT)"
                ThemeAccentOption.CUSTOM ->
                    "Builds a Material 3 ${settings.themeSchemeStyle.label} palette (HCT) from your custom seed color"
                ThemeAccentOption.MONO ->
                    "Clean neutral Material 3 Monochrome palette with contrast tuning"
                else ->
                    "Generates a Material 3 ${settings.themeSchemeStyle.label} palette (HCT) from ${settings.themeAccent.label}"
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

        if (settings.themeAccent != ThemeAccentOption.MONO) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Scheme style",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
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
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Contrast level",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Boosts WCAG text, accent & border legibility across tonal and glass surfaces",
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
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Control how much accent or wallpaper color tints cards, drawer & glass surfaces",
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
            text = "Motion style",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Expressive uses spring physics; automatically switches to calm Standard when system animations are disabled",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        ThemeMotionStylePickerRow(
            selectedMotionStyle = settings.themeMotionStyle,
            onSelectMotionStyle = { stateHolder.updateSettings { copy(themeMotionStyle = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Font style",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Applies across Home, App Drawer, Folders, Smart Hub & Dialogs with M3 Expressive emphasized headings",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        ThemeFontStylePickerRow(
            selectedFontStyle = settings.themeFontStyle,
            onSelectFontStyle = { stateHolder.updateSettings { copy(themeFontStyle = it) } }
        )

        SettingsGroupSubheader("Surfaces & Corners")
        SettingSliderRow(
            title = if (settings.transparentSurfaces) "Glass frost density" else "Surface opacity",
            subtitle = if (settings.transparentSurfaces) {
                "Dial frosted glass tint across App Drawer, Folders, Menus & Cards (0% = ultra clear)"
            } else {
                "Adjust translucency across widgets, folders, cards & drawer (0% = clear widgets)"
            },
            value = settings.surfaceOpacityPercent,
            min = ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            max = ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT,
            step = ThemeAppearanceConfig.SURFACE_OPACITY_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { stateHolder.setSurfaceOpacityPercent(it) }
        )

        SettingSliderRow(
            title = "Corner radius (cards, dialogs & search)",
            subtitle = "Roundness of Smart Hub, widgets, dialogs, folders, popups & search bars (0dp = sharp)",
            value = settings.cardCornerRadiusDp,
            min = NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            max = NotificationWidgetConfig.MAX_CORNER_RADIUS_DP,
            step = NotificationWidgetConfig.CORNER_RADIUS_STEP_DP,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setCardCornerRadiusDp(it) }
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingToggleRow(
            title = if (settings.transparentSurfaces) "Frosted glass widget frames" else "Show widget borders",
            subtitle = if (settings.transparentSurfaces) {
                "Wrap Smart Hub and App Drawer widgets in a subtle frosted glass rim (off = floating clear)"
            } else {
                "Display subtle outlines around the Smart Hub and App Drawer widgets"
            },
            checked = settings.showWidgetBorders,
            onCheckedChange = { stateHolder.updateSettings { copy(showWidgetBorders = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Vibrant wallpaper blur (built-in surfaces)",
            subtitle = "Automatically blurs your system wallpaper behind Smart Hub, App Drawer, Folders, A–Z Pad & Menus (cross-fades smoothly on wallpaper change)",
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
                        text = "Live wallpaper active — automatic blur requires a static wallpaper; using frosted glass tint.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textHint
                    )
                }
                else -> Unit
            }
            Spacer(modifier = Modifier.height(4.dp))
            SettingSliderRow(
                title = "Wallpaper blur radius",
                subtitle = "Blur strength behind Smart Hub, App Drawer, Folders & Menus",
                value = settings.widgetBlurRadiusDp,
                min = ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
                max = ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP,
                step = ThemeAppearanceConfig.WIDGET_BLUR_STEP_DP,
                valueSuffix = "dp",
                onValueChange = { stateHolder.setWidgetBlurRadiusDp(it) }
            )
            SettingSliderRow(
                title = "Glass vibrancy",
                subtitle = "Boosts wallpaper color saturation through blurred glass so cards stay rich instead of muddy (100% = neutral)",
                value = settings.widgetBlurVibrancyPercent,
                min = ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
                max = ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT,
                step = ThemeAppearanceConfig.GLASS_VIBRANCY_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.setWidgetBlurVibrancyPercent(it) }
            )
            SettingToggleRow(
                title = "Subtle frost grain",
                subtitle = "Adds fine frosted acrylic texture over blurred glass to prevent gradient banding",
                checked = settings.widgetBlurGrainEnabled,
                onCheckedChange = { stateHolder.updateSettings { copy(widgetBlurGrainEnabled = it) } }
            )
        }

        // Blur behind Folders / App Drawer moved under transparentSurfaces && glassBlurRadiusDp > 0 above

        SettingsGroupSubheader("System Bars")
        SettingToggleRow(
            title = "Transparent status bar",
            subtitle = "Show wallpaper behind the top status bar (turn off for a solid black bar)",
            checked = settings.transparentStatusBar,
            onCheckedChange = { stateHolder.updateSettings { copy(transparentStatusBar = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Transparent navigation bar",
            subtitle = "Show wallpaper behind the bottom navigation bar (turn off for a solid black bar)",
            checked = settings.transparentNavigationBar,
            onCheckedChange = { stateHolder.updateSettings { copy(transparentNavigationBar = it) } }
        )

        val themeDefaults = DefaultLauncherSettings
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
            settings.themeFontStyle != themeDefaults.themeFontStyle ||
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
            settings.transparentNavigationBar != themeDefaults.transparentNavigationBar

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
