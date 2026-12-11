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
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.AppShortcutItem
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import java.io.ByteArrayOutputStream
import java.util.UUID
import com.anu.launcher.ui.components.createIconMaskPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

object AppRepository {

    suspend fun loadLaunchableApps(
        context: Context,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false,
        normalizeIconSizes: Boolean = true
    ): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val selfPackage = context.packageName
        // Render at crisp 96dp so scaling icons up to 180% stays sharp
        val iconSizePx = (96 * context.resources.displayMetrics.density).toInt().coerceIn(96, 320)

        resolveInfos
            .asSequence()
            .filter { it.activityInfo.packageName != selfPackage }
            .map { info ->
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                    .ifEmpty { info.activityInfo.packageName }
                val iconBitmap = runCatching {
                    info.loadIcon(pm).toShapedIconBitmap(
                        sizePx = iconSizePx,
                        iconShape = iconShape,
                        reshapeLegacy = reshapeLegacyIcons,
                        normalizeSize = normalizeIconSizes
                    )
                }.getOrNull()

                AppInfo(
                    label = label,
                    packageName = info.activityInfo.packageName,
                    activityName = info.activityInfo.name,
                    icon = iconBitmap
                )
            }
            .distinctBy { it.key }
            .sortedBy { it.label.lowercase() }
            .toList()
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

