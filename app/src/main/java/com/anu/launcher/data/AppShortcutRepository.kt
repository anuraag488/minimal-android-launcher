package com.anu.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.core.runQuietly
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.AppShortcutItem
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Dynamic, manifest, pinned, and create-shortcut queries, search indexing, launching,
 * icon caching, and Base64 PNG encoding extracted from [AppRepository].
 */
internal object AppShortcutRepository {

    private const val SHORTCUT_SEARCH_CACHE_TTL_MS = 30_000L
    private const val MAX_RENDERED_SHORTCUT_ICONS = 128

    private data class IndexedAppShortcut(
        val info: ShortcutInfo,
        val label: String,
        val appName: String,
        val packageName: String
    )

    private data class CachedShortcutSearchIndex(
        val loadedAtElapsedMs: Long,
        val items: List<IndexedAppShortcut>
    )

    private val shortcutIconCacheLock = Any()
    private val shortcutIndexLock = Any()
    private val renderedShortcutIconCache = LruCache<String, ImageBitmap>(MAX_RENDERED_SHORTCUT_ICONS)

    @Volatile
    private var cachedShortcutIndex: CachedShortcutSearchIndex? = null

    fun invalidateSearchCache() {
        cachedShortcutIndex = null
    }

    fun evictIconsForPackage(packageName: String) {
        if (packageName.isBlank()) return
        invalidateSearchCache()
        val shortcutPkgToken = "|$packageName|"
        synchronized(shortcutIconCacheLock) {
            renderedShortcutIconCache.snapshot().keys.forEach { scKey ->
                if (shortcutPkgToken in scKey) {
                    renderedShortcutIconCache.remove(scKey)
                }
            }
        }
    }

    fun clearIconCache() {
        synchronized(shortcutIconCacheLock) {
            renderedShortcutIconCache.evictAll()
        }
    }

    suspend fun loadAppShortcuts(
        context: Context,
        app: AppInfo,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true
    ): List<AppShortcutItem> = withContext(Dispatchers.IO) {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyList()
        if (!launcherApps.hasShortcutHostPermission()) return@withContext emptyList()

        val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED

        val userHandle = UserProfileRepository.resolveUserHandle(context, app.userSerialNumber)
        val activityQuery = LauncherApps.ShortcutQuery().apply {
            setPackage(app.packageName)
            setActivity(ComponentName(app.packageName, app.activityName))
            setQueryFlags(flags)
        }

        val rawShortcuts = runCatching {
            launcherApps.getShortcuts(activityQuery, userHandle).orEmpty()
        }.getOrDefault(emptyList()).ifEmpty {
            val pkgQuery = LauncherApps.ShortcutQuery().apply {
                setPackage(app.packageName)
                setQueryFlags(flags)
            }
            runCatching {
                launcherApps.getShortcuts(pkgQuery, userHandle).orEmpty()
            }.getOrDefault(emptyList())
        }

        val densityDpi = context.resources.displayMetrics.densityDpi
        val iconSizePx = (32 * context.resources.displayMetrics.density).toInt().coerceAtLeast(32)

        rawShortcuts
            .asSequence()
            .filter { it.isEnabled }
            .sortedBy { it.rank }
            .take(5)
            .map { shortcut ->
                val label = (shortcut.shortLabel ?: shortcut.longLabel)?.toString()?.trim().orEmpty()
                    .ifEmpty { "Shortcut" }
                val icon = runCatching {
                    launcherApps.getShortcutIconDrawable(shortcut, densityDpi)
                        ?.toShapedIconBitmap(
                            sizePx = iconSizePx,
                            iconShape = iconShape,
                            reshapeLegacy = reshapeLegacyIcons,
                            normalizeSize = normalizeIconSizes
                        )
                }.getOrNull()
                AppShortcutItem(
                    shortcutInfo = shortcut,
                    label = label,
                    icon = icon
                )
            }
            .toList()
    }

    fun hasShortcutPermission(context: Context): Boolean {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return false
        return runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
    }

