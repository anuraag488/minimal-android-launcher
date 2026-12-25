package com.anu.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.clearAllSurfaceColorOverrides
import com.anu.launcher.data.clearThemeColorOverrides
import com.anu.launcher.data.mirrorThemeAdjustmentsToOppositeMode
import com.anu.launcher.data.resetSurfaceColorOverride
import com.anu.launcher.data.resetThemeKeyColorRole
import com.anu.launcher.data.resetThemeModeAdjustments
import com.anu.launcher.data.updateModeHomeTextOpacity
import com.anu.launcher.data.updateModePrimaryTextOpacity
import com.anu.launcher.data.updateModeSecondaryTextOpacity
import com.anu.launcher.data.updateModeSurfaceOpacityPercent
import com.anu.launcher.data.updateSurfaceAccentTextOpacity
import com.anu.launcher.data.updateSurfaceAccentTextTone
import com.anu.launcher.data.updateSurfaceBackgroundOpacity
import com.anu.launcher.data.updateSurfaceBackgroundTone
import com.anu.launcher.data.updateSurfaceSecondaryTextOpacity
import com.anu.launcher.data.updateSurfaceSecondaryTextTone
import com.anu.launcher.data.updateSurfaceTextOpacity
import com.anu.launcher.data.updateSurfaceTextScalePercent
import com.anu.launcher.data.updateSurfaceTextTone
import com.anu.launcher.data.updateThemeSlotTone
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.KeyColorToneRef
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.ThemeToneSlot
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalHomePreviewPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.LocalWallpaperIsBright
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.rememberLauncherHomePaletteForMode
import com.anu.launcher.ui.theme.resolveKeyColorTone
import com.anu.launcher.ui.theme.withSurfaceOverride
import kotlin.math.roundToInt

private enum class ThemeEditorMode(val label: String, val isDark: Boolean) {
    LIGHT("Light", false),
    DARK("Dark", true)
}

private enum class ThemeEditorTab(val label: String) {
    KEY_COLORS("Key Colors"),
    SURFACES("Surfaces"),
    TEXT("Text")
}

private enum class SurfaceChannelTab(val label: String) {
    BACKGROUND("BG"),
    PRIMARY_TEXT("Primary"),
    SECONDARY_TEXT("Secondary"),
    ACCENT_TEXT("Accent")
}

private val QuickToneSteps = listOf(0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 95, 100)

private fun liveColorForSlot(palette: LauncherPalette, slot: ThemeToneSlot): Color = when (slot) {
    ThemeToneSlot.PRIMARY -> palette.primary
    ThemeToneSlot.ON_PRIMARY -> palette.onPrimary
    ThemeToneSlot.PRIMARY_CONTAINER -> palette.primaryContainer
    ThemeToneSlot.ON_PRIMARY_CONTAINER -> palette.onPrimaryContainer
    ThemeToneSlot.SECONDARY -> palette.secondary
    ThemeToneSlot.ON_SECONDARY -> palette.onSecondary
    ThemeToneSlot.SECONDARY_CONTAINER -> palette.secondaryContainer
    ThemeToneSlot.ON_SECONDARY_CONTAINER -> palette.onSecondaryContainer
    ThemeToneSlot.TERTIARY -> palette.tertiary
    ThemeToneSlot.ON_TERTIARY -> palette.onTertiary
    ThemeToneSlot.TERTIARY_CONTAINER -> palette.tertiaryContainer
    ThemeToneSlot.ON_TERTIARY_CONTAINER -> palette.onTertiaryContainer
    ThemeToneSlot.NEUTRAL_SURFACE -> if (palette.isTransparentTheme) palette.cardSurfaceSubtle else palette.cardSurface
    ThemeToneSlot.NEUTRAL_ELEVATED -> palette.cardSurfaceElevated
    ThemeToneSlot.NEUTRAL_ON_SURFACE -> palette.textPrimary
    ThemeToneSlot.NEUTRAL_VARIANT_OUTLINE -> palette.borderStrong
    ThemeToneSlot.NEUTRAL_VARIANT_ON_SURFACE -> palette.textMuted
    ThemeToneSlot.ERROR -> palette.danger
    ThemeToneSlot.ON_ERROR -> palette.onDanger
    ThemeToneSlot.ERROR_CONTAINER -> palette.errorContainer
    ThemeToneSlot.ON_ERROR_CONTAINER -> palette.onErrorContainer
}

private fun liveBackgroundForSurface(palette: LauncherPalette, target: LauncherSurfaceTarget): Color = when (target) {
    LauncherSurfaceTarget.APP_DRAWER -> palette.drawerBackground
    LauncherSurfaceTarget.DOCK -> if (palette.isTransparentTheme) palette.cardSurfaceSubtle else palette.cardSurface
    LauncherSurfaceTarget.FOLDER -> palette.dialogSurface
    LauncherSurfaceTarget.WEATHER_CALENDAR -> palette.cardSurfaceSubtle
    LauncherSurfaceTarget.NOTIFICATIONS -> if (palette.isTransparentTheme) palette.cardSurfaceSubtle else palette.cardSurface
    LauncherSurfaceTarget.ITEMS_WIDGET -> palette.cardSurfaceSubtle
    LauncherSurfaceTarget.MENUS_AND_SHEETS -> palette.dialogSurface
    LauncherSurfaceTarget.AZ_PAD -> palette.dialogSurface
    LauncherSurfaceTarget.PAGES_OVERVIEW -> palette.dialogSurface
}

private fun approxToneOf(color: Color): Int =
    (ColorMath.toOklch(color.copy(alpha = 1f)).l * 100f).roundToInt().coerceIn(0, 100)

