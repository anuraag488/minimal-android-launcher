package com.anu.launcher.model

import kotlin.math.pow
import androidx.compose.runtime.Immutable

/**
 * Coordinates in sub-grid units (1 full cell = [HomeGridConfig.SUBGRID_SCALE] units).
 */
object MostUsedConfig {
    const val HALF_LIFE_MILLIS = 7.0 * 24.0 * 60.0 * 60.0 * 1000.0
    const val MIN_EFFECTIVE_SCORE = 0.001
    const val DRAWER_MAX_ROWS = 2
    const val DRAWER_LIMIT_AUTO = 0
    const val DEFAULT_DRAWER_LIMIT = DRAWER_LIMIT_AUTO
    const val MIN_DRAWER_LIMIT = DRAWER_LIMIT_AUTO
    const val MAX_DRAWER_LIMIT = 32
    const val DRAWER_LIMIT_STEP = 1

    fun sanitizeDrawerLimit(limit: Int): Int =
        if (limit <= DRAWER_LIMIT_AUTO) DRAWER_LIMIT_AUTO else limit.coerceIn(1, MAX_DRAWER_LIMIT)

    fun resolveDrawerLimit(configuredLimit: Int, drawerColumns: Int): Int =
        if (configuredLimit <= DRAWER_LIMIT_AUTO) {
            drawerColumns.coerceAtLeast(1) * DRAWER_MAX_ROWS
        } else {
            configuredLimit.coerceIn(1, MAX_DRAWER_LIMIT)
        }
}

object MostUsedKeys {
    const val SHORTCUT_PREFIX = "shortcut:"
    const val CONTACT_PREFIX = "contact:"

    fun forShortcut(shortcutId: String): String = "$SHORTCUT_PREFIX$shortcutId"
    fun forContact(lookupKey: String): String = "$CONTACT_PREFIX$lookupKey"

    fun isShortcutKey(key: String): Boolean = key.startsWith(SHORTCUT_PREFIX)
    fun isContactKey(key: String): Boolean = key.startsWith(CONTACT_PREFIX)

    fun shortcutIdFromKey(key: String): String? =
        if (isShortcutKey(key)) key.removePrefix(SHORTCUT_PREFIX).takeIf { it.isNotBlank() } else null

    fun contactLookupKeyFromKey(key: String): String? =
        if (isContactKey(key)) key.removePrefix(CONTACT_PREFIX).takeIf { it.isNotBlank() } else null
}

/**
 * Exponentially decaying recency-weighted usage entry for a single app.
 * Effective score at time t is `score * 2^(-(t - lastLaunchMillis) / HALF_LIFE_MILLIS)`.
 * Updating on a new launch with `newScore = effectiveScore(now) + 1.0` equals the exact
 * sum of decayed weights across all past launches in O(1) storage per app.
 */
@Immutable
data class AppUsageStats(
    val score: Double,
    val lastLaunchMillis: Long,
    val totalLaunches: Int = 1
) {
    fun effectiveScore(nowMillis: Long = System.currentTimeMillis()): Double {
        if (score <= 0.0 || !score.isFinite()) return 0.0
        val elapsedMs = (nowMillis - lastLaunchMillis).coerceAtLeast(0L).toDouble()
        val halfLives = elapsedMs / MostUsedConfig.HALF_LIFE_MILLIS
        return score * 2.0.pow(-halfLives)
    }
}

object SmartFolders {
    const val MOST_USED_ID = "__smart_most_used__"
    const val MOST_USED_NAME = "Most Used"
    const val NOTIFICATIONS_ID = "__smart_notifications__"
    const val NOTIFICATIONS_NAME = "Notifications"
    const val SMART_FOLDER_APP_LIMIT = 12
    const val MIN_FOLDER_LIMIT = 4
    const val MAX_FOLDER_LIMIT = 32
    const val FOLDER_LIMIT_STEP = 2

    fun isMostUsedFolder(folderId: String): Boolean = folderId == MOST_USED_ID

    fun isNotificationsFolder(folderId: String): Boolean = folderId == NOTIFICATIONS_ID

