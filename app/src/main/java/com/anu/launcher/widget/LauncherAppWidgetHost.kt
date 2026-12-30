package com.anu.launcher.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.TextView
import com.anu.launcher.data.toImageBitmap
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.WidgetProviderItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot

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

    fun clearCachedViews() {
        clearViews()
    }

    companion object {
        const val HOST_ID = 1024
    }
}

/**
 * Custom AppWidgetHostView that detects long-press gestures cleanly without breaking
 * normal widget clicks, internal widget scrolling, or parent Home page scrolling.
 */
class LauncherAppWidgetHostView(context: Context) : AppWidgetHostView(context) {

    init {
        isFocusable = false
        isFocusableInTouchMode = false
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
    }

    var onWidgetLongPress: (() -> Unit)? = null
    var shouldSuppressLongPress: (() -> Boolean)? = null
    var onWidgetVerticalScroll: (() -> Unit)? = null
    var errorBgArgb: Int? = null
    var errorTextArgb: Int? = null
    var errorBorderArgb: Int? = null
    var errorCornerRadiusDp: Float = 12f

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val longPressTimeoutMs = ViewConfiguration.getLongPressTimeout().toLong()
    private var downX = 0f
    private var downY = 0f
    private var hasPerformedLongPress = false
    private var canScrollBackwardOnDown = false
    private var canScrollForwardOnDown = false
    private var canScrollLeftOnDown = false
    private var canScrollRightOnDown = false
    private var canScrollAnyAxisOnDown = false
    private var lockedVerticalScrollForGesture = false
    private var lockedHorizontalScrollForGesture = false
    private var handedOffToParentForGesture = false

    private val longPressRunnable = Runnable {
        if (shouldSuppressLongPress?.invoke() == true) {
            hasPerformedLongPress = false
            return@Runnable
        }
        hasPerformedLongPress = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onWidgetLongPress?.invoke()
    }

    /**
     * Checks whether any visible child view inside this AppWidget can currently scroll vertically
     * in [direction] (-1 = toward top / finger drags down, +1 = toward bottom / finger drags up).
     */
    fun canAnyChildScrollVertically(direction: Int): Boolean =
        canAnyChildScrollVertically(this, direction)

