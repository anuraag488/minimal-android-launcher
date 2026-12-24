package com.anu.launcher.model

import androidx.compose.runtime.Immutable

enum class ThemeModeOption(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromStorageKey(key: String?): ThemeModeOption = enumFromStorageKey(key, DARK)
    }
}

enum class ThemeAccentOption(
    override val storageKey: String,
    val label: String,
    val darkPrimaryArgb: Int?,
    val lightPrimaryArgb: Int?
) : StorageKeyEnum {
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
        fun fromStorageKey(key: String?): ThemeAccentOption = enumFromStorageKey(key, COBALT)
    }
}

enum class ThemeSchemeStyleOption(
    override val storageKey: String,
    val label: String,
    val description: String
) : StorageKeyEnum {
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
        fun fromStorageKey(key: String?): ThemeSchemeStyleOption = enumFromStorageKey(key, TONAL_SPOT)
    }
}

enum class ThemeContrastOption(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    STANDARD("standard", "Standard"),
    MEDIUM("medium", "Medium"),
    HIGH("high", "High");

    companion object {
        fun fromStorageKey(key: String?): ThemeContrastOption = enumFromStorageKey(key, STANDARD)
    }
}

enum class ThemeSurfaceTintOption(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    NEUTRAL("neutral", "Neutral"),
    SUBTLE("subtle", "Subtle"),
    TINTED("tinted", "Tinted"),
    RICH("rich", "Rich");

    companion object {
        fun fromStorageKey(key: String?): ThemeSurfaceTintOption = enumFromStorageKey(key, SUBTLE)
    }
}

enum class ThemeMotionStyleOption(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    EXPRESSIVE("expressive", "Expressive"),
    STANDARD("standard", "Standard");

    companion object {
        fun fromStorageKey(key: String?): ThemeMotionStyleOption = enumFromStorageKey(key, EXPRESSIVE)
    }
}