    fun isSmartFolder(folderId: String): Boolean =
        folderId == MOST_USED_ID || folderId == NOTIFICATIONS_ID
}

object RecentSearchConfig {
    const val STORAGE_MAX_ITEMS = 20
    const val DEFAULT_LIMIT = 8
    const val MIN_LIMIT = 2
    const val MAX_LIMIT = 20
    const val LIMIT_STEP = 1
}

enum class RecentSearchStyleOption(
    val storageKey: String,
    val label: String
) {
    ICON_GRID("icon_grid", "Icon grid"),
    CHIPS("chips", "Compact chips");

    companion object {
        fun fromStorageKey(key: String?): RecentSearchStyleOption {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: ICON_GRID
        }
    }
}

object DrawerLayoutConfig {
    const val DEFAULT_HEIGHT_PERCENT = 100
    const val MIN_HEIGHT_PERCENT = 55
    const val MAX_HEIGHT_PERCENT = 100
    const val HEIGHT_STEP_PERCENT = 5

    const val DEFAULT_AZ_PAD_WIDTH_PERCENT = 75
    const val MIN_AZ_PAD_WIDTH_PERCENT = 60
    const val MAX_AZ_PAD_WIDTH_PERCENT = 100
    const val AZ_PAD_WIDTH_STEP_PERCENT = 5
}

enum class DrawerSearchBarPosition(
    val storageKey: String,
    val label: String
) {
    TOP("top", "Top"),
    BOTTOM("bottom", "Bottom");

    companion object {
        fun fromStorageKey(key: String?): DrawerSearchBarPosition {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: TOP
        }
    }
}

enum class DrawerKeyboardMode(
    val storageKey: String,
    val label: String
) {
    SYSTEM("system", "System"),
    QWERTY("qwerty", "QWERTY"),
    T9("t9", "T9");

    companion object {
        fun fromStorageKey(key: String?): DrawerKeyboardMode {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: SYSTEM
        }
    }
}

enum class DrawerControlBarButton(
    val storageKey: String,
    val label: String
) {
    SEARCH("search", "Search / A–Z Pad"),
    SORT("sort", "Sort"),
    FILTER("filter", "Filter"),
    MENU("menu", "3-Dot Menu");

    companion object {
        val DEFAULT_ORDER: List<DrawerControlBarButton> = listOf(
            SEARCH,
            SORT,
            FILTER,
            MENU
        )

        fun fromStorageKeyOrNull(key: String?): DrawerControlBarButton? {
            if (key.isNullOrBlank()) return null
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) }
        }

        fun sanitizeOrder(raw: List<DrawerControlBarButton>?): List<DrawerControlBarButton> {
            val result = LinkedHashSet<DrawerControlBarButton>()
            raw?.forEach { result.add(it) }
            DEFAULT_ORDER.forEach { result.add(it) }
            return result.toList()
        }
    }
}

enum class HideFolderAppsMode(
    val storageKey: String,
    val label: String
) {
    OFF("off", "Show all"),
    DRAWER_FOLDERS("drawer_folders", "Drawer folders"),
    ALL_FOLDERS("all_folders", "All folders");

    companion object {
        fun fromStorageKey(key: String?): HideFolderAppsMode {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: DRAWER_FOLDERS
        }
    }
}

object FolderGridConfig {
    const val AUTO_COLUMNS = 0
    const val DEFAULT_COLUMNS = 4
    const val MIN_COLUMNS = 3
    const val MAX_COLUMNS = 6

    const val AUTO_ROWS = 0
    const val DEFAULT_ROWS = AUTO_ROWS
    const val MIN_ROWS = 1
    const val MAX_ROWS = 8

    val COLUMN_STEPS: List<Int> = listOf(AUTO_COLUMNS) + (MIN_COLUMNS..MAX_COLUMNS).toList()
    val ROW_STEPS: List<Int> = listOf(AUTO_ROWS) + (MIN_ROWS..MAX_ROWS).toList()

    fun sanitizeColumns(columns: Int): Int =
        if (columns <= AUTO_COLUMNS) AUTO_COLUMNS else columns.coerceIn(MIN_COLUMNS, MAX_COLUMNS)

