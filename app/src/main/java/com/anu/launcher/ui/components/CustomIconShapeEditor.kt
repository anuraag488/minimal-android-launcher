package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.CustomIconShapeConfig
import com.anu.launcher.model.CustomIconShapeMode
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.theme.LocalLauncherPalette

private data class CustomShapePreset(
    val label: String,
    val config: CustomIconShapeConfig
)

private val CORNERS_PRESETS = listOf(
    CustomShapePreset("Sharp", CustomIconShapeConfig(mode = CustomIconShapeMode.CORNERS, uniformCorners = true, cornerRadiusPercent = 0, squircleEnabled = false)),
    CustomShapePreset("Subtle 12%", CustomIconShapeConfig(mode = CustomIconShapeMode.CORNERS, uniformCorners = true, cornerRadiusPercent = 12, squircleEnabled = false)),
    CustomShapePreset("Leaf", CustomIconShapeConfig(mode = CustomIconShapeMode.CORNERS, uniformCorners = false, topLeftPercent = 44, topRightPercent = 10, bottomRightPercent = 44, bottomLeftPercent = 10, squircleEnabled = false)),
    CustomShapePreset("Chat", CustomIconShapeConfig(mode = CustomIconShapeMode.CORNERS, uniformCorners = false, topLeftPercent = 44, topRightPercent = 44, bottomRightPercent = 44, bottomLeftPercent = 8, squircleEnabled = false)),
    CustomShapePreset("Squircle", CustomIconShapeConfig(mode = CustomIconShapeMode.CORNERS, squircleEnabled = true, squirclePowerTenths = 42)),
    CustomShapePreset("Crisp Squircle", CustomIconShapeConfig(mode = CustomIconShapeMode.CORNERS, squircleEnabled = true, squirclePowerTenths = 66))
)

private val POLYGON_PRESETS = listOf(
    CustomShapePreset("Triangle", CustomIconShapeConfig(mode = CustomIconShapeMode.POLYGON, polygonSides = 3, polygonRoundingPercent = 25, polygonInnerRadiusPercent = 100, polygonRotationDegrees = 0)),
    CustomShapePreset("Diamond", CustomIconShapeConfig(mode = CustomIconShapeMode.POLYGON, polygonSides = 4, polygonRoundingPercent = 20, polygonInnerRadiusPercent = 100, polygonRotationDegrees = 0)),
    CustomShapePreset("Hexagon", CustomIconShapeConfig(mode = CustomIconShapeMode.POLYGON, polygonSides = 6, polygonRoundingPercent = 22, polygonInnerRadiusPercent = 100, polygonRotationDegrees = 0)),
    CustomShapePreset("Octagon", CustomIconShapeConfig(mode = CustomIconShapeMode.POLYGON, polygonSides = 8, polygonRoundingPercent = 18, polygonInnerRadiusPercent = 100, polygonRotationDegrees = 20)),
    CustomShapePreset("4-Star", CustomIconShapeConfig(mode = CustomIconShapeMode.POLYGON, polygonSides = 4, polygonRoundingPercent = 30, polygonInnerRadiusPercent = 66, polygonRotationDegrees = 0)),
    CustomShapePreset("Flower", CustomIconShapeConfig(mode = CustomIconShapeMode.POLYGON, polygonSides = 6, polygonRoundingPercent = 85, polygonInnerRadiusPercent = 76, polygonRotationDegrees = 0)),
    CustomShapePreset("Seal", CustomIconShapeConfig(mode = CustomIconShapeMode.POLYGON, polygonSides = 10, polygonRoundingPercent = 65, polygonInnerRadiusPercent = 86, polygonRotationDegrees = 0))
)

