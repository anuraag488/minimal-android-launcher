package com.anu.launcher.data

import android.Manifest
import android.content.ActivityNotFoundException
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
import android.os.UserHandle
import android.os.UserManager
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.service.PendingIntentCompat
import java.net.URISyntaxException
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.AppShortcutItem
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.IconAppearanceConfig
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
sealed interface ShortcutLaunchResult {
    data object Success : ShortcutLaunchResult
    data object NotDefaultLauncher : ShortcutLaunchResult
    data object ProfilePaused : ShortcutLaunchResult
    data class AppNotInstalled(val packageName: String) : ShortcutLaunchResult
    data class ShortcutDisabled(val disabledMessage: String? = null) : ShortcutLaunchResult
    data object ShortcutMissing : ShortcutLaunchResult
    data class Failed(val reason: String? = null) : ShortcutLaunchResult

    val isSuccess: Boolean get() = this is Success

    fun userMessage(): String = when (this) {
        Success -> ""
        NotDefaultLauncher -> "Set Anu Launcher as default home app to open shortcuts"
        ProfilePaused -> "Profile is paused — unpause it to open this shortcut"
        is AppNotInstalled -> "App is no longer installed"
        is ShortcutDisabled -> disabledMessage?.takeIf { it.isNotBlank() }
            ?: "This shortcut is currently unavailable"
        ShortcutMissing -> "Shortcut is no longer available — try re-pinning it"
        is Failed -> reason?.takeIf { it.isNotBlank() } ?: "Unable to open shortcut"
    }
}

internal object AppShortcutRepository {