enum class ThemeFontStyleOption(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    SYSTEM("system", "System"),
    SANS("sans", "Sans"),
    SERIF("serif", "Serif"),
    MONO("mono", "Mono");

    companion object {
        fun fromStorageKey(key: String?): ThemeFontStyleOption = enumFromStorageKey(key, SYSTEM)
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

    const val DEFAULT_TRANSITION_DURATION_MS = 220
    const val MIN_TRANSITION_DURATION_MS = 0
    const val MAX_TRANSITION_DURATION_MS = 600
    const val TRANSITION_DURATION_STEP_MS = 20

    const val DEFAULT_CUSTOM_ACCENT_COLOR_ARGB: Int = 0xFF6366F1.toInt()
    const val MAX_WALLPAPER_SWATCH_COUNT: Int = 6
    const val MAX_SAVED_THEME_PRESETS: Int = 30
}

enum class ThemeColorRole(
    override val storageKey: String,
    val label: String,
    val subtitle: String,
    val isNeutralKey: Boolean = false
) : StorageKeyEnum {
    PRIMARY("primary", "Primary", "Main key color — auto-generates primary accents, buttons & containers"),
    SECONDARY("secondary", "Secondary", "Supporting key color — auto-generates secondary pills, badges & rings"),
    TERTIARY("tertiary", "Tertiary", "Complementary key color — auto-generates tertiary highlights & containers"),
    NEUTRAL("neutral", "Neutral", "Surface key tone — auto-sets Dock, card, Drawer, dialog backgrounds & text", isNeutralKey = true),
    NEUTRAL_VARIANT("neutralVariant", "Neutral Variant", "Outline key tone — auto-sets borders, dividers & secondary/muted text", isNeutralKey = true),
    ERROR("error", "Error", "Alert key color — auto-sets delete actions, danger pills & error containers");

    companion object {
        fun fromStorageKeyOrNull(key: String?): ThemeColorRole? =
            if (key.isNullOrBlank()) null else entries.firstOrNull { it.storageKey == key }
    }
}

@Immutable
data class ThemeColorOverrides(
    val primaryArgb: Int? = null,
    val secondaryArgb: Int? = null,
    val tertiaryArgb: Int? = null,
    val neutralArgb: Int? = null,
    val neutralVariantArgb: Int? = null,
    val errorArgb: Int? = null
) {
    val overrideCount: Int
        get() = listOf(
            primaryArgb,
            secondaryArgb,
            tertiaryArgb,
            neutralArgb,
            neutralVariantArgb,
            errorArgb
        ).count { it != null }

    val isEmpty: Boolean get() = overrideCount == 0

    fun colorFor(role: ThemeColorRole): Int? = when (role) {
        ThemeColorRole.PRIMARY -> primaryArgb
        ThemeColorRole.SECONDARY -> secondaryArgb
        ThemeColorRole.TERTIARY -> tertiaryArgb
        ThemeColorRole.NEUTRAL -> neutralArgb
        ThemeColorRole.NEUTRAL_VARIANT -> neutralVariantArgb
        ThemeColorRole.ERROR -> errorArgb
    }

    fun withRole(role: ThemeColorRole, argb: Int?): ThemeColorOverrides {
        val opaque = argb?.let { it or (0xFF shl 24) }
        return when (role) {
            ThemeColorRole.PRIMARY -> copy(primaryArgb = opaque)
            ThemeColorRole.SECONDARY -> copy(secondaryArgb = opaque)
            ThemeColorRole.TERTIARY -> copy(tertiaryArgb = opaque)
            ThemeColorRole.NEUTRAL -> copy(neutralArgb = opaque)
            ThemeColorRole.NEUTRAL_VARIANT -> copy(neutralVariantArgb = opaque)
            ThemeColorRole.ERROR -> copy(errorArgb = opaque)
        }
    }
}

@Immutable
data class SavedThemePreset(
    val id: String,
    val name: String,
    val themeMode: ThemeModeOption = ThemeModeOption.DARK,
    val transparentSurfaces: Boolean = false,
    val useAmoledInDarkMode: Boolean = false,
    val themeAccent: ThemeAccentOption = ThemeAccentOption.COBALT,
    val themeSchemeStyle: ThemeSchemeStyleOption = ThemeSchemeStyleOption.TONAL_SPOT,
    val customAccentColorArgb: Int = ThemeAppearanceConfig.DEFAULT_CUSTOM_ACCENT_COLOR_ARGB,
    val wallpaperSwatchIndex: Int = 0,
    val themeContrast: ThemeContrastOption = ThemeContrastOption.STANDARD,
    val themeSurfaceTint: ThemeSurfaceTintOption = ThemeSurfaceTintOption.SUBTLE,
    val themeMotionStyle: ThemeMotionStyleOption = ThemeMotionStyleOption.EXPRESSIVE,
    val transitionDurationMs: Int = ThemeAppearanceConfig.DEFAULT_TRANSITION_DURATION_MS,
    val themeFontStyle: ThemeFontStyleOption = ThemeFontStyleOption.SYSTEM,
    val surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    val glassBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_GLASS_BLUR_RADIUS_DP,
    val blurBehindFolder: Boolean = true,
    val blurBehindAppDrawer: Boolean = true,
    val widgetBlurEnabled: Boolean = false,
    val widgetBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP,
    val widgetBlurVibrancyPercent: Int = ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT,
    val widgetBlurGrainEnabled: Boolean = true,
    val cardCornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    val showWidgetBorders: Boolean = true,
    val transparentStatusBar: Boolean = true,
    val transparentNavigationBar: Boolean = true,
    val colorOverrides: ThemeColorOverrides = ThemeColorOverrides(),
    val isBuiltIn: Boolean = false
) {
    fun applyTo(settings: LauncherSettings): LauncherSettings = settings.copy(
        themeMode = themeMode,
        transparentSurfaces = transparentSurfaces,
        useAmoledInDarkMode = useAmoledInDarkMode,
        themeAccent = themeAccent,
        themeSchemeStyle = themeSchemeStyle,
        customAccentColorArgb = customAccentColorArgb or (0xFF shl 24),
        wallpaperSwatchIndex = wallpaperSwatchIndex.coerceIn(0, ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT - 1),
        themeContrast = themeContrast,
        themeSurfaceTint = themeSurfaceTint,
        themeMotionStyle = themeMotionStyle,
        transitionDurationMs = transitionDurationMs.coerceIn(
            ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS,
            ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS
        ),
        themeFontStyle = themeFontStyle,
        surfaceOpacityPercent = surfaceOpacityPercent.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        ),
        glassBlurRadiusDp = glassBlurRadiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP
        ),
        blurBehindFolder = blurBehindFolder,
        blurBehindAppDrawer = blurBehindAppDrawer,
        widgetBlurEnabled = widgetBlurEnabled,
        widgetBlurRadiusDp = widgetBlurRadiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP
        ),
        widgetBlurVibrancyPercent = widgetBlurVibrancyPercent.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
            ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT
        ),
        widgetBlurGrainEnabled = widgetBlurGrainEnabled,
        cardCornerRadiusDp = cardCornerRadiusDp.coerceIn(
            NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
        ),
        showWidgetBorders = showWidgetBorders,
        transparentStatusBar = transparentStatusBar,
        transparentNavigationBar = transparentNavigationBar,
        themeColorOverrides = colorOverrides
    )

    companion object {
        fun fromSettings(
            id: String,
            name: String,
            settings: LauncherSettings
        ): SavedThemePreset = SavedThemePreset(
            id = id,
            name = name.trim().ifEmpty { "Custom Theme" },
            themeMode = settings.themeMode,
            transparentSurfaces = settings.transparentSurfaces,
            useAmoledInDarkMode = settings.useAmoledInDarkMode,
            themeAccent = settings.themeAccent,
            themeSchemeStyle = settings.themeSchemeStyle,
            customAccentColorArgb = settings.customAccentColorArgb or (0xFF shl 24),
            wallpaperSwatchIndex = settings.wallpaperSwatchIndex,
            themeContrast = settings.themeContrast,
            themeSurfaceTint = settings.themeSurfaceTint,
            themeMotionStyle = settings.themeMotionStyle,
            transitionDurationMs = settings.transitionDurationMs,
            themeFontStyle = settings.themeFontStyle,
            surfaceOpacityPercent = settings.surfaceOpacityPercent,
            glassBlurRadiusDp = settings.glassBlurRadiusDp,
            blurBehindFolder = settings.blurBehindFolder,
            blurBehindAppDrawer = settings.blurBehindAppDrawer,
            widgetBlurEnabled = settings.widgetBlurEnabled,
            widgetBlurRadiusDp = settings.widgetBlurRadiusDp,
            widgetBlurVibrancyPercent = settings.widgetBlurVibrancyPercent,
            widgetBlurGrainEnabled = settings.widgetBlurGrainEnabled,
            cardCornerRadiusDp = settings.cardCornerRadiusDp,
            showWidgetBorders = settings.showWidgetBorders,
            transparentStatusBar = settings.transparentStatusBar,
            transparentNavigationBar = settings.transparentNavigationBar,
            colorOverrides = settings.themeColorOverrides,
            isBuiltIn = false
        )
    }
}

