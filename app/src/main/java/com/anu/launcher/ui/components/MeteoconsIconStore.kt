package com.anu.launcher.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.caverock.androidsvg.SVG
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

internal data class MeteoconsSlugPair(
    val primarySlug: String,
    val fallbackSlug: String
)

/**
 * On-demand loader & persistent disk/memory cache for Meteocons static SVGs
 * (https://cdn.meteocons.com/latest/svg-static/{style}/{slug}.svg) supporting all 4 styles:
 * `fill`, `flat`, `line`, and `monochrome`.
 */
internal object MeteoconsIconStore {

    private const val CDN_BASE_URL = "https://cdn.meteocons.com/latest/svg-static"
    private const val CACHE_DIR_NAME = "meteocons_svg_v1"
    private const val MAX_SVG_BYTES = 256 * 1024
    private val CURRENT_COLOR_REGEX = Regex("currentColor", RegexOption.IGNORE_CASE)

    private val bitmapCache = LruCache<String, ImageBitmap>(32)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightLock = Any()
    private val inFlightDownloads = HashMap<String, Deferred<String?>>()

    fun clearMemoryCache() {
        bitmapCache.evictAll()
    }

    fun getCachedBitmap(cdnStyle: String, slug: String, sizePx: Int): ImageBitmap? {
        return bitmapCache.get(bitmapCacheKey(cdnStyle, slug, sizePx))
    }

    suspend fun loadBitmap(
        context: Context,
        cdnStyle: String,
        slugs: MeteoconsSlugPair,
        sizePx: Int
    ): ImageBitmap? {
        val safePx = sizePx.coerceIn(48, 320)
        bitmapCache.get(bitmapCacheKey(cdnStyle, slugs.primarySlug, safePx))?.let { return it }
        if (slugs.fallbackSlug != slugs.primarySlug) {
            bitmapCache.get(bitmapCacheKey(cdnStyle, slugs.fallbackSlug, safePx))?.let { return it }
        }
        val appCtx = context.applicationContext
        return withContext(Dispatchers.IO) {
            val primarySvg = loadOrDownloadSvg(appCtx, cdnStyle, slugs.primarySlug)
            if (primarySvg != null) {
                val bmp = rasterizeSvg(primarySvg, cdnStyle, safePx)
                if (bmp != null) {
                    bitmapCache.put(bitmapCacheKey(cdnStyle, slugs.primarySlug, safePx), bmp)
                    return@withContext bmp
                }
            }
            if (slugs.fallbackSlug != slugs.primarySlug) {
                val fallbackSvg = loadOrDownloadSvg(appCtx, cdnStyle, slugs.fallbackSlug)
                if (fallbackSvg != null) {
                    val bmp = rasterizeSvg(fallbackSvg, cdnStyle, safePx)
                    if (bmp != null) {
                        bitmapCache.put(bitmapCacheKey(cdnStyle, slugs.fallbackSlug, safePx), bmp)
                        return@withContext bmp
                    }
                }
            }
            null
        }
    }

    fun resolveSlugs(
        conditionType: String?,
        conditionText: String,
        isNight: Boolean
    ): MeteoconsSlugPair {
        val type = conditionType?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val text = conditionText.trim().lowercase(Locale.ROOT)
        val combined = if (type.isNotEmpty()) "$type $text" else text
        val daySuffix = if (isNight) "night" else "day"

        return when {
            "THUNDER" in type || "thunder" in text || "lightning" in text ->
                if ("rain" in combined || "shower" in combined || "storm" in combined) {
                    MeteoconsSlugPair("thunderstorms-$daySuffix-rain", "thunderstorms-rain")
                } else {
                    MeteoconsSlugPair("thunderstorms-$daySuffix", "thunderstorms")
                }

            "HAIL" in type || "hail" in text ->
                MeteoconsSlugPair("hail", "sleet")

            "SLEET" in type || "ICE" in type || "FREEZING" in type ||
                "sleet" in text || "freezing" in text || "ice" in text ->
                MeteoconsSlugPair("sleet", "rain")

            "SNOW" in type || "snow" in text || "blizzard" in text || "flurr" in text ->
                if ("partly" in combined || "scattered" in combined || "light" in combined) {
                    MeteoconsSlugPair("partly-cloudy-$daySuffix-snow", "snow")
                } else {
                    MeteoconsSlugPair("snow", "snow")
                }

            "DRIZZLE" in type || "LIGHT_RAIN" in type || "drizzle" in text || "light rain" in text ->
                if ("partly" in combined || "scattered" in combined) {
                    MeteoconsSlugPair("partly-cloudy-$daySuffix-drizzle", "drizzle")
                } else {
                    MeteoconsSlugPair("drizzle", "drizzle")
                }

            "HEAVY_RAIN" in type || "DOWNPOUR" in type || "heavy rain" in text || "downpour" in text || "heavy shower" in text ->
                MeteoconsSlugPair("extreme-rain", "rain")

            "RAIN" in type || "SHOWER" in type || "rain" in text || "shower" in text ->
                if ("partly" in combined || "scattered" in combined || "shower" in combined) {
                    MeteoconsSlugPair("partly-cloudy-$daySuffix-rain", "rain")
                } else {
                    MeteoconsSlugPair("rain", "rain")
                }

            "SMOKE" in type || "smoke" in text ->
                MeteoconsSlugPair("smoke", "fog")

            "DUST" in type || "dust" in text || "sand" in text ->
                MeteoconsSlugPair("dust-$daySuffix", "dust")

            "HAZE" in type || "haze" in text ->
                MeteoconsSlugPair("haze-$daySuffix", "haze")

            "MIST" in type || "mist" in text ->
                MeteoconsSlugPair("mist", "fog")

            "FOG" in type || "fog" in text ->
                MeteoconsSlugPair("fog-$daySuffix", "fog")

            "WIND" in type || "wind" in text || "breez" in text || "gale" in text ->
                MeteoconsSlugPair("wind", "wind")

            type == "PARTLY_CLOUDY" || type == "MOSTLY_CLEAR" ||
                "partly" in text || "mostly clear" in text || "mostly sunny" in text ||
                "few cloud" in text || "scattered cloud" in text ->
                MeteoconsSlugPair("partly-cloudy-$daySuffix", "cloudy")

            type == "MOSTLY_CLOUDY" || "mostly cloudy" in text || "broken cloud" in text || "overcast" in text ->
                MeteoconsSlugPair("overcast-$daySuffix", "overcast")

            "CLOUD" in type || "cloud" in text ->
                MeteoconsSlugPair("cloudy", "cloudy")

            type == "CLEAR" || "clear" in text || "sunny" in text || "fair" in text ->
                MeteoconsSlugPair("clear-$daySuffix", "clear-$daySuffix")

            "storm" in combined ->
                MeteoconsSlugPair("thunderstorms-rain", "thunderstorms")

            else ->
                MeteoconsSlugPair("clear-$daySuffix", "clear-$daySuffix")
        }
    }