    fun launchShortcutInfo(context: Context, shortcutInfo: ShortcutInfo): Boolean {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return false
        return runCatching {
            launcherApps.startShortcut(shortcutInfo, null, null)
            true
        }.getOrDefault(false)
    }

    fun launchShortcut(context: Context, shortcut: AppShortcutItem): Boolean {
        return launchShortcutInfo(context, shortcut.shortcutInfo)
    }

    fun launchPinnedShortcut(context: Context, shortcut: PinnedShortcut): Boolean {
        if (LauncherBuiltinShortcuts.isBuiltin(shortcut)) return false
        if (!shortcut.shortcutId.isNullOrBlank()) {
            val launcherApps = context.getSystemService(LauncherApps::class.java)
            val sid = shortcut.shortcutId
            if (launcherApps != null && !sid.isNullOrBlank()) {
                val ok = runCatching {
                    launcherApps.startShortcut(
                        shortcut.packageName,
                        sid,
                        null,
                        null,
                        Process.myUserHandle()
                    )
                    true
                }.getOrDefault(false)
                if (ok) return true
            }
        }
        if (!shortcut.intentUri.isNullOrBlank()) {
            return runCatching {
                val grantFlagsMask = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                val intent = Intent.parseUri(shortcut.intentUri, Intent.URI_INTENT_SCHEME).apply {
                    selector = null
                    flags = (flags and grantFlagsMask.inv()) or Intent.FLAG_ACTIVITY_NEW_TASK
                }
                if (
                    intent.component?.packageName == context.packageName ||
                    intent.`package` == context.packageName
                ) {
                    return@runCatching false
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
        return false
    }

    fun buildPinnedShortcutFromShortcutInfo(
        context: Context,
        shortcutInfo: ShortcutInfo,
        includeIconBase64: Boolean = false
    ): PinnedShortcut {
        val label = (shortcutInfo.shortLabel ?: shortcutInfo.longLabel)
            ?.toString()?.trim().orEmpty()
            .ifEmpty { "Shortcut" }
        val pkg = shortcutInfo.`package`
        val iconBase64 = if (includeIconBase64) {
            val launcherApps = context.getSystemService(LauncherApps::class.java)
            val densityDpi = context.resources.displayMetrics.densityDpi
            val drawable = runCatching {
                launcherApps?.getShortcutIconDrawable(shortcutInfo, densityDpi)
            }.getOrNull()
            drawable?.let { drawableToBase64Png(it, 144) }
        } else {
            null
        }
        return PinnedShortcut(
            id = UUID.randomUUID().toString(),
            label = label,
            packageName = pkg,
            shortcutId = shortcutInfo.id,
            intentUri = null,
            iconBase64 = iconBase64
        )
    }

    suspend fun encodeShortcutIconBase64(
        context: Context,
        shortcutInfo: ShortcutInfo
    ): String? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val launcherApps = appCtx.getSystemService(LauncherApps::class.java) ?: return@withContext null
        val densityDpi = appCtx.resources.displayMetrics.densityDpi
        val drawable = runCatching {
            launcherApps.getShortcutIconDrawable(shortcutInfo, densityDpi)
        }.getOrNull() ?: return@withContext null
        drawableToBase64Png(drawable, 144)
    }

    fun syncSystemPinnedShortcutsForPackage(
        context: Context,
        packageName: String,
        shortcutIds: List<String>
    ) {
        if (packageName.isBlank()) return
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return
        if (!runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)) return
        invalidateShortcutSearchCache()
        runQuietly {
            launcherApps.pinShortcuts(packageName, shortcutIds.distinct(), Process.myUserHandle())
        }
    }

    suspend fun loadPinnedShortcutIcons(
        context: Context,
        shortcuts: Map<String, PinnedShortcut>,
        iconShape: IconShapeOption,
        reshapeLegacyIcons: Boolean,
        normalizeIconSizes: Boolean = true
    ): Map<String, ImageBitmap?> = withContext(Dispatchers.IO) {
        if (shortcuts.isEmpty()) return@withContext emptyMap()

        val densityDpi = context.resources.displayMetrics.densityDpi
        val iconSizePx = (76 * context.resources.displayMetrics.density).toInt().coerceIn(96, 192)
        val systemMaskSig = if (iconShape == IconShapeOption.SYSTEM) AppRepository.readSystemIconMaskSignature() else ""
        val styleSuffix = "${iconShape.storageKey}|$reshapeLegacyIcons|$normalizeIconSizes|$iconSizePx|$systemMaskSig"

        fun cacheKeyFor(pinned: PinnedShortcut): String =
            "${pinned.id}|${pinned.packageName}|${pinned.shortcutId.orEmpty()}|${pinned.iconBase64?.hashCode() ?: 0}|$styleSuffix"

        val result = LinkedHashMap<String, ImageBitmap?>(shortcuts.size)
        val missed = ArrayList<Pair<String, PinnedShortcut>>()
        shortcuts.forEach { (id, pinned) ->
            if (LauncherBuiltinShortcuts.isBuiltin(pinned) && !LauncherBuiltinShortcuts.isPopupWidget(pinned)) {
                result[id] = null
            } else {
                val cached = synchronized(shortcutIconCacheLock) { renderedShortcutIconCache.get(cacheKeyFor(pinned)) }
                if (cached != null) {
                    result[id] = cached
                } else {
                    missed.add(id to pinned)
                }
            }
        }
        if (missed.isEmpty()) return@withContext result

        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val hasHostPerm = launcherApps != null && runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
        val userHandle = Process.myUserHandle()

        // Batch-fetch live ShortcutInfo only for packages with cache-missed shortcuts
        val liveShortcutsByPkgAndId = HashMap<Pair<String, String>, ShortcutInfo>()
        if (hasHostPerm) {
            val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
            val packages = missed
                .map { it.second }
                .filter { !it.shortcutId.isNullOrBlank() && it.packageName.isNotBlank() && !LauncherBuiltinShortcuts.isBuiltin(it) }
                .map { it.packageName }
                .distinct()
            packages.forEach { pkg ->
                val query = LauncherApps.ShortcutQuery().apply {
                    setPackage(pkg)
                    setQueryFlags(flags)
                }
                val list = runCatching { launcherApps.getShortcuts(query, userHandle).orEmpty() }.getOrDefault(emptyList())
                list.forEach { info ->
                    liveShortcutsByPkgAndId[pkg to info.id] = info
                }
            }
        }

        val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val limiter = Semaphore(workerCount)
        val decodedMissed = coroutineScope {
            missed.map { (id, pinned) ->
                async(Dispatchers.IO) {
                    limiter.withPermit {
                        val liveDrawable = if (!pinned.shortcutId.isNullOrBlank() && launcherApps != null) {
                            val info = liveShortcutsByPkgAndId[pinned.packageName to pinned.shortcutId]
                            if (info != null) {
                                runCatching { launcherApps.getShortcutIconDrawable(info, densityDpi) }.getOrNull()
                            } else {
                                null
                            }
                        } else {
                            null
                        }
                        val rendered = if (liveDrawable != null) {
                            runCatching {
                                liveDrawable.toShapedIconBitmap(
                                    sizePx = iconSizePx,
                                    iconShape = iconShape,
                                    reshapeLegacy = reshapeLegacyIcons,
                                    normalizeSize = normalizeIconSizes
                                )
                            }.getOrNull()
                        } else if (!pinned.iconBase64.isNullOrBlank()) {
                            runCatching {
                                val bytes = Base64.decode(pinned.iconBase64, Base64.DEFAULT)
                                val bmp = decodeSampledBitmapFromBytes(bytes, iconSizePx) ?: return@runCatching null
                                try {
                                    BitmapDrawable(context.resources, bmp).toShapedIconBitmap(
                                        sizePx = iconSizePx,
                                        iconShape = iconShape,
                                        reshapeLegacy = reshapeLegacyIcons,
                                        normalizeSize = normalizeIconSizes
                                    )
                                } finally {
                                    bmp.recycle()
                                }
                            }.getOrNull()
                        } else if (pinned.packageName.isNotBlank()) {
                            runCatching {
                                context.packageManager.getApplicationIcon(pinned.packageName).toShapedIconBitmap(
                                    sizePx = iconSizePx,
                                    iconShape = iconShape,
                                    reshapeLegacy = reshapeLegacyIcons,
                                    normalizeSize = normalizeIconSizes
                                )
                            }.getOrNull()
                        } else {
                            null
                        }
                        if (rendered != null) {
                            synchronized(shortcutIconCacheLock) {
                                renderedShortcutIconCache.put(cacheKeyFor(pinned), rendered)
                            }
                        }
                        id to rendered
                    }
                }
            }.awaitAll()
        }
        decodedMissed.forEach { (id, rendered) -> result[id] = rendered }
        result
    }

    suspend fun loadAllAvailableAppShortcuts(
        context: Context,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true
    ): List<AvailableAppShortcutItem> = withContext(Dispatchers.IO) {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyList()
        if (!runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)) {
            return@withContext emptyList()
        }

        val pm = context.packageManager
        val userHandle = Process.myUserHandle()
        val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED

        val query = LauncherApps.ShortcutQuery().apply {
            setQueryFlags(flags)
        }
        val rawShortcuts = runCatching {
            launcherApps.getShortcuts(query, userHandle).orEmpty()
        }.getOrDefault(emptyList())

        val densityDpi = context.resources.displayMetrics.densityDpi
        val iconSizePx = (36 * context.resources.displayMetrics.density).toInt().coerceAtLeast(36)
        val appLabelCache = ConcurrentHashMap<String, String>()
        val selfPkg = context.packageName
        val filtered = rawShortcuts
            .asSequence()
            .filter { it.isEnabled && it.`package` != selfPkg }
            .distinctBy { "${it.`package`}/${it.id}" }
            .toList()
        val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val limiter = Semaphore(workerCount)

        coroutineScope {
            filtered.map { info ->
                async(Dispatchers.IO) {
                    limiter.withPermit {
                        val label = (info.shortLabel ?: info.longLabel)?.toString()?.trim().orEmpty()
                            .ifEmpty { "Shortcut" }
                        val pkg = info.`package`
                        val appName = appLabelCache.computeIfAbsent(pkg) {
                            runCatching {
                                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                            }.getOrDefault(pkg)
                        }
                        val icon = runCatching {
                            launcherApps.getShortcutIconDrawable(info, densityDpi)?.toShapedIconBitmap(
                                sizePx = iconSizePx,
                                iconShape = iconShape,
                                reshapeLegacy = reshapeLegacyIcons,
                                normalizeSize = normalizeIconSizes
                            )
                        }.getOrNull()
                        AvailableAppShortcutItem(
                            shortcutInfo = info,
                            label = label,
                            appName = appName,
                            packageName = pkg,
                            icon = icon
                        )
                    }
                }
            }.awaitAll()
        }.sortedWith(
            compareBy<AvailableAppShortcutItem> { it.appName.lowercase() }
                .thenBy { it.label.lowercase() }
        )
    }