object BuiltInThemePresets {
    val ALL: List<SavedThemePreset> = listOf(
        SavedThemePreset(
            id = "builtin_midnight_cobalt",
            name = "Midnight Cobalt",
            themeMode = ThemeModeOption.DARK,
            transparentSurfaces = false,
            useAmoledInDarkMode = false,
            themeAccent = ThemeAccentOption.COBALT,
            themeSchemeStyle = ThemeSchemeStyleOption.TONAL_SPOT,
            themeSurfaceTint = ThemeSurfaceTintOption.SUBTLE,
            surfaceOpacityPercent = 85,
            cardCornerRadiusDp = 16,
            isBuiltIn = true
        ),
        SavedThemePreset(
            id = "builtin_amoled_obsidian",
            name = "AMOLED Obsidian",
            themeMode = ThemeModeOption.DARK,
            transparentSurfaces = false,
            useAmoledInDarkMode = true,
            themeAccent = ThemeAccentOption.INDIGO,
            themeSchemeStyle = ThemeSchemeStyleOption.VIBRANT,
            themeSurfaceTint = ThemeSurfaceTintOption.NEUTRAL,
            surfaceOpacityPercent = 100,
            cardCornerRadiusDp = 14,
            colorOverrides = ThemeColorOverrides(
                primaryArgb = 0xFF818CF8.toInt(),
                secondaryArgb = 0xFF38BDF8.toInt(),
                neutralArgb = 0xFF475569.toInt()
            ),
            isBuiltIn = true
        ),
        SavedThemePreset(
            id = "builtin_paper_light",
            name = "Paper Light",
            themeMode = ThemeModeOption.LIGHT,
            transparentSurfaces = false,
            useAmoledInDarkMode = false,
            themeAccent = ThemeAccentOption.SAGE,
            themeSchemeStyle = ThemeSchemeStyleOption.TONAL_SPOT,
            themeSurfaceTint = ThemeSurfaceTintOption.TINTED,
            surfaceOpacityPercent = 100,
            cardCornerRadiusDp = 16,
            isBuiltIn = true
        ),
        SavedThemePreset(
            id = "builtin_frosted_aurora",
            name = "Frosted Aurora",
            themeMode = ThemeModeOption.DARK,
            transparentSurfaces = true,
            useAmoledInDarkMode = false,
            themeAccent = ThemeAccentOption.VIOLET,
            themeSchemeStyle = ThemeSchemeStyleOption.EXPRESSIVE,
            themeSurfaceTint = ThemeSurfaceTintOption.TINTED,
            surfaceOpacityPercent = 55,
            widgetBlurEnabled = true,
            widgetBlurRadiusDp = 18,
            cardCornerRadiusDp = 20,
            isBuiltIn = true
        ),
        SavedThemePreset(
            id = "builtin_nordic_slate",
            name = "Nordic Slate",
            themeMode = ThemeModeOption.DARK,
            transparentSurfaces = false,
            useAmoledInDarkMode = false,
            themeAccent = ThemeAccentOption.TEAL,
            themeSchemeStyle = ThemeSchemeStyleOption.CONTENT,
            themeSurfaceTint = ThemeSurfaceTintOption.TINTED,
            surfaceOpacityPercent = 85,
            cardCornerRadiusDp = 14,
            colorOverrides = ThemeColorOverrides(
                primaryArgb = 0xFF2DD4BF.toInt(),
                secondaryArgb = 0xFF60A5FA.toInt(),
                tertiaryArgb = 0xFFF59E0B.toInt(),
                neutralArgb = 0xFF52667A.toInt(),
                neutralVariantArgb = 0xFF5C738A.toInt()
            ),
            isBuiltIn = true
        ),
        SavedThemePreset(
            id = "builtin_warm_terracotta",
            name = "Warm Terracotta",
            themeMode = ThemeModeOption.LIGHT,
            transparentSurfaces = false,
            useAmoledInDarkMode = false,
            themeAccent = ThemeAccentOption.TERRACOTTA,
            themeSchemeStyle = ThemeSchemeStyleOption.FIDELITY,
            themeSurfaceTint = ThemeSurfaceTintOption.RICH,
            surfaceOpacityPercent = 100,
            cardCornerRadiusDp = 18,
            colorOverrides = ThemeColorOverrides(
                primaryArgb = 0xFFC2573A.toInt(),
                secondaryArgb = 0xFF8C6D46.toInt(),
                neutralArgb = 0xFF8E7B6D.toInt(),
                neutralVariantArgb = 0xFF9C8474.toInt()
            ),
            isBuiltIn = true
        )
    )
}