    fun sanitizeRows(rows: Int): Int =
        if (rows <= AUTO_ROWS) AUTO_ROWS else rows.coerceIn(MIN_ROWS, MAX_ROWS)

    fun stepColumns(current: Int, delta: Int): Int {
        val safe = sanitizeColumns(current)
        val idx = COLUMN_STEPS.indexOf(safe).coerceAtLeast(0)
        return COLUMN_STEPS[(idx + delta).coerceIn(0, COLUMN_STEPS.lastIndex)]
    }

    fun stepRows(current: Int, delta: Int): Int {
        val safe = sanitizeRows(current)
        val idx = ROW_STEPS.indexOf(safe).coerceAtLeast(0)
        return ROW_STEPS[(idx + delta).coerceIn(0, ROW_STEPS.lastIndex)]
    }

    fun formatColumnsValue(columns: Int): String =
        if (columns <= AUTO_COLUMNS) "0 (Auto)" else "$columns"

    fun formatColumnsShort(columns: Int): String =
        if (columns <= AUTO_COLUMNS) "Auto" else "$columns"

    fun formatRowsValue(rows: Int): String =
        if (rows <= AUTO_ROWS) "0 (Auto)" else "$rows"

    fun formatRowsLabel(rows: Int): String =
        if (rows <= AUTO_ROWS) "Auto" else "$rows"
}

enum class FolderSortMode(
    val storageKey: String,
    val label: String
) {
    USER_DEFINED("user_defined", "User-defined"),
    NAME("name", "Name (A–Z)"),
    USAGE("usage", "Usage");

    companion object {
        fun fromStorageKey(key: String?): FolderSortMode {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: USER_DEFINED
        }

        fun fromStorageKeyOrNull(key: String?): FolderSortMode? {
            if (key.isNullOrBlank()) return null
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) }
        }
    }
}

object FolderItemOrderKeys {
    fun forFolder(folderId: String): String = "folder:$folderId"
    fun forApp(appKey: String): String = "app:$appKey"
    fun forShortcut(shortcutId: String): String = "shortcut:$shortcutId"
    fun forContact(lookupKey: String): String = "contact:$lookupKey"
}

enum class FolderIconGroup(val label: String) {
    WORK_STUDY("Work & Study"),
    COMMUNICATION("Communication"),
    MEDIA("Media"),
    FINANCE_SHOP("Finance & Shop"),
    TRAVEL_FOOD("Travel & Food"),
    HOME_HEALTH("Home & Health"),
    TECH_TOOLS("Tech & Tools"),
    GAMES_MORE("Games & More")
}

