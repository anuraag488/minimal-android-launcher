package com.anu.launcher.model

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.pm.ShortcutInfo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.pow

object HomeGridConfig {
    const val SUBGRID_SCALE = 2 // 1 full grid cell = 2 sub-grid units (0.5-cell precision)

    const val DEFAULT_COLUMNS = 4
    const val MIN_COLUMNS = 3
    const val MAX_COLUMNS = 8

    const val DEFAULT_ROWS = 6
    const val MIN_ROWS = 4
    const val MAX_ROWS = 10

    const val DEFAULT_DRAWER_COLUMNS = 4
    const val MIN_DRAWER_COLUMNS = 3
    const val MAX_DRAWER_COLUMNS = 6

    const val MAX_PAGES = 8
    const val MAX_SCROLLABLE_ROWS = 40
    const val MAX_SCROLLABLE_SUB_ROWS = MAX_SCROLLABLE_ROWS * SUBGRID_SCALE

    fun formatSubSpan(subUnits: Int): String {
        val whole = subUnits / SUBGRID_SCALE
        val rem = subUnits % SUBGRID_SCALE
        return if (rem == 0) "$whole" else "$whole.5"
    }
}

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

enum class HomeGestureAction(
    val storageKey: String,
    val label: String,
    val launcherAction: LauncherActionType? = null
) {
    NONE("none", "Off", null),
    LOCK_SCREEN("lock_screen", "Lock Screen", LauncherActionType.LOCK_SCREEN),
    OPEN_DRAWER("open_drawer", "App Drawer", LauncherActionType.APP_DRAWER),
    OPEN_SEARCH("open_search", "Search", LauncherActionType.SEARCH),
    OPEN_SETTINGS("open_settings", "Settings", LauncherActionType.SETTINGS),
    PULL_NOTIFICATIONS("pull_notifications", "Pull Notification", LauncherActionType.PULL_NOTIFICATIONS),
    PULL_STATUS_BAR("pull_status_bar", "Pull Status Bar", LauncherActionType.PULL_STATUS_BAR),
    RECENTS("recents", "Recents", LauncherActionType.RECENTS),
    NOTIFICATIONS("notifications", "Notifications", LauncherActionType.NOTIFICATIONS),
    LAUNCH_APP("launch_app", "App", null),
    LAUNCH_SHORTCUT("launch_shortcut", "Shortcut", null);

    val needsAccessibility: Boolean
        get() = launcherAction?.needsAccessibility == true

    val needsNotificationAccess: Boolean
        get() = launcherAction?.needsNotificationAccess == true

    companion object {
        fun fromStorageKey(key: String?, default: HomeGestureAction): HomeGestureAction {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: default
        }
    }
}

enum class HomeGestureSlot(val label: String) {
    DOUBLE_TAP("Double-tap empty area"),
    SWIPE_UP("Swipe up on Home"),
    SWIPE_DOWN("Swipe down on Home")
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

    data class App(val appKey: String) : RecentSearchItem {
        override val id: String get() = "app:$appKey"
    }

    data class Shortcut(val shortcutId: String) : RecentSearchItem {
        override val id: String get() = "shortcut:$shortcutId"
    }

    data class Folder(val folderId: String) : RecentSearchItem {
        override val id: String get() = "folder:$folderId"
    }

    data class Contact(val lookupKey: String) : RecentSearchItem {
        override val id: String get() = "contact:$lookupKey"
    }
}

