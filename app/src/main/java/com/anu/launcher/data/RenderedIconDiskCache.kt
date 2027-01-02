package com.anu.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.anu.launcher.core.runQuietly
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Lightweight disk cache for shaped/normalized launcher app icons in [Context.getCacheDir].
 * Survives process kills, reboots, and OS memory trims while automatically invalidating
 * whenever icon style, app versionCode, or APK lastUpdateTime changes.
 */
internal object RenderedIconDiskCache {

    private const val DIR_NAME = "rendered_app_icons_v1"
    private const val STYLE_FILE = "style.sig"

    private val lock = Any()

    @Volatile
    private var activeCacheDir: File? = null

    @Volatile
    private var activeStyleSig: String? = null

    private fun safePackagePrefix(packageName: String): String =
        packageName.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun shortHash(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        val chars = CharArray(16)
        val hex = "0123456789abcdef"
        for (i in 0 until 8) {
            val b = bytes[i].toInt() and 0xFF
            chars[i * 2] = hex[b ushr 4]
            chars[i * 2 + 1] = hex[b and 0x0F]
        }
        return String(chars)
    }

    private fun extension(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "webp" else "png"

    private fun keyPrefix(packageName: String, appKey: String): String =
        "${safePackagePrefix(packageName)}__${shortHash(appKey)}__"

    fun fileNameFor(
        packageName: String,
        appKey: String,
        lastUpdateTime: Long,
        versionCode: Long
    ): String = "${keyPrefix(packageName, appKey)}${lastUpdateTime}_${versionCode}.${extension()}"

    fun ensureStyle(context: Context, styleSig: String): File? {
        val dir = File(context.applicationContext.cacheDir, DIR_NAME)
        if (activeStyleSig == styleSig && activeCacheDir == dir && dir.isDirectory) {
            return dir
        }
        return synchronized(lock) {
            runCatching {
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                val sigFile = File(dir, STYLE_FILE)
                val existingSig = if (sigFile.isFile) runCatching { sigFile.readText(Charsets.UTF_8) }.getOrNull() else null
                if (existingSig != styleSig) {
                    dir.listFiles()?.forEach { child ->
                        if (child.name != STYLE_FILE) {
                            runQuietly { child.delete() }
                        }
                    }
                    sigFile.writeText(styleSig, Charsets.UTF_8)
                }
                activeCacheDir = dir
                activeStyleSig = styleSig
                dir
            }.getOrNull()
        }
    }

    fun read(
        dir: File?,
        packageName: String,
        appKey: String,
        lastUpdateTime: Long,
        versionCode: Long
    ): ImageBitmap? {
        if (dir == null || lastUpdateTime <= 0L) return null
        val file = File(dir, fileNameFor(packageName, appKey, lastUpdateTime, versionCode))
        if (!file.isFile || file.length() <= 0L || file.length() > 512L * 1024L) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@runCatching null
            bmp.asImageBitmap()
        }.getOrNull()
    }

    fun write(
        dir: File?,
        packageName: String,
        appKey: String,
        lastUpdateTime: Long,
        versionCode: Long,
        imageBitmap: ImageBitmap
    ) {
        if (dir == null || lastUpdateTime <= 0L) return
        val targetName = fileNameFor(packageName, appKey, lastUpdateTime, versionCode)
        val prefix = keyPrefix(packageName, appKey)
        val target = File(dir, targetName)
        val temp = File(dir, "$targetName.tmp")
        runQuietly {
            val androidBmp = imageBitmap.asAndroidBitmap()
            if (androidBmp.isRecycled) return@runQuietly
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSLESS
            } else {
                Bitmap.CompressFormat.PNG
            }
            FileOutputStream(temp).use { fos ->
                if (!androidBmp.compress(format, 100, fos)) {
                    temp.delete()
                    return@runQuietly
                }
                fos.flush()
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            dir.listFiles()?.forEach { child ->
                val name = child.name
                if (name != targetName && name.startsWith(prefix)) {
                    runQuietly { child.delete() }
                }
            }
        }
    }

    fun evictPackage(packageName: String) {
        val dir = activeCacheDir ?: return
        if (packageName.isBlank() || !dir.isDirectory) return
        val prefix = "${safePackagePrefix(packageName)}__"
        synchronized(lock) {
            dir.listFiles()?.forEach { child ->
                if (child.name.startsWith(prefix)) {
                    runQuietly { child.delete() }
                }
            }
        }
    }

    fun pruneToFiles(dir: File?, validFileNames: Set<String>) {
        if (dir == null || !dir.isDirectory) return
        synchronized(lock) {
            dir.listFiles()?.forEach { child ->
                val name = child.name
                if (name != STYLE_FILE && name !in validFileNames) {
                    runQuietly { child.delete() }
                }
            }
        }
    }
}
