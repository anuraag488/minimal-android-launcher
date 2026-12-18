package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import android.content.Context
import com.anu.launcher.model.AppUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderIconCategory
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.FolderWidget
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.util.UUID

@Serializable
private data class AppUsageStatsDto(
    val score: Double = 0.0,
    val lastLaunchMillis: Long? = null,
    val totalLaunches: Int = 1
)

@Serializable
private data class RecentSearchItemDto(
    val type: String = "",
    val ref: String = ""
)

@Serializable
private data class PinnedShortcutDto(
    val id: String = "",
    val label: String = "",
    val packageName: String = "",
    val shortcutId: String? = null,
    val intentUri: String? = null,
    val iconBase64: String? = null,
    val popupWidgetId: Int? = null,
    val popupWidgetProvider: String? = null,
    val popupWidgetHeightDp: Int? = null
)

@Serializable
private data class CachedContactDto(
    val lookupKey: String = "",
    val contactId: Long = -1L,
    val displayName: String = "",
    val primaryPhone: String? = null,
    val photoUri: String? = null
)

@Serializable
private data class FolderWidgetDto(
    val id: String = "",
    val appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val heightDp: Int = 160,
    val providerComponent: String? = null,
    val removePadding: Boolean? = null
)

@Serializable
private data class LauncherFolderDto(
    val id: String = "",
    val name: String = "",
    val appKeys: List<String> = emptyList(),
    val widgets: List<FolderWidgetDto> = emptyList(),
    val shortcutIds: List<String> = emptyList(),
    val contactLookupKeys: List<String> = emptyList(),
    val childFolderIds: List<String> = emptyList(),
    val sortMode: String? = null,
    val gridColumns: Int? = null,
    val gridRows: Int? = null,
    val showSections: Boolean? = null,
    val customItemOrder: List<String> = emptyList(),
    val iconCategory: String? = null,
    val iconColorArgb: Int? = null
)

@Serializable
private data class LauncherTelemetryDto(
    val appUsageStats: Map<String, AppUsageStatsDto> = emptyMap(),
    val recentSearchItems: List<RecentSearchItemDto> = emptyList()
)

@Serializable
private data class LauncherStateDto(
    val settings: LauncherSettingsDto? = null,
    val folders: List<LauncherFolderDto> = emptyList(),
    val drawerFolderIds: List<String> = emptyList(),
    val drawerShortcutIds: List<String> = emptyList(),
    val drawerContactLookupKeys: List<String> = emptyList(),
    val pinnedDrawerItemOrder: List<String> = emptyList(),
    val hiddenDrawerItemKeys: List<String> = emptyList(),
    val pages: List<HomePageDto> = emptyList(),
    val primaryPageIndex: Int = 0,
    val appUsageStats: Map<String, AppUsageStatsDto>? = null,
    val pinnedShortcuts: List<PinnedShortcutDto> = emptyList(),
    val cachedContacts: List<CachedContactDto> = emptyList(),
    val rememberedAppLabels: Map<String, String> = emptyMap(),
    val recentSearchItems: List<RecentSearchItemDto>? = null,
    val notificationRules: List<NotificationRuleDto> = emptyList(),
    val notificationCardContainers: List<NotificationCardItemContainerDto> = emptyList(),
    val smartHubWidgets: List<SmartHubWidgetDto> = emptyList(),
    val backupFormat: String? = null,
    val backupVersion: Int? = null,
    val exportedAtMillis: Long? = null
)

class LauncherStorage(context: Context) {

    private val appContext = context.applicationContext
    private val stateFile = File(appContext.filesDir, "launcher_state.json")

    init {
        LauncherLogger.init(appContext)
    }

    private val backupFile = File(appContext.filesDir, "launcher_state.json.bak")
    private val tempFile = File(appContext.filesDir, "launcher_state.json.tmp")
    private val telemetryFile = File(appContext.filesDir, "launcher_telemetry.json")
    private val telemetryTempFile = File(appContext.filesDir, "launcher_telemetry.json.tmp")

    fun lastModifiedMillis(): Long = synchronized(ioLock) {
        if (stateFile.exists()) stateFile.lastModified() else 0L
    }