    /**
     * Fast on-demand search across dynamic, manifest, and pinned app shortcuts.
     * Decodes icons only for the top matching [limit] shortcuts.
     */
    suspend fun searchAppShortcuts(
        context: Context,
        query: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true,
        limit: Int = 16
    ): List<AvailableAppShortcutItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty() || limit <= 0) return@withContext emptyList()
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return@withContext emptyList()
        if (!runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)) {
            return@withContext emptyList()
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val cached = cachedShortcutIndex
        val indexedShortcuts = if (
            cached != null &&
            (nowElapsed - cached.loadedAtElapsedMs) < SHORTCUT_SEARCH_CACHE_TTL_MS
        ) {
            cached.items
        } else {
            synchronized(shortcutIndexLock) {
                val lockedCached = cachedShortcutIndex
                if (
                    lockedCached != null &&
                    (SystemClock.elapsedRealtime() - lockedCached.loadedAtElapsedMs) < SHORTCUT_SEARCH_CACHE_TTL_MS
                ) {
                    lockedCached.items
                } else {
                    val pm = context.packageManager
                    val userHandle = Process.myUserHandle()
                    val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                    val shortcutQuery = LauncherApps.ShortcutQuery().apply {
                        setQueryFlags(flags)
                    }
                    val rawShortcuts = runCatching {
                        launcherApps.getShortcuts(shortcutQuery, userHandle).orEmpty()
                    }.getOrDefault(emptyList())
                    val appLabelCache = HashMap<String, String>()
                    val selfPkg = context.packageName
                    val built = rawShortcuts
                        .asSequence()
                        .filter { it.isEnabled && it.`package` != selfPkg }
                        .distinctBy { "${it.`package`}/${it.id}" }
                        .map { info ->
                            val label = (info.shortLabel ?: info.longLabel)?.toString()?.trim().orEmpty()
                                .ifEmpty { "Shortcut" }
                            val pkg = info.`package`
                            val appName = appLabelCache.getOrPut(pkg) {
                                runCatching {
                                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                                }.getOrDefault(pkg)
                            }
                            IndexedAppShortcut(
                                info = info,
                                label = label,
                                appName = appName,
                                packageName = pkg
                            )
                        }
                        .toList()
                    cachedShortcutIndex = CachedShortcutSearchIndex(
                        loadedAtElapsedMs = SystemClock.elapsedRealtime(),
                        items = built
                    )
                    built
                }
            }
        }

        if (indexedShortcuts.isEmpty()) return@withContext emptyList()

        val matched = indexedShortcuts
            .asSequence()
            .mapNotNull { entry ->
                val labelRank = AppSearchMatcher.labelOrPackageMatchRank(entry.label, entry.packageName, q)
                val appRank = when (AppSearchMatcher.labelOrPackageMatchRank(entry.appName, entry.packageName, q)) {
                    0 -> 2
                    1 -> 3
                    2 -> 4
                    3 -> 5
                    4 -> 6
                    else -> -1
                }
                val rank = when {
                    labelRank >= 0 && appRank >= 0 -> minOf(labelRank, appRank)
                    labelRank >= 0 -> labelRank
                    appRank >= 0 -> appRank
                    else -> return@mapNotNull null
                }
                entry to rank
            }
            .sortedWith(
                compareBy<Pair<IndexedAppShortcut, Int>> { it.second }
                    .thenBy { it.first.label.lowercase() }
                    .thenBy { it.first.appName.lowercase() }
            )
            .take(limit)
            .toList()

        if (matched.isEmpty()) return@withContext emptyList()

        val densityDpi = context.resources.displayMetrics.densityDpi
        val iconSizePx = (44 * context.resources.displayMetrics.density).toInt().coerceIn(48, 192)
        val systemMaskSig = if (iconShape == IconShapeOption.SYSTEM) AppRepository.readSystemIconMaskSignature() else ""
        val styleSuffix = "${iconShape.storageKey}|$reshapeLegacyIcons|$normalizeIconSizes|$iconSizePx|$systemMaskSig"

        matched.map { (entry, _) ->
            val cacheKey = "search|${entry.packageName}|${entry.info.id}|$styleSuffix"
            val icon = synchronized(shortcutIconCacheLock) { renderedShortcutIconCache.get(cacheKey) } ?: runCatching {
                launcherApps.getShortcutIconDrawable(entry.info, densityDpi)?.toShapedIconBitmap(
                    sizePx = iconSizePx,
                    iconShape = iconShape,
                    reshapeLegacy = reshapeLegacyIcons,
                    normalizeSize = normalizeIconSizes
                )
            }.getOrNull()?.also { rendered ->
                synchronized(shortcutIconCacheLock) {
                    renderedShortcutIconCache.put(cacheKey, rendered)
                }
            }
            AvailableAppShortcutItem(
                shortcutInfo = entry.info,
                label = entry.label,
                appName = entry.appName,
                packageName = entry.packageName,
                icon = icon
            )
        }
    }

    fun loadCreateShortcutsForPackage(
        context: Context,
        packageName: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true
    ): List<CreateShortcutActivityItem> {
        if (packageName.isBlank()) return emptyList()
        val pm = context.packageManager
        val queryIntent = Intent(Intent.ACTION_CREATE_SHORTCUT).setPackage(packageName)
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(queryIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(queryIntent, 0)
            }
        }.getOrDefault(emptyList())
        if (resolved.isEmpty()) return emptyList()
        val appName = runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)
        return resolved.mapNotNull { ri ->
            val actInfo = ri.activityInfo ?: return@mapNotNull null
            if (!actInfo.exported) return@mapNotNull null
            val label = runCatching { ri.loadLabel(pm).toString().trim() }.getOrDefault("").ifEmpty { appName }
            val icon = runCatching {
                ri.loadIcon(pm).toShapedIconBitmap(
                    sizePx = 96,
                    iconShape = iconShape,
                    reshapeLegacy = reshapeLegacyIcons,
                    normalizeSize = normalizeIconSizes
                )
            }.getOrNull()
            CreateShortcutActivityItem(
                label = label,
                appName = appName,
                packageName = actInfo.packageName,
                activityName = actInfo.name,
                icon = icon
            )
        }.sortedBy { it.label.lowercase() }
    }

    suspend fun loadCreateShortcutActivities(
        context: Context,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true
    ): List<CreateShortcutActivityItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_CREATE_SHORTCUT)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val selfPkg = context.packageName
        val iconSizePx = (40 * context.resources.displayMetrics.density).toInt().coerceAtLeast(40)
        val appLabelCache = ConcurrentHashMap<String, String>()
        val filtered = resolveInfos
            .asSequence()
            .filter { it.activityInfo != null && it.activityInfo.packageName != selfPkg && it.activityInfo.exported }
            .distinctBy { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
            .toList()
        val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val limiter = Semaphore(workerCount)

        coroutineScope {
            filtered.map { info ->
                async(Dispatchers.IO) {
                    limiter.withPermit {
                        val pkg = info.activityInfo.packageName
                        val cls = info.activityInfo.name
                        val label = info.loadLabel(pm).toString().trim().ifEmpty { pkg }
                        val appName = appLabelCache.computeIfAbsent(pkg) {
                            runCatching {
                                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                            }.getOrDefault(pkg)
                        }
                        val icon = runCatching {
                            info.loadIcon(pm)?.toShapedIconBitmap(
                                sizePx = iconSizePx,
                                iconShape = iconShape,
                                reshapeLegacy = reshapeLegacyIcons,
                                normalizeSize = normalizeIconSizes
                            )
                        }.getOrNull()
                        CreateShortcutActivityItem(
                            label = label,
                            appName = appName,
                            packageName = pkg,
                            activityName = cls,
                            icon = icon
                        )
                    }
                }
            }.awaitAll()
        }.sortedWith(
            compareBy<CreateShortcutActivityItem> { it.appName.lowercase() }
                .thenBy { it.label.lowercase() }
        )
    }

    @Suppress("DEPRECATION")
    fun buildPinnedShortcutFromCreateResult(
        context: Context,
        resultData: Intent,
        fallbackPackage: String
    ): PinnedShortcut? {
        val shortcutIntent: Intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            resultData.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT, Intent::class.java)
        } else {
            resultData.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT)
        } ?: return null

        val name = resultData.getStringExtra(Intent.EXTRA_SHORTCUT_NAME)?.trim().orEmpty()
            .ifEmpty { "Shortcut" }

        val iconBitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            resultData.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON, Bitmap::class.java)
        } else {
            resultData.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON)
        }

        val iconBase64: String? = if (iconBitmap != null) {
            bitmapToBase64Png(iconBitmap, 144)
        } else {
            val iconRes: Intent.ShortcutIconResource? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                resultData.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE, Intent.ShortcutIconResource::class.java)
            } else {
                resultData.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE)
            }
            if (iconRes != null) {
                runCatching {
                    val res = context.packageManager.getResourcesForApplication(iconRes.packageName)
                    val resId = res.getIdentifier(iconRes.resourceName, null, null)
                    if (resId != 0) {
                        val drawable = res.getDrawable(resId, null)
                        drawable?.let { drawableToBase64Png(it, 144) }
                    } else {
                        null
                    }
                }.getOrNull()
            } else {
                null
            }
        }

        val targetPackage = shortcutIntent.component?.packageName
            ?.takeIf { it.isNotBlank() }
            ?: shortcutIntent.`package`?.takeIf { it.isNotBlank() }
            ?: runCatching {
                context.packageManager.resolveActivity(shortcutIntent, 0)?.activityInfo?.packageName
            }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: fallbackPackage
        val intentUri = runCatching { shortcutIntent.toUri(Intent.URI_INTENT_SCHEME) }.getOrNull()
            ?: return null

        return PinnedShortcut(
            id = UUID.randomUUID().toString(),
            label = name,
            packageName = targetPackage,
            shortcutId = null,
            intentUri = intentUri,
            iconBase64 = iconBase64
        )
    }

    internal fun decodeSampledBitmapFromBytes(bytes: ByteArray, targetSizePx: Int): Bitmap? {
        if (bytes.isEmpty()) return null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null
        val targetDim = targetSizePx.coerceAtLeast(32)
        var sample = 1
        while ((minOf(rawW, rawH) / (sample * 2)) >= targetDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    fun bitmapToBase64Png(bitmap: Bitmap, maxSizePx: Int = 144): String? {
        return runCatching {
            val safeBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return@runCatching null
            } else {
                bitmap
            }
            var scaled: Bitmap? = null
            val baos = ByteArrayOutputStream()
            try {
                val maxDim = maxOf(safeBitmap.width, safeBitmap.height).coerceAtLeast(1)
                scaled = if (maxDim > maxSizePx) {
                    val scale = maxSizePx.toFloat() / maxDim.toFloat()
                    Bitmap.createScaledBitmap(
                        safeBitmap,
                        (safeBitmap.width * scale).toInt().coerceAtLeast(1),
                        (safeBitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    safeBitmap
                }
                scaled.compress(Bitmap.CompressFormat.PNG, 100, baos)
            } finally {
                if (scaled != null && scaled !== safeBitmap && scaled !== bitmap) {
                    scaled.recycle()
                }
                if (safeBitmap !== bitmap) {
                    safeBitmap.recycle()
                }
            }
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun drawableToBase64Png(drawable: Drawable, maxSizePx: Int = 144): String? {
        return runCatching {
            val bitmap = if (drawable is AdaptiveIconDrawable) {
                val dim = maxSizePx.coerceIn(64, 192)
                renderAdaptiveUnmaskedSquare(drawable, dim, drawWhiteIfNoBg = false)
            } else {
                val rawWidth = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxSizePx
                val rawHeight = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxSizePx
                val scale = minOf(1f, maxSizePx.toFloat() / maxOf(rawWidth, rawHeight).toFloat())
                val width = (rawWidth * scale).toInt().coerceAtLeast(1)
                val height = (rawHeight * scale).toInt().coerceAtLeast(1)
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
                    val canvas = Canvas(bmp)
                    val prevBounds = android.graphics.Rect(drawable.bounds)
                    try {
                        drawable.setBounds(0, 0, canvas.width, canvas.height)
                        drawable.draw(canvas)
                    } catch (t: Throwable) {
                        bmp.recycle()
                        throw t
                    } finally {
                        drawable.bounds = prevBounds
                    }
                }
            }
            val baos = ByteArrayOutputStream()
            try {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
            } finally {
                bitmap.recycle()
            }
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }
}