    private fun canAnyChildScrollVertically(view: View, direction: Int): Boolean {
        if (view.visibility != View.VISIBLE) return false
        if (view is android.widget.AdapterViewAnimator && view.childCount > 1) {
            return true
        }
        if (view.canScrollVertically(direction)) {
            return true
        }
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) {
                if (canAnyChildScrollVertically(view.getChildAt(i), direction)) return true
            }
        }
        return false
    }

    /**
     * Checks whether any visible child view inside this AppWidget can currently scroll horizontally
     * in [direction] (-1 = toward start / finger drags right, +1 = toward end / finger drags left).
     */
    fun canAnyChildScrollHorizontally(direction: Int): Boolean =
        canAnyChildScrollHorizontally(this, direction)

    private fun canAnyChildScrollHorizontally(view: View, direction: Int): Boolean {
        if (view.visibility != View.VISIBLE) return false
        if (view.canScrollHorizontally(direction)) {
            return true
        }
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) {
                if (canAnyChildScrollHorizontally(view.getChildAt(i), direction)) return true
            }
        }
        return false
    }

    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        if (!disallowIntercept) {
            super.requestDisallowInterceptTouchEvent(false)
            return
        }
        val allowChildLock = !handedOffToParentForGesture && (
            lockedVerticalScrollForGesture ||
                lockedHorizontalScrollForGesture ||
                canScrollAnyAxisOnDown
            )
        super.requestDisallowInterceptTouchEvent(allowChildLock)
    }

    private fun resetGestureState() {
        lockedVerticalScrollForGesture = false
        lockedHorizontalScrollForGesture = false
        handedOffToParentForGesture = false
        canScrollBackwardOnDown = false
        canScrollForwardOnDown = false
        canScrollLeftOnDown = false
        canScrollRightOnDown = false
        canScrollAnyAxisOnDown = false
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (hasPerformedLongPress && ev.actionMasked != MotionEvent.ACTION_DOWN) {
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                hasPerformedLongPress = false
                resetGestureState()
            }
            return true
        }

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                hasPerformedLongPress = false
                resetGestureState()
                downX = ev.x
                downY = ev.y
                canScrollBackwardOnDown = canAnyChildScrollVertically(-1)
                canScrollForwardOnDown = canAnyChildScrollVertically(1)
                canScrollLeftOnDown = canAnyChildScrollHorizontally(-1)
                canScrollRightOnDown = canAnyChildScrollHorizontally(1)
                canScrollAnyAxisOnDown = canScrollBackwardOnDown ||
                    canScrollForwardOnDown ||
                    canScrollLeftOnDown ||
                    canScrollRightOnDown
                parent?.requestDisallowInterceptTouchEvent(false)
                removeCallbacks(longPressRunnable)
                if (shouldSuppressLongPress?.invoke() != true) {
                    postDelayed(longPressRunnable, longPressTimeoutMs)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val rawDx = ev.x - downX
                val dx = abs(rawDx)
                val rawDy = ev.y - downY
                val dy = abs(rawDy)
                val dist = hypot(dx.toDouble(), dy.toDouble())
                if (dist > touchSlop) {
                    removeCallbacks(longPressRunnable)
                }
                if (lockedVerticalScrollForGesture) {
                    onWidgetVerticalScroll?.invoke()
                    parent?.requestDisallowInterceptTouchEvent(true)
                } else if (lockedHorizontalScrollForGesture) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                } else if (handedOffToParentForGesture) {
                    parent?.requestDisallowInterceptTouchEvent(false)
                } else if (dy > touchSlop && dy > dx) {
                    val scrollDir = if (rawDy > 0f) -1 else 1
                    val canScrollDir = (if (scrollDir < 0) canScrollBackwardOnDown else canScrollForwardOnDown) ||
                        canAnyChildScrollVertically(scrollDir)
                    if (canScrollDir) {
                        lockedVerticalScrollForGesture = true
                        onWidgetVerticalScroll?.invoke()
                        parent?.requestDisallowInterceptTouchEvent(true)
                    } else {
                        handedOffToParentForGesture = true
                        parent?.requestDisallowInterceptTouchEvent(false)
                    }
                } else if (dx > touchSlop && dx >= dy) {
                    val scrollDir = if (rawDx > 0f) -1 else 1
                    val canScrollDir = (if (scrollDir < 0) canScrollLeftOnDown else canScrollRightOnDown) ||
                        canAnyChildScrollHorizontally(scrollDir)
                    if (canScrollDir) {
                        lockedHorizontalScrollForGesture = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                    } else {
                        handedOffToParentForGesture = true
                        parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                removeCallbacks(longPressRunnable)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (lockedVerticalScrollForGesture) {
                    onWidgetVerticalScroll?.invoke()
                }
                removeCallbacks(longPressRunnable)
                resetGestureState()
            }
        }
        return false
    }

    override fun cancelLongPress() {
        super.cancelLongPress()
        removeCallbacks(longPressRunnable)
        hasPerformedLongPress = false
    }

    override fun onViewAdded(child: View?) {
        super.onViewAdded(child)
        if (child != null) {
            enableNestedScrollingRecursively(child)
        }
    }

    private fun enableNestedScrollingRecursively(view: View) {
        if (view is android.widget.AbsListView || view is android.widget.ScrollView) {
            view.isNestedScrollingEnabled = true
        }
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) {
                enableNestedScrollingRecursively(view.getChildAt(i))
            }
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(longPressRunnable)
        hasPerformedLongPress = false
        resetGestureState()
        super.onDetachedFromWindow()
    }

    internal fun showErrorPlaceholder() {
        removeAllViews()
        addView(getErrorView())
    }

    override fun getErrorView(): View {
        val isNight = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val density = context.resources.displayMetrics.density
        val bgColor = errorBgArgb ?: if (isNight) 0xFF1E293B.toInt() else 0xFFF1F5F9.toInt()
        val textColor = errorTextArgb ?: if (isNight) 0xFFF8FAFC.toInt() else 0xFF0F172A.toInt()
        val padPx = (12f * density).toInt().coerceAtLeast(8)
        val bg = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = errorCornerRadiusDp.coerceAtLeast(0f) * density
            setColor(bgColor)
            errorBorderArgb?.let { borderCol ->
                setStroke((1f * density).toInt().coerceAtLeast(1), borderCol)
            }
        }
        return TextView(context).apply {
            text = "Widget failed to load"
            setTextColor(textColor)
            background = bg
            gravity = Gravity.CENTER
            setPadding(padPx, padPx, padPx, padPx)
        }
    }
}

