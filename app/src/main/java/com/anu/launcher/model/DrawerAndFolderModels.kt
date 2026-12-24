package com.anu.launcher.model
import kotlinx.serialization.Serializable

import kotlin.math.ln
import kotlin.math.pow
import androidx.compose.runtime.Immutable

/**
 * Configuration for unified Frecency ("Frequent") ranking across App Drawer,
 * Frequent Smart Folder, and Items widgets.
 */
object FrequentConfig {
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

object UsageKeys {
    const val SHORTCUT_PREFIX = "shortcut:"
    const val CONTACT_PREFIX = "contact:"
    const val FOLDER_PREFIX = "folder:"

    fun forShortcut(shortcutId: String): String = "$SHORTCUT_PREFIX$shortcutId"
    fun forContact(lookupKey: String): String = "$CONTACT_PREFIX$lookupKey"
    fun forFolder(folderId: String): String = "$FOLDER_PREFIX$folderId"

    fun isShortcutKey(key: String): Boolean = key.startsWith(SHORTCUT_PREFIX)
    fun isContactKey(key: String): Boolean = key.startsWith(CONTACT_PREFIX)
    fun isFolderKey(key: String): Boolean = key.startsWith(FOLDER_PREFIX)

    fun shortcutIdFromKey(key: String): String? =
        if (isShortcutKey(key)) key.removePrefix(SHORTCUT_PREFIX).takeIf { it.isNotBlank() } else null

    fun contactLookupKeyFromKey(key: String): String? =
        if (isContactKey(key)) key.removePrefix(CONTACT_PREFIX).takeIf { it.isNotBlank() } else null

    fun folderIdFromKey(key: String): String? =
        if (isFolderKey(key)) key.removePrefix(FOLDER_PREFIX).takeIf { it.isNotBlank() } else null
}

/**
 * Exponentially decaying recency-weighted usage entry for a single item.
 * Effective score at time t is `score * 2^(-(t - lastLaunchMillis) / HALF_LIFE_MILLIS)`.
 * [frecencyScore] blends log-compressed frequency with multi-scale short-term recency decay.
 */
@Immutable
@Serializable
data class ItemUsageStats(
    val score: Double,
    val lastLaunchMillis: Long,
    val totalLaunches: Int = 1
) {
    val isActiveUsage: Boolean
        get() = score.isFinite() && score > 0.0

    fun isRecentLaunchTombstone(usageKey: String, nowMillis: Long): Boolean =
        !UsageKeys.isShortcutKey(usageKey) &&
            !UsageKeys.isContactKey(usageKey) &&
            !UsageKeys.isFolderKey(usageKey) &&
            lastLaunchMillis > 0L &&
            (nowMillis - lastLaunchMillis) in 0L until NewlyInstalledConfig.WINDOW_MS

    fun shouldPersist(usageKey: String, nowMillis: Long): Boolean =
        isActiveUsage || isRecentLaunchTombstone(usageKey, nowMillis)

    fun effectiveScore(nowMillis: Long = System.currentTimeMillis()): Double {
        if (score <= 0.0 || !score.isFinite()) return 0.0
        val elapsedMs = (nowMillis - lastLaunchMillis).coerceAtLeast(0L).toDouble()
        val halfLives = elapsedMs / FrequentConfig.HALF_LIFE_MILLIS
        return score * 2.0.pow(-halfLives)
    }

    fun frecencyScore(nowMillis: Long = System.currentTimeMillis()): Double {
        val eff = effectiveScore(nowMillis)
        if (eff < FrequentConfig.MIN_EFFECTIVE_SCORE) return 0.0
        val freqPart = ln(1.0 + eff) * 1.35
        val recPart = if (lastLaunchMillis > 0L) {
            val ageHours = (nowMillis - lastLaunchMillis).coerceAtLeast(0L).toDouble() / 3_600_000.0
            4.2 * 2.0.pow(-ageHours / 1.5) + 1.8 * 2.0.pow(-ageHours / 12.0)
        } else {
            0.0
        }
        return freqPart + recPart
    }
}

object SmartFolders {
    const val FREQUENT_ID = "__smart_most_used__"
    const val FREQUENT_NAME = "Frequent"
    const val NOTIFICATIONS_ID = "__smart_notifications__"
    const val NOTIFICATIONS_NAME = "Notifications"
    const val OTHER_APPS_ID = "__smart_other_apps__"
    const val OTHER_APPS_NAME = "Other"
    const val SMART_FOLDER_APP_LIMIT = 12
    const val MIN_FOLDER_LIMIT = 4
    const val MAX_FOLDER_LIMIT = 32
    const val FOLDER_LIMIT_STEP = 2

    fun isFrequentFolder(folderId: String): Boolean = folderId == FREQUENT_ID

    fun isNotificationsFolder(folderId: String): Boolean = folderId == NOTIFICATIONS_ID

    fun isOtherAppsFolder(folderId: String): Boolean = folderId == OTHER_APPS_ID

    fun isSmartFolder(folderId: String): Boolean =
        folderId == FREQUENT_ID || folderId == NOTIFICATIONS_ID || folderId == OTHER_APPS_ID

