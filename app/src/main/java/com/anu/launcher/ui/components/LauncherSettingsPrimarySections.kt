package com.anu.launcher.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.DrawerAzPadPosition
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerControlBarButton
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WallpaperColorSource
import com.anu.launcher.model.WallpaperThemeVariant
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchStyleOption
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalWallpaperBlurStatus
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.ui.theme.WallpaperBlurStatus
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartFolders

@Composable
internal fun SettingsGroupSubheader(
    title: String,
    addTopDivider: Boolean = true
) {
    val palette = LocalLauncherPalette.current
    if (addTopDivider) {
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(10.dp))
    }
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = palette.primary
    )
    Spacer(modifier = Modifier.height(6.dp))
}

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
        ThemeLivePreviewCard(
            cornerRadiusDp = settings.notificationCornerRadiusDp,
            themeModeLabel = settings.themeMode.label,
            contrastLabel = settings.themeContrast.label
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Perceptual OKLCH tonal & glass engine applied across Home, Drawer, Folders, A–Z Pad & Smart Hub",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(8.dp))

        ThemeModePickerRow(
            selectedMode = settings.themeMode,
            onSelectMode = { stateHolder.setThemeMode(it) }
        )

        if (settings.themeMode == ThemeModeOption.SYSTEM) {
            Spacer(modifier = Modifier.height(8.dp))
            SettingToggleRow(
                title = "Use AMOLED black in dark mode",
                subtitle = "Switch to pure black OLED surfaces whenever the system is in Dark theme",
                checked = settings.useAmoledInSystemDark,
                onCheckedChange = { stateHolder.setUseAmoledInSystemDark(it) }
            )
        }

        if (settings.themeMode == ThemeModeOption.TRANSPARENT) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Frosted glass tone",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            WallpaperVariantPickerRow(
                selectedVariant = if (settings.wallpaperThemeVariant == WallpaperThemeVariant.AMOLED) {
                    WallpaperThemeVariant.DARK
                } else {
                    settings.wallpaperThemeVariant
                },
                onSelectVariant = { stateHolder.setWallpaperThemeVariant(it) }
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "System follows device Light / Dark mode; Home icon labels automatically stay crisp against your wallpaper",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textHint
            )

            Spacer(modifier = Modifier.height(8.dp))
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

            if (palette.extractedWallpaperColors.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                ExtractedWallpaperColorsStrip(
                    swatches = palette.extractedWallpaperColors
                )
            }
        }

        if (settings.themeMode == ThemeModeOption.WALLPAPER) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Wallpaper theme variant",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            WallpaperVariantPickerRow(
                selectedVariant = settings.wallpaperThemeVariant,
                includeAmoled = true,
                onSelectVariant = { stateHolder.setWallpaperThemeVariant(it) }
            )
            if (settings.wallpaperThemeVariant == WallpaperThemeVariant.SYSTEM) {
                Spacer(modifier = Modifier.height(6.dp))
                SettingToggleRow(
                    title = "Use AMOLED black in dark mode",
                    subtitle = "Use pure black OLED surfaces with dynamic wallpaper accents when system dark mode is active",
                    checked = settings.useAmoledInSystemDark,
                    onCheckedChange = { stateHolder.setUseAmoledInSystemDark(it) }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Wallpaper color source",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            WallpaperColorSourcePickerRow(
                selectedSource = settings.wallpaperColorSource,
                supportsMaterialYou = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                onSelectSource = { stateHolder.setWallpaperColorSource(it) }
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (settings.wallpaperColorSource == WallpaperColorSource.DIRECT) {
                    "Extracts primary, secondary & tertiary colors directly from your wallpaper on all Android versions"
                } else {
                    "Follows Android 12+ system Wallpaper & style Material You palette"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textHint
            )

            Spacer(modifier = Modifier.height(8.dp))
            ExtractedWallpaperColorsStrip(
                swatches = palette.extractedWallpaperColors
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Accent color",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        ThemeAccentPickerRow(
            selectedAccent = settings.themeAccent,
            isDark = palette.isDark,
            onSelectAccent = { stateHolder.setThemeAccent(it) }
        )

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
            onSelectContrast = { stateHolder.setThemeContrast(it) }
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
            onSelectTint = { stateHolder.setThemeSurfaceTint(it) }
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
            onSelectMotionStyle = { stateHolder.setThemeMotionStyle(it) }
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
            onSelectFontStyle = { stateHolder.setThemeFontStyle(it) }
        )

        SettingsGroupSubheader("Surfaces & Corners")
        SettingSliderRow(
            title = if (settings.themeMode == ThemeModeOption.TRANSPARENT) "Glass frost density" else "Surface opacity",
            subtitle = if (settings.themeMode == ThemeModeOption.TRANSPARENT) {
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
            value = settings.notificationCornerRadiusDp,
            min = NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            max = NotificationWidgetConfig.MAX_CORNER_RADIUS_DP,
            step = NotificationWidgetConfig.CORNER_RADIUS_STEP_DP,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setNotificationCornerRadiusDp(it) }
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingToggleRow(
            title = if (settings.themeMode == ThemeModeOption.TRANSPARENT) "Frosted glass widget frames" else "Show widget borders",
            subtitle = if (settings.themeMode == ThemeModeOption.TRANSPARENT) {
                "Wrap Smart Hub and App Drawer widgets in a subtle frosted glass rim (off = floating clear)"
            } else {
                "Display subtle outlines around the Smart Hub and App Drawer widgets"
            },
            checked = settings.showWidgetBorders,
            onCheckedChange = { stateHolder.setShowWidgetBorders(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Vibrant wallpaper blur (built-in surfaces)",
            subtitle = "Automatically blurs your system wallpaper behind Smart Hub, App Drawer, Folders, A–Z Pad & Menus (cross-fades smoothly on wallpaper change)",
            checked = settings.widgetBlurEnabled,
            onCheckedChange = { enabled ->
                stateHolder.setWidgetBlurEnabled(enabled)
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
                onCheckedChange = { stateHolder.setWidgetBlurGrainEnabled(it) }
            )
        }

        SettingsGroupSubheader("System Bars")
        SettingToggleRow(
            title = "Transparent status bar",
            subtitle = "Show wallpaper behind the top status bar (turn off for a solid black bar)",
            checked = settings.transparentStatusBar,
            onCheckedChange = { stateHolder.setTransparentStatusBar(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Transparent navigation bar",
            subtitle = "Show wallpaper behind the bottom navigation bar (turn off for a solid black bar)",
            checked = settings.transparentNavigationBar,
            onCheckedChange = { stateHolder.setTransparentNavigationBar(it) }
        )

        val themeDefaults = com.anu.launcher.model.LauncherSettings()
        val isCustomThemeAndSurfaces = settings.themeMode != themeDefaults.themeMode ||
            settings.wallpaperThemeVariant != themeDefaults.wallpaperThemeVariant ||
            settings.useAmoledInSystemDark != themeDefaults.useAmoledInSystemDark ||
            settings.wallpaperColorSource != themeDefaults.wallpaperColorSource ||
            settings.themeAccent != themeDefaults.themeAccent ||
            settings.themeContrast != themeDefaults.themeContrast ||
            settings.themeSurfaceTint != themeDefaults.themeSurfaceTint ||
            settings.themeMotionStyle != themeDefaults.themeMotionStyle ||
            settings.themeFontStyle != themeDefaults.themeFontStyle ||
            settings.surfaceOpacityPercent != themeDefaults.surfaceOpacityPercent ||
            settings.glassBlurRadiusDp != themeDefaults.glassBlurRadiusDp ||
            settings.notificationCornerRadiusDp != themeDefaults.notificationCornerRadiusDp ||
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

@Composable
internal fun HomeGridSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val homePages = launcherState.pages
    val primaryPageIndex = launcherState.safePrimaryPageIndex
    val palette = LocalLauncherPalette.current
    val isCustomSpacing = settings.homeHorizontalMarginDp != LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP ||
        settings.homeVerticalMarginDp != LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP ||
        settings.iconTilePaddingDp != LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP ||
        settings.widgetPaddingDp != LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_home,
        title = "Home Screen",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Grid & Pages", addTopDivider = false)
        GridStepperRow(
            title = "Home columns",
            value = settings.homeColumns,
            min = HomeGridConfig.MIN_COLUMNS,
            max = HomeGridConfig.MAX_COLUMNS,
            onChange = { newCols -> stateHolder.setHomeGridSize(newCols, settings.homeRows) }
        )
        GridStepperRow(
            title = "Home rows",
            value = settings.homeRows,
            min = HomeGridConfig.MIN_ROWS,
            max = HomeGridConfig.MAX_ROWS,
            onChange = { newRows -> stateHolder.setHomeGridSize(settings.homeColumns, newRows) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingToggleRow(
            title = "Lock layout editing",
            subtitle = "Prevent moving, resizing, adding, or removing items on Home, Drawer & Folders (external apps can still request shortcuts & widgets)",
            checked = settings.lockLayoutEditing,
            onCheckedChange = { locked ->
                stateHolder.setLockLayoutEditing(locked)
                uiCallbacks.onShowToast(if (locked) "Layout editing locked" else "Layout editing unlocked")
            }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Sub-grid positioning (0.5 cell)",
            subtitle = "Place icons & folders on half-cell steps; widgets always support 0.5-cell sub-grid resizing",
            checked = settings.subGridPositioning,
            onCheckedChange = { stateHolder.setSubGridPositioning(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show page indicator",
            subtitle = "Display page indicator dots at the bottom of multi-page Home screens",
            checked = settings.showPageIndicator,
            onCheckedChange = { stateHolder.setShowPageIndicator(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Auto-remove empty pages",
            subtitle = "Automatically delete Home pages once all items are moved or removed from them",
            checked = settings.autoRemoveEmptyPages,
            onCheckedChange = { stateHolder.setAutoRemoveEmptyPages(it) }
        )



        if (homePages.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Vertical scroll per page",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = "Allow individual Home pages to scroll vertically for extra rows of apps & widgets",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                homePages.forEachIndexed { idx, page ->
                    val mainTag = if (idx == primaryPageIndex && homePages.size > 1) " (Main)" else ""
                    SettingToggleRow(
                        title = "Page ${idx + 1}$mainTag",
                        subtitle = if (page.verticalScrollEnabled) "Scrolls vertically" else "Fixed single screen",
                        checked = page.verticalScrollEnabled,
                        onCheckedChange = { enabled -> stateHolder.setPageVerticalScrollEnabled(idx, enabled) }
                    )
                }
            }
        }

        SettingsGroupSubheader("Margins & Padding")
        SettingSliderRow(
            title = "Home side margin",
            subtitle = "Left & right edge padding on Home pages",
            value = settings.homeHorizontalMarginDp,
            min = LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP,
            max = LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP,
            step = 2,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setHomeHorizontalMarginDp(it) }
        )

        SettingSliderRow(
            title = "Home top & bottom margin",
            subtitle = "Vertical edge padding on Home pages",
            value = settings.homeVerticalMarginDp,
            min = LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
            max = LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP,
            step = 2,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setHomeVerticalMarginDp(it) }
        )

        SettingSliderRow(
            title = "Icon tile padding",
            subtitle = "Inner spacing around icons & labels on Home and Drawer",
            value = settings.iconTilePaddingDp,
            min = LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
            max = LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP,
            step = 1,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setIconTilePaddingDp(it) }
        )

        SettingSliderRow(
            title = "Widget padding",
            subtitle = "Transparent outer spacing around Home, Folder, and built-in widgets (0dp = edge-to-edge)",
            value = settings.widgetPaddingDp,
            min = LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            max = LayoutSpacingConfig.MAX_WIDGET_PADDING_DP,
            step = 1,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setWidgetPaddingDp(it) }
        )

        if (isCustomSpacing) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = {
                    stateHolder.resetLayoutSpacing()
                    uiCallbacks.onShowToast("Margins & padding reset to defaults")
                }) {
                    Text("Reset spacing to defaults", color = palette.primary)
                }
            }
        }
    }
}

@Composable
internal fun AppDrawerSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) {
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val pinnedDrawerItemCount = launcherState.orderedPinnedDrawerItemTokens().size
    val palette = LocalLauncherPalette.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_apps,
        title = "App Drawer",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Layout & Scroll", addTopDivider = false)
        Text(
            text = "App Drawer layout",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Display the App Drawer as a classic icon grid or space-saving compact chips",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DrawerLayoutStyle.entries.forEach { option ->
                val isSelected = option == settings.drawerLayoutStyle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { stateHolder.setDrawerLayoutStyle(option) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        if (settings.drawerLayoutStyle == DrawerLayoutStyle.COMPACT_CHIPS) {
            Spacer(modifier = Modifier.height(6.dp))
            GridStepperRow(
                title = if (settings.drawerCompactChipColumns == CompactChipConfig.AUTO_COLUMNS) {
                    "Chip columns (Auto)"
                } else {
                    "Chip columns"
                },
                value = settings.drawerCompactChipColumns,
                min = CompactChipConfig.AUTO_COLUMNS,
                max = CompactChipConfig.MAX_COLUMNS,
                step = 1,
                onChange = { stateHolder.setDrawerCompactChipColumns(it) }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        GridStepperRow(
            title = if (settings.drawerLayoutStyle == DrawerLayoutStyle.COMPACT_CHIPS) "Drawer columns (Icon grid)" else "Drawer columns",
            value = settings.drawerColumns,
            min = HomeGridConfig.MIN_DRAWER_COLUMNS,
            max = HomeGridConfig.MAX_DRAWER_COLUMNS,
            onChange = { stateHolder.setDrawerColumns(it) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingSliderRow(
            title = "App Drawer height",
            subtitle = "Dock the drawer at the bottom at reduced height for easier thumb reach (100% = full screen)",
            value = settings.drawerHeightPercent,
            min = DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
            max = DrawerLayoutConfig.MAX_HEIGHT_PERCENT,
            step = DrawerLayoutConfig.HEIGHT_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { stateHolder.setDrawerHeightPercent(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Scroll to expand drawer height",
            subtitle = if (settings.drawerHeightPercent < 100) {
                "Smoothly expand compact drawer up to full height while scrolling through apps"
            } else {
                "Applies when App Drawer height is set below 100%"
            },
            checked = settings.drawerScrollToExpandHeight,
            onCheckedChange = { stateHolder.setDrawerScrollToExpandHeight(it) }
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Drawer scroll behavior",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Choose continuous smooth scrolling, row-aligned snapping, or vertical page-by-page snapping",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DrawerScrollMode.entries.forEach { mode ->
                val isSelected = mode == settings.drawerScrollMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { stateHolder.setDrawerScrollMode(mode) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        SettingsGroupSubheader("Controls & Navigation")
        SettingToggleRow(
            title = "Show App Drawer bottom bar",
            subtitle = "Display the Search, Sort, Filter & Menu control bar in App Drawer (Search still opens temporarily from gestures)",
            checked = settings.showDrawerBottomBar,
            onCheckedChange = { stateHolder.setShowDrawerBottomBar(it) }
        )

        if (settings.showDrawerBottomBar) {
            Spacer(modifier = Modifier.height(10.dp))
            val orderedBarButtons = remember(settings.drawerBottomBarOrder) {
                DrawerControlBarButton.sanitizeOrder(settings.drawerBottomBarOrder)
            }
            val isCustomBarConfig = orderedBarButtons != DrawerControlBarButton.DEFAULT_ORDER ||
                settings.hiddenDrawerBottomBarButtons.isNotEmpty()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bottom bar buttons",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Drag handles to rearrange buttons left → right, or tap the eye icon to hide",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
                if (isCustomBarConfig) {
                    TextButton(
                        onClick = {
                            stateHolder.resetDrawerBottomBarButtons()
                            uiCallbacks.onShowToast("Bottom bar buttons reset to default")
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Reset", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            val barHaptic = LocalHapticFeedback.current
            val barDensity = LocalDensity.current
            val barLayoutDir = LocalLayoutDirection.current
            val barRowGapPx = with(barDensity) { 6.dp.toPx() }
            val barHandleWidthPx = with(barDensity) { 48.dp.toPx() }
            var localBarOrder by remember { mutableStateOf(orderedBarButtons) }
            var draggingBarBtn by remember { mutableStateOf<DrawerControlBarButton?>(null) }
            var barDragOffsetY by remember { mutableFloatStateOf(0f) }
            var barRowHeightPx by remember { mutableIntStateOf(0) }
            val latestOrderedBarButtons by rememberUpdatedState(orderedBarButtons)
            val latestOnReorderBar by rememberUpdatedState<(List<DrawerControlBarButton>) -> Unit>({ stateHolder.setDrawerBottomBarOrder(it) })

            LaunchedEffect(orderedBarButtons) {
                if (draggingBarBtn == null) {
                    localBarOrder = orderedBarButtons
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(barRowGapPx, barHandleWidthPx, barLayoutDir) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val fromStartX = if (barLayoutDir == LayoutDirection.Rtl) {
                                size.width - down.position.x
                            } else {
                                down.position.x
                            }
                            if (fromStartX > barHandleWidthPx || localBarOrder.size < 2) {
                                return@awaitEachGesture
                            }
                            val stepPx = (barRowHeightPx + barRowGapPx).coerceAtLeast(44f)
                            val startIdx = (down.position.y / stepPx).toInt().coerceIn(0, localBarOrder.lastIndex)
                            val targetBtn = localBarOrder[startIdx]
                            down.consume()

                            var curIdx = startIdx
                            val startY = down.position.y
                            draggingBarBtn = targetBtn
                            barDragOffsetY = 0f
                            barHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                    val totalDeltaY = change.position.y - startY
                                    var visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                    while (visualY > stepPx * 0.5f && curIdx < localBarOrder.lastIndex) {
                                        val mutable = localBarOrder.toMutableList()
                                        mutable.add(curIdx + 1, mutable.removeAt(curIdx))
                                        localBarOrder = mutable
                                        curIdx++
                                        visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                        barHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    while (visualY < -stepPx * 0.5f && curIdx > 0) {
                                        val mutable = localBarOrder.toMutableList()
                                        mutable.add(curIdx - 1, mutable.removeAt(curIdx))
                                        localBarOrder = mutable
                                        curIdx--
                                        visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                        barHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    val minVisual = -(curIdx * stepPx) - stepPx * 0.2f
                                    val maxVisual = ((localBarOrder.lastIndex - curIdx) * stepPx) + stepPx * 0.2f
                                    barDragOffsetY = visualY.coerceIn(minVisual, maxVisual)
                                }
                            } finally {
                                draggingBarBtn = null
                                barDragOffsetY = 0f
                                if (localBarOrder != latestOrderedBarButtons) {
                                    latestOnReorderBar(localBarOrder)
                                }
                            }
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                localBarOrder.forEachIndexed { idx, btn ->
                    key(btn) {
                        val isHidden = !settings.isDrawerBottomBarButtonVisible(btn)
                        val isDragging = draggingBarBtn == btn
                        val btnIconRes = when (btn) {
                            DrawerControlBarButton.SEARCH -> R.drawable.ic_search
                            DrawerControlBarButton.SORT -> R.drawable.ic_sort
                            DrawerControlBarButton.FILTER -> R.drawable.ic_filter_list
                            DrawerControlBarButton.MENU -> R.drawable.ic_more_vert
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 2f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragging) barDragOffsetY else 0f
                                    scaleX = if (isDragging) 1.02f else 1f
                                    scaleY = if (isDragging) 1.02f else 1f
                                }
                                .onSizeChanged { if (it.height > 0) barRowHeightPx = it.height }
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when {
                                        isDragging -> palette.primaryContainer.copy(alpha = 0.45f)
                                        isHidden -> palette.cardSurfaceSubtle
                                        else -> palette.cardSurfaceElevated
                                    }
                                )
                                .border(
                                    width = if (isDragging) 1.5.dp else 0.75.dp,
                                    color = if (isDragging) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_drag_handle),
                                    contentDescription = "Drag ${btn.label} to reorder",
                                    tint = if (isDragging) palette.primary else palette.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "${idx + 1}.",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isHidden) palette.textHint else palette.primary,
                                modifier = Modifier.width(20.dp)
                            )
                            Icon(
                                painter = painterResource(btnIconRes),
                                contentDescription = null,
                                tint = if (isHidden) palette.textHint else palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isHidden) "${btn.label} (Hidden)" else btn.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (isHidden) palette.textHint else palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { stateHolder.toggleDrawerBottomBarButtonVisibility(btn) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    painter = painterResource(if (isHidden) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                    contentDescription = if (isHidden) "Show ${btn.label}" else "Hide ${btn.label}",
                                    tint = if (isHidden) palette.textHint else palette.primary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        Text(
            text = "Drawer search bar position",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Place the search bar & menu at the bottom of the App Drawer for one-handed reach",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DrawerSearchBarPosition.entries.forEach { pos ->
                val isSelected = pos == settings.drawerSearchBarPosition
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { stateHolder.setDrawerSearchBarPosition(pos) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pos.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Search keyboard",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Use Android's system keyboard or an instant built-in QWERTY / T9 keypad (with live switcher & T9 app/contact/phone matching)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DrawerKeyboardMode.entries.forEach { kbMode ->
                val isSelected = kbMode == settings.drawerKeyboardMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { stateHolder.setDrawerKeyboardMode(kbMode) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = kbMode.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "A–Z fast-scroll rail",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Scrub along the left/right edge, or choose Pad for a floating search button in App Drawer & widget (tap to search, swipe up/hold for A–Z pad, swipe outside pad for all apps)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DrawerAzRailPosition.entries.forEach { pos ->
                val isSelected = pos == settings.drawerAzRailPosition
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { stateHolder.setDrawerAzRailPosition(pos) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pos.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        if (settings.drawerAzRailPosition == DrawerAzRailPosition.PAD) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Controls position (Search, Filter & Menu)",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = "Keep Search / A–Z, Filter, and 3-dot menu buttons together on the left, center, or right",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrawerAzPadPosition.entries.forEach { padPos ->
                    val isSelected = padPos == settings.drawerAzPadPosition
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) palette.primary else palette.borderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { stateHolder.setDrawerAzPadPosition(padPos) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = padPos.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            SettingSliderRow(
                title = "A–Z pad width",
                subtitle = "Adjust width of the floating A–Z letter pad for easier one-handed reach",
                value = settings.drawerAzPadWidthPercent,
                min = DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
                max = DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT,
                step = DrawerLayoutConfig.AZ_PAD_WIDTH_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.setDrawerAzPadWidthPercent(it) }
            )

            Spacer(modifier = Modifier.height(6.dp))
            SettingToggleRow(
                title = "Dim background when pad opens",
                subtitle = "Darken the backdrop behind the floating A–Z pad while sliding over letters",
                checked = settings.drawerAzPadDimBackground,
                onCheckedChange = { stateHolder.setDrawerAzPadDimBackground(it) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Go-to-Top button",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Choose where the floating scroll-to-top button appears when scrolling the App Drawer",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DrawerScrollTopPosition.entries.forEach { topPos ->
                val isSelected = topPos == settings.drawerScrollTopPosition
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { stateHolder.setDrawerScrollTopPosition(topPos) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = topPos.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }



        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(8.dp))

        SettingToggleRow(
            title = "Reset sort to Smart on Back",
            subtitle = "Pressing Back while sorted by Name, Installed, or Updated returns to Smart sort",
            checked = settings.resetDrawerSortOnBack,
            onCheckedChange = { stateHolder.setResetDrawerSortOnBack(it) }
        )

        SettingsGroupSubheader("Content & Sections")
        SettingToggleRow(
            title = "Hide Home screen apps",
            subtitle = "Hide apps placed on Home pages (and Home folders) from App Drawer, Most Used, and Recently Used (they remain searchable)",
            checked = settings.hideHomeAppsInDrawer,
            onCheckedChange = { stateHolder.setHideHomeAppsInDrawer(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show sections in App Drawer",
            subtitle = "Separate Pinned, Folders, Notifications, Most Used, Recently Used, and Other Apps with headers and dividers",
            checked = settings.showDrawerSections,
            onCheckedChange = { stateHolder.setShowDrawerSections(it) }
        )

        Spacer(modifier = Modifier.height(10.dp))
        val orderedDrawerSections = remember(settings.drawerSectionOrder) {
            DrawerSectionOption.sanitizeOrder(settings.drawerSectionOrder)
        }
        val isCustomSectionConfig =
            orderedDrawerSections != DrawerSectionOption.DEFAULT_ORDER ||
                settings.hiddenDrawerSections.isNotEmpty()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "App Drawer section order",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "Drag handles up or down to reorder, or tap the eye icon to hide sections",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
            if (isCustomSectionConfig) {
                TextButton(
                    onClick = {
                        stateHolder.resetDrawerSectionOrder()
                        uiCallbacks.onShowToast("Drawer sections reset to default")
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        val haptic = LocalHapticFeedback.current
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val sectionRowGapPx = with(density) { 6.dp.toPx() }
        val handleHitWidthPx = with(density) { 48.dp.toPx() }
        var localOrder by remember { mutableStateOf(orderedDrawerSections) }
        var draggingSection by remember { mutableStateOf<DrawerSectionOption?>(null) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        var sectionRowHeightPx by remember { mutableIntStateOf(0) }
        val latestOrderedSections by rememberUpdatedState(orderedDrawerSections)
        val latestOnReorderSections by rememberUpdatedState<(List<DrawerSectionOption>) -> Unit>({ stateHolder.setDrawerSectionOrder(it) })

        LaunchedEffect(orderedDrawerSections) {
            if (draggingSection == null) {
                localOrder = orderedDrawerSections
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(sectionRowGapPx, handleHitWidthPx, layoutDirection) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val fromStartX = if (layoutDirection == LayoutDirection.Rtl) {
                            size.width - down.position.x
                        } else {
                            down.position.x
                        }
                        if (fromStartX > handleHitWidthPx || localOrder.size < 2) {
                            return@awaitEachGesture
                        }
                        val stepPx = (sectionRowHeightPx + sectionRowGapPx).coerceAtLeast(44f)
                        val startIdx = (down.position.y / stepPx).toInt().coerceIn(0, localOrder.lastIndex)
                        val targetSection = localOrder[startIdx]
                        down.consume()

                        var curIdx = startIdx
                        val startY = down.position.y
                        draggingSection = targetSection
                        dragOffsetY = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                change.consume()
                                val totalDeltaY = change.position.y - startY
                                var visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                while (visualY > stepPx * 0.5f && curIdx < localOrder.lastIndex) {
                                    val mutable = localOrder.toMutableList()
                                    mutable.add(curIdx + 1, mutable.removeAt(curIdx))
                                    localOrder = mutable
                                    curIdx++
                                    visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                while (visualY < -stepPx * 0.5f && curIdx > 0) {
                                    val mutable = localOrder.toMutableList()
                                    mutable.add(curIdx - 1, mutable.removeAt(curIdx))
                                    localOrder = mutable
                                    curIdx--
                                    visualY = totalDeltaY - (curIdx - startIdx) * stepPx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                val minVisual = -(curIdx * stepPx) - stepPx * 0.2f
                                val maxVisual = ((localOrder.lastIndex - curIdx) * stepPx) + stepPx * 0.2f
                                dragOffsetY = visualY.coerceIn(minVisual, maxVisual)
                            }
                        } finally {
                            draggingSection = null
                            dragOffsetY = 0f
                            if (localOrder != latestOrderedSections) {
                                latestOnReorderSections(localOrder)
                            }
                        }
                    }
                },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            localOrder.forEachIndexed { idx, section ->
                key(section) {
                    val isHidden = !settings.isDrawerSectionVisible(section)
                    val isDragging = draggingSection == section
                    val iconRes = when (section) {
                        DrawerSectionOption.PINNED -> R.drawable.ic_pin
                        DrawerSectionOption.NEWLY_INSTALLED -> R.drawable.ic_add
                        DrawerSectionOption.FOLDERS -> R.drawable.ic_folder
                        DrawerSectionOption.NOTIFICATIONS -> R.drawable.ic_notifications
                        DrawerSectionOption.MOST_USED -> R.drawable.ic_star
                        DrawerSectionOption.RECENT_SEARCHES -> R.drawable.ic_history
                        DrawerSectionOption.OTHER_APPS -> R.drawable.ic_apps
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 2f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            }
                            .onSizeChanged { if (it.height > 0) sectionRowHeightPx = it.height }
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isDragging -> palette.primaryContainer.copy(alpha = 0.45f)
                                    isHidden -> palette.cardSurfaceSubtle
                                    else -> palette.cardSurfaceElevated
                                }
                            )
                            .border(
                                width = if (isDragging) 1.5.dp else 0.75.dp,
                                color = if (isDragging) palette.primary else palette.borderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_drag_handle),
                                contentDescription = "Drag ${section.label} to reorder",
                                tint = if (isDragging) palette.primary else palette.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isHidden) palette.textHint else palette.primary,
                            modifier = Modifier.width(20.dp)
                        )
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = if (isHidden) palette.textHint else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isHidden) "${section.label} (Hidden)" else section.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = if (isHidden) palette.textHint else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { stateHolder.toggleDrawerSectionVisibility(section) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                painter = painterResource(if (isHidden) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                contentDescription = if (isHidden) "Show ${section.label}" else "Hide ${section.label}",
                                tint = if (isHidden) palette.textHint else palette.primary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        if (pinnedDrawerItemCount >= 2) {
            Spacer(modifier = Modifier.height(8.dp))
            ActionMenuRow(
                iconRes = R.drawable.ic_drag_handle,
                label = "Reorder pinned items ($pinnedDrawerItemCount)",
                tint = palette.primary
            ) {
                onDismiss()
                uiCallbacks.onOpenReorderPinnedItems()
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show Most Used folder in Drawer",
            subtitle = "Display an auto-updated Most Used smart folder (can also be pinned to Home)",
            checked = settings.showMostUsedFolderInDrawer,
            onCheckedChange = { stateHolder.setShowMostUsedFolderInDrawer(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show Notifications folder in Drawer",
            subtitle = "Display a live Notifications smart folder containing apps with active notifications (can also be pinned to Home)",
            checked = settings.showNotificationsFolderInDrawer,
            onCheckedChange = { stateHolder.setShowNotificationsFolderInDrawer(it) }
        )
    }
}

@Composable
internal fun FoldersSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val settings = stateHolder.state.settings
    val palette = LocalLauncherPalette.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_folder,
        title = "Folders & Smart Lists",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Folders", addTopDivider = false)
        GridStepperRow(
            title = "Folder grid columns",
            value = settings.folderColumns,
            min = FolderGridConfig.AUTO_COLUMNS,
            max = FolderGridConfig.MAX_COLUMNS,
            displayValue = FolderGridConfig.formatColumnsValue(settings.folderColumns),
            onDecrease = {
                stateHolder.setFolderColumns(FolderGridConfig.stepColumns(settings.folderColumns, -1))
            },
            onIncrease = {
                stateHolder.setFolderColumns(FolderGridConfig.stepColumns(settings.folderColumns, +1))
            },
            onChange = { stateHolder.setFolderColumns(it) }
        )
        Text(
            text = "0 = Auto (matches App Drawer columns)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )

        Spacer(modifier = Modifier.height(8.dp))

        GridStepperRow(
            title = "Folder grid rows",
            value = settings.folderRows,
            min = FolderGridConfig.AUTO_ROWS,
            max = FolderGridConfig.MAX_ROWS,
            displayValue = FolderGridConfig.formatRowsValue(settings.folderRows),
            onDecrease = {
                stateHolder.setFolderRows(FolderGridConfig.stepRows(settings.folderRows, -1))
            },
            onIncrease = {
                stateHolder.setFolderRows(FolderGridConfig.stepRows(settings.folderRows, +1))
            },
            onChange = { stateHolder.setFolderRows(it) }
        )
        Text(
            text = "0 = Auto (fits up to screen height); otherwise scrolls vertically",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Default folder sort order",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Order items inside folders (can also be overridden per folder via 3-dot → Folder settings)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FolderSortMode.entries.forEach { mode ->
                val isSelected = mode == settings.folderSortMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { stateHolder.setFolderSortMode(mode) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(8.dp))

        SettingToggleRow(
            title = "Show sections in folders",
            subtitle = "Separate Widgets, Folders, Apps, Shortcuts, and Contacts with headers and dividers inside folders",
            checked = settings.showFolderSections,
            onCheckedChange = { stateHolder.setShowFolderSections(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show sections in Most Used folder",
            subtitle = "Group Most Used folder items into Apps, Shortcuts, and Contacts sections",
            checked = settings.showMostUsedFolderSections,
            onCheckedChange = { stateHolder.setShowMostUsedFolderSections(it) }
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Hide folder items in App Drawer",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Hide apps, shortcuts, contacts, and nested folders placed inside folders from the App Drawer grid (they remain searchable)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HideFolderAppsMode.entries.forEach { mode ->
                val isSelected = mode == settings.hideFolderAppsMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { stateHolder.setHideFolderAppsMode(mode) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (settings.hideFolderAppsMode != HideFolderAppsMode.OFF) {
            Spacer(modifier = Modifier.height(8.dp))
            SettingToggleRow(
                title = "Also hide in Drawer Most Used & Recent",
                subtitle = "Prevent hidden folder items from appearing in the App Drawer's Most Used and Recently Used rows",
                checked = settings.hideFolderAppsInDrawerHighlights,
                onCheckedChange = { stateHolder.setHideFolderAppsInDrawerHighlights(it) }
            )
        }

        SettingsGroupSubheader("Most Used")
        Text(
            text = "Include in Most Used",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Choose which item types appear in Most Used (App Drawer & Smart Folder)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsFilterChip(
                label = "Apps",
                iconRes = R.drawable.ic_apps,
                selected = settings.mostUsedIncludeApps,
                onClick = { stateHolder.setMostUsedIncludeApps(!settings.mostUsedIncludeApps) },
                modifier = Modifier.weight(1f)
            )
            SettingsFilterChip(
                label = "Shortcuts",
                iconRes = R.drawable.ic_shortcut,
                selected = settings.mostUsedIncludeShortcuts,
                onClick = { stateHolder.setMostUsedIncludeShortcuts(!settings.mostUsedIncludeShortcuts) },
                modifier = Modifier.weight(1f)
            )
            SettingsFilterChip(
                label = "Contacts",
                iconRes = R.drawable.ic_person,
                selected = settings.mostUsedIncludeContacts,
                onClick = { stateHolder.setMostUsedIncludeContacts(!settings.mostUsedIncludeContacts) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val autoDrawerCount = settings.drawerColumns * MostUsedConfig.DRAWER_MAX_ROWS
        SettingSliderRow(
            title = if (settings.mostUsedDrawerLimit == MostUsedConfig.DRAWER_LIMIT_AUTO) {
                "App Drawer limit (Auto • $autoDrawerCount)"
            } else {
                "App Drawer limit"
            },
            subtitle = "Maximum items shown in the App Drawer Most Used section (0 = Auto 2 rows)",
            value = settings.mostUsedDrawerLimit,
            min = MostUsedConfig.MIN_DRAWER_LIMIT,
            max = MostUsedConfig.MAX_DRAWER_LIMIT,
            step = MostUsedConfig.DRAWER_LIMIT_STEP,
            valueSuffix = if (settings.mostUsedDrawerLimit == MostUsedConfig.DRAWER_LIMIT_AUTO) " (Auto)" else " items",
            onValueChange = { stateHolder.setMostUsedDrawerLimit(it) }
        )

        SettingSliderRow(
            title = "Most Used folder limit",
            subtitle = "Maximum items shown inside the Most Used smart folder",
            value = settings.mostUsedFolderLimit,
            min = SmartFolders.MIN_FOLDER_LIMIT,
            max = SmartFolders.MAX_FOLDER_LIMIT,
            step = SmartFolders.FOLDER_LIMIT_STEP,
            valueSuffix = " items",
            onValueChange = { stateHolder.setMostUsedFolderLimit(it) }
        )

        ActionMenuRow(
            iconRes = R.drawable.ic_delete,
            label = "Reset most-used history",
            tint = palette.danger
        ) {
            stateHolder.clearAppLaunchCounts()
            uiCallbacks.onShowToast("Most-used history cleared")
        }

        SettingsGroupSubheader("Recently Used")
        Text(
            text = "Include in Recently Used",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Choose which item types appear in the App Drawer's Recently Used section",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsFilterChip(
                label = "Apps",
                iconRes = R.drawable.ic_apps,
                selected = settings.recentSearchIncludeApps,
                onClick = { stateHolder.setRecentSearchIncludeApps(!settings.recentSearchIncludeApps) },
                modifier = Modifier.weight(1f)
            )
            SettingsFilterChip(
                label = "Shortcuts",
                iconRes = R.drawable.ic_shortcut,
                selected = settings.recentSearchIncludeShortcuts,
                onClick = { stateHolder.setRecentSearchIncludeShortcuts(!settings.recentSearchIncludeShortcuts) },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsFilterChip(
                label = "Contacts",
                iconRes = R.drawable.ic_person,
                selected = settings.recentSearchIncludeContacts,
                onClick = { stateHolder.setRecentSearchIncludeContacts(!settings.recentSearchIncludeContacts) },
                modifier = Modifier.weight(1f)
            )
            SettingsFilterChip(
                label = "Folders",
                iconRes = R.drawable.ic_folder,
                selected = settings.recentSearchIncludeFolders,
                onClick = { stateHolder.setRecentSearchIncludeFolders(!settings.recentSearchIncludeFolders) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        SettingSliderRow(
            title = "Recently used items",
            subtitle = "Maximum number of recently used items shown in the App Drawer",
            value = settings.recentSearchLimit,
            min = RecentSearchConfig.MIN_LIMIT,
            max = RecentSearchConfig.MAX_LIMIT,
            step = RecentSearchConfig.LIMIT_STEP,
            valueSuffix = " items",
            onValueChange = { stateHolder.setRecentSearchLimit(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Recently used layout",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Display as a multi-row icon grid like Most Used, or a compact chip strip (size & radius in Icons, Chips & Badges)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecentSearchStyleOption.entries.forEach { option ->
                val isSelected = option == settings.recentSearchStyle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { stateHolder.setRecentSearchStyle(option) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        ActionMenuRow(
            iconRes = R.drawable.ic_close,
            label = "Clear recently used",
            tint = palette.textSecondary
        ) {
            stateHolder.clearRecentSearchItems()
            uiCallbacks.onShowToast("Recently used cleared")
        }
    }
}
