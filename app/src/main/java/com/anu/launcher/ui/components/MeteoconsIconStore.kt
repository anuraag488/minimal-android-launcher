package com.anu.launcher.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.anu.launcher.data.LauncherLogger
import com.caverock.androidsvg.RenderOptions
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
 * supporting all 4 styles (`fill`, `flat`, `line`, `monochrome`), with multi-CDN fallback,
 * explicit HTTP redirect handling, and SVG 1.1 normalization for AndroidSVG 1.4.
 */
internal object MeteoconsIconStore {

    private const val TAG = "MeteoconsStore"
    private const val USER_AGENT = "MinimalLauncher/3.0 (Android; https://github.com/anuraag488/minimal-android-launcher)"
    private const val CACHE_DIR_NAME = "meteocons_svg_v2"
    private const val MAX_SVG_BYTES = 256 * 1024
    private const val MAX_REDIRECTS = 4

    private val CDN_BASE_URLS = listOf(
        "https://cdn.jsdelivr.net/npm/@meteocons/svg-static",
        "https://cdn.meteocons.com/latest/svg-static",
        "https://unpkg.com/@meteocons/svg-static"
    )

    private val CURRENT_COLOR_REGEX = Regex("currentColor", RegexOption.IGNORE_CASE)
    private val SVG_OPEN_TAG_REGEX = Regex("<svg\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val BARE_HREF_DQ_REGEX = Regex("(?<=\\s)href\\s*=\\s*\"#")
    private val BARE_HREF_SQ_REGEX = Regex("(?<=\\s)href\\s*=\\s*'#")
    private val ALPHA_MASK_REGEX = Regex("<mask\\b[^>]*mask-type\\s*:\\s*alpha[^>]*>.*?</mask>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val BLACK_FILL_REGEX = Regex("fill\\s*=\\s*\"(?:black|#000|#000000)\"", RegexOption.IGNORE_CASE)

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
                val bmp = rasterizeSvg(primarySvg, cdnStyle, slugs.primarySlug, safePx)
                if (bmp != null) {
                    bitmapCache.put(bitmapCacheKey(cdnStyle, slugs.primarySlug, safePx), bmp)
                    return@withContext bmp
                }
            }
            if (slugs.fallbackSlug != slugs.primarySlug) {
                val fallbackSvg = loadOrDownloadSvg(appCtx, cdnStyle, slugs.fallbackSlug)
                if (fallbackSvg != null) {
                    val bmp = rasterizeSvg(fallbackSvg, cdnStyle, slugs.fallbackSlug, safePx)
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
            if (!cached.isNullOrBlank() && cached.contains("<svg", ignoreCase = true)) {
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
        for (baseUrl in CDN_BASE_URLS) {
            val urlStr = "$baseUrl/$cdnStyle/$slug.svg"
            val svgText = fetchSvgFollowingRedirects(urlStr)
            if (svgText != null) {
                writeAtomicSvg(cacheFileFor(appCtx, cdnStyle, slug), svgText)
                return svgText
            }
        }
        // Fallback to Meteocons v2.0.0 production static SVGs for fill/line if v3 CDNs fail
        if (cdnStyle == "fill" || cdnStyle == "line") {
            val v2Url = "https://cdn.jsdelivr.net/gh/basmilius/weather-icons@2.0.0/production/$cdnStyle/all/$slug.svg"
            val v2Svg = fetchSvgFollowingRedirects(v2Url)
            if (v2Svg != null) {
                writeAtomicSvg(cacheFileFor(appCtx, cdnStyle, slug), v2Svg)
                return v2Svg
            }
        }
        LauncherLogger.w(TAG, "Failed to download Meteocons SVG for $cdnStyle/$slug from all CDNs")
        return null
    }

    private fun fetchSvgFollowingRedirects(initialUrl: String): String? {
        var currentUrl = initialUrl
        for (hop in 0..MAX_REDIRECTS) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 6_000
                    readTimeout = 6_000
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "image/svg+xml, text/plain, */*")
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val bytes = conn.inputStream.use { readBounded(it, MAX_SVG_BYTES) } ?: return null
                    val text = bytes.toString(Charsets.UTF_8)
                    return if (text.contains("<svg", ignoreCase = true)) text else null
                }
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    val location = conn.getHeaderField("Location")?.trim().orEmpty()
                    try {
                        conn.errorStream?.close()
                    } catch (_: Throwable) {
                    }
                    if (location.isEmpty()) return null
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                try {
                    conn.errorStream?.close()
                } catch (_: Throwable) {
                }
                LauncherLogger.d(TAG, "HTTP $code fetching $currentUrl")
                return null
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                LauncherLogger.d(TAG, "Network error fetching $currentUrl: ${t.message}")
                return null
            } finally {
                conn?.disconnect()
            }
        }
        return null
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

    private fun normalizeSvgForAndroidSvg(rawSvg: String, cdnStyle: String): String {
        var svg = rawSvg
        // 1. Ensure xmlns & xmlns:xlink exist on root <svg> element for SVG 1.1 parser
        svg = SVG_OPEN_TAG_REGEX.replace(svg) { match ->
            var tag = match.value
            if (!tag.contains("xmlns=", ignoreCase = true)) {
                tag = tag.replaceFirst("<svg", "<svg xmlns=\"http://www.w3.org/2000/svg\"", ignoreCase = true)
            }
            if (!tag.contains("xmlns:xlink=", ignoreCase = true)) {
                tag = tag.replaceFirst("<svg", "<svg xmlns:xlink=\"http://www.w3.org/1999/xlink\"", ignoreCase = true)
            }
            tag
        }
        // 2. Convert SVG 2 bare href="#id" references to SVG 1.1 xlink:href="#id"
        svg = BARE_HREF_DQ_REGEX.replace(svg, "xlink:href=\"#")
        svg = BARE_HREF_SQ_REGEX.replace(svg, "xlink:href='#")

        // 3. Fix Figma alpha-masks using dark fills that vanish under SVG 1.1 luminance masking
        if (svg.contains("mask-type", ignoreCase = true)) {
            svg = ALPHA_MASK_REGEX.replace(svg) { match ->
                val block = match.value
                if (!block.contains("#fff", ignoreCase = true) && !block.contains("white", ignoreCase = true)) {
                    BLACK_FILL_REGEX.replace(block, "fill=\"#FFFFFF\"")
                } else {
                    block
                }
            }
        }

        // 4. Normalize monochrome currentColor to white so Compose ColorFilter.tint recolors live
        if (cdnStyle == "monochrome") {
            svg = CURRENT_COLOR_REGEX.replace(svg, "#FFFFFF")
        }
        return svg
    }

    private fun rasterizeSvg(
        rawSvg: String,
        cdnStyle: String,
        slug: String,
        sizePx: Int
    ): ImageBitmap? {
        return try {
            val preparedSvg = normalizeSvgForAndroidSvg(rawSvg, cdnStyle)
            val svg = SVG.getFromString(preparedSvg) ?: return null
            if (svg.documentViewBox == null) {
                val docW = svg.documentWidth
                val docH = svg.documentHeight
                if (docW > 0f && docH > 0f) {
                    svg.setDocumentViewBox(0f, 0f, docW, docH)
                } else {
                    svg.setDocumentViewBox(0f, 0f, 512f, 512f)
                }
            }
            svg.setDocumentWidth("100%")
            svg.setDocumentHeight("100%")
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val options = RenderOptions.create()
                .viewPort(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
            svg.renderToCanvas(canvas, options)
            if (!hasVisiblePixels(bmp)) {
                bmp.recycle()
                LauncherLogger.w(TAG, "Rasterized Meteocons SVG was blank for $cdnStyle/$slug")
                return null
            }
            bmp.asImageBitmap()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            LauncherLogger.w(TAG, "Failed to rasterize Meteocons SVG for $cdnStyle/$slug", t)
            null
        }
    }

    private fun hasVisiblePixels(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return false
        val stepX = (w / 16).coerceAtLeast(1)
        val stepY = (h / 16).coerceAtLeast(1)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                if (AndroidColor.alpha(bmp.getPixel(x, y)) >= 16) return true
                x += stepX
            }
            y += stepY
        }
        return false
    }
}
