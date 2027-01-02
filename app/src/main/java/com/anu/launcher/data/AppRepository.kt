package com.anu.launcher.data
import java.io.File

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppShortcutItem
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.PinnedShortcut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import android.os.UserManager
import com.anu.launcher.model.AppProfileType

private data class AppIconStyleKey(
    val iconShape: IconShapeOption,
    val reshapeLegacyIcons: Boolean,
    val normalizeIconSizes: Boolean,
    val iconSizePx: Int,
    val systemIconMask: String
)

private data class CachedRenderedAppIcon(
    val lastUpdateTime: Long,
    val versionCode: Long,
    val bitmap: ImageBitmap?
)

object AppRepository {

    private const val MAX_RENDERED_APP_ICON_CACHE_KB = 12 * 1024

    private val iconCacheLock = Any()
    private var cachedIconStyle: AppIconStyleKey? = null
    private val renderedAppIconCache = object : LruCache<String, CachedRenderedAppIcon>(MAX_RENDERED_APP_ICON_CACHE_KB) {
        override fun sizeOf(key: String, value: CachedRenderedAppIcon): Int {
            val bmp = value.bitmap ?: return 1
            return ((bmp.width.toLong() * bmp.height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1)
        }
    }

    /**
     * Builds a packageName -> icon map that prefers Personal profile apps over Work, Clone,
     * or Private Space entries when the same package exists in multiple profiles.
     */
    fun buildAppIconByPackageMap(apps: List<AppInfo>): Map<String, ImageBitmap?> {
        if (apps.isEmpty()) return emptyMap()
        val result = HashMap<String, ImageBitmap?>(apps.size)
        apps.forEach { app ->
            if (!app.isPersonalProfile) {
                result.putIfAbsent(app.packageName, app.icon)
            }
        }
        apps.forEach { app ->
            if (app.isPersonalProfile) {
                result[app.packageName] = app.icon
            }
        }
        return result
    }

    fun invalidateShortcutSearchCache() = AppShortcutRepository.invalidateSearchCache()

    fun evictShortcutIconsForPackage(packageName: String) =
        AppShortcutRepository.evictIconsForPackage(packageName)

    fun clearRenderedIconCache() {
        synchronized(iconCacheLock) {
            renderedAppIconCache.evictAll()
            cachedIconStyle = null
        }
        AppShortcutRepository.clearIconCache()
    }

    internal fun readSystemIconMaskSignature(): String = runCatching {
        val sysRes = android.content.res.Resources.getSystem()
        val resId = sysRes.getIdentifier("config_icon_mask", "string", "android")
        if (resId != 0) sysRes.getString(resId) else ""
    }.getOrDefault("")

    private fun isSystemApplicationInfo(appInfo: ApplicationInfo?): Boolean {
        if (appInfo == null) return false
        val systemFlagMask = ApplicationInfo.FLAG_SYSTEM or
            ApplicationInfo.FLAG_UPDATED_SYSTEM_APP or
            ApplicationInfo.FLAG_PERSISTENT
        return (appInfo.flags and systemFlagMask) != 0
    }

    private fun resolveApplicationInfo(
        context: Context,
        packageName: String,
        userSerialNumber: Long = -1L
    ): ApplicationInfo? {
        if (packageName.isBlank()) return null
        if (userSerialNumber >= 0L) {
            val launcherApps = context.getSystemService(LauncherApps::class.java)
            val userHandle = UserProfileRepository.resolveUserHandle(context, userSerialNumber)
            val profileInfo = runCatching {
                launcherApps?.getApplicationInfo(packageName, 0, userHandle)
            }.getOrNull()
            if (profileInfo != null) return profileInfo
        }
        val pm = context.packageManager
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
        }.getOrNull()
    }

