package com.anu.launcher.feature.home

import android.appwidget.AppWidgetManager
import com.anu.launcher.core.ui.CompactIconButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.core.ui.LauncherCenteredDialog
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.LauncherAppWidgetHost
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.IntSize

@Composable
fun PopupWidgetDialog(
    shortcut: PinnedShortcut,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    openAppLabel: String? = null,
    onOpenApp: (() -> Unit)? = null,
    onWidgetSettings: (() -> Unit)? = null,
    onRestoreWidget: (() -> Unit)? = null,
    onAdjustHeightDp: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val packageRefreshEpoch = LocalWidgetRefreshState.current.packageRefreshEpoch
    val providerInfo = remember(shortcut.popupWidgetId, packageRefreshEpoch) {
        if (shortcut.popupWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) null
        else appWidgetManager.getAppWidgetInfo(shortcut.popupWidgetId)
    }
    val safeHeightDp = shortcut.popupWidgetHeightDp.coerceIn(
        LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
        LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
    )
    val windowHeightDp = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.height.toDp()
    }
    val maxDialogHeight = (windowHeightDp * 0.85f).coerceIn(240.dp, 680.dp)

    LauncherCenteredDialog(
        onDismiss = onDismiss,
        maxWidth = 520.dp,
        maxHeight = maxDialogHeight,
        widthFraction = 0.92f,
        outerHorizontalPadding = 0.dp,
        outerVerticalPadding = 0.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        shadowElevation = 20.dp
    ) {
        val palette = LocalLauncherPalette.current
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_widgets),
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = shortcut.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.extraSmall)
                                    .clickable { onAdjustHeightDp(safeHeightDp - 40) }
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "H-",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.extraSmall)
                                    .clickable { onAdjustHeightDp(safeHeightDp + 40) }
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "H+",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textSecondary
                                )
                            }
                            if (providerInfo?.configure != null && onWidgetSettings != null) {
                                CompactIconButton(
                                    onClick = {
                                        onDismiss()
                                        onWidgetSettings()
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_settings),
                                        contentDescription = "Widget settings",
                                        tint = palette.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            if (onOpenApp != null) {
                                CompactIconButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenApp()
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_apps),
                                        contentDescription = openAppLabel ?: "Open app",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            CompactIconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = "Close popup widget",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = palette.divider)
                    Spacer(modifier = Modifier.height(8.dp))

                    if (providerInfo == null) {
                        val canRestore = !shortcut.popupWidgetProvider.isNullOrBlank() && onRestoreWidget != null
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(palette.cardSurfaceSubtle)
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (canRestore) "Widget needs to be restored" else "Widget is unavailable",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                            if (canRestore) {
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(
                                    onClick = {
                                        onDismiss()
                                        onRestoreWidget.invoke()
                                    }
                                ) {
                                    Text(
                                        text = "Restore widget",
                                        color = palette.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    } else {
                        val popupDensity = LocalDensity.current
                        val popupScreenCfg = LocalConfiguration.current
                        var popupHostSizePx by remember(shortcut.id) { mutableStateOf(IntSize.Zero) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(safeHeightDp.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .onSizeChanged { if (it != popupHostSizePx) popupHostSizePx = it }
                        ) {
                            val hostW = if (popupHostSizePx.width > 0) {
                                with(popupDensity) { popupHostSizePx.width.toDp().value }
                            } else {
                                (popupScreenCfg.screenWidthDp - 48).coerceIn(140, 480).toFloat()
                            }
                            val hostH = if (popupHostSizePx.height > 0) {
                                with(popupDensity) { popupHostSizePx.height.toDp().value }
                            } else {
                                safeHeightDp.toFloat()
                            }
                            AppWidgetHostContent(
                                appWidgetId = shortcut.popupWidgetId,
                                providerInfo = providerInfo,
                                appWidgetHost = appWidgetHost,
                                widthDp = hostW.coerceAtLeast(140f),
                                heightDp = hostH.coerceAtLeast(100f),
                                isDark = palette.isDark,
                                suppressLongPress = { true },
                                onLongPress = {}
                            )
                        }
                    }
    }
}
