package com.anu.launcher.model

enum class ThemeModeOption(
    val storageKey: String,
    val label: String
) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromStorageKey(key: String?): ThemeModeOption {
            if (key.equals("amoled", ignoreCase = true)) return DARK
            if (key.equals("transparent", ignoreCase = true) || key.equals("wallpaper", ignoreCase = true)) {
                return SYSTEM
            }
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: DARK
        }
    }
}

enum class ThemeAccentOption(
    val storageKey: String,
    val label: String,
    val darkPrimaryArgb: Int?,
    val lightPrimaryArgb: Int?
) {
    MATERIAL_YOU("material_you", "Material You", null, null),
    WALLPAPER("wallpaper", "Wallpaper", null, null),
    CUSTOM("custom", "Custom", null, null),
    COBALT("cobalt", "Cobalt", 0xFF6EA8FF.toInt(), 0xFF2563EB.toInt()),
    INDIGO("indigo", "Indigo", 0xFF818CF8.toInt(), 0xFF4338CA.toInt()),
    TEAL("teal", "Teal", 0xFF45D9C4.toInt(), 0xFF0D8B7B.toInt()),
    EMERALD("emerald", "Emerald", 0xFF34D399.toInt(), 0xFF047857.toInt()),
    SAGE("sage", "Sage", 0xFF7AD69E.toInt(), 0xFF2F7D57.toInt()),
    GOLD("gold", "Gold", 0xFFFBBF24.toInt(), 0xFFA16207.toInt()),
    AMBER("amber", "Amber", 0xFFF6BD52.toInt(), 0xFFC2780A.toInt()),
    TERRACOTTA("terracotta", "Terracotta", 0xFFE8916D.toInt(), 0xFFB85432.toInt()),
    CRIMSON("crimson", "Crimson", 0xFFF87171.toInt(), 0xFFB91C1C.toInt()),
    ROSE("rose", "Rose", 0xFFF47B9A.toInt(), 0xFFC93561.toInt()),
    PLUM("plum", "Plum", 0xFFD8B4FE.toInt(), 0xFF7E22CE.toInt()),
    VIOLET("violet", "Violet", 0xFFB095FF.toInt(), 0xFF6D4AFF.toInt()),
    MONO("mono", "Mono", 0xFFE6EAF2.toInt(), 0xFF1A202C.toInt());

    companion object {
        fun fromStorageKey(key: String?): ThemeAccentOption {
            if (key.equals("auto", ignoreCase = true)) return COBALT
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: COBALT
        }
    }
}

enum class ThemeSchemeStyleOption(
    val storageKey: String,
    val label: String,
    val description: String
) {
    TONAL_SPOT("tonal_spot", "Tonal Spot", "Balanced Material 3 default with calm surfaces and moderate accents"),
    EXPRESSIVE("expressive", "Expressive", "Material 3 Expressive style with bold, contrasting accent hues"),
    VIBRANT("vibrant", "Vibrant", "High-chroma accents with punchier secondary & tertiary shifts"),
    FIDELITY("fidelity", "Fidelity", "Keeps primary tones faithful to the exact seed color"),
    CONTENT("content", "Content", "Photo-adaptive fidelity tuned for rich wallpaper colors"),
    NEUTRAL("neutral", "Neutral", "Subtle, restrained accents paired with near-neutral surfaces"),
    RAINBOW("rainbow", "Rainbow", "Chromatic primary, secondary & tertiary over pure neutral grays"),
    FRUIT_SALAD("fruit_salad", "Fruit Salad", "Playful multi-hue accents that stand out on colorful wallpapers"),
    CMF("cmf", "CMF", "2026 Color-Material-Finish palette with optional wallpaper tertiary accent");

    companion object {
        fun fromStorageKey(key: String?): ThemeSchemeStyleOption {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: TONAL_SPOT
        }
    }
}

enum class ThemeContrastOption(
    val storageKey: String,
    val label: String
) {
    STANDARD("standard", "Standard"),
    MEDIUM("medium", "Medium"),
    HIGH("high", "High");

    companion object {
        fun fromStorageKey(key: String?): ThemeContrastOption {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: STANDARD
        }
    }
}

enum class ThemeSurfaceTintOption(
    val storageKey: String,
    val label: String
) {
    NEUTRAL("neutral", "Neutral"),
    SUBTLE("subtle", "Subtle"),
    TINTED("tinted", "Tinted"),
    RICH("rich", "Rich");

    companion object {
        fun fromStorageKey(key: String?): ThemeSurfaceTintOption {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: SUBTLE
        }
    }
}

enum class ThemeMotionStyleOption(
    val storageKey: String,
    val label: String
) {
    EXPRESSIVE("expressive", "Expressive"),
    STANDARD("standard", "Standard");

    companion object {
        fun fromStorageKey(key: String?): ThemeMotionStyleOption {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: EXPRESSIVE
        }
    }
}

enum class ThemeFontStyleOption(
    val storageKey: String,
    val label: String
) {
    SYSTEM("system", "System"),
    SANS("sans", "Sans"),
    SERIF("serif", "Serif"),
    MONO("mono", "Mono");

    companion object {
        fun fromStorageKey(key: String?): ThemeFontStyleOption {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: SYSTEM
        }
    }
}

object ThemeAppearanceConfig {
    const val DEFAULT_SURFACE_OPACITY_PERCENT = 85
    const val MIN_SURFACE_OPACITY_PERCENT = 0
    const val MAX_SURFACE_OPACITY_PERCENT = 100
    const val SURFACE_OPACITY_STEP_PERCENT = 5

