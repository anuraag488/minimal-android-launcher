package com.anu.launcher.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.PillShape
import kotlin.math.roundToInt

/**
 * Total Launcher-style floating precision toolbar shown while resizing/editing any Home item
 * (widget, built-in widget, folder, app icon, shortcut, or contact).
 * Automatically docks at the top when the active item sits near the bottom half of the screen.
 */
@Composable
internal fun BoxScope.FreeformEditToolbar(
    bounds: FreeformBounds,
    snapStepDp: Int,
    dockAtTop: Boolean,
    canBringToFront: Boolean,
    canSendToBack: Boolean,
    onNudge: (dxDp: Float, dyDp: Float, dwDp: Float, dhDp: Float) -> Unit,
    onCycleSnapDp: () -> Unit,
    onBringToFront: () -> Unit,
    onSendToBack: () -> Unit,
    onDone: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val step = snapStepDp.toFloat().coerceAtLeast(1f)
    val xPct = (bounds.xFrac * 100f).roundToInt().coerceIn(0, 100)
    val yInt = bounds.yDp.roundToInt().coerceAtLeast(0)
    val sizeSummary = FreeformConfig.formatBoundsSummary(bounds)

    fun tapNudge(dx: Float = 0f, dy: Float = 0f, dw: Float = 0f, dh: Float = 0f) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onNudge(dx, dy, dw, dh)
    }

    val containerModifier = if (dockAtTop) {
        Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    } else {
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    }

    val barShape = RoundedCornerShape(18.dp)
    Surface(
        modifier = containerModifier.fillMaxWidth(),
        shape = barShape,
        color = palette.dialogSurface.copy(alpha = 0.96f),
        shadowElevation = if (palette.isTransparentTheme) 0.dp else 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.borderSubtle, barShape)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "X ${xPct}% • Y ${yInt}dp • $sizeSummary",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(palette.pillBackground)
                            .border(0.75.dp, palette.borderSubtle, PillShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCycleSnapDp()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Snap ${snapStepDp}dp",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.primary
                        )
                    }

                    if (canBringToFront) {
                        ToolbarIconBtn(
                            iconRes = R.drawable.ic_arrow_up,
                            contentDescription = "Bring to front",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBringToFront()
                            }
                        )
                    }
                    if (canSendToBack) {
                        ToolbarIconBtn(
                            iconRes = R.drawable.ic_arrow_down,
                            contentDescription = "Send to back",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSendToBack()
                            }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(palette.primary)
                            .clickable(onClick = onDone)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = "Done editing",
                            tint = palette.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onPrimary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                NudgeChip("←") { tapNudge(dx = -step) }
                NudgeChip("↑") { tapNudge(dy = -step) }
                NudgeChip("↓") { tapNudge(dy = step) }
                NudgeChip("→") { tapNudge(dx = step) }
                Spacer(modifier = Modifier.width(4.dp))
                NudgeChip("W−") { tapNudge(dw = -step) }
                NudgeChip("W+") { tapNudge(dw = step) }
                NudgeChip("H−") { tapNudge(dh = -step) }
                NudgeChip("H+") { tapNudge(dh = step) }
            }
        }
    }
}

@Composable
private fun ToolbarIconBtn(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(PillShape)
            .background(palette.cardSurfaceElevated)
            .border(0.75.dp, palette.borderSubtle, PillShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = palette.textPrimary,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun NudgeChip(
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardSurfaceElevated)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
    }
}
