package com.anu.launcher.feature.home

import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.anu.launcher.R
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import com.anu.launcher.widget.LauncherAppWidgetHost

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
    val basePalette = LocalLauncherPalette.current
    val menuOverride = LocalSurfaceColorOverrides.current.menusAndSheets
    val palette = remember(basePalette, menuOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuOverride)
    }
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
    val cardShape = menuOverride.cornerRadiusDp?.let {
        androidx.compose.foundation.shape.RoundedCornerShape(it.coerceIn(0, 32).dp)
    } ?: MaterialTheme.shapes.extraLarge

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .systemBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 520.dp)
                    .heightIn(max = maxDialogHeight)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = cardShape,
                color = Color.Transparent,
                shadowElevation = if (palette.isTransparentTheme) 0.dp else 20.dp
            ) {
                ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wallpaperBlurBackdrop(shape = cardShape, ignoreParentBlur = true)
                        .frostedGlassSurface(
                            palette = palette,
                            shape = cardShape,
                            surfaceColor = palette.dialogSurface,
                            borderWidth = 1.dp,
                            elevatedSheen = true
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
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
                                IconButton(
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
                                IconButton(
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
                            IconButton(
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
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(safeHeightDp.dp)
                                .clip(MaterialTheme.shapes.medium)
                        ) {
                            AppWidgetHostContent(
                                appWidgetId = shortcut.popupWidgetId,
                                providerInfo = providerInfo,
                                appWidgetHost = appWidgetHost,
                                widthDp = maxWidth.value.coerceAtLeast(140f),
                                heightDp = maxHeight.value.coerceAtLeast(100f),
                                isDark = palette.isDark,
                                suppressLongPress = { true },
                                onLongPress = {}
                            )
                        }
                    }
                }
                }
                }
            }
        }
    }
}
