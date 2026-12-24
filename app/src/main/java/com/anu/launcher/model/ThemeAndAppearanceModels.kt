package com.anu.launcher.model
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
    ERROR("error", "Error", "Error", "Error, onError & errorContainer tones")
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
data class ThemeColorOverrides(
    val slotTones: Map<ThemeToneSlot, Int> = emptyMap()
) {
    val overrideCount: Int get() = slotTones.size
    val isEmpty: Boolean get() = slotTones.isEmpty()

    fun toneFor(slot: ThemeToneSlot): Int? = slotTones[slot]

    fun countForRole(role: ThemeColorRole): Int =
        slotTones.keys.count { it.keyRole == role }

    fun withSlotTone(slot: ThemeToneSlot, tone: Int?): ThemeColorOverrides {
        val next = LinkedHashMap(slotTones)
        if (tone == null) {
            next.remove(slot)
        } else {
            next[slot] = tone.coerceIn(ThemeAppearanceConfig.MIN_KEY_TONE, ThemeAppearanceConfig.MAX_KEY_TONE)
        }
        return copy(slotTones = next)
    }

    fun resetRole(role: ThemeColorRole): ThemeColorOverrides {
        val next = slotTones.filterKeys { it.keyRole != role }
        return if (next.size == slotTones.size) this else copy(slotTones = next)
    }
}

@Immutable
@Serializable
data class KeyColorToneRef(
    val keyRole: ThemeColorRole,
    val tone: Int
)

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
    PAGES_OVERVIEW("pagesOverview", "Pages Overview", "Home pages overview header & page preview cards")
}

@Immutable
@Serializable
data class SurfaceColorOverride(
    val background: KeyColorToneRef? = null,
    val text: KeyColorToneRef? = null
) {
    val overrideCount: Int
        get() = (if (background != null) 1 else 0) + (if (text != null) 1 else 0)

    val isEmpty: Boolean get() = background == null && text == null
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
}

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
    PENTAGON("pentagon", "Pentagon"),
    CUSTOM("custom", "Custom")
}

@Serializable
enum class CustomIconShapeMode(
    val storageKey: String,
    val label: String
) {
    CORNERS("corners", "Corners"),
    POLYGON("polygon", "Polygon")
}