enum class FolderIconCategory(
    val storageKey: String,
    val label: String,
    val group: FolderIconGroup,
    val keywords: String
) {
    // Work & Study (12)
    WORK("work", "Work", FolderIconGroup.WORK_STUDY, "office briefcase business job career"),
    NOTES("notes", "Notes", FolderIconGroup.WORK_STUDY, "memo notepad writing sticky"),
    TASKS("tasks", "Tasks", FolderIconGroup.WORK_STUDY, "todo checklist done productivity"),
    CALENDAR("calendar", "Calendar", FolderIconGroup.WORK_STUDY, "schedule events agenda time date"),
    SCHOOL("school", "Study", FolderIconGroup.WORK_STUDY, "education learning university class graduation"),
    BOOKS("books", "Books", FolderIconGroup.WORK_STUDY, "reading ebook library kindle"),
    NEWS("news", "News", FolderIconGroup.WORK_STUDY, "articles reading press feed magazine"),
    DOCUMENT("document", "Docs", FolderIconGroup.WORK_STUDY, "pdf files sheets office paper"),
    CALCULATOR("calculator", "Calc", FolderIconGroup.WORK_STUDY, "math numbers finance compute"),
    CHART("chart", "Charts", FolderIconGroup.WORK_STUDY, "analytics stats report graph data"),
    TRANSLATE("translate", "Language", FolderIconGroup.WORK_STUDY, "dictionary translator learning"),
    SCIENCE("science", "Science", FolderIconGroup.WORK_STUDY, "lab chemistry research experiment"),

    // Communication (11)
    CHAT("chat", "Messages", FolderIconGroup.COMMUNICATION, "sms chat messaging talk whatsapp"),
    CALL("call", "Phone", FolderIconGroup.COMMUNICATION, "dialer call voice telephone"),
    MAIL("mail", "Mail", FolderIconGroup.COMMUNICATION, "email inbox gmail newsletter"),
    SOCIAL("social", "Social", FolderIconGroup.COMMUNICATION, "people friends community network"),
    FORUM("forum", "Forum", FolderIconGroup.COMMUNICATION, "discussion threads reddit discord"),
    VIDEO_CALL("video_call", "Meet", FolderIconGroup.COMMUNICATION, "video call zoom conference camera"),
    CONTACTS("contacts", "Contacts", FolderIconGroup.COMMUNICATION, "people address book profile"),
    BROADCAST("broadcast", "Podcast", FolderIconGroup.COMMUNICATION, "podcast radio live stream audio"),
    SEND("send", "Send", FolderIconGroup.COMMUNICATION, "telegram share direct message"),
    SHARE("share", "Share", FolderIconGroup.COMMUNICATION, "connect network send"),
    LINK("link", "Links", FolderIconGroup.COMMUNICATION, "bookmarks urls shortcuts"),

    // Media (12)
    CAMERA("camera", "Photos", FolderIconGroup.MEDIA, "camera photography snap lens"),
    GALLERY("gallery", "Gallery", FolderIconGroup.MEDIA, "images pictures album wallpaper"),
    MUSIC("music", "Music", FolderIconGroup.MEDIA, "audio songs spotify sound"),
    HEADPHONES("headphones", "Audio", FolderIconGroup.MEDIA, "headphones listen music podcast"),
    VIDEO("video", "Video", FolderIconGroup.MEDIA, "movies cinema film youtube"),
    TV("tv", "TV", FolderIconGroup.MEDIA, "television ott streaming shows netflix"),
    PLAY("play", "Stream", FolderIconGroup.MEDIA, "player media watch listen"),
    MIC("mic", "Voice", FolderIconGroup.MEDIA, "recorder audio microphone"),
    RADIO("radio", "Radio", FolderIconGroup.MEDIA, "fm broadcast tuner music"),
    PALETTE("palette", "Design", FolderIconGroup.MEDIA, "color paint creative ui"),
    BRUSH("brush", "Art", FolderIconGroup.MEDIA, "draw sketch edit photo"),
    TICKET("ticket", "Tickets", FolderIconGroup.MEDIA, "movies events concert pass"),

    // Finance & Shopping (11)
    FINANCE("finance", "Wallet", FolderIconGroup.FINANCE_SHOP, "wallet pay upi payment money"),
    BANK("bank", "Bank", FolderIconGroup.FINANCE_SHOP, "banking account finance transfer"),
    CARD("card", "Cards", FolderIconGroup.FINANCE_SHOP, "credit debit card payment"),
    MONEY("money", "Money", FolderIconGroup.FINANCE_SHOP, "cash currency budget income"),
    STOCKS("stocks", "Stocks", FolderIconGroup.FINANCE_SHOP, "invest trading market crypto mutual funds"),
    SAVINGS("savings", "Savings", FolderIconGroup.FINANCE_SHOP, "piggy vault deposit goals"),
    RECEIPT("receipt", "Bills", FolderIconGroup.FINANCE_SHOP, "invoice expense tax recharge"),
    SHOPPING("shopping", "Shopping", FolderIconGroup.FINANCE_SHOP, "bag buy fashion ecommerce amazon"),
    CART("cart", "Cart", FolderIconGroup.FINANCE_SHOP, "grocery order market checkout"),
    STORE("store", "Store", FolderIconGroup.FINANCE_SHOP, "shop retail local market"),
    TAG("tag", "Deals", FolderIconGroup.FINANCE_SHOP, "coupons offers discount promo"),

    // Travel & Food (12)
    TRAVEL("travel", "Flights", FolderIconGroup.TRAVEL_FOOD, "flight plane airport trip vacation"),
    MAPS("maps", "Maps", FolderIconGroup.TRAVEL_FOOD, "navigation gps location pin"),
    CAR("car", "Driving", FolderIconGroup.TRAVEL_FOOD, "cab uber ola auto parking"),
    TRANSIT("transit", "Transit", FolderIconGroup.TRAVEL_FOOD, "train metro bus railway"),
    BIKE("bike", "Cycling", FolderIconGroup.TRAVEL_FOOD, "bicycle ride scooter"),
    HOTEL("hotel", "Hotels", FolderIconGroup.TRAVEL_FOOD, "stay booking room resort"),
    LUGGAGE("luggage", "Trips", FolderIconGroup.TRAVEL_FOOD, "baggage travel suitcase holiday"),
    COMPASS("compass", "Explore", FolderIconGroup.TRAVEL_FOOD, "discover guide outdoor adventure"),
    FOOD("food", "Food", FolderIconGroup.TRAVEL_FOOD, "dining restaurant cooking recipes"),
    COFFEE("coffee", "Cafe", FolderIconGroup.TRAVEL_FOOD, "coffee tea drinks break"),
    PIZZA("pizza", "Delivery", FolderIconGroup.TRAVEL_FOOD, "fastfood snacks order swiggy zomato"),
    GIFT("gift", "Gifts", FolderIconGroup.TRAVEL_FOOD, "rewards present birthday"),

    // Home & Health (12)
    HOME("home", "Home", FolderIconGroup.HOME_HEALTH, "smart house iot living"),
    HEALTH("health", "Fitness", FolderIconGroup.HOME_HEALTH, "workout gym dumbbell exercise"),
    RUN("run", "Running", FolderIconGroup.HOME_HEALTH, "steps cardio jogging sport"),
    HEART("heart", "Wellness", FolderIconGroup.HOME_HEALTH, "health care pulse meditation"),
    MEDICAL("medical", "Medical", FolderIconGroup.HOME_HEALTH, "doctor pharmacy medicine clinic"),
    SLEEP("sleep", "Sleep", FolderIconGroup.HOME_HEALTH, "night bedtime focus relax"),
    WEATHER("weather", "Weather", FolderIconGroup.HOME_HEALTH, "forecast climate sun rain"),
    LIGHT("light", "Lights", FolderIconGroup.HOME_HEALTH, "bulb smart home ideas"),
    POWER("power", "Energy", FolderIconGroup.HOME_HEALTH, "battery electric charge utility"),
    PETS("pets", "Pets", FolderIconGroup.HOME_HEALTH, "animals dog cat vet"),
    NATURE("nature", "Nature", FolderIconGroup.HOME_HEALTH, "leaf eco garden plant"),
    CLOCK("clock", "Clock", FolderIconGroup.HOME_HEALTH, "timer alarm stopwatch time"),

    // Tech & Tools (12)
    TOOLS("tools", "Tools", FolderIconGroup.TECH_TOOLS, "utilities wrench fix system"),
    CODE("code", "Dev", FolderIconGroup.TECH_TOOLS, "coding programming github ide"),
    TERMINAL("terminal", "Terminal", FolderIconGroup.TECH_TOOLS, "shell termux ssh console cli"),
    WEB("web", "Web", FolderIconGroup.TECH_TOOLS, "browser internet globe chrome"),
    CLOUD("cloud", "Cloud", FolderIconGroup.TECH_TOOLS, "drive storage backup sync"),
    STORAGE("storage", "Files", FolderIconGroup.TECH_TOOLS, "server disk file manager backup"),
    DOWNLOAD("download", "Downloads", FolderIconGroup.TECH_TOOLS, "save offline transfer"),
    SECURITY("security", "Security", FolderIconGroup.TECH_TOOLS, "lock privacy vault"),
    SHIELD("shield", "Privacy", FolderIconGroup.TECH_TOOLS, "vpn antivirus firewall protection"),
    KEY("key", "Passwords", FolderIconGroup.TECH_TOOLS, "authenticator 2fa login keys"),
    WIFI("wifi", "Network", FolderIconGroup.TECH_TOOLS, "internet router hotspot"),
    SETTINGS("settings", "Settings", FolderIconGroup.TECH_TOOLS, "gear config preferences system"),

    // Games & More (10)
    GAMES("games", "Games", FolderIconGroup.GAMES_MORE, "gaming controller play arcade"),
    SPORTS("sports", "Sports", FolderIconGroup.GAMES_MORE, "football cricket live scores"),
    TROPHY("trophy", "Trophy", FolderIconGroup.GAMES_MORE, "awards goals achievements"),
    SPARKLE("sparkle", "AI", FolderIconGroup.GAMES_MORE, "assistant gemini smart magic automation"),
    ROCKET("rocket", "Launch", FolderIconGroup.GAMES_MORE, "startup boost speed space"),
    FIRE("fire", "Trending", FolderIconGroup.GAMES_MORE, "hot popular top streak"),
    FAVORITES("favorites", "Favorites", FolderIconGroup.GAMES_MORE, "star top best pinned"),
    ALERTS("alerts", "Alerts", FolderIconGroup.GAMES_MORE, "notifications bell inbox"),
    WIDGETS("widgets", "Widgets", FolderIconGroup.GAMES_MORE, "dashboard cards modules"),
    APPS("apps", "Apps", FolderIconGroup.GAMES_MORE, "grid general misc all");

    companion object {
        fun fromStorageKeyOrNull(key: String?): FolderIconCategory? {
            if (key.isNullOrBlank()) return null
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) }
        }
    }
}

