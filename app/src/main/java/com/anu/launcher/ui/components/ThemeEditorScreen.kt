package com.anu.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.applyThemeEditorSnapshot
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
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.ThemePresetConfig
import com.anu.launcher.model.ThemeRoleSeedAdjustment
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.ThemeToneSlot
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalHomePreviewPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.LocalWallpaperIsBright
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.rememberLauncherHomePaletteForMode
import com.anu.launcher.ui.theme.resolveKeyColorTone
import com.anu.launcher.ui.theme.resolveSurfaceCornerRadiusDp
import com.anu.launcher.ui.theme.withSurfaceOverride
import java.util.Locale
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

private enum class PreviewScene(val label: String) {
    HOME("Home"),
    OVERLAYS("Overlays")
}

private enum class SurfaceChannelTab(val label: String) {
    BACKGROUND("BG"),
    PRIMARY_TEXT("Primary"),
    SECONDARY_TEXT("Secondary"),
    ACCENT_TEXT("Accent"),
    BORDER("Border")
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
private val QuickToneSteps = listOf(0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 95, 100)
private val QuickSeedHueSteps = listOf(0, 30, 60, 90, 120, 150, 180, 210, 240, 270, 300, 330)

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

    // Real wallpaper preview thumbnail (null -> smooth fallback to extracted gradient)
    var wallpaperPreviewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(context) {
        wallpaperPreviewBitmap = WallpaperBlurRepository.loadWallpaperPreviewThumbnail(context)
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

    // Default unedited palette for Hold-to-Compare
    val defaultPreviewPalette = rememberLauncherHomePaletteForMode(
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

    // In-session Undo / Redo stack
    val undoStack = remember { mutableStateListOf<ThemeEditorSnapshot>() }
    val redoStack = remember { mutableStateListOf<ThemeEditorSnapshot>() }
    var lastUndoKey by remember { mutableStateOf<String?>(null) }
    var lastUndoTimeMs by remember { mutableLongStateOf(0L) }

    fun recordUndoPoint(coalesceKey: String? = null) {
        val now = android.os.SystemClock.uptimeMillis()
        val snap = captureThemeEditorSnapshot(stateHolder.state.settings)
        val shouldCoalesce = coalesceKey != null &&
            coalesceKey == lastUndoKey &&
            (now - lastUndoTimeMs) < SLIDER_UNDO_COALESCE_MS &&
            undoStack.isNotEmpty()
        if (!shouldCoalesce) {
            if (undoStack.lastOrNull() != snap) {
                if (undoStack.size >= MAX_UNDO_HISTORY) {
                    undoStack.removeAt(0)
                }
                undoStack.add(snap)
            }
        }
        lastUndoKey = coalesceKey
        lastUndoTimeMs = now
        if (redoStack.isNotEmpty()) {
            redoStack.clear()
        }
    }

    fun performUndo() {
        val prev = undoStack.removeLastOrNull() ?: return
        val current = captureThemeEditorSnapshot(stateHolder.state.settings)
        redoStack.add(current)
        lastUndoKey = null
        stateHolder.applyThemeEditorSnapshot(prev.presetConfig)
    }

    fun performRedo() {
        val next = redoStack.removeLastOrNull() ?: return
        val current = captureThemeEditorSnapshot(stateHolder.state.settings)
        undoStack.add(current)
        lastUndoKey = null
        stateHolder.applyThemeEditorSnapshot(next.presetConfig)
    }

    val hasCustomSharedText = settings.themeTextScalePercent != ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT ||
        settings.themeFontStyle != ThemeFontStyleOption.SYSTEM ||
        settings.iconLabelSizeSp != IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP ||
        settings.surfaceColorOverrides.sharedMetricsOverrideCount > 0

    var activeTab by rememberSaveable { mutableStateOf(ThemeEditorTab.KEY_COLORS) }
    var previewScene by rememberSaveable { mutableStateOf(PreviewScene.HOME) }
    var quickStyleExpanded by rememberSaveable { mutableStateOf(false) }
    var isComparingOriginal by remember { mutableStateOf(false) }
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
private fun ThemeEditorHomePreviewCanvas(
    homePalette: LauncherPalette,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    cornerRadiusDp: Int,
    showWidgetBorders: Boolean,
    wallpaperThumbnail: ImageBitmap?,
    scene: PreviewScene,
    onSelectScene: (PreviewScene) -> Unit,
    focusedSurface: LauncherSurfaceTarget?,
    canCompare: Boolean,
    isComparing: Boolean,
    onComparingChange: (Boolean) -> Unit,
    onTapSurface: (LauncherSurfaceTarget) -> Unit
) {
    fun previewShapeFor(target: LauncherSurfaceTarget): RoundedCornerShape {
        val r = resolveSurfaceCornerRadiusDp(target, cornerRadiusDp, surfaceOverrides).coerceIn(0, 24)
        return RoundedCornerShape(r.dp)
    }
    fun previewBorderWidthFor(target: LauncherSurfaceTarget, defaultDp: Float): androidx.compose.ui.unit.Dp {
        val ov = surfaceOverrides.forTarget(target)
        return when {
            ov.borderOpacityPercent == 0 -> 0.dp
            ov.border != null || (ov.borderOpacityPercent ?: 0) > 0 -> maxOf(defaultDp, 1f).dp
            else -> defaultDp.dp
        }
    }
    val wcShape = remember(cornerRadiusDp, surfaceOverrides.weatherCalendar.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.WEATHER_CALENDAR) }
    val folderShape = remember(cornerRadiusDp, surfaceOverrides.folder.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.FOLDER) }
    val notifRadiusDp = resolveSurfaceCornerRadiusDp(LauncherSurfaceTarget.NOTIFICATIONS, cornerRadiusDp, surfaceOverrides).coerceIn(0, 24)
    val notifShape = remember(notifRadiusDp) { RoundedCornerShape(notifRadiusDp.dp) }
    val innerRadius = (notifRadiusDp * 0.72f).roundToInt().coerceIn(0, 16).dp
    val innerShape = remember(innerRadius) { RoundedCornerShape(innerRadius) }
    val itemsShape = remember(cornerRadiusDp, surfaceOverrides.itemsWidget.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.ITEMS_WIDGET) }
    val drawerShape = remember(cornerRadiusDp, surfaceOverrides.appDrawer.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.APP_DRAWER) }
    val dockShape = remember(cornerRadiusDp, surfaceOverrides.dock.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.DOCK) }
    val menuShape = remember(cornerRadiusDp, surfaceOverrides.menusAndSheets.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.MENUS_AND_SHEETS) }
    val azShape = remember(cornerRadiusDp, surfaceOverrides.azPad.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.AZ_PAD) }
    val pagesShape = remember(cornerRadiusDp, surfaceOverrides.pagesOverview.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.PAGES_OVERVIEW) }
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
    val itemsPal = remember(homePalette, surfaceOverrides.itemsWidget) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.ITEMS_WIDGET, surfaceOverrides.itemsWidget)
    }
    val drawerPal = remember(homePalette, surfaceOverrides.appDrawer) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.APP_DRAWER, surfaceOverrides.appDrawer)
    }
    val dockPal = remember(homePalette, surfaceOverrides.dock) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.DOCK, surfaceOverrides.dock)
    }
    val menuPal = remember(homePalette, surfaceOverrides.menusAndSheets) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, surfaceOverrides.menusAndSheets)
    }
    val azPal = remember(homePalette, surfaceOverrides.azPad) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.AZ_PAD, surfaceOverrides.azPad)
    }
    val pagesPal = remember(homePalette, surfaceOverrides.pagesOverview) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.PAGES_OVERVIEW, surfaceOverrides.pagesOverview)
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

    fun Modifier.focusRing(target: LauncherSurfaceTarget, shape: RoundedCornerShape): Modifier =
        if (!isComparing && focusedSurface == target) {
            this.border(1.75.dp, homePalette.primary, shape)
        } else {
            this
        }

    CompositionLocalProvider(
        LocalLauncherPalette provides homePalette,
        LocalSurfaceColorOverrides provides surfaceOverrides
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(outerFrameShape)
                .background(wallpaperBrush)
                .border(0.75.dp, homePalette.borderSubtle, outerFrameShape)
        ) {
            if (wallpaperThumbnail != null) {
                Image(
                    bitmap = wallpaperThumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Preview control strip: Home / Overlays switcher + Tap hint + Hold-to-Compare
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PreviewScene.entries.forEach { option ->
                            val selected = scene == option
                            val bg = if (selected) {
                                homePalette.primary
                            } else {
                                homePalette.dialogSurface.copy(alpha = 0.72f)
                            }
                            val fg = if (selected) homePalette.onPrimary else homePalette.textPrimary
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(bg)
                                    .clickable { onSelectScene(option) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = fg
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isComparing) {
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(homePalette.primaryContainer)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Default",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = homePalette.onPrimaryContainer
                                )
                            }
                        }
                        if (canCompare) {
                            Row(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(homePalette.dialogSurface.copy(alpha = 0.78f))
                                    .border(0.75.dp, homePalette.borderSubtle, pillShape)
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                onComparingChange(true)
                                                try {
                                                    tryAwaitRelease()
                                                } finally {
                                                    onComparingChange(false)
                                                }
                                            }
                                        )
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    painter = painterResource(if (isComparing) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                    contentDescription = "Hold to compare default",
                                    tint = homePalette.textPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Compare",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = homePalette.textPrimary
                                )
                            }
                        }
                    }
                }

                if (scene == PreviewScene.HOME) {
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
                                        shape = wcShape,
                                        surfaceColor = wcPal.cardSurfaceSubtle,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.WEATHER_CALENDAR, if (showWidgetBorders) 0.75f else 0f),
                                        elevatedSheen = false
                                    )
                                    .focusRing(LauncherSurfaceTarget.WEATHER_CALENDAR, wcShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.WEATHER_CALENDAR) }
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
                                        shape = folderShape,
                                        surfaceColor = folderPal.dialogSurface,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.FOLDER, 0.75f),
                                        elevatedSheen = true
                                    )
                                    .focusRing(LauncherSurfaceTarget.FOLDER, folderShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.FOLDER) }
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
                                    shape = notifShape,
                                    surfaceColor = outerNotifBg,
                                    borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.NOTIFICATIONS, if (showWidgetBorders) 1f else 0f),
                                    elevatedSheen = false
                                )
                                .focusRing(LauncherSurfaceTarget.NOTIFICATIONS, notifShape)
                                .clickable { onTapSurface(LauncherSurfaceTarget.NOTIFICATIONS) }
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

                    // Row 3: Items Widget + Home Wallpaper Icon Label
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProvideSurfaceTextScale(LauncherSurfaceTarget.ITEMS_WIDGET) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .frostedGlassSurface(
                                        palette = itemsPal,
                                        shape = itemsShape,
                                        surfaceColor = itemsPal.cardSurfaceSubtle,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.ITEMS_WIDGET, if (showWidgetBorders) 0.75f else 0f),
                                        elevatedSheen = false
                                    )
                                    .focusRing(LauncherSurfaceTarget.ITEMS_WIDGET, itemsShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.ITEMS_WIDGET) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_star),
                                    contentDescription = null,
                                    tint = itemsPal.textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Items Widget",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = itemsPal.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "• Pinned",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = itemsPal.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Sample Home wallpaper icon label (previews homeTextPrimary & homeTextOpacityPercent)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(homePalette.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_home),
                                    contentDescription = null,
                                    tint = homePalette.onPrimaryContainer,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            Text(
                                text = "Home Label",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    shadow = Shadow(
                                        color = homePalette.homeTextShadow,
                                        offset = Offset(0f, 1.5f),
                                        blurRadius = 3f
                                    )
                                ),
                                fontWeight = FontWeight.Medium,
                                color = homePalette.homeTextPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    // Row 4: App Drawer + Dock Preview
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
                                        shape = drawerShape,
                                        surfaceColor = drawerPal.drawerBackground,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.APP_DRAWER, 0.75f),
                                        elevatedSheen = false
                                    )
                                    .focusRing(LauncherSurfaceTarget.APP_DRAWER, drawerShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.APP_DRAWER) }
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
                                    shape = dockShape,
                                    surfaceColor = dockBg,
                                    borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.DOCK, if (showWidgetBorders) 1f else 0f),
                                    elevatedSheen = false
                                )
                                .focusRing(LauncherSurfaceTarget.DOCK, dockShape)
                                .clickable { onTapSurface(LauncherSurfaceTarget.DOCK) }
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
                } else {
                    // OVERLAYS SCENE: Menus & Sheets + A-Z Pad + Pages Overview + Key Role Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Menus & Sheets preview
                        ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .frostedGlassSurface(
                                        palette = menuPal,
                                        shape = menuShape,
                                        surfaceColor = menuPal.dialogSurface,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.MENUS_AND_SHEETS, 0.75f),
                                        elevatedSheen = true
                                    )
                                    .focusRing(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.MENUS_AND_SHEETS) }
                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_more_vert),
                                        contentDescription = null,
                                        tint = menuPal.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Menus & Sheets",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = menuPal.textPrimary,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = "Edit • Pin • Settings",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = menuPal.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // A-Z Quick Pad preview
                        ProvideSurfaceTextScale(LauncherSurfaceTarget.AZ_PAD) {
                            Column(
                                modifier = Modifier
                                    .frostedGlassSurface(
                                        palette = azPal,
                                        shape = azShape,
                                        surfaceColor = azPal.dialogSurface,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.AZ_PAD, 0.75f),
                                        elevatedSheen = true
                                    )
                                    .focusRing(LauncherSurfaceTarget.AZ_PAD, azShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.AZ_PAD) }
                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "A–Z Pad",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = azPal.textPrimary,
                                    maxLines = 1
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("A", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = azPal.primary)
                                    Text("B", style = MaterialTheme.typography.labelSmall, color = azPal.textPrimary)
                                    Text("C", style = MaterialTheme.typography.labelSmall, color = azPal.textMuted)
                                }
                            }
                        }
                    }

                    // Pages Overview preview
                    ProvideSurfaceTextScale(LauncherSurfaceTarget.PAGES_OVERVIEW) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .frostedGlassSurface(
                                    palette = pagesPal,
                                    shape = pagesShape,
                                    surfaceColor = pagesPal.dialogSurface,
                                    borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.PAGES_OVERVIEW, 0.75f),
                                    elevatedSheen = true
                                )
                                .focusRing(LauncherSurfaceTarget.PAGES_OVERVIEW, pagesShape)
                                .clickable { onTapSurface(LauncherSurfaceTarget.PAGES_OVERVIEW) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pages Overview",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pagesPal.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Page 1 of 3 • Primary Home",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pagesPal.textSecondary,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(pagesPal.primary)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "+ Page",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pagesPal.onPrimary
                                )
                            }
                        }
                    }
                }

                // Bottom Key Container / on*Container Live Pills (visible in both scenes)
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

