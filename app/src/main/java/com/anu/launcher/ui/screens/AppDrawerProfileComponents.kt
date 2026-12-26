package com.anu.launcher.ui.screens

import com.anu.launcher.ui.components.rememberLauncherIconShape

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DeviceProfileInfo
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.components.AppIconImage
import com.anu.launcher.ui.components.GridTileLabel
import com.anu.launcher.ui.theme.LocalLauncherPalette

val LocalDeviceProfiles = compositionLocalOf<List<DeviceProfileInfo>> { emptyList() }
val LocalOnToggleProfileQuietMode = compositionLocalOf<((Long, Boolean) -> Unit)?> { null }
val LocalOnOpenPrivateSpaceSettings = compositionLocalOf<(() -> Unit)?> { null }
val LocalOnLongPressProfileApp = compositionLocalOf<((AppInfo) -> Unit)?> { null }

internal enum class DrawerProfileTab {
    PERSONAL,
    WORK
}

@Composable
internal fun DrawerProfileTabBar(
    selectedTab: DrawerProfileTab,
    workAppsCount: Int,
    workProfile: DeviceProfileInfo?,
    onSelectTab: (DrawerProfileTab) -> Unit,
    onToggleWorkQuietMode: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val isWorkPaused = workProfile?.isQuietMode == true
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.medium)
                .background(palette.cardSurfaceSubtle)
                .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val tabShape = MaterialTheme.shapes.small
            val personalSelected = selectedTab == DrawerProfileTab.PERSONAL
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(tabShape)
                    .background(if (personalSelected) palette.primaryContainer else palette.cardSurfaceSubtle.copy(alpha = 0f))
                    .clickable { onSelectTab(DrawerProfileTab.PERSONAL) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_person),
                    contentDescription = null,
                    tint = if (personalSelected) palette.onPrimaryContainer else palette.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Personal",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (personalSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (personalSelected) palette.onPrimaryContainer else palette.textSecondary,
                    maxLines = 1
                )
            }

            val workSelected = selectedTab == DrawerProfileTab.WORK
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(tabShape)
                    .background(if (workSelected) palette.primaryContainer else palette.cardSurfaceSubtle.copy(alpha = 0f))
                    .clickable { onSelectTab(DrawerProfileTab.WORK) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_cat_work),
                    contentDescription = null,
                    tint = if (workSelected) palette.onPrimaryContainer else palette.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isWorkPaused -> "Work (Paused)"
                        workAppsCount > 0 -> "Work ($workAppsCount)"
                        else -> "Work"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (workSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (workSelected) palette.onPrimaryContainer else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (workProfile != null && onToggleWorkQuietMode != null && selectedTab == DrawerProfileTab.WORK) {
            val quietBtnShape = MaterialTheme.shapes.small
            Row(
                modifier = Modifier
                    .clip(quietBtnShape)
                    .background(if (isWorkPaused) palette.primaryContainer else palette.cardSurfaceSubtle)
                    .border(
                        width = 0.75.dp,
                        color = if (isWorkPaused) palette.primary else palette.borderSubtle,
                        shape = quietBtnShape
                    )
                    .clickable { onToggleWorkQuietMode(!isWorkPaused) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(if (isWorkPaused) R.drawable.ic_media_play else R.drawable.ic_media_pause),
                    contentDescription = if (isWorkPaused) "Resume Work apps" else "Pause Work apps",
                    tint = if (isWorkPaused) palette.onPrimaryContainer else palette.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isWorkPaused) "Resume" else "Pause",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isWorkPaused) palette.onPrimaryContainer else palette.textSecondary
                )
            }
        }
    }
}

@Composable
internal fun WorkProfilePausedBanner(
    onResumeWorkProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_cat_work),
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Work apps are paused",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(
                text = "Work notifications and background apps are off",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(palette.primaryContainer)
                .border(1.dp, palette.primary.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                .clickable(onClick = onResumeWorkProfile)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Turn on",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.onPrimaryContainer
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PrivateSpaceDrawerCard(
    profile: DeviceProfileInfo,
    privateApps: List<AppInfo>,
    columns: Int,
    iconShape: IconShapeOption,
    onToggleLock: (lock: Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLongPressApp: ((AppInfo) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val isLocked = profile.isQuietMode
    val safeCols = columns.coerceIn(3, 6)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp)
            .clip(MaterialTheme.shapes.large)
            .background(palette.cardSurfaceSubtle)
            .border(
                width = if (isLocked) 0.75.dp else 1.dp,
                color = if (isLocked) palette.borderSubtle else palette.primary.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.large
            )
            .then(
                if (isLocked) Modifier.clickable { onToggleLock(false) } else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(rememberLauncherIconShape())
                    .background(if (isLocked) palette.cardSurfaceElevated else palette.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(if (isLocked) R.drawable.ic_lock else R.drawable.ic_cat_shield),
                    contentDescription = "Private Space",
                    tint = if (isLocked) palette.primary else palette.onPrimaryContainer,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isLocked) "Private Space" else "Private Space (${privateApps.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isLocked) "Locked • Tap to unlock" else "Unlocked • Apps stay separate from Personal",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isLocked) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = "Private Space settings",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.primaryContainer)
                    .border(0.75.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    .clickable { onToggleLock(!isLocked) }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isLocked) "Unlock" else "Lock",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onPrimaryContainer
                )
            }
        }

        if (!isLocked) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))
            if (privateApps.isEmpty()) {
                Text(
                    text = "No apps installed in Private Space yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            } else {
                val rows = remember(privateApps, safeCols) { privateApps.chunked(safeCols) }
                val tileShape = MaterialTheme.shapes.small
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowApps ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowApps.forEach { app ->
                                key(app.key) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(tileShape)
                                            .combinedClickable(
                                                onClick = { onLaunchApp(app) },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onLongPressApp?.invoke(app)
                                                }
                                            )
                                            .padding(vertical = 4.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        AppIconImage(
                                            app = app,
                                            size = 44.dp,
                                            iconShape = iconShape,
                                            showNotificationBadge = false
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        GridTileLabel(
                                            text = app.label,
                                            onWallpaper = false
                                        )
                                    }
                                }
                            }
                            repeat(safeCols - rowApps.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