object FolderIconDefaults {
    val COLOR_PRESETS_ARGB: List<Pair<Int?, String>> = listOf(
        null to "Theme",
        0xFF3B82F6.toInt() to "Blue",
        0xFF6366F1.toInt() to "Indigo",
        0xFFA855F7.toInt() to "Purple",
        0xFFEC4899.toInt() to "Pink",
        0xFFEF4444.toInt() to "Red",
        0xFFF97316.toInt() to "Orange",
        0xFFF59E0B.toInt() to "Amber",
        0xFF10B981.toInt() to "Green",
        0xFF14B8A6.toInt() to "Teal",
        0xFF06B6D4.toInt() to "Cyan"
    )
}

object DrawerPinnedItemKeys {
    const val APP_PREFIX = "app:"
    const val SHORTCUT_PREFIX = "shortcut:"

    fun forApp(appKey: String): String = "$APP_PREFIX$appKey"
    fun forShortcut(shortcutId: String): String = "$SHORTCUT_PREFIX$shortcutId"

    fun appKeyFrom(token: String): String? =
        if (token.startsWith(APP_PREFIX)) token.removePrefix(APP_PREFIX).takeIf { it.isNotBlank() } else null

    fun shortcutIdFrom(token: String): String? =
        if (token.startsWith(SHORTCUT_PREFIX)) token.removePrefix(SHORTCUT_PREFIX).takeIf { it.isNotBlank() } else null
}

