package com.anu.launcher.data

import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SavedThemePreset
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.ThemeMotionStyleOption
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal object ThemePresetCodec {

    private const val THEME_EXPORT_FORMAT = "minimal-launcher-theme"

    fun colorOverridesToJson(overrides: ThemeColorOverrides): JSONObject = JSONObject().apply {
        overrides.primaryArgb?.let { put("primary", it or (0xFF shl 24)) }
        overrides.secondaryArgb?.let { put("secondary", it or (0xFF shl 24)) }
        overrides.tertiaryArgb?.let { put("tertiary", it or (0xFF shl 24)) }
        overrides.cardSurfaceArgb?.let { put("cardSurface", it or (0xFF shl 24)) }
        overrides.elevatedSurfaceArgb?.let { put("elevatedSurface", it or (0xFF shl 24)) }
        overrides.dialogSurfaceArgb?.let { put("dialogSurface", it or (0xFF shl 24)) }
        overrides.borderArgb?.let { put("border", it or (0xFF shl 24)) }
        overrides.textPrimaryArgb?.let { put("textPrimary", it or (0xFF shl 24)) }
    }

    fun parseColorOverridesJson(obj: JSONObject?): ThemeColorOverrides {
        if (obj == null) return ThemeColorOverrides()
        fun optColor(key: String): Int? =
            if (obj.has(key) && !obj.isNull(key)) obj.optInt(key) or (0xFF shl 24) else null
        return ThemeColorOverrides(
            primaryArgb = optColor("primary"),
            secondaryArgb = optColor("secondary"),
            tertiaryArgb = optColor("tertiary"),
            cardSurfaceArgb = optColor("cardSurface"),
            elevatedSurfaceArgb = optColor("elevatedSurface"),
            dialogSurfaceArgb = optColor("dialogSurface"),
            borderArgb = optColor("border"),
            textPrimaryArgb = optColor("textPrimary")
        )
    }

    fun presetToJson(preset: SavedThemePreset): JSONObject = JSONObject().apply {
        put("id", preset.id)
        put("name", preset.name)
        put("themeMode", preset.themeMode.storageKey)
        put("transparentSurfaces", preset.transparentSurfaces)
        put("useAmoledInDarkMode", preset.useAmoledInDarkMode)
        put("themeAccent", preset.themeAccent.storageKey)
        put("themeSchemeStyle", preset.themeSchemeStyle.storageKey)
        put("customAccentColorArgb", preset.customAccentColorArgb or (0xFF shl 24))
        put("wallpaperSwatchIndex", preset.wallpaperSwatchIndex)
        put("themeContrast", preset.themeContrast.storageKey)
        put("themeSurfaceTint", preset.themeSurfaceTint.storageKey)
        put("themeMotionStyle", preset.themeMotionStyle.storageKey)
        put("transitionDurationMs", preset.transitionDurationMs)
        put("themeFontStyle", preset.themeFontStyle.storageKey)
        put("surfaceOpacityPercent", preset.surfaceOpacityPercent)
        put("glassBlurRadiusDp", preset.glassBlurRadiusDp)
        put("blurBehindFolder", preset.blurBehindFolder)
        put("blurBehindAppDrawer", preset.blurBehindAppDrawer)
        put("widgetBlurEnabled", preset.widgetBlurEnabled)
        put("widgetBlurRadiusDp", preset.widgetBlurRadiusDp)
        put("widgetBlurVibrancyPercent", preset.widgetBlurVibrancyPercent)
        put("widgetBlurGrainEnabled", preset.widgetBlurGrainEnabled)
        put("cardCornerRadiusDp", preset.cardCornerRadiusDp)
        put("showWidgetBorders", preset.showWidgetBorders)
        put("transparentStatusBar", preset.transparentStatusBar)
        put("transparentNavigationBar", preset.transparentNavigationBar)
        if (!preset.colorOverrides.isEmpty) {
            put("colorOverrides", colorOverridesToJson(preset.colorOverrides))
        }
    }

    fun parsePresetJson(obj: JSONObject?, assignFreshIdIfMissing: Boolean = false): SavedThemePreset? {
        if (obj == null) return null
        val name = obj.optString("name", "").trim().ifEmpty { "Imported Theme" }
        val rawId = obj.optString("id", "").trim()
        val id = when {
            rawId.isNotEmpty() && !rawId.startsWith("builtin_") -> rawId
            assignFreshIdIfMissing -> "theme_${UUID.randomUUID().toString().take(8)}"
            else -> return null
        }
        return SavedThemePreset(
            id = id,
            name = name.take(40),
            themeMode = ThemeModeOption.fromStorageKey(obj.optString("themeMode", null)),
            transparentSurfaces = obj.optBoolean("transparentSurfaces", false),
            useAmoledInDarkMode = obj.optBoolean("useAmoledInDarkMode", false),
            themeAccent = ThemeAccentOption.fromStorageKey(obj.optString("themeAccent", null)),
            themeSchemeStyle = ThemeSchemeStyleOption.fromStorageKey(obj.optString("themeSchemeStyle", null)),
            customAccentColorArgb = obj.optInt("customAccentColorArgb", ThemeAppearanceConfig.DEFAULT_CUSTOM_ACCENT_COLOR_ARGB) or (0xFF shl 24),
            wallpaperSwatchIndex = obj.optInt("wallpaperSwatchIndex", 0).coerceIn(0, ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT - 1),
            themeContrast = ThemeContrastOption.fromStorageKey(obj.optString("themeContrast", null)),
            themeSurfaceTint = ThemeSurfaceTintOption.fromStorageKey(obj.optString("themeSurfaceTint", null)),
            themeMotionStyle = ThemeMotionStyleOption.fromStorageKey(obj.optString("themeMotionStyle", null)),
            transitionDurationMs = obj.optInt("transitionDurationMs", ThemeAppearanceConfig.DEFAULT_TRANSITION_DURATION_MS).coerceIn(
                ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS,
                ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS
            ),
            themeFontStyle = ThemeFontStyleOption.fromStorageKey(obj.optString("themeFontStyle", null)),
            surfaceOpacityPercent = obj.optInt("surfaceOpacityPercent", ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT).coerceIn(
                ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
            ),
            glassBlurRadiusDp = obj.optInt("glassBlurRadiusDp", ThemeAppearanceConfig.DEFAULT_GLASS_BLUR_RADIUS_DP).coerceIn(
                ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
                ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP
            ),
            blurBehindFolder = obj.optBoolean("blurBehindFolder", true),
            blurBehindAppDrawer = obj.optBoolean("blurBehindAppDrawer", true),
            widgetBlurEnabled = obj.optBoolean("widgetBlurEnabled", false),
            widgetBlurRadiusDp = obj.optInt("widgetBlurRadiusDp", ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP).coerceIn(
                ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
                ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP
            ),
            widgetBlurVibrancyPercent = obj.optInt("widgetBlurVibrancyPercent", ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT).coerceIn(
                ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
                ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT
            ),
            widgetBlurGrainEnabled = obj.optBoolean("widgetBlurGrainEnabled", true),
            cardCornerRadiusDp = obj.optInt("cardCornerRadiusDp", NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP).coerceIn(
                NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
                NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
            ),
            showWidgetBorders = obj.optBoolean("showWidgetBorders", true),
            transparentStatusBar = obj.optBoolean("transparentStatusBar", true),
            transparentNavigationBar = obj.optBoolean("transparentNavigationBar", true),
            colorOverrides = parseColorOverridesJson(obj.optJSONObject("colorOverrides")),
            isBuiltIn = false
        )
    }

    fun presetsToJsonArray(presets: List<SavedThemePreset>): JSONArray = JSONArray().apply {
        presets.filterNot { it.isBuiltIn }.take(ThemeAppearanceConfig.MAX_SAVED_THEME_PRESETS).forEach {
            put(presetToJson(it))
        }
    }

    fun parsePresetsJsonArray(arr: JSONArray?): List<SavedThemePreset> {
        if (arr == null) return emptyList()
        val seenIds = HashSet<String>()
        val result = ArrayList<SavedThemePreset>(arr.length())
        for (i in 0 until arr.length()) {
            val preset = parsePresetJson(arr.optJSONObject(i)) ?: continue
            if (seenIds.add(preset.id)) {
                result.add(preset)
                if (result.size >= ThemeAppearanceConfig.MAX_SAVED_THEME_PRESETS) break
            }
        }
        return result
    }

    fun exportSinglePresetJson(preset: SavedThemePreset): String =
        presetToJson(preset).apply {
            put("format", THEME_EXPORT_FORMAT)
            put("version", 1)
        }.toString(2)

    fun parseSinglePresetJson(rawJson: String): Result<SavedThemePreset> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.startsWith("{") && trimmed.endsWith("}")) { "Paste a valid JSON theme object" }
        val obj = JSONObject(trimmed)
        val hasRecognizableField = obj.has("themeMode") || obj.has("themeAccent") || obj.has("colorOverrides") || obj.has("surfaceOpacityPercent")
        require(hasRecognizableField) { "JSON does not look like a Minimal Launcher theme preset" }
        val parsed = parsePresetJson(obj, assignFreshIdIfMissing = true)
            ?: error("Could not parse theme preset")
        parsed.copy(id = "theme_${UUID.randomUUID().toString().take(8)}", isBuiltIn = false)
    }
}
