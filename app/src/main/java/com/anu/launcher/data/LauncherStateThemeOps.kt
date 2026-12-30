package com.anu.launcher.data
import com.anu.launcher.model.KeyColorToneRef
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.SavedThemePreset
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemePresetConfig
import com.anu.launcher.model.ThemeRoleSeedAdjustment
import com.anu.launcher.model.ThemeToneSlot
import com.anu.launcher.model.HomeTextColorMode
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationWidgetConfig
import java.util.UUID

fun LauncherStateHolder.resetThemeAndSurfacesToDefaults() {
    val defaults = LauncherSettings()
    updateSettings {
        copy(
            themeMode = defaults.themeMode,
            transparentSurfaces = defaults.transparentSurfaces,
            useAmoledInDarkMode = defaults.useAmoledInDarkMode,
            themeAccent = defaults.themeAccent,
            themeSchemeStyle = defaults.themeSchemeStyle,
            customAccentColorArgb = defaults.customAccentColorArgb,
            wallpaperSwatchIndex = defaults.wallpaperSwatchIndex,
            themeContrast = defaults.themeContrast,
            themeSurfaceTint = defaults.themeSurfaceTint,
            themeMotionStyle = defaults.themeMotionStyle,
            transitionDurationMs = defaults.transitionDurationMs,
            themeFontStyle = defaults.themeFontStyle,
            themeTextScalePercent = defaults.themeTextScalePercent,
            surfaceOpacityPercent = defaults.surfaceOpacityPercent,
            glassBlurRadiusDp = defaults.glassBlurRadiusDp,
            blurBehindFolder = defaults.blurBehindFolder,
            blurBehindAppDrawer = defaults.blurBehindAppDrawer,
            cardCornerRadiusDp = defaults.cardCornerRadiusDp,
            showWidgetBorders = defaults.showWidgetBorders,
            widgetBlurEnabled = defaults.widgetBlurEnabled,
            widgetBlurRadiusDp = defaults.widgetBlurRadiusDp,
            widgetBlurVibrancyPercent = defaults.widgetBlurVibrancyPercent,
            widgetBlurGrainEnabled = defaults.widgetBlurGrainEnabled,
            transparentStatusBar = defaults.transparentStatusBar,
            transparentNavigationBar = defaults.transparentNavigationBar,
            surfaceColorOverrides = defaults.surfaceColorOverrides,
            lightThemeAdjustments = defaults.lightThemeAdjustments,
            darkThemeAdjustments = defaults.darkThemeAdjustments
        )
    }
}

private inline fun LauncherSettings.updateModeAdjustments(
    isDark: Boolean,
    transform: ThemeModeAdjustments.() -> ThemeModeAdjustments
): LauncherSettings = if (isDark) {
    copy(darkThemeAdjustments = darkThemeAdjustments.transform())
} else {
    copy(lightThemeAdjustments = lightThemeAdjustments.transform())
}

private inline fun LauncherStateHolder.updateModeSettings(
    isDark: Boolean,
    debounceSaveMs: Long = 0L,
    crossinline transform: ThemeModeAdjustments.() -> ThemeModeAdjustments
) {
    updateSettings(debounceSaveMs = debounceSaveMs) { updateModeAdjustments(isDark) { transform() } }
}

private inline fun LauncherStateHolder.updateThemeRoleSeed(
    isDark: Boolean,
    role: ThemeColorRole,
    debounceSaveMs: Long = 0L,
    crossinline transform: ThemeRoleSeedAdjustment.() -> ThemeRoleSeedAdjustment
) {
    if (!role.supportsSeedTuning) return
    updateModeSettings(isDark, debounceSaveMs) {
        copy(colorOverrides = colorOverrides.withRoleSeedAdjustment(role, colorOverrides.seedFor(role).transform()))
    }
}

