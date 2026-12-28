package com.anu.launcher.feature.themeeditor
import com.anu.launcher.core.ui.ExpressiveOptionChip
import com.anu.launcher.core.ui.SettingSliderRow

import com.anu.launcher.ui.theme.PillShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeRoleSeedAdjustment
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.resolveKeyColorTone
import java.util.Locale
import kotlin.math.roundToInt

internal val QuickToneSteps = listOf(0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 95, 100)
internal val QuickSeedHueSteps = listOf(0, 30, 60, 90, 120, 150, 180, 210, 240, 270, 300, 330)

@Composable
internal fun SurfaceContrastMeterRow(
    contrastRatio: Float,
    minTargetRatio: Float,
    bgSample: Color,
    fgSample: Color,
    onFixContrast: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val isLow = contrastRatio < minTargetRatio
    val grade = when {
        contrastRatio >= 7.0f -> "AAA"
        contrastRatio >= 4.5f -> "AA"
        contrastRatio >= 3.0f -> "Large"
        else -> "Low"
    }
    val ratioText = remember(contrastRatio) { String.format(Locale.US, "%.1f:1", contrastRatio) }
    val rowShape = MaterialTheme.shapes.small
    val containerBg = if (isLow) {
        palette.errorContainer.copy(alpha = 0.72f)
    } else {
        palette.cardSurfaceElevated
    }
    val borderCol = if (isLow) palette.danger.copy(alpha = 0.65f) else palette.borderSubtle
    val labelCol = if (isLow) palette.onErrorContainer else palette.textSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(containerBg)
            .border(1.dp, borderCol, rowShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(bgSample)
                .border(0.75.dp, palette.borderStrong, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Aa",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fgSample,
                maxLines = 1,
                softWrap = false
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Contrast $ratioText • $grade",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isLow) palette.onErrorContainer else palette.textPrimary
            )
            Text(
                text = if (isLow) {
                    "Below recommended readability against surface background"
                } else {
                    "Legible against active surface background"
                },
                style = MaterialTheme.typography.labelSmall,
                color = labelCol,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isLow) {
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(palette.primary)
                    .clickable(onClick = onFixContrast)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Fix",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onPrimary
                )
            }
        }
    }
}


