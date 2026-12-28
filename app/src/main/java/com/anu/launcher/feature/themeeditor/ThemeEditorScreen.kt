package com.anu.launcher.feature.themeeditor
import com.anu.launcher.core.ui.ConfirmDeleteItemDialog
import com.anu.launcher.core.ui.ExpressiveConnectedButtonGroup
import com.anu.launcher.core.ui.ExpressiveOptionChip
import com.anu.launcher.core.ui.SettingSliderRow

import com.anu.launcher.ui.theme.PillShape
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.applyThemePresetConfig
import com.anu.launcher.data.clearAllSurfaceColorOverrides
import com.anu.launcher.data.copySurfaceStyleToTargets
import com.anu.launcher.data.clearThemeColorOverrides
import com.anu.launcher.data.mirrorThemeAdjustmentsToOppositeMode
import com.anu.launcher.data.resetSurfaceColorOverride
import com.anu.launcher.data.resetThemeKeyColorRole
import com.anu.launcher.data.resetThemeModeAdjustments
import com.anu.launcher.data.resetThemeRoleSeed
import com.anu.launcher.data.updateModeHomeTextColorMode
import com.anu.launcher.data.updateModeHomeTextOpacity
import com.anu.launcher.data.updateModeHomeTextShadowStrength
import com.anu.launcher.data.updateModePrimaryTextOpacity
import com.anu.launcher.data.updateModeSecondaryTextOpacity
import com.anu.launcher.data.updateModeSurfaceOpacityPercent
import com.anu.launcher.data.updateSurfaceAccentTextOpacity
import com.anu.launcher.data.updateSurfaceAccentTextTone
import com.anu.launcher.data.updateSurfaceBackgroundOpacity
import com.anu.launcher.data.updateSurfaceBackgroundTone
import com.anu.launcher.data.updateSurfaceBorderOpacity
import com.anu.launcher.data.updateSurfaceBorderTone
import com.anu.launcher.data.updateSurfaceCornerRadiusDp
import com.anu.launcher.data.updateSurfaceSecondaryTextOpacity
import com.anu.launcher.data.updateSurfaceSecondaryTextTone
import com.anu.launcher.data.updateSurfaceTextOpacity
import com.anu.launcher.data.updateSurfaceTextScalePercent
import com.anu.launcher.data.updateSurfaceTextTone
import com.anu.launcher.data.updateThemeRoleSeedChroma
import com.anu.launcher.data.updateThemeRoleSeedHue
import com.anu.launcher.data.updateThemeSlotTone
import com.anu.launcher.model.HomeTextColorMode
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.KeyColorToneRef
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.ThemePresetConfig
import com.anu.launcher.model.ThemeToneSlot
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalHomePreviewPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalWallpaperIsBright
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.ui.theme.rememberLauncherHomePaletteForMode
import com.anu.launcher.ui.theme.resolveKeyColorTone
import com.anu.launcher.ui.theme.withSurfaceOverride
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ThemeEditorMode(val label: String, val isDark: Boolean) {
    LIGHT("Light", false),
    DARK("Dark", true)
}

private enum class ThemeEditorTab(val label: String) {
    KEY_COLORS("Keys"),
    SURFACES("Surfaces"),
    TEXT("Text"),
    PRESETS("Presets")
}

private enum class SurfaceChannelTab(val label: String) {
    BACKGROUND("BG"),
    PRIMARY_TEXT("Primary"),
    SECONDARY_TEXT("Secondary"),
    ACCENT_TEXT("Accent"),
    BORDER("Border")
}

private class UndoCoalesceState {
    var lastKey: String? = null
    var lastTimeMs: Long = 0L
}

private data class ThemeEditorSnapshot(
    val presetConfig: ThemePresetConfig
)

private sealed interface ThemeEditorConfirmAction {
    data class MirrorToOpposite(val fromDark: Boolean, val targetCount: Int) : ThemeEditorConfirmAction
    data class ResetCurrentMode(val isDark: Boolean, val count: Int) : ThemeEditorConfirmAction
}

private const val MAX_UNDO_HISTORY = 30
private const val SLIDER_UNDO_COALESCE_MS = 950L

private fun captureThemeEditorSnapshot(settings: LauncherSettings): ThemeEditorSnapshot =
    ThemeEditorSnapshot(presetConfig = settings.toThemePresetConfig())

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

private fun findBestLegibleTone(
    palette: LauncherPalette,
    role: ThemeColorRole,
    effectiveBgOpaque: Color,
    currentTone: Int,
    textAlpha: Float,
    targetRatio: Float
): Int {
    var bestMeetingTone: Int? = null
    var bestMeetingDist = Int.MAX_VALUE
    var fallbackTone = currentTone
    var fallbackRatio = -1f
    for (tone in 0..100 step 2) {
        val candidate = palette.resolveKeyColorTone(role, tone).copy(alpha = textAlpha.coerceIn(0.1f, 1f))
        val compositedFg = ColorMath.compositeOver(candidate, effectiveBgOpaque)
        val ratio = ColorMath.contrastRatio(compositedFg, effectiveBgOpaque)
        if (ratio > fallbackRatio) {
            fallbackRatio = ratio
            fallbackTone = tone
        }
        if (ratio >= targetRatio) {
            val dist = abs(tone - currentTone)
            if (dist < bestMeetingDist) {
                bestMeetingDist = dist
                bestMeetingTone = tone
            }
        }
    }
    return bestMeetingTone ?: fallbackTone
}

