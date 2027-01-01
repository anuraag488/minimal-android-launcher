package com.anu.launcher.core.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.dp
import com.anu.launcher.core.createIconMaskPath
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.theme.LocalLauncherIconShape

private fun createGenericIconShape(shape: IconShapeOption): Shape = GenericShape { size, _ ->
    val dim = minOf(size.width, size.height)
    if (!dim.isFinite() || dim <= 0.5f) return@GenericShape
    val dx = (size.width - dim) / 2f
    val dy = (size.height - dim) / 2f
    val androidPath = createIconMaskPath(shape, dim)
    if (dx != 0f || dy != 0f) {
        androidPath.offset(dx, dy)
    }
    addPath(androidPath.asComposePath())
}

private val CACHED_ROUNDED_SQUARE_SHAPE: Shape = RoundedCornerShape(percent = 24)
private val CACHED_SQUARE_SHAPE: Shape = RectangleShape
private val CACHED_SOFT_SQUARE_SHAPE: Shape = RoundedCornerShape(percent = 8)
private val CACHED_FOLDER_HIGHLIGHT_SOFT_SHAPE: Shape = RoundedCornerShape(10.dp)
private val CACHED_FOLDER_HIGHLIGHT_DEFAULT_SHAPE: Shape = RoundedCornerShape(16.dp)
private val CACHED_TEARDROP_SHAPE: Shape = RoundedCornerShape(
    topStartPercent = 50,
    topEndPercent = 50,
    bottomEndPercent = 14,
    bottomStartPercent = 50
)
private val CACHED_SYSTEM_SHAPE: Shape = createGenericIconShape(IconShapeOption.SYSTEM)
private val CACHED_SQUIRCLE_SHAPE: Shape = createGenericIconShape(IconShapeOption.SQUIRCLE)
private val CACHED_COOKIE_SHAPE: Shape = createGenericIconShape(IconShapeOption.COOKIE)
private val CACHED_CLOVER_SHAPE: Shape = createGenericIconShape(IconShapeOption.CLOVER)
private val CACHED_SOFT_BURST_SHAPE: Shape = createGenericIconShape(IconShapeOption.SOFT_BURST)
private val CACHED_SUNNY_SHAPE: Shape = createGenericIconShape(IconShapeOption.SUNNY)
private val CACHED_ARCH_SHAPE: Shape = createGenericIconShape(IconShapeOption.ARCH)
private val CACHED_PENTAGON_SHAPE: Shape = createGenericIconShape(IconShapeOption.PENTAGON)

/**
 * Cached Compose [Shape] corresponding to [IconShapeOption].
 */
fun iconComposeShape(shape: IconShapeOption): Shape = when (shape) {
    IconShapeOption.SYSTEM -> CACHED_SYSTEM_SHAPE
    IconShapeOption.CIRCLE -> CircleShape
    IconShapeOption.SQUIRCLE -> CACHED_SQUIRCLE_SHAPE
    IconShapeOption.ROUNDED_SQUARE -> CACHED_ROUNDED_SQUARE_SHAPE
    IconShapeOption.TEARDROP -> CACHED_TEARDROP_SHAPE
    IconShapeOption.SQUARE -> CACHED_SQUARE_SHAPE
    IconShapeOption.SOFT_SQUARE -> CACHED_SOFT_SQUARE_SHAPE
    IconShapeOption.COOKIE -> CACHED_COOKIE_SHAPE
    IconShapeOption.CLOVER -> CACHED_CLOVER_SHAPE
    IconShapeOption.SOFT_BURST -> CACHED_SOFT_BURST_SHAPE
    IconShapeOption.SUNNY -> CACHED_SUNNY_SHAPE
    IconShapeOption.ARCH -> CACHED_ARCH_SHAPE
    IconShapeOption.PENTAGON -> CACHED_PENTAGON_SHAPE
}

/**
 * Convenience composable returning the cached [Shape] for the currently active
 * [LocalLauncherIconShape].
 */
@Composable
fun rememberLauncherIconShape(): Shape = iconComposeShape(LocalLauncherIconShape.current)

/**
 * Cached highlight border/background [Shape] shared by enlarged Home folders and Drawer folders.
 */
fun folderCardHighlightShape(shape: IconShapeOption): Shape = when (shape) {
    IconShapeOption.SQUARE -> CACHED_SQUARE_SHAPE
    IconShapeOption.SOFT_SQUARE -> CACHED_FOLDER_HIGHLIGHT_SOFT_SHAPE
    else -> CACHED_FOLDER_HIGHLIGHT_DEFAULT_SHAPE
}