@Composable
internal fun OptionalOpacitySliderRow(
    title: String,
    subtitle: String,
    opacityPercent: Int?,
    fallbackPercent: Int,
    minPercent: Int,
    stepPercent: Int = ThemeAppearanceConfig.OPACITY_OVERRIDE_STEP_PERCENT,
    onChange: (Int?, Long) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val effectiveVal = (opacityPercent ?: fallbackPercent).coerceIn(
        minPercent,
        ThemeAppearanceConfig.MAX_SURFACE_OVERRIDE_OPACITY_PERCENT
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        if (opacityPercent != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { onChange(null, 0L) }) {
                    Text("Reset to Auto", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }
        SettingSliderRow(
            title = title,
            subtitle = subtitle,
            value = effectiveVal,
            min = minPercent,
            max = ThemeAppearanceConfig.MAX_SURFACE_OVERRIDE_OPACITY_PERCENT,
            step = stepPercent,
            valueSuffix = "%",
            valueFormatter = { v -> if (opacityPercent == null) "Auto" else "$v%" },
            onValueChange = { next ->
                onChange(next, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )
    }
}

@Composable
internal fun SurfaceCornerRadiusSliderRow(
    title: String,
    subtitle: String,
    cornerRadiusDp: Int?,
    fallbackRadiusDp: Int,
    onChange: (Int?, Long) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val effectiveVal = (cornerRadiusDp ?: fallbackRadiusDp).coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        if (cornerRadiusDp != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { onChange(null, 0L) }) {
                    Text("Reset to Auto", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }
        SettingSliderRow(
            title = title,
            subtitle = subtitle,
            value = effectiveVal,
            min = NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            max = NotificationWidgetConfig.MAX_CORNER_RADIUS_DP,
            step = NotificationWidgetConfig.CORNER_RADIUS_STEP_DP,
            valueSuffix = "dp",
            valueFormatter = { v -> if (cornerRadiusDp == null) "Auto" else "${v}dp" },
            onValueChange = { next ->
                onChange(next, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )
    }
}

@Composable
internal fun SurfaceTextSizeSliderRow(
    title: String,
    subtitle: String,
    scalePercent: Int?,
    onChange: (Int?, Long) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val effectiveVal = (scalePercent ?: ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT).coerceIn(
        ThemeAppearanceConfig.MIN_SURFACE_TEXT_SCALE_PERCENT,
        ThemeAppearanceConfig.MAX_SURFACE_TEXT_SCALE_PERCENT
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        if (scalePercent != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { onChange(null, 0L) }
                ) {
                    Text("Reset to Auto", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }
        SettingSliderRow(
            title = title,
            subtitle = subtitle,
            value = effectiveVal,
            min = ThemeAppearanceConfig.MIN_SURFACE_TEXT_SCALE_PERCENT,
            max = ThemeAppearanceConfig.MAX_SURFACE_TEXT_SCALE_PERCENT,
            step = ThemeAppearanceConfig.SURFACE_TEXT_SCALE_STEP_PERCENT,
            valueSuffix = "%",
            valueFormatter = { v -> if (scalePercent == null) "Auto" else "$v%" },
            onValueChange = { next ->
                val resolved = if (next == ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT) null else next
                onChange(resolved, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )
    }
}

@Composable
internal fun RoleSeedHueChromaEditor(
    role: ThemeColorRole,
    seedAdjustment: ThemeRoleSeedAdjustment,
    liveSeedColor: Color,
    onSetHue: (Int?, Long) -> Unit,
    onSetChroma: (Int?, Long) -> Unit,
    onResetSeed: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val liveLch = remember(liveSeedColor) { ColorMath.toOklch(liveSeedColor) }
    val fallbackHue = liveLch.h.roundToInt().coerceIn(0, 355)
    val effectiveHue = (seedAdjustment.hueDegrees ?: fallbackHue).coerceIn(
        ThemeAppearanceConfig.MIN_SEED_HUE_DEGREES,
        ThemeAppearanceConfig.MAX_SEED_HUE_DEGREES
    )
    val effectiveChroma = (seedAdjustment.chromaPercent ?: ThemeAppearanceConfig.DEFAULT_SEED_CHROMA_PERCENT).coerceIn(
        ThemeAppearanceConfig.MIN_SEED_CHROMA_PERCENT,
        ThemeAppearanceConfig.MAX_SEED_CHROMA_PERCENT
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(liveSeedColor.copy(alpha = 1f))
                        .border(1.dp, palette.borderStrong, CircleShape)
                )
                Text(
                    text = "${role.label} seed hue & chroma",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!seedAdjustment.isEmpty) {
                TextButton(onClick = onResetSeed) {
                    Text("Reset seed", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }

        // 12 spectral hue quick swatches + Auto
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressiveOptionChip(
                label = "Auto",
                selected = seedAdjustment.hueDegrees == null,
                onClick = { onSetHue(null, 0L) },
                horizontalPadding = 9.dp,
                verticalPadding = 5.dp,
                compactText = true
            )
            QuickSeedHueSteps.forEach { hueDeg ->
                val swatchColor = remember(hueDeg) {
                    ColorMath.fromOklch(l = 0.62f, c = 0.16f, h = hueDeg.toFloat())
                }
                val isSelected = seedAdjustment.hueDegrees == hueDeg
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (isSelected) 2.25.dp else 0.75.dp,
                            color = if (isSelected) palette.textPrimary else palette.borderStrong,
                            shape = CircleShape
                        )
                        .clickable { onSetHue(hueDeg, 0L) }
                )
            }
        }

        SettingSliderRow(
            title = "Seed hue",
            subtitle = if (seedAdjustment.hueDegrees == null) {
                "Auto (~${fallbackHue}° from active scheme)"
            } else {
                "Custom hue angle for ${role.label} palette"
            },
            value = effectiveHue,
            min = ThemeAppearanceConfig.MIN_SEED_HUE_DEGREES,
            max = ThemeAppearanceConfig.MAX_SEED_HUE_DEGREES,
            step = ThemeAppearanceConfig.SEED_HUE_STEP_DEGREES,
            valueSuffix = "°",
            valueFormatter = { v -> if (seedAdjustment.hueDegrees == null) "Auto" else "${v}°" },
            onValueChange = { nextHue ->
                onSetHue(nextHue, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )

        SettingSliderRow(
            title = "Seed chroma (saturation)",
            subtitle = when {
                seedAdjustment.chromaPercent == null -> "Auto (100%)"
                seedAdjustment.chromaPercent == 0 -> "Neutral gray (0%)"
                else -> "Vividness multiplier for ${role.label} (0% = gray, 200% = vivid)"
            },
            value = effectiveChroma,
            min = ThemeAppearanceConfig.MIN_SEED_CHROMA_PERCENT,
            max = ThemeAppearanceConfig.MAX_SEED_CHROMA_PERCENT,
            step = ThemeAppearanceConfig.SEED_CHROMA_STEP_PERCENT,
            valueSuffix = "%",
            valueFormatter = { v -> if (seedAdjustment.chromaPercent == null) "Auto" else "$v%" },
            onValueChange = { nextChroma ->
                val resolved = if (nextChroma == ThemeAppearanceConfig.DEFAULT_SEED_CHROMA_PERCENT) null else nextChroma
                onSetChroma(resolved, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )
    }
}

@Composable
internal fun TonalPaletteStripAndSlider(
    homePreviewPalette: LauncherPalette,
    keyRole: ThemeColorRole,
    title: String,
    selectedTone: Int?,
    fallbackTone: Int,
    onSelectTone: (Int?, Long) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val sliderTone = (selectedTone ?: fallbackTone).coerceIn(
        ThemeAppearanceConfig.MIN_KEY_TONE,
        ThemeAppearanceConfig.MAX_KEY_TONE
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (selectedTone != null) "$title: T$selectedTone" else "$title: Auto (~T$fallbackTone)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selectedTone != null) {
            TextButton(onClick = { onSelectTone(null, 0L) }) {
                Text("Auto", style = MaterialTheme.typography.labelSmall, color = palette.primary)
            }
        }
    }

    val keySeedColor = homePreviewPalette.keySeedFor(keyRole)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        QuickToneSteps.forEach { t ->
            val toneColor = remember(keySeedColor, keyRole, t) {
                homePreviewPalette.resolveKeyColorTone(keyRole, t)
            }
            val isSelected = selectedTone == t
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(toneColor)
                    .border(
                        width = if (isSelected) 2.dp else 0.75.dp,
                        color = if (isSelected) palette.primary else palette.borderStrong,
                        shape = CircleShape
                    )
                    .clickable { onSelectTone(t, 0L) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$t",
                    style = MaterialTheme.typography.labelSmall,
                    color = remember(toneColor) { ColorMath.bestOnColor(toneColor) },
                    maxLines = 1
                )
            }
        }
    }

    SettingSliderRow(
        title = "Tone",
        subtitle = "0 = dark, 100 = light",
        value = sliderTone,
        min = ThemeAppearanceConfig.MIN_KEY_TONE,
        max = ThemeAppearanceConfig.MAX_KEY_TONE,
        step = 2,
        valueSuffix = "",
        valueFormatter = { "T$it" },
        onValueChange = { nextTone ->
            onSelectTone(nextTone, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
        }
    )
}
