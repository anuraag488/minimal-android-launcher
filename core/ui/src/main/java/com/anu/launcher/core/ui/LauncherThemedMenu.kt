package com.anu.launcher.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Animatable
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.anu.launcher.core.ui.R
import kotlinx.coroutines.launch
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.outerElevationShadow
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop

private class LauncherMenuPositionProvider(
    private val preferAbove: Boolean,
    private val extraOffset: IntOffset,
    private val marginPx: Int,
    private val gapPx: Int,
    private val shadowPadPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val cardWidth = (popupContentSize.width - shadowPadPx * 2).coerceAtLeast(1)
        val cardHeight = (popupContentSize.height - shadowPadPx * 2).coerceAtLeast(1)
        val anchorCenterX = (anchorBounds.left + anchorBounds.right) / 2
        val maxCardX = (windowSize.width - cardWidth - marginPx).coerceAtLeast(marginPx)
        val cardX = (anchorCenterX - cardWidth / 2 + extraOffset.x)
            .coerceIn(marginPx, maxCardX)

        val aboveCardY = anchorBounds.top - cardHeight - gapPx + extraOffset.y
        val belowCardY = anchorBounds.bottom + gapPx + extraOffset.y
        val maxCardY = (windowSize.height - cardHeight - marginPx).coerceAtLeast(marginPx)

        val cardY = if (preferAbove) {
            if (aboveCardY >= marginPx) {
                aboveCardY
            } else if (belowCardY + cardHeight <= windowSize.height - marginPx) {
                belowCardY
            } else {
                aboveCardY.coerceIn(marginPx, maxCardY)
            }
        } else {
            if (belowCardY + cardHeight <= windowSize.height - marginPx) {
                belowCardY
            } else if (aboveCardY >= marginPx) {
                aboveCardY
            } else {
                belowCardY.coerceIn(marginPx, maxCardY)
            }
        }
        return IntOffset(cardX - shadowPadPx, cardY - shadowPadPx)
    }
}

/**
 * Theme-aware popup menu that matches Dark, AMOLED, Light, Wallpaper, and Transparent Frosted Glass
 * themes cleanly and positions itself right above/below its anchor button without drifting left.
 */
@Composable
fun LauncherPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    alignment: Alignment = Alignment.TopEnd,
    offset: IntOffset = IntOffset(0, 0),
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    val basePalette = LocalLauncherPalette.current
    val menuOverride = LocalSurfaceColorOverrides.current.menusAndSheets
    val palette = remember(basePalette, menuOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuOverride)
    }
    val density = LocalDensity.current
    val defaultMenuShape = MaterialTheme.shapes.medium
    val shape = remember(menuOverride.cornerRadiusDp, defaultMenuShape) {
        menuOverride.cornerRadiusDp?.let {
            androidx.compose.foundation.shape.RoundedCornerShape(it.coerceIn(0, 32).dp)
        } ?: defaultMenuShape
    }
    val preferAbove = alignment == Alignment.BottomStart ||
        alignment == Alignment.BottomCenter ||
        alignment == Alignment.BottomEnd
    val shadowPad = 18.dp
    val shadowPadPx = with(density) { shadowPad.roundToPx() }
    val marginPx = with(density) { 12.dp.roundToPx() }
    val gapPx = with(density) { 6.dp.roundToPx() }
    val positionProvider = remember(preferAbove, offset, marginPx, gapPx, shadowPadPx) {
        LauncherMenuPositionProvider(
            preferAbove = preferAbove,
            extraOffset = offset,
            marginPx = marginPx,
            gapPx = gapPx,
            shadowPadPx = shadowPadPx
        )
    }
    val transitions = LocalLauncherTransitions.current
    val initialProgress = if (transitions.enabled) 0f else 1f
    val scaleProgress = remember { Animatable(initialProgress) }
    val alphaProgress = remember { Animatable(initialProgress) }
    LaunchedEffect(Unit) {
        if (transitions.enabled) {
            launch { scaleProgress.animateTo(1f, animationSpec = transitions.enterSpec(0.85f)) }
            launch { alphaProgress.animateTo(1f, animationSpec = transitions.effectsSpec(0.75f)) }
        } else {
            scaleProgress.snapTo(1f)
            alphaProgress.snapTo(1f)
        }
    }
    val scrollState = rememberScrollState()

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)
    ) {
        // Clear Android PopupLayout's hardcoded 8dp rectangular window elevation shadow so
        // only our rounded, outer-only elevation shadow renders across Solid, Translucent & Transparent.
        val popupView = LocalView.current
        SideEffect {
            var current: View? = popupView
            while (current != null) {
                if (current.elevation != 0f) current.elevation = 0f
                if (current.translationZ != 0f) current.translationZ = 0f
                current = current.parent as? View
            }
        }
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val scale = 0.90f + 0.10f * scaleProgress.value
                    scaleX = scale
                    scaleY = scale
                    alpha = alphaProgress.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, if (preferAbove) 0.95f else 0.05f)
                }
                .padding(shadowPad)
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 188.dp, max = 264.dp)
                    .heightIn(max = 420.dp)
                    .outerElevationShadow(
                        elevation = 12.dp,
                        shape = shape,
                        isDark = palette.isDark,
                        isTransparentTheme = palette.isTransparentTheme
                    ),
                shape = shape,
                color = Color.Transparent,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .wallpaperBlurBackdrop(shape = shape, ignoreParentBlur = true)
                        .frostedGlassSurface(
                            palette = palette,
                            shape = shape,
                            surfaceColor = palette.dialogSurface,
                            borderWidth = 1.dp,
                            elevatedSheen = true
                        )
                        .verticalScroll(scrollState, enabled = scrollState.maxValue > 0)
                        .padding(vertical = 6.dp)
                ) {
                    ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                        com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LauncherPopupMenuItem(
    text: String,
    iconRes: Int? = null,
    selected: Boolean = false,
    badgeText: String? = null,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val resolvedTextColor = tint ?: if (selected) palette.primary else palette.textPrimary
    val resolvedIconColor = tint ?: if (selected) palette.primary else palette.textSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = resolvedIconColor,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = resolvedTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!badgeText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) palette.primary else palette.textMuted
            )
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = "Selected",
                tint = palette.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun LauncherPopupMenuDivider() {
    HorizontalDivider(
        color = LocalLauncherPalette.current.divider,
        modifier = Modifier.padding(vertical = 4.dp)
    )
}
