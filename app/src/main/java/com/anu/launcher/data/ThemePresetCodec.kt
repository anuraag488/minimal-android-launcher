package com.anu.launcher.data

import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorOverrides
import org.json.JSONObject

internal object ThemePresetCodec {

    fun colorOverridesToJson(overrides: ThemeColorOverrides): JSONObject = JSONObject().apply {
        overrides.primaryArgb?.let { put("primary", it or (0xFF shl 24)) }
        overrides.secondaryArgb?.let { put("secondary", it or (0xFF shl 24)) }
        overrides.tertiaryArgb?.let { put("tertiary", it or (0xFF shl 24)) }
        overrides.neutralArgb?.let { put("neutral", it or (0xFF shl 24)) }
        overrides.neutralVariantArgb?.let { put("neutralVariant", it or (0xFF shl 24)) }
        overrides.errorArgb?.let { put("error", it or (0xFF shl 24)) }
        overrides.primaryTone?.let { put("primaryTone", it) }
        overrides.secondaryTone?.let { put("secondaryTone", it) }
        overrides.tertiaryTone?.let { put("tertiaryTone", it) }
        overrides.neutralTone?.let { put("neutralTone", it) }
        overrides.neutralVariantTone?.let { put("neutralVariantTone", it) }
        overrides.errorTone?.let { put("errorTone", it) }
        overrides.textPrimaryArgb?.let { put("textPrimary", it or (0xFF shl 24)) }
    }

    fun parseColorOverridesJson(obj: JSONObject?): ThemeColorOverrides {
        if (obj == null) return ThemeColorOverrides()
        fun optColor(key: String): Int? =
            if (obj.has(key) && !obj.isNull(key)) obj.optInt(key) or (0xFF shl 24) else null
        fun optTone(key: String): Int? =
            if (obj.has(key) && !obj.isNull(key)) {
                obj.optInt(key).coerceIn(ThemeAppearanceConfig.MIN_KEY_TONE, ThemeAppearanceConfig.MAX_KEY_TONE)
            } else null
        return ThemeColorOverrides(
            primaryArgb = optColor("primary"),
            secondaryArgb = optColor("secondary"),
            tertiaryArgb = optColor("tertiary"),
            neutralArgb = optColor("neutral") ?: optColor("cardSurface"),
            neutralVariantArgb = optColor("neutralVariant") ?: optColor("border"),
            errorArgb = optColor("error"),
            primaryTone = optTone("primaryTone"),
            secondaryTone = optTone("secondaryTone"),
            tertiaryTone = optTone("tertiaryTone"),
            neutralTone = optTone("neutralTone"),
            neutralVariantTone = optTone("neutralVariantTone"),
            errorTone = optTone("errorTone"),
            textPrimaryArgb = optColor("textPrimary")
        )
    }

    fun surfaceOverridesToJson(overrides: LauncherSurfaceColorOverrides): JSONObject = JSONObject().apply {
        LauncherSurfaceTarget.entries.forEach { target ->
            val ov = overrides.forTarget(target)
            if (!ov.isEmpty) {
                put(
                    target.storageKey,
                    JSONObject().apply {
                        ov.backgroundArgb?.let { put("background", it or (0xFF shl 24)) }
                        ov.textArgb?.let { put("text", it or (0xFF shl 24)) }
                    }
                )
            }
        }
    }

    fun parseSurfaceOverridesJson(obj: JSONObject?): LauncherSurfaceColorOverrides {
        if (obj == null) return LauncherSurfaceColorOverrides()
        fun parseOne(key: String): SurfaceColorOverride {
            val child = obj.optJSONObject(key) ?: return SurfaceColorOverride()
            val bg = if (child.has("background") && !child.isNull("background")) {
                child.optInt("background") or (0xFF shl 24)
            } else null
            val txt = if (child.has("text") && !child.isNull("text")) {
                child.optInt("text") or (0xFF shl 24)
            } else null
            return SurfaceColorOverride(backgroundArgb = bg, textArgb = txt)
        }
        return LauncherSurfaceColorOverrides(
            appDrawer = parseOne(LauncherSurfaceTarget.APP_DRAWER.storageKey),
            dock = parseOne(LauncherSurfaceTarget.DOCK.storageKey),
            folder = parseOne(LauncherSurfaceTarget.FOLDER.storageKey),
            weatherCalendar = parseOne(LauncherSurfaceTarget.WEATHER_CALENDAR.storageKey),
            notifications = parseOne(LauncherSurfaceTarget.NOTIFICATIONS.storageKey)
        )
    }
}