enum class IconShapeOption(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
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
        fun fromStorageKey(key: String?): IconShapeOption = enumFromStorageKey(key, SYSTEM)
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
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    PIN("pin", "Favourite"),
    COUNT("count", "Count"),
    LINK("link", "Link"),
    SHORTCUT("shortcut", "Shortcut");

    companion object {
        val DEFAULT_ORDER: List<IconBadgeType> = listOf(PIN, LINK, SHORTCUT, COUNT)

        fun fromStorageKeyOrNull(key: String?): IconBadgeType? = enumFromStorageKeyOrNull(key)

        fun sanitizeOrder(raw: List<IconBadgeType>?): List<IconBadgeType> = sanitizeEnumOrder(raw, DEFAULT_ORDER)
    }
}

enum class BadgeCornerPosition(
    override val storageKey: String,
    val label: String,
    val shortLabel: String
) : StorageKeyEnum {
    TOP_LEFT("top_left", "Top left", "TL"),
    TOP_RIGHT("top_right", "Top right", "TR"),
    BOTTOM_LEFT("bottom_left", "Bottom left", "BL"),
    BOTTOM_RIGHT("bottom_right", "Bottom right", "BR");

    companion object {
        fun fromStorageKey(key: String?, fallback: BadgeCornerPosition): BadgeCornerPosition = enumFromStorageKey(key, fallback)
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