    private const val SHORTCUT_SEARCH_CACHE_TTL_MS = 30_000L
    private const val MAX_RENDERED_SHORTCUT_ICON_CACHE_KB = 4 * 1024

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
    private val pinSyncLock = Any()
    private val renderedShortcutIconCache = object : LruCache<String, ImageBitmap>(MAX_RENDERED_SHORTCUT_ICON_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width.toLong() * value.height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1)
    }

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

    private fun shortcutQueryFlags(): Int {
        var flags = LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            flags = flags or LauncherApps.ShortcutQuery.FLAG_MATCH_CACHED
        }
        return flags
    }

    private fun isProfilePaused(context: Context, userHandle: UserHandle): Boolean {
        if (userHandle == Process.myUserHandle()) return false
        val um = context.applicationContext.getSystemService(UserManager::class.java) ?: return false
        return runCatching { um.isQuietModeEnabled(userHandle) }.getOrDefault(false)
    }

    private fun isPackageInstalledForUser(
        launcherApps: LauncherApps,
        packageName: String,
        userHandle: UserHandle
    ): Boolean {
        if (packageName.isBlank()) return false
        return runCatching {
            launcherApps.getApplicationInfo(packageName, 0, userHandle)
            true
        }.getOrDefault(false)
    }

    private fun queryLiveShortcut(
        launcherApps: LauncherApps,
        packageName: String,
        shortcutId: String,
        userHandle: UserHandle,
        includeAnyLauncherPinned: Boolean = false
    ): ShortcutInfo? {
        if (packageName.isBlank() || shortcutId.isBlank()) return null
        var flags = shortcutQueryFlags()
        if (includeAnyLauncherPinned && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            flags = flags or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED_BY_ANY_LAUNCHER
        }
        val query = LauncherApps.ShortcutQuery().apply {
            setPackage(packageName)
            setShortcutIds(listOf(shortcutId))
            setQueryFlags(flags)
        }
        return runCatching {
            launcherApps.getShortcuts(query, userHandle)?.firstOrNull()
        }.getOrNull()
    }

    private fun describeDisabledShortcut(info: ShortcutInfo): String? {
        val explicit = info.disabledMessage?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null) return explicit
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return when (info.disabledReason) {
                ShortcutInfo.DISABLED_REASON_APP_CHANGED,
                ShortcutInfo.DISABLED_REASON_BACKUP_NOT_SUPPORTED,
                ShortcutInfo.DISABLED_REASON_VERSION_LOWER,
                ShortcutInfo.DISABLED_REASON_SIGNATURE_MISMATCH ->
                    "Shortcut expired after an app update or restore — re-pin it from the app"
                ShortcutInfo.DISABLED_REASON_BY_APP ->
                    "This shortcut was disabled by its app"
                else -> null
            }
        }
        return null
    }

    private fun tryAdoptAndStartShortcut(
        launcherApps: LauncherApps,
        packageName: String,
        shortcutId: String,
        userHandle: UserHandle
    ): Result<Unit> {
        synchronized(pinSyncLock) {
            val currentPinnedIds = runCatching {
                val pinQuery = LauncherApps.ShortcutQuery().apply {
                    setPackage(packageName)
                    setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
                }
                launcherApps.getShortcuts(pinQuery, userHandle).orEmpty().map { it.id }
            }.getOrDefault(emptyList())
            val mergedIds = (currentPinnedIds + shortcutId).distinct()
            runCatching {
                launcherApps.pinShortcuts(packageName, mergedIds, userHandle)
            }.onFailure { err ->
                LauncherLogger.w("AppShortcutRepository", "Auto-adopt pinShortcuts failed for $packageName/$shortcutId", err)
            }
        }
        return startSystemShortcut(launcherApps, packageName, shortcutId, userHandle)
    }

    private fun formatShortcutDiagnostics(
        liveInfo: ShortcutInfo?,
        anyLauncherInfo: ShortcutInfo?
    ): String {
        val info = liveInfo ?: anyLauncherInfo ?: return "liveFound=false anyLauncherFound=false"
        val cached = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) info.isCached else false
        val disabledReason = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.disabledReason else -1
        return "liveFound=${liveInfo != null} anyLauncherFound=${anyLauncherInfo != null} " +
            "pinned=${info.isPinned} dynamic=${info.isDynamic} manifest=${info.isDeclaredInManifest} " +
            "cached=$cached enabled=${info.isEnabled} disabledReason=$disabledReason " +
            "activity=${info.activity?.flattenToShortString() ?: "null"}"
    }

    private fun startSystemShortcut(
        launcherApps: LauncherApps,
        packageName: String,
        shortcutId: String,
        userHandle: UserHandle
    ): Result<Unit> {
        val startOptions = PendingIntentCompat.buildBackgroundStartOptions()
        val firstAttempt = runCatching {
            launcherApps.startShortcut(packageName, shortcutId, null, startOptions, userHandle)
        }
        if (firstAttempt.isSuccess || startOptions == null) {
            return firstAttempt
        }
        return runCatching {
            launcherApps.startShortcut(packageName, shortcutId, null, null, userHandle)
        }
    }

    fun launchShortcutInfoDetailed(context: Context, shortcutInfo: ShortcutInfo): ShortcutLaunchResult {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
            ?: return ShortcutLaunchResult.Failed()
        if (!hasShortcutPermission(context)) {
            LauncherLogger.w("AppShortcutRepository", "Shortcut launch blocked: missing shortcut host permission for ${shortcutInfo.`package`}/${shortcutInfo.id}")
            return ShortcutLaunchResult.NotDefaultLauncher
        }
        if (!shortcutInfo.isEnabled) {
            val disabledMsg = shortcutInfo.disabledMessage?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            return ShortcutLaunchResult.ShortcutDisabled(disabledMsg)
        }
        val handle = shortcutInfo.userHandle
        if (isProfilePaused(context, handle)) {
            return ShortcutLaunchResult.ProfilePaused
        }

        val startOptions = PendingIntentCompat.buildBackgroundStartOptions()
        val directAttempt = runCatching {
            launcherApps.startShortcut(shortcutInfo, null, startOptions)
        }
        if (directAttempt.isSuccess) return ShortcutLaunchResult.Success

        // Retry by package + id (and without startOptions) in case the ShortcutInfo snapshot went stale
        val retryAttempt = startSystemShortcut(launcherApps, shortcutInfo.`package`, shortcutInfo.id, handle)
        if (retryAttempt.isSuccess) return ShortcutLaunchResult.Success

        val err = retryAttempt.exceptionOrNull() ?: directAttempt.exceptionOrNull()
        LauncherLogger.e(
            "AppShortcutRepository",
            "Failed to launch ShortcutInfo ${shortcutInfo.`package`}/${shortcutInfo.id}",
            err
        )
        return classifySystemShortcutFailure(
            context = context,
            launcherApps = launcherApps,
            packageName = shortcutInfo.`package`,
            handles = listOf(handle),
            err = err
        )
    }

    fun launchShortcutDetailed(context: Context, shortcut: AppShortcutItem): ShortcutLaunchResult {
        return launchShortcutInfoDetailed(context, shortcut.shortcutInfo)
    }

    fun launchPinnedShortcutDetailed(context: Context, shortcut: PinnedShortcut): ShortcutLaunchResult {
        if (LauncherBuiltinShortcuts.isBuiltin(shortcut)) return ShortcutLaunchResult.Failed()

        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val sid = shortcut.shortcutId
        val hasIntentFallback = !shortcut.intentUri.isNullOrBlank()

        if (!sid.isNullOrBlank()) {
            if (launcherApps == null) {
                if (!hasIntentFallback) return ShortcutLaunchResult.Failed()
            } else if (!hasShortcutPermission(context)) {
                LauncherLogger.w("AppShortcutRepository", "Pinned shortcut launch blocked: not default launcher (${shortcut.packageName}/$sid)")
                if (!hasIntentFallback) return ShortcutLaunchResult.NotDefaultLauncher
            } else {
                val preferredHandle = UserProfileRepository.resolveUserHandle(context, shortcut.userSerialNumber)
                val candidateHandles = buildList {
                    add(preferredHandle)
                    if (shortcut.userSerialNumber < 0L) {
                        runCatching { launcherApps.profiles }.getOrNull().orEmpty().forEach { h ->
                            if (h != preferredHandle) add(h)
                        }
                    }
                }

                var sawPausedProfile = false
                var lastErr: Throwable? = null
                var lastDiag = "liveFound=false anyLauncherFound=false"

                for (handle in candidateHandles) {
                    val liveInfo = queryLiveShortcut(launcherApps, shortcut.packageName, sid, handle)
                    val anyLauncherInfo = if (liveInfo == null) {
                        queryLiveShortcut(launcherApps, shortcut.packageName, sid, handle, includeAnyLauncherPinned = true)
                    } else {
                        null
                    }
                    val resolvedInfo = liveInfo ?: anyLauncherInfo
                    if (resolvedInfo != null) {
                        lastDiag = formatShortcutDiagnostics(liveInfo, anyLauncherInfo)
                    }
                    if (resolvedInfo != null && !resolvedInfo.isEnabled) {
                        return ShortcutLaunchResult.ShortcutDisabled(describeDisabledShortcut(resolvedInfo))
                    }
                    if (isProfilePaused(context, handle)) {
                        if (resolvedInfo != null || isPackageInstalledForUser(launcherApps, shortcut.packageName, handle)) {
                            sawPausedProfile = true
                        }
                        continue
                    }
                    // If probing fallback profiles for a legacy shortcut, skip profiles that don't have it
                    if (handle != preferredHandle && resolvedInfo == null) {
                        continue
                    }

                    val attempt = startSystemShortcut(launcherApps, shortcut.packageName, sid, handle)
                    if (attempt.isSuccess) return ShortcutLaunchResult.Success

                    // If Android still knows about this shortcut (e.g., dynamic/cached/other-launcher),
                    // adopt it into Anu Launcher's pin set and retry once.
                    if (resolvedInfo != null && !resolvedInfo.isPinned) {
                        val adoptAttempt = tryAdoptAndStartShortcut(launcherApps, shortcut.packageName, sid, handle)
                        if (adoptAttempt.isSuccess) return ShortcutLaunchResult.Success
                        lastErr = adoptAttempt.exceptionOrNull() ?: attempt.exceptionOrNull()
                    } else {
                        lastErr = attempt.exceptionOrNull()
                    }
                }

                if (!hasIntentFallback) {
                    if (sawPausedProfile) return ShortcutLaunchResult.ProfilePaused
                    LauncherLogger.e(
                        "AppShortcutRepository",
                        "Failed to launch pinned shortcut ${shortcut.packageName}/$sid (serial=${shortcut.userSerialNumber}, $lastDiag)",
                        lastErr
                    )
                    return classifySystemShortcutFailure(
                        context = context,
                        launcherApps = launcherApps,
                        packageName = shortcut.packageName,
                        handles = candidateHandles,
                        err = lastErr
                    )
                }
            }
        }

        if (!shortcut.intentUri.isNullOrBlank()) {
            return launchLegacyIntentShortcut(context, shortcut)
        }

        return ShortcutLaunchResult.ShortcutMissing
    }

    private fun classifySystemShortcutFailure(
        context: Context,
        launcherApps: LauncherApps,
        packageName: String,
        handles: List<UserHandle>,
        err: Throwable?
    ): ShortcutLaunchResult {
        if (!hasShortcutPermission(context)) {
            return ShortcutLaunchResult.NotDefaultLauncher
        }
        if (handles.any { isProfilePaused(context, it) }) {
            return ShortcutLaunchResult.ProfilePaused
        }
        if (packageName.isNotBlank() && handles.none { isPackageInstalledForUser(launcherApps, packageName, it) }) {
            return ShortcutLaunchResult.AppNotInstalled(packageName)
        }
        return when (err) {
            is SecurityException -> ShortcutLaunchResult.Failed("Permission denied by target app")
            is ActivityNotFoundException,
            is IllegalStateException -> ShortcutLaunchResult.ShortcutMissing
            else -> ShortcutLaunchResult.ShortcutMissing
        }
    }

    private fun parseLegacyShortcutIntent(rawUri: String): Intent? = try {
        Intent.parseUri(rawUri, Intent.URI_INTENT_SCHEME)
    } catch (_: URISyntaxException) {
        runCatching { Intent.parseUri(rawUri, 0) }.getOrNull()
    }

    fun resolveLegacyShortcutPackageName(
        context: Context,
        intentUri: String?
    ): String {
        val rawUri = intentUri?.takeIf { it.isNotBlank() } ?: return ""
        val parsed = parseLegacyShortcutIntent(rawUri) ?: return ""
        parsed.selector = null
        return parsed.component?.packageName
            ?: parsed.`package`
            ?: runCatching {
                context.packageManager.resolveActivity(parsed, 0)?.activityInfo?.packageName
            }.getOrNull()
            ?: ""
    }

    private fun launchLegacyIntentShortcut(
        context: Context,
        shortcut: PinnedShortcut
    ): ShortcutLaunchResult {
        val rawUri = shortcut.intentUri ?: return ShortcutLaunchResult.ShortcutMissing
        val parsedIntent = parseLegacyShortcutIntent(rawUri) ?: run {
            LauncherLogger.e("AppShortcutRepository", "Malformed shortcut intentUri for '${shortcut.label}'")
            return ShortcutLaunchResult.ShortcutMissing
        }

        val grantFlagsMask = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION

        val intent = parsedIntent.apply {
            selector = null
            flags = (flags and grantFlagsMask.inv()) or Intent.FLAG_ACTIVITY_NEW_TASK
        }

        if (
            intent.component?.packageName == context.packageName ||
            intent.`package` == context.packageName
        ) {
            LauncherLogger.w("AppShortcutRepository", "Blocked self-targeting shortcut intent for '${shortcut.label}'")
            return ShortcutLaunchResult.Failed()
        }

        // Direct Dial shortcuts use ACTION_CALL; fall back to ACTION_DIAL if CALL_PHONE is not granted
        if (
            intent.action == Intent.ACTION_CALL &&
            context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED
        ) {
            intent.action = Intent.ACTION_DIAL
        }

        val startOptions = PendingIntentCompat.buildBackgroundStartOptions()
        val firstAttempt = runCatching {
            if (startOptions != null) {
                context.startActivity(intent, startOptions)
            } else {
                context.startActivity(intent)
            }
        }
        if (firstAttempt.isSuccess) return ShortcutLaunchResult.Success

        if (startOptions != null) {
            val plainAttempt = runCatching { context.startActivity(intent) }
            if (plainAttempt.isSuccess) return ShortcutLaunchResult.Success
        }

        val err = firstAttempt.exceptionOrNull()
        LauncherLogger.e(
            "AppShortcutRepository",
            "Failed to start legacy shortcut intent for '${shortcut.label}' (pkg=${shortcut.packageName})",
            err
        )
        val targetPkg = intent.component?.packageName
            ?: intent.`package`
            ?: shortcut.packageName
        if (err is ActivityNotFoundException && targetPkg.isNotBlank()) {
            val installed = runCatching {
                context.packageManager.getApplicationInfo(targetPkg, 0)
                true
            }.getOrDefault(false)
            if (!installed) return ShortcutLaunchResult.AppNotInstalled(targetPkg)
            return ShortcutLaunchResult.ShortcutMissing
        }
        if (err is SecurityException) {
            return ShortcutLaunchResult.Failed("Permission denied by target app")
        }
        return ShortcutLaunchResult.Failed()
    }

    fun launchShortcutInfo(context: Context, shortcutInfo: ShortcutInfo): Boolean {
        return launchShortcutInfoDetailed(context, shortcutInfo).isSuccess
    }

    fun launchShortcut(context: Context, shortcut: AppShortcutItem): Boolean {
        return launchShortcutDetailed(context, shortcut).isSuccess
    }

    fun launchPinnedShortcut(context: Context, shortcut: PinnedShortcut): Boolean {
        return launchPinnedShortcutDetailed(context, shortcut).isSuccess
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
        val userSerial = if (shortcutInfo.userHandle == Process.myUserHandle()) {
            -1L
        } else {
            val um = context.applicationContext.getSystemService(UserManager::class.java)
            runCatching { um?.getSerialNumberForUser(shortcutInfo.userHandle) }.getOrNull() ?: -1L
        }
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
            iconBase64 = iconBase64,
            userSerialNumber = userSerial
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
        shortcutIds: List<String>,
        userSerialNumber: Long = -1L
    ) {
        if (packageName.isBlank()) return
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return
        if (!runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)) return
        invalidateSearchCache()
        val handle = UserProfileRepository.resolveUserHandle(context, userSerialNumber)
        synchronized(pinSyncLock) {
            runCatching {
                launcherApps.pinShortcuts(packageName, shortcutIds.distinct(), handle)
            }.onFailure { err ->
                LauncherLogger.w("AppShortcutRepository", "pinShortcuts failed for $packageName (serial=$userSerialNumber)", err)
            }
        }
    }

    suspend fun loadPinnedShortcutIcons(
        context: Context,
        shortcuts: Map<String, PinnedShortcut>,
        iconShape: IconShapeOption,
        reshapeLegacyIcons: Boolean,
        normalizeIconSizes: Boolean = true,
        iconRenderDp: Int = IconAppearanceConfig.BASE_RENDER_ICON_DP
    ): Map<String, ImageBitmap?> = withContext(Dispatchers.IO) {
        if (shortcuts.isEmpty()) return@withContext emptyMap()

        val densityDpi = context.resources.displayMetrics.densityDpi
        val iconSizePx = AppRepository.resolveIconRenderSizePx(context, iconRenderDp)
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
            .filter { it.isEnabled && it.`package` != selfPkg && (it.activity != null || it.isPinned) }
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
                        .filter { it.isEnabled && it.`package` != selfPkg && (it.activity != null || it.isPinned) }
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