    fun load(): LauncherState = synchronized(ioLock) {
        val baseState = AtomicJsonFileStore.readParsedWithBackup(
            primaryFile = stateFile,
            backupFile = backupFile,
            onPrimaryError = { err ->
                LauncherLogger.e(TAG, "Failed to load primary launcher_state.json; trying backup", err)
            },
            onBackupError = { err ->
                LauncherLogger.e(TAG, "Failed to load backup launcher_state.json.bak; falling back to default state", err)
            }
        ) { raw ->
            parseJson(raw).getOrThrow()
        } ?: LauncherState()

        val telemetry = loadTelemetryIfPresent(baseState) ?: return@synchronized baseState
        baseState.copy(
            appUsageStats = telemetry.first,
            recentSearchItems = telemetry.second
        )
    }

    fun loadWithTimestamp(): Pair<LauncherState, Long> = synchronized(ioLock) {
        load() to lastModifiedMillis()
    }

    fun save(state: LauncherState): Long = synchronized(ioLock) {
        if (!telemetryFile.exists() && (state.appUsageStats.isNotEmpty() || state.recentSearchItems.isNotEmpty())) {
            saveTelemetry(state)
        }
        runCatching {
            val payload = LauncherJson.codec.encodeToString(
                state.toStorageDto(
                    resolveProvider = null,
                    includeTelemetry = false,
                    includeApiKeys = true
                )
            )
            AtomicJsonFileStore.writeAtomicUtf8(
                targetFile = stateFile,
                tempFile = tempFile,
                payload = payload,
                backupFile = backupFile
            )
        }.onFailure { err ->
            LauncherLogger.e(TAG, "Failed to save launcher_state.json", err)
        }.getOrDefault(if (stateFile.exists()) stateFile.lastModified() else 0L)
    }

    /**
     * Persists volatile launch-usage stats and recent searches into a dedicated lightweight file
     * without rewriting or backing up the full launcher_state.json layout.
     */
    fun saveTelemetry(state: LauncherState) = synchronized(telemetryLock) {
        runCatching {
            val dto = LauncherTelemetryDto(
                appUsageStats = state.appUsageStats.toUsageStatsDtos(),
                recentSearchItems = state.recentSearchItems.toRecentSearchDtos()
            )
            AtomicJsonFileStore.writeAtomicUtf8(
                targetFile = telemetryFile,
                tempFile = telemetryTempFile,
                payload = LauncherJson.codec.encodeToString(dto)
            )
        }.onFailure { err ->
            LauncherLogger.e(TAG, "Failed to save launcher_telemetry.json", err)
        }
    }

    private fun loadTelemetryIfPresent(
        baseState: LauncherState
    ): Pair<Map<String, AppUsageStats>, List<RecentSearchItem>>? = synchronized(telemetryLock) {
        if (!telemetryFile.exists()) return@synchronized null
        runCatching {
            val dto = LauncherJson.codec.decodeFromString<LauncherTelemetryDto>(
                telemetryFile.readText(Charsets.UTF_8)
            )
            val stats = dto.appUsageStats.toDomainUsageStats()
            val recents = dto.recentSearchItems.toDomainRecentSearchItems(
                shortcutsMap = baseState.pinnedShortcuts,
                foldersMap = baseState.folders,
                contactsMap = baseState.cachedContacts
            )
            stats to recents
        }.onFailure { err ->
            LauncherLogger.e(TAG, "Failed to load launcher_telemetry.json; using fallback telemetry", err)
        }.getOrNull()
    }

    /**
     * Performs an atomic read-modify-write under [ioLock] so background receivers (such as
     * InstallShortcutReceiver) cannot interleave between load() and save().
     */
    fun updateLocked(transform: (LauncherState) -> LauncherState): Long = synchronized(ioLock) {
        val current = load()
        val updated = transform(current)
        if (updated === current || updated == current) {
            lastModifiedMillis()
        } else {
            save(updated)
        }
    }

    fun exportBackupJson(
        state: LauncherState,
        resolveProvider: (Int) -> String?,
        includeApiKeys: Boolean = false
    ): String {
        val dto = state.toStorageDto(
            resolveProvider = resolveProvider,
            includeTelemetry = true,
            includeApiKeys = includeApiKeys,
            backupFormat = BACKUP_FORMAT,
            backupVersion = BACKUP_VERSION,
            exportedAtMillis = System.currentTimeMillis()
        )
        return LauncherJson.pretty.encodeToString(dto)
    }

    fun parseBackupJson(rawJson: String): Result<LauncherState> = parseJson(rawJson, requireLauncherKeys = true)