@Composable
fun ThemeEditorScreen(
    stateHolder: LauncherStateHolder,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val uiPalette = LocalLauncherPalette.current
    val activeHomePalette = LocalHomePreviewPalette.current
    val wallpaperIsBright = LocalWallpaperIsBright.current
    val settings = stateHolder.state.settings

    var editorMode by rememberSaveable {
        mutableStateOf(if (activeHomePalette.isDark) ThemeEditorMode.DARK else ThemeEditorMode.LIGHT)
    }
    val editingDark = editorMode.isDark
    val oppositeMode = if (editingDark) ThemeEditorMode.LIGHT else ThemeEditorMode.DARK

    val modeAdjustments: ThemeModeAdjustments = settings.themeAdjustmentsFor(editingDark)
    val keyOverrides: ThemeColorOverrides = settings.resolvedThemeColorOverrides(editingDark)
    val mergedSurfaceOverrides: LauncherSurfaceColorOverrides = remember(
        settings.lightThemeAdjustments,
        settings.darkThemeAdjustments,
        settings.surfaceColorOverrides,
        editingDark
    ) {
        settings.resolvedSurfaceColorOverrides(editingDark)
    }
    val modeSurfaceOpacity: Int = settings.resolvedSurfaceOpacityPercent(editingDark)
    val modePrimaryTextOpacity: Int? = settings.resolvedPrimaryTextOpacityPercent(editingDark)
    val modeSecondaryTextOpacity: Int? = settings.resolvedSecondaryTextOpacityPercent(editingDark)
    val modeHomeTextOpacity: Int? = settings.resolvedHomeTextOpacityPercent(editingDark)

    val editingPreviewPalette = rememberLauncherHomePaletteForMode(
        isDark = editingDark,
        transparentSurfaces = settings.transparentSurfaces,
        useAmoledInDarkMode = settings.useAmoledInDarkMode,
        themeAccent = settings.themeAccent,
        themeSchemeStyle = settings.themeSchemeStyle,
        customAccentColorArgb = settings.customAccentColorArgb,
        wallpaperSwatchIndex = settings.wallpaperSwatchIndex,
        themeContrast = settings.themeContrast,
        themeSurfaceTint = settings.themeSurfaceTint,
        surfaceOpacityPercent = modeSurfaceOpacity,
        extractedSwatches = activeHomePalette.extractedWallpaperColors,
        wallpaperIsBright = wallpaperIsBright,
        colorOverrides = keyOverrides,
        primaryTextOpacityPercent = modePrimaryTextOpacity,
        secondaryTextOpacityPercent = modeSecondaryTextOpacity,
        homeTextOpacityPercent = modeHomeTextOpacity
    )

    val hasCustomSharedText = settings.themeTextScalePercent != ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT ||
        settings.themeFontStyle != ThemeFontStyleOption.SYSTEM ||
        settings.iconLabelSizeSp != IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP ||
        settings.surfaceColorOverrides.textScaleOverrideCount > 0

    var activeTab by rememberSaveable { mutableStateOf(ThemeEditorTab.KEY_COLORS) }
    var expandedKeyRole by remember { mutableStateOf<ThemeColorRole?>(ThemeColorRole.PRIMARY) }
    var expandedSurface by remember { mutableStateOf<LauncherSurfaceTarget?>(LauncherSurfaceTarget.NOTIFICATIONS) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(uiPalette.dialogSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up),
                    contentDescription = "Back",
                    tint = uiPalette.textPrimary,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(-90f)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Theme Editor",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = uiPalette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append("Editing ${editorMode.label}")
                    if (editingDark != activeHomePalette.isDark) {
                        append(" (preview)")
                    }
                    append(" • ")
                    append(settings.themeAccent.label)
                    if (modeAdjustments.overrideCount > 0) {
                        append(" • ${modeAdjustments.overrideCount} custom")
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = uiPalette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!modeAdjustments.isEmpty) {
                TextButton(
                    onClick = {
                        stateHolder.resetThemeModeAdjustments(isDark = editingDark)
                        onShowToast("Reset ${editorMode.label} mode adjustments")
                    }
                ) {
                    Text(
                        text = "Reset ${editorMode.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = uiPalette.danger
                    )
                }
            } else if (activeTab == ThemeEditorTab.TEXT && hasCustomSharedText) {
                TextButton(
                    onClick = {
                        stateHolder.updateSettings {
                            copy(
                                themeTextScalePercent = ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT,
                                themeFontStyle = ThemeFontStyleOption.SYSTEM,
                                iconLabelSizeSp = IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP,
                                surfaceColorOverrides = LauncherSurfaceColorOverrides()
                            )
                        }
                        onShowToast("Reset shared text settings")
                    }
                ) {
                    Text(
                        text = "Reset text",
                        style = MaterialTheme.typography.labelMedium,
                        color = uiPalette.danger
                    )
                }
            }
        }

        // Light / Dark Mode Profile Switcher + One-Tap Invert Mirror
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                val lightCount = settings.lightThemeAdjustments.overrideCount
                val darkCount = settings.darkThemeAdjustments.overrideCount
                ExpressiveConnectedButtonGroup(
                    options = ThemeEditorMode.entries,
                    selected = editorMode,
                    labelOf = { mode ->
                        val cnt = if (mode.isDark) darkCount else lightCount
                        if (cnt > 0) "${mode.label} ($cnt)" else mode.label
                    },
                    onSelect = { editorMode = it }
                )
            }
            if (!modeAdjustments.isEmpty) {
                val chipShape = MaterialTheme.shapes.small
                Row(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(uiPalette.primaryContainer)
                        .clickable {
                            stateHolder.mirrorThemeAdjustmentsToOppositeMode(fromDark = editingDark)
                            onShowToast("Mirrored ${editorMode.label} to ${oppositeMode.label} with inverted tones")
                        }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "→ ${oppositeMode.label}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = uiPalette.onPrimaryContainer,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Pinned Multi-Surface + Role Live Home Preview Canvas (renders selected Light or Dark profile)
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
            ThemeEditorHomePreviewCanvas(
                homePalette = editingPreviewPalette,
                surfaceOverrides = mergedSurfaceOverrides,
                cornerRadiusDp = settings.cardCornerRadiusDp,
                showWidgetBorders = settings.showWidgetBorders
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 3 Clean Tabs: Key Colors | Surfaces | Text
        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
            ExpressiveConnectedButtonGroup(
                options = ThemeEditorTab.entries,
                selected = activeTab,
                labelOf = { it.label },
                onSelect = { activeTab = it }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = uiPalette.divider)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                ThemeEditorTab.KEY_COLORS -> {
                    ThemeEditorKeyColorsTab(
                        modeLabel = editorMode.label,
                        homePreviewPalette = editingPreviewPalette,
                        overrides = keyOverrides,
                        expandedRole = expandedKeyRole,
                        onToggleRole = { role ->
                            expandedKeyRole = if (expandedKeyRole == role) null else role
                        },
                        onSetSlotTone = { slot, tone, debounceMs ->
                            stateHolder.updateThemeSlotTone(editingDark, slot, tone, debounceSaveMs = debounceMs)
                        },
                        onResetRole = { role -> stateHolder.resetThemeKeyColorRole(editingDark, role) },
                        onClearAllKeyColors = {
                            stateHolder.clearThemeColorOverrides(editingDark)
                            onShowToast("Reset ${editorMode.label} key color tones to auto")
                        }
                    )
                }

                ThemeEditorTab.SURFACES -> {
                    ThemeEditorSurfacesTab(
                        modeLabel = editorMode.label,
                        isFrostedGlass = settings.transparentSurfaces,
                        modeSurfaceOpacityOverride = modeAdjustments.surfaceOpacityPercent,
                        resolvedModeSurfaceOpacity = modeSurfaceOpacity,
                        homePreviewPalette = editingPreviewPalette,
                        surfaceOverrides = mergedSurfaceOverrides,
                        expandedSurface = expandedSurface,
                        onToggleSurface = { target ->
                            expandedSurface = if (expandedSurface == target) null else target
                        },
                        onSetModeSurfaceOpacity = { pct, debounceMs ->
                            stateHolder.updateModeSurfaceOpacityPercent(editingDark, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceBg = { target, ref, debounceMs ->
                            stateHolder.updateSurfaceBackgroundTone(editingDark, target, ref, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceText = { target, ref, debounceMs ->
                            stateHolder.updateSurfaceTextTone(editingDark, target, ref, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceSecondaryText = { target, ref, debounceMs ->
                            stateHolder.updateSurfaceSecondaryTextTone(editingDark, target, ref, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceAccentText = { target, ref, debounceMs ->
                            stateHolder.updateSurfaceAccentTextTone(editingDark, target, ref, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceTextScale = { target, pct, debounceMs ->
                            stateHolder.updateSurfaceTextScalePercent(target, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceBgOpacity = { target, pct, debounceMs ->
                            stateHolder.updateSurfaceBackgroundOpacity(editingDark, target, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceTextOpacity = { target, pct, debounceMs ->
                            stateHolder.updateSurfaceTextOpacity(editingDark, target, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceSecondaryTextOpacity = { target, pct, debounceMs ->
                            stateHolder.updateSurfaceSecondaryTextOpacity(editingDark, target, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceAccentTextOpacity = { target, pct, debounceMs ->
                            stateHolder.updateSurfaceAccentTextOpacity(editingDark, target, pct, debounceSaveMs = debounceMs)
                        },
                        onResetSurface = { target ->
                            stateHolder.resetSurfaceColorOverride(editingDark, target)
                        },
                        onClearAllSurfaces = {
                            stateHolder.clearAllSurfaceColorOverrides(editingDark)
                            onShowToast("Reset ${editorMode.label} surface colors & opacities to auto")
                        }
                    )
                }

                ThemeEditorTab.TEXT -> {
                    ThemeEditorTextTab(
                        modeLabel = editorMode.label,
                        editingDark = editingDark,
                        editingPreviewPalette = editingPreviewPalette,
                        modePrimaryTextOpacity = modePrimaryTextOpacity,
                        modeSecondaryTextOpacity = modeSecondaryTextOpacity,
                        modeHomeTextOpacity = modeHomeTextOpacity,
                        stateHolder = stateHolder,
                        surfaceOverrides = mergedSurfaceOverrides,
                        onShowToast = onShowToast
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ThemeEditorHomePreviewCanvas(
    homePalette: LauncherPalette,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    cornerRadiusDp: Int,
    showWidgetBorders: Boolean
) {
    val cardRadius = cornerRadiusDp.coerceIn(0, 22).dp
    val cardShape = remember(cardRadius) { RoundedCornerShape(cardRadius) }
    val innerRadius = (cornerRadiusDp * 0.72f).roundToInt().coerceIn(0, 16).dp
    val innerShape = remember(innerRadius) { RoundedCornerShape(innerRadius) }
    val outerFrameShape = remember { RoundedCornerShape(18.dp) }
    val pillShape = remember { RoundedCornerShape(999.dp) }

    val wcPal = remember(homePalette, surfaceOverrides.weatherCalendar) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.WEATHER_CALENDAR, surfaceOverrides.weatherCalendar)
    }
    val notifPal = remember(homePalette, surfaceOverrides.notifications) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.NOTIFICATIONS, surfaceOverrides.notifications)
    }
    val folderPal = remember(homePalette, surfaceOverrides.folder) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.FOLDER, surfaceOverrides.folder)
    }
    val drawerPal = remember(homePalette, surfaceOverrides.appDrawer) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.APP_DRAWER, surfaceOverrides.appDrawer)
    }
    val dockPal = remember(homePalette, surfaceOverrides.dock) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.DOCK, surfaceOverrides.dock)
    }

    val wallpaperBrush = remember(homePalette.extractedWallpaperColors, homePalette.dialogSurface, homePalette.primary, homePalette.secondary, homePalette.tertiary) {
        val c1 = homePalette.extractedWallpaperColors.getOrNull(0) ?: homePalette.primary
        val c2 = homePalette.extractedWallpaperColors.getOrNull(1) ?: homePalette.secondary
        val c3 = homePalette.extractedWallpaperColors.getOrNull(2) ?: homePalette.tertiary
        val base = homePalette.dialogSurface.copy(alpha = 1f)
        Brush.linearGradient(
            colors = listOf(
                ColorMath.mixOklab(base, c1, 0.44f),
                ColorMath.mixOklab(base, c2, 0.38f),
                ColorMath.mixOklab(base, c3, 0.34f)
            )
        )
    }

    CompositionLocalProvider(
        LocalLauncherPalette provides homePalette,
        LocalSurfaceColorOverrides provides surfaceOverrides
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(outerFrameShape)
                .background(wallpaperBrush)
                .border(0.75.dp, homePalette.borderSubtle, outerFrameShape)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Row 1: Weather & Calendar + Folder
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProvideSurfaceTextScale(LauncherSurfaceTarget.WEATHER_CALENDAR) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .frostedGlassSurface(
                                palette = wcPal,
                                shape = cardShape,
                                surfaceColor = wcPal.cardSurfaceSubtle,
                                borderWidth = if (showWidgetBorders) 0.75.dp else 0.dp,
                                elevatedSheen = false
                            )
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = wcPal.tertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "24° • Sunny",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = wcPal.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Feels 25° • 3:00 PM",
                                style = MaterialTheme.typography.labelSmall,
                                color = wcPal.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                ProvideSurfaceTextScale(LauncherSurfaceTarget.FOLDER) {
                    Row(
                        modifier = Modifier
                            .frostedGlassSurface(
                                palette = folderPal,
                                shape = cardShape,
                                surfaceColor = folderPal.dialogSurface,
                                borderWidth = 0.75.dp,
                                elevatedSheen = true
                            )
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_folder),
                            contentDescription = null,
                            tint = folderPal.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Column {
                            Text(
                                text = "Folder",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = folderPal.textPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = "Apps",
                                style = MaterialTheme.typography.labelSmall,
                                color = folderPal.textMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Row 2: Notifications Widget Preview
            ProvideSurfaceTextScale(LauncherSurfaceTarget.NOTIFICATIONS) {
                val outerNotifBg = if (
                    notifPal.isTransparentTheme &&
                    surfaceOverrides.notifications.background == null &&
                    surfaceOverrides.notifications.backgroundOpacityPercent == null
                ) {
                    notifPal.cardSurfaceSubtle
                } else {
                    notifPal.cardSurface
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .frostedGlassSurface(
                            palette = notifPal,
                            shape = cardShape,
                            surfaceColor = outerNotifBg,
                            borderWidth = if (showWidgetBorders) 1.dp else 0.dp,
                            elevatedSheen = false
                        )
                        .padding(7.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(innerShape)
                            .background(notifPal.cardSurfaceElevated)
                            .border(0.75.dp, notifPal.borderSubtle, innerShape)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(notifPal.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_notifications),
                                contentDescription = null,
                                tint = notifPal.onPrimaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notifications",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = notifPal.textPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = "Secondary body & muted timestamp",
                                style = MaterialTheme.typography.labelSmall,
                                color = notifPal.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(notifPal.primary)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Reply",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = notifPal.onPrimary
                            )
                        }
                    }
                }
            }

            // Row 3: App Drawer + Dock Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProvideSurfaceTextScale(LauncherSurfaceTarget.APP_DRAWER) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .frostedGlassSurface(
                                palette = drawerPal,
                                shape = cardShape,
                                surfaceColor = drawerPal.drawerBackground,
                                borderWidth = 0.75.dp,
                                elevatedSheen = false
                            )
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = null,
                            tint = drawerPal.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "App Drawer",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = drawerPal.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Search…",
                            style = MaterialTheme.typography.labelSmall,
                            color = drawerPal.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val dockBg = if (
                    dockPal.isTransparentTheme &&
                    surfaceOverrides.dock.background == null &&
                    surfaceOverrides.dock.backgroundOpacityPercent == null
                ) {
                    dockPal.cardSurfaceSubtle
                } else {
                    dockPal.cardSurface
                }
                Row(
                    modifier = Modifier
                        .frostedGlassSurface(
                            palette = dockPal,
                            shape = cardShape,
                            surfaceColor = dockBg,
                            borderWidth = if (showWidgetBorders) 1.dp else 0.dp,
                            elevatedSheen = false
                        )
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(R.drawable.ic_apps, R.drawable.ic_search, R.drawable.ic_settings).forEachIndexed { idx, iconRes ->
                        Box(
                            modifier = Modifier
                                .size(21.dp)
                                .clip(CircleShape)
                                .background(if (idx == 0) dockPal.primaryContainer else dockPal.cardSurfaceSubtle)
                                .border(0.75.dp, dockPal.borderSubtle, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = if (idx == 0) dockPal.onPrimaryContainer else dockPal.textPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }

            // Row 4: Key Container / on*Container Live Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PreviewRolePill("Primary", homePalette.primaryContainer, homePalette.onPrimaryContainer)
                PreviewRolePill("Secondary", homePalette.secondaryContainer, homePalette.onSecondaryContainer)
                PreviewRolePill("Tertiary", homePalette.tertiaryContainer, homePalette.onTertiaryContainer)
                PreviewRolePill("Error", homePalette.errorContainer, homePalette.onErrorContainer)
            }
        }
    }
}

@Composable
private fun PreviewRolePill(
    label: String,
    bg: Color,
    fg: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = fg
        )
    }
}

@Composable
private fun ThemeEditorKeyColorsTab(
    modeLabel: String,
    homePreviewPalette: LauncherPalette,
    overrides: ThemeColorOverrides,
    expandedRole: ThemeColorRole?,
    onToggleRole: (ThemeColorRole) -> Unit,
    onSetSlotTone: (ThemeToneSlot, Int?, Long) -> Unit,
    onResetRole: (ThemeColorRole) -> Unit,
    onClearAllKeyColors: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$modeLabel mode key tones (T0–T100) for Material 3 roles, containers & on* text",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.weight(1f)
        )
        if (!overrides.isEmpty) {
            TextButton(onClick = onClearAllKeyColors) {
                Text("Reset", color = palette.danger, style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    ThemeColorRole.entries.forEach { role ->
        val roleSlots = remember(role) { ThemeToneSlot.forKeyRole(role) }
        val roleOverrideCount = overrides.countForRole(role)
        val isExpanded = expandedRole == role
        val cardShape = MaterialTheme.shapes.medium
        var selectedSlot by rememberSaveable(role.storageKey) { mutableStateOf(roleSlots.first()) }
        val primaryPreviewColor = liveColorForSlot(homePreviewPalette, roleSlots.first()).copy(alpha = 1f)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.cardSurfaceSubtle)
                .border(
                    width = if (isExpanded) 1.25.dp else 1.dp,
                    color = if (isExpanded) palette.primary.copy(alpha = 0.65f) else palette.borderSubtle,
                    shape = cardShape
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleRole(role) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(primaryPreviewColor)
                        .border(1.5.dp, palette.borderStrong, CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = role.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        if (roleOverrideCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.primaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "$roleOverrideCount tuned",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Text(
                        text = role.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    roleSlots.forEach { slot ->
                        val col = liveColorForSlot(homePreviewPalette, slot).copy(alpha = 1f)
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(0.5.dp, palette.borderStrong, CircleShape)
                        )
                    }
                }
                if (roleOverrideCount > 0) {
                    IconButton(onClick = { onResetRole(role) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = "Reset ${role.label}",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Icon(
                    painter = painterResource(if (isExpanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                    contentDescription = null,
                    tint = if (isExpanded) palette.primary else palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = transitions.expandEnter(),
                exit = transitions.shrinkExit()
            ) {
                val activeSlot = if (selectedSlot in roleSlots) selectedSlot else roleSlots.first()
                val slotCustomTone = overrides.toneFor(activeSlot)
                val liveSlotColor = liveColorForSlot(homePreviewPalette, activeSlot)
                val effectiveTone = slotCustomTone ?: approxToneOf(liveSlotColor)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = palette.divider)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        roleSlots.forEach { slot ->
                            val customT = overrides.toneFor(slot)
                            val label = if (customT != null) "${slot.shortLabel} (T$customT)" else slot.shortLabel
                            ExpressiveOptionChip(
                                label = label,
                                selected = activeSlot == slot,
                                onClick = { selectedSlot = slot },
                                horizontalPadding = 10.dp,
                                verticalPadding = 6.dp,
                                compactText = true
                            )
                        }
                    }

                    TonalPaletteStripAndSlider(
                        homePreviewPalette = homePreviewPalette,
                        keyRole = role,
                        title = activeSlot.label,
                        selectedTone = slotCustomTone,
                        fallbackTone = effectiveTone,
                        onSelectTone = { nextTone, debounceMs ->
                            onSetSlotTone(activeSlot, nextTone, debounceMs)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeEditorSurfacesTab(
    modeLabel: String,
    isFrostedGlass: Boolean,
    modeSurfaceOpacityOverride: Int?,
    resolvedModeSurfaceOpacity: Int,
    homePreviewPalette: LauncherPalette,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    expandedSurface: LauncherSurfaceTarget?,
    onToggleSurface: (LauncherSurfaceTarget) -> Unit,
    onSetModeSurfaceOpacity: (Int?, Long) -> Unit,
    onSetSurfaceBg: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceText: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceSecondaryText: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceAccentText: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceTextScale: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceBgOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceTextOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceSecondaryTextOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceAccentTextOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onResetSurface: (LauncherSurfaceTarget) -> Unit,
    onClearAllSurfaces: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current
    val cardShape = MaterialTheme.shapes.medium

    // Mode-specific global surface opacity card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, cardShape)
            .padding(12.dp)
    ) {
        OptionalOpacitySliderRow(
            title = if (isFrostedGlass) "$modeLabel glass frost density" else "$modeLabel base surface opacity",
            subtitle = if (modeSurfaceOpacityOverride == null) {
                "Auto ($resolvedModeSurfaceOpacity% default across all $modeLabel surfaces)"
            } else {
                "Custom global opacity for $modeLabel mode (0% = clear, 100% = solid)"
            },
            opacityPercent = modeSurfaceOpacityOverride,
            fallbackPercent = resolvedModeSurfaceOpacity,
            minPercent = ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            onChange = onSetModeSurfaceOpacity
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$modeLabel mode per-surface colors & opacities (text size is shared)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.weight(1f)
        )
        if (surfaceOverrides.colorAndOpacityOverrideCount > 0) {
            TextButton(onClick = onClearAllSurfaces) {
                Text("Reset", color = palette.danger, style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    LauncherSurfaceTarget.entries.forEach { target ->
        val ov: SurfaceColorOverride = surfaceOverrides.forTarget(target)
        val liveSurfacePal = remember(homePreviewPalette, target, ov) {
            homePreviewPalette.withSurfaceOverride(target, ov)
        }
        val liveBgRaw = liveBackgroundForSurface(liveSurfacePal, target)
        val liveBg = liveBgRaw.copy(alpha = 1f)
        val liveTxtRaw = liveSurfacePal.textPrimary
        val liveTxt = liveTxtRaw.copy(alpha = 1f)
        val liveSecTxtRaw = liveSurfacePal.textSecondary
        val liveSecTxt = liveSecTxtRaw.copy(alpha = 1f)
        val liveAccTxtRaw = liveSurfacePal.primary
        val liveAccTxt = liveAccTxtRaw.copy(alpha = 1f)
        val isExpanded = expandedSurface == target
        val availableChannels = remember(target) {
            buildList {
                add(SurfaceChannelTab.BACKGROUND)
                add(SurfaceChannelTab.PRIMARY_TEXT)
                if (target.supportsSecondaryText) add(SurfaceChannelTab.SECONDARY_TEXT)
                if (target.supportsAccentText) add(SurfaceChannelTab.ACCENT_TEXT)
            }
        }
        var channel by rememberSaveable(target.storageKey) { mutableStateOf(SurfaceChannelTab.BACKGROUND) }
        val activeChannel = if (channel in availableChannels) channel else SurfaceChannelTab.BACKGROUND

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.cardSurfaceSubtle)
                .border(
                    width = if (isExpanded) 1.25.dp else 1.dp,
                    color = if (isExpanded) palette.primary.copy(alpha = 0.65f) else palette.borderSubtle,
                    shape = cardShape
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleSurface(target) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(palette.cardSurfaceElevated)
                        .background(liveBgRaw)
                        .border(1.5.dp, palette.borderStrong, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aa",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = liveTxtRaw
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = target.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    val summaryLine = buildList {
                        when {
                            ov.background != null && ov.backgroundOpacityPercent != null ->
                                add("BG ${ov.background.keyRole.shortLabel} T${ov.background.tone} ${ov.backgroundOpacityPercent}%")
                            ov.background != null ->
                                add("BG ${ov.background.keyRole.shortLabel} T${ov.background.tone}")
                            ov.backgroundOpacityPercent != null ->
                                add("BG ${ov.backgroundOpacityPercent}%")
                        }
                        when {
                            ov.text != null && ov.textOpacityPercent != null ->
                                add("Pri ${ov.text.keyRole.shortLabel} T${ov.text.tone} ${ov.textOpacityPercent}%")
                            ov.text != null ->
                                add("Pri ${ov.text.keyRole.shortLabel} T${ov.text.tone}")
                            ov.textOpacityPercent != null ->
                                add("Pri ${ov.textOpacityPercent}%")
                        }
                        when {
                            ov.secondaryText != null && ov.secondaryTextOpacityPercent != null ->
                                add("Sec ${ov.secondaryText.keyRole.shortLabel} T${ov.secondaryText.tone} ${ov.secondaryTextOpacityPercent}%")
                            ov.secondaryText != null ->
                                add("Sec ${ov.secondaryText.keyRole.shortLabel} T${ov.secondaryText.tone}")
                            ov.secondaryTextOpacityPercent != null ->
                                add("Sec ${ov.secondaryTextOpacityPercent}%")
                        }
                        when {
                            ov.accentText != null && ov.accentTextOpacityPercent != null ->
                                add("Acc ${ov.accentText.keyRole.shortLabel} T${ov.accentText.tone} ${ov.accentTextOpacityPercent}%")
                            ov.accentText != null ->
                                add("Acc ${ov.accentText.keyRole.shortLabel} T${ov.accentText.tone}")
                            ov.accentTextOpacityPercent != null ->
                                add("Acc ${ov.accentTextOpacityPercent}%")
                        }
                        ov.textScalePercent?.let { add("Size $it%") }
                    }.joinToString(" • ").ifEmpty { "Auto (${target.subtitle})" }
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ov.isEmpty) palette.textMuted else palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    if (target.supportsSecondaryText) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(liveSecTxt)
                                .border(0.5.dp, palette.borderStrong, CircleShape)
                        )
                    }
                    if (target.supportsAccentText) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(liveAccTxt)
                                .border(0.5.dp, palette.borderStrong, CircleShape)
                        )
                    }
                }
                if (ov.colorAndOpacityOverrideCount > 0) {
                    IconButton(onClick = { onResetSurface(target) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = "Reset ${target.label}",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Icon(
                    painter = painterResource(if (isExpanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                    contentDescription = null,
                    tint = if (isExpanded) palette.primary else palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = transitions.expandEnter(),
                exit = transitions.shrinkExit()
            ) {
                val activeRef = when (activeChannel) {
                    SurfaceChannelTab.BACKGROUND -> ov.background
                    SurfaceChannelTab.PRIMARY_TEXT -> ov.text
                    SurfaceChannelTab.SECONDARY_TEXT -> ov.secondaryText
                    SurfaceChannelTab.ACCENT_TEXT -> ov.accentText
                }
                val defaultTone = when (activeChannel) {
                    SurfaceChannelTab.BACKGROUND -> approxToneOf(liveBg)
                    SurfaceChannelTab.PRIMARY_TEXT -> approxToneOf(liveTxt)
                    SurfaceChannelTab.SECONDARY_TEXT -> approxToneOf(liveSecTxt)
                    SurfaceChannelTab.ACCENT_TEXT -> approxToneOf(liveAccTxt)
                }
                val defaultRole = when (activeChannel) {
                    SurfaceChannelTab.BACKGROUND, SurfaceChannelTab.PRIMARY_TEXT -> ThemeColorRole.NEUTRAL
                    SurfaceChannelTab.SECONDARY_TEXT -> ThemeColorRole.NEUTRAL_VARIANT
                    SurfaceChannelTab.ACCENT_TEXT -> ThemeColorRole.PRIMARY
                }
                val activeRole = activeRef?.keyRole ?: defaultRole

                fun applyChannelRef(nextRef: KeyColorToneRef?, debounceMs: Long) {
                    when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> onSetSurfaceBg(target, nextRef, debounceMs)
                        SurfaceChannelTab.PRIMARY_TEXT -> onSetSurfaceText(target, nextRef, debounceMs)
                        SurfaceChannelTab.SECONDARY_TEXT -> onSetSurfaceSecondaryText(target, nextRef, debounceMs)
                        SurfaceChannelTab.ACCENT_TEXT -> onSetSurfaceAccentText(target, nextRef, debounceMs)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = palette.divider)

                    ExpressiveConnectedButtonGroup(
                        options = availableChannels,
                        selected = activeChannel,
                        labelOf = { it.label },
                        onSelect = { channel = it }
                    )

                    Text(
                        text = when (activeChannel) {
                            SurfaceChannelTab.BACKGROUND -> "$modeLabel surface background palette"
                            SurfaceChannelTab.PRIMARY_TEXT -> "$modeLabel primary text & titles palette"
                            SurfaceChannelTab.SECONDARY_TEXT -> "$modeLabel secondary, body & muted text palette"
                            SurfaceChannelTab.ACCENT_TEXT -> "$modeLabel accent text, headers & icons palette"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = palette.textSecondary
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpressiveOptionChip(
                            label = "Auto",
                            selected = activeRef == null,
                            onClick = { applyChannelRef(null, 0L) },
                            horizontalPadding = 10.dp,
                            verticalPadding = 6.dp,
                            compactText = true
                        )
                        ThemeColorRole.entries.forEach { role ->
                            val isSelected = activeRef?.keyRole == role
                            val seedSwatch = homePreviewPalette.resolveKeyColorTone(role, if (homePreviewPalette.isDark) 70 else 45)
                            val chipShape = MaterialTheme.shapes.small
                            Row(
                                modifier = Modifier
                                    .clip(chipShape)
                                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) palette.primary else palette.borderSubtle,
                                        shape = chipShape
                                    )
                                    .clickable {
                                        val nextRef = KeyColorToneRef(
                                            keyRole = role,
                                            tone = activeRef?.tone ?: defaultTone
                                        )
                                        applyChannelRef(nextRef, 0L)
                                    }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(seedSwatch)
                                        .border(0.75.dp, palette.borderStrong, CircleShape)
                                )
                                Text(
                                    text = role.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary
                                )
                            }
                        }
                    }

                    TonalPaletteStripAndSlider(
                        homePreviewPalette = homePreviewPalette,
                        keyRole = activeRole,
                        title = if (activeRef != null) {
                            "${activeRef.keyRole.label} tone"
                        } else {
                            "Pick a tone (${activeRole.label})"
                        },
                        selectedTone = activeRef?.tone,
                        fallbackTone = defaultTone,
                        onSelectTone = { nextTone, debounceMs ->
                            val nextRef = nextTone?.let { KeyColorToneRef(keyRole = activeRole, tone = it) }
                            applyChannelRef(nextRef, debounceMs)
                        }
                    )

                    val channelOpacity = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> ov.backgroundOpacityPercent
                        SurfaceChannelTab.PRIMARY_TEXT -> ov.textOpacityPercent
                        SurfaceChannelTab.SECONDARY_TEXT -> ov.secondaryTextOpacityPercent
                        SurfaceChannelTab.ACCENT_TEXT -> ov.accentTextOpacityPercent
                    }
                    val liveChannelAlphaPct = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> (liveBgRaw.alpha * 100f).roundToInt().coerceIn(0, 100)
                        SurfaceChannelTab.PRIMARY_TEXT -> (liveTxtRaw.alpha * 100f).roundToInt().coerceIn(10, 100)
                        SurfaceChannelTab.SECONDARY_TEXT -> (liveSecTxtRaw.alpha * 100f).roundToInt().coerceIn(10, 100)
                        SurfaceChannelTab.ACCENT_TEXT -> (liveAccTxtRaw.alpha * 100f).roundToInt().coerceIn(10, 100)
                    }
                    val opacityMin = if (activeChannel == SurfaceChannelTab.BACKGROUND) {
                        ThemeAppearanceConfig.MIN_SURFACE_OVERRIDE_OPACITY_PERCENT
                    } else {
                        ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT
                    }
                    val opacityTitle = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> "$modeLabel background opacity"
                        SurfaceChannelTab.PRIMARY_TEXT -> "$modeLabel primary text opacity"
                        SurfaceChannelTab.SECONDARY_TEXT -> "$modeLabel secondary & muted text opacity"
                        SurfaceChannelTab.ACCENT_TEXT -> "$modeLabel accent text & icon opacity"
                    }
                    val opacitySubtitle = when {
                        channelOpacity == null -> "Auto (~$liveChannelAlphaPct%)"
                        activeChannel == SurfaceChannelTab.BACKGROUND && channelOpacity == 0 -> "Completely transparent (0%)"
                        else -> "Custom opacity for ${target.label} ($modeLabel)"
                    }
                    OptionalOpacitySliderRow(
                        title = opacityTitle,
                        subtitle = opacitySubtitle,
                        opacityPercent = channelOpacity,
                        fallbackPercent = liveChannelAlphaPct,
                        minPercent = opacityMin,
                        onChange = { nextPct, debounceMs ->
                            when (activeChannel) {
                                SurfaceChannelTab.BACKGROUND -> onSetSurfaceBgOpacity(target, nextPct, debounceMs)
                                SurfaceChannelTab.PRIMARY_TEXT -> onSetSurfaceTextOpacity(target, nextPct, debounceMs)
                                SurfaceChannelTab.SECONDARY_TEXT -> onSetSurfaceSecondaryTextOpacity(target, nextPct, debounceMs)
                                SurfaceChannelTab.ACCENT_TEXT -> onSetSurfaceAccentTextOpacity(target, nextPct, debounceMs)
                            }
                        }
                    )

                    HorizontalDivider(color = palette.divider)

                    SurfaceTextSizeSliderRow(
                        title = "Surface text size (shared)",
                        subtitle = if (ov.textScalePercent == null) {
                            "Following global text size (100%)"
                        } else {
                            "Custom text size override for ${target.label}"
                        },
                        scalePercent = ov.textScalePercent,
                        onChange = { nextPct, debounceMs ->
                            onSetSurfaceTextScale(target, nextPct, debounceMs)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeEditorTextTab(
    modeLabel: String,
    editingDark: Boolean,
    editingPreviewPalette: LauncherPalette,
    modePrimaryTextOpacity: Int?,
    modeSecondaryTextOpacity: Int?,
    modeHomeTextOpacity: Int?,
    stateHolder: LauncherStateHolder,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    onShowToast: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = stateHolder.state.settings
    val cardShape = MaterialTheme.shapes.medium

    // Per-mode text opacities card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, cardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$modeLabel mode text opacity",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            if (modePrimaryTextOpacity != null || modeSecondaryTextOpacity != null || modeHomeTextOpacity != null) {
                TextButton(
                    onClick = {
                        stateHolder.updateModePrimaryTextOpacity(editingDark, null)
                        stateHolder.updateModeSecondaryTextOpacity(editingDark, null)
                        stateHolder.updateModeHomeTextOpacity(editingDark, null)
                        onShowToast("$modeLabel text opacities reset")
                    }
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }

        OptionalOpacitySliderRow(
            title = "Primary text opacity",
            subtitle = if (modePrimaryTextOpacity == null) "Auto (100%)" else "Titles, labels & main text in $modeLabel mode",
            opacityPercent = modePrimaryTextOpacity,
            fallbackPercent = (editingPreviewPalette.textPrimary.alpha * 100f).roundToInt().coerceIn(10, 100),
            minPercent = ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            onChange = { nextPct, debounceMs ->
                stateHolder.updateModePrimaryTextOpacity(editingDark, nextPct, debounceSaveMs = debounceMs)
            }
        )

        OptionalOpacitySliderRow(
            title = "Secondary & muted text opacity",
            subtitle = if (modeSecondaryTextOpacity == null) {
                "Auto (~${(editingPreviewPalette.textSecondary.alpha * 100f).roundToInt()}%)"
            } else {
                "Subtitles, timestamps & hints in $modeLabel mode"
            },
            opacityPercent = modeSecondaryTextOpacity,
            fallbackPercent = (editingPreviewPalette.textSecondary.alpha * 100f).roundToInt().coerceIn(10, 100),
            minPercent = ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            onChange = { nextPct, debounceMs ->
                stateHolder.updateModeSecondaryTextOpacity(editingDark, nextPct, debounceSaveMs = debounceMs)
            }
        )

        OptionalOpacitySliderRow(
            title = "Home wallpaper text opacity",
            subtitle = if (modeHomeTextOpacity == null) "Auto (100%)" else "Icon labels & hints over Home wallpaper ($modeLabel)",
            opacityPercent = modeHomeTextOpacity,
            fallbackPercent = (editingPreviewPalette.homeTextPrimary.alpha * 100f).roundToInt().coerceIn(10, 100),
            minPercent = ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            onChange = { nextPct, debounceMs ->
                stateHolder.updateModeHomeTextOpacity(editingDark, nextPct, debounceSaveMs = debounceMs)
            }
        )
    }

    // Shared global typography controls card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, cardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Global text & font (shared)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            if (
                settings.themeTextScalePercent != ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT ||
                settings.themeFontStyle != ThemeFontStyleOption.SYSTEM ||
                settings.iconLabelSizeSp != IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP
            ) {
                TextButton(
                    onClick = {
                        stateHolder.updateSettings {
                            copy(
                                themeTextScalePercent = ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT,
                                themeFontStyle = ThemeFontStyleOption.SYSTEM,
                                iconLabelSizeSp = IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP
                            )
                        }
                        onShowToast("Global text settings reset")
                    }
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }

        SettingSliderRow(
            title = "Global text size",
            subtitle = "Master text scale across launcher widgets, drawer, folders, menus & dialogs",
            value = settings.themeTextScalePercent,
            min = ThemeAppearanceConfig.MIN_TEXT_SCALE_PERCENT,
            max = ThemeAppearanceConfig.MAX_TEXT_SCALE_PERCENT,
            step = ThemeAppearanceConfig.TEXT_SCALE_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { next ->
                stateHolder.updateClampedInt(
                    next,
                    ThemeAppearanceConfig.MIN_TEXT_SCALE_PERCENT,
                    ThemeAppearanceConfig.MAX_TEXT_SCALE_PERCENT,
                    LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS
                ) { copy(themeTextScalePercent = it) }
            }
        )

        SettingSliderRow(
            title = "Icon label size",
            subtitle = "App, folder, shortcut & contact labels on Home, Drawer & Folders",
            value = settings.iconLabelSizeSp,
            min = IconAppearanceConfig.MIN_LABEL_SIZE_SP,
            max = IconAppearanceConfig.MAX_LABEL_SIZE_SP,
            step = IconAppearanceConfig.LABEL_SIZE_STEP_SP,
            valueSuffix = "sp",
            onValueChange = { next ->
                stateHolder.updateClampedInt(
                    next,
                    IconAppearanceConfig.MIN_LABEL_SIZE_SP,
                    IconAppearanceConfig.MAX_LABEL_SIZE_SP,
                    LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS
                ) { copy(iconLabelSizeSp = it) }
            }
        )

        Text(
            text = "Font style",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        ThemeFontStylePickerRow(
            selectedFontStyle = settings.themeFontStyle,
            onSelectFontStyle = { stateHolder.updateSettings { copy(themeFontStyle = it) } }
        )
    }

    // Per-surface text size cards (shared)
    Text(
        text = "Per-surface text size (shared)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = palette.primary,
        modifier = Modifier.padding(top = 4.dp)
    )
    Text(
        text = "Fine-tune text size independently for any launcher surface (shared across Light & Dark)",
        style = MaterialTheme.typography.bodySmall,
        color = palette.textMuted
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, cardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LauncherSurfaceTarget.entries.forEachIndexed { idx, target ->
            if (idx > 0) {
                HorizontalDivider(color = palette.divider)
            }
            val currentPct = surfaceOverrides.forTarget(target).textScalePercent
            SurfaceTextSizeSliderRow(
                title = target.label,
                subtitle = if (currentPct == null) "Auto (100%)" else "Custom scale",
                scalePercent = currentPct,
                onChange = { nextPct, debounceMs ->
                    stateHolder.updateSurfaceTextScalePercent(target, nextPct, debounceSaveMs = debounceMs)
                }
            )
        }
    }
}

@Composable
private fun OptionalOpacitySliderRow(
    title: String,
    subtitle: String,
    opacityPercent: Int?,
    fallbackPercent: Int,
    minPercent: Int,
    onChange: (Int?, Long) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val effectiveVal = (opacityPercent ?: fallbackPercent).coerceIn(
        minPercent,
        ThemeAppearanceConfig.MAX_SURFACE_OVERRIDE_OPACITY_PERCENT
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        if (opacityPercent != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { onChange(null, 0L) }) {
                    Text("Reset to Auto", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }
        SettingSliderRow(
            title = title,
            subtitle = subtitle,
            value = effectiveVal,
            min = minPercent,
            max = ThemeAppearanceConfig.MAX_SURFACE_OVERRIDE_OPACITY_PERCENT,
            step = ThemeAppearanceConfig.OPACITY_OVERRIDE_STEP_PERCENT,
            valueSuffix = "%",
            valueFormatter = { v -> if (opacityPercent == null) "Auto" else "$v%" },
            onValueChange = { next ->
                onChange(next, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )
    }
}

@Composable
private fun SurfaceTextSizeSliderRow(
    title: String,
    subtitle: String,
    scalePercent: Int?,
    onChange: (Int?, Long) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val effectiveVal = (scalePercent ?: ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT).coerceIn(
        ThemeAppearanceConfig.MIN_SURFACE_TEXT_SCALE_PERCENT,
        ThemeAppearanceConfig.MAX_SURFACE_TEXT_SCALE_PERCENT
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        if (scalePercent != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { onChange(null, 0L) }
                ) {
                    Text("Reset to Auto", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }
        SettingSliderRow(
            title = title,
            subtitle = subtitle,
            value = effectiveVal,
            min = ThemeAppearanceConfig.MIN_SURFACE_TEXT_SCALE_PERCENT,
            max = ThemeAppearanceConfig.MAX_SURFACE_TEXT_SCALE_PERCENT,
            step = ThemeAppearanceConfig.SURFACE_TEXT_SCALE_STEP_PERCENT,
            valueSuffix = "%",
            valueFormatter = { v -> if (scalePercent == null) "Auto" else "$v%" },
            onValueChange = { next ->
                val resolved = if (next == ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT) null else next
                onChange(resolved, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )
    }
}

@Composable
private fun TonalPaletteStripAndSlider(
    homePreviewPalette: LauncherPalette,
    keyRole: ThemeColorRole,
    title: String,
    selectedTone: Int?,
    fallbackTone: Int,
    onSelectTone: (Int?, Long) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val sliderTone = (selectedTone ?: fallbackTone).coerceIn(
        ThemeAppearanceConfig.MIN_KEY_TONE,
        ThemeAppearanceConfig.MAX_KEY_TONE
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (selectedTone != null) "$title: T$selectedTone" else "$title: Auto (~T$fallbackTone)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        if (selectedTone != null) {
            TextButton(onClick = { onSelectTone(null, 0L) }) {
                Text("Auto", style = MaterialTheme.typography.labelSmall, color = palette.primary)
            }
        }
    }

    val keySeedColor = homePreviewPalette.keySeedFor(keyRole)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        QuickToneSteps.forEach { t ->
            val toneColor = remember(keySeedColor, keyRole, t) {
                homePreviewPalette.resolveKeyColorTone(keyRole, t)
            }
            val isSelected = selectedTone == t
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(toneColor)
                    .border(
                        width = if (isSelected) 2.dp else 0.75.dp,
                        color = if (isSelected) palette.primary else palette.borderStrong,
                        shape = CircleShape
                    )
                    .clickable { onSelectTone(t, 0L) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$t",
                    style = MaterialTheme.typography.labelSmall,
                    color = remember(toneColor) { ColorMath.bestOnColor(toneColor) },
                    maxLines = 1
                )
            }
        }
    }

    SettingSliderRow(
        title = "Tone",
        subtitle = "0 = dark, 100 = light",
        value = sliderTone,
        min = ThemeAppearanceConfig.MIN_KEY_TONE,
        max = ThemeAppearanceConfig.MAX_KEY_TONE,
        step = 2,
        valueSuffix = "",
        valueFormatter = { "T$it" },
        onValueChange = { nextTone ->
            onSelectTone(nextTone, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
        }
    )
}