data class WidgetDefaultMetrics(
    val defaultHeightDp: Int,
    val defaultColSpan: Int,
    val defaultRowSpan: Int
)

object WidgetRepository {

    fun computeDefaultMetrics(
        info: AppWidgetProviderInfo,
        density: Float
    ): WidgetDefaultMetrics {
        val safeDensity = density.coerceAtLeast(1f)
        val minWidthDp = (info.minWidth / safeDensity).coerceAtLeast(60f)
        val minHeightDp = (info.minHeight / safeDensity).coerceAtLeast(60f)
        val defaultHeightDp = (minHeightDp.toInt() + 24).coerceIn(110, 320)

        val colSpan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
            info.targetCellWidth.coerceIn(1, HomeGridConfig.MAX_COLUMNS)
        } else {
            ceil(minWidthDp / 85.0).toInt().coerceIn(2, HomeGridConfig.DEFAULT_COLUMNS)
        }

        val rowSpan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
            info.targetCellHeight.coerceIn(1, HomeGridConfig.MAX_ROWS)
        } else {
            ceil(minHeightDp / 95.0).toInt().coerceIn(1, 4)
        }

        return WidgetDefaultMetrics(
            defaultHeightDp = defaultHeightDp,
            defaultColSpan = colSpan,
            defaultRowSpan = rowSpan
        )
    }

    private fun buildWidgetProviderItem(
        context: Context,
        info: AppWidgetProviderInfo,
        appName: String,
        density: Float,
        previewMaxPx: Int
    ): WidgetProviderItem {
        val pm = context.packageManager
        val label = runCatching { info.loadLabel(pm).trim() }
            .getOrDefault("")
            .ifEmpty { info.provider.shortClassName.substringAfterLast('.').ifEmpty { appName } }
        val metrics = computeDefaultMetrics(info, density)
        val preview = runCatching {
            val d = info.loadPreviewImage(context, DisplayMetrics.DENSITY_MEDIUM)
                ?: info.loadIcon(context, DisplayMetrics.DENSITY_MEDIUM)
            d?.toImageBitmap(previewMaxPx)
        }.getOrNull()
        return WidgetProviderItem(
            providerInfo = info,
            label = label,
            appName = appName,
            defaultHeightDp = metrics.defaultHeightDp,
            defaultColSpan = metrics.defaultColSpan,
            defaultRowSpan = metrics.defaultRowSpan,
            preview = preview
        )
    }

    fun loadWidgetsForPackage(
        context: Context,
        appWidgetManager: AppWidgetManager,
        packageName: String
    ): List<WidgetProviderItem> {
        if (packageName.isBlank()) return emptyList()
        val pm = context.packageManager
        val density = context.resources.displayMetrics.density
        val providers = runCatching {
            appWidgetManager.getInstalledProvidersForPackage(packageName, null)
        }.getOrElse {
            appWidgetManager.installedProviders.filter { it.provider.packageName == packageName }
        }
        if (providers.isEmpty()) return emptyList()
        val appName = runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault(packageName)

        return providers
            .map { info ->
                buildWidgetProviderItem(
                    context = context,
                    info = info,
                    appName = appName,
                    density = density,
                    previewMaxPx = 128
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    suspend fun loadAvailableWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager
    ): List<WidgetProviderItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val density = context.resources.displayMetrics.density
        val previewMaxPx = (112 * density).toInt().coerceAtLeast(96)
        val appNameCache = ConcurrentHashMap<String, String>()
        val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val limiter = Semaphore(workerCount)

        coroutineScope {
            appWidgetManager.installedProviders.map { info ->
                async(Dispatchers.IO) {
                    limiter.withPermit {
                        runCatching {
                            val pkg = info.provider.packageName
                            val appName = appNameCache.computeIfAbsent(pkg) {
                                runCatching {
                                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                                }.getOrDefault(pkg)
                            }
                            buildWidgetProviderItem(
                                context = context,
                                info = info,
                                appName = appName,
                                density = density,
                                previewMaxPx = previewMaxPx
                            )
                        }.getOrNull()
                    }
                }
            }.awaitAll()
        }
            .filterNotNull()
            .sortedWith(compareBy<WidgetProviderItem> { it.appName.lowercase() }.thenBy { it.label.lowercase() })
    }
}