    private fun parseJson(
        rawJson: String,
        requireLauncherKeys: Boolean = false
    ): Result<LauncherState> = runCatching {
        val rootElement = LauncherJson.codec.parseToJsonElement(rawJson).jsonObject
        if (requireLauncherKeys) {
            val hasRecognizedKey = rootElement.containsKey("pages") ||
                rootElement.containsKey("folders") ||
                rootElement.containsKey("settings") ||
                (rootElement["backupFormat"] as? JsonPrimitive)?.contentOrNull == BACKUP_FORMAT
            require(hasRecognizedKey) { "File is not a valid Minimal Launcher backup" }
            val backupVersion = (rootElement["backupVersion"] as? JsonPrimitive)?.intOrNull ?: 0
            if (backupVersion > BACKUP_VERSION) {
                LauncherLogger.w(
                    TAG,
                    "Restoring backup from newer format v$backupVersion (supported v$BACKUP_VERSION); unknown fields will be ignored"
                )
            }
        }

        val dto = LauncherJson.codec.decodeFromJsonElement<LauncherStateDto>(rootElement)
        val settings = dto.settings.toDomain()
        if (!requireLauncherKeys) {
            LauncherLogger.mirrorDebugToLogcat = settings.enableDebugLogging
        }

        val shortcutsMap = linkedMapOf<String, PinnedShortcut>()
        for (sc in dto.pinnedShortcuts) {
            if (sc.id.isBlank()) continue
            val shortcutId = sc.shortcutId?.takeIf { it.isNotBlank() }
            val intentUri = sc.intentUri?.takeIf { it.isNotBlank() }
            val iconBase64 = sc.iconBase64?.takeIf { it.isNotBlank() }
            val popupWidgetId = sc.popupWidgetId ?: AppWidgetManager.INVALID_APPWIDGET_ID
            val popupWidgetProvider = sc.popupWidgetProvider?.takeIf { it.isNotBlank() }
            val popupWidgetHeightDp = (sc.popupWidgetHeightDp ?: LauncherBuiltinShortcuts.DEFAULT_POPUP_WIDGET_HEIGHT_DP)
                .coerceIn(
                    LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
                    LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
                )
            if (shortcutId != null || intentUri != null || popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || popupWidgetProvider != null) {
                shortcutsMap[sc.id] = PinnedShortcut(
                    id = sc.id,
                    label = sc.label.ifBlank { "Shortcut" },
                    packageName = sc.packageName,
                    shortcutId = shortcutId,
                    intentUri = intentUri,
                    iconBase64 = iconBase64,
                    popupWidgetId = popupWidgetId,
                    popupWidgetProvider = popupWidgetProvider,
                    popupWidgetHeightDp = popupWidgetHeightDp
                )
            }
        }

        val contactsMap = linkedMapOf<String, CachedContact>()
        for (c in dto.cachedContacts) {
            if (c.lookupKey.isBlank() || c.displayName.isBlank() || c.contactId <= 0L) continue
            contactsMap[c.lookupKey] = CachedContact(
                lookupKey = c.lookupKey,
                contactId = c.contactId,
                displayName = c.displayName,
                primaryPhone = c.primaryPhone?.takeIf { it.isNotBlank() },
                photoUri = c.photoUri?.takeIf { it.isNotBlank() }
            )
        }

        val foldersMap = linkedMapOf<String, LauncherFolder>()
        val rawChildFolderIds = linkedMapOf<String, List<String>>()
        for (f in dto.folders) {
            if (f.id.isBlank()) continue
            val folderWidgets = f.widgets.mapNotNull { w ->
                val providerComponent = w.providerComponent?.takeIf { it.isNotBlank() }
                if (w.appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID && providerComponent == null) {
                    return@mapNotNull null
                }
                FolderWidget(
                    id = w.id.ifBlank { UUID.randomUUID().toString() },
                    appWidgetId = w.appWidgetId,
                    heightDp = w.heightDp.coerceIn(90, 480),
                    providerComponent = providerComponent,
                    removePadding = w.removePadding
                )
            }
            val childIds = f.childFolderIds
                .filter { it.isNotBlank() && it != f.id }
                .distinct()
            if (childIds.isNotEmpty()) {
                rawChildFolderIds[f.id] = childIds
            }
            foldersMap[f.id] = LauncherFolder(
                id = f.id,
                name = f.name.ifBlank { "Folder" },
                appKeys = f.appKeys.filter { it.isNotBlank() },
                widgets = folderWidgets,
                shortcutIds = f.shortcutIds.filter { it in shortcutsMap },
                contactLookupKeys = f.contactLookupKeys.filter { it in contactsMap },
                childFolderIds = emptyList(),
                sortMode = f.sortMode?.let { FolderSortMode.fromStorageKeyOrNull(it) },
                gridColumns = f.gridColumns?.let { FolderGridConfig.sanitizeColumns(it) },
                gridRows = f.gridRows?.let { FolderGridConfig.sanitizeRows(it) },
                showSections = f.showSections,
                customItemOrder = f.customItemOrder.filter { it.isNotBlank() }.distinct(),
                iconCategory = f.iconCategory?.let { FolderIconCategory.fromStorageKeyOrNull(it)?.storageKey },
                iconColorArgb = f.iconColorArgb
            )
        }
        // Second pass: attach valid, acyclic nested childFolderIds
        if (rawChildFolderIds.isNotEmpty()) {
            fun wouldCreateCycle(parentId: String, childId: String): Boolean {
                if (parentId == childId) return true
                val visited = HashSet<String>()
                val queue = ArrayDeque<String>()
                queue.add(childId)
                visited.add(childId)
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    val curChildren = foldersMap[cur]?.childFolderIds.orEmpty()
                    for (next in curChildren) {
                        if (next == parentId) return true
                        if (visited.add(next)) queue.addLast(next)
                    }
                }
                return false
            }
            rawChildFolderIds.forEach { (parentId, candidateChildren) ->
                val parent = foldersMap[parentId] ?: return@forEach
                val validChildren = mutableListOf<String>()
                for (cid in candidateChildren) {
                    if (cid in foldersMap && !SmartFolders.isSmartFolder(cid) && !wouldCreateCycle(parentId, cid)) {
                        validChildren.add(cid)
                    }
                }
                if (validChildren.isNotEmpty()) {
                    foldersMap[parentId] = parent.copy(childFolderIds = validChildren)
                }
            }
        }

