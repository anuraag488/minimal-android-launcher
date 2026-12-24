package com.anu.launcher.data

import com.anu.launcher.model.KeyColorToneRef
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeToneSlot
import org.json.JSONObject

internal object ThemePresetCodec {

    fun colorOverridesToJson(overrides: ThemeColorOverrides): JSONObject = JSONObject().apply {
        overrides.slotTones.forEach { (slot, tone) ->
            put(slot.storageKey, tone.coerceIn(ThemeAppearanceConfig.MIN_KEY_TONE, ThemeAppearanceConfig.MAX_KEY_TONE))
        }
    }

    fun parseColorOverridesJson(obj: JSONObject?): ThemeColorOverrides {
        if (obj == null) return ThemeColorOverrides()
        val map = LinkedHashMap<ThemeToneSlot, Int>()
        fun readIntClamped(key: String): Int? =
            if (obj.has(key) && !obj.isNull(key)) {
                obj.optInt(key).coerceIn(ThemeAppearanceConfig.MIN_KEY_TONE, ThemeAppearanceConfig.MAX_KEY_TONE)
            } else null

        // Current slot-tone format
        ThemeToneSlot.entries.forEach { slot ->
            readIntClamped(slot.storageKey)?.let { map[slot] = it }
        }
        // Backward-compat mapping from v11 tone keys
        map.putIfAbsentCompat(ThemeToneSlot.PRIMARY, readIntClamped("primaryTone"))
        map.putIfAbsentCompat(ThemeToneSlot.SECONDARY, readIntClamped("secondaryTone"))
        map.putIfAbsentCompat(ThemeToneSlot.TERTIARY, readIntClamped("tertiaryTone"))
        map.putIfAbsentCompat(ThemeToneSlot.NEUTRAL_SURFACE, readIntClamped("neutralTone"))
        map.putIfAbsentCompat(ThemeToneSlot.NEUTRAL_VARIANT_OUTLINE, readIntClamped("neutralVariantTone"))
        map.putIfAbsentCompat(ThemeToneSlot.ERROR, readIntClamped("errorTone"))

        return ThemeColorOverrides(slotTones = map)
    }

    private fun MutableMap<ThemeToneSlot, Int>.putIfAbsentCompat(slot: ThemeToneSlot, tone: Int?) {
        if (tone != null && slot !in this) {
            this[slot] = tone
        }
    }

    private fun refToJson(ref: KeyColorToneRef): JSONObject = JSONObject().apply {
        put("key", ref.keyRole.storageKey)
        put("tone", ref.tone.coerceIn(ThemeAppearanceConfig.MIN_KEY_TONE, ThemeAppearanceConfig.MAX_KEY_TONE))
    }

    private fun parseRefJson(obj: JSONObject?): KeyColorToneRef? {
        if (obj == null) return null
        val role = ThemeColorRole.fromStorageKeyOrNull(obj.optString("key", null)) ?: return null
        if (!obj.has("tone") || obj.isNull("tone")) return null
        val tone = obj.optInt("tone").coerceIn(ThemeAppearanceConfig.MIN_KEY_TONE, ThemeAppearanceConfig.MAX_KEY_TONE)
        return KeyColorToneRef(keyRole = role, tone = tone)
    }

    fun surfaceOverridesToJson(overrides: LauncherSurfaceColorOverrides): JSONObject = JSONObject().apply {
        LauncherSurfaceTarget.entries.forEach { target ->
            val ov = overrides.forTarget(target)
            if (!ov.isEmpty) {
                put(
                    target.storageKey,
                    JSONObject().apply {
                        ov.background?.let { put("background", refToJson(it)) }
                        ov.text?.let { put("text", refToJson(it)) }
                    }
                )
            }
        }
    }

    fun parseSurfaceOverridesJson(obj: JSONObject?): LauncherSurfaceColorOverrides {
        if (obj == null) return LauncherSurfaceColorOverrides()
        fun parseOne(key: String): SurfaceColorOverride {
            val child = obj.optJSONObject(key) ?: return SurfaceColorOverride()
            return SurfaceColorOverride(
                background = parseRefJson(child.optJSONObject("background")),
                text = parseRefJson(child.optJSONObject("text"))
            )
        }
        return LauncherSurfaceColorOverrides(
            appDrawer = parseOne(LauncherSurfaceTarget.APP_DRAWER.storageKey),
            dock = parseOne(LauncherSurfaceTarget.DOCK.storageKey),
            folder = parseOne(LauncherSurfaceTarget.FOLDER.storageKey),
            weatherCalendar = parseOne(LauncherSurfaceTarget.WEATHER_CALENDAR.storageKey),
            notifications = parseOne(LauncherSurfaceTarget.NOTIFICATIONS.storageKey),
            itemsWidget = parseOne(LauncherSurfaceTarget.ITEMS_WIDGET.storageKey),
            menusAndSheets = parseOne(LauncherSurfaceTarget.MENUS_AND_SHEETS.storageKey),
            azPad = parseOne(LauncherSurfaceTarget.AZ_PAD.storageKey),
            pagesOverview = parseOne(LauncherSurfaceTarget.PAGES_OVERVIEW.storageKey)
        )
    }
}