@Composable
private fun SurfaceContrastMeterRow(
    contrastRatio: Float,
    minTargetRatio: Float,
    bgSample: Color,
    fgSample: Color,
    onFixContrast: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val isLow = contrastRatio < minTargetRatio
    val grade = when {
        contrastRatio >= 7.0f -> "AAA"
        contrastRatio >= 4.5f -> "AA"
        contrastRatio >= 3.0f -> "Large"
        else -> "Low"
    }
    val ratioText = String.format(Locale.US, "%.1f:1", contrastRatio)
    val rowShape = MaterialTheme.shapes.small
    val containerBg = if (isLow) {
        palette.errorContainer.copy(alpha = 0.72f)
    } else {
        palette.cardSurfaceElevated
    }
    val borderCol = if (isLow) palette.danger.copy(alpha = 0.65f) else palette.borderSubtle
    val labelCol = if (isLow) palette.onErrorContainer else palette.textSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(containerBg)
            .border(1.dp, borderCol, rowShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(bgSample)
                .border(0.75.dp, palette.borderStrong, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Aa",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fgSample
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Contrast $ratioText • $grade",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isLow) palette.onErrorContainer else palette.textPrimary
            )
            Text(
                text = if (isLow) {
                    "Below recommended readability against surface background"
                } else {
                    "Legible against active surface background"
                },
                style = MaterialTheme.typography.labelSmall,
                color = labelCol,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isLow) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.primary)
                    .clickable(onClick = onFixContrast)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Fix",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onPrimary
                )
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
                        stateHolder.updateModePrimaryTextOpacity(editingDark, null)
                        stateHolder.updateModeSecondaryTextOpacity(editingDark, null)
                        stateHolder.updateModeHomeTextOpacity(editingDark, null)
                        stateHolder.updateModeHomeTextColorMode(editingDark, HomeTextColorMode.AUTO)
                        stateHolder.updateModeHomeTextShadowStrength(editingDark, null)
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
                "Auto (~${(editingPreviewPalette.textSecondary.alpha * 100f).roundToInt()}%)"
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

