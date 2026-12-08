package com.example.minimallauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.AppShortcutItem
import com.example.minimallauncher.model.IconShapeOption
import com.example.minimallauncher.ui.components.createIconMaskPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

object AppRepository {

    suspend fun loadLaunchableApps(
        context: Context,
        iconShape: IconShapeOption = IconShapeOption.SYSTEM,
        reshapeLegacyIcons: Boolean = false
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
        // Render at crisp 72dp so scaling icons up to 135% stays sharp
        val iconSizePx = (72 * context.resources.displayMetrics.density).toInt().coerceIn(72, 256)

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
                        reshapeLegacy = reshapeLegacyIcons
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
        app: AppInfo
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
                        ?.toImageBitmap(iconSizePx)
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

    fun launchShortcut(context: Context, shortcut: AppShortcutItem): Boolean {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return false
        return runCatching {
            launcherApps.startShortcut(shortcut.shortcutInfo, null, null)
            true
        }.getOrDefault(false)
    }
}

internal fun Drawable.toShapedIconBitmap(
    sizePx: Int,
    iconShape: IconShapeOption,
    reshapeLegacy: Boolean
): ImageBitmap {
    val safeSize = sizePx.coerceAtLeast(32)

    if (this is AdaptiveIconDrawable) {
        if (iconShape == IconShapeOption.SYSTEM) {
            return renderSquareDrawable(this, safeSize).asImageBitmap()
        }
        return renderAdaptiveWithShape(this, safeSize, iconShape).asImageBitmap()
    }

    // Legacy (non-adaptive) drawable
    if (!reshapeLegacy) {
        return toImageBitmap(safeSize)
    }
    return renderLegacyReshaped(this, safeSize, iconShape).asImageBitmap()
}

private fun renderSquareDrawable(drawable: Drawable, sizePx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
    return bitmap
}

private fun renderAdaptiveWithShape(
    adaptive: AdaptiveIconDrawable,
    sizePx: Int,
    iconShape: IconShapeOption
): Bitmap {
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val maskPath = createIconMaskPath(iconShape, sizePx.toFloat())

    val save = canvas.save()
    canvas.clipPath(maskPath)

    // Adaptive layers are 108dp for a 72dp viewport -> 0.25x extra bleed on every side
    val inset = (sizePx * AdaptiveIconDrawable.getExtraInsetFraction()).roundToInt()
    val layerBounds = Rect(-inset, -inset, sizePx + inset, sizePx + inset)

    val bg = adaptive.background
    if (bg != null) {
        bg.bounds = layerBounds
        bg.draw(canvas)
    } else {
        canvas.drawColor(AndroidColor.WHITE)
    }

    val fg = adaptive.foreground
    if (fg != null) {
        fg.bounds = layerBounds
        fg.draw(canvas)
    }

    canvas.restoreToCount(save)
    return output
}

private fun renderLegacyReshaped(
    drawable: Drawable,
    sizePx: Int,
    iconShape: IconShapeOption
): Bitmap {
    // Render legacy drawable to a square working bitmap first
    val rawBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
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

    // Sample opaque pixels to detect full-bleed icons vs irregular silhouettes & pick a contrasting plate
    var minX = sizePx
    var minY = sizePx
    var maxX = -1
    var maxY = -1
    var opaqueSamples = 0
    var totalSamples = 0
    var sumR = 0L
    var sumG = 0L
    var sumB = 0L

    val step = (sizePx / 48).coerceAtLeast(1)
    var y = 0
    while (y < sizePx) {
        var x = 0
        while (x < sizePx) {
            totalSamples++
            val pixel = rawBitmap.getPixel(x, y)
            val alpha = AndroidColor.alpha(pixel)
            if (alpha >= 48) {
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

    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val outCanvas = Canvas(output)
    val maskPath = createIconMaskPath(iconShape, sizePx.toFloat())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    val save = outCanvas.save()
    outCanvas.clipPath(maskPath)

    if (opaqueSamples == 0 || maxX < minX || maxY < minY) {
        outCanvas.drawColor(0xFFF3F4F6.toInt())
        outCanvas.drawBitmap(rawBitmap, 0f, 0f, paint)
        outCanvas.restoreToCount(save)
        return output
    }

    val opaqueRatio = opaqueSamples.toFloat() / totalSamples.coerceAtLeast(1)
    val contentW = (maxX - minX + 1).coerceAtLeast(1)
    val contentH = (maxY - minY + 1).coerceAtLeast(1)

    if (opaqueRatio >= 0.84f && contentW >= sizePx * 0.86f && contentH >= sizePx * 0.86f) {
        // Already full-bleed square icon: clip directly into the chosen shape
        val srcRect = Rect(minX, minY, (maxX + 1).coerceAtMost(sizePx), (maxY + 1).coerceAtMost(sizePx))
        val dstRect = Rect(0, 0, sizePx, sizePx)
        outCanvas.drawBitmap(rawBitmap, srcRect, dstRect, paint)
    } else {
        // Irregular/transparent legacy icon: place cleanly centered onto a contrasting adaptive plate
        val avgR = sumR / opaqueSamples
        val avgG = sumG / opaqueSamples
        val avgB = sumB / opaqueSamples
        val luminance = (0.299 * avgR + 0.587 * avgG + 0.114 * avgB) / 255.0
        val plateColor = if (luminance < 0.56) 0xFFF4F6FA.toInt() else 0xFF1E293B.toInt()
        outCanvas.drawColor(plateColor)

        val targetBox = (sizePx * 0.68f)
        val scale = minOf(targetBox / contentW.toFloat(), targetBox / contentH.toFloat())
        val dstW = (contentW * scale).roundToInt().coerceAtLeast(1)
        val dstH = (contentH * scale).roundToInt().coerceAtLeast(1)
        val dstLeft = (sizePx - dstW) / 2
        val dstTop = (sizePx - dstH) / 2

        val srcRect = Rect(minX, minY, (maxX + 1).coerceAtMost(sizePx), (maxY + 1).coerceAtMost(sizePx))
        val dstRect = Rect(dstLeft, dstTop, dstLeft + dstW, dstTop + dstH)
        outCanvas.drawBitmap(rawBitmap, srcRect, dstRect, paint)
    }

    outCanvas.restoreToCount(save)
    return output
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