    fun canUninstallApp(context: Context, app: AppInfo): Boolean {
        if (app.isSystemApp) return false
        val um = context.applicationContext.getSystemService(UserManager::class.java)
        val uninstallDisallowed = runCatching {
            um?.hasUserRestriction(UserManager.DISALLOW_UNINSTALL_APPS) == true
        }.getOrDefault(false)
        if (uninstallDisallowed) return false
        val liveInfo = resolveApplicationInfo(
            context = context,
            packageName = app.packageName,
            userSerialNumber = if (app.isPersonalProfile) -1L else app.userSerialNumber
        )
        return !isSystemApplicationInfo(liveInfo)
    }

    private data class PackageStampInfo(
        val firstInstallTime: Long = 0L,
        val lastUpdateTime: Long = 0L,
        val versionCode: Long = 0L,
        val isSystemApp: Boolean = false
    )

    private fun readPackageStamp(pm: PackageManager, packageName: String): PackageStampInfo {
        return runCatching {
            val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            val version = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pi.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pi.versionCode.toLong()
            }
            PackageStampInfo(
                firstInstallTime = pi.firstInstallTime,
                lastUpdateTime = pi.lastUpdateTime,
                versionCode = version,
                isSystemApp = isSystemApplicationInfo(pi.applicationInfo)
            )
        }.getOrDefault(PackageStampInfo())
    }

    internal fun resolveIconRenderSizePx(
        context: Context,
        iconRenderDp: Int = IconAppearanceConfig.BASE_RENDER_ICON_DP
    ): Int {
        val safeDp = iconRenderDp.coerceIn(
            IconAppearanceConfig.MIN_RENDER_ICON_DP,
            IconAppearanceConfig.MAX_RENDER_ICON_DP
        )
        val rawPx = (safeDp * context.resources.displayMetrics.density).toInt()
        val alignedPx = ((rawPx + 4) / 8) * 8
        return alignedPx.coerceIn(72, 192)
    }

    suspend fun loadLaunchableApps(
        context: Context,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true,
        iconRenderDp: Int = IconAppearanceConfig.BASE_RENDER_ICON_DP
    ): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val userManager = context.getSystemService(UserManager::class.java)
        val selfPackage = context.packageName
        val densityDpi = context.resources.displayMetrics.densityDpi
        val iconSizePx = resolveIconRenderSizePx(context, iconRenderDp)
        val styleKey = AppIconStyleKey(
            iconShape = iconShape,
            reshapeLegacyIcons = reshapeLegacyIcons,
            normalizeIconSizes = normalizeIconSizes,
            iconSizePx = iconSizePx,
            systemIconMask = if (iconShape == IconShapeOption.SYSTEM) readSystemIconMaskSignature() else ""
        )
        val diskStyleSig = "${styleKey.iconShape.storageKey}|${styleKey.reshapeLegacyIcons}|${styleKey.normalizeIconSizes}|${styleKey.iconSizePx}|${styleKey.systemIconMask.hashCode()}"
        val diskCacheDir = RenderedIconDiskCache.ensureStyle(context, diskStyleSig)
        invalidateShortcutSearchCache()
        synchronized(iconCacheLock) {
            if (cachedIconStyle != styleKey) {
                renderedAppIconCache.evictAll()
                cachedIconStyle = styleKey
            }
        }

        data class ProfileActivityCandidate(
            val pkg: String,
            val act: String,
            val appKey: String,
            val userSerial: Long,
            val profileType: AppProfileType,
            val isProfilePaused: Boolean,
            val label: String,
            val firstInstallTime: Long,
            val lastUpdateTime: Long,
            val isSystemApp: Boolean,
            val loadDrawable: () -> Drawable
        )

        val candidates = ArrayList<ProfileActivityCandidate>(128)
        val seenKeys = HashSet<String>(128)
        val profiles = runCatching { launcherApps?.profiles }.getOrNull().orEmpty()

        if (launcherApps != null && profiles.isNotEmpty()) {
            profiles.forEach { userHandle ->
                val (profileType, _) = UserProfileRepository.classifyProfile(launcherApps, userHandle)
                val userSerial = runCatching { userManager?.getSerialNumberForUser(userHandle) }.getOrNull() ?: -1L
                val isQuiet = if (profileType == AppProfileType.PERSONAL || userManager == null) {
                    false
                } else {
                    runCatching { userManager.isQuietModeEnabled(userHandle) }.getOrDefault(false)
                }
                // Android 15+ requirement: never surface Private Space apps while Private Space is locked
                if (profileType == AppProfileType.PRIVATE && isQuiet) {
                    return@forEach
                }
                val activityInfos = runCatching { launcherApps.getActivityList(null, userHandle) }
                    .getOrDefault(emptyList())
                activityInfos.forEach { info ->
                    val pkg = info.componentName.packageName
                    if (pkg == selfPackage && profileType == AppProfileType.PERSONAL) return@forEach
                    val act = info.componentName.className
                    val appKey = if (profileType == AppProfileType.PERSONAL || userSerial < 0L) {
                        "$pkg/$act"
                    } else {
                        "$pkg/$act#u$userSerial"
                    }
                    if (!seenKeys.add(appKey)) return@forEach
                    val label = info.label?.toString()?.trim().orEmpty().ifEmpty { pkg }
                    val isSystemApp = isSystemApplicationInfo(info.applicationInfo) ||
                        (profileType != AppProfileType.PERSONAL && isSystemApplicationInfo(
                            runCatching { launcherApps.getApplicationInfo(pkg, 0, userHandle) }.getOrNull()
                        ))
                    val apkModTime = if (profileType == AppProfileType.PERSONAL) {
                        0L
                    } else {
                        info.applicationInfo?.sourceDir
                            ?.takeIf { it.isNotBlank() }
                            ?.let { path -> runCatching { File(path).lastModified() }.getOrDefault(0L) }
                            ?.takeIf { it > 0L }
                            ?: info.firstInstallTime
                    }
                    candidates.add(
                        ProfileActivityCandidate(
                            pkg = pkg,
                            act = act,
                            appKey = appKey,
                            userSerial = if (profileType == AppProfileType.PERSONAL) -1L else userSerial,
                            profileType = profileType,
                            isProfilePaused = profileType == AppProfileType.WORK && isQuiet,
                            label = label,
                            firstInstallTime = info.firstInstallTime,
                            lastUpdateTime = maxOf(info.firstInstallTime, apkModTime).coerceAtLeast(1L),
                            isSystemApp = isSystemApp,
                            loadDrawable = { info.getBadgedIcon(densityDpi) }
                        )
                    )
                }
            }
        } else {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
            resolveInfos.forEach { info ->
                val pkg = info.activityInfo.packageName
                if (pkg == selfPackage) return@forEach
                val act = info.activityInfo.name
                val appKey = "$pkg/$act"
                if (!seenKeys.add(appKey)) return@forEach
                val label = info.loadLabel(pm).toString().trim().ifEmpty { pkg }
                val isSystemApp = isSystemApplicationInfo(info.activityInfo.applicationInfo)
                candidates.add(
                    ProfileActivityCandidate(
                        pkg = pkg,
                        act = act,
                        appKey = appKey,
                        userSerial = -1L,
                        profileType = AppProfileType.PERSONAL,
                        isProfilePaused = false,
                        label = label,
                        firstInstallTime = 0L,
                        lastUpdateTime = 0L,
                        isSystemApp = isSystemApp,
                        loadDrawable = { info.loadIcon(pm) }
                    )
                )
            }
        }

        val activeKeys = candidates.mapTo(HashSet(candidates.size)) { it.appKey }
        val activeDiskFiles = ConcurrentHashMap.newKeySet<String>()
        val pkgStampCache = ConcurrentHashMap<String, PackageStampInfo>()
        val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val workerLimiter = Semaphore(workerCount)

        val apps = coroutineScope {
            candidates.map { item ->
                async(Dispatchers.IO) {
                    workerLimiter.withPermit {
                        val stamp = if (item.profileType == AppProfileType.PERSONAL) {
                            pkgStampCache.computeIfAbsent(item.pkg) { readPackageStamp(pm, item.pkg) }
                        } else {
                            PackageStampInfo(
                                firstInstallTime = item.firstInstallTime,
                                lastUpdateTime = item.lastUpdateTime,
                                versionCode = item.userSerial,
                                isSystemApp = item.isSystemApp
                            )
                        }
                        val firstInstallTime = stamp.firstInstallTime
                        val lastUpdateTime = stamp.lastUpdateTime
                        val versionCode = stamp.versionCode
                        val resolvedIsSystemApp = item.isSystemApp || stamp.isSystemApp
                        val cached = synchronized(iconCacheLock) {
                            if (cachedIconStyle == styleKey) renderedAppIconCache.get(item.appKey) else null
                        }
                        if (lastUpdateTime > 0L) {
                            activeDiskFiles.add(
                                RenderedIconDiskCache.fileNameFor(item.pkg, item.appKey, lastUpdateTime, versionCode)
                            )
                        }
                        val iconBitmap = if (
                            cached != null &&
                            cached.bitmap != null &&
                            lastUpdateTime > 0L &&
                            cached.lastUpdateTime == lastUpdateTime &&
                            cached.versionCode == versionCode
                        ) {
                            cached.bitmap
                        } else {
                            val fromDisk = RenderedIconDiskCache.read(
                                dir = diskCacheDir,
                                packageName = item.pkg,
                                appKey = item.appKey,
                                lastUpdateTime = lastUpdateTime,
                                versionCode = versionCode
                            )
                            val resolved = fromDisk ?: runCatching {
                                item.loadDrawable().toShapedIconBitmap(
                                    sizePx = iconSizePx,
                                    iconShape = iconShape,
                                    reshapeLegacy = reshapeLegacyIcons,
                                    normalizeSize = normalizeIconSizes
                                )
                            }.getOrNull()
                            if (resolved != null && lastUpdateTime > 0L) {
                                if (fromDisk == null) {
                                    RenderedIconDiskCache.write(
                                        dir = diskCacheDir,
                                        packageName = item.pkg,
                                        appKey = item.appKey,
                                        lastUpdateTime = lastUpdateTime,
                                        versionCode = versionCode,
                                        imageBitmap = resolved
                                    )
                                }
                                synchronized(iconCacheLock) {
                                    if (cachedIconStyle == styleKey) {
                                        renderedAppIconCache.put(
                                            item.appKey,
                                            CachedRenderedAppIcon(
                                                lastUpdateTime = lastUpdateTime,
                                                versionCode = versionCode,
                                                bitmap = resolved
                                            )
                                        )
                                    }
                                }
                            }
                            resolved
                        }

                        AppInfo(
                            label = item.label,
                            packageName = item.pkg,
                            activityName = item.act,
                            icon = iconBitmap,
                            firstInstallTime = if (firstInstallTime > 0L) firstInstallTime else item.firstInstallTime,
                            lastUpdateTime = lastUpdateTime,
                            isSystemApp = resolvedIsSystemApp,
                            userSerialNumber = item.userSerial,
                            profileType = item.profileType,
                            isProfilePaused = item.isProfilePaused
                        )
                    }
                }
            }.awaitAll()
        }.sortedBy { it.label.lowercase() }

        // Prune cache entries for uninstalled/removed activities only if style is still current
        synchronized(iconCacheLock) {
            if (cachedIconStyle == styleKey) {
                renderedAppIconCache.snapshot().keys.forEach { key ->
                    if (key !in activeKeys) {
                        renderedAppIconCache.remove(key)
                    }
                }
            }
        }
        RenderedIconDiskCache.pruneToFiles(diskCacheDir, activeDiskFiles)
        apps
    }

    /**
     * Evicts cached rendered icons and shortcut search index entries for a single removed package
     * without scanning other installed apps.
     */
    fun evictPackageCache(packageName: String, userSerialNumber: Long = -1L) {
        if (packageName.isBlank()) return
        invalidateShortcutSearchCache()
        val pkgPrefix = "$packageName/"
        val serialSuffix = if (userSerialNumber >= 0L) "#u$userSerialNumber" else null
        synchronized(iconCacheLock) {
            renderedAppIconCache.snapshot().keys.forEach { key ->
                val matches = key.startsWith(pkgPrefix) && if (serialSuffix != null) {
                    key.endsWith(serialSuffix)
                } else {
                    "#u" !in key
                }
                if (matches) {
                    renderedAppIconCache.remove(key)
                }
            }
        }
        RenderedIconDiskCache.evictPackage(packageName)
        AppShortcutRepository.evictIconsForPackage(packageName)
    }

    /**
     * Checks and reloads launcher activities for a single package on ACTION_PACKAGE_ADDED or
     * ACTION_PACKAGE_CHANGED. Returns null when a component-scoped PACKAGE_CHANGED broadcast
     * does not affect this package's launcher activities, avoiding a full app-list reload.
     */
    suspend fun loadLaunchableAppsForPackage(
        context: Context,
        packageName: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true,
        iconRenderDp: Int = IconAppearanceConfig.BASE_RENDER_ICON_DP,
        userSerialNumber: Long = -1L,
        changedComponents: Set<String>? = null,
        existingPackageApps: List<AppInfo> = emptyList()
    ): List<AppInfo>? = withContext(Dispatchers.IO) {
        if (packageName.isBlank()) return@withContext null

        val pm = context.packageManager
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val userManager = context.getSystemService(UserManager::class.java)
        val userHandle = UserProfileRepository.resolveUserHandle(context, userSerialNumber)
        val (profileType, _) = UserProfileRepository.classifyProfile(launcherApps, userHandle)
        if (packageName == context.packageName && profileType == AppProfileType.PERSONAL) {
            return@withContext null
        }

        val resolvedSerial = if (profileType == AppProfileType.PERSONAL) {
            -1L
        } else if (userSerialNumber >= 0L) {
            userSerialNumber
        } else {
            runCatching { userManager?.getSerialNumberForUser(userHandle) }.getOrNull() ?: -1L
        }
        val isQuiet = if (profileType == AppProfileType.PERSONAL || userManager == null) {
            false
        } else {
            runCatching { userManager.isQuietModeEnabled(userHandle) }.getOrDefault(false)
        }
        if (profileType == AppProfileType.PRIVATE && isQuiet) {
            evictPackageCache(packageName, resolvedSerial)
            return@withContext emptyList()
        }

        data class ReloadedActivityEntry(
            val act: String,
            val appKey: String,
            val label: String,
            val firstInstallTime: Long,
            val lastUpdateTime: Long,
            val isSystemApp: Boolean,
            val loadDrawable: () -> Drawable
        )

        val densityDpi = context.resources.displayMetrics.densityDpi
        val entries: List<ReloadedActivityEntry> = if (launcherApps != null) {
            val seen = HashSet<String>()
            runCatching { launcherApps.getActivityList(packageName, userHandle) }
                .getOrDefault(emptyList())
                .mapNotNull { info ->
                    val act = info.componentName.className
                    val appKey = if (profileType == AppProfileType.PERSONAL || resolvedSerial < 0L) {
                        "$packageName/$act"
                    } else {
                        "$packageName/$act#u$resolvedSerial"
                    }
                    if (!seen.add(appKey)) return@mapNotNull null
                    val label = info.label?.toString()?.trim().orEmpty().ifEmpty { packageName }
                    val isSystemApp = isSystemApplicationInfo(info.applicationInfo) ||
                        (profileType != AppProfileType.PERSONAL && isSystemApplicationInfo(
                            runCatching { launcherApps.getApplicationInfo(packageName, 0, userHandle) }.getOrNull()
                        ))
                    val apkModTime = if (profileType == AppProfileType.PERSONAL) {
                        0L
                    } else {
                        info.applicationInfo?.sourceDir
                            ?.takeIf { it.isNotBlank() }
                            ?.let { path -> runCatching { File(path).lastModified() }.getOrDefault(0L) }
                            ?.takeIf { it > 0L }
                            ?: info.firstInstallTime
                    }
                    ReloadedActivityEntry(
                        act = act,
                        appKey = appKey,
                        label = label,
                        firstInstallTime = info.firstInstallTime,
                        lastUpdateTime = maxOf(info.firstInstallTime, apkModTime).coerceAtLeast(1L),
                        isSystemApp = isSystemApp,
                        loadDrawable = { info.getBadgedIcon(densityDpi) }
                    )
                }
        } else if (profileType == AppProfileType.PERSONAL) {
            val pkgIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                setPackage(packageName)
            }
            val seen = HashSet<String>()
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(pkgIntent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(pkgIntent, 0)
                }
            }.getOrDefault(emptyList())
                .mapNotNull { info ->
                    val act = info.activityInfo.name
                    val appKey = "$packageName/$act"
                    if (!seen.add(appKey)) return@mapNotNull null
                    val label = info.loadLabel(pm).toString().trim().ifEmpty { packageName }
                    val isSystemApp = isSystemApplicationInfo(info.activityInfo.applicationInfo)
                    ReloadedActivityEntry(
                        act = act,
                        appKey = appKey,
                        label = label,
                        firstInstallTime = 0L,
                        lastUpdateTime = 0L,
                        isSystemApp = isSystemApp,
                        loadDrawable = { info.loadIcon(pm) }
                    )
                }
        } else {
            emptyList()
        }

        val oldActivities = existingPackageApps.mapTo(HashSet()) { it.activityName }
        val newActivities = entries.mapTo(HashSet()) { it.act }
        val normalizedChanged = changedComponents?.mapTo(HashSet()) { comp ->
            if (comp.startsWith(".")) "$packageName$comp" else comp
        }
        val wholePackageChanged = normalizedChanged.isNullOrEmpty() || packageName in normalizedChanged
        val affectsLauncherActivity = wholePackageChanged ||
            newActivities != oldActivities ||
            normalizedChanged.any { it in newActivities || it in oldActivities }

        if (!affectsLauncherActivity) {
            return@withContext null
        }

        val iconSizePx = resolveIconRenderSizePx(context, iconRenderDp)
        val styleKey = AppIconStyleKey(
            iconShape = iconShape,
            reshapeLegacyIcons = reshapeLegacyIcons,
            normalizeIconSizes = normalizeIconSizes,
            iconSizePx = iconSizePx,
            systemIconMask = if (iconShape == IconShapeOption.SYSTEM) readSystemIconMaskSignature() else ""
        )
        invalidateShortcutSearchCache()
        val diskStyleSig = "${styleKey.iconShape.storageKey}|${styleKey.reshapeLegacyIcons}|${styleKey.normalizeIconSizes}|${styleKey.iconSizePx}|${styleKey.systemIconMask.hashCode()}"
        val diskCacheDir = RenderedIconDiskCache.ensureStyle(context, diskStyleSig)
        RenderedIconDiskCache.evictPackage(packageName)
        val pkgPrefix = "$packageName/"
        val serialSuffix = if (resolvedSerial >= 0L) "#u$resolvedSerial" else null
        synchronized(iconCacheLock) {
            if (cachedIconStyle != styleKey) {
                renderedAppIconCache.evictAll()
                cachedIconStyle = styleKey
            } else {
                renderedAppIconCache.snapshot().keys.forEach { key ->
                    val matches = key.startsWith(pkgPrefix) && if (serialSuffix != null) {
                        key.endsWith(serialSuffix)
                    } else {
                        "#u" !in key
                    }
                    if (matches) {
                        renderedAppIconCache.remove(key)
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            return@withContext emptyList()
        }

        val personalStamp = if (profileType == AppProfileType.PERSONAL) {
            readPackageStamp(pm, packageName)
        } else {
            null
        }
        val isPaused = profileType == AppProfileType.WORK && isQuiet

        entries.map { entry ->
            val stamp = personalStamp ?: PackageStampInfo(
                firstInstallTime = entry.firstInstallTime,
                lastUpdateTime = entry.lastUpdateTime,
                versionCode = resolvedSerial,
                isSystemApp = entry.isSystemApp
            )
            val firstInstallTime = stamp.firstInstallTime
            val lastUpdateTime = stamp.lastUpdateTime
            val versionCode = stamp.versionCode
            val resolvedIsSystemApp = entry.isSystemApp || stamp.isSystemApp
            val iconBitmap = runCatching {
                entry.loadDrawable().toShapedIconBitmap(
                    sizePx = iconSizePx,
                    iconShape = iconShape,
                    reshapeLegacy = reshapeLegacyIcons,
                    normalizeSize = normalizeIconSizes
                )
            }.getOrNull()
            if (iconBitmap != null && lastUpdateTime > 0L) {
                RenderedIconDiskCache.write(
                    dir = diskCacheDir,
                    packageName = packageName,
                    appKey = entry.appKey,
                    lastUpdateTime = lastUpdateTime,
                    versionCode = versionCode,
                    imageBitmap = iconBitmap
                )
                synchronized(iconCacheLock) {
                    if (cachedIconStyle == styleKey) {
                        renderedAppIconCache.put(
                            entry.appKey,
                            CachedRenderedAppIcon(
                                lastUpdateTime = lastUpdateTime,
                                versionCode = versionCode,
                                bitmap = iconBitmap
                            )
                        )
                    }
                }
            }
            AppInfo(
                label = entry.label,
                packageName = packageName,
                activityName = entry.act,
                icon = iconBitmap,
                firstInstallTime = if (firstInstallTime > 0L) firstInstallTime else entry.firstInstallTime,
                lastUpdateTime = lastUpdateTime,
                isSystemApp = resolvedIsSystemApp,
                userSerialNumber = resolvedSerial,
                profileType = profileType,
                isProfilePaused = isPaused
            )
        }
    }


    suspend fun loadAppShortcuts(
        context: Context,
        app: AppInfo,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true
    ): List<AppShortcutItem> = AppShortcutRepository.loadAppShortcuts(
        context = context,
        app = app,
        iconShape = iconShape,
        reshapeLegacyIcons = reshapeLegacyIcons,
        normalizeIconSizes = normalizeIconSizes
    )

    fun hasShortcutPermission(context: Context): Boolean =
        AppShortcutRepository.hasShortcutPermission(context)

    fun launchShortcutInfoDetailed(context: Context, shortcutInfo: ShortcutInfo): ShortcutLaunchResult =
        AppShortcutRepository.launchShortcutInfoDetailed(context, shortcutInfo)

    fun launchShortcutDetailed(context: Context, shortcut: AppShortcutItem): ShortcutLaunchResult =
        AppShortcutRepository.launchShortcutDetailed(context, shortcut)

    fun launchPinnedShortcutDetailed(context: Context, shortcut: PinnedShortcut): ShortcutLaunchResult =
        AppShortcutRepository.launchPinnedShortcutDetailed(context, shortcut)

    fun launchShortcutInfo(context: Context, shortcutInfo: ShortcutInfo): Boolean =
        AppShortcutRepository.launchShortcutInfo(context, shortcutInfo)

    fun launchShortcut(context: Context, shortcut: AppShortcutItem): Boolean =
        AppShortcutRepository.launchShortcut(context, shortcut)

    fun launchPinnedShortcut(context: Context, shortcut: PinnedShortcut): Boolean =
        AppShortcutRepository.launchPinnedShortcut(context, shortcut)

    fun buildPinnedShortcutFromShortcutInfo(
        context: Context,
        shortcutInfo: ShortcutInfo,
        includeIconBase64: Boolean = false
    ): PinnedShortcut = AppShortcutRepository.buildPinnedShortcutFromShortcutInfo(
        context = context,
        shortcutInfo = shortcutInfo,
        includeIconBase64 = includeIconBase64
    )

    suspend fun encodeShortcutIconBase64(
        context: Context,
        shortcutInfo: ShortcutInfo
    ): String? = AppShortcutRepository.encodeShortcutIconBase64(context, shortcutInfo)

    fun syncSystemPinnedShortcutsForPackage(
        context: Context,
        packageName: String,
        shortcutIds: List<String>,
        userSerialNumber: Long = -1L
    ) = AppShortcutRepository.syncSystemPinnedShortcutsForPackage(
        context = context,
        packageName = packageName,
        shortcutIds = shortcutIds,
        userSerialNumber = userSerialNumber
    )

    suspend fun loadPinnedShortcutIcons(
        context: Context,
        shortcuts: Map<String, PinnedShortcut>,
        iconShape: IconShapeOption,
        reshapeLegacyIcons: Boolean,
        normalizeIconSizes: Boolean = true,
        iconRenderDp: Int = IconAppearanceConfig.BASE_RENDER_ICON_DP
    ): Map<String, ImageBitmap?> = AppShortcutRepository.loadPinnedShortcutIcons(
        context = context,
        shortcuts = shortcuts,
        iconShape = iconShape,
        reshapeLegacyIcons = reshapeLegacyIcons,
        normalizeIconSizes = normalizeIconSizes,
        iconRenderDp = iconRenderDp
    )

    suspend fun loadAllAvailableAppShortcuts(
        context: Context,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true
    ): List<AvailableAppShortcutItem> = AppShortcutRepository.loadAllAvailableAppShortcuts(
        context = context,
        iconShape = iconShape,
        reshapeLegacyIcons = reshapeLegacyIcons,
        normalizeIconSizes = normalizeIconSizes
    )

    suspend fun searchAppShortcuts(
        context: Context,
        query: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true,
        limit: Int = 16
    ): List<AvailableAppShortcutItem> = AppShortcutRepository.searchAppShortcuts(
        context = context,
        query = query,
        iconShape = iconShape,
        reshapeLegacyIcons = reshapeLegacyIcons,
        normalizeIconSizes = normalizeIconSizes,
        limit = limit
    )

    fun loadCreateShortcutsForPackage(
        context: Context,
        packageName: String,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true
    ): List<CreateShortcutActivityItem> = AppShortcutRepository.loadCreateShortcutsForPackage(
        context = context,
        packageName = packageName,
        iconShape = iconShape,
        reshapeLegacyIcons = reshapeLegacyIcons,
        normalizeIconSizes = normalizeIconSizes
    )

    suspend fun loadCreateShortcutActivities(
        context: Context,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true
    ): List<CreateShortcutActivityItem> = AppShortcutRepository.loadCreateShortcutActivities(
        context = context,
        iconShape = iconShape,
        reshapeLegacyIcons = reshapeLegacyIcons,
        normalizeIconSizes = normalizeIconSizes
    )

    fun buildPinnedShortcutFromCreateResult(
        context: Context,
        resultData: Intent,
        fallbackPackage: String
    ): PinnedShortcut? = AppShortcutRepository.buildPinnedShortcutFromCreateResult(
        context = context,
        resultData = resultData,
        fallbackPackage = fallbackPackage
    )

    fun bitmapToBase64Png(bitmap: Bitmap, maxSizePx: Int = 144): String? =
        AppShortcutRepository.bitmapToBase64Png(bitmap, maxSizePx)

    fun drawableToBase64Png(drawable: Drawable, maxSizePx: Int = 144): String? =
        AppShortcutRepository.drawableToBase64Png(drawable, maxSizePx)
}
