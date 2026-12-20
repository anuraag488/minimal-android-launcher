package com.anu.launcher.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WidgetOptionsOverlay(
    title: String,
    spanSubtitle: String,
    anchorRect: Rect?,
    touchPosition: Offset? = null,
    headerIconRes: Int = R.drawable.ic_widgets,
    isZeroPadding: Boolean? = null,
    onDismiss: () -> Unit,
    openAppLabel: String? = null,
    onOpenApp: (() -> Unit)? = null,
    onResizeAndMove: () -> Unit,
    onCustomizeHubWidget: (() -> Unit)? = null,
    onWidgetSettings: (() -> Unit)? = null,
    widgetSettingsLabel: String = "Widget settings",
    onManageQuickContainers: (() -> Unit)? = null,
    onNotificationHistory: (() -> Unit)? = null,
    isWeatherCalendarVisible: Boolean = true,
    toggleSecondaryLabel: String? = null,
    toggleSecondaryIconRes: Int? = null,
    onToggleWeatherCalendarInSmartHub: (() -> Unit)? = null,
    onTogglePadding: (() -> Unit)? = null,
    onMoveToFolder: (() -> Unit)? = null,
    onRestoreWidget: (() -> Unit)? = null,
    editContainerLabel: String? = null,
    onEditContainer: (() -> Unit)? = null,
    removeContainerLabel: String? = null,
    onRemoveContainer: (() -> Unit)? = null,
    onPageOptions: (() -> Unit)? = null,
    onRemove: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val popupShape = MaterialTheme.shapes.large
    val launcherIconShape = LocalLauncherIconShape.current
    val headerIconShape = remember(launcherIconShape) { iconComposeShape(launcherIconShape) }
    val scrollState = rememberScrollState()

    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = false,
        touchPosition = touchPosition,
        maxPopupWidth = 288.dp,
        maxPopupHeightFraction = 0.96f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier.fillMaxWidth(),
            shape = popupShape,
            color = Color.Transparent,
            shadowElevation = if (palette.isTransparentTheme) 0.dp else 16.dp
        ) {
            Column(
                modifier = Modifier
                    .wallpaperBlurBackdrop(shape = popupShape, ignoreParentBlur = true)
                    .frostedGlassSurface(
                        palette = palette,
                        shape = popupShape,
                        surfaceColor = palette.dialogSurface,
                        borderWidth = 1.dp,
                        elevatedSheen = true
                    )
                    .verticalScroll(scrollState, enabled = scrollState.maxValue > 0)
                    .padding(14.dp)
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

                ActionMenuRow(
                    iconRes = R.drawable.ic_resize,
                    label = "Resize & move",
                    tint = palette.primary
                ) {
                    onDismiss()
                    onResizeAndMove()
                }

                if (onEditContainer != null && !editContainerLabel.isNullOrBlank()) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_edit,
                        label = editContainerLabel,
                        tint = palette.primary
                    ) {
                        onDismiss()
                        onEditContainer()
                    }
                }

                if (onCustomizeHubWidget != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_edit,
                        label = "Customize this widget",
                        tint = palette.primary
                    ) {
                        onDismiss()
                        onCustomizeHubWidget()
                    }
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

                if (onManageQuickContainers != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_apps,
                        label = "Quick item containers",
                        tint = palette.primary
                    ) {
                        onDismiss()
                        onManageQuickContainers()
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

                if (onToggleWeatherCalendarInSmartHub != null) {
                    ActionMenuRow(
                        iconRes = toggleSecondaryIconRes ?: if (isWeatherCalendarVisible) R.drawable.ic_visibility_off else R.drawable.ic_weather,
                        label = toggleSecondaryLabel ?: if (isWeatherCalendarVisible) "Hide Weather & Calendar card" else "Show Weather & Calendar card"
                    ) {
                        onDismiss()
                        onToggleWeatherCalendarInSmartHub()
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

                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                if (onRemoveContainer != null && !removeContainerLabel.isNullOrBlank()) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_close,
                        label = removeContainerLabel,
                        tint = palette.warning,
                        requireDoubleConfirm = true,
                        confirmLabel = "Tap again to remove"
                    ) {
                        onDismiss()
                        onRemoveContainer()
                    }
                }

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
}
