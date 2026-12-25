package com.anu.launcher.model
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

import androidx.compose.runtime.Immutable

@Serializable
enum class ThemeModeOption(
    val storageKey: String,
    val label: String
) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark")
}

@Serializable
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
    MONO("mono", "Mono", 0xFFE6EAF2.toInt(), 0xFF1A202C.toInt())
}

@Serializable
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
    CMF("cmf", "CMF", "2026 Color-Material-Finish palette with optional wallpaper tertiary accent")
}

@Serializable
enum class ThemeContrastOption(
    val storageKey: String,
    val label: String
) {
    STANDARD("standard", "Standard"),
    MEDIUM("medium", "Medium"),
    HIGH("high", "High")
}

@Serializable
enum class ThemeSurfaceTintOption(
    val storageKey: String,
    val label: String
) {
    NEUTRAL("neutral", "Neutral"),
    SUBTLE("subtle", "Subtle"),
    TINTED("tinted", "Tinted"),
    RICH("rich", "Rich")
}

@Serializable
enum class ThemeMotionStyleOption(
    val storageKey: String,
    val label: String
) {
    EXPRESSIVE("expressive", "Expressive"),
    STANDARD("standard", "Standard")
}

@Serializable
enum class ThemeFontStyleOption(
    val storageKey: String,
    val label: String
) {
    SYSTEM("system", "System"),
    SANS("sans", "Sans"),
    SERIF("serif", "Serif"),
    MONO("mono", "Mono")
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
    const val MIN_KEY_TONE: Int = 0
    const val MAX_KEY_TONE: Int = 100

    const val DEFAULT_TEXT_SCALE_PERCENT = 100
    const val MIN_TEXT_SCALE_PERCENT = 80
    const val MAX_TEXT_SCALE_PERCENT = 130
    const val TEXT_SCALE_STEP_PERCENT = 5

    const val MIN_SURFACE_TEXT_SCALE_PERCENT = 75
    const val MAX_SURFACE_TEXT_SCALE_PERCENT = 140
    const val SURFACE_TEXT_SCALE_STEP_PERCENT = 5

    const val MIN_SURFACE_OVERRIDE_OPACITY_PERCENT = 0
    const val MAX_SURFACE_OVERRIDE_OPACITY_PERCENT = 100
    const val MIN_TEXT_OPACITY_PERCENT = 10
    const val MAX_TEXT_OPACITY_PERCENT = 100
    const val OPACITY_OVERRIDE_STEP_PERCENT = 5

    const val MIN_BORDER_OPACITY_PERCENT = 0
    const val MAX_BORDER_OPACITY_PERCENT = 100

    const val MIN_HOME_TEXT_SHADOW_PERCENT = 0
    const val MAX_HOME_TEXT_SHADOW_PERCENT = 100
    const val HOME_TEXT_SHADOW_STEP_PERCENT = 10

    const val MIN_SEED_HUE_DEGREES = 0
    const val MAX_SEED_HUE_DEGREES = 355
    const val SEED_HUE_STEP_DEGREES = 5
    const val DEFAULT_SEED_CHROMA_PERCENT = 100
    const val MIN_SEED_CHROMA_PERCENT = 0
    const val MAX_SEED_CHROMA_PERCENT = 200
    const val SEED_CHROMA_STEP_PERCENT = 10

    const val MAX_SAVED_THEME_PRESETS = 24
    const val MAX_THEME_PRESET_NAME_LENGTH = 40
    const val THEME_PRESET_JSON_FORMAT = "anu_launcher_theme_preset"
    const val THEME_PRESET_JSON_VERSION = 1
}

