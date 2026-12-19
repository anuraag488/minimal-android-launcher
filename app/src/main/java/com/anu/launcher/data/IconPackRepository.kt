package com.anu.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.DisplayMetrics
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.anu.launcher.model.IconShapeOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.time.LocalDate
import kotlin.math.roundToInt

@Immutable
data class InstalledIconPack(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?
)

internal class LoadedIconPack(
    val packageName: String,
    val stamp: Long,
    val resources: Resources,
    val componentToDrawable: Map<String, String>,
    val packageFallbackToDrawable: Map<String, String>,
    val calendarPrefixByComponent: Map<String, String>,
    val iconBacks: List<String>,
    val iconMask: String?,
    val iconUpon: String?,
    val scaleFactor: Float
) {
    val hasMaskingLayers: Boolean
        get() = iconBacks.isNotEmpty() || iconMask != null || iconUpon != null

    val hasCalendarMappings: Boolean
        get() = calendarPrefixByComponent.isNotEmpty()
}

object IconPackRepository {

    private const val TAG = "IconPackRepository"

    private val ICON_PACK_INTENT_ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "org.adw.launcher.icons.ACTION_PICK_ICON",
        "com.novalauncher.THEME",
        "com.gau.go.launcherex.theme",
        "com.anddoes.launcher.THEME",
        "com.teslacoilsw.launcher.THEME",
        "com.fede.launcher.THEME_ICONPACK",
        "com.dlto.atom.launcher.THEME"
    )

    private val cacheLock = Any()
    private var cachedPack: LoadedIconPack? = null
    private val maskLayerBitmapCache = LruCache<String, Bitmap>(16)

    fun invalidateCache(packageName: String? = null) {
        synchronized(cacheLock) {
            if (packageName.isNullOrBlank() || cachedPack?.packageName == packageName) {
                cachedPack = null
                maskLayerBitmapCache.evictAll()
            }
        }
    }

    fun clearMemoryCaches() {
        synchronized(cacheLock) {
            cachedPack = null
            maskLayerBitmapCache.evictAll()
        }
    }

    fun resolvePackLabel(context: Context, packageName: String): String? {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return null
        val pm = context.packageManager
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            pm.getApplicationLabel(info)?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: pkg
        }.getOrNull()
    }

    suspend fun loadInstalledIconPacks(
        context: Context,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM
    ): List<InstalledIconPack> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val discoveredPackages = LinkedHashSet<String>()

        ICON_PACK_INTENT_ACTIONS.forEach { action ->
            val intent = Intent(action)
            val matches = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, 0)
                }
            }.getOrDefault(emptyList())
            matches.forEach { info ->
                val pkg = info.activityInfo?.packageName
                if (!pkg.isNullOrBlank() && pkg != selfPkg) {
                    discoveredPackages.add(pkg)
                }
            }
        }

        val iconSizePx = (44 * context.resources.displayMetrics.density).toInt().coerceIn(64, 144)
        discoveredPackages.mapNotNull { pkg ->
            val appInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, 0)
                }
            }.getOrNull() ?: return@mapNotNull null

            val label = runCatching {
                pm.getApplicationLabel(appInfo)?.toString()?.trim().orEmpty()
            }.getOrDefault("").ifEmpty { pkg }
            val icon = runCatching {
                pm.getApplicationIcon(appInfo).toShapedIconBitmap(
                    sizePx = iconSizePx,
                    iconShape = iconShape,
                    reshapeLegacy = false,
                    normalizeSize = true
                )
            }.getOrNull()

            InstalledIconPack(
                packageName = pkg,
                label = label,
                icon = icon
            )
        }.sortedBy { it.label.lowercase() }
    }

    internal fun loadPackBlocking(context: Context, packageName: String): LoadedIconPack? {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return null
        val pm = context.packageManager
        val stamp = readPackageStamp(pm, pkg)
        if (stamp == 0L) {
            invalidateCache(pkg)
            return null
        }

        synchronized(cacheLock) {
            val existing = cachedPack
            if (existing != null && existing.packageName == pkg && existing.stamp == stamp) {
                return existing
            }
        }

        val packResources = runCatching { pm.getResourcesForApplication(pkg) }
            .onFailure { err -> LauncherLogger.w(TAG, "Unable to load resources for icon pack $pkg", err) }
            .getOrNull() ?: return null

        val componentToDrawable = HashMap<String, String>(512)
        val packageFallbackToDrawable = HashMap<String, String>(256)
        val calendarPrefixByComponent = HashMap<String, String>(8)
        val iconBacks = ArrayList<String>(4)
        var iconMask: String? = null
        var iconUpon: String? = null
        var scaleFactor = 1f

        fun parseAppFilter(parser: XmlPullParser) {
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    when (parser.name?.lowercase()) {
                        "item" -> {
                            val rawComp = parser.getAttributeValue(null, "component")
                            val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                            val normalized = normalizeComponentInfo(rawComp)
                            if (normalized != null && !drawable.isNullOrEmpty()) {
                                componentToDrawable[normalized.first] = drawable
                                if (normalized.second !in packageFallbackToDrawable) {
                                    packageFallbackToDrawable[normalized.second] = drawable
                                }
                            }
                        }
                        "calendar" -> {
                            val rawComp = parser.getAttributeValue(null, "component")
                            val prefix = parser.getAttributeValue(null, "prefix")?.trim()
                            val normalized = normalizeComponentInfo(rawComp)
                            if (normalized != null && !prefix.isNullOrEmpty()) {
                                calendarPrefixByComponent[normalized.first] = prefix
                            }
                        }
                        "iconback" -> {
                            for (i in 0 until parser.attributeCount) {
                                val v = parser.getAttributeValue(i)?.trim()
                                if (!v.isNullOrEmpty()) iconBacks.add(v)
                            }
                        }
                        "iconmask" -> {
                            for (i in 0 until parser.attributeCount) {
                                val v = parser.getAttributeValue(i)?.trim()
                                if (!v.isNullOrEmpty() && iconMask == null) {
                                    iconMask = v
                                }
                            }
                        }
                        "iconupon" -> {
                            for (i in 0 until parser.attributeCount) {
                                val v = parser.getAttributeValue(i)?.trim()
                                if (!v.isNullOrEmpty() && iconUpon == null) {
                                    iconUpon = v
                                }
                            }
                        }
                        "scale" -> {
                            val factorStr = parser.getAttributeValue(null, "factor")?.trim()
                            val parsed = factorStr?.toFloatOrNull()
                            if (parsed != null && parsed.isFinite()) {
                                scaleFactor = parsed.coerceIn(0.45f, 1.15f)
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        }

        var parsedOk = false
        val xmlResId = packResources.getIdentifier("appfilter", "xml", pkg)
        if (xmlResId != 0) {
            runCatching {
                packResources.getXml(xmlResId).use { parser ->
                    parseAppFilter(parser)
                    parsedOk = true
                }
            }.onFailure { err ->
                LauncherLogger.w(TAG, "Failed parsing res/xml/appfilter.xml for $pkg", err)
            }
        }
        if (!parsedOk) {
            runCatching {
                packResources.assets.open("appfilter.xml").use { input ->
                    val factory = XmlPullParserFactory.newInstance().apply {
                        isNamespaceAware = false
                    }
                    val parser = factory.newPullParser()
                    parser.setInput(input, "UTF-8")
                    parseAppFilter(parser)
                    parsedOk = true
                }
            }.onFailure { err ->
                LauncherLogger.w(TAG, "Failed parsing assets/appfilter.xml for $pkg", err)
            }
        }

        val loaded = LoadedIconPack(
            packageName = pkg,
            stamp = stamp,
            resources = packResources,
            componentToDrawable = componentToDrawable,
            packageFallbackToDrawable = packageFallbackToDrawable,
            calendarPrefixByComponent = calendarPrefixByComponent,
            iconBacks = iconBacks,
            iconMask = iconMask,
            iconUpon = iconUpon,
            scaleFactor = scaleFactor
        )
        synchronized(cacheLock) {
            cachedPack = loaded
            maskLayerBitmapCache.evictAll()
        }
        LauncherLogger.d(
            TAG,
            "Loaded icon pack $pkg: items=${componentToDrawable.size} cal=${calendarPrefixByComponent.size} backs=${iconBacks.size} mask=${iconMask != null} upon=${iconUpon != null} scale=$scaleFactor"
        )
        return loaded
    }

    internal fun renderAppIconWithPack(
        pack: LoadedIconPack,
        packageName: String,
        activityName: String,
        fallbackDrawable: Drawable,
        sizePx: Int,
        iconShape: IconShapeOption,
        reshapeLegacy: Boolean,
        normalizeSize: Boolean
    ): ImageBitmap? {
        val safeSize = sizePx.coerceAtLeast(32)
        val fullAct = if (activityName.startsWith(".")) "$packageName$activityName" else activityName
        val compKey = "$packageName/$fullAct".lowercase()
        val pkgKey = packageName.lowercase()

        // 1. Dynamic calendar icon (prefix + day of month 1..31)
        val calPrefix = pack.calendarPrefixByComponent[compKey]
        if (!calPrefix.isNullOrEmpty()) {
            val day = LocalDate.now().dayOfMonth
            val calDrawable = loadPackDrawable(pack, "$calPrefix$day")
            if (calDrawable != null) {
                return calDrawable.toShapedIconBitmap(
                    sizePx = safeSize,
                    iconShape = iconShape,
                    reshapeLegacy = false,
                    normalizeSize = normalizeSize
                )
            }
        }

        // 2. Direct component match or package fallback in appfilter.xml
        val mappedName = pack.componentToDrawable[compKey]
            ?: pack.packageFallbackToDrawable[pkgKey]
        if (!mappedName.isNullOrEmpty()) {
            val themedDrawable = loadPackDrawable(pack, mappedName)
            if (themedDrawable != null) {
                return themedDrawable.toShapedIconBitmap(
                    sizePx = safeSize,
                    iconShape = iconShape,
                    reshapeLegacy = false,
                    normalizeSize = normalizeSize
                )
            }
        }

        // 3. Unthemed app fallback: apply iconback / iconmask / iconupon / scale if provided by pack
        if (pack.hasMaskingLayers) {
            val composited = runCatching {
                compositeUnthemedIcon(
                    pack = pack,
                    appKey = compKey,
                    fallbackDrawable = fallbackDrawable,
                    sizePx = safeSize
                )
            }.getOrNull()
            if (composited != null) {
                return composited.asImageBitmap()
            }
        }

        // 4. Standard launcher shaping fallback
        return fallbackDrawable.toShapedIconBitmap(
            sizePx = safeSize,
            iconShape = iconShape,
            reshapeLegacy = reshapeLegacy,
            normalizeSize = normalizeSize
        )
    }

    private fun loadPackDrawable(pack: LoadedIconPack, drawableName: String): Drawable? {
        val cleanName = drawableName.trim()
        if (cleanName.isEmpty()) return null
        val resId = pack.resources.getIdentifier(cleanName, "drawable", pack.packageName)
            .takeIf { it != 0 }
            ?: pack.resources.getIdentifier(cleanName, "mipmap", pack.packageName)
        if (resId == 0) return null
        return runCatching {
            pack.resources.getDrawableForDensity(resId, DisplayMetrics.DENSITY_XXXHIGH, null)
                ?: pack.resources.getDrawable(resId, null)
        }.getOrNull()
    }

    private fun loadCachedLayerBitmap(pack: LoadedIconPack, drawableName: String, sizePx: Int): Bitmap? {
        val key = "${pack.packageName}|${pack.stamp}|$drawableName|$sizePx"
        synchronized(cacheLock) {
            maskLayerBitmapCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        }
        val drawable = loadPackDrawable(pack, drawableName) ?: return null
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val prevBounds = Rect(drawable.bounds)
        try {
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
        } finally {
            drawable.bounds = prevBounds
        }
        synchronized(cacheLock) {
            maskLayerBitmapCache.put(key, bmp)
        }
        return bmp
    }

    private fun compositeUnthemedIcon(
        pack: LoadedIconPack,
        appKey: String,
        fallbackDrawable: Drawable,
        sizePx: Int
    ): Bitmap {
        val iconLayer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        try {
            val iconCanvas = Canvas(iconLayer)
            val scaledDim = (sizePx * pack.scaleFactor).roundToInt().coerceIn(1, sizePx)
            val offset = (sizePx - scaledDim) / 2
            val prevBounds = Rect(fallbackDrawable.bounds)
            try {
                fallbackDrawable.setBounds(offset, offset, offset + scaledDim, offset + scaledDim)
                fallbackDrawable.draw(iconCanvas)
            } finally {
                fallbackDrawable.bounds = prevBounds
            }

            pack.iconMask?.let { maskName ->
                val maskBmp = loadCachedLayerBitmap(pack, maskName, sizePx)
                if (maskBmp != null && !maskBmp.isRecycled) {
                    val centerAlpha = (maskBmp.getPixel(sizePx / 2, sizePx / 2) ushr 24) and 0xFF
                    val cornerAlpha = (maskBmp.getPixel(0, 0) ushr 24) and 0xFF
                    val mode = if (centerAlpha >= 128 && cornerAlpha < 128) {
                        PorterDuff.Mode.DST_IN
                    } else {
                        PorterDuff.Mode.DST_OUT
                    }
                    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        xfermode = PorterDuffXfermode(mode)
                    }
                    iconCanvas.drawBitmap(maskBmp, 0f, 0f, maskPaint)
                }
            }

            val outCanvas = Canvas(output)
            if (pack.iconBacks.isNotEmpty()) {
                val backIdx = Math.floorMod(appKey.hashCode(), pack.iconBacks.size)
                val backBmp = loadCachedLayerBitmap(pack, pack.iconBacks[backIdx], sizePx)
                if (backBmp != null && !backBmp.isRecycled) {
                    outCanvas.drawBitmap(backBmp, 0f, 0f, paint)
                }
            }
            outCanvas.drawBitmap(iconLayer, 0f, 0f, paint)
            pack.iconUpon?.let { uponName ->
                val uponBmp = loadCachedLayerBitmap(pack, uponName, sizePx)
                if (uponBmp != null && !uponBmp.isRecycled) {
                    outCanvas.drawBitmap(uponBmp, 0f, 0f, paint)
                }
            }
        } finally {
            iconLayer.recycle()
        }
        return output
    }

    private fun normalizeComponentInfo(raw: String?): Pair<String, String>? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        val inner = if (trimmed.startsWith("ComponentInfo{") && trimmed.endsWith("}")) {
            trimmed.substring("ComponentInfo{".length, trimmed.length - 1).trim()
        } else {
            trimmed
        }
        val slash = inner.indexOf('/')
        if (slash <= 0 || slash >= inner.length - 1) return null
        val pkg = inner.substring(0, slash).trim()
        val rawAct = inner.substring(slash + 1).trim()
        if (pkg.isEmpty() || rawAct.isEmpty()) return null
        val fullAct = if (rawAct.startsWith(".")) "$pkg$rawAct" else rawAct
        return "$pkg/$fullAct".lowercase() to pkg.lowercase()
    }

    private fun readPackageStamp(pm: PackageManager, packageName: String): Long {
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
            val combined = pi.lastUpdateTime xor (version * 31L)
            if (combined != 0L) combined else 1L
        }.getOrDefault(0L)
    }
}