private inline fun LauncherStateHolder.updateModeSurfaceOverride(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    debounceSaveMs: Long = 0L,
    crossinline transform: SurfaceColorOverride.() -> SurfaceColorOverride
) {
    updateModeSettings(isDark, debounceSaveMs) {
        val cur = surfaceColorOverrides.forTarget(target).withoutSharedMetrics()
        copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.transform()))
    }
}

private inline fun LauncherStateHolder.updateSharedSurfaceOverride(
    target: LauncherSurfaceTarget,
    debounceSaveMs: Long = 0L,
    crossinline transform: SurfaceColorOverride.() -> SurfaceColorOverride
) {
    updateSettings(debounceSaveMs = debounceSaveMs) {
        val shared = surfaceColorOverrides.onlySharedMetrics()
        copy(surfaceColorOverrides = shared.withTarget(target, shared.forTarget(target).transform()))
    }
}

private fun clampTextOpacity(opacityPercent: Int?): Int? =
    opacityPercent?.coerceIn(ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT, ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT)

fun LauncherStateHolder.updateThemeSlotTone(isDark: Boolean, slot: ThemeToneSlot, tone: Int?, debounceSaveMs: Long = 0L) =
    updateModeSettings(isDark, debounceSaveMs) { copy(colorOverrides = colorOverrides.withSlotTone(slot, tone)) }

fun LauncherStateHolder.updateThemeRoleSeedHue(isDark: Boolean, role: ThemeColorRole, hueDegrees: Int?, debounceSaveMs: Long = 0L) =
    updateThemeRoleSeed(isDark, role, debounceSaveMs) { copy(hueDegrees = hueDegrees) }

fun LauncherStateHolder.updateThemeRoleSeedChroma(isDark: Boolean, role: ThemeColorRole, chromaPercent: Int?, debounceSaveMs: Long = 0L) =
    updateThemeRoleSeed(isDark, role, debounceSaveMs) { copy(chromaPercent = chromaPercent) }

fun LauncherStateHolder.resetThemeRoleSeed(isDark: Boolean, role: ThemeColorRole) =
    updateThemeRoleSeed(isDark, role) { ThemeRoleSeedAdjustment() }

fun LauncherStateHolder.resetThemeKeyColorRole(isDark: Boolean, role: ThemeColorRole) =
    updateModeSettings(isDark) { copy(colorOverrides = colorOverrides.resetRole(role)) }

fun LauncherStateHolder.clearThemeColorOverrides(isDark: Boolean) =
    updateModeSettings(isDark) { copy(colorOverrides = ThemeColorOverrides()) }

fun LauncherStateHolder.updateSurfaceBackgroundTone(isDark: Boolean, target: LauncherSurfaceTarget, ref: KeyColorToneRef?, debounceSaveMs: Long = 0L) =
    updateModeSurfaceOverride(isDark, target, debounceSaveMs) { copy(background = ref) }

fun LauncherStateHolder.updateSurfaceTextTone(isDark: Boolean, target: LauncherSurfaceTarget, ref: KeyColorToneRef?, debounceSaveMs: Long = 0L) =
    updateModeSurfaceOverride(isDark, target, debounceSaveMs) { copy(text = ref) }

fun LauncherStateHolder.updateSurfaceSecondaryTextTone(isDark: Boolean, target: LauncherSurfaceTarget, ref: KeyColorToneRef?, debounceSaveMs: Long = 0L) =
    updateModeSurfaceOverride(isDark, target, debounceSaveMs) { copy(secondaryText = ref) }

fun LauncherStateHolder.updateSurfaceAccentTextTone(isDark: Boolean, target: LauncherSurfaceTarget, ref: KeyColorToneRef?, debounceSaveMs: Long = 0L) =
    updateModeSurfaceOverride(isDark, target, debounceSaveMs) { copy(accentText = ref) }

fun LauncherStateHolder.updateSurfaceBorderTone(isDark: Boolean, target: LauncherSurfaceTarget, ref: KeyColorToneRef?, debounceSaveMs: Long = 0L) =
    updateModeSurfaceOverride(isDark, target, debounceSaveMs) { copy(border = ref) }

