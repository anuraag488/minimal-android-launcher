package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import android.content.Context
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactDefaultAction
import com.anu.launcher.model.ContactDefaultActionType
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.FolderWidget
import com.anu.launcher.model.ItemUsageStats
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.NewlyInstalledConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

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

        val telemetry = loadTelemetryIfPresent() ?: return@synchronized baseState
        baseState.copy(usageStats = telemetry)
    }

    fun loadWithTimestamp(): Pair<LauncherState, Long> = synchronized(ioLock) {
        load() to lastModifiedMillis()
    }

    fun save(state: LauncherState): Long = synchronized(ioLock) {
        if (!telemetryFile.exists() && state.usageStats.isNotEmpty()) {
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
     * Persists volatile launch-usage stats and recently used items into a dedicated lightweight file
     * without rewriting or backing up the full launcher_state.json layout.
     */
    fun saveTelemetry(state: LauncherState) = synchronized(telemetryLock) {
        runCatching {
            val root = JSONObject().apply {
                put("usageStats", usageStatsToJson(state.usageStats))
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

    private fun loadTelemetryIfPresent(): Map<String, ItemUsageStats>? = synchronized(telemetryLock) {
        if (!telemetryFile.exists()) return@synchronized null
        runCatching {
            val root = JSONObject(telemetryFile.readText(Charsets.UTF_8))
            parseUsageStatsJson(root.optJSONObject("usageStats"))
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
            root.optJSONObject("settings")?.remove("weatherApiKey")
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

        val settingsObj = root.optJSONObject("settings")
        val settings = parseLauncherSettingsJson(settingsObj)
        if (!requireLauncherKeys) {
            LauncherLogger.mirrorDebugToLogcat = settings.enableDebugLogging
        }

        val shortcutsMap = linkedMapOf<String, PinnedShortcut>()
        root.optJSONArray("pinnedShortcuts").forEachObject { obj ->
            val id = obj.optString("id")
            if (id.isBlank()) return@forEachObject
            val shortcutId = obj.optStringOrNull("shortcutId")
            val intentUri = obj.optStringOrNull("intentUri")
            val popupWidgetId = obj.optInt("popupWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
            val popupWidgetProvider = obj.optStringOrNull("popupWidgetProvider")
            if (shortcutId != null || intentUri != null || popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || popupWidgetProvider != null) {
                shortcutsMap[id] = PinnedShortcut(
                    id = id,
                    label = obj.optString("label").ifBlank { "Shortcut" },
                    packageName = obj.optString("packageName"),
                    shortcutId = shortcutId,
                    intentUri = intentUri,
                    iconBase64 = obj.optStringOrNull("iconBase64"),
                    popupWidgetId = popupWidgetId,
                    popupWidgetProvider = popupWidgetProvider,
                    popupWidgetHeightDp = obj.optInt("popupWidgetHeightDp", LauncherBuiltinShortcuts.DEFAULT_POPUP_WIDGET_HEIGHT_DP)
                        .coerceIn(LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP, LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP)
                )
            }
        }

        val contactsMap = linkedMapOf<String, CachedContact>()
        root.optJSONArray("cachedContacts").forEachObject { cObj ->
            val lookupKey = cObj.optString("lookupKey")
            val contactId = cObj.optLong("contactId", -1L)
            val displayName = cObj.optString("displayName")
            if (lookupKey.isBlank() || displayName.isBlank() || contactId <= 0L) return@forEachObject
            contactsMap[lookupKey] = CachedContact(
                lookupKey = lookupKey,
                contactId = contactId,
                displayName = displayName,
                primaryPhone = cObj.optStringOrNull("primaryPhone"),
                photoUri = cObj.optStringOrNull("photoUri")
            )
        }

        val foldersMap = linkedMapOf<String, LauncherFolder>()
        val rawChildFolderIds = linkedMapOf<String, List<String>>()
        root.optJSONArray("folders").forEachObject { obj ->
            val id = obj.optString("id")
            if (id.isBlank()) return@forEachObject
            val folderWidgets = obj.optJSONArray("widgets").mapObjects { wObj ->
                val appWidgetId = wObj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
                val providerComponent = wObj.optStringOrNull("providerComponent")
                if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID && providerComponent == null) return@mapObjects null
                FolderWidget(
                    id = wObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    appWidgetId = appWidgetId,
                    heightDp = wObj.optInt("heightDp", 160).coerceIn(90, 480),
                    providerComponent = providerComponent,
                    removePadding = wObj.optBooleanOrNull("removePadding")
                )
            }
            val childIds = obj.optNonBlankStringList("childFolderIds").filter { it != id }
            if (childIds.isNotEmpty()) rawChildFolderIds[id] = childIds
            foldersMap[id] = LauncherFolder(
                id = id,
                name = obj.optString("name").ifBlank { "Folder" },
                appKeys = obj.optNonBlankStringList("appKeys", distinct = false),
                widgets = folderWidgets,
                shortcutIds = obj.optNonBlankStringList("shortcutIds", distinct = false).filter { it in shortcutsMap },
                contactLookupKeys = obj.optNonBlankStringList("contactLookupKeys", distinct = false).filter { it in contactsMap },
                childFolderIds = emptyList(),
                sortMode = obj.optStringOrNull("sortMode")?.let(FolderSortMode::fromStorageKeyOrNull),
                gridColumns = obj.optIntOrNull("gridColumns")?.let(FolderGridConfig::sanitizeColumns),
                gridRows = obj.optIntOrNull("gridRows")?.let(FolderGridConfig::sanitizeRows),
                showSections = obj.optBooleanOrNull("showSections"),
                customItemOrder = obj.optStringListOrNull("customItemOrder").orEmpty()
            )
        }
        attachAcyclicChildFolders(foldersMap, rawChildFolderIds)

        val drawerFolderIds = root.optNonBlankStringList("drawerFolderIds").filter { it in foldersMap }
        val drawerShortcutIds = root.optNonBlankStringList("drawerShortcutIds").filter { it in shortcutsMap }
        val drawerContactLookupKeys = root.optNonBlankStringList("drawerContactLookupKeys").filter { it in contactsMap }
        val pinnedDrawerItemOrder = root.optNonBlankStringList("pinnedDrawerItemOrder").filter { token ->
            val ak = DrawerPinnedItemKeys.appKeyFrom(token)
            val sid = DrawerPinnedItemKeys.shortcutIdFrom(token)
            val lk = DrawerPinnedItemKeys.contactLookupKeyFrom(token)
            ak != null || (sid != null && sid in shortcutsMap) || (lk != null && lk in contactsMap)
        }

        val drawerFolderSet = drawerFolderIds.toSet()
        val drawerShortcutSet = drawerShortcutIds.toSet()
        val drawerContactSet = drawerContactLookupKeys.toSet()
        val hiddenDrawerItemKeys = root.optNonBlankStringList("hiddenDrawerItemKeys").filterTo(LinkedHashSet()) { token ->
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
        val lockedAppKeys = root.optNonBlankStringList("lockedAppKeys")
            .map { it.trim() }
            .filterTo(LinkedHashSet()) { '/' in it }

        val rawPagesArr = root.optJSONArray("pages")
        val pages = parseHomePagesJson(rawPagesArr, foldersMap, shortcutsMap, contactsMap, settings)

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
            usageStats = parseUsageStatsJson(root.optJSONObject("usageStats")),
            pinnedShortcuts = shortcutsMap,
            cachedContacts = contactsMap,
            contactDefaultActions = parseContactDefaultActionsJson(root.optJSONObject("contactDefaultActions")),
            rememberedAppLabels = parseStringMapJson(root.optJSONObject("rememberedAppLabels")),
            notificationRules = parseNotificationRulesJson(root.optJSONArray("notificationRules")),
            savedThemePresets = ThemePresetCodec.parsePresetsJsonArray(root.optJSONArray("savedThemePresets"))
        )
    }

    private fun attachAcyclicChildFolders(
        foldersMap: MutableMap<String, LauncherFolder>,
        rawChildFolderIds: Map<String, List<String>>
    ) {
        if (rawChildFolderIds.isEmpty()) return
        fun wouldCreateCycle(parentId: String, childId: String): Boolean {
            if (parentId == childId) return true
            val visited = HashSet<String>().apply { add(childId) }
            val queue = ArrayDeque<String>().apply { add(childId) }
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                for (next in foldersMap[cur]?.childFolderIds.orEmpty()) {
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

    private fun parseContactDefaultActionsJson(cdaObj: JSONObject?): Map<String, ContactDefaultAction> {
        if (cdaObj == null) return emptyMap()
        val result = linkedMapOf<String, ContactDefaultAction>()
        val keys = cdaObj.keys()
        while (keys.hasNext()) {
            val lookupKey = keys.next()
            if (lookupKey.isBlank()) continue
            val entry = cdaObj.optJSONObject(lookupKey) ?: continue
            val type = ContactDefaultActionType.fromStorageKeyOrNull(entry.optString("type")) ?: continue
            val email = entry.optStringOrNull("emailAddress")?.trim()?.takeIf { it.isNotEmpty() }
            val pkg = entry.optStringOrNull("packageName")?.trim()?.takeIf { it.isNotEmpty() }
            val mime = entry.optStringOrNull("mimeType")?.trim()?.takeIf { it.isNotEmpty() }
            val valid = when (type) {
                ContactDefaultActionType.DYNAMIC_APP -> pkg != null && mime != null
                ContactDefaultActionType.EMAIL -> email != null
                else -> true
            }
            if (valid) {
                result[lookupKey] = ContactDefaultAction(
                    type = type,
                    phoneNumber = entry.optStringOrNull("phoneNumber")?.trim()?.takeIf { it.isNotEmpty() },
                    emailAddress = email,
                    packageName = pkg,
                    mimeType = mime,
                    appName = entry.optStringOrNull("appName")?.trim()?.takeIf { it.isNotEmpty() },
                    actionLabel = entry.optStringOrNull("actionLabel")?.trim()?.takeIf { it.isNotEmpty() }
                )
            }
        }
        return result
    }

    private fun parseStringMapJson(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val result = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k).trim()
            if (k.isNotBlank() && v.isNotEmpty()) result[k] = v
        }
        return result
    }

    private fun parseUsageStatsJson(statsObj: JSONObject?): Map<String, ItemUsageStats> {
        if (statsObj == null) return emptyMap()
        val usageStats = linkedMapOf<String, ItemUsageStats>()
        val nowMillis = System.currentTimeMillis()
        val keys = statsObj.keys()
        while (keys.hasNext()) {
            val appKey = keys.next()
            val entry = statsObj.optJSONObject(appKey) ?: continue
            val score = entry.optDouble("score", 0.0)
            val lastLaunch = entry.optLong("lastLaunchMillis", nowMillis).coerceAtLeast(0L)
            val hasPositiveScore = score.isFinite() && score > 0.0
            val isValidTombstone = score == 0.0 &&
                !UsageKeys.isShortcutKey(appKey) &&
                !UsageKeys.isContactKey(appKey) &&
                !UsageKeys.isFolderKey(appKey) &&
                lastLaunch > 0L &&
                (nowMillis - lastLaunch) in 0L until NewlyInstalledConfig.WINDOW_MS
            if (appKey.isNotBlank() && (hasPositiveScore || isValidTombstone)) {
                val total = entry.optInt("totalLaunches", if (hasPositiveScore) 1 else 0)
                    .coerceAtLeast(if (hasPositiveScore) 1 else 0)
                usageStats[appKey] = ItemUsageStats(
                    score = if (hasPositiveScore) score else 0.0,
                    lastLaunchMillis = lastLaunch,
                    totalLaunches = total
                )
            }
        }
        return usageStats
    }

    private fun usageStatsToJson(usageStats: Map<String, ItemUsageStats>): JSONObject = JSONObject().apply {
        val nowMillis = System.currentTimeMillis()
        usageStats.forEach { (appKey, stats) ->
            if (appKey.isNotBlank() && stats.shouldPersist(appKey, nowMillis)) {
                put(
                    appKey,
                    JSONObject().apply {
                        put("score", if (stats.isActiveUsage) stats.score else 0.0)
                        put("lastLaunchMillis", stats.lastLaunchMillis)
                        put("totalLaunches", if (stats.isActiveUsage) stats.totalLaunches else 0)
                    }
                )
            }
        }
    }

    private fun toJsonObject(
        state: LauncherState,
        resolveProvider: ((Int) -> String?)?,
        includeTelemetry: Boolean = true
    ): JSONObject = JSONObject().apply {
        put("settings", launcherSettingsToJson(state.settings))
        put(
            "folders",
            state.folders.values.toJsonObjectArray { folder ->
                put("id", folder.id)
                put("name", folder.name)
                put("appKeys", JSONArray(folder.appKeys))
                put(
                    "widgets",
                    folder.widgets.toJsonObjectArray { fw ->
                        put("id", fw.id)
                        put("appWidgetId", fw.appWidgetId)
                        put("heightDp", fw.heightDp)
                        putIfNotBlank("providerComponent", fw.providerComponent ?: resolveProvider?.invoke(fw.appWidgetId))
                        putIfNotNull("removePadding", fw.removePadding)
                    }
                )
                put("shortcutIds", JSONArray(folder.shortcutIds))
                put("contactLookupKeys", JSONArray(folder.contactLookupKeys))
                putNonEmptyStrings("childFolderIds", folder.childFolderIds, distinct = false)
                putIfNotNull("sortMode", folder.sortMode?.storageKey)
                putIfNotNull("gridColumns", folder.gridColumns)
                putIfNotNull("gridRows", folder.gridRows)
                putIfNotNull("showSections", folder.showSections)
                putNonEmptyStrings("customItemOrder", folder.customItemOrder, distinct = false)
            }
        )
        put("drawerFolderIds", JSONArray(state.drawerFolderIds))
        put("drawerShortcutIds", JSONArray(state.drawerShortcutIds))
        put("drawerContactLookupKeys", JSONArray(state.drawerContactLookupKeys))
        putNonEmptyStrings("pinnedDrawerItemOrder", state.orderedPinnedDrawerItemTokens(), distinct = false)
        putNonEmptyStrings("hiddenDrawerItemKeys", state.hiddenDrawerItemKeys, distinct = false)
        putNonEmptyStrings("lockedAppKeys", state.lockedAppKeys, distinct = false)
        put("pages", homePagesToJson(state.pages, resolveProvider))
        put("primaryPageIndex", state.safePrimaryPageIndex)
        if (includeTelemetry) put("usageStats", usageStatsToJson(state.usageStats))

        put(
            "pinnedShortcuts",
            state.pinnedShortcuts.values.toJsonObjectArray { sc ->
                put("id", sc.id)
                put("label", sc.label)
                put("packageName", sc.packageName)
                putIfNotBlank("shortcutId", sc.shortcutId)
                putIfNotBlank("intentUri", sc.intentUri)
                putIfNotBlank("iconBase64", sc.iconBase64)
                if (LauncherBuiltinShortcuts.isPopupWidget(sc)) {
                    put("popupWidgetId", sc.popupWidgetId)
                    val resolvedPopupProvider = sc.popupWidgetProvider
                        ?: if (sc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) resolveProvider?.invoke(sc.popupWidgetId) else null
                    putIfNotBlank("popupWidgetProvider", resolvedPopupProvider)
                    put(
                        "popupWidgetHeightDp",
                        sc.popupWidgetHeightDp.coerceIn(
                            LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
                            LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
                        )
                    )
                }
            }
        )

        put(
            "cachedContacts",
            state.cachedContacts.values.toJsonObjectArray { c ->
                put("lookupKey", c.lookupKey)
                put("contactId", c.contactId)
                put("displayName", c.displayName)
                putIfNotBlank("primaryPhone", c.primaryPhone)
                putIfNotBlank("photoUri", c.photoUri)
            }
        )

        if (state.contactDefaultActions.isNotEmpty()) {
            val cdaObj = JSONObject()
            state.contactDefaultActions.forEach { (lookupKey, action) ->
                if (lookupKey.isNotBlank()) {
                    cdaObj.put(
                        lookupKey,
                        JSONObject().apply {
                            put("type", action.type.storageKey)
                            putIfNotBlank("phoneNumber", action.phoneNumber)
                            putIfNotBlank("emailAddress", action.emailAddress)
                            putIfNotBlank("packageName", action.packageName)
                            putIfNotBlank("mimeType", action.mimeType)
                            putIfNotBlank("appName", action.appName)
                            putIfNotBlank("actionLabel", action.actionLabel)
                        }
                    )
                }
            }
            put("contactDefaultActions", cdaObj)
        }

        if (state.rememberedAppLabels.isNotEmpty()) {
            val remLabelsObj = JSONObject()
            state.rememberedAppLabels.forEach { (appKey, lbl) ->
                if (appKey.isNotBlank() && lbl.isNotBlank()) remLabelsObj.put(appKey, lbl)
            }
            put("rememberedAppLabels", remLabelsObj)
        }

        put("notificationRules", notificationRulesToJson(state.notificationRules))
        if (state.savedThemePresets.isNotEmpty()) {
            put("savedThemePresets", ThemePresetCodec.presetsToJsonArray(state.savedThemePresets))
        }
    }

    companion object {
        private const val TAG = "LauncherStorage"
        private val ioLock = Any()
        private val telemetryLock = Any()
        const val BACKUP_FORMAT = "minimal-launcher-backup"
        const val BACKUP_VERSION = 7
    }
}