@Serializable
enum class HomeTextColorMode(
    val storageKey: String,
    val label: String
) {
    AUTO("auto", "Auto"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    fun inverted(): HomeTextColorMode = when (this) {
        AUTO -> AUTO
        LIGHT -> DARK
        DARK -> LIGHT
    }
}

@Serializable
enum class ThemeColorRole(
    val storageKey: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String
) {
    PRIMARY("primary", "Primary", "Primary", "Primary, onPrimary & primaryContainer tones"),
    SECONDARY("secondary", "Secondary", "Secondary", "Secondary, onSecondary & secondaryContainer tones"),
    TERTIARY("tertiary", "Tertiary", "Tertiary", "Tertiary, onTertiary & tertiaryContainer tones"),
    NEUTRAL("neutral", "Neutral", "Neutral", "Surface, elevated card & primary text tones"),
    NEUTRAL_VARIANT("neutralVariant", "Neutral Variant", "Variant", "Borders, dividers & muted text tones"),
    ERROR("error", "Error", "Error", "Error, onError & errorContainer tones");

    val supportsSeedTuning: Boolean
        get() = this == PRIMARY || this == SECONDARY || this == TERTIARY
}

@Serializable
enum class ThemeToneSlot(
    val storageKey: String,
    val keyRole: ThemeColorRole,
    val label: String,
    val shortLabel: String
) {
    PRIMARY("primary", ThemeColorRole.PRIMARY, "Primary", "Primary"),
    ON_PRIMARY("onPrimary", ThemeColorRole.PRIMARY, "On Primary", "On Primary"),
    PRIMARY_CONTAINER("primaryContainer", ThemeColorRole.PRIMARY, "Primary Container", "Container"),
    ON_PRIMARY_CONTAINER("onPrimaryContainer", ThemeColorRole.PRIMARY, "On Primary Container", "On Container"),

    SECONDARY("secondary", ThemeColorRole.SECONDARY, "Secondary", "Secondary"),
    ON_SECONDARY("onSecondary", ThemeColorRole.SECONDARY, "On Secondary", "On Secondary"),
    SECONDARY_CONTAINER("secondaryContainer", ThemeColorRole.SECONDARY, "Secondary Container", "Container"),
    ON_SECONDARY_CONTAINER("onSecondaryContainer", ThemeColorRole.SECONDARY, "On Secondary Container", "On Container"),

    TERTIARY("tertiary", ThemeColorRole.TERTIARY, "Tertiary", "Tertiary"),
    ON_TERTIARY("onTertiary", ThemeColorRole.TERTIARY, "On Tertiary", "On Tertiary"),
    TERTIARY_CONTAINER("tertiaryContainer", ThemeColorRole.TERTIARY, "Tertiary Container", "Container"),
    ON_TERTIARY_CONTAINER("onTertiaryContainer", ThemeColorRole.TERTIARY, "On Tertiary Container", "On Container"),

    NEUTRAL_SURFACE("neutralSurface", ThemeColorRole.NEUTRAL, "Surface & Cards", "Surface"),
    NEUTRAL_ELEVATED("neutralElevated", ThemeColorRole.NEUTRAL, "Elevated Cards & Rows", "Elevated"),
    NEUTRAL_ON_SURFACE("neutralOnSurface", ThemeColorRole.NEUTRAL, "On Surface (Text)", "On Surface"),

    NEUTRAL_VARIANT_OUTLINE("neutralVariantOutline", ThemeColorRole.NEUTRAL_VARIANT, "Borders & Dividers", "Outline"),
    NEUTRAL_VARIANT_ON_SURFACE("neutralVariantOnSurface", ThemeColorRole.NEUTRAL_VARIANT, "Secondary / Muted Text", "Muted Text"),

    ERROR("error", ThemeColorRole.ERROR, "Error", "Error"),
    ON_ERROR("onError", ThemeColorRole.ERROR, "On Error", "On Error"),
    ERROR_CONTAINER("errorContainer", ThemeColorRole.ERROR, "Error Container", "Container"),
    ON_ERROR_CONTAINER("onErrorContainer", ThemeColorRole.ERROR, "On Error Container", "On Container");

    companion object {
        fun forKeyRole(role: ThemeColorRole): List<ThemeToneSlot> =
            entries.filter { it.keyRole == role }

    }
}

@Immutable
@Serializable
data class ThemeRoleSeedAdjustment(
    val hueDegrees: Int? = null,
    val chromaPercent: Int? = null
) {
    val overrideCount: Int
        get() = (if (hueDegrees != null) 1 else 0) +
            (if (chromaPercent != null && chromaPercent != ThemeAppearanceConfig.DEFAULT_SEED_CHROMA_PERCENT) 1 else 0)

    val isEmpty: Boolean get() = overrideCount == 0
}

@Immutable
@Serializable
data class ThemeColorOverrides(
    val slotTones: Map<ThemeToneSlot, Int> = emptyMap(),
    val seedAdjustments: Map<ThemeColorRole, ThemeRoleSeedAdjustment> = emptyMap()
) {
    val overrideCount: Int
        get() = slotTones.size + seedAdjustments.values.sumOf { it.overrideCount }

    val isEmpty: Boolean
        get() = slotTones.isEmpty() && seedAdjustments.values.all { it.isEmpty }

    val hasSeedAdjustments: Boolean
        get() = seedAdjustments.values.any { !it.isEmpty }

    fun toneFor(slot: ThemeToneSlot): Int? = slotTones[slot]

    fun seedFor(role: ThemeColorRole): ThemeRoleSeedAdjustment =
        seedAdjustments[role] ?: ThemeRoleSeedAdjustment()

    fun countForRole(role: ThemeColorRole): Int =
        slotTones.keys.count { it.keyRole == role } + seedFor(role).overrideCount

    fun withSlotTone(slot: ThemeToneSlot, tone: Int?): ThemeColorOverrides {
        val next = LinkedHashMap(slotTones)
        if (tone == null) {
            next.remove(slot)
        } else {
            next[slot] = tone.coerceIn(ThemeAppearanceConfig.MIN_KEY_TONE, ThemeAppearanceConfig.MAX_KEY_TONE)
        }
        return copy(slotTones = next)
    }

    fun withRoleSeedAdjustment(role: ThemeColorRole, adjustment: ThemeRoleSeedAdjustment): ThemeColorOverrides {
        if (!role.supportsSeedTuning) return this
        val clean = ThemeRoleSeedAdjustment(
            hueDegrees = adjustment.hueDegrees?.let { ((it % 360) + 360) % 360 },
            chromaPercent = adjustment.chromaPercent
                ?.coerceIn(ThemeAppearanceConfig.MIN_SEED_CHROMA_PERCENT, ThemeAppearanceConfig.MAX_SEED_CHROMA_PERCENT)
                ?.takeIf { it != ThemeAppearanceConfig.DEFAULT_SEED_CHROMA_PERCENT }
        )
        val next = LinkedHashMap(seedAdjustments)
        if (clean.isEmpty) {
            next.remove(role)
        } else {
            next[role] = clean
        }
        return copy(seedAdjustments = next)
    }

    fun resetRole(role: ThemeColorRole): ThemeColorOverrides {
        val nextTones = slotTones.filterKeys { it.keyRole != role }
        val nextSeeds = seedAdjustments - role
        return if (nextTones.size == slotTones.size && nextSeeds.size == seedAdjustments.size) {
            this
        } else {
            copy(slotTones = nextTones, seedAdjustments = nextSeeds)
        }
    }

    fun invertedTones(): ThemeColorOverrides = copy(
        slotTones = slotTones.mapValues { (_, t) ->
            (ThemeAppearanceConfig.MAX_KEY_TONE - t).coerceIn(
                ThemeAppearanceConfig.MIN_KEY_TONE,
                ThemeAppearanceConfig.MAX_KEY_TONE
            )
        }
    )
}

@Immutable
@Serializable
data class KeyColorToneRef(
    val keyRole: ThemeColorRole,
    val tone: Int
) {
    fun inverted(): KeyColorToneRef = copy(
        tone = (ThemeAppearanceConfig.MAX_KEY_TONE - tone).coerceIn(
            ThemeAppearanceConfig.MIN_KEY_TONE,
            ThemeAppearanceConfig.MAX_KEY_TONE
        )
    )
}

@Serializable
enum class LauncherSurfaceTarget(
    val storageKey: String,
    val label: String,
    val subtitle: String
) {
    APP_DRAWER("appDrawer", "App Drawer", "Full App Drawer & embedded Drawer widget"),
    DOCK("dock", "Dock", "Dock container bar & dock buttons"),
    FOLDER("folder", "Folder", "Open folder popup, folder icons & App Library cards"),
    WEATHER_CALENDAR("weatherCalendar", "Weather & Calendar", "Weather & Calendar combined widget card"),
    NOTIFICATIONS("notifications", "Notifications", "Notifications outer frame, rows & headers"),
    ITEMS_WIDGET("itemsWidget", "Items Widget", "Pinned, Frequent & custom Items widget cards"),
    MENUS_AND_SHEETS("menusAndSheets", "Menus, Popups & Sheets", "Context menus, bottom sheets, dialogs & popup widgets"),
    AZ_PAD("azPad", "A–Z Quick Pad", "Hold-and-drag A–Z quick jump pad overlay"),
    PAGES_OVERVIEW("pagesOverview", "Pages Overview", "Home pages overview header & page preview cards");

    val supportsSecondaryText: Boolean
        get() = this != DOCK

    val supportsAccentText: Boolean
        get() = this != ITEMS_WIDGET
}

@Immutable
@Serializable
data class SurfaceColorOverride(
    val background: KeyColorToneRef? = null,
    val text: KeyColorToneRef? = null,
    val secondaryText: KeyColorToneRef? = null,
    val accentText: KeyColorToneRef? = null,
    val border: KeyColorToneRef? = null,
    val textScalePercent: Int? = null,
    val cornerRadiusDp: Int? = null,
    val backgroundOpacityPercent: Int? = null,
    val textOpacityPercent: Int? = null,
    val secondaryTextOpacityPercent: Int? = null,
    val accentTextOpacityPercent: Int? = null,
    val borderOpacityPercent: Int? = null
) {
    val colorAndOpacityOverrideCount: Int
        get() = (if (background != null) 1 else 0) +
            (if (text != null) 1 else 0) +
            (if (secondaryText != null) 1 else 0) +
            (if (accentText != null) 1 else 0) +
            (if (border != null) 1 else 0) +
            (if (backgroundOpacityPercent != null) 1 else 0) +
            (if (textOpacityPercent != null) 1 else 0) +
            (if (secondaryTextOpacityPercent != null) 1 else 0) +
            (if (accentTextOpacityPercent != null) 1 else 0) +
            (if (borderOpacityPercent != null) 1 else 0)

    val hasTextScaleOverride: Boolean
        get() = textScalePercent != null && textScalePercent != ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT

    val hasCornerRadiusOverride: Boolean
        get() = cornerRadiusDp != null

    val overrideCount: Int
        get() = colorAndOpacityOverrideCount +
            (if (hasTextScaleOverride) 1 else 0) +
            (if (hasCornerRadiusOverride) 1 else 0)

    val isEmpty: Boolean get() = overrideCount == 0

    fun withoutSharedMetrics(): SurfaceColorOverride =
        if (textScalePercent == null && cornerRadiusDp == null) this else copy(textScalePercent = null, cornerRadiusDp = null)

    fun onlySharedMetrics(): SurfaceColorOverride = SurfaceColorOverride(
        textScalePercent = textScalePercent?.takeIf { it != ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT },
        cornerRadiusDp = cornerRadiusDp
    )

    fun mergedWithSharedMetrics(shared: SurfaceColorOverride): SurfaceColorOverride = copy(
        textScalePercent = shared.textScalePercent ?: textScalePercent,
        cornerRadiusDp = shared.cornerRadiusDp ?: cornerRadiusDp
    )

    fun invertedTones(): SurfaceColorOverride = copy(
        background = background?.inverted(),
        text = text?.inverted(),
        secondaryText = secondaryText?.inverted(),
        accentText = accentText?.inverted(),
        border = border?.inverted(),
        textScalePercent = null,
        cornerRadiusDp = null
    )
}

@Immutable
@Serializable
data class LauncherSurfaceColorOverrides(
    val appDrawer: SurfaceColorOverride = SurfaceColorOverride(),
    val dock: SurfaceColorOverride = SurfaceColorOverride(),
    val folder: SurfaceColorOverride = SurfaceColorOverride(),
    val weatherCalendar: SurfaceColorOverride = SurfaceColorOverride(),
    val notifications: SurfaceColorOverride = SurfaceColorOverride(),
    val itemsWidget: SurfaceColorOverride = SurfaceColorOverride(),
    val menusAndSheets: SurfaceColorOverride = SurfaceColorOverride(),
    val azPad: SurfaceColorOverride = SurfaceColorOverride(),
    val pagesOverview: SurfaceColorOverride = SurfaceColorOverride()
) {
    val overrideCount: Int
        get() = appDrawer.overrideCount +
            dock.overrideCount +
            folder.overrideCount +
            weatherCalendar.overrideCount +
            notifications.overrideCount +
            itemsWidget.overrideCount +
            menusAndSheets.overrideCount +
            azPad.overrideCount +
            pagesOverview.overrideCount

    val isEmpty: Boolean get() = overrideCount == 0

    fun forTarget(target: LauncherSurfaceTarget): SurfaceColorOverride = when (target) {
        LauncherSurfaceTarget.APP_DRAWER -> appDrawer
        LauncherSurfaceTarget.DOCK -> dock
        LauncherSurfaceTarget.FOLDER -> folder
        LauncherSurfaceTarget.WEATHER_CALENDAR -> weatherCalendar
        LauncherSurfaceTarget.NOTIFICATIONS -> notifications
        LauncherSurfaceTarget.ITEMS_WIDGET -> itemsWidget
        LauncherSurfaceTarget.MENUS_AND_SHEETS -> menusAndSheets
        LauncherSurfaceTarget.AZ_PAD -> azPad
        LauncherSurfaceTarget.PAGES_OVERVIEW -> pagesOverview
    }

    val colorAndOpacityOverrideCount: Int
        get() = appDrawer.colorAndOpacityOverrideCount +
            dock.colorAndOpacityOverrideCount +
            folder.colorAndOpacityOverrideCount +
            weatherCalendar.colorAndOpacityOverrideCount +
            notifications.colorAndOpacityOverrideCount +
            itemsWidget.colorAndOpacityOverrideCount +
            menusAndSheets.colorAndOpacityOverrideCount +
            azPad.colorAndOpacityOverrideCount +
            pagesOverview.colorAndOpacityOverrideCount

    val textScaleOverrideCount: Int
        get() = (if (appDrawer.hasTextScaleOverride) 1 else 0) +
            (if (dock.hasTextScaleOverride) 1 else 0) +
            (if (folder.hasTextScaleOverride) 1 else 0) +
            (if (weatherCalendar.hasTextScaleOverride) 1 else 0) +
            (if (notifications.hasTextScaleOverride) 1 else 0) +
            (if (itemsWidget.hasTextScaleOverride) 1 else 0) +
            (if (menusAndSheets.hasTextScaleOverride) 1 else 0) +
            (if (azPad.hasTextScaleOverride) 1 else 0) +
            (if (pagesOverview.hasTextScaleOverride) 1 else 0)

    val cornerRadiusOverrideCount: Int
        get() = (if (appDrawer.hasCornerRadiusOverride) 1 else 0) +
            (if (dock.hasCornerRadiusOverride) 1 else 0) +
            (if (folder.hasCornerRadiusOverride) 1 else 0) +
            (if (weatherCalendar.hasCornerRadiusOverride) 1 else 0) +
            (if (notifications.hasCornerRadiusOverride) 1 else 0) +
            (if (itemsWidget.hasCornerRadiusOverride) 1 else 0) +
            (if (menusAndSheets.hasCornerRadiusOverride) 1 else 0) +
            (if (azPad.hasCornerRadiusOverride) 1 else 0) +
            (if (pagesOverview.hasCornerRadiusOverride) 1 else 0)

    val sharedMetricsOverrideCount: Int
        get() = textScaleOverrideCount + cornerRadiusOverrideCount

    fun withTarget(target: LauncherSurfaceTarget, value: SurfaceColorOverride): LauncherSurfaceColorOverrides = when (target) {
        LauncherSurfaceTarget.APP_DRAWER -> copy(appDrawer = value)
        LauncherSurfaceTarget.DOCK -> copy(dock = value)
        LauncherSurfaceTarget.FOLDER -> copy(folder = value)
        LauncherSurfaceTarget.WEATHER_CALENDAR -> copy(weatherCalendar = value)
        LauncherSurfaceTarget.NOTIFICATIONS -> copy(notifications = value)
        LauncherSurfaceTarget.ITEMS_WIDGET -> copy(itemsWidget = value)
        LauncherSurfaceTarget.MENUS_AND_SHEETS -> copy(menusAndSheets = value)
        LauncherSurfaceTarget.AZ_PAD -> copy(azPad = value)
        LauncherSurfaceTarget.PAGES_OVERVIEW -> copy(pagesOverview = value)
    }

    fun withoutSharedMetrics(): LauncherSurfaceColorOverrides = copy(
        appDrawer = appDrawer.withoutSharedMetrics(),
        dock = dock.withoutSharedMetrics(),
        folder = folder.withoutSharedMetrics(),
        weatherCalendar = weatherCalendar.withoutSharedMetrics(),
        notifications = notifications.withoutSharedMetrics(),
        itemsWidget = itemsWidget.withoutSharedMetrics(),
        menusAndSheets = menusAndSheets.withoutSharedMetrics(),
        azPad = azPad.withoutSharedMetrics(),
        pagesOverview = pagesOverview.withoutSharedMetrics()
    )

    fun onlySharedMetrics(): LauncherSurfaceColorOverrides = LauncherSurfaceColorOverrides(
        appDrawer = appDrawer.onlySharedMetrics(),
        dock = dock.onlySharedMetrics(),
        folder = folder.onlySharedMetrics(),
        weatherCalendar = weatherCalendar.onlySharedMetrics(),
        notifications = notifications.onlySharedMetrics(),
        itemsWidget = itemsWidget.onlySharedMetrics(),
        menusAndSheets = menusAndSheets.onlySharedMetrics(),
        azPad = azPad.onlySharedMetrics(),
        pagesOverview = pagesOverview.onlySharedMetrics()
    )

    fun mergedWithSharedMetrics(shared: LauncherSurfaceColorOverrides): LauncherSurfaceColorOverrides = copy(
        appDrawer = appDrawer.mergedWithSharedMetrics(shared.appDrawer),
        dock = dock.mergedWithSharedMetrics(shared.dock),
        folder = folder.mergedWithSharedMetrics(shared.folder),
        weatherCalendar = weatherCalendar.mergedWithSharedMetrics(shared.weatherCalendar),
        notifications = notifications.mergedWithSharedMetrics(shared.notifications),
        itemsWidget = itemsWidget.mergedWithSharedMetrics(shared.itemsWidget),
        menusAndSheets = menusAndSheets.mergedWithSharedMetrics(shared.menusAndSheets),
        azPad = azPad.mergedWithSharedMetrics(shared.azPad),
        pagesOverview = pagesOverview.mergedWithSharedMetrics(shared.pagesOverview)
    )

    fun invertedTones(): LauncherSurfaceColorOverrides = copy(
        appDrawer = appDrawer.invertedTones(),
        dock = dock.invertedTones(),
        folder = folder.invertedTones(),
        weatherCalendar = weatherCalendar.invertedTones(),
        notifications = notifications.invertedTones(),
        itemsWidget = itemsWidget.invertedTones(),
        menusAndSheets = menusAndSheets.invertedTones(),
        azPad = azPad.invertedTones(),
        pagesOverview = pagesOverview.invertedTones()
    )
}

@Immutable
@Serializable
data class ThemeModeAdjustments(
    val colorOverrides: ThemeColorOverrides = ThemeColorOverrides(),
    val surfaceColorOverrides: LauncherSurfaceColorOverrides = LauncherSurfaceColorOverrides(),
    val surfaceOpacityPercent: Int? = null,
    val primaryTextOpacityPercent: Int? = null,
    val secondaryTextOpacityPercent: Int? = null,
    val homeTextOpacityPercent: Int? = null,
    val homeTextColorMode: HomeTextColorMode = HomeTextColorMode.AUTO,
    val homeTextShadowStrengthPercent: Int? = null
) {
    val overrideCount: Int
        get() = colorOverrides.overrideCount +
            surfaceColorOverrides.colorAndOpacityOverrideCount +
            (if (surfaceOpacityPercent != null) 1 else 0) +
            (if (primaryTextOpacityPercent != null) 1 else 0) +
            (if (secondaryTextOpacityPercent != null) 1 else 0) +
            (if (homeTextOpacityPercent != null) 1 else 0) +
            (if (homeTextColorMode != HomeTextColorMode.AUTO) 1 else 0) +
            (if (homeTextShadowStrengthPercent != null) 1 else 0)

    val isEmpty: Boolean get() = overrideCount == 0

    fun invertedForOppositeMode(): ThemeModeAdjustments = copy(
        colorOverrides = colorOverrides.invertedTones(),
        surfaceColorOverrides = surfaceColorOverrides.invertedTones(),
        homeTextColorMode = homeTextColorMode.inverted()
    )
}

@Immutable
@Serializable
data class ThemePresetConfig(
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
    val themeTextScalePercent: Int = ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT,
    val iconLabelSizeSp: Int = IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP,
    val surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    val glassBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_GLASS_BLUR_RADIUS_DP,
    val widgetBlurEnabled: Boolean = false,
    val widgetBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP,
    val widgetBlurVibrancyPercent: Int = ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT,
    val widgetBlurGrainEnabled: Boolean = true,
    val cardCornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    val showWidgetBorders: Boolean = true,
    val lightThemeAdjustments: ThemeModeAdjustments = ThemeModeAdjustments(),
    val darkThemeAdjustments: ThemeModeAdjustments = ThemeModeAdjustments(),
    val sharedSurfaceMetrics: LauncherSurfaceColorOverrides = LauncherSurfaceColorOverrides()
)

@Immutable
@Serializable
data class SavedThemePreset(
    val id: String,
    val name: String,
    val createdAtMillis: Long = 0L,
    val config: ThemePresetConfig
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class ThemePresetExchangeEnvelope(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val format: String = ThemeAppearanceConfig.THEME_PRESET_JSON_FORMAT,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val version: Int = ThemeAppearanceConfig.THEME_PRESET_JSON_VERSION,
    val name: String = "Imported Theme",
    val exportedAtMillis: Long = 0L,
    val theme: ThemePresetConfig
)

@Serializable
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
    SOFT_SQUARE("soft_square", "Soft Square"),
    COOKIE("cookie", "Cookie"),
    CLOVER("clover", "Clover"),
    SOFT_BURST("soft_burst", "Burst"),
    SUNNY("sunny", "Sunny"),
    ARCH("arch", "Arch"),
    PENTAGON("pentagon", "Pentagon")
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

@Serializable
enum class IconBadgeType(
    val storageKey: String,
    val label: String
) {
    PIN("pin", "Favourite"),
    COUNT("count", "Count"),
    LINK("link", "Link"),
    SHORTCUT("shortcut", "Shortcut");

    companion object {
        val DEFAULT_ORDER: List<IconBadgeType> = listOf(PIN, LINK, SHORTCUT, COUNT)

        fun sanitizeOrder(raw: List<IconBadgeType>?): List<IconBadgeType> = sanitizeEnumOrder(raw, DEFAULT_ORDER)
    }
}

@Serializable
enum class BadgeCornerPosition(
    val storageKey: String,
    val label: String,
    val shortLabel: String
) {
    TOP_LEFT("top_left", "Top left", "TL"),
    TOP_RIGHT("top_right", "Top right", "TR"),
    BOTTOM_LEFT("bottom_left", "Bottom left", "BL"),
    BOTTOM_RIGHT("bottom_right", "Bottom right", "BR")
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

