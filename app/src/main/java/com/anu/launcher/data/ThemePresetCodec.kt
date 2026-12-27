package com.anu.launcher.data

import com.anu.launcher.model.HomeTextColorMode
import com.anu.launcher.model.KeyColorToneRef
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.ThemePresetConfig
import com.anu.launcher.model.ThemePresetExchangeEnvelope
import com.anu.launcher.model.ThemeRoleSeedAdjustment
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

data class BuiltInThemePreset(
    val id: String,
    val name: String,
    val description: String,
    val previewSwatchesArgb: List<Int>,
    val config: ThemePresetConfig
)

object ThemePresetCodec {

    fun encodeToJson(
        name: String,
        config: ThemePresetConfig
    ): String {
        val cleanName = name.trim()
            .take(ThemeAppearanceConfig.MAX_THEME_PRESET_NAME_LENGTH)
            .ifBlank { "Anu Theme" }
        val envelope = ThemePresetExchangeEnvelope(
            name = cleanName,
            exportedAtMillis = System.currentTimeMillis(),
            theme = config.sanitized()
        )
        return LauncherPrettyJson.encodeToString(envelope)
    }

    fun decodeFromJson(rawJson: String): Result<Pair<String, ThemePresetConfig>> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("JSON is empty"))
        }
        val envelopeResult = runCatching {
            val env = LauncherJson.decodeFromString<ThemePresetExchangeEnvelope>(trimmed)
            if (env.format.isNotBlank() && env.format != ThemeAppearanceConfig.THEME_PRESET_JSON_FORMAT) {
                error("Unsupported theme format: ${env.format}")
            }
            val cleanName = env.name.trim()
                .take(ThemeAppearanceConfig.MAX_THEME_PRESET_NAME_LENGTH)
                .ifBlank { "Imported Theme" }
            cleanName to env.theme.sanitized()
        }
        if (envelopeResult.isSuccess) return envelopeResult

        val bareConfigResult = runCatching {
            val cfg = LauncherJson.decodeFromString<ThemePresetConfig>(trimmed).sanitized()
            "Imported Theme" to cfg
        }
        if (bareConfigResult.isSuccess) return bareConfigResult

        return Result.failure(
            envelopeResult.exceptionOrNull()
                ?: IllegalArgumentException("Could not parse theme JSON")
        )
    }

    val builtInPresets: List<BuiltInThemePreset> = listOf(
        BuiltInThemePreset(
            id = "builtin_amoled_minimal",
            name = "AMOLED Minimal",
            description = "Pure-black OLED dark cards, crisp high-contrast cobalt accents & calm daylight light mode",
            previewSwatchesArgb = listOf(0xFF000000.toInt(), 0xFF6EA8FF.toInt(), 0xFF94A3B8.toInt(), 0xFFE2E8F0.toInt()),
            config = ThemePresetConfig(
                themeMode = ThemeModeOption.SYSTEM,
                transparentSurfaces = false,
                useAmoledInDarkMode = true,
                themeAccent = ThemeAccentOption.COBALT,
                themeSchemeStyle = ThemeSchemeStyleOption.NEUTRAL,
                themeContrast = ThemeContrastOption.MEDIUM,
                themeSurfaceTint = ThemeSurfaceTintOption.NEUTRAL,
                themeFontStyle = ThemeFontStyleOption.SANS,
                surfaceOpacityPercent = 90,
                cardCornerRadiusDp = 16,
                showWidgetBorders = true,
                lightThemeAdjustments = ThemeModeAdjustments(
                    surfaceOpacityPercent = 95,
                    homeTextColorMode = HomeTextColorMode.AUTO
                ),
                darkThemeAdjustments = ThemeModeAdjustments(
                    surfaceOpacityPercent = 88,
                    homeTextColorMode = HomeTextColorMode.LIGHT,
                    homeTextShadowStrengthPercent = 60
                )
            )
        ),
        BuiltInThemePreset(
            id = "builtin_daylight_glass",
            name = "Daylight Glass",
            description = "Airy frosted glass with higher Light opacity for bright wallpapers and sleek translucent Dark glass",
            previewSwatchesArgb = listOf(0xFF45D9C4.toInt(), 0xFF818CF8.toInt(), 0xFFF8FAFC.toInt(), 0xFF0F172A.toInt()),
            config = ThemePresetConfig(
                themeMode = ThemeModeOption.SYSTEM,
                transparentSurfaces = true,
                useAmoledInDarkMode = false,
                themeAccent = ThemeAccentOption.TEAL,
                themeSchemeStyle = ThemeSchemeStyleOption.EXPRESSIVE,
                themeContrast = ThemeContrastOption.STANDARD,
                themeSurfaceTint = ThemeSurfaceTintOption.TINTED,
                themeFontStyle = ThemeFontStyleOption.SYSTEM,
                surfaceOpacityPercent = 60,
                cardCornerRadiusDp = 22,
                showWidgetBorders = true,
                lightThemeAdjustments = ThemeModeAdjustments(
                    surfaceOpacityPercent = 75,
                    homeTextColorMode = HomeTextColorMode.AUTO
                ),
                darkThemeAdjustments = ThemeModeAdjustments(
                    surfaceOpacityPercent = 50,
                    homeTextColorMode = HomeTextColorMode.LIGHT
                ),
                sharedSurfaceMetrics = LauncherSurfaceColorOverrides(
                    dock = SurfaceColorOverride(cornerRadiusDp = 28)
                )
            )
        ),
        BuiltInThemePreset(
            id = "builtin_warm_editorial",
            name = "Warm Editorial",
            description = "Serif typography with custom multi-hue terracotta primary, sage secondary & warm gold tertiary",
            previewSwatchesArgb = listOf(0xFFE8916D.toInt(), 0xFF6B9E78.toInt(), 0xFFE5B54D.toInt(), 0xFF261E1B.toInt()),
            config = ThemePresetConfig(
                themeMode = ThemeModeOption.SYSTEM,
                transparentSurfaces = false,
                useAmoledInDarkMode = false,
                themeAccent = ThemeAccentOption.TERRACOTTA,
                themeSchemeStyle = ThemeSchemeStyleOption.FIDELITY,
                themeContrast = ThemeContrastOption.STANDARD,
                themeSurfaceTint = ThemeSurfaceTintOption.TINTED,
                themeFontStyle = ThemeFontStyleOption.SERIF,
                surfaceOpacityPercent = 90,
                cardCornerRadiusDp = 14,
                showWidgetBorders = true,
                lightThemeAdjustments = ThemeModeAdjustments(
                    colorOverrides = ThemeColorOverrides(
                        seedAdjustments = mapOf(
                            ThemeColorRole.SECONDARY to ThemeRoleSeedAdjustment(hueDegrees = 145, chromaPercent = 90),
                            ThemeColorRole.TERTIARY to ThemeRoleSeedAdjustment(hueDegrees = 80, chromaPercent = 120)
                        )
                    ),
                    surfaceOpacityPercent = 95
                ),
                darkThemeAdjustments = ThemeModeAdjustments(
                    colorOverrides = ThemeColorOverrides(
                        seedAdjustments = mapOf(
                            ThemeColorRole.SECONDARY to ThemeRoleSeedAdjustment(hueDegrees = 145, chromaPercent = 90),
                            ThemeColorRole.TERTIARY to ThemeRoleSeedAdjustment(hueDegrees = 80, chromaPercent = 120)
                        )
                    ),
                    surfaceOpacityPercent = 85
                )
            )
        ),
        BuiltInThemePreset(
            id = "builtin_sharp_cyber",
            name = "Sharp Cyber",
            description = "4dp architectural corners, monospace type, vivid cyan/magenta/amber seeds & crisp accent borders",
            previewSwatchesArgb = listOf(0xFF00D4FF.toInt(), 0xFFE855D8.toInt(), 0xFFFFB020.toInt(), 0xFF0B0E14.toInt()),
            config = ThemePresetConfig(
                themeMode = ThemeModeOption.DARK,
                transparentSurfaces = false,
                useAmoledInDarkMode = true,
                themeAccent = ThemeAccentOption.COBALT,
                themeSchemeStyle = ThemeSchemeStyleOption.VIBRANT,
                themeContrast = ThemeContrastOption.HIGH,
                themeSurfaceTint = ThemeSurfaceTintOption.SUBTLE,
                themeFontStyle = ThemeFontStyleOption.MONO,
                surfaceOpacityPercent = 85,
                cardCornerRadiusDp = 4,
                showWidgetBorders = true,
                lightThemeAdjustments = ThemeModeAdjustments(
                    colorOverrides = ThemeColorOverrides(
                        seedAdjustments = mapOf(
                            ThemeColorRole.PRIMARY to ThemeRoleSeedAdjustment(hueDegrees = 215, chromaPercent = 140),
                            ThemeColorRole.SECONDARY to ThemeRoleSeedAdjustment(hueDegrees = 325, chromaPercent = 140),
                            ThemeColorRole.TERTIARY to ThemeRoleSeedAdjustment(hueDegrees = 65, chromaPercent = 130)
                        )
                    ),
                    surfaceOpacityPercent = 95
                ),
                darkThemeAdjustments = ThemeModeAdjustments(
                    colorOverrides = ThemeColorOverrides(
                        seedAdjustments = mapOf(
                            ThemeColorRole.PRIMARY to ThemeRoleSeedAdjustment(hueDegrees = 215, chromaPercent = 150),
                            ThemeColorRole.SECONDARY to ThemeRoleSeedAdjustment(hueDegrees = 325, chromaPercent = 140),
                            ThemeColorRole.TERTIARY to ThemeRoleSeedAdjustment(hueDegrees = 65, chromaPercent = 140)
                        )
                    ),
                    surfaceColorOverrides = LauncherSurfaceColorOverrides(
                        notifications = SurfaceColorOverride(
                            border = KeyColorToneRef(ThemeColorRole.PRIMARY, 70),
                            borderOpacityPercent = 55
                        ),
                        dock = SurfaceColorOverride(
                            border = KeyColorToneRef(ThemeColorRole.SECONDARY, 70),
                            borderOpacityPercent = 55
                        )
                    ),
                    surfaceOpacityPercent = 82,
                    homeTextColorMode = HomeTextColorMode.LIGHT
                )
            )
        )
    )
}