@Composable
private fun OptionalOpacitySliderRow(
    title: String,
    subtitle: String,
    opacityPercent: Int?,
    fallbackPercent: Int,
    minPercent: Int,
    stepPercent: Int = ThemeAppearanceConfig.OPACITY_OVERRIDE_STEP_PERCENT,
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
            step = stepPercent,
            valueSuffix = "%",
            valueFormatter = { v -> if (opacityPercent == null) "Auto" else "$v%" },
            onValueChange = { next ->
                onChange(next, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )
    }
}

@Composable
private fun SurfaceCornerRadiusSliderRow(
    title: String,
    subtitle: String,
    cornerRadiusDp: Int?,
    fallbackRadiusDp: Int,
    onChange: (Int?, Long) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val effectiveVal = (cornerRadiusDp ?: fallbackRadiusDp).coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        if (cornerRadiusDp != null) {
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
            min = NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            max = NotificationWidgetConfig.MAX_CORNER_RADIUS_DP,
            step = NotificationWidgetConfig.CORNER_RADIUS_STEP_DP,
            valueSuffix = "dp",
            valueFormatter = { v -> if (cornerRadiusDp == null) "Auto" else "${v}dp" },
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
private fun RoleSeedHueChromaEditor(
    role: ThemeColorRole,
    seedAdjustment: ThemeRoleSeedAdjustment,
    liveSeedColor: Color,
    onSetHue: (Int?, Long) -> Unit,
    onSetChroma: (Int?, Long) -> Unit,
    onResetSeed: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val liveLch = remember(liveSeedColor) { ColorMath.toOklch(liveSeedColor) }
    val fallbackHue = liveLch.h.roundToInt().coerceIn(0, 355)
    val effectiveHue = (seedAdjustment.hueDegrees ?: fallbackHue).coerceIn(
        ThemeAppearanceConfig.MIN_SEED_HUE_DEGREES,
        ThemeAppearanceConfig.MAX_SEED_HUE_DEGREES
    )
    val effectiveChroma = (seedAdjustment.chromaPercent ?: ThemeAppearanceConfig.DEFAULT_SEED_CHROMA_PERCENT).coerceIn(
        ThemeAppearanceConfig.MIN_SEED_CHROMA_PERCENT,
        ThemeAppearanceConfig.MAX_SEED_CHROMA_PERCENT
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(liveSeedColor.copy(alpha = 1f))
                        .border(1.dp, palette.borderStrong, CircleShape)
                )
                Text(
                    text = "${role.label} seed hue & chroma",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
            }
            if (!seedAdjustment.isEmpty) {
                TextButton(onClick = onResetSeed) {
                    Text("Reset seed", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }

        // 12 spectral hue quick swatches + Auto
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressiveOptionChip(
                label = "Auto",
                selected = seedAdjustment.hueDegrees == null,
                onClick = { onSetHue(null, 0L) },
                horizontalPadding = 9.dp,
                verticalPadding = 5.dp,
                compactText = true
            )
            QuickSeedHueSteps.forEach { hueDeg ->
                val swatchColor = remember(hueDeg) {
                    ColorMath.fromOklch(l = 0.62f, c = 0.16f, h = hueDeg.toFloat())
                }
                val isSelected = seedAdjustment.hueDegrees == hueDeg
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (isSelected) 2.25.dp else 0.75.dp,
                            color = if (isSelected) palette.textPrimary else palette.borderStrong,
                            shape = CircleShape
                        )
                        .clickable { onSetHue(hueDeg, 0L) }
                )
            }
        }

        SettingSliderRow(
            title = "Seed hue",
            subtitle = if (seedAdjustment.hueDegrees == null) {
                "Auto (~${fallbackHue}° from active scheme)"
            } else {
                "Custom hue angle for ${role.label} palette"
            },
            value = effectiveHue,
            min = ThemeAppearanceConfig.MIN_SEED_HUE_DEGREES,
            max = ThemeAppearanceConfig.MAX_SEED_HUE_DEGREES,
            step = ThemeAppearanceConfig.SEED_HUE_STEP_DEGREES,
            valueSuffix = "°",
            valueFormatter = { v -> if (seedAdjustment.hueDegrees == null) "Auto" else "${v}°" },
            onValueChange = { nextHue ->
                onSetHue(nextHue, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )

        SettingSliderRow(
            title = "Seed chroma (saturation)",
            subtitle = when {
                seedAdjustment.chromaPercent == null -> "Auto (100%)"
                seedAdjustment.chromaPercent == 0 -> "Neutral gray (0%)"
                else -> "Vividness multiplier for ${role.label} (0% = gray, 200% = vivid)"
            },
            value = effectiveChroma,
            min = ThemeAppearanceConfig.MIN_SEED_CHROMA_PERCENT,
            max = ThemeAppearanceConfig.MAX_SEED_CHROMA_PERCENT,
            step = ThemeAppearanceConfig.SEED_CHROMA_STEP_PERCENT,
            valueSuffix = "%",
            valueFormatter = { v -> if (seedAdjustment.chromaPercent == null) "Auto" else "$v%" },
            onValueChange = { nextChroma ->
                val resolved = if (nextChroma == ThemeAppearanceConfig.DEFAULT_SEED_CHROMA_PERCENT) null else nextChroma
                onSetChroma(resolved, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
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
