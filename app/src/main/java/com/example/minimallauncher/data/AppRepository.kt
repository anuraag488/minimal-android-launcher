package com.example.minimallauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.AppShortcutItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppRepository {

    suspend fun loadLaunchableApps(context: Context): List<AppInfo> = withContext(Dispatchers.IO) {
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
        val iconSizePx = (48 * context.resources.displayMetrics.density).toInt().coerceAtLeast(48)

        resolveInfos
            .asSequence()
            .filter { it.activityInfo.packageName != selfPackage }
            .map { info ->
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                    .ifEmpty { info.activityInfo.packageName }
                val iconBitmap = runCatching {
                    info.loadIcon(pm).toImageBitmap(iconSizePx)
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