    fun personalAndCloneAppKeys(appsByKey: Map<String, AppInfo>): Set<String> =
        appsByKey.values
            .asSequence()
            .filter { it.profileType == AppProfileType.PERSONAL || it.profileType == AppProfileType.CLONE }
            .mapTo(LinkedHashSet()) { it.key }
}

@Serializable
enum class FolderPreviewStyle(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    GRID_2X2("grid_2x2", "2×2"),
    GRID_3X3("grid_3x3", "3×3"),
    APP_LIBRARY("app_library", "App Library");

    companion object {
        fun fromStorageKey(key: String?): FolderPreviewStyle = enumFromStorageKey(key, GRID_2X2)
    }
}

object DrawerLayoutConfig {
    const val DEFAULT_AZ_PAD_WIDTH_PERCENT = 75
    const val MIN_AZ_PAD_WIDTH_PERCENT = 60
    const val MAX_AZ_PAD_WIDTH_PERCENT = 100
    const val AZ_PAD_WIDTH_STEP_PERCENT = 5
}

@Serializable
enum class DrawerSearchBarPosition(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    TOP("top", "Top"),
    BOTTOM("bottom", "Bottom");

    companion object {
        fun fromStorageKey(key: String?): DrawerSearchBarPosition = enumFromStorageKey(key, TOP)
    }
}

@Serializable
enum class DrawerKeyboardMode(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    SYSTEM("system", "System"),
    QWERTY("qwerty", "QWERTY"),
    T9("t9", "T9");

    companion object {
        fun fromStorageKey(key: String?): DrawerKeyboardMode = enumFromStorageKey(key, SYSTEM)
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

@Serializable
enum class FolderSortMode(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    USER_DEFINED("user_defined", "User-defined"),
    NAME("name", "Name (A–Z)"),
    USAGE("usage", "Usage");

    companion object {
        fun fromStorageKey(key: String?): FolderSortMode = enumFromStorageKey(key, USER_DEFINED)

        fun fromStorageKeyOrNull(key: String?): FolderSortMode? = enumFromStorageKeyOrNull(key)
    }
}

object FolderItemOrderKeys {
    fun forFolder(folderId: String): String = "folder:$folderId"
    fun forApp(appKey: String): String = "app:$appKey"
    fun forShortcut(shortcutId: String): String = "shortcut:$shortcutId"
    fun forContact(lookupKey: String): String = "contact:$lookupKey"
}

object DrawerPinnedItemKeys {
    const val APP_PREFIX = "app:"
    const val SHORTCUT_PREFIX = "shortcut:"
    const val CONTACT_PREFIX = "contact:"

    fun forApp(appKey: String): String = "$APP_PREFIX$appKey"
    fun forShortcut(shortcutId: String): String = "$SHORTCUT_PREFIX$shortcutId"
    fun forContact(lookupKey: String): String = "$CONTACT_PREFIX$lookupKey"

    fun appKeyFrom(token: String): String? =
        if (token.startsWith(APP_PREFIX)) token.removePrefix(APP_PREFIX).takeIf { it.isNotBlank() } else null

    fun shortcutIdFrom(token: String): String? =
        if (token.startsWith(SHORTCUT_PREFIX)) token.removePrefix(SHORTCUT_PREFIX).takeIf { it.isNotBlank() } else null

    fun contactLookupKeyFrom(token: String): String? =
        if (token.startsWith(CONTACT_PREFIX)) token.removePrefix(CONTACT_PREFIX).takeIf { it.isNotBlank() } else null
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

enum class DrawerFilterMode(
    val label: String
) {
    ALL("All"),
    FOLDERS("Folders"),
    ADDED("Added"),
    HIDDEN("Hidden")
}

@Serializable
enum class DrawerSortMode(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    SMART("smart", "Smart"),
    NAME("name", "Name"),
    RECENTLY_INSTALLED("recently_installed", "Recently Installed"),
    RECENTLY_UPDATED("recently_updated", "Recently Updated");

    companion object {
        fun fromStorageKey(key: String?): DrawerSortMode = enumFromStorageKey(key, SMART)
    }
}

@Serializable
enum class DrawerViewType(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    GRID("grid", "Grid"),
    APP_LIBRARY("app_library", "App Library");

    companion object {
        fun fromStorageKey(key: String?): DrawerViewType = enumFromStorageKey(key, GRID)
    }
}

@Serializable
enum class DrawerBrowseSection(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    NEWLY_INSTALLED("newly_installed", "Newly Installed"),
    NOTIFICATIONS("notifications", "Notifications"),
    FAVOURITES("favourites", "Favourites"),
    FREQUENT("frequent", "Frequent"),
    FOLDERS("folders", "Folders"),
    APPS("apps", "Apps");

    companion object {
        val DEFAULT_ORDER: List<DrawerBrowseSection> = listOf(
            NEWLY_INSTALLED,
            NOTIFICATIONS,
            FAVOURITES,
            FREQUENT,
            FOLDERS,
            APPS
        )

        fun fromStorageKeyOrNull(key: String?): DrawerBrowseSection? = when (key) {
            "recent_most_used", "frequent" -> FREQUENT
            else -> enumFromStorageKeyOrNull(key)
        }

        fun sanitizeOrder(raw: List<DrawerBrowseSection>?): List<DrawerBrowseSection> =
            sanitizeEnumOrder(raw, DEFAULT_ORDER)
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

sealed interface FrequentEntry {
    val usageKey: String

    @Immutable
    data class App(val appKey: String) : FrequentEntry {
        override val usageKey: String get() = appKey
    }

    @Immutable
    data class Shortcut(val shortcutId: String) : FrequentEntry {
        override val usageKey: String get() = UsageKeys.forShortcut(shortcutId)
    }

    @Immutable
    data class Contact(val contact: CachedContact) : FrequentEntry {
        override val usageKey: String get() = UsageKeys.forContact(contact.lookupKey)
    }

    @Immutable
    data class Folder(val folderId: String) : FrequentEntry {
        override val usageKey: String get() = UsageKeys.forFolder(folderId)
    }
}

@Immutable
data class HiddenFolderItemsInDrawer(
    val appKeys: Set<String> = emptySet(),
    val shortcutIds: Set<String> = emptySet(),
    val contactLookupKeys: Set<String> = emptySet(),
    val nestedFolderIds: Set<String> = emptySet()
)


