package com.example.minimallauncher.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.widget.TextView
import com.example.minimallauncher.data.toImageBitmap
import com.example.minimallauncher.model.WidgetProviderItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LauncherAppWidgetHost(
    context: Context,
    hostId: Int
) : AppWidgetHost(context, hostId) {

    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?
    ): AppWidgetHostView {
        return LauncherAppWidgetHostView(context)
    }

    companion object {
        const val HOST_ID = 1024
    }
}

class LauncherAppWidgetHostView(context: Context) : AppWidgetHostView(context) {

    override fun getErrorView(): View {
        return TextView(context).apply {
            text = "Widget failed to load"
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
        }
    }
}

object WidgetRepository {

    suspend fun loadAvailableWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager
    ): List<WidgetProviderItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val density = context.resources.displayMetrics.density
        val previewMaxPx = (112 * density).toInt().coerceAtLeast(96)

        appWidgetManager.installedProviders
            .asSequence()
            .mapNotNull { info ->
                runCatching {
                    val label = info.loadLabel(pm).trim()
                        .ifEmpty { info.provider.shortClassName.substringAfterLast('.') }
                    val appName = runCatching {
                        val appInfo = pm.getApplicationInfo(info.provider.packageName, 0)
                        pm.getApplicationLabel(appInfo).toString()
                    }.getOrDefault(info.provider.packageName)

                    val drawable = runCatching {
                        info.loadPreviewImage(context, DisplayMetrics.DENSITY_MEDIUM)
                            ?: info.loadIcon(context, DisplayMetrics.DENSITY_MEDIUM)
                    }.getOrNull()

                    val defaultHeightDp = ((info.minHeight / density).toInt() + 24)
                        .coerceIn(110, 320)

                    WidgetProviderItem(
                        providerInfo = info,
                        label = label,
                        appName = appName,
                        defaultHeightDp = defaultHeightDp,
                        preview = drawable?.toImageBitmap(previewMaxPx)
                    )
                }.getOrNull()
            }
            .sortedWith(compareBy<WidgetProviderItem> { it.appName.lowercase() }.thenBy { it.label.lowercase() })
            .toList()
    }
}
