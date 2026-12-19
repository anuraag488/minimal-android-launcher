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
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import com.anu.launcher.model.ContactDefaultAction
import com.anu.launcher.model.ContactDefaultActionType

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
            AtomicJsonFileStore.writeAtomicUtf8(
                targetFile = stateFile,
                tempFile = tempFile,
                payload = toJsonObject(state, resolveProvider = null, includeTelemetry = false).toString(),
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
            val root = JSONObject().apply {
                put("appUsageStats", usageStatsToJson(state.appUsageStats))
                put("recentSearchItems", recentSearchItemsToJson(state.recentSearchItems))
            }
            AtomicJsonFileStore.writeAtomicUtf8(
                targetFile = telemetryFile,
                tempFile = telemetryTempFile,
                payload = root.toString()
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
            val root = JSONObject(telemetryFile.readText(Charsets.UTF_8))
            val stats = parseUsageStatsJson(root.optJSONObject("appUsageStats"))
            val recents = parseRecentSearchItemsJson(
                rArr = root.optJSONArray("recentSearchItems"),
                shortcutsMap = baseState.pinnedShortcuts,
                foldersMap = baseState.folders,
                contactsMap = baseState.cachedContacts
            )
            stats to recents
        }.onFailure { err ->
            LauncherLogger.e(TAG, "Failed to load launcher_telemetry.json; using fallback telemetry", err)
        }.getOrNull()
    }

    fun exportBackupJson(
        state: LauncherState,
        resolveProvider: (Int) -> String?,
        includeApiKeys: Boolean = false
    ): String {
        val root = toJsonObject(state, resolveProvider = resolveProvider, includeTelemetry = true)
        if (!includeApiKeys) {
            root.optJSONObject("settings")?.apply {
                remove("weatherApiKey")
                remove("openWeatherApiKey")
            }
        }
        root.put("backupFormat", BACKUP_FORMAT)
        root.put("backupVersion", BACKUP_VERSION)
        root.put("exportedAtMillis", System.currentTimeMillis())
        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): Result<LauncherState> = parseJson(rawJson, requireLauncherKeys = true)

    private fun parseJson(
        rawJson: String,
        requireLauncherKeys: Boolean = false
    ): Result<LauncherState> = runCatching {
        val root = JSONObject(rawJson)
        if (requireLauncherKeys) {
            val hasRecognizedKey = root.has("pages") ||
                root.has("folders") ||
                root.has("settings") ||
                root.optString("backupFormat") == BACKUP_FORMAT
            require(hasRecognizedKey) { "File is not a valid Minimal Launcher backup" }
            val backupVersion = root.optInt("backupVersion", 0)
            if (backupVersion > BACKUP_VERSION) {
                LauncherLogger.w(
                    TAG,
                    "Restoring backup from newer format v$backupVersion (supported v$BACKUP_VERSION); unknown fields will be ignored"
                )
            }
        }

        val settings = parseLauncherSettingsJson(root.optJSONObject("settings"))
        if (!requireLauncherKeys) {
            LauncherLogger.mirrorDebugToLogcat = settings.enableDebugLogging
        }

        val shortcutsMap = linkedMapOf<String, PinnedShortcut>()
        val shortcutsArray = root.optJSONArray("pinnedShortcuts") ?: JSONArray()
        for (i in 0 until shortcutsArray.length()) {
            val obj = shortcutsArray.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            val label = obj.optString("label").ifBlank { "Shortcut" }
            val packageName = obj.optString("packageName")
            val shortcutId = obj.optString("shortcutId").takeIf { it.isNotBlank() }
            val intentUri = obj.optString("intentUri").takeIf { it.isNotBlank() }
            val iconBase64 = obj.optString("iconBase64").takeIf { it.isNotBlank() }
            val popupWidgetId = obj.optInt("popupWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
            val popupWidgetProvider = obj.optString("popupWidgetProvider").takeIf { it.isNotBlank() }
            val popupWidgetHeightDp = obj.optInt(
                "popupWidgetHeightDp",
                LauncherBuiltinShortcuts.DEFAULT_POPUP_WIDGET_HEIGHT_DP
            ).coerceIn(
                LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
                LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
            )
            if (shortcutId != null || intentUri != null || popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || popupWidgetProvider != null) {
                shortcutsMap[id] = PinnedShortcut(
                    id = id,
                    label = label,
                    packageName = packageName,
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
        val contactsArr = root.optJSONArray("cachedContacts") ?: JSONArray()
        for (i in 0 until contactsArr.length()) {
            val cObj = contactsArr.optJSONObject(i) ?: continue
            val lookupKey = cObj.optString("lookupKey")
            val contactId = cObj.optLong("contactId", -1L)
            val displayName = cObj.optString("displayName")
            if (lookupKey.isBlank() || displayName.isBlank() || contactId <= 0L) continue
            contactsMap[lookupKey] = CachedContact(
                lookupKey = lookupKey,
                contactId = contactId,
                displayName = displayName,
                primaryPhone = cObj.optString("primaryPhone").takeIf { it.isNotBlank() },
                photoUri = cObj.optString("photoUri").takeIf { it.isNotBlank() }
            )
        }

        val foldersMap = linkedMapOf<String, LauncherFolder>()
        val rawChildFolderIds = linkedMapOf<String, List<String>>()
        val foldersArray = root.optJSONArray("folders") ?: JSONArray()
        for (i in 0 until foldersArray.length()) {
            val obj = foldersArray.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val name = obj.optString("name")
            if (id.isBlank()) continue
            val appKeys = buildList {
                val arr = obj.optJSONArray("appKeys") ?: JSONArray()
                for (j in 0 until arr.length()) {
                    val key = arr.optString(j)
                    if (key.isNotBlank()) add(key)
                }
            }
            val folderWidgets = buildList {
                val wArr = obj.optJSONArray("widgets") ?: JSONArray()
                for (j in 0 until wArr.length()) {
                    val wObj = wArr.optJSONObject(j) ?: continue
                    val wId = wObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val appWidgetId = wObj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
                    val heightDp = wObj.optInt("heightDp", 160).coerceIn(90, 480)
                    val providerComponent = wObj.optStringOrNull("providerComponent")
                    val removePadding = wObj.optBooleanOrNull("removePadding")
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || providerComponent != null) {
                        add(
                            FolderWidget(
                                id = wId,
                                appWidgetId = appWidgetId,
                                heightDp = heightDp,
                                providerComponent = providerComponent,
                                removePadding = removePadding
                            )
                        )
                    }
                }
            }
            val folderShortcutIds = buildList {
                val sArr = obj.optJSONArray("shortcutIds") ?: JSONArray()
                for (j in 0 until sArr.length()) {
                    val sId = sArr.optString(j)
                    if (sId in shortcutsMap) add(sId)
                }
            }
            val folderContactKeys = buildList {
                val cArr = obj.optJSONArray("contactLookupKeys") ?: JSONArray()
                for (j in 0 until cArr.length()) {
                    val lk = cArr.optString(j)
                    if (lk in contactsMap) add(lk)
                }
            }
            val childIds = buildList {
                val chArr = obj.optJSONArray("childFolderIds") ?: JSONArray()
                for (j in 0 until chArr.length()) {
                    val cid = chArr.optString(j)
                    if (cid.isNotBlank() && cid != id) add(cid)
                }
            }.distinct()
            if (childIds.isNotEmpty()) {
                rawChildFolderIds[id] = childIds
            }
            val folderSortMode = obj.optStringOrNull("sortMode")
                ?.let { FolderSortMode.fromStorageKeyOrNull(it) }
            val folderGridCols = obj.optIntOrNull("gridColumns")
                ?.let { FolderGridConfig.sanitizeColumns(it) }
            val folderGridRows = obj.optIntOrNull("gridRows")
                ?.let { FolderGridConfig.sanitizeRows(it) }
            val folderShowSections = obj.optBooleanOrNull("showSections")
            val customOrder = obj.optStringListOrNull("customItemOrder").orEmpty()
            val folderIconCategory = obj.optStringOrNull("iconCategory")
                ?.let { FolderIconCategory.fromStorageKeyOrNull(it)?.storageKey }
            val folderIconColor = obj.optIntOrNull("iconColorArgb")
            foldersMap[id] = LauncherFolder(
                id = id,
                name = name.ifBlank { "Folder" },
                appKeys = appKeys,
                widgets = folderWidgets,
                shortcutIds = folderShortcutIds,
                contactLookupKeys = folderContactKeys,
                childFolderIds = emptyList(),
                sortMode = folderSortMode,
                gridColumns = folderGridCols,
                gridRows = folderGridRows,
                showSections = folderShowSections,
                customItemOrder = customOrder,
                iconCategory = folderIconCategory,
                iconColorArgb = folderIconColor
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
                        foldersMap[parentId] = parent.copy(childFolderIds = validChildren.toList())
                    }
                }
            }
        }

        val drawerFolderIds = buildList {
            val arr = root.optJSONArray("drawerFolderIds") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id in foldersMap) add(id)
            }
        }.distinct()

        val drawerShortcutIds = buildList {
            val arr = root.optJSONArray("drawerShortcutIds") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id in shortcutsMap) add(id)
            }
        }.distinct()

        val drawerContactLookupKeys = buildList {
            val arr = root.optJSONArray("drawerContactLookupKeys") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val lk = arr.optString(i)
                if (lk in contactsMap) add(lk)
            }
        }.distinct()

        val pinnedDrawerItemOrder = buildList {
            val arr = root.optJSONArray("pinnedDrawerItemOrder") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val token = arr.optString(i)
                val ak = DrawerPinnedItemKeys.appKeyFrom(token)
                val sid = DrawerPinnedItemKeys.shortcutIdFrom(token)
                if (ak != null || (sid != null && sid in shortcutsMap)) {
                    add(token)
                }
            }
        }.distinct()

        val drawerFolderSet = drawerFolderIds.toSet()
        val drawerShortcutSet = drawerShortcutIds.toSet()
        val drawerContactSet = drawerContactLookupKeys.toSet()
        val hiddenDrawerItemKeys = buildSet {
            val arr = root.optJSONArray("hiddenDrawerItemKeys") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val token = arr.optString(i)
                if (token.isBlank()) continue
                val fid = DrawerHiddenItemKeys.folderIdFrom(token)
                val sid = DrawerHiddenItemKeys.shortcutIdFrom(token)
                val lk = DrawerHiddenItemKeys.contactLookupKeyFrom(token)
                val keep = when {
                    fid != null -> fid in drawerFolderSet
                    sid != null -> sid in drawerShortcutSet
                    lk != null -> lk in drawerContactSet
                    else -> true
                }
                if (keep) add(token)
            }
        }

        val lockedAppKeys = buildSet {
            val arr = root.optJSONArray("lockedAppKeys") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val key = arr.optString(i).trim()
                if (key.isNotEmpty() && '/' in key) {
                    add(key)
                }
            }
        }

        val pages = parseHomePagesJson(root.optJSONArray("pages"), foldersMap, shortcutsMap, contactsMap, settings)

        val usageStats = parseUsageStatsJson(root.optJSONObject("appUsageStats"))
        val recentSearchItems = parseRecentSearchItemsJson(
            rArr = root.optJSONArray("recentSearchItems"),
            shortcutsMap = shortcutsMap,
            foldersMap = foldersMap,
            contactsMap = contactsMap
        )

        val notificationRules = parseNotificationRulesJson(root.optJSONArray("notificationRules"))
        val notificationCardContainers = parseNotificationCardContainersJson(root.optJSONArray("notificationCardContainers"))
        val smartHubWidgets = parseSmartHubWidgetsJson(root.optJSONArray("smartHubWidgets"))

        val contactDefaultActions = linkedMapOf<String, ContactDefaultAction>()
        val cdaObj = root.optJSONObject("contactDefaultActions")
        if (cdaObj != null) {
            val keys = cdaObj.keys()
            while (keys.hasNext()) {
                val lookupKey = keys.next()
                if (lookupKey.isBlank()) continue
                val entry = cdaObj.optJSONObject(lookupKey) ?: continue
                val type = ContactDefaultActionType.fromStorageKeyOrNull(entry.optString("type")) ?: continue
                val phoneNumber = entry.optString("phoneNumber").trim().takeIf { it.isNotEmpty() }
                val emailAddress = entry.optString("emailAddress").trim().takeIf { it.isNotEmpty() }
                val packageName = entry.optString("packageName").trim().takeIf { it.isNotEmpty() }
                val mimeType = entry.optString("mimeType").trim().takeIf { it.isNotEmpty() }
                val appName = entry.optString("appName").trim().takeIf { it.isNotEmpty() }
                val actionLabel = entry.optString("actionLabel").trim().takeIf { it.isNotEmpty() }
                val valid = when (type) {
                    ContactDefaultActionType.DYNAMIC_APP -> packageName != null && mimeType != null
                    ContactDefaultActionType.EMAIL -> emailAddress != null
                    else -> true
                }
                if (valid) {
                    contactDefaultActions[lookupKey] = ContactDefaultAction(
                        type = type,
                        phoneNumber = phoneNumber,
                        emailAddress = emailAddress,
                        packageName = packageName,
                        mimeType = mimeType,
                        appName = appName,
                        actionLabel = actionLabel
                    )
                }
            }
        }

        val rememberedAppLabels = linkedMapOf<String, String>()
        val remObj = root.optJSONObject("rememberedAppLabels")
        if (remObj != null) {
            val keys = remObj.keys()
            while (keys.hasNext()) {
                val appKey = keys.next()
                val label = remObj.optString(appKey).trim()
                if (appKey.isNotBlank() && label.isNotEmpty()) {
                    rememberedAppLabels[appKey] = label
                }
            }
        }

        val customAppLabels = linkedMapOf<String, String>()
        val customLabelsObj = root.optJSONObject("customAppLabels")
        if (customLabelsObj != null) {
            val keys = customLabelsObj.keys()
            while (keys.hasNext()) {
                val appKey = keys.next()
                val label = customLabelsObj.optString(appKey).trim().take(48)
                if (appKey.isNotBlank() && label.isNotEmpty()) {
                    customAppLabels[appKey] = label
                }
            }
        }

        val appSearchAliases = linkedMapOf<String, String>()
        val aliasesObj = root.optJSONObject("appSearchAliases")
        if (aliasesObj != null) {
            val keys = aliasesObj.keys()
            while (keys.hasNext()) {
                val appKey = keys.next()
                val aliases = aliasesObj.optString(appKey).trim().take(160)
                if (appKey.isNotBlank() && aliases.isNotEmpty()) {
                    appSearchAliases[appKey] = aliases
                }
            }
        }

        LauncherState(
            folders = foldersMap,
            drawerFolderIds = drawerFolderIds,
            drawerShortcutIds = drawerShortcutIds,
            drawerContactLookupKeys = drawerContactLookupKeys,
            pinnedDrawerItemOrder = pinnedDrawerItemOrder,
            hiddenDrawerItemKeys = hiddenDrawerItemKeys,
            lockedAppKeys = lockedAppKeys,
            pages = pages,
            primaryPageIndex = root.optInt("primaryPageIndex", 0).coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
            settings = settings,
            appUsageStats = usageStats,
            pinnedShortcuts = shortcutsMap,
            cachedContacts = contactsMap,
            contactDefaultActions = contactDefaultActions,
            rememberedAppLabels = rememberedAppLabels,
            customAppLabels = customAppLabels,
            appSearchAliases = appSearchAliases,
            recentSearchItems = recentSearchItems,
            notificationRules = notificationRules,
            notificationCardContainers = notificationCardContainers,
            smartHubWidgets = smartHubWidgets
        )
    }

    private fun parseUsageStatsJson(statsObj: JSONObject?): Map<String, AppUsageStats> {
        if (statsObj == null) return emptyMap()
        val usageStats = linkedMapOf<String, AppUsageStats>()
        val nowMillis = System.currentTimeMillis()
        val keys = statsObj.keys()
        while (keys.hasNext()) {
            val appKey = keys.next()
            val entry = statsObj.optJSONObject(appKey) ?: continue
            val score = entry.optDouble("score", 0.0)
            val lastLaunch = entry.optLong("lastLaunchMillis", nowMillis).coerceAtLeast(0L)
            val total = entry.optInt("totalLaunches", 1).coerceAtLeast(1)
            if (appKey.isNotBlank() && score.isFinite() && score > 0.0) {
                usageStats[appKey] = AppUsageStats(
                    score = score,
                    lastLaunchMillis = lastLaunch,
                    totalLaunches = total
                )
            }
        }
        return usageStats
    }

    private fun parseRecentSearchItemsJson(
        rArr: JSONArray?,
        shortcutsMap: Map<String, PinnedShortcut>,
        foldersMap: Map<String, LauncherFolder>,
        contactsMap: Map<String, CachedContact>
    ): List<RecentSearchItem> {
        if (rArr == null) return emptyList()
        return buildList {
            val seen = HashSet<String>()
            for (i in 0 until rArr.length()) {
                val rObj = rArr.optJSONObject(i) ?: continue
                val type = rObj.optString("type")
                val ref = rObj.optString("ref")
                if (ref.isBlank()) continue
                val parsed: RecentSearchItem? = when (type) {
                    "app" -> RecentSearchItem.App(ref)
                    "shortcut" -> if (ref in shortcutsMap) RecentSearchItem.Shortcut(ref) else null
                    "folder" -> if (ref in foldersMap || SmartFolders.isSmartFolder(ref)) RecentSearchItem.Folder(ref) else null
                    "contact" -> if (ref in contactsMap) RecentSearchItem.Contact(ref) else null
                    else -> null
                }
                if (parsed != null && seen.add(parsed.id) && size < RecentSearchConfig.STORAGE_MAX_ITEMS) {
                    add(parsed)
                }
            }
        }
    }

    private fun usageStatsToJson(appUsageStats: Map<String, AppUsageStats>): JSONObject {
        val statsObj = JSONObject()
        appUsageStats.forEach { (appKey, stats) ->
            if (appKey.isNotBlank() && stats.score.isFinite() && stats.score > 0.0) {
                val entry = JSONObject().apply {
                    put("score", stats.score)
                    put("lastLaunchMillis", stats.lastLaunchMillis)
                    put("totalLaunches", stats.totalLaunches)
                }
                statsObj.put(appKey, entry)
            }
        }
        return statsObj
    }

    private fun recentSearchItemsToJson(recentSearchItems: List<RecentSearchItem>): JSONArray {
        val recentArr = JSONArray()
        recentSearchItems.take(RecentSearchConfig.STORAGE_MAX_ITEMS).forEach { item ->
            val rObj = JSONObject()
            when (item) {
                is RecentSearchItem.App -> {
                    rObj.put("type", "app")
                    rObj.put("ref", item.appKey)
                }
                is RecentSearchItem.Shortcut -> {
                    rObj.put("type", "shortcut")
                    rObj.put("ref", item.shortcutId)
                }
                is RecentSearchItem.Folder -> {
                    rObj.put("type", "folder")
                    rObj.put("ref", item.folderId)
                }
                is RecentSearchItem.Contact -> {
                    rObj.put("type", "contact")
                    rObj.put("ref", item.lookupKey)
                }
            }
            recentArr.put(rObj)
        }
        return recentArr
    }

    private fun toJsonObject(
        state: LauncherState,
        resolveProvider: ((Int) -> String?)?,
        includeTelemetry: Boolean = true
    ): JSONObject {
        val root = JSONObject()

        root.put("settings", launcherSettingsToJson(state.settings))

        val foldersArray = JSONArray()
        state.folders.values.forEach { folder ->
            val obj = JSONObject()
            obj.put("id", folder.id)
            obj.put("name", folder.name)
            obj.put("appKeys", JSONArray(folder.appKeys))
            val widgetsArr = JSONArray()
            folder.widgets.forEach { fw ->
                val provider = fw.providerComponent ?: resolveProvider?.invoke(fw.appWidgetId)
                val wObj = JSONObject()
                wObj.put("id", fw.id)
                wObj.put("appWidgetId", fw.appWidgetId)
                wObj.put("heightDp", fw.heightDp)
                if (!provider.isNullOrBlank()) {
                    wObj.put("providerComponent", provider)
                }
                if (fw.removePadding != null) {
                    wObj.put("removePadding", fw.removePadding)
                }
                widgetsArr.put(wObj)
            }
            obj.put("widgets", widgetsArr)
            obj.put("shortcutIds", JSONArray(folder.shortcutIds))
            obj.put("contactLookupKeys", JSONArray(folder.contactLookupKeys))
            if (folder.childFolderIds.isNotEmpty()) {
                obj.put("childFolderIds", JSONArray(folder.childFolderIds))
            }
            if (folder.sortMode != null) {
                obj.put("sortMode", folder.sortMode.storageKey)
            }
            if (folder.gridColumns != null) {
                obj.put("gridColumns", folder.gridColumns)
            }
            if (folder.gridRows != null) {
                obj.put("gridRows", folder.gridRows)
            }
            if (folder.showSections != null) {
                obj.put("showSections", folder.showSections)
            }
            if (folder.customItemOrder.isNotEmpty()) {
                obj.put("customItemOrder", JSONArray(folder.customItemOrder))
            }
            if (!folder.iconCategory.isNullOrBlank()) {
                obj.put("iconCategory", folder.iconCategory)
            }
            if (folder.iconColorArgb != null) {
                obj.put("iconColorArgb", folder.iconColorArgb)
            }
            foldersArray.put(obj)
        }
        root.put("folders", foldersArray)
        root.put("drawerFolderIds", JSONArray(state.drawerFolderIds))
        root.put("drawerShortcutIds", JSONArray(state.drawerShortcutIds))
        root.put("drawerContactLookupKeys", JSONArray(state.drawerContactLookupKeys))
        val orderedPinnedTokens = state.orderedPinnedDrawerItemTokens()
        if (orderedPinnedTokens.isNotEmpty()) {
            root.put("pinnedDrawerItemOrder", JSONArray(orderedPinnedTokens))
        }
        if (state.hiddenDrawerItemKeys.isNotEmpty()) {
            root.put("hiddenDrawerItemKeys", JSONArray(state.hiddenDrawerItemKeys.toList()))
        }
        if (state.lockedAppKeys.isNotEmpty()) {
            root.put("lockedAppKeys", JSONArray(state.lockedAppKeys.toList()))
        }

        root.put("pages", homePagesToJson(state.pages, resolveProvider))
        root.put("primaryPageIndex", state.safePrimaryPageIndex)

        if (includeTelemetry) {
            root.put("appUsageStats", usageStatsToJson(state.appUsageStats))
        }

        val shortcutsArr = JSONArray()
        state.pinnedShortcuts.values.forEach { sc ->
            val sObj = JSONObject()
            sObj.put("id", sc.id)
            sObj.put("label", sc.label)
            sObj.put("packageName", sc.packageName)
            if (!sc.shortcutId.isNullOrBlank()) sObj.put("shortcutId", sc.shortcutId)
            if (!sc.intentUri.isNullOrBlank()) sObj.put("intentUri", sc.intentUri)
            if (!sc.iconBase64.isNullOrBlank()) sObj.put("iconBase64", sc.iconBase64)
            if (LauncherBuiltinShortcuts.isPopupWidget(sc)) {
                sObj.put("popupWidgetId", sc.popupWidgetId)
                val resolvedPopupProvider = sc.popupWidgetProvider
                    ?: if (sc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) resolveProvider?.invoke(sc.popupWidgetId) else null
                if (!resolvedPopupProvider.isNullOrBlank()) {
                    sObj.put("popupWidgetProvider", resolvedPopupProvider)
                }
                sObj.put(
                    "popupWidgetHeightDp",
                    sc.popupWidgetHeightDp.coerceIn(
                        LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
                        LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
                    )
                )
            }
            shortcutsArr.put(sObj)
        }
        root.put("pinnedShortcuts", shortcutsArr)

        val contactsArr = JSONArray()
        state.cachedContacts.values.forEach { c ->
            val cObj = JSONObject()
            cObj.put("lookupKey", c.lookupKey)
            cObj.put("contactId", c.contactId)
            cObj.put("displayName", c.displayName)
            if (!c.primaryPhone.isNullOrBlank()) cObj.put("primaryPhone", c.primaryPhone)
            if (!c.photoUri.isNullOrBlank()) cObj.put("photoUri", c.photoUri)
            contactsArr.put(cObj)
        }
        root.put("cachedContacts", contactsArr)

        if (state.contactDefaultActions.isNotEmpty()) {
            val cdaObj = JSONObject()
            state.contactDefaultActions.forEach { (lookupKey, action) ->
                if (lookupKey.isNotBlank()) {
                    val entry = JSONObject().apply {
                        put("type", action.type.storageKey)
                        if (!action.phoneNumber.isNullOrBlank()) put("phoneNumber", action.phoneNumber)
                        if (!action.emailAddress.isNullOrBlank()) put("emailAddress", action.emailAddress)
                        if (!action.packageName.isNullOrBlank()) put("packageName", action.packageName)
                        if (!action.mimeType.isNullOrBlank()) put("mimeType", action.mimeType)
                        if (!action.appName.isNullOrBlank()) put("appName", action.appName)
                        if (!action.actionLabel.isNullOrBlank()) put("actionLabel", action.actionLabel)
                    }
                    cdaObj.put(lookupKey, entry)
                }
            }
            root.put("contactDefaultActions", cdaObj)
        }

        if (state.rememberedAppLabels.isNotEmpty()) {
            val remLabelsObj = JSONObject()
            state.rememberedAppLabels.forEach { (appKey, lbl) ->
                if (appKey.isNotBlank() && lbl.isNotBlank()) {
                    remLabelsObj.put(appKey, lbl)
                }
            }
            root.put("rememberedAppLabels", remLabelsObj)
        }

        if (state.customAppLabels.isNotEmpty()) {
            val customLabelsObj = JSONObject()
            state.customAppLabels.forEach { (appKey, lbl) ->
                val cleaned = lbl.trim()
                if (appKey.isNotBlank() && cleaned.isNotEmpty()) {
                    customLabelsObj.put(appKey, cleaned)
                }
            }
            if (customLabelsObj.length() > 0) {
                root.put("customAppLabels", customLabelsObj)
            }
        }

        if (state.appSearchAliases.isNotEmpty()) {
            val aliasesObj = JSONObject()
            state.appSearchAliases.forEach { (appKey, aliases) ->
                val cleaned = aliases.trim()
                if (appKey.isNotBlank() && cleaned.isNotEmpty()) {
                    aliasesObj.put(appKey, cleaned)
                }
            }
            if (aliasesObj.length() > 0) {
                root.put("appSearchAliases", aliasesObj)
            }
        }

        if (includeTelemetry) {
            root.put("recentSearchItems", recentSearchItemsToJson(state.recentSearchItems))
        }

        root.put("notificationRules", notificationRulesToJson(state.notificationRules))
        root.put("notificationCardContainers", notificationCardContainersToJson(state.notificationCardContainers))
        if (state.smartHubWidgets.isNotEmpty()) {
            root.put("smartHubWidgets", smartHubWidgetsToJson(state.smartHubWidgets, resolveProvider))
        }

        return root
    }

    companion object {
        private const val TAG = "LauncherStorage"
        private val ioLock = Any()
        private val telemetryLock = Any()
        const val BACKUP_FORMAT = "minimal-launcher-backup"
        const val BACKUP_VERSION = 4
    }
}