fun LauncherStateHolder.updateSurfaceBorderOpacity(isDark: Boolean, target: LauncherSurfaceTarget, opacityPercent: Int?, debounceSaveMs: Long = 0L) {
    val clean = opacityPercent?.coerceIn(ThemeAppearanceConfig.MIN_BORDER_OPACITY_PERCENT, ThemeAppearanceConfig.MAX_BORDER_OPACITY_PERCENT)
    updateModeSurfaceOverride(isDark, target, debounceSaveMs) { copy(borderOpacityPercent = clean) }
}

fun LauncherStateHolder.updateSurfaceCornerRadiusDp(target: LauncherSurfaceTarget, cornerRadiusDp: Int?, debounceSaveMs: Long = 0L) {
    val clean = cornerRadiusDp?.coerceIn(NotificationWidgetConfig.MIN_CORNER_RADIUS_DP, NotificationWidgetConfig.MAX_CORNER_RADIUS_DP)
    updateSharedSurfaceOverride(target, debounceSaveMs) { copy(cornerRadiusDp = clean) }
}

fun LauncherStateHolder.updateSurfaceTextScalePercent(target: LauncherSurfaceTarget, scalePercent: Int?, debounceSaveMs: Long = 0L) {
    val clean = scalePercent
        ?.coerceIn(ThemeAppearanceConfig.MIN_SURFACE_TEXT_SCALE_PERCENT, ThemeAppearanceConfig.MAX_SURFACE_TEXT_SCALE_PERCENT)
        ?.takeIf { it != ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT }
    updateSharedSurfaceOverride(target, debounceSaveMs) { copy(textScalePercent = clean) }
}

fun LauncherStateHolder.updateSurfaceBackgroundOpacity(isDark: Boolean, target: LauncherSurfaceTarget, opacityPercent: Int?, debounceSaveMs: Long = 0L) {
    val clean = opacityPercent?.coerceIn(ThemeAppearanceConfig.MIN_SURFACE_OVERRIDE_OPACITY_PERCENT, ThemeAppearanceConfig.MAX_SURFACE_OVERRIDE_OPACITY_PERCENT)
    updateModeSurfaceOverride(isDark, target, debounceSaveMs) { copy(backgroundOpacityPercent = clean) }
}

fun LauncherStateHolder.updateSurfaceTextOpacity(isDark: Boolean, target: LauncherSurfaceTarget, opacityPercent: Int?, debounceSaveMs: Long = 0L) =
    updateModeSurfaceOverride(isDark, target, debounceSaveMs) { copy(textOpacityPercent = clampTextOpacity(opacityPercent)) }

fun LauncherStateHolder.updateSurfaceSecondaryTextOpacity(isDark: Boolean, target: LauncherSurfaceTarget, opacityPercent: Int?, debounceSaveMs: Long = 0L) =
    updateModeSurfaceOverride(isDark, target, debounceSaveMs) { copy(secondaryTextOpacityPercent = clampTextOpacity(opacityPercent)) }

fun LauncherStateHolder.updateSurfaceAccentTextOpacity(isDark: Boolean, target: LauncherSurfaceTarget, opacityPercent: Int?, debounceSaveMs: Long = 0L) =
    updateModeSurfaceOverride(isDark, target, debounceSaveMs) { copy(accentTextOpacityPercent = clampTextOpacity(opacityPercent)) }

fun LauncherStateHolder.updateModeSurfaceOpacityPercent(isDark: Boolean, opacityPercent: Int?, debounceSaveMs: Long = 0L) {
    val clean = opacityPercent?.coerceIn(ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT, ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT)
    updateModeSettings(isDark, debounceSaveMs) { copy(surfaceOpacityPercent = clean) }
}

