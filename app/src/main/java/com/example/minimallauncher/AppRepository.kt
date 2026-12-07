package com.example.minimallauncher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
            .distinctBy { "${it.packageName}/${it.activityName}" }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    private fun Drawable.toImageBitmap(sizePx: Int): ImageBitmap {
        val width = intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(sizePx * 2) ?: sizePx
        val height = intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(sizePx * 2) ?: sizePx
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        return bitmap.asImageBitmap()
    }
}
