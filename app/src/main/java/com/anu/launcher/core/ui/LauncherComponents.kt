package com.anu.launcher.core.ui

import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

@Composable
fun AppIconImage(
    app: AppInfo,
    size: Dp = 50.dp,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    showNotificationBadge: Boolean = false,
    isPinnedBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fallbackShape = remember(iconShape) { iconComposeShape(iconShape) }
    val badgeInfo = if (showNotificationBadge) {
        LocalNotificationBadgesByPackage.current[app.notificationBadgeKey]
    } else {
        null
    }
    val pausedColorFilter = if (app.isProfilePaused) PausedAppColorFilter else null
    Box(modifier = modifier.size(size)) {
        val appIcon = app.icon
        if (appIcon != null) {
            Image(
                bitmap = appIcon,
                contentDescription = app.label,
                colorFilter = pausedColorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (app.isProfilePaused) 0.55f else 1f)
            )
        } else {
            val palette = LocalLauncherPalette.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(fallbackShape)
                    .background(palette.cardSurfaceSubtle),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = app.label.take(1).uppercase(),
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        IconTileCornerBadges(
            countBadge = badgeInfo,
            isPinned = isPinnedBadge
        )
        val badgeAppearance = LocalIconBadgeAppearance.current
        if (!badgeAppearance.suppressIconOverlayBadges && app.key in LocalLockedAppKeys.current) {
            val palette = LocalLauncherPalette.current
            val lockScale = IconBadgeConfig.sanitizeSizePercent(badgeAppearance.badgeSizePercent) / 100f
            val lockPillSize = (15f * lockScale).coerceIn(10f, 24f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(lockPillSize)
                    .clip(CircleShape)
                    .background(palette.dialogSurface.copy(alpha = 0.94f))
                    .border(1.dp, palette.primary.copy(alpha = 0.85f), CircleShape)
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lock),
                    contentDescription = "Locked app",
                    tint = palette.primary,
                    modifier = Modifier.fillMaxSize(0.82f)
                )
            }
        }
    }
}