enum class ThemeModeOption(
    val storageKey: String,
    val label: String
) {
    DARK("dark", "Dark"),
    AMOLED("amoled", "AMOLED"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System"),
    WALLPAPER("wallpaper", "Wallpaper"),
    TRANSPARENT("transparent", "Transparent");

    companion object {
        fun fromStorageKey(key: String?): ThemeModeOption {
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
    AUTO("auto", "Auto", null, null),
    WALLPAPER("wallpaper", "Wallpaper", null, null),
    COBALT("cobalt", "Cobalt", 0xFF6EA8FF.toInt(), 0xFF2563EB.toInt()),
    TEAL("teal", "Teal", 0xFF45D9C4.toInt(), 0xFF0D8B7B.toInt()),
    SAGE("sage", "Sage", 0xFF7AD69E.toInt(), 0xFF2F7D57.toInt()),
    AMBER("amber", "Amber", 0xFFF6BD52.toInt(), 0xFFC2780A.toInt()),
    TERRACOTTA("terracotta", "Terracotta", 0xFFE8916D.toInt(), 0xFFB85432.toInt()),
    ROSE("rose", "Rose", 0xFFF47B9A.toInt(), 0xFFC93561.toInt()),
    VIOLET("violet", "Violet", 0xFFB095FF.toInt(), 0xFF6D4AFF.toInt()),
    MONO("mono", "Mono", 0xFFE6EAF2.toInt(), 0xFF1A202C.toInt());

    companion object {
        fun fromStorageKey(key: String?): ThemeAccentOption {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: AUTO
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
}


enum class WallpaperThemeVariant(
    val storageKey: String,
    val label: String
) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    AMOLED("amoled", "AMOLED");

    companion object {
        fun fromStorageKey(key: String?): WallpaperThemeVariant {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: SYSTEM
        }
    }
}

enum class WallpaperColorSource(
    val storageKey: String,
    val label: String
) {
    DIRECT("direct", "Direct Wallpaper"),
    MATERIAL_YOU("material_you", "Material You");

    companion object {
        fun fromStorageKey(key: String?): WallpaperColorSource {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: DIRECT
        }
    }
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

enum class NotificationSwipeAction(
    val storageKey: String,
    val label: String
) {
    OFF("off", "Off"),
    DISMISS("dismiss", "Dismiss"),
    SNOOZE("snooze", "Snooze");

    companion object {
        fun fromStorageKey(key: String?, fallback: NotificationSwipeAction): NotificationSwipeAction {
            if (key.isNullOrBlank()) return fallback
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: fallback
        }
    }
}

object NotificationWidgetConfig {
    const val DEFAULT_CORNER_RADIUS_DP = 20
    const val MIN_CORNER_RADIUS_DP = 0
    const val MAX_CORNER_RADIUS_DP = 32
    const val CORNER_RADIUS_STEP_DP = 2

    const val DEFAULT_SNOOZE_MINUTES = 30
    const val MIN_SNOOZE_MINUTES = 5
    const val MAX_SNOOZE_MINUTES = 240
    val SNOOZE_PRESETS_MINUTES = listOf(15, 30, 60, 120)

    const val DEFAULT_TEXT_SCALE_PERCENT = 100
    const val MIN_TEXT_SCALE_PERCENT = 80
    const val MAX_TEXT_SCALE_PERCENT = 130
    const val TEXT_SCALE_STEP_PERCENT = 5

    const val DEFAULT_ELEMENT_TEXT_SCALE_PERCENT = 100
    const val MIN_ELEMENT_TEXT_SCALE_PERCENT = 70
    const val MAX_ELEMENT_TEXT_SCALE_PERCENT = 150
    const val ELEMENT_TEXT_SCALE_STEP_PERCENT = 5

    const val DEFAULT_IMAGE_SCALE_PERCENT = 100
    const val MIN_IMAGE_SCALE_PERCENT = 40
    const val MAX_IMAGE_SCALE_PERCENT = 160
    const val IMAGE_SCALE_STEP_PERCENT = 10
    const val MIN_APP_ICON_SCALE_PERCENT = 60
    const val MAX_APP_ICON_SCALE_PERCENT = 160

    const val DEFAULT_CONTROL_BUTTON_SCALE_PERCENT = 100
    const val MIN_CONTROL_BUTTON_SCALE_PERCENT = 60
    const val MAX_CONTROL_BUTTON_SCALE_PERCENT = 140
    const val CONTROL_BUTTON_SCALE_STEP_PERCENT = 5

    const val DEFAULT_ACTION_BUTTON_SCALE_PERCENT = 100
    const val MIN_ACTION_BUTTON_SCALE_PERCENT = 65
    const val MAX_ACTION_BUTTON_SCALE_PERCENT = 140
    const val ACTION_BUTTON_SCALE_STEP_PERCENT = 5

    const val DEFAULT_ITEM_SPACING_DP = 6
    const val MIN_ITEM_SPACING_DP = 2
    const val MAX_ITEM_SPACING_DP = 14
    const val ITEM_SPACING_STEP_DP = 2

    const val DEFAULT_CONTAINER_SPACING_DP = 6
    const val MIN_CONTAINER_SPACING_DP = 0
    const val MAX_CONTAINER_SPACING_DP = 16
    const val CONTAINER_SPACING_STEP_DP = 2

    const val DEFAULT_CARD_PADDING_DP = 8
    const val MIN_CARD_PADDING_DP = 0
    const val MAX_CARD_PADDING_DP = 16
    const val CARD_PADDING_STEP_DP = 2

    const val DEFAULT_MAX_VISIBLE_COUNT = 0
    const val MIN_MAX_VISIBLE_COUNT = 0
    const val MAX_MAX_VISIBLE_COUNT = 20

    const val DEFAULT_HISTORY_LIMIT = 100
    const val MIN_HISTORY_LIMIT = 20
    const val MAX_HISTORY_LIMIT = 500
    const val HISTORY_LIMIT_STEP = 20

    const val DEFAULT_SMART_HUB_DRAWER_HEIGHT_DP = 280
    const val MIN_SMART_HUB_DRAWER_HEIGHT_DP = 180
    const val MAX_SMART_HUB_DRAWER_HEIGHT_DP = 520
    const val SMART_HUB_DRAWER_HEIGHT_STEP_DP = 20

    fun formatSnoozeLabel(minutes: Int): String = when {
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0 -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}

enum class WeatherProviderOption(
    val storageKey: String,
    val label: String
) {
    GOOGLE("google", "Google Weather"),
    OPEN_WEATHER_MAP("openweathermap", "OpenWeatherMap");

    companion object {
        fun fromStorageKey(key: String?): WeatherProviderOption {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: GOOGLE
        }
    }
}

object WeatherConfig {
    const val DEFAULT_UPDATE_INTERVAL_MINUTES = 60
    const val MIN_UPDATE_INTERVAL_MINUTES = 15
    const val MAX_UPDATE_INTERVAL_MINUTES = 360
    val PRESET_INTERVALS_MINUTES = listOf(15, 30, 60, 120, 180, 360)

    fun formatIntervalLabel(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} hr"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}

enum class NotificationTextMatchMode(
    val storageKey: String,
    val label: String
) {
    IGNORE("ignore", "Any"),
    CONTAINS("contains", "Contains"),
    STARTS_WITH("starts_with", "Starts with"),
    REGEX("regex", "Regex");

    companion object {
        fun fromStorageKey(key: String?): NotificationTextMatchMode {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: IGNORE
        }
    }
}

enum class NotificationFlagFilter(
    val storageKey: String,
    val label: String
) {
    ANY("any", "Any"),
    ONGOING_ONLY("ongoing", "Ongoing"),
    NON_ONGOING_ONLY("non_ongoing", "Non-ongoing"),
    MEDIA_ONLY("media", "Media"),
    NON_MEDIA_ONLY("non_media", "Non-media");

    companion object {
        fun fromStorageKey(key: String?): NotificationFlagFilter {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: ANY
        }
    }
}

enum class NotificationCategoryFilter(
    val storageKey: String,
    val label: String,
    val androidCategory: String?
) {
    ANY("any", "Any", null),
    MESSAGE("msg", "Message", "msg"),
    CALL("call", "Call", "call"),
    EMAIL("email", "Email", "email"),
    SOCIAL("social", "Social", "social"),
    ALARM("alarm", "Alarm", "alarm"),
    REMINDER("reminder", "Reminder", "reminder"),
    EVENT("event", "Event", "event"),
    PROMO("promo", "Promo", "promo"),
    RECOMMENDATION("recommendation", "Recommendation", "recommendation"),
    TRANSPORT("transport", "Media / Transport", "transport"),
    PROGRESS("progress", "Progress", "progress"),
    SERVICE("service", "Service", "service"),
    STATUS("status", "Status", "status"),
    SYSTEM("sys", "System", "sys"),
    NAVIGATION("navigation", "Navigation", "navigation"),
    ERROR("err", "Error", "err"),
    UNCATEGORIZED("none", "Uncategorized", "");

    fun matchesCategory(notificationCategory: String?): Boolean = when (this) {
        ANY -> true
        UNCATEGORIZED -> notificationCategory.isNullOrBlank()
        else -> !notificationCategory.isNullOrBlank() &&
            notificationCategory.equals(androidCategory, ignoreCase = true)
    }

    companion object {
        fun fromStorageKey(key: String?): NotificationCategoryFilter {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: ANY
        }

        fun fromNotificationCategory(category: String?): NotificationCategoryFilter {
            val trimmed = category?.trim().orEmpty()
            if (trimmed.isEmpty()) return UNCATEGORIZED
            return entries.firstOrNull {
                it != ANY && it != UNCATEGORIZED && trimmed.equals(it.androidCategory, ignoreCase = true)
            } ?: ANY
        }
    }
}

enum class NotificationCardContainerSource(
    val storageKey: String,
    val label: String
) {
    PINNED("pinned", "Pinned"),
    MOST_USED("most_used", "Most Used"),
    RECENT_SEARCHES("recent_searches", "Recently Used"),
    FOLDERS("folders", "Folders"),
    FOLDER_CONTENTS("folder_contents", "Folder contents"),
    NOTIFICATIONS("notifications", "Notified Apps"),
    NEWLY_INSTALLED("newly_installed", "Newly Installed"),
    MANUAL("manual", "Manual picks");

    companion object {
        fun fromStorageKeyOrNull(key: String?): NotificationCardContainerSource? {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) }
        }
    }
}

enum class NotificationCardContainerStyle(
    val storageKey: String,
    val label: String
) {
    GRID("grid", "Grid rows"),
    HORIZONTAL_ROW("horizontal_row", "Horizontal strip"),
    CHIPS("chips", "Compact chips");

    companion object {
        fun fromStorageKey(key: String?): NotificationCardContainerStyle {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: GRID
        }
    }
}

enum class NotificationCardContainerSortMode(
    val storageKey: String,
    val label: String
) {
    SOURCE_ORDER("source", "Default"),
    NAME_ASC("name_asc", "A–Z"),
    NAME_DESC("name_desc", "Z–A"),
    MOST_USED("most_used", "Most Used"),
    CUSTOM("custom", "Custom");

    companion object {
        fun fromStorageKey(key: String?): NotificationCardContainerSortMode {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: SOURCE_ORDER
        }
    }
}

enum class NotificationCardSearchPosition(
    val storageKey: String,
    val label: String
) {
    OFF("off", "Off"),
    BOTTOM_LEFT("bottom_left", "Bottom left"),
    BOTTOM_CENTER("bottom_center", "Bottom center"),
    BOTTOM_RIGHT("bottom_right", "Bottom right");

    companion object {
        fun fromStorageKey(key: String?): NotificationCardSearchPosition {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: OFF
        }
    }
}

enum class FloatingSearchGestureAction(
    val storageKey: String,
    val label: String,
    val shortLabel: String
) {
    OFF("off", "Off", "Off"),
    OPEN_SEARCH("open_search", "Open Search", "Search"),
    OPEN_DRAWER("open_drawer", "Open App Drawer", "Drawer"),
    OPEN_AZ_PAD("open_az_pad", "Open A–Z Pad", "A–Z Pad"),
    EXPAND_ACTIONS("expand_actions", "Expand Sort / Filter / Menu", "Actions"),
    LOCK_SCREEN("lock_screen", "Lock Screen", "Lock");

    companion object {
        fun fromStorageKey(
            key: String?,
            fallback: FloatingSearchGestureAction
        ): FloatingSearchGestureAction {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: fallback
        }
    }
}

enum class FloatingSearchExtraButton(
    val storageKey: String,
    val label: String
) {
    SORT("sort", "Sort"),
    FILTER("filter", "Filter"),
    MENU("menu", "3-Dot Menu");

    companion object {
        val DEFAULT_ORDER: List<FloatingSearchExtraButton> = listOf(SORT, FILTER, MENU)

        fun fromStorageKey(key: String?): FloatingSearchExtraButton? {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) }
        }

        fun sanitizeOrder(raw: List<FloatingSearchExtraButton>): List<FloatingSearchExtraButton> {
            val distinct = raw.distinct()
            return distinct + DEFAULT_ORDER.filterNot { it in distinct }
        }
    }
}

object NotificationCardContainerConfig {
    const val MIN_COLUMNS = 3
    const val MAX_COLUMNS = 7
    const val DEFAULT_COLUMNS = 5
    const val MIN_MAX_ITEMS = 0
    const val MAX_MAX_ITEMS = 30
    const val DEFAULT_MAX_ITEMS = 10

    fun buildBalancedSourceSplit(
        sources: List<NotificationCardContainerSource>,
        totalMax: Int
    ): Map<NotificationCardContainerSource, Int> {
        if (sources.size < 2) return emptyMap()
        if (totalMax <= 0) {
            return LinkedHashMap<NotificationCardContainerSource, Int>(sources.size).apply {
                sources.forEach { put(it, 5) }
            }
        }
        val base = totalMax / sources.size
        val rem = totalMax % sources.size
        return LinkedHashMap<NotificationCardContainerSource, Int>(sources.size).apply {
            sources.forEachIndexed { idx, src ->
                put(src, base + if (idx < rem) 1 else 0)
            }
        }
    }

    fun rescaleSourceSplitToTotal(
        sources: List<NotificationCardContainerSource>,
        current: Map<NotificationCardContainerSource, Int>,
        newTotal: Int
    ): Map<NotificationCardContainerSource, Int> {
        if (sources.size < 2 || newTotal <= 0) return emptyMap()
        val activeValues = sources.map { (current[it] ?: 0).coerceAtLeast(0) }
        val oldSum = activeValues.sum()
        if (oldSum <= 0) return buildBalancedSourceSplit(sources, newTotal)
        val raw = activeValues.map { it.toDouble() * newTotal.toDouble() / oldSum.toDouble() }
        val floored = raw.map { it.toInt() }.toMutableList()
        var remaining = newTotal - floored.sum()
        val orderByFrac = raw.indices.sortedByDescending { raw[it] - floored[it] }
        var k = 0
        while (remaining > 0 && orderByFrac.isNotEmpty()) {
            floored[orderByFrac[k % orderByFrac.size]] += 1
            remaining--
            k++
        }
        return LinkedHashMap<NotificationCardContainerSource, Int>(sources.size).apply {
            sources.forEachIndexed { idx, src -> put(src, floored[idx]) }
        }
    }

    fun syncSourceSplitForSources(
        nextSources: List<NotificationCardContainerSource>,
        current: Map<NotificationCardContainerSource, Int>,
        totalMax: Int
    ): Map<NotificationCardContainerSource, Int> {
        if (nextSources.size < 2 || current.isEmpty()) return emptyMap()
        if (totalMax <= 0) {
            return LinkedHashMap<NotificationCardContainerSource, Int>(nextSources.size).apply {
                nextSources.forEach { src ->
                    put(src, (current[src] ?: 5).coerceIn(0, MAX_MAX_ITEMS))
                }
            }
        }
        val seed = LinkedHashMap<NotificationCardContainerSource, Int>(nextSources.size).apply {
            val fairNewShare = (totalMax / nextSources.size).coerceAtLeast(1)
            nextSources.forEach { src ->
                put(src, (current[src] ?: fairNewShare).coerceAtLeast(0))
            }
        }
        return rescaleSourceSplitToTotal(nextSources, seed, totalMax)
    }

    fun adjustLinkedSourceQuota(
        sources: List<NotificationCardContainerSource>,
        current: Map<NotificationCardContainerSource, Int>,
        changedSource: NotificationCardContainerSource,
        requestedValue: Int,
        totalMax: Int
    ): Map<NotificationCardContainerSource, Int> {
        if (sources.size < 2) return emptyMap()
        if (totalMax <= 0) {
            return LinkedHashMap<NotificationCardContainerSource, Int>(sources.size).apply {
                sources.forEach { src ->
                    val v = if (src == changedSource) requestedValue else (current[src] ?: 0)
                    put(src, v.coerceIn(0, MAX_MAX_ITEMS))
                }
            }
        }
        val normalized = if (sources.sumOf { (current[it] ?: 0).coerceAtLeast(0) } == totalMax) {
            LinkedHashMap<NotificationCardContainerSource, Int>(sources.size).apply {
                sources.forEach { put(it, (current[it] ?: 0).coerceAtLeast(0)) }
            }
        } else {
            LinkedHashMap(rescaleSourceSplitToTotal(sources, current, totalMax))
        }
        val targetVal = requestedValue.coerceIn(0, totalMax)
        val oldVal = normalized[changedSource] ?: 0
        var delta = targetVal - oldVal
        if (delta == 0) return normalized
        normalized[changedSource] = targetVal

        val changedIdx = sources.indexOf(changedSource).coerceAtLeast(0)
        val others = (1 until sources.size).map { offset -> sources[(changedIdx + offset) % sources.size] }
        if (delta > 0) {
            var guard = 0
            while (delta > 0 && guard < totalMax + sources.size) {
                var reduced = false
                for (other in others) {
                    if (delta <= 0) break
                    val cur = normalized[other] ?: 0
                    if (cur > 0) {
                        normalized[other] = cur - 1
                        delta--
                        reduced = true
                    }
                }
                if (!reduced) break
                guard++
            }
        } else {
            var toAdd = -delta
            var idx = 0
            while (toAdd > 0 && others.isNotEmpty()) {
                val other = others[idx % others.size]
                normalized[other] = (normalized[other] ?: 0) + 1
                toAdd--
                idx++
            }
        }
        return normalized
    }
}

data class NotificationCardItemContainer(
    val id: String,
    val title: String,
    val enabled: Boolean = true,
    val sources: List<NotificationCardContainerSource> = listOf(NotificationCardContainerSource.PINNED),
    val style: NotificationCardContainerStyle = NotificationCardContainerStyle.GRID,
    val columns: Int = NotificationCardContainerConfig.DEFAULT_COLUMNS,
    val maxItems: Int = NotificationCardContainerConfig.DEFAULT_MAX_ITEMS,
    val showHeader: Boolean = true,
    val manualItemTokens: List<String> = emptyList(),
    val sortMode: NotificationCardContainerSortMode = NotificationCardContainerSortMode.SOURCE_ORDER,
    val customItemOrder: List<String> = emptyList(),
    val excludeShownAbove: Boolean = false,
    val excludedContainerIds: List<String> = emptyList(),
    val excludedSources: List<NotificationCardContainerSource> = emptyList(),
    val excludeHomeApps: Boolean = false,
    val excludeFolderItems: Boolean = false,
    val excludedItemTokens: List<String> = emptyList(),
    val chipSizePercent: Int? = null,
    val chipColumns: Int = CompactChipConfig.DEFAULT_COLUMNS,
    val sourceMaxItems: Map<NotificationCardContainerSource, Int> = emptyMap(),
    val sourceFolderIds: List<String> = emptyList(),
    val autoCollapse: Boolean = false,
    val pinnedAtTop: Boolean = false,
    val includeApps: Boolean = true,
    val includeShortcuts: Boolean = true,
    val includeContacts: Boolean = true,
    val includeFolders: Boolean = true
) {
    val hasAnyExclusion: Boolean
        get() = excludeShownAbove ||
            excludedContainerIds.isNotEmpty() ||
            excludedSources.isNotEmpty() ||
            excludeHomeApps ||
            excludeFolderItems ||
            excludedItemTokens.isNotEmpty()

    val hasTypeFilter: Boolean
        get() = !includeApps || !includeShortcuts || !includeContacts || !includeFolders
}

object SmartHubSectionKeys {
    const val WEATHER_CALENDAR = "builtin:weather_calendar"
    const val NOTIFICATIONS = "builtin:notifications"
    const val APP_DRAWER = "builtin:app_drawer"
    const val CONTAINER_PREFIX = "container:"
    const val WIDGET_PREFIX = "widget:"

    fun forContainer(id: String): String = "$CONTAINER_PREFIX$id"
    fun forWidget(id: String): String = "$WIDGET_PREFIX$id"

    fun containerIdFrom(token: String): String? =
        if (token.startsWith(CONTAINER_PREFIX)) token.removePrefix(CONTAINER_PREFIX).takeIf { it.isNotBlank() } else null

    fun widgetIdFrom(token: String): String? =
        if (token.startsWith(WIDGET_PREFIX)) token.removePrefix(WIDGET_PREFIX).takeIf { it.isNotBlank() } else null

    fun sanitizeOrder(
        rawOrder: List<String>,
        containerIds: List<String>,
        widgetIds: List<String>
    ): List<String> {
        val validContainers = containerIds.toSet()
        val validWidgets = widgetIds.toSet()
        val result = LinkedHashSet<String>()
        rawOrder.forEach { token ->
            when {
                token == WEATHER_CALENDAR -> result.add(token)
                token == NOTIFICATIONS -> result.add(token)
                token == APP_DRAWER -> result.add(token)
                containerIdFrom(token)?.let { it in validContainers } == true -> result.add(token)
                widgetIdFrom(token)?.let { it in validWidgets } == true -> result.add(token)
            }
        }
        result.add(WEATHER_CALENDAR)
        result.add(NOTIFICATIONS)
        result.add(APP_DRAWER)
        containerIds.forEach { result.add(forContainer(it)) }
        widgetIds.forEach { result.add(forWidget(it)) }
        return result.toList()
    }
}

object SmartHubCanvasConfig {
    const val SUBGRID_SCALE = HomeGridConfig.SUBGRID_SCALE // 2 sub-units per full grid cell (0.5-cell precision)

    const val DEFAULT_COLUMNS = 4
    const val MIN_COLUMNS = 3
    const val MAX_COLUMNS = 6

    const val DEFAULT_ROWS = 4
    const val MIN_ROWS = 2
    const val MAX_ROWS = 12

    const val DEFAULT_CELL_HEIGHT_DP = 76
    const val MIN_WIDGET_SUB_SPAN = SUBGRID_SCALE
}

data class SmartHubCanvasIconItem(
    val id: String,
    val token: String,
    val col: Int = 0,
    val row: Int = 0,
    val colSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE,
    val rowSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE
) {
    fun gridRect(): GridRect = GridRect(col = col, row = row, colSpan = colSpan, rowSpan = rowSpan)
}

data class SmartHubWidgetSlot(
    val id: String,
    val label: String,
    val appWidgetId: Int,
    val providerComponent: String? = null,
    val removePadding: Boolean? = null,
    val col: Int = 0,
    val row: Int = 0,
    val colSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE * 2,
    val rowSpan: Int = SmartHubCanvasConfig.SUBGRID_SCALE * 2
) {
    fun gridRect(): GridRect = GridRect(col = col, row = row, colSpan = colSpan, rowSpan = rowSpan)
}

data class SmartHubWidget(
    val id: String,
    val title: String,
    val slots: List<SmartHubWidgetSlot> = emptyList(),
    val removePadding: Boolean? = null,
    val enabled: Boolean = true,
    val showHeader: Boolean = true,
    val autoCollapse: Boolean = false,
    val pinnedAtTop: Boolean = false,
    val dynamicCanvasHeight: Boolean = true,
    val gridColumns: Int = SmartHubCanvasConfig.DEFAULT_COLUMNS,
    val gridRows: Int = SmartHubCanvasConfig.DEFAULT_ROWS,
    val canvasIcons: List<SmartHubCanvasIconItem> = emptyList()
) {
    val subColumns: Int
        get() = gridColumns.coerceIn(SmartHubCanvasConfig.MIN_COLUMNS, SmartHubCanvasConfig.MAX_COLUMNS) *
            SmartHubCanvasConfig.SUBGRID_SCALE

    val subRows: Int
        get() = gridRows.coerceIn(SmartHubCanvasConfig.MIN_ROWS, SmartHubCanvasConfig.MAX_ROWS) *
            SmartHubCanvasConfig.SUBGRID_SCALE

    val occupiedSubRows: Int
        get() = (slots.map { it.row + it.rowSpan } + canvasIcons.map { it.row + it.rowSpan }).maxOrNull() ?: 0
}

object NotificationRuleDefaults {
    const val DEFAULT_HIGHLIGHT_COLOR_ARGB: Int = 0xFFF59E0B.toInt()
    const val DEFAULT_SNOOZE_MINUTES: Int = 15
    const val MIN_SNOOZE_MINUTES: Int = 5
    const val MAX_SNOOZE_MINUTES: Int = 240
}

data class NotificationRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    // Match conditions
    val packageNames: List<String> = emptyList(),
    val appLabels: List<String> = emptyList(),
    val titleMatchMode: NotificationTextMatchMode = NotificationTextMatchMode.IGNORE,
    val titlePattern: String = "",
    val textMatchMode: NotificationTextMatchMode = NotificationTextMatchMode.IGNORE,
    val textPattern: String = "",
    val flagFilter: NotificationFlagFilter = NotificationFlagFilter.ANY,
    val categoryFilter: NotificationCategoryFilter = NotificationCategoryFilter.ANY,
    val timeWindowEnabled: Boolean = false,
    val startMinuteOfDay: Int = 9 * 60,
    val endMinuteOfDay: Int = 18 * 60,
    // Combinable actions
    val actionIncludeInCard: Boolean = false,
    val actionPinToTop: Boolean = false,
    val actionHighlight: Boolean = false,
    val highlightColorArgb: Int = NotificationRuleDefaults.DEFAULT_HIGHLIGHT_COLOR_ARGB,
    val actionAutoCopyOtp: Boolean = false,
    val actionAutoTap: Boolean = false,
    val autoTapActionQuery: String = "",
    val actionSnooze: Boolean = false,
    val snoozeDurationMinutes: Int = NotificationRuleDefaults.DEFAULT_SNOOZE_MINUTES,
    val actionAutoDismiss: Boolean = false,
    val actionSkipHistory: Boolean = false
) {
    val effectivePackageNames: List<String>
        get() = packageNames.filter { it.isNotBlank() }.distinct()

    val effectiveAppLabels: List<String>
        get() = appLabels.filter { it.isNotBlank() }.ifEmpty { effectivePackageNames }

    val hasAnyCondition: Boolean
        get() = effectivePackageNames.isNotEmpty() ||
            (titleMatchMode != NotificationTextMatchMode.IGNORE && titlePattern.isNotBlank()) ||
            (textMatchMode != NotificationTextMatchMode.IGNORE && textPattern.isNotBlank()) ||
            flagFilter != NotificationFlagFilter.ANY ||
            categoryFilter != NotificationCategoryFilter.ANY ||
            timeWindowEnabled

    val hasAnyAction: Boolean
        get() = actionIncludeInCard ||
            actionPinToTop ||
            actionHighlight ||
            actionAutoCopyOtp ||
            (actionAutoTap && autoTapActionQuery.isNotBlank()) ||
            actionSnooze ||
            actionAutoDismiss ||
            actionSkipHistory
}

object CalendarWidgetConfig {
    const val DEFAULT_EVENT_COUNT = 4
    const val MIN_EVENT_COUNT = 3
    const val MAX_EVENT_COUNT = 8
}

data class GridCell(
    val col: Int,
    val row: Int
)

/**
 * Rectangle in sub-grid units (1 full cell = [HomeGridConfig.SUBGRID_SCALE] units).
 */
data class GridRect(
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int
) {
    fun overlaps(other: GridRect): Boolean {
        return col < other.col + other.colSpan &&
            col + colSpan > other.col &&
            row < other.row + other.rowSpan &&
            row + rowSpan > other.row
    }

    fun isWithinGrid(subColumns: Int, subRows: Int): Boolean {
        return col >= 0 && row >= 0 && colSpan >= 1 && rowSpan >= 1 &&
            col + colSpan <= subColumns && row + rowSpan <= subRows
    }
}

/**
 * Shared matching & ranking utilities for searching apps by display label or Android packageName
 * (e.g., typing "twitter" finds X via com.twitter.android) and word-boundary matching in the A–Z rail.
 */
object AppSearchMatcher {
    private val COMMON_PACKAGE_ROOTS = setOf(
        "com", "org", "net", "io", "co", "in", "me", "dev", "app", "edu", "gov",
        "uk", "de", "jp", "cn", "ru", "fr", "eu", "au", "ca", "br", "tv", "gg",
        "ai", "xyz", "info", "biz"
    )

    fun hasWordStartingWith(text: String, query: String): Boolean {
        val trimmed = text.trimStart()
        if (query.isEmpty() || trimmed.length <= query.length) return false
        for (i in 1..(trimmed.length - query.length)) {
            val prev = trimmed[i - 1]
            val ch = trimmed[i]
            val isBoundary = !prev.isLetterOrDigit() || (ch.isUpperCase() && prev.isLowerCase())
            if (isBoundary && trimmed.regionMatches(i, query, 0, query.length, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun hasWordStartingWithChar(text: String, targetUpper: Char): Boolean {
        val trimmed = text.trimStart()
        for (i in 1 until trimmed.length) {
            val ch = trimmed[i]
            if (ch.uppercaseChar() != targetUpper) continue
            val prev = trimmed[i - 1]
            val isBoundary = !prev.isLetterOrDigit() || (ch.isUpperCase() && prev.isLowerCase())
            if (isBoundary) return true
        }
        return false
    }

    /**
     * Returns 0 for a prefix match on a meaningful package segment (or dotted package prefix),
     * 1 for a substring match, or -1 if no match.
     * Skips generic leading reverse-DNS roots (com/org/net/...) unless the query contains '.'
     * so typing "com" or a single letter doesn't flood results with unrelated apps.
     */
    fun packageMatchRank(packageName: String, query: String): Int {
        val q = query.trim()
        if (q.isEmpty() || packageName.isBlank()) return -1
        if (q.contains('.')) {
            return when {
                packageName.startsWith(q, ignoreCase = true) -> 0
                packageName.contains(q, ignoreCase = true) -> 1
                else -> -1
            }
        }
        if (q.length < 2) return -1
        val segments = packageName.split('.')
        val startIdx = if (segments.size > 1 && segments[0].lowercase() in COMMON_PACKAGE_ROOTS) 1 else 0
        var hasContains = false
        for (i in startIdx until segments.size) {
            val seg = segments[i]
            if (seg.startsWith(q, ignoreCase = true)) return 0
            if (seg.contains(q, ignoreCase = true)) hasContains = true
        }
        return if (hasContains) 1 else -1
    }

    /**
     * Extracts word-start initials from [text], honoring non-alphanumeric separators and camelCase
     * transitions (e.g. "HDFC Bank App" -> "hba", "Where is My Train" -> "wimt", "MyPortfolio" -> "mp").
     */
    private fun wordInitialsLower(text: String): String {
        val trimmed = text.trimStart()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder()
        for (i in trimmed.indices) {
            val ch = trimmed[i]
            if (!ch.isLetterOrDigit()) continue
            val isStart = if (i == 0) {
                true
            } else {
                val prev = trimmed[i - 1]
                !prev.isLetterOrDigit() || (ch.isUpperCase() && prev.isLowerCase())
            }
            if (isStart) sb.append(ch.lowercaseChar())
        }
        return sb.toString()
    }

    /**
     * Acronym match on word initials (query length >= 2, alphanumeric only):
     * 0 = initials start with query (e.g. "hb" -> "HDFC Bank", "wimt" -> "Where is My Train")
     * 1 = query is an ordered subsequence of initials (e.g. "wm" -> "Where is My Train")
     * -1 = no acronym match
     */
    fun acronymMatchRank(label: String, query: String): Int {
        val q = query.trim().lowercase()
        if (q.length < 2 || q.any { !it.isLetterOrDigit() }) return -1
        val initials = wordInitialsLower(label)
        if (initials.length < q.length) return -1
        if (initials.startsWith(q)) return 0
        var qi = 0
        for (ch in initials) {
            if (ch == q[qi]) {
                qi++
                if (qi == q.length) return 1
            }
        }
        return -1
    }

    /**
     * Ordered fuzzy subsequence match anchored to a word boundary for the first query character
     * (e.g. "trmx" -> "Termux", "gpy" -> "GPay", "ffx" -> "Firefox", "wsp" -> "WhatsApp").
     */
    fun fuzzySubsequenceMatch(label: String, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.length < 2 || q.any { it.isWhitespace() }) return false
        val trimmed = label.trimStart()
        if (trimmed.length < q.length) return false
        val lower = trimmed.lowercase()
        val firstChar = q[0]
        // Try starting from any word boundary (including index 0) where firstChar matches
        for (start in lower.indices) {
            if (lower[start] != firstChar) continue
            val isBoundary = start == 0 ||
                !trimmed[start - 1].isLetterOrDigit() ||
                (trimmed[start].isUpperCase() && trimmed[start - 1].isLowerCase())
            if (!isBoundary) continue
            var qi = 1
            var lastIdx = start
            for (i in (start + 1) until lower.length) {
                if (lower[i] == q[qi]) {
                    qi++
                    lastIdx = i
                    if (qi == q.length) {
                        // Keep fuzzy span reasonably tight so short queries don't produce noisy matches
                        val span = lastIdx - start + 1
                        val maxSpan = maxOf(q.length * 4, q.length + 6)
                        if (span <= maxSpan) return true
                        break
                    }
                }
            }
        }
        return false
    }

    /**
     * Unified search relevance tier (lower is better, -1 means no match):
     * 0 = label starts with query
     * 1 = a word in label starts with query
     * 2 = label contains query
     * 3 = word-initial acronym prefix match (e.g. "hb" -> "HDFC Bank")
     * 4 = word-initial acronym subsequence match (e.g. "wm" -> "Where is My Train")
     * 5 = packageName segment starts with query (e.g. "twitter" -> com.twitter.android)
     * 6 = packageName segment contains query
     * 7 = word-anchored fuzzy subsequence match (e.g. "trmx" -> "Termux", "gpy" -> "GPay")
     */
    fun t9DigitForChar(ch: Char): Char? = when (ch.lowercaseChar()) {
        'a', 'b', 'c' -> '2'
        'd', 'e', 'f' -> '3'
        'g', 'h', 'i' -> '4'
        'j', 'k', 'l' -> '5'
        'm', 'n', 'o' -> '6'
        'p', 'q', 'r', 's' -> '7'
        't', 'u', 'v' -> '8'
        'w', 'x', 'y', 'z' -> '9'
        in '0'..'9' -> ch
        else -> null
    }

    private val T9_WHITESPACE_REGEX = Regex("\\s+")

    fun isT9DigitQuery(query: String): Boolean {
        val q = query.trim()
        return q.isNotEmpty() &&
            q.all { it in '0'..'9' || it.isWhitespace() } &&
            q.any { it in '2'..'9' }
    }

    /**
     * T9 keypad match against [label] and [packageName] for digit queries (2-9, 0-9, spaces):
     * 1 = T9 prefix of label or ordered multi-word T9 prefix (e.g. "942" -> "WhatsApp", "43 22" -> "HDFC Bank")
     * 2 = T9 prefix of any word inside label (e.g. "226" -> "HDFC Bank")
     * 3 = T9 prefix of word initials (e.g. "42" -> "HDFC Bank")
     * 4 = T9 substring inside label (query length >= 2)
     * 6 = T9 prefix of a meaningful package segment (query length >= 3)
     */
    fun t9MatchRank(label: String, packageName: String, query: String): Int {
        val q = query.trim()
        if (!isT9DigitQuery(q)) return -1
        val tokens = q.split(T9_WHITESPACE_REGEX).filter { it.isNotEmpty() }
        val compactQuery = tokens.joinToString("")
        val trimmed = label.trimStart()
        if (trimmed.isNotEmpty()) {
            val compact = StringBuilder(trimmed.length)
            val wordStarts = ArrayList<Int>(4)
            val wordDigits = ArrayList<String>(4)
            val currentWord = StringBuilder()
            val initials = StringBuilder(6)
            for (i in trimmed.indices) {
                val ch = trimmed[i]
                val digit = t9DigitForChar(ch) ?: continue
                val isBoundary = i == 0 ||
                    !trimmed[i - 1].isLetterOrDigit() ||
                    (ch.isUpperCase() && trimmed[i - 1].isLowerCase())
                if (isBoundary) {
                    if (currentWord.isNotEmpty()) {
                        wordDigits.add(currentWord.toString())
                        currentWord.setLength(0)
                    }
                    wordStarts.add(compact.length)
                    initials.append(digit)
                }
                compact.append(digit)
                currentWord.append(digit)
            }
            if (currentWord.isNotEmpty()) {
                wordDigits.add(currentWord.toString())
            }
            if (tokens.size > 1) {
                var wordIdx = 0
                var matchedAll = true
                for (tok in tokens) {
                    var found = false
                    while (wordIdx < wordDigits.size) {
                        if (wordDigits[wordIdx].startsWith(tok)) {
                            found = true
                            wordIdx++
                            break
                        }
                        wordIdx++
                    }
                    if (!found) {
                        matchedAll = false
                        break
                    }
                }
                if (matchedAll) return 1
            }
            val compactStr = compact.toString()
            if (compactStr.startsWith(compactQuery)) return 1
            for (idx in 1 until wordStarts.size) {
                val pos = wordStarts[idx]
                if (pos + compactQuery.length <= compactStr.length &&
                    compactStr.regionMatches(pos, compactQuery, 0, compactQuery.length)
                ) {
                    return 2
                }
            }
            if (compactQuery.length >= 2 && initials.toString().startsWith(compactQuery)) return 3
            if (compactQuery.length >= 2 && compactStr.contains(compactQuery)) return 4
        }
        if (compactQuery.length >= 3 && packageName.isNotBlank()) {
            val segments = packageName.split('.')
            val startIdx = if (segments.size > 1 && segments[0].lowercase() in COMMON_PACKAGE_ROOTS) 1 else 0
            for (i in startIdx until segments.size) {
                val segDigits = buildString {
                    segments[i].forEach { c -> t9DigitForChar(c)?.let { append(it) } }
                }
                if (segDigits.startsWith(compactQuery)) return 6
            }
        }
        return -1
    }

    fun labelOrPackageMatchRank(label: String, packageName: String, query: String): Int {
        val q = query.trim()
        if (q.isEmpty()) return 0
        val trimmedLabel = label.trimStart()
        if (trimmedLabel.startsWith(q, ignoreCase = true)) return 0
        if (hasWordStartingWith(trimmedLabel, q)) return 1
        if (trimmedLabel.contains(q, ignoreCase = true)) return 2
        when (acronymMatchRank(trimmedLabel, q)) {
            0 -> return 3
            1 -> return 4
        }
        when (packageMatchRank(packageName, q)) {
            0 -> return 5
            1 -> return 6
        }
        val t9Rank = t9MatchRank(trimmedLabel, packageName, q)
        if (t9Rank >= 0) return t9Rank
        if (fuzzySubsequenceMatch(trimmedLabel, q)) return 7
        return -1
    }
}

data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap?,
    val firstInstallTime: Long = 0L,
    val lastUpdateTime: Long = 0L,
    val isSystemApp: Boolean = false
) {
    val key: String get() = "$packageName/$activityName"
}

object NewlyInstalledConfig {
    const val WINDOW_DAYS = 3L
    const val WINDOW_MS = WINDOW_DAYS * 24L * 60L * 60L * 1000L

    fun isNewlyInstalled(
        app: AppInfo,
        state: LauncherState,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (app.isSystemApp) return false
        val installedAt = app.firstInstallTime
        if (installedAt <= 0L) return false
        val ageMs = nowMillis - installedAt
        if (ageMs !in 0L until WINDOW_MS) return false
        val lastLaunch = state.appUsageStats[app.key]?.lastLaunchMillis ?: 0L
        return lastLaunch < installedAt
    }

    fun resolveNewlyInstalledApps(
        allApps: List<AppInfo>,
        state: LauncherState,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AppInfo> = allApps
        .filter { isNewlyInstalled(it, state, nowMillis) }
        .sortedWith(
            compareByDescending<AppInfo> { it.firstInstallTime }
                .thenBy { it.label.lowercase() }
        )
}

data class AppShortcutItem(
    val shortcutInfo: ShortcutInfo,
    val label: String,
    val icon: ImageBitmap?
)

data class AvailableAppShortcutItem(
    val shortcutInfo: ShortcutInfo,
    val label: String,
    val appName: String,
    val packageName: String,
    val icon: ImageBitmap?
)

data class CreateShortcutActivityItem(
    val label: String,
    val appName: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap?
)

/**
 * Canonical pinned shortcut stored in launcher state.
 * Supports both Android 8+ [LauncherApps] shortcuts ([shortcutId] != null)
 * and legacy intent-based shortcuts ([intentUri] != null).
 */
enum class LauncherActionType(
    val id: String,
    val uri: String,
    val label: String,
    val subtitle: String,
    val needsAccessibility: Boolean = false,
    val needsNotificationAccess: Boolean = false
) {
    LOCK_SCREEN(
        id = "builtin_lock_screen",
        uri = "launcher://builtin/lock_screen",
        label = "Lock Screen",
        subtitle = "Lock device screen with one tap",
        needsAccessibility = true
    ),
    PULL_NOTIFICATIONS(
        id = "builtin_pull_notifications",
        uri = "launcher://builtin/pull_notifications",
        label = "Pull Notification",
        subtitle = "Expand the system notification shade",
        needsAccessibility = true
    ),
    PULL_STATUS_BAR(
        id = "builtin_pull_status_bar",
        uri = "launcher://builtin/pull_status_bar",
        label = "Pull Status Bar",
        subtitle = "Expand system Quick Settings & status bar",
        needsAccessibility = true
    ),
    RECENTS(
        id = "builtin_recents",
        uri = "launcher://builtin/recents",
        label = "Recents",
        subtitle = "Open the recent apps switcher",
        needsAccessibility = true
    ),
    APP_DRAWER(
        id = "builtin_app_drawer",
        uri = "launcher://builtin/app_drawer",
        label = "App Drawer",
        subtitle = "Open the App Drawer"
    ),
    SEARCH(
        id = "builtin_search",
        uri = "launcher://builtin/search",
        label = "Search",
        subtitle = "Open App Drawer directly in search mode"
    ),
    NOTIFICATIONS(
        id = "builtin_all_notifications",
        uri = "launcher://builtin/all_notifications",
        label = "Notifications",
        subtitle = "Preview all active notifications in dialog",
        needsNotificationAccess = true
    ),
    SETTINGS(
        id = "builtin_settings",
        uri = "launcher://builtin/settings",
        label = "Settings",
        subtitle = "Open Launcher Settings"
    )
}

object LauncherBuiltinShortcuts {
    const val PACKAGE_NAME = "__launcher_builtin__"
    const val NOTIFICATION_HISTORY_ID = "builtin_notification_history"
    const val NOTIFICATION_HISTORY_URI = "launcher://builtin/notification_history"
    const val POPUP_WIDGET_URI_PREFIX = "launcher://builtin/popup_widget/"
    const val MIN_POPUP_WIDGET_HEIGHT_DP = 140
    const val MAX_POPUP_WIDGET_HEIGHT_DP = 560
    const val DEFAULT_POPUP_WIDGET_HEIGHT_DP = 260

    fun actionShortcut(action: LauncherActionType): PinnedShortcut = PinnedShortcut(
        id = action.id,
        label = action.label,
        packageName = PACKAGE_NAME,
        intentUri = action.uri
    )

    fun resolveAction(shortcut: PinnedShortcut): LauncherActionType? =
        LauncherActionType.entries.firstOrNull { action ->
            shortcut.intentUri == action.uri || shortcut.id == action.id
        }

    fun popupWidgetShortcut(
        label: String,
        appWidgetId: Int,
        providerComponent: String?,
        heightDp: Int = DEFAULT_POPUP_WIDGET_HEIGHT_DP,
        iconBase64: String? = null
    ): PinnedShortcut {
        val scId = "popup_widget_${java.util.UUID.randomUUID()}"
        return PinnedShortcut(
            id = scId,
            label = label.trim().ifEmpty { "Popup Widget" },
            packageName = PACKAGE_NAME,
            intentUri = "$POPUP_WIDGET_URI_PREFIX$scId",
            iconBase64 = iconBase64,
            popupWidgetId = appWidgetId,
            popupWidgetProvider = providerComponent,
            popupWidgetHeightDp = heightDp.coerceIn(MIN_POPUP_WIDGET_HEIGHT_DP, MAX_POPUP_WIDGET_HEIGHT_DP)
        )
    }

    fun isPopupWidget(shortcut: PinnedShortcut): Boolean =
        shortcut.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID ||
            !shortcut.popupWidgetProvider.isNullOrBlank() ||
            shortcut.intentUri?.startsWith(POPUP_WIDGET_URI_PREFIX) == true


    fun notificationHistoryShortcut(): PinnedShortcut = PinnedShortcut(
        id = NOTIFICATION_HISTORY_ID,
        label = "Notification History",
        packageName = PACKAGE_NAME,
        intentUri = NOTIFICATION_HISTORY_URI
    )

    fun isAllNotifications(shortcut: PinnedShortcut): Boolean =
        resolveAction(shortcut) == LauncherActionType.NOTIFICATIONS

    fun isNotificationHistory(shortcut: PinnedShortcut): Boolean =
        shortcut.intentUri == NOTIFICATION_HISTORY_URI || shortcut.id == NOTIFICATION_HISTORY_ID

    fun isBuiltin(shortcut: PinnedShortcut): Boolean =
        shortcut.packageName == PACKAGE_NAME ||
            resolveAction(shortcut) != null ||
            isNotificationHistory(shortcut) ||
            isPopupWidget(shortcut)
}

data class PinnedShortcut(
    val id: String,
    val label: String,
    val packageName: String,
    val shortcutId: String? = null,
    val intentUri: String? = null,
    val iconBase64: String? = null,
    val popupWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val popupWidgetProvider: String? = null,
    val popupWidgetHeightDp: Int = LauncherBuiltinShortcuts.DEFAULT_POPUP_WIDGET_HEIGHT_DP
)

/**
 * Persisted summary for a contact cached in Most Used.
 */
data class CachedContact(
    val lookupKey: String,
    val contactId: Long,
    val displayName: String,
    val primaryPhone: String? = null,
    val photoUri: String? = null
)

/**
 * In-memory contact search / display item with optional shaped avatar bitmap.
 */
data class ContactInfo(
    val lookupKey: String,
    val contactId: Long,
    val displayName: String,
    val primaryPhone: String? = null,
    val photoUri: String? = null,
    val photo: ImageBitmap? = null
) {
    fun toCachedContact(): CachedContact = CachedContact(
        lookupKey = lookupKey,
        contactId = contactId,
        displayName = displayName,
        primaryPhone = primaryPhone,
        photoUri = photoUri
    )
}

sealed interface MostUsedEntry {
    val usageKey: String

    data class App(val appKey: String) : MostUsedEntry {
        override val usageKey: String get() = appKey
    }

    data class Shortcut(val shortcutId: String) : MostUsedEntry {
        override val usageKey: String get() = MostUsedKeys.forShortcut(shortcutId)
    }

    data class Contact(val contact: CachedContact) : MostUsedEntry {
        override val usageKey: String get() = MostUsedKeys.forContact(contact.lookupKey)
    }
}

/**
 * Widget hosted directly inside a folder.
 * [providerComponent] is persisted in backups so widgets can be re-bound in-place after a clean restore.
 */
data class FolderWidget(
    val id: String,
    val appWidgetId: Int,
    val heightDp: Int = 160,
    val providerComponent: String? = null,
    val removePadding: Boolean? = null
)

/**
 * Canonical folder entity.
 * Both the App Drawer and Home Screen pages reference folders by [id].
 * Dragging a folder from Drawer to Home links the same [id] so name, apps, and folder widgets stay synced.
 */
data class LauncherFolder(
    val id: String,
    val name: String,
    val appKeys: List<String>,
    val widgets: List<FolderWidget> = emptyList(),
    val shortcutIds: List<String> = emptyList(),
    val contactLookupKeys: List<String> = emptyList(),
    val childFolderIds: List<String> = emptyList(),
    val sortMode: FolderSortMode? = null,
    val gridColumns: Int? = null,
    val gridRows: Int? = null,
    val showSections: Boolean? = null,
    val customItemOrder: List<String> = emptyList(),
    val iconCategory: String? = null,
    val iconColorArgb: Int? = null
)

/**
 * All [col], [row], [colSpan], [rowSpan] values are stored in sub-grid units
 * where 2 units = 1 full grid cell (0.5-cell precision).
 */
sealed interface HomeItem {
    val id: String
    val col: Int
    val row: Int
    val colSpan: Int
    val rowSpan: Int

    fun gridRect(): GridRect = GridRect(col, row, colSpan, rowSpan)

    sealed interface Resizable : HomeItem

    data class AppShortcut(
        override val id: String,
        val appKey: String,
        override val col: Int = 0,
        override val row: Int = 0
    ) : HomeItem {
        override val colSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
        override val rowSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
    }

    data class FolderRef(
        override val id: String,
        val folderId: String,
        override val col: Int = 0,
        override val row: Int = 0
    ) : HomeItem {
        override val colSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
        override val rowSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
    }

    data class Widget(
        override val id: String,
        val appWidgetId: Int,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4 * HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = 2 * HomeGridConfig.SUBGRID_SCALE,
        val providerComponent: String? = null,
        val removePadding: Boolean? = null
    ) : Resizable

    data class NotificationCard(
        override val id: String,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4 * HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = 2 * HomeGridConfig.SUBGRID_SCALE,
        val showNotificationsOverride: Boolean? = null,
        val pinNotificationsOverride: Boolean? = null,
        val showCardHeaderOverride: Boolean? = null,
        val showWeatherCalendarOverride: Boolean? = null,
        val pinWeatherCalendarOverride: Boolean? = null,
        val hideCardBackgroundOverride: Boolean? = null,
        val searchPositionOverride: NotificationCardSearchPosition? = null,
        val enabledContainerIdsOverride: List<String>? = null,
        val enabledHubWidgetIdsOverride: List<String>? = null,
        val sectionOrderOverride: List<String>? = null,
        val notificationIncludePackagesOverride: List<String>? = null,
        val notificationExcludePackagesOverride: List<String>? = null,
        val showAppDrawerOverride: Boolean? = null,
        val groupNotificationsOverride: Boolean? = null,
        val maxVisibleCountOverride: Int? = null
    ) : Resizable {
        val hasCustomOverrides: Boolean
            get() = showNotificationsOverride != null ||
                pinNotificationsOverride != null ||
                showCardHeaderOverride != null ||
                showWeatherCalendarOverride != null ||
                pinWeatherCalendarOverride != null ||
                hideCardBackgroundOverride != null ||
                searchPositionOverride != null ||
                enabledContainerIdsOverride != null ||
                enabledHubWidgetIdsOverride != null ||
                sectionOrderOverride != null ||
                notificationIncludePackagesOverride != null ||
                notificationExcludePackagesOverride != null ||
                showAppDrawerOverride != null ||
                groupNotificationsOverride != null ||
                maxVisibleCountOverride != null
    }

    data class WeatherCalendarWidget(
        override val id: String,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4 * HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = 3,
        val showWeatherOverride: Boolean? = null,
        val showCalendarOverride: Boolean? = null
    ) : Resizable

    data class NotificationsWidget(
        override val id: String,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4 * HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = 2 * HomeGridConfig.SUBGRID_SCALE,
        val showCardHeaderOverride: Boolean? = null,
        val hideCardBackgroundOverride: Boolean? = null,
        val notificationIncludePackagesOverride: List<String>? = null,
        val notificationExcludePackagesOverride: List<String>? = null,
        val groupNotificationsOverride: Boolean? = null,
        val maxVisibleCountOverride: Int? = null
    ) : Resizable {
        val hasCustomOverrides: Boolean
            get() = showCardHeaderOverride != null ||
                hideCardBackgroundOverride != null ||
                notificationIncludePackagesOverride != null ||
                notificationExcludePackagesOverride != null ||
                groupNotificationsOverride != null ||
                maxVisibleCountOverride != null
    }

    data class AppDrawerWidget(
        override val id: String,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4 * HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = 3 * HomeGridConfig.SUBGRID_SCALE,
        val layoutStyleOverride: DrawerLayoutStyle? = null,
        val columnsOverride: Int? = null,
        val searchBarPositionOverride: DrawerSearchBarPosition? = null,
        val showBottomBarOverride: Boolean? = null,
        val showSectionsOverride: Boolean? = null,
        val hiddenSectionsOverride: Set<DrawerSectionOption>? = null,
        val hideHomeAppsOverride: Boolean? = null,
        val azRailPositionOverride: DrawerAzRailPosition? = null
    ) : Resizable {
        val hasCustomOverrides: Boolean
            get() = layoutStyleOverride != null ||
                columnsOverride != null ||
                searchBarPositionOverride != null ||
                showBottomBarOverride != null ||
                showSectionsOverride != null ||
                hiddenSectionsOverride != null ||
                hideHomeAppsOverride != null ||
                azRailPositionOverride != null
    }


    data class PinnedShortcutRef(
        override val id: String,
        val shortcutId: String,
        override val col: Int = 0,
        override val row: Int = 0
    ) : HomeItem {
        override val colSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
        override val rowSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
    }

    data class ContactRef(
        override val id: String,
        val lookupKey: String,
        override val col: Int = 0,
        override val row: Int = 0
    ) : HomeItem {
        override val colSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
        override val rowSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
    }
}

data class HomePage(
    val id: String,
    val items: List<HomeItem> = emptyList(),
    val verticalScrollEnabled: Boolean = false
)

data class LauncherSettings(
    val showPageIndicator: Boolean = true,
    val autoRemoveEmptyPages: Boolean = false,
    val homeHorizontalMarginDp: Int = LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP,
    val homeVerticalMarginDp: Int = LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP,
    val iconTilePaddingDp: Int = LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP,
    val widgetPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    val hideFolderAppsMode: HideFolderAppsMode = HideFolderAppsMode.DRAWER_FOLDERS,
    val hideHomeAppsInDrawer: Boolean = false,
    val hideFolderAppsInDrawerHighlights: Boolean = true,
    val showFolderSections: Boolean = false,
    val folderColumns: Int = FolderGridConfig.DEFAULT_COLUMNS,
    val folderRows: Int = FolderGridConfig.DEFAULT_ROWS,
    val folderSortMode: FolderSortMode = FolderSortMode.USER_DEFINED,
    val homeColumns: Int = HomeGridConfig.DEFAULT_COLUMNS,
    val homeRows: Int = HomeGridConfig.DEFAULT_ROWS,
    val drawerColumns: Int = HomeGridConfig.DEFAULT_DRAWER_COLUMNS,
    val drawerLayoutStyle: DrawerLayoutStyle = DrawerLayoutStyle.ICON_GRID,
    val compactChipSizePercent: Int = CompactChipConfig.DEFAULT_SIZE_PERCENT,
    val compactChipCornerRadiusDp: Int = CompactChipConfig.DEFAULT_CORNER_RADIUS_DP,
    val drawerCompactChipColumns: Int = CompactChipConfig.DEFAULT_COLUMNS,
    val drawerHeightPercent: Int = DrawerLayoutConfig.DEFAULT_HEIGHT_PERCENT,
    val drawerScrollToExpandHeight: Boolean = true,
    val drawerScrollMode: DrawerScrollMode = DrawerScrollMode.CONTINUOUS,
    val drawerSearchBarPosition: DrawerSearchBarPosition = DrawerSearchBarPosition.TOP,
    val showDrawerBottomBar: Boolean = true,
    val drawerBottomBarOrder: List<DrawerControlBarButton> = DrawerControlBarButton.DEFAULT_ORDER,
    val hiddenDrawerBottomBarButtons: Set<DrawerControlBarButton> = emptySet(),
    val drawerKeyboardMode: DrawerKeyboardMode = DrawerKeyboardMode.SYSTEM,
    val drawerAzRailPosition: DrawerAzRailPosition = DrawerAzRailPosition.OFF,
    val drawerAzPadPosition: DrawerAzPadPosition = DrawerAzPadPosition.BOTTOM_CENTER,
    val drawerAzPadWidthPercent: Int = DrawerLayoutConfig.DEFAULT_AZ_PAD_WIDTH_PERCENT,
    val drawerAzPadDimBackground: Boolean = false,
    val drawerScrollTopPosition: DrawerScrollTopPosition = DrawerScrollTopPosition.RIGHT,
    val drawerSortMode: DrawerSortMode = DrawerSortMode.SMART,
    val resetDrawerSortOnBack: Boolean = true,
    val subGridPositioning: Boolean = true,
    val lockLayoutEditing: Boolean = false,
    val showNotificationsInNotificationCard: Boolean = true,
    val showWeatherCalendarCard: Boolean = true,
    val showAppDrawerInSmartHub: Boolean = false,
    val smartHubAppDrawerHeightDp: Int = NotificationWidgetConfig.DEFAULT_SMART_HUB_DRAWER_HEIGHT_DP,
    val pinWeatherCalendarInNotificationCard: Boolean = false,
    val showNotificationBadges: Boolean = true,
    val openNotificationDialogOnAppTap: Boolean = false,
    val hideOngoingNotifications: Boolean = false,
    val notificationSwipeLeftAction: NotificationSwipeAction = NotificationSwipeAction.DISMISS,
    val notificationSwipeRightAction: NotificationSwipeAction = NotificationSwipeAction.DISMISS,
    val notificationSnoozeMinutes: Int = NotificationWidgetConfig.DEFAULT_SNOOZE_MINUTES,
    val showNotificationCloseButton: Boolean = true,
    val showNotificationSnoozeButton: Boolean = true,
    val notificationCloseButtonOnLeft: Boolean = false,
    val notificationControlButtonScalePercent: Int = NotificationWidgetConfig.DEFAULT_CONTROL_BUTTON_SCALE_PERCENT,
    val notificationActionButtonScalePercent: Int = NotificationWidgetConfig.DEFAULT_ACTION_BUTTON_SCALE_PERCENT,
    val notificationCornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    val notificationTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_TEXT_SCALE_PERCENT,
    val notificationHeaderTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
    val notificationTitleTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
    val notificationBodyTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
    val notificationImageScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val notificationAppIconScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val notificationThumbScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val notificationBigPictureScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val notificationChatPhotoScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val notificationItemSpacingDp: Int = NotificationWidgetConfig.DEFAULT_ITEM_SPACING_DP,
    val smartHubContainerSpacingDp: Int = NotificationWidgetConfig.DEFAULT_CONTAINER_SPACING_DP,
    val notificationCardPaddingDp: Int = NotificationWidgetConfig.DEFAULT_CARD_PADDING_DP,
    val hideNotificationCardBackground: Boolean = false,
    val showNotificationCardHeader: Boolean = true,
    val notificationMaxVisibleCount: Int = NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT,
    val autoCollapseEmptyNotifications: Boolean = false,
    val groupNotificationsByApp: Boolean = false,
    val notificationHistoryEnabled: Boolean = true,
    val notificationHistoryLimit: Int = NotificationWidgetConfig.DEFAULT_HISTORY_LIMIT,
    val notificationCardSearchPosition: NotificationCardSearchPosition = NotificationCardSearchPosition.OFF,
    val floatingSearchTapAction: FloatingSearchGestureAction = FloatingSearchGestureAction.OPEN_DRAWER,
    val floatingSearchLongPressAction: FloatingSearchGestureAction = FloatingSearchGestureAction.OPEN_SEARCH,
    val floatingSearchSwipeUpAction: FloatingSearchGestureAction = FloatingSearchGestureAction.OPEN_AZ_PAD,
    val floatingSearchSlideAction: FloatingSearchGestureAction = FloatingSearchGestureAction.EXPAND_ACTIONS,
    val floatingSearchButtonOrder: List<FloatingSearchExtraButton> = FloatingSearchExtraButton.DEFAULT_ORDER,
    val smartHubSectionOrder: List<String> = emptyList(),
    val collapseAutoCollapseContainersOnBack: Boolean = true,
    val smartHubStickyContainerHeaders: Boolean = true,
    val smartHubPinCollapsedScrolledHeaders: Boolean = false,
    val pinNotificationsInSmartHub: Boolean = false,
    val notificationIncludePackages: List<String> = emptyList(),
    val notificationExcludePackages: List<String> = emptyList(),
    val showMostUsedFolderInDrawer: Boolean = true,
    val showNotificationsFolderInDrawer: Boolean = true,
    val notificationsFolderSortMode: FolderSortMode? = null,
    val notificationsFolderGridColumns: Int? = null,
    val notificationsFolderGridRows: Int? = null,
    val showDrawerSections: Boolean = false,
    val drawerSectionOrder: List<DrawerSectionOption> = DrawerSectionOption.DEFAULT_ORDER,
    val hiddenDrawerSections: Set<DrawerSectionOption> = emptySet(),
    val showMostUsedFolderSections: Boolean = false,
    val mostUsedFolderSortMode: FolderSortMode? = null,
    val mostUsedFolderGridColumns: Int? = null,
    val mostUsedFolderGridRows: Int? = null,
    val mostUsedIncludeApps: Boolean = true,
    val mostUsedIncludeShortcuts: Boolean = true,
    val mostUsedIncludeContacts: Boolean = true,
    val mostUsedDrawerLimit: Int = MostUsedConfig.DEFAULT_DRAWER_LIMIT,
    val mostUsedFolderLimit: Int = SmartFolders.SMART_FOLDER_APP_LIMIT,
    val recentSearchIncludeApps: Boolean = true,
    val recentSearchIncludeShortcuts: Boolean = true,
    val recentSearchIncludeContacts: Boolean = true,
    val recentSearchIncludeFolders: Boolean = true,
    val recentSearchLimit: Int = RecentSearchConfig.DEFAULT_LIMIT,
    val recentSearchStyle: RecentSearchStyleOption = RecentSearchStyleOption.ICON_GRID,
    val iconSizePercent: Int = IconAppearanceConfig.DEFAULT_SIZE_PERCENT,
    val iconLabelSizeSp: Int = IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP,
    val showIconLabelBackground: Boolean = false,
    val iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    val normalizeIconSizes: Boolean = true,
    val reshapeLegacyIcons: Boolean = true,
    val iconBadgeSizePercent: Int = IconBadgeConfig.DEFAULT_SIZE_PERCENT,
    val iconBadgeOrder: List<IconBadgeType> = IconBadgeType.DEFAULT_ORDER,
    val pinBadgeCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_PIN_CORNER,
    val countBadgeCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_COUNT_CORNER,
    val linkBadgeCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_LINK_CORNER,
    val shortcutBadgeCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_SHORTCUT_CORNER,
    val showShortcutOwnerBadge: Boolean = true,
    val transparentStatusBar: Boolean = true,
    val transparentNavigationBar: Boolean = true,
    val themeMode: ThemeModeOption = ThemeModeOption.DARK,
    val wallpaperThemeVariant: WallpaperThemeVariant = WallpaperThemeVariant.SYSTEM,
    val useAmoledInSystemDark: Boolean = false,
    val wallpaperColorSource: WallpaperColorSource = WallpaperColorSource.DIRECT,
    val themeAccent: ThemeAccentOption = ThemeAccentOption.AUTO,
    val themeContrast: ThemeContrastOption = ThemeContrastOption.STANDARD,
    val themeSurfaceTint: ThemeSurfaceTintOption = ThemeSurfaceTintOption.SUBTLE,
    val themeMotionStyle: ThemeMotionStyleOption = ThemeMotionStyleOption.EXPRESSIVE,
    val themeFontStyle: ThemeFontStyleOption = ThemeFontStyleOption.SYSTEM,
    val surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    val glassBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_GLASS_BLUR_RADIUS_DP,
    val widgetBlurEnabled: Boolean = false,
    val widgetBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP,
    val widgetBlurVibrancyPercent: Int = ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT,
    val widgetBlurGrainEnabled: Boolean = true,
    val showWidgetBorders: Boolean = true,
    val showWeatherInNotificationCard: Boolean = true,
    val weatherProvider: WeatherProviderOption = WeatherProviderOption.GOOGLE,
    val weatherApiKey: String = "",
    val openWeatherApiKey: String = "",
    val weatherUseFahrenheit: Boolean = false,
    val weatherManualLocation: String = "",
    val weatherUpdateIntervalMinutes: Int = WeatherConfig.DEFAULT_UPDATE_INTERVAL_MINUTES,
    val weatherShowFeelsLike: Boolean = true,
    val weatherShowHighLow: Boolean = true,
    val weatherShowHumidity: Boolean = false,
    val weatherShowPrecipitation: Boolean = false,
    val weatherShowWind: Boolean = false,
    val weatherShowSunrise: Boolean = false,
    val weatherShowSunset: Boolean = false,
    val showCalendarInNotificationCard: Boolean = true,
    val calendarEventCount: Int = CalendarWidgetConfig.DEFAULT_EVENT_COUNT,
    val doubleTapHomeAction: HomeGestureAction = HomeGestureAction.LOCK_SCREEN,
    val doubleTapHomeTarget: String = "",
    val swipeUpHomeAction: HomeGestureAction = HomeGestureAction.OPEN_DRAWER,
    val swipeUpHomeTarget: String = "",
    val swipeDownHomeAction: HomeGestureAction = HomeGestureAction.OPEN_SEARCH,
    val swipeDownHomeTarget: String = "",
    val drawerSwipeDownToClose: Boolean = true,
    val enableDebugLogging: Boolean = false
) {
    val activeWeatherApiKey: String
        get() = when (weatherProvider) {
            WeatherProviderOption.GOOGLE -> weatherApiKey
            WeatherProviderOption.OPEN_WEATHER_MAP -> openWeatherApiKey
        }

    val subColumns: Int get() = homeColumns * HomeGridConfig.SUBGRID_SCALE
    val subRows: Int get() = homeRows * HomeGridConfig.SUBGRID_SCALE

    fun isDrawerSectionVisible(section: DrawerSectionOption): Boolean =
        section !in hiddenDrawerSections

    fun isDrawerBottomBarButtonVisible(button: DrawerControlBarButton): Boolean =
        button !in hiddenDrawerBottomBarButtons
}

data class LauncherState(
    val folders: Map<String, LauncherFolder> = emptyMap(),
    val drawerFolderIds: List<String> = emptyList(),
    val drawerShortcutIds: List<String> = emptyList(),
    val drawerContactLookupKeys: List<String> = emptyList(),
    val pinnedDrawerItemOrder: List<String> = emptyList(),
    val hiddenDrawerItemKeys: Set<String> = emptySet(),
    val pages: List<HomePage> = listOf(HomePage(id = "page_default")),
    val primaryPageIndex: Int = 0,
    val settings: LauncherSettings = LauncherSettings(),
    val appUsageStats: Map<String, AppUsageStats> = emptyMap(),
    val pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    val cachedContacts: Map<String, CachedContact> = emptyMap(),
    val rememberedAppLabels: Map<String, String> = emptyMap(),
    val recentSearchItems: List<RecentSearchItem> = emptyList(),
    val notificationRules: List<NotificationRule> = emptyList(),
    val notificationCardContainers: List<NotificationCardItemContainer> = emptyList(),
    val smartHubWidgets: List<SmartHubWidget> = emptyList()
) {
    val subColumns: Int get() = settings.subColumns
    val subRows: Int get() = settings.subRows
    val safePrimaryPageIndex: Int get() = primaryPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))

    fun pageMaxSubRows(page: HomePage): Int =
        if (page.verticalScrollEnabled) maxOf(subRows, HomeGridConfig.MAX_SCROLLABLE_SUB_ROWS) else subRows

    fun pageCanvasSubRows(page: HomePage, includeEditBuffer: Boolean = false): Int {
        if (!page.verticalScrollEnabled) return subRows
        val maxItemBottom = page.items.maxOfOrNull { it.row + it.rowSpan } ?: 0
        val extraBuffer = if (includeEditBuffer) 2 * HomeGridConfig.SUBGRID_SCALE else 0
        val desired = maxOf(subRows + extraBuffer, maxItemBottom + extraBuffer)
        val aligned = ((desired + HomeGridConfig.SUBGRID_SCALE - 1) / HomeGridConfig.SUBGRID_SCALE) * HomeGridConfig.SUBGRID_SCALE
        return aligned.coerceIn(subRows, pageMaxSubRows(page))
    }


    fun topMostUsedEntries(
        limit: Int,
        availableAppKeys: Set<String>? = null,
        nowMillis: Long = System.currentTimeMillis(),
        includeApps: Boolean = settings.mostUsedIncludeApps,
        includeShortcuts: Boolean = settings.mostUsedIncludeShortcuts,
        includeContacts: Boolean = settings.mostUsedIncludeContacts
    ): List<MostUsedEntry> {
        if (!includeApps && !includeShortcuts && !includeContacts) return emptyList()
        return appUsageStats.entries
            .asSequence()
            .mapNotNull { (key, stats) ->
                val decayed = stats.effectiveScore(nowMillis)
                if (decayed < MostUsedConfig.MIN_EFFECTIVE_SCORE) return@mapNotNull null
                val entry: MostUsedEntry = when {
                    MostUsedKeys.isShortcutKey(key) -> {
                        if (!includeShortcuts) return@mapNotNull null
                        val sid = MostUsedKeys.shortcutIdFromKey(key) ?: return@mapNotNull null
                        if (sid !in pinnedShortcuts) return@mapNotNull null
                        MostUsedEntry.Shortcut(sid)
                    }
                    MostUsedKeys.isContactKey(key) -> {
                        if (!includeContacts) return@mapNotNull null
                        val lookup = MostUsedKeys.contactLookupKeyFromKey(key) ?: return@mapNotNull null
                        val cached = cachedContacts[lookup] ?: return@mapNotNull null
                        MostUsedEntry.Contact(cached)
                    }
                    else -> {
                        if (!includeApps) return@mapNotNull null
                        if (availableAppKeys != null && key !in availableAppKeys) return@mapNotNull null
                        MostUsedEntry.App(key)
                    }
                }
                Triple(entry, decayed, stats.lastLaunchMillis)
            }
            .sortedWith(
                compareByDescending<Triple<MostUsedEntry, Double, Long>> { it.second }
                    .thenByDescending { it.third }
                    .thenBy { it.first.usageKey }
            )
            .take(limit.coerceAtLeast(0))
            .map { it.first }
            .toList()
    }

    fun resolveFolder(
        folderId: String,
        availableAppKeys: Set<String>? = null,
        nowMillis: Long = System.currentTimeMillis(),
        notifiedAppKeys: List<String> = emptyList()
    ): LauncherFolder? {
        if (folderId == SmartFolders.MOST_USED_ID) {
            val topEntries = topMostUsedEntries(settings.mostUsedFolderLimit, availableAppKeys, nowMillis)
            val appKeys = topEntries.filterIsInstance<MostUsedEntry.App>().map { it.appKey }
            val shortcutIds = topEntries.filterIsInstance<MostUsedEntry.Shortcut>().map { it.shortcutId }
            val contactKeys = topEntries.filterIsInstance<MostUsedEntry.Contact>().map { it.contact.lookupKey }
            return LauncherFolder(
                id = SmartFolders.MOST_USED_ID,
                name = SmartFolders.MOST_USED_NAME,
                appKeys = appKeys,
                widgets = emptyList(),
                shortcutIds = shortcutIds,
                contactLookupKeys = contactKeys,
                sortMode = settings.mostUsedFolderSortMode,
                gridColumns = settings.mostUsedFolderGridColumns,
                gridRows = settings.mostUsedFolderGridRows,
                showSections = settings.showMostUsedFolderSections
            )
        }
        if (folderId == SmartFolders.NOTIFICATIONS_ID) {
            val filteredKeys = if (availableAppKeys != null) {
                notifiedAppKeys.filter { it in availableAppKeys }
            } else {
                notifiedAppKeys
            }
            return LauncherFolder(
                id = SmartFolders.NOTIFICATIONS_ID,
                name = SmartFolders.NOTIFICATIONS_NAME,
                appKeys = filteredKeys,
                widgets = emptyList(),
                shortcutIds = emptyList(),
                contactLookupKeys = emptyList(),
                sortMode = settings.notificationsFolderSortMode,
                gridColumns = settings.notificationsFolderGridColumns,
                gridRows = settings.notificationsFolderGridRows,
                showSections = false
            )
        }
        return folders[folderId]
    }

    fun isFolderInDrawer(folderId: String): Boolean = when (folderId) {
        SmartFolders.MOST_USED_ID -> settings.showMostUsedFolderInDrawer
        SmartFolders.NOTIFICATIONS_ID -> settings.showNotificationsFolderInDrawer
        else -> folderId in drawerFolderIds
    }

    fun isFolderOnHome(folderId: String): Boolean =
        pages.any { page -> page.items.any { it is HomeItem.FolderRef && it.folderId == folderId } }

    fun isShortcutInDrawer(shortcutId: String): Boolean = shortcutId in drawerShortcutIds

    fun isContactInDrawer(lookupKey: String): Boolean = lookupKey in drawerContactLookupKeys

    val pinnedDrawerAppKeys: List<String>
        get() = pinnedDrawerItemOrder.mapNotNull { DrawerPinnedItemKeys.appKeyFrom(it) }

    val pinnedDrawerShortcutIds: List<String>
        get() = pinnedDrawerItemOrder.mapNotNull { DrawerPinnedItemKeys.shortcutIdFrom(it) }
            .filter { it in pinnedShortcuts }

    fun isAppPinnedInDrawer(appKey: String): Boolean =
        DrawerPinnedItemKeys.forApp(appKey) in pinnedDrawerItemOrder

    fun isShortcutPinnedInDrawer(shortcutId: String): Boolean =
        shortcutId in pinnedShortcuts &&
            DrawerPinnedItemKeys.forShortcut(shortcutId) in pinnedDrawerItemOrder

    fun orderedPinnedDrawerItemTokens(): List<String> =
        pinnedDrawerItemOrder.filter { token ->
            DrawerPinnedItemKeys.appKeyFrom(token) != null ||
                DrawerPinnedItemKeys.shortcutIdFrom(token)?.let { it in pinnedShortcuts } == true
        }

    fun isAppHiddenInDrawer(appKey: String): Boolean =
        DrawerHiddenItemKeys.forApp(appKey) in hiddenDrawerItemKeys

    fun isFolderHiddenInDrawer(folderId: String): Boolean =
        DrawerHiddenItemKeys.forFolder(folderId) in hiddenDrawerItemKeys

    fun isShortcutHiddenInDrawer(shortcutId: String): Boolean =
        DrawerHiddenItemKeys.forShortcut(shortcutId) in hiddenDrawerItemKeys

    fun isContactHiddenInDrawer(lookupKey: String): Boolean =
        DrawerHiddenItemKeys.forContact(lookupKey) in hiddenDrawerItemKeys

    fun isFolderLinked(folderId: String): Boolean =
        isFolderInDrawer(folderId) && isFolderOnHome(folderId)

    fun isFolderNestedInAnyParent(folderId: String): Boolean =
        folders.values.any { folderId in it.childFolderIds }

    fun parentFolderIdOf(folderId: String): String? =
        folders.values.firstOrNull { folderId in it.childFolderIds }?.id

    fun isDescendantFolder(ancestorId: String, candidateChildId: String): Boolean {
        if (ancestorId == candidateChildId) return true
        val visited = HashSet<String>()
        val queue = ArrayDeque<String>()
        queue.add(ancestorId)
        visited.add(ancestorId)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val f = folders[cur] ?: continue
            for (childId in f.childFolderIds) {
                if (childId == candidateChildId) return true
                if (visited.add(childId)) queue.addLast(childId)
            }
        }
        return false
    }

    fun collectFolderAppKeysRecursive(folderId: String): Set<String> {
        val result = LinkedHashSet<String>()
        val visited = HashSet<String>()
        val queue = ArrayDeque<String>()
        queue.add(folderId)
        visited.add(folderId)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val f = folders[cur] ?: continue
            result.addAll(f.appKeys)
            for (childId in f.childFolderIds) {
                if (visited.add(childId)) queue.addLast(childId)
            }
        }
        return result
    }

    fun folderUsageScoreRecursive(folderId: String, nowMillis: Long = System.currentTimeMillis()): Double {
        var best = 0.0
        val visited = HashSet<String>()
        val queue = ArrayDeque<String>()
        queue.add(folderId)
        visited.add(folderId)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val f = folders[cur] ?: continue
            f.appKeys.forEach { key ->
                val s = appUsageStats[key]?.effectiveScore(nowMillis) ?: 0.0
                if (s > best) best = s
            }
            f.shortcutIds.forEach { sid ->
                val s = appUsageStats[MostUsedKeys.forShortcut(sid)]?.effectiveScore(nowMillis) ?: 0.0
                if (s > best) best = s
            }
            f.contactLookupKeys.forEach { lk ->
                val s = appUsageStats[MostUsedKeys.forContact(lk)]?.effectiveScore(nowMillis) ?: 0.0
                if (s > best) best = s
            }
            for (childId in f.childFolderIds) {
                if (visited.add(childId)) queue.addLast(childId)
            }
        }
        return best
    }

    fun countCreatedFolders(): Int =
        folders.values.count { !SmartFolders.isSmartFolder(it.id) }

    fun collectAddedShortcuts(): List<PinnedShortcut> {
        val explicitShortcutIds = LinkedHashSet<String>().apply {
            addAll(drawerShortcutIds)
            addAll(pinnedDrawerShortcutIds)
            folders.values.forEach { addAll(it.shortcutIds) }
            pages.forEach { page ->
                page.items.filterIsInstance<HomeItem.PinnedShortcutRef>().forEach { add(it.shortcutId) }
            }
        }
        return explicitShortcutIds
            .mapNotNull { pinnedShortcuts[it] }
            .distinctBy { sc ->
                if (!sc.shortcutId.isNullOrBlank()) "${sc.packageName}/${sc.shortcutId}" else sc.id
            }
    }

    fun collectAddedContacts(): List<CachedContact> {
        val explicitContactKeys = LinkedHashSet<String>().apply {
            addAll(drawerContactLookupKeys)
            folders.values.forEach { addAll(it.contactLookupKeys) }
            pages.forEach { page ->
                page.items.filterIsInstance<HomeItem.ContactRef>().forEach { add(it.lookupKey) }
            }
        }
        return explicitContactKeys.mapNotNull { cachedContacts[it] }
    }

    fun countAddedShortcutsAndContacts(): Int =
        collectAddedShortcuts().size + collectAddedContacts().size

    fun homeScreenAppKeys(): Set<String> = buildSet {
        pages.forEach { page ->
            page.items.forEach { item ->
                when (item) {
                    is HomeItem.AppShortcut -> add(item.appKey)
                    is HomeItem.FolderRef -> {
                        if (!SmartFolders.isSmartFolder(item.folderId)) {
                            addAll(collectFolderAppKeysRecursive(item.folderId))
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    fun folderItemsHiddenInDrawer(): HiddenFolderItemsInDrawer {
        if (settings.hideFolderAppsMode == HideFolderAppsMode.OFF) {
            return HiddenFolderItemsInDrawer()
        }
        val appKeys = LinkedHashSet<String>()
        val shortcutIds = LinkedHashSet<String>()
        val contactKeys = LinkedHashSet<String>()
        val nestedFolderIds = LinkedHashSet<String>()

        when (settings.hideFolderAppsMode) {
            HideFolderAppsMode.OFF -> Unit
            HideFolderAppsMode.DRAWER_FOLDERS -> {
                val visited = HashSet<String>()
                val queue = ArrayDeque<String>()
                drawerFolderIds.forEach { rootId ->
                    if (visited.add(rootId)) queue.addLast(rootId)
                }
                while (queue.isNotEmpty()) {
                    val curId = queue.removeFirst()
                    val f = folders[curId] ?: continue
                    appKeys.addAll(f.appKeys)
                    shortcutIds.addAll(f.shortcutIds)
                    contactKeys.addAll(f.contactLookupKeys)
                    for (childId in f.childFolderIds) {
                        nestedFolderIds.add(childId)
                        if (visited.add(childId)) queue.addLast(childId)
                    }
                }
            }
            HideFolderAppsMode.ALL_FOLDERS -> {
                folders.values.forEach { f ->
                    appKeys.addAll(f.appKeys)
                    shortcutIds.addAll(f.shortcutIds)
                    contactKeys.addAll(f.contactLookupKeys)
                    nestedFolderIds.addAll(f.childFolderIds)
                }
            }
        }
        return HiddenFolderItemsInDrawer(
            appKeys = appKeys,
            shortcutIds = shortcutIds,
            contactLookupKeys = contactKeys,
            nestedFolderIds = nestedFolderIds
        )
    }

}

data class HiddenFolderItemsInDrawer(
    val appKeys: Set<String> = emptySet(),
    val shortcutIds: Set<String> = emptySet(),
    val contactLookupKeys: Set<String> = emptySet(),
    val nestedFolderIds: Set<String> = emptySet()
)

data class WidgetProviderItem(
    val providerInfo: AppWidgetProviderInfo,
    val label: String,
    val appName: String,
    val defaultHeightDp: Int,
    val defaultColSpan: Int = 4, // in full grid cells for display
    val defaultRowSpan: Int = 2, // in full grid cells for display
    val preview: ImageBitmap?
)

enum class FolderLocation {
    HOME,
    DRAWER
}

sealed interface WidgetDestination {
    data class HomePageTarget(val pageIndex: Int) : WidgetDestination
    data class FolderTarget(val folderId: String) : WidgetDestination

    data class SmartHubContainerTarget(val containerId: String) : WidgetDestination
    data class SmartHubDirectWidgetTarget(val targetHubCardId: String? = null) : WidgetDestination
    data class RebindHomeWidget(val itemId: String) : WidgetDestination
    data class RebindFolderWidget(val folderId: String, val folderWidgetId: String) : WidgetDestination
    data class RebindSmartHubWidget(val hubWidgetId: String, val slotId: String) : WidgetDestination
    data class PopupWidgetShortcutTarget(val pinDestination: PinDestination) : WidgetDestination
    data class RebindPopupWidgetShortcut(val shortcutId: String) : WidgetDestination
}

sealed interface DragPayload {
    sealed interface HomeResizable : DragPayload {
        val itemId: String
        val colSpan: Int
        val rowSpan: Int
        val sourcePageIndex: Int
    }

    data class DrawerFolder(val folderId: String) : DragPayload
    data class DrawerApp(val appKey: String) : DragPayload
    data class DrawerShortcut(val shortcutId: String) : DragPayload
    data class DrawerContact(val lookupKey: String) : DragPayload
    data class HomeApp(val itemId: String, val appKey: String, val sourcePageIndex: Int) : DragPayload
    data class HomeFolder(val itemId: String, val folderId: String, val sourcePageIndex: Int) : DragPayload
    data class HomeWidget(
        override val itemId: String,
        val appWidgetId: Int,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    data class HomeNotificationCard(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    data class HomeWeatherCalendarWidget(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    data class HomeNotificationsWidget(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    data class HomeAppDrawerWidget(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    data class HomePinnedShortcut(
        val itemId: String,
        val shortcutId: String,
        val sourcePageIndex: Int
    ) : DragPayload
    data class HomeContact(
        val itemId: String,
        val lookupKey: String,
        val sourcePageIndex: Int
    ) : DragPayload
    data class FolderApp(
        val folderId: String,
        val appKey: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload
    data class FolderShortcut(
        val folderId: String,
        val shortcutId: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload
    data class FolderContact(
        val folderId: String,
        val lookupKey: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload
    data class FolderSubfolder(
        val parentFolderId: String,
        val childFolderId: String,
        val fromLocation: FolderLocation
    ) : DragPayload
}

sealed interface PinDestination {
    data class HomePageTarget(val pageIndex: Int) : PinDestination
    data class FolderTarget(val folderId: String) : PinDestination
    data object DrawerTarget : PinDestination
    data class GestureTarget(val slot: HomeGestureSlot) : PinDestination
}

sealed interface HoverTarget {
    data class DrawerApp(val appKey: String) : HoverTarget
    data class DrawerFolder(val folderId: String) : HoverTarget
    data class HomeApp(val itemId: String, val appKey: String) : HoverTarget
    data class HomeFolder(val itemId: String, val folderId: String) : HoverTarget
    data class HomeGridSlot(val rect: GridRect, val canPlace: Boolean) : HoverTarget
    data object TopHomeDropZone : HoverTarget
    data object TopRemoveZone : HoverTarget
    data object TopUninstallZone : HoverTarget
    data object BottomCancelZone : HoverTarget
    data class TopPageDropZone(val pageIndex: Int) : HoverTarget
    data class TopNewPageDropZone(val atLeft: Boolean) : HoverTarget
}

data class ActiveDrag(
    val payload: DragPayload,
    val currentPosition: Offset,
    val startPosition: Offset = currentPosition,
    val totalDistancePx: Float = 0f,
    val promotedToHome: Boolean = false,
    val dragThresholdPx: Float = when (payload) {
        is DragPayload.HomeResizable -> 10f
        is DragPayload.FolderApp, is DragPayload.FolderShortcut, is DragPayload.FolderContact, is DragPayload.FolderSubfolder -> 18f
        else -> 28f
    }
) {
    val hasEnteredDragMode: Boolean
        get() = totalDistancePx >= dragThresholdPx

    val isDraggingOutOfFolder: Boolean
        get() = hasEnteredDragMode && (
            payload is DragPayload.FolderApp ||
                payload is DragPayload.FolderShortcut ||
                payload is DragPayload.FolderContact ||
                payload is DragPayload.FolderSubfolder
            )

    val isOverHomeCanvas: Boolean
        get() = when (payload) {
            is DragPayload.HomeApp,
            is DragPayload.HomeFolder,
            is DragPayload.HomeResizable,
            is DragPayload.HomePinnedShortcut,
            is DragPayload.HomeContact -> hasEnteredDragMode
            is DragPayload.DrawerFolder,
            is DragPayload.DrawerApp,
            is DragPayload.DrawerShortcut,
            is DragPayload.DrawerContact -> hasEnteredDragMode && promotedToHome
            is DragPayload.FolderApp ->
                hasEnteredDragMode && (payload.fromLocation == FolderLocation.HOME || promotedToHome)
            is DragPayload.FolderShortcut ->
                hasEnteredDragMode && (payload.fromLocation == FolderLocation.HOME || promotedToHome)
            is DragPayload.FolderContact ->
                hasEnteredDragMode && (payload.fromLocation == FolderLocation.HOME || promotedToHome)
            is DragPayload.FolderSubfolder ->
                hasEnteredDragMode && (payload.fromLocation == FolderLocation.HOME || promotedToHome)
        }
}