fun LauncherStateHolder.updateModePrimaryTextOpacity(isDark: Boolean, opacityPercent: Int?, debounceSaveMs: Long = 0L) =
    updateModeSettings(isDark, debounceSaveMs) { copy(primaryTextOpacityPercent = clampTextOpacity(opacityPercent)) }

fun LauncherStateHolder.updateModeSecondaryTextOpacity(isDark: Boolean, opacityPercent: Int?, debounceSaveMs: Long = 0L) =
    updateModeSettings(isDark, debounceSaveMs) { copy(secondaryTextOpacityPercent = clampTextOpacity(opacityPercent)) }

fun LauncherStateHolder.updateModeHomeTextOpacity(isDark: Boolean, opacityPercent: Int?, debounceSaveMs: Long = 0L) =
    updateModeSettings(isDark, debounceSaveMs) { copy(homeTextOpacityPercent = clampTextOpacity(opacityPercent)) }

fun LauncherStateHolder.updateModeHomeTextColorMode(isDark: Boolean, mode: HomeTextColorMode) =
    updateModeSettings(isDark) { copy(homeTextColorMode = mode) }

fun LauncherStateHolder.updateModeHomeTextShadowStrength(isDark: Boolean, strengthPercent: Int?, debounceSaveMs: Long = 0L) {
    val clean = strengthPercent?.coerceIn(ThemeAppearanceConfig.MIN_HOME_TEXT_SHADOW_PERCENT, ThemeAppearanceConfig.MAX_HOME_TEXT_SHADOW_PERCENT)
    updateModeSettings(isDark, debounceSaveMs) { copy(homeTextShadowStrengthPercent = clean) }
}

fun LauncherStateHolder.resetSurfaceColorOverride(isDark: Boolean, target: LauncherSurfaceTarget) =
    updateModeSettings(isDark) { copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, SurfaceColorOverride())) }

fun LauncherStateHolder.clearAllSurfaceColorOverrides(isDark: Boolean) =
    updateModeSettings(isDark) { copy(surfaceColorOverrides = LauncherSurfaceColorOverrides()) }

fun LauncherStateHolder.resetThemeModeAdjustments(isDark: Boolean) =
    updateModeSettings(isDark) { ThemeModeAdjustments() }

fun LauncherStateHolder.mirrorThemeAdjustmentsToOppositeMode(fromDark: Boolean) {
    updateSettings {
        val source = themeAdjustmentsFor(fromDark)
        val inverted = source.invertedForOppositeMode()
        if (fromDark) {
            copy(lightThemeAdjustments = inverted)
        } else {
            copy(darkThemeAdjustments = inverted)
        }
    }
}

fun LauncherStateHolder.copySurfaceStyleToTargets(
    isDark: Boolean,
    source: LauncherSurfaceTarget,
    destinations: Set<LauncherSurfaceTarget>,
    includeTextScale: Boolean = false,
    includeCornerRadius: Boolean = false
) {
    val cleanDestinations = destinations.filterTo(LinkedHashSet()) { it != source }
    if (cleanDestinations.isEmpty()) return
    updateSettings {
        val srcOverride = themeAdjustmentsFor(isDark)
            .surfaceColorOverrides
            .forTarget(source)
            .withoutSharedMetrics()
        val withModeUpdated = updateModeAdjustments(isDark) {
            var nextSurfaces = surfaceColorOverrides
            cleanDestinations.forEach { dest ->
                val adapted = srcOverride.copy(
                    secondaryText = if (dest.supportsSecondaryText) srcOverride.secondaryText else null,
                    secondaryTextOpacityPercent = if (dest.supportsSecondaryText) srcOverride.secondaryTextOpacityPercent else null,
                    accentText = if (dest.supportsAccentText) srcOverride.accentText else null,
                    accentTextOpacityPercent = if (dest.supportsAccentText) srcOverride.accentTextOpacityPercent else null,
                    textScalePercent = null,
                    cornerRadiusDp = null
                )
                nextSurfaces = nextSurfaces.withTarget(dest, adapted)
            }
            copy(surfaceColorOverrides = nextSurfaces)
        }
        if (includeTextScale || includeCornerRadius) {
            val shared = withModeUpdated.surfaceColorOverrides.onlySharedMetrics()
            val srcShared = shared.forTarget(source)
            var nextShared = shared
            cleanDestinations.forEach { dest ->
                val cur = nextShared.forTarget(dest)
                nextShared = nextShared.withTarget(
                    dest,
                    cur.copy(
                        textScalePercent = if (includeTextScale) srcShared.textScalePercent else cur.textScalePercent,
                        cornerRadiusDp = if (includeCornerRadius) srcShared.cornerRadiusDp else cur.cornerRadiusDp
                    )
                )
            }
            withModeUpdated.copy(surfaceColorOverrides = nextShared)
        } else {
            withModeUpdated
        }
    }
}