@Composable
fun ThemeEditorScreen(
    stateHolder: LauncherStateHolder,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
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
    val oppositeAdjustments: ThemeModeAdjustments = settings.themeAdjustmentsFor(!editingDark)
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
    val modeHomeTextColorMode: HomeTextColorMode = settings.resolvedHomeTextColorMode(editingDark)
    val modeHomeTextShadowStrength: Int? = settings.resolvedHomeTextShadowStrengthPercent(editingDark)

    // Real wallpaper preview thumbnail (uses applicationContext & frees cache on exit)
    val appContext = remember(context) { context.applicationContext }
    var wallpaperPreviewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(appContext) {
        wallpaperPreviewBitmap = WallpaperBlurRepository.loadWallpaperPreviewThumbnail(appContext)
    }
    DisposableEffect(Unit) {
        onDispose {
            WallpaperBlurRepository.clearPreviewThumbnailCache()
        }
    }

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
        homeTextOpacityPercent = modeHomeTextOpacity,
        homeTextColorMode = modeHomeTextColorMode,
        homeTextShadowStrengthPercent = modeHomeTextShadowStrength
    )

    var isComparingOriginal by remember { mutableStateOf(false) }

    // Default unedited palette computed on demand only while Hold-to-Compare is active
    val defaultPreviewPalette = if (isComparingOriginal) {
        rememberLauncherHomePaletteForMode(
            isDark = editingDark,
            transparentSurfaces = settings.transparentSurfaces,
            useAmoledInDarkMode = settings.useAmoledInDarkMode,
            themeAccent = settings.themeAccent,
            themeSchemeStyle = settings.themeSchemeStyle,
            customAccentColorArgb = settings.customAccentColorArgb,
            wallpaperSwatchIndex = settings.wallpaperSwatchIndex,
            themeContrast = settings.themeContrast,
            themeSurfaceTint = settings.themeSurfaceTint,
            surfaceOpacityPercent = settings.surfaceOpacityPercent,
            extractedSwatches = activeHomePalette.extractedWallpaperColors,
            wallpaperIsBright = wallpaperIsBright,
            colorOverrides = ThemeColorOverrides(),
            primaryTextOpacityPercent = null,
            secondaryTextOpacityPercent = null,
            homeTextOpacityPercent = null
        )
    } else {
        editingPreviewPalette
    }

    // In-session Undo / Redo stack
    val undoStack = remember { mutableStateListOf<ThemeEditorSnapshot>() }
    val redoStack = remember { mutableStateListOf<ThemeEditorSnapshot>() }
    val undoCoalesce = remember { UndoCoalesceState() }

    fun recordUndoPoint(coalesceKey: String? = null) {
        val now = android.os.SystemClock.uptimeMillis()
        val snap = captureThemeEditorSnapshot(stateHolder.state.settings)
        val shouldCoalesce = coalesceKey != null &&
            coalesceKey == undoCoalesce.lastKey &&
            (now - undoCoalesce.lastTimeMs) < SLIDER_UNDO_COALESCE_MS &&
            undoStack.isNotEmpty()
        if (!shouldCoalesce) {
            if (undoStack.lastOrNull() != snap) {
                if (undoStack.size >= MAX_UNDO_HISTORY) {
                    undoStack.removeAt(0)
                }
                undoStack.add(snap)
            }
        }
        undoCoalesce.lastKey = coalesceKey
        undoCoalesce.lastTimeMs = now
        if (redoStack.isNotEmpty()) {
            redoStack.clear()
        }
    }

    fun performUndo() {
        val prev = undoStack.removeLastOrNull() ?: return
        val current = captureThemeEditorSnapshot(stateHolder.state.settings)
        redoStack.add(current)
        undoCoalesce.lastKey = null
        stateHolder.applyThemePresetConfig(prev.presetConfig)
    }

    fun performRedo() {
        val next = redoStack.removeLastOrNull() ?: return
        val current = captureThemeEditorSnapshot(stateHolder.state.settings)
        undoStack.add(current)
        undoCoalesce.lastKey = null
        stateHolder.applyThemePresetConfig(next.presetConfig)
    }

    val hasCustomSharedText = settings.themeTextScalePercent != ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT ||
        settings.themeFontStyle != ThemeFontStyleOption.SYSTEM ||
        settings.iconLabelSizeSp != IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP ||
        settings.surfaceColorOverrides.textScaleOverrideCount > 0

    var activeTab by rememberSaveable { mutableStateOf(ThemeEditorTab.KEY_COLORS) }
    var previewScene by rememberSaveable { mutableStateOf(PreviewScene.HOME) }
    var quickStyleExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedKeyRole by remember { mutableStateOf<ThemeColorRole?>(ThemeColorRole.PRIMARY) }
    var expandedSurface by remember { mutableStateOf<LauncherSurfaceTarget?>(LauncherSurfaceTarget.NOTIFICATIONS) }
    var copyStyleSource by remember { mutableStateOf<LauncherSurfaceTarget?>(null) }
    var pendingConfirm by remember { mutableStateOf<ThemeEditorConfirmAction?>(null) }
    val scrollState = rememberScrollState()

    val canCompare = !modeAdjustments.isEmpty || settings.surfaceColorOverrides.sharedMetricsOverrideCount > 0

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
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up),
                    contentDescription = "Back",
                    tint = uiPalette.textPrimary,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(if (isRtl) 90f else -90f)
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
            if (undoStack.isNotEmpty()) {
                IconButton(onClick = { performUndo() }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_restore),
                        contentDescription = "Undo",
                        tint = uiPalette.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (redoStack.isNotEmpty()) {
                IconButton(onClick = { performRedo() }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = "Redo",
                        tint = uiPalette.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            if (!modeAdjustments.isEmpty) {
                TextButton(
                    onClick = {
                        pendingConfirm = ThemeEditorConfirmAction.ResetCurrentMode(
                            isDark = editingDark,
                            count = modeAdjustments.overrideCount
                        )
                    }
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelMedium,
                        color = uiPalette.danger
                    )
                }
            } else if (activeTab == ThemeEditorTab.TEXT && hasCustomSharedText) {
                TextButton(
                    onClick = {
                        recordUndoPoint()
                        stateHolder.updateSettings {
                            copy(
                                themeTextScalePercent = ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT,
                                themeFontStyle = ThemeFontStyleOption.SYSTEM,
                                iconLabelSizeSp = IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP,
                                surfaceColorOverrides = surfaceColorOverrides.copy(
                                    appDrawer = surfaceColorOverrides.appDrawer.copy(textScalePercent = null),
                                    dock = surfaceColorOverrides.dock.copy(textScalePercent = null),
                                    folder = surfaceColorOverrides.folder.copy(textScalePercent = null),
                                    weatherCalendar = surfaceColorOverrides.weatherCalendar.copy(textScalePercent = null),
                                    notifications = surfaceColorOverrides.notifications.copy(textScalePercent = null),
                                    itemsWidget = surfaceColorOverrides.itemsWidget.copy(textScalePercent = null),
                                    menusAndSheets = surfaceColorOverrides.menusAndSheets.copy(textScalePercent = null),
                                    azPad = surfaceColorOverrides.azPad.copy(textScalePercent = null),
                                    pagesOverview = surfaceColorOverrides.pagesOverview.copy(textScalePercent = null)
                                )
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
                            if (!oppositeAdjustments.isEmpty) {
                                pendingConfirm = ThemeEditorConfirmAction.MirrorToOpposite(
                                    fromDark = editingDark,
                                    targetCount = oppositeAdjustments.overrideCount
                                )
                            } else {
                                recordUndoPoint()
                                stateHolder.mirrorThemeAdjustmentsToOppositeMode(fromDark = editingDark)
                                onShowToast("Mirrored ${editorMode.label} to ${oppositeMode.label} with inverted tones")
                            }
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

        // Pinned Interactive Multi-Surface Live Preview Canvas (All 9 surfaces + Home label + real wallpaper + hold-to-compare)
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
            ThemeEditorHomePreviewCanvas(
                homePalette = if (isComparingOriginal) defaultPreviewPalette else editingPreviewPalette,
                surfaceOverrides = if (isComparingOriginal) LauncherSurfaceColorOverrides() else mergedSurfaceOverrides,
                cornerRadiusDp = settings.cardCornerRadiusDp,
                showWidgetBorders = settings.showWidgetBorders,
                wallpaperThumbnail = wallpaperPreviewBitmap,
                scene = previewScene,
                onSelectScene = { previewScene = it },
                focusedSurface = if (activeTab == ThemeEditorTab.SURFACES) expandedSurface else null,
                canCompare = canCompare,
                isComparing = isComparingOriginal,
                onComparingChange = { isComparingOriginal = it },
                onTapSurface = { target ->
                    activeTab = ThemeEditorTab.SURFACES
                    expandedSurface = target
                }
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
            ThemeEditorQuickStylePanel(
                stateHolder = stateHolder,
                editingDark = editingDark,
                extractedWallpaperColors = activeHomePalette.extractedWallpaperColors,
                expanded = quickStyleExpanded,
                onToggleExpanded = { quickStyleExpanded = !quickStyleExpanded },
                onRecordUndo = ::recordUndoPoint
            )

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
                            recordUndoPoint(if (debounceMs > 0L) "key:$editingDark:${slot.storageKey}" else null)
                            stateHolder.updateThemeSlotTone(editingDark, slot, tone, debounceSaveMs = debounceMs)
                        },
                        onSetRoleSeedHue = { role, hueDeg, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "seedHue:$editingDark:${role.storageKey}" else null)
                            stateHolder.updateThemeRoleSeedHue(editingDark, role, hueDeg, debounceSaveMs = debounceMs)
                        },
                        onSetRoleSeedChroma = { role, chromaPct, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "seedChr:$editingDark:${role.storageKey}" else null)
                            stateHolder.updateThemeRoleSeedChroma(editingDark, role, chromaPct, debounceSaveMs = debounceMs)
                        },
                        onResetRoleSeed = { role ->
                            recordUndoPoint()
                            stateHolder.resetThemeRoleSeed(editingDark, role)
                        },
                        onResetRole = { role ->
                            recordUndoPoint()
                            stateHolder.resetThemeKeyColorRole(editingDark, role)
                        },
                        onClearAllKeyColors = {
                            recordUndoPoint()
                            stateHolder.clearThemeColorOverrides(editingDark)
                            onShowToast("Reset ${editorMode.label} key color tones & seeds to auto")
                        }
                    )
                }

                ThemeEditorTab.SURFACES -> {
                    ThemeEditorSurfacesTab(
                        modeLabel = editorMode.label,
                        isFrostedGlass = settings.transparentSurfaces,
                        modeSurfaceOpacityOverride = modeAdjustments.surfaceOpacityPercent,
                        resolvedModeSurfaceOpacity = modeSurfaceOpacity,
                        globalCornerRadiusDp = settings.cardCornerRadiusDp,
                        homePreviewPalette = editingPreviewPalette,
                        surfaceOverrides = mergedSurfaceOverrides,
                        expandedSurface = expandedSurface,
                        onToggleSurface = { target ->
                            val next = if (expandedSurface == target) null else target
                            expandedSurface = next
                            if (next != null) {
                                previewScene = if (
                                    next == LauncherSurfaceTarget.MENUS_AND_SHEETS ||
                                    next == LauncherSurfaceTarget.AZ_PAD ||
                                    next == LauncherSurfaceTarget.PAGES_OVERVIEW
                                ) {
                                    PreviewScene.OVERLAYS
                                } else {
                                    PreviewScene.HOME
                                }
                            }
                        },
                        onSetModeSurfaceOpacity = { pct, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "modeBgOp:$editingDark" else null)
                            stateHolder.updateModeSurfaceOpacityPercent(editingDark, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceBg = { target, ref, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sBg:$editingDark:${target.storageKey}" else null)
                            stateHolder.updateSurfaceBackgroundTone(editingDark, target, ref, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceText = { target, ref, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sTxt:$editingDark:${target.storageKey}" else null)
                            stateHolder.updateSurfaceTextTone(editingDark, target, ref, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceSecondaryText = { target, ref, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sSec:$editingDark:${target.storageKey}" else null)
                            stateHolder.updateSurfaceSecondaryTextTone(editingDark, target, ref, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceAccentText = { target, ref, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sAcc:$editingDark:${target.storageKey}" else null)
                            stateHolder.updateSurfaceAccentTextTone(editingDark, target, ref, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceBorder = { target, ref, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sBdr:$editingDark:${target.storageKey}" else null)
                            stateHolder.updateSurfaceBorderTone(editingDark, target, ref, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceTextScale = { target, pct, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sScale:${target.storageKey}" else null)
                            stateHolder.updateSurfaceTextScalePercent(target, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceCornerRadius = { target, radiusDp, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sRad:${target.storageKey}" else null)
                            stateHolder.updateSurfaceCornerRadiusDp(target, radiusDp, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceBgOpacity = { target, pct, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sBgOp:$editingDark:${target.storageKey}" else null)
                            stateHolder.updateSurfaceBackgroundOpacity(editingDark, target, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceTextOpacity = { target, pct, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sTxtOp:$editingDark:${target.storageKey}" else null)
                            stateHolder.updateSurfaceTextOpacity(editingDark, target, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceSecondaryTextOpacity = { target, pct, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sSecOp:$editingDark:${target.storageKey}" else null)
                            stateHolder.updateSurfaceSecondaryTextOpacity(editingDark, target, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceAccentTextOpacity = { target, pct, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sAccOp:$editingDark:${target.storageKey}" else null)
                            stateHolder.updateSurfaceAccentTextOpacity(editingDark, target, pct, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceBorderOpacity = { target, pct, debounceMs ->
                            recordUndoPoint(if (debounceMs > 0L) "sBdrOp:$editingDark:${target.storageKey}" else null)
                            stateHolder.updateSurfaceBorderOpacity(editingDark, target, pct, debounceSaveMs = debounceMs)
                        },
                        onCopySurfaceStyle = { target ->
                            copyStyleSource = target
                        },
                        onResetSurface = { target ->
                            recordUndoPoint()
                            stateHolder.resetSurfaceColorOverride(editingDark, target)
                        },
                        onClearAllSurfaces = {
                            recordUndoPoint()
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
                        modeHomeTextColorMode = modeHomeTextColorMode,
                        modeHomeTextShadowStrength = modeHomeTextShadowStrength,
                        stateHolder = stateHolder,
                        surfaceOverrides = mergedSurfaceOverrides,
                        onRecordUndo = ::recordUndoPoint,
                        onShowToast = onShowToast
                    )
                }

                ThemeEditorTab.PRESETS -> {
                    ThemeEditorPresetsTab(
                        stateHolder = stateHolder,
                        onRecordUndo = ::recordUndoPoint,
                        onShowToast = onShowToast
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Copy Surface Style Dialog
    copyStyleSource?.let { sourceTarget ->
        CopySurfaceStyleDialog(
            source = sourceTarget,
            modeLabel = editorMode.label,
            surfaceOverrides = mergedSurfaceOverrides,
            onDismiss = { copyStyleSource = null },
            onApply = { destinations, includeTextScale, includeCornerRadius ->
                copyStyleSource = null
                if (destinations.isNotEmpty()) {
                    recordUndoPoint()
                    stateHolder.copySurfaceStyleToTargets(
                        isDark = editingDark,
                        source = sourceTarget,
                        destinations = destinations,
                        includeTextScale = includeTextScale,
                        includeCornerRadius = includeCornerRadius
                    )
                    val plural = if (destinations.size == 1) "surface" else "surfaces"
                    onShowToast("Copied ${sourceTarget.label} style to ${destinations.size} $plural")
                }
            }
        )
    }

    // Overwrite / Reset Confirmation Dialog
    pendingConfirm?.let { action ->
        when (action) {
            is ThemeEditorConfirmAction.MirrorToOpposite -> {
                val fromLabel = if (action.fromDark) "Dark" else "Light"
                val toLabel = if (action.fromDark) "Light" else "Dark"
                ConfirmDeleteItemDialog(
                    title = "Overwrite $toLabel profile?",
                    itemLabel = "$fromLabel → $toLabel (inverted tones)",
                    itemSubtitle = "$toLabel currently has ${action.targetCount} custom adjustments",
                    message = "This will replace your existing $toLabel colors and opacities with an inverted copy of $fromLabel. You can still Undo during this session.",
                    confirmLabel = "Overwrite",
                    previewIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_copy),
                            contentDescription = null,
                            tint = uiPalette.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onDismiss = { pendingConfirm = null },
                    onConfirm = {
                        pendingConfirm = null
                        recordUndoPoint()
                        stateHolder.mirrorThemeAdjustmentsToOppositeMode(fromDark = action.fromDark)
                        onShowToast("Mirrored $fromLabel to $toLabel with inverted tones")
                    }
                )
            }

            is ThemeEditorConfirmAction.ResetCurrentMode -> {
                val modeName = if (action.isDark) "Dark" else "Light"
                ConfirmDeleteItemDialog(
                    title = "Reset $modeName mode?",
                    itemLabel = "$modeName profile (${action.count} custom)",
                    itemSubtitle = "Opposite mode & shared text sizes stay untouched",
                    message = "Reset all $modeName key colors, per-surface colors, and opacities back to Auto? You can still Undo during this session.",
                    confirmLabel = "Reset $modeName",
                    previewIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = null,
                            tint = uiPalette.danger,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onDismiss = { pendingConfirm = null },
                    onConfirm = {
                        pendingConfirm = null
                        recordUndoPoint()
                        stateHolder.resetThemeModeAdjustments(isDark = action.isDark)
                        onShowToast("Reset $modeName mode adjustments")
                    }
                )
            }
        }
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
    onSetRoleSeedHue: (ThemeColorRole, Int?, Long) -> Unit,
    onSetRoleSeedChroma: (ThemeColorRole, Int?, Long) -> Unit,
    onResetRoleSeed: (ThemeColorRole) -> Unit,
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
        key(role) {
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
                                    .clip(PillShape)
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

                    if (role.supportsSeedTuning) {
                        RoleSeedHueChromaEditor(
                            role = role,
                            seedAdjustment = overrides.seedFor(role),
                            liveSeedColor = homePreviewPalette.keySeedFor(role),
                            onSetHue = { hueDeg, debounceMs ->
                                onSetRoleSeedHue(role, hueDeg, debounceMs)
                            },
                            onSetChroma = { chromaPct, debounceMs ->
                                onSetRoleSeedChroma(role, chromaPct, debounceMs)
                            },
                            onResetSeed = { onResetRoleSeed(role) }
                        )
                        HorizontalDivider(color = palette.divider)
                    }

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
}

@Composable
private fun ThemeEditorSurfacesTab(
    modeLabel: String,
    isFrostedGlass: Boolean,
    modeSurfaceOpacityOverride: Int?,
    resolvedModeSurfaceOpacity: Int,
    globalCornerRadiusDp: Int,
    homePreviewPalette: LauncherPalette,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    expandedSurface: LauncherSurfaceTarget?,
    onToggleSurface: (LauncherSurfaceTarget) -> Unit,
    onSetModeSurfaceOpacity: (Int?, Long) -> Unit,
    onSetSurfaceBg: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceText: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceSecondaryText: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceAccentText: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceBorder: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceTextScale: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceCornerRadius: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceBgOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceTextOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceSecondaryTextOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceAccentTextOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceBorderOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onCopySurfaceStyle: (LauncherSurfaceTarget) -> Unit,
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
            text = "$modeLabel mode per-surface colors & opacities (tap preview tiles to jump)",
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
        key(target) {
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
        val liveBorderRaw = if (liveSurfacePal.isTransparentTheme) liveSurfacePal.glassRimTop else liveSurfacePal.borderSubtle
        val liveBorder = liveBorderRaw.copy(alpha = 1f)
        val isExpanded = expandedSurface == target
        val availableChannels = remember(target) {
            buildList {
                add(SurfaceChannelTab.BACKGROUND)
                add(SurfaceChannelTab.PRIMARY_TEXT)
                if (target.supportsSecondaryText) add(SurfaceChannelTab.SECONDARY_TEXT)
                if (target.supportsAccentText) add(SurfaceChannelTab.ACCENT_TEXT)
                add(SurfaceChannelTab.BORDER)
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
                    val summaryLine = remember(ov, target) {
                        buildList {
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
                        when {
                            ov.border != null && ov.borderOpacityPercent != null ->
                                add("Bdr ${ov.border.keyRole.shortLabel} T${ov.border.tone} ${ov.borderOpacityPercent}%")
                            ov.border != null ->
                                add("Bdr ${ov.border.keyRole.shortLabel} T${ov.border.tone}")
                            ov.borderOpacityPercent != null ->
                                add("Bdr ${ov.borderOpacityPercent}%")
                        }
                        ov.cornerRadiusDp?.let { add("${it}dp") }
                        ov.textScalePercent?.let { add("Size $it%") }
                        }.joinToString(" • ").ifEmpty { "Auto (${target.subtitle})" }
                    }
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
                if (ov.colorAndOpacityOverrideCount > 0 || isExpanded) {
                    IconButton(onClick = { onCopySurfaceStyle(target) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_copy),
                            contentDescription = "Copy ${target.label} style to other surfaces",
                            tint = palette.primary,
                            modifier = Modifier.size(15.dp)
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
                    SurfaceChannelTab.BORDER -> ov.border
                }
                val defaultTone = when (activeChannel) {
                    SurfaceChannelTab.BACKGROUND -> approxToneOf(liveBg)
                    SurfaceChannelTab.PRIMARY_TEXT -> approxToneOf(liveTxt)
                    SurfaceChannelTab.SECONDARY_TEXT -> approxToneOf(liveSecTxt)
                    SurfaceChannelTab.ACCENT_TEXT -> approxToneOf(liveAccTxt)
                    SurfaceChannelTab.BORDER -> approxToneOf(liveBorder)
                }
                val defaultRole = when (activeChannel) {
                    SurfaceChannelTab.BACKGROUND, SurfaceChannelTab.PRIMARY_TEXT -> ThemeColorRole.NEUTRAL
                    SurfaceChannelTab.SECONDARY_TEXT, SurfaceChannelTab.BORDER -> ThemeColorRole.NEUTRAL_VARIANT
                    SurfaceChannelTab.ACCENT_TEXT -> ThemeColorRole.PRIMARY
                }
                val activeRole = activeRef?.keyRole ?: defaultRole

                fun applyChannelRef(nextRef: KeyColorToneRef?, debounceMs: Long) {
                    when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> onSetSurfaceBg(target, nextRef, debounceMs)
                        SurfaceChannelTab.PRIMARY_TEXT -> onSetSurfaceText(target, nextRef, debounceMs)
                        SurfaceChannelTab.SECONDARY_TEXT -> onSetSurfaceSecondaryText(target, nextRef, debounceMs)
                        SurfaceChannelTab.ACCENT_TEXT -> onSetSurfaceAccentText(target, nextRef, debounceMs)
                        SurfaceChannelTab.BORDER -> onSetSurfaceBorder(target, nextRef, debounceMs)
                    }
                }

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
                        availableChannels.forEach { ch ->
                            ExpressiveOptionChip(
                                label = ch.label,
                                selected = activeChannel == ch,
                                onClick = { channel = ch },
                                horizontalPadding = 11.dp,
                                verticalPadding = 7.dp,
                                compactText = true
                            )
                        }
                    }

                    Text(
                        text = when (activeChannel) {
                            SurfaceChannelTab.BACKGROUND -> "$modeLabel surface background palette"
                            SurfaceChannelTab.PRIMARY_TEXT -> "$modeLabel primary text & titles palette"
                            SurfaceChannelTab.SECONDARY_TEXT -> "$modeLabel secondary, body & muted text palette"
                            SurfaceChannelTab.ACCENT_TEXT -> "$modeLabel accent text, headers & icons palette"
                            SurfaceChannelTab.BORDER -> "$modeLabel surface border & glass rim palette"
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
                            val swatchTone = if (homePreviewPalette.isDark) 70 else 45
                            val seedSwatch = remember(homePreviewPalette.keySeedFor(role), role, swatchTone) {
                                homePreviewPalette.resolveKeyColorTone(role, swatchTone)
                            }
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

                    // Live WCAG Contrast Meter + One-Tap Fix on text channels
                    if (activeChannel != SurfaceChannelTab.BACKGROUND && activeChannel != SurfaceChannelTab.BORDER) {
                        val backdropBase = homePreviewPalette.dialogSurface.copy(alpha = 1f)
                        val effectiveBg = ColorMath.compositeOver(liveBgRaw, backdropBase)
                        val activeFgRaw = when (activeChannel) {
                            SurfaceChannelTab.PRIMARY_TEXT -> liveTxtRaw
                            SurfaceChannelTab.SECONDARY_TEXT -> liveSecTxtRaw
                            SurfaceChannelTab.ACCENT_TEXT -> liveAccTxtRaw
                            SurfaceChannelTab.BACKGROUND, SurfaceChannelTab.BORDER -> liveTxtRaw
                        }
                        val minTargetRatio = if (activeChannel == SurfaceChannelTab.SECONDARY_TEXT) 3.5f else 4.5f
                        val compositedFg = ColorMath.compositeOver(activeFgRaw, effectiveBg)
                        val contrast = ColorMath.contrastRatio(compositedFg, effectiveBg)
                        SurfaceContrastMeterRow(
                            contrastRatio = contrast,
                            minTargetRatio = minTargetRatio,
                            bgSample = effectiveBg,
                            fgSample = compositedFg,
                            onFixContrast = {
                                val fixedTone = findBestLegibleTone(
                                    palette = homePreviewPalette,
                                    role = activeRole,
                                    effectiveBgOpaque = effectiveBg,
                                    currentTone = activeRef?.tone ?: defaultTone,
                                    textAlpha = activeFgRaw.alpha,
                                    targetRatio = minTargetRatio
                                )
                                applyChannelRef(KeyColorToneRef(keyRole = activeRole, tone = fixedTone), 0L)
                            }
                        )
                    }

                    val channelOpacity = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> ov.backgroundOpacityPercent
                        SurfaceChannelTab.PRIMARY_TEXT -> ov.textOpacityPercent
                        SurfaceChannelTab.SECONDARY_TEXT -> ov.secondaryTextOpacityPercent
                        SurfaceChannelTab.ACCENT_TEXT -> ov.accentTextOpacityPercent
                        SurfaceChannelTab.BORDER -> ov.borderOpacityPercent
                    }
                    val liveChannelAlphaPct = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> (liveBgRaw.alpha * 100f).roundToInt().coerceIn(0, 100)
                        SurfaceChannelTab.PRIMARY_TEXT -> (liveTxtRaw.alpha * 100f).roundToInt().coerceIn(10, 100)
                        SurfaceChannelTab.SECONDARY_TEXT -> (liveSecTxtRaw.alpha * 100f).roundToInt().coerceIn(10, 100)
                        SurfaceChannelTab.ACCENT_TEXT -> (liveAccTxtRaw.alpha * 100f).roundToInt().coerceIn(10, 100)
                        SurfaceChannelTab.BORDER -> (liveBorderRaw.alpha * 100f).roundToInt().coerceIn(0, 100)
                    }
                    val opacityMin = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> ThemeAppearanceConfig.MIN_SURFACE_OVERRIDE_OPACITY_PERCENT
                        SurfaceChannelTab.BORDER -> ThemeAppearanceConfig.MIN_BORDER_OPACITY_PERCENT
                        else -> ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT
                    }
                    val opacityTitle = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> "$modeLabel background opacity"
                        SurfaceChannelTab.PRIMARY_TEXT -> "$modeLabel primary text opacity"
                        SurfaceChannelTab.SECONDARY_TEXT -> "$modeLabel secondary & muted text opacity"
                        SurfaceChannelTab.ACCENT_TEXT -> "$modeLabel accent text & icon opacity"
                        SurfaceChannelTab.BORDER -> "$modeLabel border & rim opacity"
                    }
                    val opacitySubtitle = when {
                        channelOpacity == null -> "Auto (~$liveChannelAlphaPct%)"
                        activeChannel == SurfaceChannelTab.BACKGROUND && channelOpacity == 0 -> "Completely transparent (0%)"
                        activeChannel == SurfaceChannelTab.BORDER && channelOpacity == 0 -> "Border hidden (0%)"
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
                                SurfaceChannelTab.BORDER -> onSetSurfaceBorderOpacity(target, nextPct, debounceMs)
                            }
                        }
                    )

                    HorizontalDivider(color = palette.divider)

                    SurfaceCornerRadiusSliderRow(
                        title = "Corner radius (shared)",
                        subtitle = if (ov.cornerRadiusDp == null) {
                            "Following global corner radius (${globalCornerRadiusDp}dp)"
                        } else if (ov.cornerRadiusDp == 0) {
                            "Sharp corners (0dp)"
                        } else {
                            "Custom corner roundness for ${target.label}"
                        },
                        cornerRadiusDp = ov.cornerRadiusDp,
                        fallbackRadiusDp = globalCornerRadiusDp,
                        onChange = { nextDp, debounceMs ->
                            onSetSurfaceCornerRadius(target, nextDp, debounceMs)
                        }
                    )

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

                    HorizontalDivider(color = palette.divider)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .background(palette.primaryContainer.copy(alpha = 0.55f))
                            .clickable { onCopySurfaceStyle(target) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_copy),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Copy ${target.label} style to other surfaces…",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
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
    modeHomeTextColorMode: HomeTextColorMode,
    modeHomeTextShadowStrength: Int?,
    stateHolder: LauncherStateHolder,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    onRecordUndo: (String?) -> Unit,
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
            if (
                modePrimaryTextOpacity != null ||
                modeSecondaryTextOpacity != null ||
                modeHomeTextOpacity != null ||
                modeHomeTextColorMode != HomeTextColorMode.AUTO ||
                modeHomeTextShadowStrength != null
            ) {
                TextButton(
                    onClick = {
                        onRecordUndo(null)
                        stateHolder.updateSettings {
                            val resetMode: (ThemeModeAdjustments) -> ThemeModeAdjustments = { adj ->
                                adj.copy(
                                    primaryTextOpacityPercent = null,
                                    secondaryTextOpacityPercent = null,
                                    homeTextOpacityPercent = null,
                                    homeTextColorMode = HomeTextColorMode.AUTO,
                                    homeTextShadowStrengthPercent = null
                                )
                            }
                            if (editingDark) {
                                copy(darkThemeAdjustments = resetMode(darkThemeAdjustments))
                            } else {
                                copy(lightThemeAdjustments = resetMode(lightThemeAdjustments))
                            }
                        }
                        onShowToast("$modeLabel text & wallpaper ink reset")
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
                onRecordUndo(if (debounceMs > 0L) "mPriOp:$editingDark" else null)
                stateHolder.updateModePrimaryTextOpacity(editingDark, nextPct, debounceSaveMs = debounceMs)
            }
        )

        OptionalOpacitySliderRow(
            title = "Secondary & muted text opacity",
            subtitle = if (modeSecondaryTextOpacity == null) {
                "Auto (100%)"
            } else {
                "Subtitles, timestamps & hints in $modeLabel mode"
            },
            opacityPercent = modeSecondaryTextOpacity,
            fallbackPercent = (editingPreviewPalette.textSecondary.alpha * 100f).roundToInt().coerceIn(10, 100),
            minPercent = ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            onChange = { nextPct, debounceMs ->
                onRecordUndo(if (debounceMs > 0L) "mSecOp:$editingDark" else null)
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
                onRecordUndo(if (debounceMs > 0L) "mHomeOp:$editingDark" else null)
                stateHolder.updateModeHomeTextOpacity(editingDark, nextPct, debounceSaveMs = debounceMs)
            }
        )

        HorizontalDivider(color = palette.divider)

        Text(
            text = "Home wallpaper text color",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = when (modeHomeTextColorMode) {
                HomeTextColorMode.AUTO -> "Auto-switches between white & dark ink from wallpaper brightness"
                HomeTextColorMode.LIGHT -> "Forces crisp white icon labels & system bar icons on Home"
                HomeTextColorMode.DARK -> "Forces dark ink icon labels & system bar icons on Home"
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
        ExpressiveConnectedButtonGroup(
            options = HomeTextColorMode.entries,
            selected = modeHomeTextColorMode,
            labelOf = { it.label },
            onSelect = { nextMode ->
                if (nextMode != modeHomeTextColorMode) {
                    onRecordUndo(null)
                    stateHolder.updateModeHomeTextColorMode(editingDark, nextMode)
                }
            }
        )

        val fallbackShadowPct = (editingPreviewPalette.homeTextShadow.alpha * 100f).roundToInt().coerceIn(0, 100)
        OptionalOpacitySliderRow(
            title = "Home text shadow strength",
            subtitle = when {
                modeHomeTextShadowStrength == null -> "Auto (~$fallbackShadowPct%)"
                modeHomeTextShadowStrength == 0 -> "Shadow disabled (0%)"
                else -> "Drop shadow contrast behind Home icon labels ($modeLabel)"
            },
            opacityPercent = modeHomeTextShadowStrength,
            fallbackPercent = fallbackShadowPct,
            minPercent = ThemeAppearanceConfig.MIN_HOME_TEXT_SHADOW_PERCENT,
            stepPercent = ThemeAppearanceConfig.HOME_TEXT_SHADOW_STEP_PERCENT,
            onChange = { nextPct, debounceMs ->
                onRecordUndo(if (debounceMs > 0L) "mHomeSh:$editingDark" else null)
                stateHolder.updateModeHomeTextShadowStrength(editingDark, nextPct, debounceSaveMs = debounceMs)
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
                        onRecordUndo(null)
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
                onRecordUndo("globalTextScale")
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
                onRecordUndo("iconLabelSize")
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
            onSelectFontStyle = {
                onRecordUndo(null)
                stateHolder.updateSettings { copy(themeFontStyle = it) }
            }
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
            key(target) {
            if (idx > 0) {
                HorizontalDivider(color = palette.divider)
            }
            val currentPct = surfaceOverrides.forTarget(target).textScalePercent
            SurfaceTextSizeSliderRow(
                title = target.label,
                subtitle = if (currentPct == null) "Auto (100%)" else "Custom scale",
                scalePercent = currentPct,
                onChange = { nextPct, debounceMs ->
                    onRecordUndo(if (debounceMs > 0L) "sScale:${target.storageKey}" else null)
                    stateHolder.updateSurfaceTextScalePercent(target, nextPct, debounceSaveMs = debounceMs)
                }
            )
            }
        }
    }
}
