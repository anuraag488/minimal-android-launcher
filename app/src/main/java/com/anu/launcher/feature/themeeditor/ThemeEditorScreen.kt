package com.anu.launcher.feature.themeeditor
import com.anu.launcher.core.ui.ConfirmDeleteItemDialog
import com.anu.launcher.core.ui.ExpressiveConnectedButtonGroup

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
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
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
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
import com.anu.launcher.ui.theme.LocalWallpaperIsBright
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.ui.theme.rememberLauncherHomePaletteForMode
import com.anu.launcher.ui.theme.resolveKeyColorTone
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

internal enum class SurfaceChannelTab(val label: String) {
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

internal fun liveColorForSlot(palette: LauncherPalette, slot: ThemeToneSlot): Color = when (slot) {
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

internal fun liveBackgroundForSurface(palette: LauncherPalette, target: LauncherSurfaceTarget): Color = when (target) {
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

internal fun approxToneOf(color: Color): Int =
    (ColorMath.toOklch(color.copy(alpha = 1f)).l * 100f).roundToInt().coerceIn(0, 100)

internal fun findBestLegibleTone(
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