    private fun bitmapCacheKey(cdnStyle: String, slug: String, sizePx: Int): String =
        "$cdnStyle|$slug|$sizePx"

    private fun cacheFileFor(appCtx: Context, cdnStyle: String, slug: String): File {
        val dir = File(appCtx.cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${cdnStyle}_${slug}.svg")
    }

    private suspend fun loadOrDownloadSvg(
        appCtx: Context,
        cdnStyle: String,
        slug: String
    ): String? {
        val file = cacheFileFor(appCtx, cdnStyle, slug)
        if (file.isFile && file.length() in 32L..MAX_SVG_BYTES.toLong()) {
            val cached = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
            if (!cached.isNullOrBlank() && cached.contains("<svg")) {
                return cached
            }
        }

        val reqKey = "$cdnStyle/$slug"
        val deferred = synchronized(inFlightLock) {
            val existing = inFlightDownloads[reqKey]
            if (existing != null && existing.isActive) {
                existing
            } else {
                val created = ioScope.async {
                    downloadAndCacheSvg(appCtx, cdnStyle, slug)
                }
                inFlightDownloads[reqKey] = created
                created.invokeOnCompletion {
                    synchronized(inFlightLock) {
                        if (inFlightDownloads[reqKey] === created) {
                            inFlightDownloads.remove(reqKey)
                        }
                    }
                }
                created
            }
        }
        return deferred.await()
    }

    private fun downloadAndCacheSvg(
        appCtx: Context,
        cdnStyle: String,
        slug: String
    ): String? {
        val urlStr = "$CDN_BASE_URL/$cdnStyle/$slug.svg"
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("Accept", "image/svg+xml, text/plain, */*")
            }
            if (conn.responseCode in 200..299) {
                val bytes = conn.inputStream.use { readBounded(it, MAX_SVG_BYTES) } ?: return null
                val svgText = bytes.toString(Charsets.UTF_8)
                if (!svgText.contains("<svg")) return null
                writeAtomicSvg(cacheFileFor(appCtx, cdnStyle, slug), svgText)
                svgText
            } else {
                try {
                    conn.errorStream?.close()
                } catch (_: Throwable) {
                }
                null
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun writeAtomicSvg(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            tmp.writeText(content, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (_: Throwable) {
            try {
                tmp.delete()
            } catch (_: Throwable) {
            }
        }
    }

    private fun readBounded(stream: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun rasterizeSvg(
        rawSvg: String,
        cdnStyle: String,
        sizePx: Int
    ): ImageBitmap? {
        return try {
            // For monochrome SVGs using currentColor, normalize to white so Compose ColorFilter.tint
            // can recolor instantaneously on theme switches without re-rasterizing.
            val preparedSvg = if (cdnStyle == "monochrome") {
                CURRENT_COLOR_REGEX.replace(rawSvg, "#FFFFFF")
            } else {
                rawSvg
            }
            val svg = SVG.getFromString(preparedSvg) ?: return null
            if (svg.documentViewBox == null) {
                val docW = svg.documentWidth
                val docH = svg.documentHeight
                if (docW > 0f && docH > 0f) {
                    svg.setDocumentViewBox(0f, 0f, docW, docH)
                }
            }
            svg.setDocumentWidth(sizePx.toFloat())
            svg.setDocumentHeight(sizePx.toFloat())
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            svg.renderToCanvas(canvas)
            bmp.asImageBitmap()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            null
        }
    }
}