    const val DEFAULT_GLASS_BLUR_RADIUS_DP = 20
    const val MIN_GLASS_BLUR_RADIUS_DP = 0
    const val MAX_GLASS_BLUR_RADIUS_DP = 32
    const val GLASS_BLUR_STEP_DP = 2

    const val DEFAULT_WIDGET_BLUR_RADIUS_DP = 18
    const val MIN_WIDGET_BLUR_RADIUS_DP = 4
    const val MAX_WIDGET_BLUR_RADIUS_DP = 32
    const val WIDGET_BLUR_STEP_DP = 2

    const val DEFAULT_GLASS_VIBRANCY_PERCENT = 125
    const val MIN_GLASS_VIBRANCY_PERCENT = 100
    const val MAX_GLASS_VIBRANCY_PERCENT = 160
    const val GLASS_VIBRANCY_STEP_PERCENT = 5

    const val DEFAULT_CUSTOM_ACCENT_COLOR_ARGB: Int = 0xFF6366F1.toInt()
    const val MAX_WALLPAPER_SWATCH_COUNT: Int = 6
}

enum class IconShapeOption(
    val storageKey: String,
    val label: String
) {
    SYSTEM("system", "System"),
    CIRCLE("circle", "Circle"),
    SQUIRCLE("squircle", "Squircle"),
    ROUNDED_SQUARE("rounded_square", "Rounded"),
    TEARDROP("teardrop", "Teardrop"),
    SQUARE("square", "Square"),
    COOKIE("cookie", "Cookie"),
    CLOVER("clover", "Clover"),
    SOFT_BURST("soft_burst", "Burst"),
    SUNNY("sunny", "Sunny"),
    ARCH("arch", "Arch"),
    PENTAGON("pentagon", "Pentagon");

    companion object {
        fun fromStorageKey(key: String?): IconShapeOption {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: SYSTEM
        }
    }
}

object IconAppearanceConfig {
    const val DEFAULT_SIZE_PERCENT = 100
    const val MIN_SIZE_PERCENT = 70
    const val MAX_SIZE_PERCENT = 180
    const val SIZE_STEP_PERCENT = 5

    const val DEFAULT_LABEL_SIZE_SP = 11
    const val MIN_LABEL_SIZE_SP = 8
    const val MAX_LABEL_SIZE_SP = 18
    const val LABEL_SIZE_STEP_SP = 1
}

enum class IconBadgeType(
    val storageKey: String,
    val label: String
) {
    PIN("pin", "Pin"),
    COUNT("count", "Count"),
    LINK("link", "Link"),
    SHORTCUT("shortcut", "Shortcut");

    companion object {
        val DEFAULT_ORDER: List<IconBadgeType> = listOf(PIN, LINK, SHORTCUT, COUNT)

        fun fromStorageKeyOrNull(key: String?): IconBadgeType? {
            if (key.isNullOrBlank()) return null
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) }
        }

        fun sanitizeOrder(raw: List<IconBadgeType>?): List<IconBadgeType> {
            val result = LinkedHashSet<IconBadgeType>()
            raw?.forEach { result.add(it) }
            DEFAULT_ORDER.forEach { result.add(it) }
            return result.toList()
        }
    }
}

enum class BadgeCornerPosition(
    val storageKey: String,
    val label: String,
    val shortLabel: String
) {
    TOP_LEFT("top_left", "Top left", "TL"),
    TOP_RIGHT("top_right", "Top right", "TR"),
    BOTTOM_LEFT("bottom_left", "Bottom left", "BL"),
    BOTTOM_RIGHT("bottom_right", "Bottom right", "BR");

    companion object {
        fun fromStorageKey(key: String?, fallback: BadgeCornerPosition): BadgeCornerPosition {
            if (key.isNullOrBlank()) return fallback
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: fallback
        }
    }
}

object IconBadgeConfig {
    const val DEFAULT_SIZE_PERCENT = 100
    const val MIN_SIZE_PERCENT = 60
    const val MAX_SIZE_PERCENT = 160
    const val SIZE_STEP_PERCENT = 5

    val DEFAULT_PIN_CORNER = BadgeCornerPosition.BOTTOM_LEFT
    val DEFAULT_COUNT_CORNER = BadgeCornerPosition.TOP_LEFT
    val DEFAULT_LINK_CORNER = BadgeCornerPosition.TOP_RIGHT
    val DEFAULT_SHORTCUT_CORNER = BadgeCornerPosition.BOTTOM_RIGHT

    fun sanitizeSizePercent(percent: Int): Int =
        percent.coerceIn(MIN_SIZE_PERCENT, MAX_SIZE_PERCENT)
}

object LayoutSpacingConfig {
    const val DEFAULT_HOME_HORIZONTAL_MARGIN_DP = 12
    const val MIN_HOME_HORIZONTAL_MARGIN_DP = 0
    const val MAX_HOME_HORIZONTAL_MARGIN_DP = 32

    const val DEFAULT_HOME_VERTICAL_MARGIN_DP = 10
    const val MIN_HOME_VERTICAL_MARGIN_DP = 0
    const val MAX_HOME_VERTICAL_MARGIN_DP = 32

    const val DEFAULT_ICON_TILE_PADDING_DP = 4
    const val MIN_ICON_TILE_PADDING_DP = 0
    const val MAX_ICON_TILE_PADDING_DP = 16

    const val DEFAULT_WIDGET_PADDING_DP = 4
    const val MIN_WIDGET_PADDING_DP = 0
    const val MAX_WIDGET_PADDING_DP = 16
}