@Immutable
@Serializable
data class CustomIconShapeConfig(
    val mode: CustomIconShapeMode = CustomIconShapeMode.CORNERS,
    val uniformCorners: Boolean = true,
    val cornerRadiusPercent: Int = 18,
    val topLeftPercent: Int = 18,
    val topRightPercent: Int = 18,
    val bottomRightPercent: Int = 18,
    val bottomLeftPercent: Int = 18,
    val squircleEnabled: Boolean = false,
    val squirclePowerTenths: Int = 42,
    val polygonSides: Int = 6,
    val polygonRoundingPercent: Int = 22,
    val polygonInnerRadiusPercent: Int = 100,
    val polygonRotationDegrees: Int = 0
) {
    fun sanitized(): CustomIconShapeConfig = copy(
        cornerRadiusPercent = cornerRadiusPercent.coerceIn(MIN_CORNER_PERCENT, MAX_CORNER_PERCENT),
        topLeftPercent = topLeftPercent.coerceIn(MIN_CORNER_PERCENT, MAX_CORNER_PERCENT),
        topRightPercent = topRightPercent.coerceIn(MIN_CORNER_PERCENT, MAX_CORNER_PERCENT),
        bottomRightPercent = bottomRightPercent.coerceIn(MIN_CORNER_PERCENT, MAX_CORNER_PERCENT),
        bottomLeftPercent = bottomLeftPercent.coerceIn(MIN_CORNER_PERCENT, MAX_CORNER_PERCENT),
        squirclePowerTenths = squirclePowerTenths.coerceIn(MIN_SQUIRCLE_POWER_TENTHS, MAX_SQUIRCLE_POWER_TENTHS),
        polygonSides = polygonSides.coerceIn(MIN_POLYGON_SIDES, MAX_POLYGON_SIDES),
        polygonRoundingPercent = polygonRoundingPercent.coerceIn(MIN_POLYGON_ROUNDING_PERCENT, MAX_POLYGON_ROUNDING_PERCENT),
        polygonInnerRadiusPercent = polygonInnerRadiusPercent.coerceIn(MIN_POLYGON_INNER_PERCENT, MAX_POLYGON_INNER_PERCENT),
        polygonRotationDegrees = polygonRotationDegrees.coerceIn(MIN_POLYGON_ROTATION_DEG, MAX_POLYGON_ROTATION_DEG)
    )

    fun cacheSignature(): String = when (mode) {
        CustomIconShapeMode.CORNERS -> when {
            squircleEnabled -> "sq:$squirclePowerTenths"
            uniformCorners -> "cu:$cornerRadiusPercent"
            else -> "ca:$topLeftPercent,$topRightPercent,$bottomRightPercent,$bottomLeftPercent"
        }
        CustomIconShapeMode.POLYGON ->
            "pg:$polygonSides:$polygonRoundingPercent:$polygonInnerRadiusPercent:$polygonRotationDegrees"
    }

    fun summaryLabel(): String = when (mode) {
        CustomIconShapeMode.CORNERS -> when {
            squircleEnabled -> "Squircle ${squirclePowerTenths / 10}.${squirclePowerTenths % 10}"
            uniformCorners -> "${cornerRadiusPercent}% corners"
            else -> "$topLeftPercent/$topRightPercent/$bottomRightPercent/$bottomLeftPercent%"
        }
        CustomIconShapeMode.POLYGON -> buildString {
            append("${polygonSides}-sided")
            if (polygonInnerRadiusPercent < 100) append(" star")
            if (polygonRoundingPercent > 0) append(" • ${polygonRoundingPercent}% soft")
        }
    }

    fun estimatedCoverageArea(): Float = when (mode) {
        CustomIconShapeMode.CORNERS -> if (squircleEnabled) {
            val p = (squirclePowerTenths / 10f).coerceIn(2f, 8f)
            (0.785f + ((p - 2f) / 6f) * 0.175f).coerceIn(0.78f, 0.96f)
        } else {
            val avgR = if (uniformCorners) {
                cornerRadiusPercent / 100f
            } else {
                (topLeftPercent + topRightPercent + bottomRightPercent + bottomLeftPercent) / 400f
            }
            (1f - 0.8584f * avgR * avgR).coerceIn(0.76f, 0.96f)
        }
        CustomIconShapeMode.POLYGON -> {
            val inner = (polygonInnerRadiusPercent / 100f).coerceIn(0.5f, 1f)
            val sidesFactor = when {
                polygonSides <= 3 -> 0.62f
                polygonSides == 4 -> 0.72f
                polygonSides == 5 -> 0.74f
                else -> 0.78f
            }
            (sidesFactor * (0.65f + 0.35f * inner)).coerceIn(0.60f, 0.88f)
        }
    }

    companion object {
        const val MIN_CORNER_PERCENT = 0
        const val MAX_CORNER_PERCENT = 50
        const val CORNER_STEP_PERCENT = 2
        const val MIN_SQUIRCLE_POWER_TENTHS = 20
        const val MAX_SQUIRCLE_POWER_TENTHS = 80
        const val SQUIRCLE_POWER_STEP_TENTHS = 2
        const val MIN_POLYGON_SIDES = 3
        const val MAX_POLYGON_SIDES = 12
        const val MIN_POLYGON_ROUNDING_PERCENT = 0
        const val MAX_POLYGON_ROUNDING_PERCENT = 100
        const val POLYGON_ROUNDING_STEP_PERCENT = 5
        const val MIN_POLYGON_INNER_PERCENT = 50
        const val MAX_POLYGON_INNER_PERCENT = 100
        const val POLYGON_INNER_STEP_PERCENT = 2
        const val MIN_POLYGON_ROTATION_DEG = 0
        const val MAX_POLYGON_ROTATION_DEG = 90
        const val POLYGON_ROTATION_STEP_DEG = 5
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