object DrawerHiddenItemKeys {
    const val APP_PREFIX = "app:"
    const val FOLDER_PREFIX = "folder:"
    const val SHORTCUT_PREFIX = "shortcut:"
    const val CONTACT_PREFIX = "contact:"

    fun forApp(appKey: String): String = "$APP_PREFIX$appKey"
    fun forFolder(folderId: String): String = "$FOLDER_PREFIX$folderId"
    fun forShortcut(shortcutId: String): String = "$SHORTCUT_PREFIX$shortcutId"
    fun forContact(lookupKey: String): String = "$CONTACT_PREFIX$lookupKey"

    fun appKeyFrom(token: String): String? =
        if (token.startsWith(APP_PREFIX)) token.removePrefix(APP_PREFIX).takeIf { it.isNotBlank() } else null

    fun folderIdFrom(token: String): String? =
        if (token.startsWith(FOLDER_PREFIX)) token.removePrefix(FOLDER_PREFIX).takeIf { it.isNotBlank() } else null

    fun shortcutIdFrom(token: String): String? =
        if (token.startsWith(SHORTCUT_PREFIX)) token.removePrefix(SHORTCUT_PREFIX).takeIf { it.isNotBlank() } else null

    fun contactLookupKeyFrom(token: String): String? =
        if (token.startsWith(CONTACT_PREFIX)) token.removePrefix(CONTACT_PREFIX).takeIf { it.isNotBlank() } else null
}