        val drawerFolderIds = dto.drawerFolderIds.filter { it in foldersMap }.distinct()
        val drawerShortcutIds = dto.drawerShortcutIds.filter { it in shortcutsMap }.distinct()
        val drawerContactLookupKeys = dto.drawerContactLookupKeys.filter { it in contactsMap }.distinct()
        val pinnedDrawerItemOrder = dto.pinnedDrawerItemOrder.filter { token ->
            val ak = DrawerPinnedItemKeys.appKeyFrom(token)
            val sid = DrawerPinnedItemKeys.shortcutIdFrom(token)
            ak != null || (sid != null && sid in shortcutsMap)
        }.distinct()

        val drawerFolderSet = drawerFolderIds.toSet()
        val drawerShortcutSet = drawerShortcutIds.toSet()
        val drawerContactSet = drawerContactLookupKeys.toSet()
        val hiddenDrawerItemKeys = dto.hiddenDrawerItemKeys.filterTo(linkedSetOf()) { token ->
            if (token.isBlank()) return@filterTo false
            val fid = DrawerHiddenItemKeys.folderIdFrom(token)
            val sid = DrawerHiddenItemKeys.shortcutIdFrom(token)
            val lk = DrawerHiddenItemKeys.contactLookupKeyFrom(token)
            when {
                fid != null -> fid in drawerFolderSet
                sid != null -> sid in drawerShortcutSet
                lk != null -> lk in drawerContactSet
                else -> true
            }
        }

        val pages = dto.pages.toDomainHomePages(foldersMap, shortcutsMap, contactsMap, settings)
        val usageStats = dto.appUsageStats.orEmpty().toDomainUsageStats()
        val recentSearchItems = dto.recentSearchItems.orEmpty().toDomainRecentSearchItems(
            shortcutsMap = shortcutsMap,
            foldersMap = foldersMap,
            contactsMap = contactsMap
        )
        val notificationRules = dto.notificationRules.toDomainNotificationRules()
        val notificationCardContainers = dto.notificationCardContainers.toDomainContainers()
        val smartHubWidgets = dto.smartHubWidgets.toDomainSmartHubWidgets()

