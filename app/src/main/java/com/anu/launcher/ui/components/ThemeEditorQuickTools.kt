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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import com.anu.launcher.ui.theme.withSurfaceOverride

private enum class QuickEditorSurfaceStyle(val label: String) {
    SOLID("Solid"),
    TRANSLUCENT("Translucent"),
    FROSTED_GLASS("Frosted Glass")
}

private val HOME_WIDGET_SURFACE_GROUP: Set<LauncherSurfaceTarget> = setOf(
    LauncherSurfaceTarget.WEATHER_CALENDAR,
    LauncherSurfaceTarget.NOTIFICATIONS,
    LauncherSurfaceTarget.ITEMS_WIDGET,
    LauncherSurfaceTarget.DOCK
)

private val OVERLAY_SURFACE_GROUP: Set<LauncherSurfaceTarget> = setOf(
    LauncherSurfaceTarget.FOLDER,
    LauncherSurfaceTarget.MENUS_AND_SHEETS,
    LauncherSurfaceTarget.AZ_PAD,
    LauncherSurfaceTarget.PAGES_OVERVIEW
)

@Composable
internal fun ThemeEditorQuickStylePanel(
    stateHolder: LauncherStateHolder,
    editingDark: Boolean,
    extractedWallpaperColors: List<Color>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onRecordUndo: (String?) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current
    val settings = stateHolder.state.settings
    val cardShape = MaterialTheme.shapes.medium

    val maxTranslucentOpacity = ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT -
        ThemeAppearanceConfig.SURFACE_OPACITY_STEP_PERCENT
    val lightOpacity = settings.resolvedSurfaceOpacityPercent(isDark = false)
    val darkOpacity = settings.resolvedSurfaceOpacityPercent(isDark = true)
    val activeOpacity = if (editingDark) darkOpacity else lightOpacity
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
    val surfaceStyle = when {
        settings.transparentSurfaces -> QuickEditorSurfaceStyle.FROSTED_GLASS
        isSolidForMode -> QuickEditorSurfaceStyle.SOLID
        else -> QuickEditorSurfaceStyle.TRANSLUCENT
    }

    val summaryText = buildString {
        append(
            when (surfaceStyle) {
                QuickEditorSurfaceStyle.FROSTED_GLASS ->
                    if (editingDark && settings.useAmoledInDarkMode) "Smoked Glass" else "Frosted Glass"
                QuickEditorSurfaceStyle.SOLID ->
                    if (editingDark && settings.useAmoledInDarkMode) "AMOLED Solid" else "Solid"
                QuickEditorSurfaceStyle.TRANSLUCENT ->
                    if (editingDark && settings.useAmoledInDarkMode) "AMOLED" else "Translucent"
            }
        )
        append(" • ")
        append(settings.themeAccent.label)
        if (settings.themeAccent != ThemeAccentOption.MONO && settings.themeSchemeStyle != ThemeSchemeStyleOption.TONAL_SPOT) {
            append(" (${settings.themeSchemeStyle.label})")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(
                width = if (expanded) 1.25.dp else 1.dp,
                color = if (expanded) palette.primary.copy(alpha = 0.6f) else palette.borderSubtle,
                shape = cardShape
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpanded)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_wallpaper),
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Quick Style",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expanded) "Collapse Quick Style" else "Expand Quick Style",
                tint = if (expanded) palette.primary else palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = transitions.expandEnter(),
            exit = transitions.shrinkExit()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = palette.divider)

                // 1. Surface Style (Solid / Translucent / Frosted Glass)
                Text(
                    text = "Surface style",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
                ExpressiveConnectedButtonGroup(
                    options = QuickEditorSurfaceStyle.entries,
                    selected = surfaceStyle,
                    labelOf = { it.label },
                    onSelect = { nextStyle ->
                        if (nextStyle == surfaceStyle) return@ExpressiveConnectedButtonGroup
                        onRecordUndo(null)
                        when (nextStyle) {
                            QuickEditorSurfaceStyle.SOLID -> {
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
                            QuickEditorSurfaceStyle.TRANSLUCENT -> {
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
                            QuickEditorSurfaceStyle.FROSTED_GLASS -> {
                                if (!settings.transparentSurfaces && activeOpacity < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                                    lastTranslucentOpacity = activeOpacity
                                }
                                stateHolder.updateSettings {
                                    copy(transparentSurfaces = true)
                                }
                            }
                        }
                    }
                )

                // 2. AMOLED black toggle when editing Dark mode
                if (editingDark) {
                    SettingToggleRow(
                        title = "AMOLED black in dark mode",
                        subtitle = if (surfaceStyle == QuickEditorSurfaceStyle.FROSTED_GLASS) {
                            "Deepens dark glass into pure-black smoked glass"
                        } else {
                            "Pure black OLED surfaces in dark mode"
                        },
                        checked = settings.useAmoledInDarkMode,
                        onCheckedChange = { checked ->
                            onRecordUndo(null)
                            stateHolder.updateSettings { copy(useAmoledInDarkMode = checked) }
                        }
                    )
                }

                // 3. Accent / Palette Picker
                Text(
                    text = "Color palette",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
                ThemeAccentPickerRow(
                    selectedAccent = settings.themeAccent,
                    isDark = editingDark,
                    customAccentColorArgb = settings.customAccentColorArgb,
                    wallpaperSwatchIndex = settings.wallpaperSwatchIndex,
                    onSelectAccent = { nextAccent ->
                        onRecordUndo(null)
                        stateHolder.updateSettings { copy(themeAccent = nextAccent) }
                    }
                )
                if (settings.themeAccent == ThemeAccentOption.CUSTOM) {
                    CustomAccentColorEditor(
                        colorArgb = settings.customAccentColorArgb,
                        onColorChange = { nextArgb ->
                            onRecordUndo("quickCustomAccent")
                            stateHolder.updateSettings { copy(customAccentColorArgb = nextArgb) }
                        }
                    )
                }
                if (
                    settings.themeAccent == ThemeAccentOption.WALLPAPER ||
                    (settings.transparentSurfaces && extractedWallpaperColors.isNotEmpty())
                ) {
                    ExtractedWallpaperColorsStrip(
                        swatches = extractedWallpaperColors,
                        selectedIndex = settings.wallpaperSwatchIndex,
                        selectable = settings.themeAccent == ThemeAccentOption.WALLPAPER,
                        onSelectIndex = { idx ->
                            onRecordUndo(null)
                            stateHolder.updateSettings { copy(wallpaperSwatchIndex = idx) }
                        }
                    )
                }

                // 4. Scheme Style (hidden in Mono)
                if (settings.themeAccent != ThemeAccentOption.MONO) {
                    Text(
                        text = "Scheme style",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSecondary
                    )
                    ThemeSchemeStylePickerRow(
                        selectedStyle = settings.themeSchemeStyle,
                        onSelectStyle = { nextStyle ->
                            onRecordUndo(null)
                            stateHolder.updateSettings { copy(themeSchemeStyle = nextStyle) }
                        }
                    )
                }

                // 5. Contrast & Surface Tint
                Text(
                    text = "Contrast level",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
                ThemeContrastPickerRow(
                    selectedContrast = settings.themeContrast,
                    onSelectContrast = { nextContrast ->
                        onRecordUndo(null)
                        stateHolder.updateSettings { copy(themeContrast = nextContrast) }
                    }
                )

                Text(
                    text = "Surface tint intensity",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
                ThemeSurfaceTintPickerRow(
                    selectedTint = settings.themeSurfaceTint,
                    onSelectTint = { nextTint ->
                        onRecordUndo(null)
                        stateHolder.updateSettings { copy(themeSurfaceTint = nextTint) }
                    }
                )
            }
        }
    }
}

@Composable
internal fun CopySurfaceStyleDialog(
    source: LauncherSurfaceTarget,
    modeLabel: String,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    onDismiss: () -> Unit,
    onApply: (destinations: Set<LauncherSurfaceTarget>, includeTextScale: Boolean, includeCornerRadius: Boolean) -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val menuOverride = LocalSurfaceColorOverrides.current.menusAndSheets
    val palette = remember(basePalette, menuOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuOverride)
    }
    val dialogShape = menuOverride.cornerRadiusDp?.let {
        RoundedCornerShape(it.coerceIn(0, 32).dp)
    } ?: MaterialTheme.shapes.extraLarge
    val rowShape = MaterialTheme.shapes.medium

    val allCandidates = remember(source) {
        LauncherSurfaceTarget.entries.filter { it != source }
    }
    val homeWidgetCandidates = remember(source) {
        HOME_WIDGET_SURFACE_GROUP.filterTo(LinkedHashSet()) { it != source }
    }
    val overlayCandidates = remember(source) {
        OVERLAY_SURFACE_GROUP.filterTo(LinkedHashSet()) { it != source }
    }

    val sourceOv = surfaceOverrides.forTarget(source)
    val sourceSummary = buildList {
        sourceOv.background?.let { add("BG ${it.keyRole.shortLabel} T${it.tone}") }
        sourceOv.backgroundOpacityPercent?.let { add("BG $it%") }
        sourceOv.text?.let { add("Pri ${it.keyRole.shortLabel} T${it.tone}") }
        sourceOv.textOpacityPercent?.let { add("Pri $it%") }
        sourceOv.secondaryText?.let { add("Sec ${it.keyRole.shortLabel} T${it.tone}") }
        sourceOv.secondaryTextOpacityPercent?.let { add("Sec $it%") }
        sourceOv.accentText?.let { add("Acc ${it.keyRole.shortLabel} T${it.tone}") }
        sourceOv.accentTextOpacityPercent?.let { add("Acc $it%") }
        sourceOv.border?.let { add("Bdr ${it.keyRole.shortLabel} T${it.tone}") }
        sourceOv.borderOpacityPercent?.let { add("Bdr $it%") }
    }.joinToString(" • ").ifEmpty { "Auto (resets selected targets to Auto)" }

    var selectedTargets by remember(source) {
        mutableStateOf(
            if (source in HOME_WIDGET_SURFACE_GROUP) homeWidgetCandidates.toSet() else emptySet()
        )
    }
    var includeTextScale by remember(source) {
        mutableStateOf(sourceOv.hasTextScaleOverride)
    }
    var includeCornerRadius by remember(source) {
        mutableStateOf(sourceOv.hasCornerRadiusOverride)
    }

    val allHomeSelected = homeWidgetCandidates.isNotEmpty() && homeWidgetCandidates.all { it in selectedTargets }
    val allOverlaysSelected = overlayCandidates.isNotEmpty() && overlayCandidates.all { it in selectedTargets }
    val allSelected = selectedTargets.size == allCandidates.size

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                CompositionLocalProvider(LocalLauncherPalette provides palette) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wallpaperBlurBackdrop(shape = dialogShape, ignoreParentBlur = true)
                            .frostedGlassSurface(
                                palette = palette,
                                shape = dialogShape,
                                surfaceColor = palette.dialogSurface,
                                borderWidth = 1.dp,
                                elevatedSheen = true
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(palette.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_copy),
                                    contentDescription = null,
                                    tint = palette.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Copy ${source.label} style",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$modeLabel mode • $sourceSummary",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Quick group selection chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExpressiveOptionChip(
                                label = "Home Widgets",
                                selected = allHomeSelected,
                                onClick = {
                                    selectedTargets = if (allHomeSelected) {
                                        selectedTargets - homeWidgetCandidates
                                    } else {
                                        selectedTargets + homeWidgetCandidates
                                    }
                                },
                                horizontalPadding = 10.dp,
                                verticalPadding = 6.dp,
                                compactText = true
                            )
                            ExpressiveOptionChip(
                                label = "Overlays",
                                selected = allOverlaysSelected,
                                onClick = {
                                    selectedTargets = if (allOverlaysSelected) {
                                        selectedTargets - overlayCandidates
                                    } else {
                                        selectedTargets + overlayCandidates
                                    }
                                },
                                horizontalPadding = 10.dp,
                                verticalPadding = 6.dp,
                                compactText = true
                            )
                            ExpressiveOptionChip(
                                label = if (allSelected) "Clear all" else "All surfaces",
                                selected = allSelected,
                                onClick = {
                                    selectedTargets = if (allSelected) emptySet() else allCandidates.toSet()
                                },
                                horizontalPadding = 10.dp,
                                verticalPadding = 6.dp,
                                compactText = true
                            )
                        }

                        HorizontalDivider(color = palette.divider)

                        // Multi-select surface destination list
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allCandidates.forEach { dest ->
                                val isChecked = dest in selectedTargets
                                val destOv = surfaceOverrides.forTarget(dest)
                                val existingCount = destOv.colorAndOpacityOverrideCount
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(
                                            if (isChecked) {
                                                palette.primaryContainer.copy(alpha = 0.62f)
                                            } else {
                                                palette.cardSurfaceSubtle
                                            }
                                        )
                                        .border(
                                            width = if (isChecked) 1.25.dp else 1.dp,
                                            color = if (isChecked) palette.primary else palette.borderSubtle,
                                            shape = rowShape
                                        )
                                        .clickable {
                                            selectedTargets = if (isChecked) {
                                                selectedTargets - dest
                                            } else {
                                                selectedTargets + dest
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isChecked) palette.onPrimaryContainer else palette.textPrimary
                                        )
                                        val note = buildString {
                                            if (existingCount > 0) {
                                                append("Has $existingCount custom (will replace)")
                                            } else {
                                                append("Currently Auto")
                                            }
                                            if (!dest.supportsSecondaryText) {
                                                append(" • no secondary")
                                            } else if (!dest.supportsAccentText) {
                                                append(" • no accent")
                                            }
                                        }
                                        Text(
                                            text = note,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isChecked) palette.onPrimaryContainer.copy(alpha = 0.8f) else palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(if (isChecked) palette.primary else Color.Transparent)
                                            .border(
                                                width = 1.5.dp,
                                                color = if (isChecked) palette.primary else palette.borderStrong,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isChecked) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_check),
                                                contentDescription = null,
                                                tint = palette.onPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Optional shared text scale & corner radius copy toggles
                        val scaleLabel = sourceOv.textScalePercent?.let { "$it%" } ?: "Auto (100%)"
                        SettingToggleRow(
                            title = "Also copy text size ($scaleLabel)",
                            subtitle = "Applies shared surface text size across Light & Dark",
                            checked = includeTextScale,
                            onCheckedChange = { includeTextScale = it }
                        )
                        val cornerLabel = sourceOv.cornerRadiusDp?.let { "${it}dp" } ?: "Auto"
                        SettingToggleRow(
                            title = "Also copy corner radius ($cornerLabel)",
                            subtitle = "Applies shared surface corner roundness across Light & Dark",
                            checked = includeCornerRadius,
                            onCheckedChange = { includeCornerRadius = it }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text("Cancel", color = palette.textSecondary)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = { onApply(selectedTargets, includeTextScale, includeCornerRadius) },
                                enabled = selectedTargets.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary
                                )
                            ) {
                                Text(
                                    text = if (selectedTargets.isEmpty()) {
                                        "Select targets"
                                    } else {
                                        "Apply to ${selectedTargets.size}"
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