enum class DrawerAzRailPosition(
    val storageKey: String,
    val label: String
) {
    OFF("off", "Off"),
    LEFT("left", "Left"),
    RIGHT("right", "Right"),
    PAD("pad", "Pad");

    companion object {
        fun fromStorageKey(key: String?): DrawerAzRailPosition {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: OFF
        }
    }
}

enum class DrawerAzPadPosition(
    val storageKey: String,
    val label: String
) {
    BOTTOM_LEFT("bottom_left", "Left"),
    BOTTOM_CENTER("bottom_center", "Center"),
    BOTTOM_RIGHT("bottom_right", "Right");

    companion object {
        fun fromStorageKey(key: String?): DrawerAzPadPosition {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: BOTTOM_CENTER
        }
    }
}

enum class DrawerFilterMode(
    val label: String
) {
    ALL("All"),
    FOLDERS("Folders"),
    ADDED("Added"),
    RECENTLY_UPDATED("Updated"),
    HIDDEN("Hidden")
}

enum class DrawerSortMode(
    val storageKey: String,
    val label: String
) {
    SMART("smart", "Smart"),
    NAME("name", "Name"),
    RECENTLY_INSTALLED("recently_installed", "Recently Installed"),
    RECENTLY_UPDATED("recently_updated", "Recently Updated");

    companion object {
        fun fromStorageKey(key: String?): DrawerSortMode {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: SMART
        }
    }
}

enum class DrawerScrollTopPosition(
    val storageKey: String,
    val label: String
) {
    OFF("off", "Off"),
    LEFT("left", "Left"),
    CENTER("center", "Center"),
    RIGHT("right", "Right");

    companion object {
        fun fromStorageKey(key: String?): DrawerScrollTopPosition {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: RIGHT
        }
    }
}

enum class DrawerScrollMode(
    val storageKey: String,
    val label: String
) {
    CONTINUOUS("continuous", "Smooth"),
    SNAP_ROW("snap_row", "Snap rows"),
    PAGED("paged", "Paged");

    companion object {
        fun fromStorageKey(key: String?): DrawerScrollMode {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: CONTINUOUS
        }
    }
}

enum class DrawerLayoutStyle(
    val storageKey: String,
    val label: String
) {
    ICON_GRID("icon_grid", "Icon grid"),
    COMPACT_CHIPS("compact_chips", "Compact chips");

    companion object {
        fun fromStorageKey(key: String?): DrawerLayoutStyle {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: ICON_GRID
        }
    }
}

@Immutable
data class CompactChipMetrics(
    val sizePercent: Int,
    val iconSizeDp: Float,
    val textSizeSp: Float,
    val hPadStartDp: Float,
    val hPadEndDp: Float,
    val vPadDp: Float,
    val iconLabelGapDp: Float,
    val chipSpacingDp: Float,
    val cornerRadiusDp: Float,
    val estimatedHeightDp: Float
)

object CompactChipConfig {
    const val DEFAULT_SIZE_PERCENT = 100
    const val MIN_SIZE_PERCENT = 75
    const val MAX_SIZE_PERCENT = 150
    const val SIZE_STEP_PERCENT = 5

    const val AUTO_COLUMNS = 0
    const val DEFAULT_COLUMNS = AUTO_COLUMNS
    const val MIN_COLUMNS = 1
    const val MAX_COLUMNS = 5

    const val DEFAULT_CORNER_RADIUS_DP = 12
    const val MIN_CORNER_RADIUS_DP = 0
    const val MAX_CORNER_RADIUS_DP = 24
    const val CORNER_RADIUS_STEP_DP = 2

    fun sanitizeSizePercent(percent: Int): Int =
        percent.coerceIn(MIN_SIZE_PERCENT, MAX_SIZE_PERCENT)