@Composable
internal fun CustomIconShapeEditorCard(
    config: CustomIconShapeConfig,
    onUpdateConfig: (debounceSaveMs: Long, next: CustomIconShapeConfig) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val customShape = iconComposeShape(IconShapeOption.CUSTOM)
    val cardShape = MaterialTheme.shapes.medium
    val isDefault = config == CustomIconShapeConfig()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.primary.copy(alpha = 0.45f), cardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header + Live Icon & Folder Preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Live accent app icon preview
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(customShape)
                        .background(palette.primary)
                        .border(1.dp, palette.onPrimary.copy(alpha = 0.35f), customShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_apps),
                        contentDescription = null,
                        tint = palette.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                // Live 2x2 folder preview
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(customShape)
                        .background(palette.folderIconSurface)
                        .border(1.dp, palette.folderIconBorder, customShape)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(modifier = Modifier.size(13.dp).clip(customShape).background(palette.primary))
                            Box(modifier = Modifier.size(13.dp).clip(customShape).background(palette.secondary))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(modifier = Modifier.size(13.dp).clip(customShape).background(palette.tertiary))
                            Box(modifier = Modifier.size(13.dp).clip(customShape).background(palette.primaryContainer))
                        }
                    }
                }
                Spacer(modifier = Modifier.width(2.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Custom shape",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = config.summaryLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!isDefault) {
                TextButton(
                    onClick = { onUpdateConfig(0L, CustomIconShapeConfig()) }
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                }
            }
        }

        // Mode Switcher: Corners | Polygon
        ExpressiveConnectedButtonGroup(
            options = CustomIconShapeMode.entries,
            selected = config.mode,
            labelOf = { it.label },
            onSelect = { nextMode ->
                onUpdateConfig(0L, config.copy(mode = nextMode))
            }
        )

        // Quick Presets for active mode
        val presets = if (config.mode == CustomIconShapeMode.CORNERS) CORNERS_PRESETS else POLYGON_PRESETS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { preset ->
                ExpressiveOptionChip(
                    label = preset.label,
                    selected = config.cacheSignature() == preset.config.cacheSignature(),
                    onClick = { onUpdateConfig(0L, preset.config) },
                    unselectedSurface = palette.cardSurfaceElevated,
                    horizontalPadding = 10.dp,
                    verticalPadding = 5.dp,
                    compactText = true
                )
            }
        }

        HorizontalDivider(color = palette.divider)

        when (config.mode) {
            CustomIconShapeMode.CORNERS -> {
                SettingToggleRow(
                    title = "Squircle curve",
                    subtitle = "Smooth continuous superellipse corners instead of circular arcs",
                    checked = config.squircleEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateConfig(0L, config.copy(squircleEnabled = enabled))
                    }
                )

                if (config.squircleEnabled) {
                    SettingSliderRow(
                        title = "Curve sharpness",
                        subtitle = "2.0 = circle • 4.2 = classic squircle • 8.0 = crisp square",
                        value = config.squirclePowerTenths,
                        min = CustomIconShapeConfig.MIN_SQUIRCLE_POWER_TENTHS,
                        max = CustomIconShapeConfig.MAX_SQUIRCLE_POWER_TENTHS,
                        step = CustomIconShapeConfig.SQUIRCLE_POWER_STEP_TENTHS,
                        valueSuffix = "",
                        valueFormatter = { v -> "${v / 10}.${v % 10}" },
                        onValueChange = { next ->
                            onUpdateConfig(
                                LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS,
                                config.copy(squirclePowerTenths = next)
                            )
                        }
                    )
                } else {
                    SettingToggleRow(
                        title = "Same radius for all corners",
                        subtitle = "Turn off to adjust Top-Left, Top-Right, Bottom-Right & Bottom-Left independently",
                        checked = config.uniformCorners,
                        onCheckedChange = { uniform ->
                            val next = if (uniform) {
                                config.copy(uniformCorners = true)
                            } else {
                                config.copy(
                                    uniformCorners = false,
                                    topLeftPercent = config.cornerRadiusPercent,
                                    topRightPercent = config.cornerRadiusPercent,
                                    bottomRightPercent = config.cornerRadiusPercent,
                                    bottomLeftPercent = config.cornerRadiusPercent
                                )
                            }
                            onUpdateConfig(0L, next)
                        }
                    )

                    if (config.uniformCorners) {
                        SettingSliderRow(
                            title = "Corner radius",
                            subtitle = "0% = sharp square • 50% = circle",
                            value = config.cornerRadiusPercent,
                            min = CustomIconShapeConfig.MIN_CORNER_PERCENT,
                            max = CustomIconShapeConfig.MAX_CORNER_PERCENT,
                            step = CustomIconShapeConfig.CORNER_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = { next ->
                                onUpdateConfig(
                                    LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS,
                                    config.copy(cornerRadiusPercent = next)
                                )
                            }
                        )
                    } else {
                        SettingSliderRow(
                            title = "Top-left corner",
                            subtitle = "",
                            value = config.topLeftPercent,
                            min = CustomIconShapeConfig.MIN_CORNER_PERCENT,
                            max = CustomIconShapeConfig.MAX_CORNER_PERCENT,
                            step = CustomIconShapeConfig.CORNER_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = { next ->
                                onUpdateConfig(
                                    LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS,
                                    config.copy(topLeftPercent = next)
                                )
                            }
                        )
                        SettingSliderRow(
                            title = "Top-right corner",
                            subtitle = "",
                            value = config.topRightPercent,
                            min = CustomIconShapeConfig.MIN_CORNER_PERCENT,
                            max = CustomIconShapeConfig.MAX_CORNER_PERCENT,
                            step = CustomIconShapeConfig.CORNER_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = { next ->
                                onUpdateConfig(
                                    LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS,
                                    config.copy(topRightPercent = next)
                                )
                            }
                        )
                        SettingSliderRow(
                            title = "Bottom-right corner",
                            subtitle = "",
                            value = config.bottomRightPercent,
                            min = CustomIconShapeConfig.MIN_CORNER_PERCENT,
                            max = CustomIconShapeConfig.MAX_CORNER_PERCENT,
                            step = CustomIconShapeConfig.CORNER_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = { next ->
                                onUpdateConfig(
                                    LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS,
                                    config.copy(bottomRightPercent = next)
                                )
                            }
                        )
                        SettingSliderRow(
                            title = "Bottom-left corner",
                            subtitle = "",
                            value = config.bottomLeftPercent,
                            min = CustomIconShapeConfig.MIN_CORNER_PERCENT,
                            max = CustomIconShapeConfig.MAX_CORNER_PERCENT,
                            step = CustomIconShapeConfig.CORNER_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = { next ->
                                onUpdateConfig(
                                    LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS,
                                    config.copy(bottomLeftPercent = next)
                                )
                            }
                        )
                    }
                }
            }

            CustomIconShapeMode.POLYGON -> {
                SettingSliderRow(
                    title = "Sides / points",
                    subtitle = "3 = triangle • 4 = diamond • 6 = hexagon • 8 = octagon",
                    value = config.polygonSides,
                    min = CustomIconShapeConfig.MIN_POLYGON_SIDES,
                    max = CustomIconShapeConfig.MAX_POLYGON_SIDES,
                    step = 1,
                    valueSuffix = "",
                    onValueChange = { next ->
                        onUpdateConfig(
                            LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS,
                            config.copy(polygonSides = next)
                        )
                    }
                )
                SettingSliderRow(
                    title = "Corner rounding",
                    subtitle = "0% = crisp vertices • 100% = soft scalloped edges",
                    value = config.polygonRoundingPercent,
                    min = CustomIconShapeConfig.MIN_POLYGON_ROUNDING_PERCENT,
                    max = CustomIconShapeConfig.MAX_POLYGON_ROUNDING_PERCENT,
                    step = CustomIconShapeConfig.POLYGON_ROUNDING_STEP_PERCENT,
                    valueSuffix = "%",
                    onValueChange = { next ->
                        onUpdateConfig(
                            LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS,
                            config.copy(polygonRoundingPercent = next)
                        )
                    }
                )
                SettingSliderRow(
                    title = "Inner depth",
                    subtitle = "100% = convex polygon • lower values form stars & flowers",
                    value = config.polygonInnerRadiusPercent,
                    min = CustomIconShapeConfig.MIN_POLYGON_INNER_PERCENT,
                    max = CustomIconShapeConfig.MAX_POLYGON_INNER_PERCENT,
                    step = CustomIconShapeConfig.POLYGON_INNER_STEP_PERCENT,
                    valueSuffix = "%",
                    valueFormatter = { v -> if (v >= 100) "Convex" else "$v%" },
                    onValueChange = { next ->
                        onUpdateConfig(
                            LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS,
                            config.copy(polygonInnerRadiusPercent = next)
                        )
                    }
                )
                SettingSliderRow(
                    title = "Rotation",
                    subtitle = "Rotate polygon orientation in 5° steps",
                    value = config.polygonRotationDegrees,
                    min = CustomIconShapeConfig.MIN_POLYGON_ROTATION_DEG,
                    max = CustomIconShapeConfig.MAX_POLYGON_ROTATION_DEG,
                    step = CustomIconShapeConfig.POLYGON_ROTATION_STEP_DEG,
                    valueSuffix = "°",
                    onValueChange = { next ->
                        onUpdateConfig(
                            LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS,
                            config.copy(polygonRotationDegrees = next)
                        )
                    }
                )
            }
        }
    }
}