private val PausedAppColorFilter: ColorFilter =
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun GridTileLabel(
    text: String,
    onWallpaper: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val showLabelBg = LocalIconLabelStyle.current.showBackground
    val labelSizeSp = LocalIconLabelStyle.current.sizeSp.coerceIn(
        IconAppearanceConfig.MIN_LABEL_SIZE_SP,
        IconAppearanceConfig.MAX_LABEL_SIZE_SP
    )
    val baseTypography = MaterialTheme.typography.labelSmall
    val labelStyle = remember(
        baseTypography,
        labelSizeSp,
        onWallpaper,
        showLabelBg,
        palette.isTransparentTheme,
        palette.isDark,
        palette.homeTextShadow,
        palette.scrimOverlayLight,
        palette.glassRimTop
    ) {
        val baseStyle = baseTypography.copy(
            fontSize = labelSizeSp.sp,
            lineHeight = (labelSizeSp + 3).sp
        )
        if (onWallpaper && !showLabelBg) {
            baseStyle.copy(
                shadow = Shadow(
                    color = palette.homeTextShadow,
                    offset = Offset(0f, 1.4f),
                    blurRadius = 5.0f
                )
            )
        } else if (palette.isTransparentTheme && !showLabelBg) {
            baseStyle.copy(
                shadow = Shadow(
                    color = if (palette.isDark) {
                        palette.scrimOverlayLight.copy(alpha = 0.54f)
                    } else {
                        palette.glassRimTop.copy(alpha = 0.42f)
                    },
                    offset = Offset(0f, 1.0f),
                    blurRadius = 3.5f
                )
            )
        } else {
            baseStyle
        }
    }
    val textColor = when {
        showLabelBg -> palette.textPrimary
        onWallpaper -> palette.homeTextPrimary
        else -> palette.textPrimary
    }
    if (showLabelBg) {
        val bgColor = palette.cardSurfaceElevated.copy(alpha = 0.78f)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .wrapContentWidth()
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(bgColor)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    style = labelStyle,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        Text(
            text = text,
            style = labelStyle,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Shared long-press-to-drag gesture modifier used across Home, App Drawer, Folder, and Items
 * Widget tiles. Root-level [LauncherRoot] tracks pointer motion once [onDragStart] populates
 * `ui.activeDrag`, so child tiles only compute root start offset and short-press classification.
 */
@Composable
internal fun Modifier.launcherLongPressDrag(
    dragKey: Any,
    dragSlopDp: Dp = 10.dp,
    enabled: Boolean = true,
    performHaptic: Boolean = true,
    resolveStartRoot: (localOffset: Offset) -> Offset,
    onDragStart: (startRoot: Offset) -> Unit,
    onDragEnd: (wasShortLongPress: Boolean) -> Unit
): Modifier {
    if (!enabled) return this
    val haptic = LocalHapticFeedback.current
    val dragSlopPx = with(LocalDensity.current) { dragSlopDp.toPx() }
    val latestResolveStartRoot by rememberUpdatedState(resolveStartRoot)
    val latestStart by rememberUpdatedState(onDragStart)
    val latestEnd by rememberUpdatedState(onDragEnd)

    return this.pointerInput(dragKey) {
        var movedDistance = 0f
        detectDragGesturesAfterLongPress(
            onDragStart = { localOffset ->
                movedDistance = 0f
                if (performHaptic) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                latestStart(latestResolveStartRoot(localOffset))
            },
            onDrag = { change, dragAmount ->
                change.consume()
                movedDistance += dragAmount.getDistance()
            },
            onDragEnd = {
                latestEnd(movedDistance < dragSlopPx)
            }
        )
    }
}

@Composable
fun launcherOutlinedTextFieldColors(
    focusedContainerColor: Color = Color.Transparent,
    unfocusedContainerColor: Color = Color.Transparent
): TextFieldColors {
    val palette = LocalLauncherPalette.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        disabledTextColor = palette.textMuted,
        errorTextColor = palette.textPrimary,
        focusedContainerColor = focusedContainerColor,
        unfocusedContainerColor = unfocusedContainerColor,
        disabledContainerColor = unfocusedContainerColor,
        errorContainerColor = focusedContainerColor,
        cursorColor = palette.primary,
        errorCursorColor = palette.danger,
        focusedBorderColor = palette.primary,
        unfocusedBorderColor = palette.borderSubtle,
        disabledBorderColor = palette.borderSubtle.copy(alpha = 0.5f),
        errorBorderColor = palette.danger,
        focusedLeadingIconColor = palette.textSecondary,
        unfocusedLeadingIconColor = palette.textMuted,
        disabledLeadingIconColor = palette.textMuted.copy(alpha = 0.6f),
        focusedTrailingIconColor = palette.textSecondary,
        unfocusedTrailingIconColor = palette.textMuted,
        disabledTrailingIconColor = palette.textMuted.copy(alpha = 0.6f),
        focusedLabelColor = palette.primary,
        unfocusedLabelColor = palette.textMuted,
        disabledLabelColor = palette.textMuted.copy(alpha = 0.6f),
        errorLabelColor = palette.danger,
        focusedPlaceholderColor = palette.textHint,
        unfocusedPlaceholderColor = palette.textHint,
        disabledPlaceholderColor = palette.textHint.copy(alpha = 0.6f),
        focusedSupportingTextColor = palette.textMuted,
        unfocusedSupportingTextColor = palette.textMuted,
        disabledSupportingTextColor = palette.textMuted.copy(alpha = 0.6f),
        errorSupportingTextColor = palette.danger
    )
}

@Composable
fun launcherCheckboxColors(): CheckboxColors {
    val palette = LocalLauncherPalette.current
    return CheckboxDefaults.colors(
        checkedColor = palette.primary,
        uncheckedColor = palette.borderStrong,
        checkmarkColor = palette.onPrimary,
        disabledCheckedColor = palette.primary.copy(alpha = 0.45f),
        disabledUncheckedColor = palette.borderSubtle,
        disabledIndeterminateColor = palette.primary.copy(alpha = 0.45f)
    )
}

/**
 * Bounded compact icon button for controls smaller than 44dp, avoiding Material 3 IconButton's
 * 48dp minimum-touch-target layout inflation and forced circular inner ripple clipping.
 */
@Composable
fun CompactIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