        val userHandle = Process.myUserHandle()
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
                val intent = Intent.parseUri(shortcut.intentUri, Intent.URI_INTENT_SCHEME).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
        return false
    }

    fun buildPinnedShortcutFromShortcutInfo(
        context: Context,
        shortcutInfo: ShortcutInfo
    ): PinnedShortcut {
        val label = (shortcutInfo.shortLabel ?: shortcutInfo.longLabel)
            ?.toString()?.trim().orEmpty()
            .ifEmpty { "Shortcut" }
        val pkg = shortcutInfo.`package`
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val densityDpi = context.resources.displayMetrics.densityDpi
        val drawable = runCatching {
            launcherApps?.getShortcutIconDrawable(shortcutInfo, densityDpi)
        }.getOrNull()
        val iconBase64 = drawable?.let { drawableToBase64Png(it, 144) }
        return PinnedShortcut(
            id = UUID.randomUUID().toString(),
            label = label,
            packageName = pkg,
            shortcutId = shortcutInfo.id,
            intentUri = null,
            iconBase64 = iconBase64
        )
    }

    fun syncSystemPinnedShortcutsForPackage(
        context: Context,
        packageName: String,
        shortcutIds: List<String>
    ) {
        if (packageName.isBlank()) return
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return
        if (!runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)) return
        runCatching {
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

        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val hasHostPerm = launcherApps != null && runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
        val densityDpi = context.resources.displayMetrics.densityDpi
        val iconSizePx = (96 * context.resources.displayMetrics.density).toInt().coerceIn(96, 320)
        val userHandle = Process.myUserHandle()

        // Batch-fetch live ShortcutInfo per package for launcher shortcuts
        val liveShortcutsByPkgAndId = HashMap<Pair<String, String>, ShortcutInfo>()
        if (hasHostPerm && launcherApps != null) {
            val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
            val packages = shortcuts.values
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

        shortcuts.mapValues { (_, pinned) ->
            if (LauncherBuiltinShortcuts.isBuiltin(pinned)) return@mapValues null
            val liveDrawable = if (!pinned.shortcutId.isNullOrBlank() && launcherApps != null) {
                val info = liveShortcutsByPkgAndId[pinned.packageName to (pinned.shortcutId ?: "")]
                if (info != null) {
                    runCatching { launcherApps.getShortcutIconDrawable(info, densityDpi) }.getOrNull()
                } else {
                    null
                }
            } else {
                null
            }

            if (liveDrawable != null) {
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
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
                    BitmapDrawable(context.resources, bmp).toShapedIconBitmap(
                        sizePx = iconSizePx,
                        iconShape = iconShape,
                        reshapeLegacy = reshapeLegacyIcons,
                        normalizeSize = normalizeIconSizes
                    )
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
        }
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
        val appLabelCache = HashMap<String, String>()
        val selfPkg = context.packageName

        rawShortcuts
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
            .sortedWith(
                compareBy<AvailableAppShortcutItem> { it.appName.lowercase() }
                    .thenBy { it.label.lowercase() }
            )
            .toList()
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

        if (rawShortcuts.isEmpty()) return@withContext emptyList()

        val appLabelCache = HashMap<String, String>()
        val selfPkg = context.packageName

        val matched = rawShortcuts
            .asSequence()
            .filter { it.isEnabled && it.`package` != selfPkg }
            .distinctBy { "${it.`package`}/${it.id}" }
            .mapNotNull { info ->
                val label = (info.shortLabel ?: info.longLabel)?.toString()?.trim().orEmpty()
                    .ifEmpty { "Shortcut" }
                val pkg = info.`package`
                val appName = appLabelCache.getOrPut(pkg) {
                    runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
                }
                val labelRank = AppSearchMatcher.labelOrPackageMatchRank(label, pkg, q)
                val appRank = when (AppSearchMatcher.labelOrPackageMatchRank(appName, pkg, q)) {
                    0 -> 2
                    1 -> 3
                    2 -> 4
                    3 -> 5
                    4 -> 6
                    else -> -1
                }
                val rank = listOf(labelRank, appRank).filter { it >= 0 }.minOrNull()
                    ?: return@mapNotNull null
                Triple(info, Pair(label, appName), rank)
            }
            .sortedWith(
                compareBy<Triple<ShortcutInfo, Pair<String, String>, Int>> { it.third }
                    .thenBy { it.second.first.lowercase() }
                    .thenBy { it.second.second.lowercase() }
            )
            .take(limit)
            .toList()

        if (matched.isEmpty()) return@withContext emptyList()

        val densityDpi = context.resources.displayMetrics.densityDpi
        val iconSizePx = (44 * context.resources.displayMetrics.density).toInt().coerceIn(48, 192)

        matched.map { (info, labels, _) ->
            val (label, appName) = labels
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
                packageName = info.`package`,
                icon = icon
            )
        }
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
        val appLabelCache = HashMap<String, String>()

        resolveInfos
            .asSequence()
            .filter { it.activityInfo != null && it.activityInfo.packageName != selfPkg && it.activityInfo.exported }
            .map { info ->
                val pkg = info.activityInfo.packageName
                val cls = info.activityInfo.name
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                val appName = appLabelCache.getOrPut(pkg) {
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
            .distinctBy { "${it.packageName}/${it.activityName}" }
            .sortedWith(
                compareBy<CreateShortcutActivityItem> { it.appName.lowercase() }
                    .thenBy { it.label.lowercase() }
            )
            .toList()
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
            ?: shortcutIntent.`package`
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

    fun bitmapToBase64Png(bitmap: Bitmap, maxSizePx: Int = 144): String? {
        return runCatching {
            val maxDim = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
            val scaled = if (maxDim > maxSizePx) {
                val scale = maxSizePx.toFloat() / maxDim.toFloat()
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val baos = ByteArrayOutputStream()
            try {
                scaled.compress(Bitmap.CompressFormat.PNG, 100, baos)
            } finally {
                if (scaled !== bitmap) scaled.recycle()
            }
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun drawableToBase64Png(drawable: Drawable, maxSizePx: Int = 144): String? {
        return runCatching {
            val bitmap = if (drawable is AdaptiveIconDrawable) {
                val dim = maxSizePx.coerceIn(64, 192)
                renderAdaptiveUnmaskedSquare(drawable, dim, drawWhiteIfNoBg = true)
            } else {
                val rawWidth = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxSizePx
                val rawHeight = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxSizePx
                val scale = minOf(1f, maxSizePx.toFloat() / maxOf(rawWidth, rawHeight).toFloat())
                val width = (rawWidth * scale).toInt().coerceAtLeast(1)
                val height = (rawHeight * scale).toInt().coerceAtLeast(1)
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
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

internal fun Drawable.toShapedIconBitmap(
    sizePx: Int,
    iconShape: IconShapeOption,
    reshapeLegacy: Boolean,
    normalizeSize: Boolean = true
): ImageBitmap {
    val safeSize = sizePx.coerceAtLeast(32)

    if (this is AdaptiveIconDrawable) {
        return renderAdaptiveWithShape(
            adaptive = this,
            sizePx = safeSize,
            iconShape = iconShape,
            reshapeLegacy = reshapeLegacy,
            normalizeSize = normalizeSize
        ).asImageBitmap()
    }

    // Legacy (non-adaptive) drawable
    if (!reshapeLegacy && !normalizeSize) {
        return toImageBitmap(safeSize)
    }
    return renderLegacyNormalizedOrReshaped(
        drawable = this,
        sizePx = safeSize,
        iconShape = iconShape,
        reshapeLegacy = reshapeLegacy,
        normalizeSize = normalizeSize
    ).asImageBitmap()
}

private fun renderAdaptiveUnmaskedSquare(
    adaptive: AdaptiveIconDrawable,
    sizePx: Int,
    drawWhiteIfNoBg: Boolean
): Bitmap {
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    // Adaptive layers are 108dp for a 72dp viewport -> 0.25x extra bleed on every side
    val inset = (sizePx * AdaptiveIconDrawable.getExtraInsetFraction()).roundToInt()
    val layerBounds = Rect(-inset, -inset, sizePx + inset, sizePx + inset)

    val bg = adaptive.background
    if (bg != null) {
        bg.bounds = layerBounds
        bg.draw(canvas)
    } else if (drawWhiteIfNoBg) {
        canvas.drawColor(AndroidColor.WHITE)
    }

    val fg = adaptive.foreground
    if (fg != null) {
        fg.bounds = layerBounds
        fg.draw(canvas)
    }
    return output
}

private fun renderAdaptiveWithShape(
    adaptive: AdaptiveIconDrawable,
    sizePx: Int,
    iconShape: IconShapeOption,
    reshapeLegacy: Boolean,
    normalizeSize: Boolean
): Bitmap {
    val unmasked = renderAdaptiveUnmaskedSquare(
        adaptive = adaptive,
        sizePx = sizePx,
        drawWhiteIfNoBg = !normalizeSize
    )
    try {
        if (normalizeSize || reshapeLegacy) {
            val metrics = analyzeIconBitmap(unmasked)
            val isFullBleedAdaptive = metrics.opaqueSamples > 0 &&
                metrics.cornersOpaque &&
                metrics.contentW >= sizePx * 0.88f &&
                metrics.contentH >= sizePx * 0.88f &&
                metrics.overallOpaqueRatio >= 0.78f
            if (!isFullBleedAdaptive) {
                // Adaptive wrapper has transparent background, pre-baked OEM squircle corners, or outer padding
                return renderNormalizedFromRawBitmap(
                    rawBitmap = unmasked,
                    metrics = metrics,
                    sizePx = sizePx,
                    iconShape = iconShape,
                    reshapeLegacy = reshapeLegacy,
                    normalizeSize = normalizeSize
                )
            }
        }

        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val maskPath = createIconMaskPath(iconShape, sizePx.toFloat())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val save = canvas.save()
        canvas.clipPath(maskPath)
        canvas.drawBitmap(unmasked, 0f, 0f, paint)
        canvas.restoreToCount(save)
        return output
    } finally {
        unmasked.recycle()
    }
}

private data class IconVisualMetrics(
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int,
    val contentW: Int,
    val contentH: Int,
    val opaqueSamples: Int,
    val overallOpaqueRatio: Float,
    val bboxFillRatio: Float,
    val solidBboxFillRatio: Float,
    val aspectRatio: Float,
    val cornersOpaque: Boolean,
    val hasThinOpaqueFrame: Boolean,
    val avgLuminance: Double,
    val perimeterColor: Int?
)

private fun analyzeIconBitmap(rawBitmap: Bitmap): IconVisualMetrics {
    val sizePx = rawBitmap.width.coerceAtLeast(1)
    val heightPx = rawBitmap.height.coerceAtLeast(1)
    var minX = sizePx
    var minY = heightPx
    var maxX = -1
    var maxY = -1
    var opaqueSamples = 0
    var totalSamples = 0
    var sumR = 0L
    var sumG = 0L
    var sumB = 0L

    val step = (maxOf(sizePx, heightPx) / 48).coerceAtLeast(1)
    var y = 0
    while (y < heightPx) {
        var x = 0
        while (x < sizePx) {
            totalSamples++
            val pixel = rawBitmap.getPixel(x, y)
            if (AndroidColor.alpha(pixel) >= 64) {
                opaqueSamples++
                if (x < minX) minX = x
                if (y < minY) minY = y
                if (x > maxX) maxX = x
                if (y > maxY) maxY = y
                sumR += AndroidColor.red(pixel)
                sumG += AndroidColor.green(pixel)
                sumB += AndroidColor.blue(pixel)
            }
            x += step
        }
        y += step
    }

    if (opaqueSamples == 0 || maxX < minX || maxY < minY) {
        return IconVisualMetrics(
            minX = 0,
            minY = 0,
            maxX = sizePx - 1,
            maxY = heightPx - 1,
            contentW = 0,
            contentH = 0,
            opaqueSamples = 0,
            overallOpaqueRatio = 0f,
            bboxFillRatio = 0f,
            solidBboxFillRatio = 0f,
            aspectRatio = 1f,
            cornersOpaque = false,
            hasThinOpaqueFrame = false,
            avgLuminance = 0.5,
            perimeterColor = null
        )
    }

    val contentW = (maxX - minX + 1).coerceAtLeast(1)
    val contentH = (maxY - minY + 1).coerceAtLeast(1)
    val maxDim = maxOf(contentW, contentH).coerceAtLeast(1)
    val aspectRatio = minOf(contentW, contentH).toFloat() / maxDim.toFloat()

    // Second fast pass inside the tight bounding box to measure visible fill, true solid opacity & perimeter uniformity
    val bboxStep = (maxDim / 36).coerceAtLeast(1)
    var bboxTotal = 0
    var bboxOpaque = 0
    var bboxSolidOpaque = 0
    val perimeterPixels = ArrayList<Int>(128)

    var by = minY
    while (by <= maxY) {
        var firstOpaqueInRow = -1
        var lastOpaqueInRow = -1
        var bx = minX
        while (bx <= maxX) {
            bboxTotal++
            val px = rawBitmap.getPixel(bx, by)
            val alpha = AndroidColor.alpha(px)
            if (alpha >= 40) {
                bboxOpaque++
                if (alpha >= 200) {
                    bboxSolidOpaque++
                }
                if (firstOpaqueInRow == -1) firstOpaqueInRow = px
                lastOpaqueInRow = px
            }
            bx += bboxStep
        }
        if (firstOpaqueInRow != -1 && AndroidColor.alpha(firstOpaqueInRow) >= 210) {
            perimeterPixels.add(firstOpaqueInRow)
        }
        if (lastOpaqueInRow != -1 && AndroidColor.alpha(lastOpaqueInRow) >= 210) {
            perimeterPixels.add(lastOpaqueInRow)
        }
        by += bboxStep
    }

    val perimeterColor = if (perimeterPixels.size >= 14) {
        var pR = 0L
        var pG = 0L
        var pB = 0L
        perimeterPixels.forEach { px ->
            pR += AndroidColor.red(px)
            pG += AndroidColor.green(px)
            pB += AndroidColor.blue(px)
        }
        val mR = (pR / perimeterPixels.size).toInt()
        val mG = (pG / perimeterPixels.size).toInt()
        val mB = (pB / perimeterPixels.size).toInt()
        var totalDev = 0L
        perimeterPixels.forEach { px ->
            totalDev += abs(AndroidColor.red(px) - mR) +
                abs(AndroidColor.green(px) - mG) +
                abs(AndroidColor.blue(px) - mB)
        }
        val avgDev = totalDev.toFloat() / (perimeterPixels.size * 3f)
        if (avgDev <= 26f) AndroidColor.rgb(mR, mG, mB) else null
    } else {
        null
    }

    val cornerInsetX = (contentW * 0.05f).roundToInt().coerceIn(1, (contentW / 4).coerceAtLeast(1))
    val cornerInsetY = (contentH * 0.05f).roundToInt().coerceIn(1, (contentH / 4).coerceAtLeast(1))
    val cLeft = (minX + cornerInsetX).coerceIn(0, sizePx - 1)
    val cRight = (maxX - cornerInsetX).coerceIn(0, sizePx - 1)
    val cTop = (minY + cornerInsetY).coerceIn(0, heightPx - 1)
    val cBottom = (maxY - cornerInsetY).coerceIn(0, heightPx - 1)
    val cornersOpaque =
        AndroidColor.alpha(rawBitmap.getPixel(cLeft, cTop)) >= 210 &&
            AndroidColor.alpha(rawBitmap.getPixel(cRight, cTop)) >= 210 &&
            AndroidColor.alpha(rawBitmap.getPixel(cLeft, cBottom)) >= 210 &&
            AndroidColor.alpha(rawBitmap.getPixel(cRight, cBottom)) >= 210

    val solidBboxFillRatio = bboxSolidOpaque.toFloat() / bboxTotal.coerceAtLeast(1)

    // Detect legacy framed icons (e.g. AOSP QuickContactBadge): solid 1-2px outer border around a translucent interior
    val hasThinOpaqueFrame = if (solidBboxFillRatio < 0.55f && contentW >= 24 && contentH >= 24) {
        val edgeStepX = (contentW / 16).coerceAtLeast(1)
        val edgeStepY = (contentH / 16).coerceAtLeast(1)
        var edgeTotal = 0
        var edgeSolid = 0
        var ex = minX
        while (ex <= maxX) {
            edgeTotal += 2
            if (AndroidColor.alpha(rawBitmap.getPixel(ex, minY)) >= 200) edgeSolid++
            if (AndroidColor.alpha(rawBitmap.getPixel(ex, maxY)) >= 200) edgeSolid++
            ex += edgeStepX
        }
        var ey = minY
        while (ey <= maxY) {
            edgeTotal += 2
            if (AndroidColor.alpha(rawBitmap.getPixel(minX, ey)) >= 200) edgeSolid++
            if (AndroidColor.alpha(rawBitmap.getPixel(maxX, ey)) >= 200) edgeSolid++
            ey += edgeStepY
        }
        edgeTotal > 0 && (edgeSolid.toFloat() / edgeTotal.toFloat()) >= 0.80f
    } else {
        false
    }

    val avgR = sumR / opaqueSamples
    val avgG = sumG / opaqueSamples
    val avgB = sumB / opaqueSamples
    val avgLum = (0.299 * avgR + 0.587 * avgG + 0.114 * avgB) / 255.0

    return IconVisualMetrics(
        minX = minX,
        minY = minY,
        maxX = maxX,
        maxY = maxY,
        contentW = contentW,
        contentH = contentH,
        opaqueSamples = opaqueSamples,
        overallOpaqueRatio = opaqueSamples.toFloat() / totalSamples.coerceAtLeast(1),
        bboxFillRatio = bboxOpaque.toFloat() / bboxTotal.coerceAtLeast(1),
        solidBboxFillRatio = solidBboxFillRatio,
        aspectRatio = aspectRatio,
        cornersOpaque = cornersOpaque,
        hasThinOpaqueFrame = hasThinOpaqueFrame,
        avgLuminance = avgLum,
        perimeterColor = perimeterColor
    )
}

private fun renderLegacyNormalizedOrReshaped(
    drawable: Drawable,
    sizePx: Int,
    iconShape: IconShapeOption,
    reshapeLegacy: Boolean,
    normalizeSize: Boolean
): Bitmap {
    val rawBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    try {
        val rawCanvas = Canvas(rawBitmap)
        val intrW = drawable.intrinsicWidth.takeIf { it > 0 } ?: sizePx
        val intrH = drawable.intrinsicHeight.takeIf { it > 0 } ?: sizePx
        val fitScale = minOf(sizePx.toFloat() / intrW.toFloat(), sizePx.toFloat() / intrH.toFloat())
        val drawW = (intrW * fitScale).roundToInt().coerceIn(1, sizePx)
        val drawH = (intrH * fitScale).roundToInt().coerceIn(1, sizePx)
        val left = (sizePx - drawW) / 2
        val top = (sizePx - drawH) / 2
        drawable.setBounds(left, top, left + drawW, top + drawH)
        drawable.draw(rawCanvas)

        val metrics = analyzeIconBitmap(rawBitmap)
        return renderNormalizedFromRawBitmap(
            rawBitmap = rawBitmap,
            metrics = metrics,
            sizePx = sizePx,
            iconShape = iconShape,
            reshapeLegacy = reshapeLegacy,
            normalizeSize = normalizeSize
        )
    } finally {
        rawBitmap.recycle()
    }
}

private fun renderNormalizedFromRawBitmap(
    rawBitmap: Bitmap,
    metrics: IconVisualMetrics,
    sizePx: Int,
    iconShape: IconShapeOption,
    reshapeLegacy: Boolean,
    normalizeSize: Boolean
): Bitmap {
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val outCanvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    if (metrics.opaqueSamples == 0 || metrics.contentW <= 0 || metrics.contentH <= 0) {
        if (reshapeLegacy) {
            val maskPath = createIconMaskPath(iconShape, sizePx.toFloat())
            val save = outCanvas.save()
            outCanvas.clipPath(maskPath)
            outCanvas.drawColor(0xFFF3F4F6.toInt())
            outCanvas.drawBitmap(rawBitmap, 0f, 0f, paint)
            outCanvas.restoreToCount(save)
        } else {
            outCanvas.drawBitmap(rawBitmap, 0f, 0f, paint)
        }
        return output
    }

    val srcRect = Rect(
        metrics.minX,
        metrics.minY,
        (metrics.maxX + 1).coerceAtMost(rawBitmap.width),
        (metrics.maxY + 1).coerceAtMost(rawBitmap.height)
    )

    if (reshapeLegacy) {
        val maskPath = createIconMaskPath(iconShape, sizePx.toFloat())
        val save = outCanvas.save()
        outCanvas.clipPath(maskPath)

        val isSquareFullBleed = metrics.aspectRatio >= 0.88f &&
            metrics.solidBboxFillRatio >= 0.88f &&
            metrics.cornersOpaque
        val isPreRoundedSolidBadge = metrics.aspectRatio >= 0.88f && (
            metrics.solidBboxFillRatio >= 0.78f ||
                (metrics.solidBboxFillRatio >= 0.70f && metrics.perimeterColor != null)
            )
        val isTranslucentFullCanvas = metrics.aspectRatio >= 0.88f &&
            metrics.bboxFillRatio >= 0.68f &&
            metrics.solidBboxFillRatio < 0.70f

        when {
            isSquareFullBleed -> {
                // True full-bleed square artwork (all 4 corners opaque): trim padding & clip into mask
                outCanvas.drawBitmap(rawBitmap, srcRect, Rect(0, 0, sizePx, sizePx), paint)
            }
            isPreRoundedSolidBadge -> {
                // Pre-rounded OEM squircle / rounded-square / uniform-rim circle:
                // seamlessly extend each corner's inner edge color outward before clipping to target mask
                val filled = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                try {
                    val fillCanvas = Canvas(filled)
                    fillCanvas.drawBitmap(rawBitmap, srcRect, Rect(0, 0, sizePx, sizePx), paint)
                    fillTransparentCornersFromInnerEdge(filled)
                    outCanvas.drawBitmap(filled, 0f, 0f, paint)
                } finally {
                    filled.recycle()
                }
            }
            isTranslucentFullCanvas -> {
                // Translucent / framed legacy shortcut (e.g. QuickContact avatar with semi-transparent tint & thin border):
                // composite cleanly over a contrasting adaptive plate and strip any thin outer square border frame
                val plateColor = if (metrics.avgLuminance < 0.56) 0xFFF5F7FB.toInt() else 0xFF1E293B.toInt()
                outCanvas.drawColor(plateColor)
                val effectiveSrc = if (metrics.hasThinOpaqueFrame) {
                    val trimX = (metrics.contentW * 0.035f).roundToInt().coerceIn(1, (metrics.contentW / 8).coerceAtLeast(1))
                    val trimY = (metrics.contentH * 0.035f).roundToInt().coerceIn(1, (metrics.contentH / 8).coerceAtLeast(1))
                    Rect(
                        (srcRect.left + trimX).coerceAtMost(srcRect.right - 1),
                        (srcRect.top + trimY).coerceAtMost(srcRect.bottom - 1),
                        (srcRect.right - trimX).coerceAtLeast(srcRect.left + 1),
                        (srcRect.bottom - trimY).coerceAtLeast(srcRect.top + 1)
                    )
                } else {
                    srcRect
                }
                outCanvas.drawBitmap(rawBitmap, effectiveSrc, Rect(0, 0, sizePx, sizePx), paint)
            }
            else -> {
                // Irregular / freeform silhouette: contrasting adaptive plate + visual-weight normalized glyph scale
                val plateColor = if (metrics.avgLuminance < 0.56) 0xFFF5F7FB.toInt() else 0xFF1E293B.toInt()
                outCanvas.drawColor(plateColor)
                val weightFraction = if (normalizeSize) {
                    (0.77f - 0.15f * metrics.bboxFillRatio.coerceIn(0.20f, 0.90f))
                } else {
                    0.68f
                }
                val targetBox = sizePx * weightFraction
                val scale = minOf(targetBox / metrics.contentW.toFloat(), targetBox / metrics.contentH.toFloat())
                val dstW = (metrics.contentW * scale).roundToInt().coerceAtLeast(1)
                val dstH = (metrics.contentH * scale).roundToInt().coerceAtLeast(1)
                val dstLeft = (sizePx - dstW) / 2
                val dstTop = (sizePx - dstH) / 2
                outCanvas.drawBitmap(rawBitmap, srcRect, Rect(dstLeft, dstTop, dstLeft + dstW, dstTop + dstH), paint)
            }
        }

        outCanvas.restoreToCount(save)
        return output
    }

    // Optical visual-size normalization without forcing a background plate (Launcher3-style area balancing)
    val shapeTargetArea = when (iconShape) {
        IconShapeOption.CIRCLE -> 0.785f
        IconShapeOption.TEARDROP -> 0.83f
        IconShapeOption.SQUIRCLE, IconShapeOption.ROUNDED_SQUARE, IconShapeOption.SYSTEM -> 0.86f
        IconShapeOption.SQUARE -> 0.94f
    }
    val maxDim = maxOf(metrics.contentW, metrics.contentH).coerceAtLeast(1).toFloat()
    val actualAreaRatio = (metrics.bboxFillRatio * (metrics.contentW.toFloat() * metrics.contentH.toFloat()) / (maxDim * maxDim))
        .coerceIn(0.28f, 1.0f)
    val opticalFraction = sqrt(shapeTargetArea / actualAreaRatio).coerceIn(0.84f, 0.98f)
    val targetBox = sizePx * opticalFraction
    val scale = minOf(targetBox / metrics.contentW.toFloat(), targetBox / metrics.contentH.toFloat())
    val dstW = (metrics.contentW * scale).roundToInt().coerceIn(1, sizePx)
    val dstH = (metrics.contentH * scale).roundToInt().coerceIn(1, sizePx)
    val dstLeft = (sizePx - dstW) / 2
    val dstTop = (sizePx - dstH) / 2
    outCanvas.drawBitmap(rawBitmap, srcRect, Rect(dstLeft, dstTop, dstLeft + dstW, dstTop + dstH), paint)
    return output
}

private fun fillTransparentCornersFromInnerEdge(bitmap: Bitmap) {
    val w = bitmap.width
    val h = bitmap.height
    if (w < 8 || h < 8) return
    val src = IntArray(w * h)
    bitmap.getPixels(src, 0, w, 0, 0, w, h)
    val dst = src.copyOf()
    val cx = (w - 1) * 0.5f
    val cy = (h - 1) * 0.5f
    val maxSteps = (minOf(w, h) * 0.34f).roundToInt().coerceAtLeast(4)

    for (y in 0 until h) {
        val rowOff = y * w
        for (x in 0 until w) {
            val px = src[rowOff + x]
            val a = (px ushr 24) and 0xFF
            if (a >= 248) continue
            val dx = cx - x
            val dy = cy - y
            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (dist < 0.001f) continue
            val ux = dx / dist
            val uy = dy / dist
            var found = 0
            for (step in 1..maxSteps) {
                val sx = (x + ux * step).roundToInt().coerceIn(0, w - 1)
                val sy = (y + uy * step).roundToInt().coerceIn(0, h - 1)
                val sp = src[sy * w + sx]
                if (((sp ushr 24) and 0xFF) >= 248) {
                    val ix = (x + ux * (step + 2)).roundToInt().coerceIn(0, w - 1)
                    val iy = (y + uy * (step + 2)).roundToInt().coerceIn(0, h - 1)
                    val ip = src[iy * w + ix]
                    found = if (((ip ushr 24) and 0xFF) >= 248) ip else sp
                    break
                }
            }
            if (found != 0) {
                dst[rowOff + x] = if (a < 180) {
                    (0xFF shl 24) or (found and 0x00FFFFFF)
                } else {
                    val fa = a / 255f
                    val ba = 1f - fa
                    val r = (((px ushr 16) and 0xFF) * fa + ((found ushr 16) and 0xFF) * ba).roundToInt().coerceIn(0, 255)
                    val g = (((px ushr 8) and 0xFF) * fa + ((found ushr 8) and 0xFF) * ba).roundToInt().coerceIn(0, 255)
                    val b = ((px and 0xFF) * fa + (found and 0xFF) * ba).roundToInt().coerceIn(0, 255)
                    (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
    }
    bitmap.setPixels(dst, 0, w, 0, 0, w, h)
}

internal fun Drawable.toImageBitmap(maxSizePx: Int): ImageBitmap {
    val rawWidth = intrinsicWidth.takeIf { it > 0 } ?: maxSizePx
    val rawHeight = intrinsicHeight.takeIf { it > 0 } ?: maxSizePx
    val scale = minOf(1f, maxSizePx.toFloat() / maxOf(rawWidth, rawHeight).toFloat())
    val width = (rawWidth * scale).toInt().coerceAtLeast(1)
    val height = (rawHeight * scale).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bitmap.asImageBitmap()
}