        val rememberedAppLabels = linkedMapOf<String, String>()
        dto.rememberedAppLabels.forEach { (appKey, label) ->
            val trimmed = label.trim()
            if (appKey.isNotBlank() && trimmed.isNotEmpty()) {
                rememberedAppLabels[appKey] = trimmed
            }
        }

        LauncherState(
            folders = foldersMap,
            drawerFolderIds = drawerFolderIds,
            drawerShortcutIds = drawerShortcutIds,
            drawerContactLookupKeys = drawerContactLookupKeys,
            pinnedDrawerItemOrder = pinnedDrawerItemOrder,
            hiddenDrawerItemKeys = hiddenDrawerItemKeys,
            pages = pages,
            primaryPageIndex = dto.primaryPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
            settings = settings,
            appUsageStats = usageStats,
            pinnedShortcuts = shortcutsMap,
            cachedContacts = contactsMap,
            rememberedAppLabels = rememberedAppLabels,
            recentSearchItems = recentSearchItems,
            notificationRules = notificationRules,
            notificationCardContainers = notificationCardContainers,
            smartHubWidgets = smartHubWidgets
        )
    }

    private fun Map<String, AppUsageStatsDto>.toDomainUsageStats(): Map<String, AppUsageStats> {
        if (isEmpty()) return emptyMap()
        val nowMillis = System.currentTimeMillis()
        val result = linkedMapOf<String, AppUsageStats>()
        forEach { (appKey, entry) ->
            if (appKey.isNotBlank() && entry.score.isFinite() && entry.score > 0.0) {
                result[appKey] = AppUsageStats(
                    score = entry.score,
                    lastLaunchMillis = (entry.lastLaunchMillis ?: nowMillis).coerceAtLeast(0L),
                    totalLaunches = entry.totalLaunches.coerceAtLeast(1)
                )
            }
        }
        return result
    }

    private fun List<RecentSearchItemDto>.toDomainRecentSearchItems(
        shortcutsMap: Map<String, PinnedShortcut>,
        foldersMap: Map<String, LauncherFolder>,
        contactsMap: Map<String, CachedContact>
    ): List<RecentSearchItem> {
        if (isEmpty()) return emptyList()
        val seen = HashSet<String>()
        return buildList {
            for (r in this@toDomainRecentSearchItems) {
                if (r.ref.isBlank()) continue
                val parsed: RecentSearchItem? = when (r.type) {
                    "app" -> RecentSearchItem.App(r.ref)
                    "shortcut" -> if (r.ref in shortcutsMap) RecentSearchItem.Shortcut(r.ref) else null
                    "folder" -> if (r.ref in foldersMap || SmartFolders.isSmartFolder(r.ref)) RecentSearchItem.Folder(r.ref) else null
                    "contact" -> if (r.ref in contactsMap) RecentSearchItem.Contact(r.ref) else null
                    else -> null
                }
                if (parsed != null && seen.add(parsed.id) && size < RecentSearchConfig.STORAGE_MAX_ITEMS) {
                    add(parsed)
                }
            }
        }
    }

    private fun Map<String, AppUsageStats>.toUsageStatsDtos(): Map<String, AppUsageStatsDto> {
        val result = linkedMapOf<String, AppUsageStatsDto>()
        forEach { (appKey, stats) ->
            if (appKey.isNotBlank() && stats.score.isFinite() && stats.score > 0.0) {
                result[appKey] = AppUsageStatsDto(
                    score = stats.score,
                    lastLaunchMillis = stats.lastLaunchMillis,
                    totalLaunches = stats.totalLaunches
                )
            }
        }
        return result
    }

    private fun List<RecentSearchItem>.toRecentSearchDtos(): List<RecentSearchItemDto> =
        take(RecentSearchConfig.STORAGE_MAX_ITEMS).map { item ->
            when (item) {
                is RecentSearchItem.App -> RecentSearchItemDto(type = "app", ref = item.appKey)
                is RecentSearchItem.Shortcut -> RecentSearchItemDto(type = "shortcut", ref = item.shortcutId)
                is RecentSearchItem.Folder -> RecentSearchItemDto(type = "folder", ref = item.folderId)
                is RecentSearchItem.Contact -> RecentSearchItemDto(type = "contact", ref = item.lookupKey)
            }
        }

    private fun LauncherState.toStorageDto(
        resolveProvider: ((Int) -> String?)?,
        includeTelemetry: Boolean,
        includeApiKeys: Boolean,
        backupFormat: String? = null,
        backupVersion: Int? = null,
        exportedAtMillis: Long? = null
    ): LauncherStateDto {
        val folderDtos = folders.values.map { folder ->
            LauncherFolderDto(
                id = folder.id,
                name = folder.name,
                appKeys = folder.appKeys,
                widgets = folder.widgets.map { fw ->
                    FolderWidgetDto(
                        id = fw.id,
                        appWidgetId = fw.appWidgetId,
                        heightDp = fw.heightDp,
                        providerComponent = (fw.providerComponent ?: resolveProvider?.invoke(fw.appWidgetId))
                            ?.takeIf { it.isNotBlank() },
                        removePadding = fw.removePadding
                    )
                },
                shortcutIds = folder.shortcutIds,
                contactLookupKeys = folder.contactLookupKeys,
                childFolderIds = folder.childFolderIds,
                sortMode = folder.sortMode?.storageKey,
                gridColumns = folder.gridColumns,
                gridRows = folder.gridRows,
                showSections = folder.showSections,
                customItemOrder = folder.customItemOrder,
                iconCategory = folder.iconCategory?.takeIf { it.isNotBlank() },
                iconColorArgb = folder.iconColorArgb
            )
        }

        val shortcutDtos = pinnedShortcuts.values.map { sc ->
            val isPopup = LauncherBuiltinShortcuts.isPopupWidget(sc)
            val resolvedPopupProvider = if (isPopup) {
                (sc.popupWidgetProvider ?: if (sc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) resolveProvider?.invoke(sc.popupWidgetId) else null)
                    ?.takeIf { it.isNotBlank() }
            } else {
                null
            }
            PinnedShortcutDto(
                id = sc.id,
                label = sc.label,
                packageName = sc.packageName,
                shortcutId = sc.shortcutId?.takeIf { it.isNotBlank() },
                intentUri = sc.intentUri?.takeIf { it.isNotBlank() },
                iconBase64 = sc.iconBase64?.takeIf { it.isNotBlank() },
                popupWidgetId = if (isPopup) sc.popupWidgetId else null,
                popupWidgetProvider = resolvedPopupProvider,
                popupWidgetHeightDp = if (isPopup) {
                    sc.popupWidgetHeightDp.coerceIn(
                        LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
                        LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
                    )
                } else {
                    null
                }
            )
        }

        val contactDtos = cachedContacts.values.map { c ->
            CachedContactDto(
                lookupKey = c.lookupKey,
                contactId = c.contactId,
                displayName = c.displayName,
                primaryPhone = c.primaryPhone?.takeIf { it.isNotBlank() },
                photoUri = c.photoUri?.takeIf { it.isNotBlank() }
            )
        }

        val cleanRemembered = rememberedAppLabels.filter { (k, v) -> k.isNotBlank() && v.isNotBlank() }

        return LauncherStateDto(
            settings = settings.toDto(includeApiKeys = includeApiKeys),
            folders = folderDtos,
            drawerFolderIds = drawerFolderIds,
            drawerShortcutIds = drawerShortcutIds,
            drawerContactLookupKeys = drawerContactLookupKeys,
            pinnedDrawerItemOrder = orderedPinnedDrawerItemTokens(),
            hiddenDrawerItemKeys = hiddenDrawerItemKeys.toList(),
            pages = pages.toHomePageDtos(resolveProvider),
            primaryPageIndex = safePrimaryPageIndex,
            appUsageStats = if (includeTelemetry) appUsageStats.toUsageStatsDtos() else null,
            pinnedShortcuts = shortcutDtos,
            cachedContacts = contactDtos,
            rememberedAppLabels = cleanRemembered,
            recentSearchItems = if (includeTelemetry) recentSearchItems.toRecentSearchDtos() else null,
            notificationRules = notificationRules.toNotificationRuleDtos(),
            notificationCardContainers = notificationCardContainers.toContainerDtos(),
            smartHubWidgets = smartHubWidgets.toSmartHubWidgetDtos(resolveProvider),
            backupFormat = backupFormat,
            backupVersion = backupVersion,
            exportedAtMillis = exportedAtMillis
        )
    }

    companion object {
        private const val TAG = "LauncherStorage"
        private val ioLock = Any()
        private val telemetryLock = Any()
        const val BACKUP_FORMAT = "minimal-launcher-backup"
        const val BACKUP_VERSION = 4
    }
}
