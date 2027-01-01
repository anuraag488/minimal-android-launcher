package com.anu.launcher.feature.settings

import androidx.compose.runtime.Composable
import com.anu.launcher.core.ui.SettingSliderRow
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.LauncherSettings

/**
 * Slider bound directly to [LauncherStateHolder] with automatic bounds clamping/sanitizing
 * and optional save debouncing, keeping `:core:ui` decoupled from app state holders.
 */
@Composable
internal fun BoundSettingSliderRow(
    stateHolder: LauncherStateHolder,
    title: String,
    subtitle: String? = null,
    value: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    valueSuffix: String = "",
    debounce: Boolean = true,
    sanitize: ((Int) -> Int)? = null,
    onAfterChange: ((Int) -> Unit)? = null,
    apply: LauncherSettings.(Int) -> LauncherSettings
) {
    val debounceMs = if (debounce) LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS else 0L
    SettingSliderRow(
        title = title,
        subtitle = subtitle.orEmpty(),
        value = value,
        min = min,
        max = max,
        step = step,
        valueSuffix = valueSuffix,
        onValueChange = { next ->
            val resolved = sanitize?.invoke(next) ?: next.coerceIn(min, max)
            stateHolder.updateSettings(debounceSaveMs = debounceMs) { apply(resolved) }
            onAfterChange?.invoke(resolved)
        }
    )
}
