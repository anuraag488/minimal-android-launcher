package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.ActionMenuRow
import com.anu.launcher.core.ui.AnchoredFrostedPopupCard
import com.anu.launcher.core.ui.SettingsSegmentedOptionRow
import com.anu.launcher.core.ui.iconComposeShape

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.HomeItemPinMode
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherIconShape

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WidgetOptionsOverlay(
    title: String,
    spanSubtitle: String,
    anchorRect: Rect?,
    touchPosition: Offset? = null,
    headerIconRes: Int = R.drawable.ic_widgets,
    isZeroPadding: Boolean? = null,
    pinMode: HomeItemPinMode? = null,
    onSelectPinMode: ((HomeItemPinMode) -> Unit)? = null,
    onDismiss: () -> Unit,
    openAppLabel: String? = null,
    onOpenApp: (() -> Unit)? = null,
    onResizeAndMove: (() -> Unit)? = null,
    onPositionAndSize: (() -> Unit)? = null,
    onBringToFront: (() -> Unit)? = null,
    onSendToBack: (() -> Unit)? = null,
    onWidgetSettings: (() -> Unit)? = null,
    widgetSettingsLabel: String = "Widget settings",
    onNotificationHistory: (() -> Unit)? = null,
    toggleSecondaryLabel: String? = null,
    toggleSecondaryIconRes: Int? = null,
    onToggleSecondaryAction: (() -> Unit)? = null,
    onTogglePadding: (() -> Unit)? = null,
    onMoveToFolder: (() -> Unit)? = null,
    onRestoreWidget: (() -> Unit)? = null,
    onPageOptions: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val launcherIconShape = LocalLauncherIconShape.current
    val headerIconShape = remember(launcherIconShape) { iconComposeShape(launcherIconShape) }

    AnchoredFrostedPopupCard(
        anchorRect = anchorRect,
        isPointerStillDown = false,
        touchPosition = touchPosition,
        maxPopupWidth = 288.dp,
        contentPadding = 14.dp,
        onDismiss = onDismiss
    ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(headerIconShape)
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(headerIconRes),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = spanSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.divider)
                Spacer(modifier = Modifier.height(4.dp))

                if (onOpenApp != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_apps,
                        label = openAppLabel ?: "Open app",
                        tint = palette.textPrimary
                    ) {
                        onDismiss()
                        onOpenApp()
                    }
                }

                if (onResizeAndMove != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_resize,
                        label = "Resize & move",
                        tint = palette.primary
                    ) {
                        onDismiss()
                        onResizeAndMove()
                    }
                }

                if (onPositionAndSize != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_edit,
                        label = "Position & size (X, Y, W, H)",
                        tint = palette.primary
                    ) {
                        onDismiss()
                        onPositionAndSize()
                    }
                }

                if (onBringToFront != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_arrow_up,
                        label = "Bring to front"
                    ) {
                        onDismiss()
                        onBringToFront()
                    }
                }

                if (onSendToBack != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_arrow_down,
                        label = "Send to back"
                    ) {
                        onDismiss()
                        onSendToBack()
                    }
                }

                if (pinMode != null && onSelectPinMode != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pin",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingsSegmentedOptionRow(
                        options = HomeItemPinMode.entries,
                        selected = pinMode,
                        labelOf = { it.label },
                        onSelect = { next ->
                            onSelectPinMode(next)
                            onDismiss()
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (onRestoreWidget != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_refresh,
                        label = "Restore widget",
                        tint = palette.primary
                    ) {
                        onDismiss()
                        onRestoreWidget()
                    }
                }

                if (onWidgetSettings != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_settings,
                        label = widgetSettingsLabel
                    ) {
                        onDismiss()
                        onWidgetSettings()
                    }
                }

                if (onNotificationHistory != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_history,
                        label = "Notification history"
                    ) {
                        onDismiss()
                        onNotificationHistory()
                    }
                }

                if (onToggleSecondaryAction != null && !toggleSecondaryLabel.isNullOrBlank()) {
                    ActionMenuRow(
                        iconRes = toggleSecondaryIconRes ?: R.drawable.ic_visibility,
                        label = toggleSecondaryLabel
                    ) {
                        onDismiss()
                        onToggleSecondaryAction()
                    }
                }

                if (onTogglePadding != null && isZeroPadding != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_resize,
                        label = if (isZeroPadding) "Restore widget padding" else "Remove widget padding (0dp)"
                    ) {
                        onDismiss()
                        onTogglePadding()
                    }
                }

                if (onMoveToFolder != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_drive_file_move,
                        label = "Move into folder"
                    ) {
                        onDismiss()
                        onMoveToFolder()
                    }
                }

                if (onPageOptions != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_home,
                        label = "Page options"
                    ) {
                        onDismiss()
                        onPageOptions()
                    }
                }

                if (onRemove != null) {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                if (onRemove != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = "Remove widget",
                        tint = palette.danger,
                        requireDoubleConfirm = true,
                        confirmLabel = "Tap again to remove"
                    ) {
                        onDismiss()
                        onRemove()
                    }
                }
    }
}