    fun sanitizeColumns(columns: Int): Int =
        if (columns <= AUTO_COLUMNS) AUTO_COLUMNS else columns.coerceIn(MIN_COLUMNS, MAX_COLUMNS)

    fun sanitizeCornerRadiusDp(radiusDp: Int): Int =
        radiusDp.coerceIn(MIN_CORNER_RADIUS_DP, MAX_CORNER_RADIUS_DP)

    fun metrics(
        sizePercent: Int,
        cornerRadiusDp: Int = DEFAULT_CORNER_RADIUS_DP
    ): CompactChipMetrics {
        val safe = sanitizeSizePercent(sizePercent)
        val safeRadius = sanitizeCornerRadiusDp(cornerRadiusDp).toFloat()
        val scale = safe / 100f
        val iconDp = 22f * scale
        val textSp = 12f * scale
        val vPadDp = 5f * scale
        return CompactChipMetrics(
            sizePercent = safe,
            iconSizeDp = iconDp,
            textSizeSp = textSp,
            hPadStartDp = 7f * scale,
            hPadEndDp = 10f * scale,
            vPadDp = vPadDp,
            iconLabelGapDp = 6f * scale,
            chipSpacingDp = (6f * scale).coerceIn(4f, 10f),
            cornerRadiusDp = safeRadius,
            estimatedHeightDp = maxOf(iconDp, textSp + 4f) + vPadDp * 2f + 2f
        )
    }
}

enum class DrawerSectionOption(
    val storageKey: String,
    val label: String
) {
    PINNED("pinned", "Pinned"),
    NEWLY_INSTALLED("newly_installed", "Newly Installed"),
    FOLDERS("folders", "Folders"),
    NOTIFICATIONS("notifications", "Notifications"),
    MOST_USED("most_used", "Most Used"),
    RECENT_SEARCHES("recent_searches", "Recently Used"),
    OTHER_APPS("other_apps", "Other Apps");

    companion object {
        val DEFAULT_ORDER: List<DrawerSectionOption> = listOf(
            PINNED,
            NEWLY_INSTALLED,
            FOLDERS,
            NOTIFICATIONS,
            MOST_USED,
            RECENT_SEARCHES,
            OTHER_APPS
        )

        fun fromStorageKeyOrNull(key: String?): DrawerSectionOption? {
            if (key.isNullOrBlank()) return null
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) }
        }

        fun sanitizeOrder(raw: List<DrawerSectionOption>?): List<DrawerSectionOption> {
            val result = LinkedHashSet<DrawerSectionOption>()
            raw?.forEach { result.add(it) }
            DEFAULT_ORDER.forEach { result.add(it) }
            return result.toList()
        }
    }
}

sealed interface RecentSearchItem {
    val id: String

    @Immutable
    data class App(val appKey: String) : RecentSearchItem {
        override val id: String get() = "app:$appKey"
    }

    @Immutable
    data class Shortcut(val shortcutId: String) : RecentSearchItem {
        override val id: String get() = "shortcut:$shortcutId"
    }

    @Immutable
    data class Folder(val folderId: String) : RecentSearchItem {
        override val id: String get() = "folder:$folderId"
    }

    @Immutable
    data class Contact(val lookupKey: String) : RecentSearchItem {
        override val id: String get() = "contact:$lookupKey"
    }
}

sealed interface MostUsedEntry {
    val usageKey: String

    @Immutable
    data class App(val appKey: String) : MostUsedEntry {
        override val usageKey: String get() = appKey
    }

    @Immutable
    data class Shortcut(val shortcutId: String) : MostUsedEntry {
        override val usageKey: String get() = MostUsedKeys.forShortcut(shortcutId)
    }

    @Immutable
    data class Contact(val contact: CachedContact) : MostUsedEntry {
        override val usageKey: String get() = MostUsedKeys.forContact(contact.lookupKey)
    }
}

@Immutable
data class HiddenFolderItemsInDrawer(
    val appKeys: Set<String> = emptySet(),
    val shortcutIds: Set<String> = emptySet(),
    val contactLookupKeys: Set<String> = emptySet(),
    val nestedFolderIds: Set<String> = emptySet()
)