fun LauncherStateHolder.applyThemePresetConfig(config: ThemePresetConfig) {
    val clean = config.sanitized()
    updateSettings { withAppliedThemePreset(clean) }
}

fun LauncherStateHolder.saveCurrentThemeAsPreset(
    name: String,
    overwriteId: String? = null
): SavedThemePreset {
    val cleanName = name.trim()
        .take(ThemeAppearanceConfig.MAX_THEME_PRESET_NAME_LENGTH)
        .ifBlank { "Custom Theme" }
    val preset = SavedThemePreset(
        id = overwriteId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
        name = cleanName,
        createdAtMillis = System.currentTimeMillis(),
        config = state.settings.toThemePresetConfig().sanitized()
    )
    update { current ->
        val existingIdx = current.savedThemePresets.indexOfFirst { it.id == preset.id }
        val next = if (existingIdx >= 0) {
            current.savedThemePresets.mapIndexed { idx, p -> if (idx == existingIdx) preset else p }
        } else {
            (listOf(preset) + current.savedThemePresets).take(ThemeAppearanceConfig.MAX_SAVED_THEME_PRESETS)
        }
        current.copy(savedThemePresets = next)
    }
    return preset
}

fun LauncherStateHolder.renameThemePreset(
    presetId: String,
    newName: String
) {
    val cleanName = newName.trim()
        .take(ThemeAppearanceConfig.MAX_THEME_PRESET_NAME_LENGTH)
    if (cleanName.isEmpty()) return
    update { current ->
        current.copy(
            savedThemePresets = current.savedThemePresets.map { p ->
                if (p.id == presetId) p.copy(name = cleanName) else p
            }
        )
    }
}

fun LauncherStateHolder.deleteThemePreset(presetId: String) {
    update { current ->
        current.copy(
            savedThemePresets = current.savedThemePresets.filterNot { it.id == presetId }
        )
    }
}

fun LauncherStateHolder.importThemePreset(
    name: String,
    config: ThemePresetConfig,
    applyImmediately: Boolean,
    saveAsPreset: Boolean
): SavedThemePreset? {
    val cleanConfig = config.sanitized()
    val cleanName = name.trim()
        .take(ThemeAppearanceConfig.MAX_THEME_PRESET_NAME_LENGTH)
        .ifBlank { "Imported Theme" }
    val saved = if (saveAsPreset) {
        SavedThemePreset(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            createdAtMillis = System.currentTimeMillis(),
            config = cleanConfig
        )
    } else {
        null
    }
    update { current ->
        var next = current
        if (applyImmediately) {
            next = next.copy(settings = next.settings.withAppliedThemePreset(cleanConfig))
        }
        if (saved != null) {
            next = next.copy(
                savedThemePresets = (listOf(saved) + next.savedThemePresets)
                    .distinctBy { it.id }
                    .take(ThemeAppearanceConfig.MAX_SAVED_THEME_PRESETS)
            )
        }
        next
    }
    return saved
}

