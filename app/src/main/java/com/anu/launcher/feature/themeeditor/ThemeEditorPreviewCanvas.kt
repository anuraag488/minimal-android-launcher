package com.anu.launcher.feature.themeeditor

import com.anu.launcher.ui.theme.PillShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.resolveSurfaceCornerRadiusDp
import com.anu.launcher.ui.theme.withSurfaceOverride
import kotlin.math.roundToInt

internal enum class PreviewScene(val label: String) {
    HOME("Home"),
    OVERLAYS("Overlays")
}

@Composable
internal fun ThemeEditorHomePreviewCanvas(
    homePalette: LauncherPalette,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    cornerRadiusDp: Int,
    showWidgetBorders: Boolean,
    wallpaperThumbnail: ImageBitmap?,
    scene: PreviewScene,
    onSelectScene: (PreviewScene) -> Unit,
    focusedSurface: LauncherSurfaceTarget?,
    canCompare: Boolean,
    isComparing: Boolean,
    onComparingChange: (Boolean) -> Unit,
    onTapSurface: (LauncherSurfaceTarget) -> Unit
) {
    val latestOnComparingChange by rememberUpdatedState(onComparingChange)
    fun previewShapeFor(target: LauncherSurfaceTarget): RoundedCornerShape {
        val r = resolveSurfaceCornerRadiusDp(target, cornerRadiusDp, surfaceOverrides).coerceIn(0, 24)
        return RoundedCornerShape(r.dp)
    }
    fun previewBorderWidthFor(target: LauncherSurfaceTarget, defaultDp: Float): Dp {
        val ov = surfaceOverrides.forTarget(target)
        return when {
            ov.borderOpacityPercent == 0 -> 0.dp
            ov.border != null || (ov.borderOpacityPercent ?: 0) > 0 -> maxOf(defaultDp, 1f).dp
            else -> defaultDp.dp
        }
    }
    val wcShape = remember(cornerRadiusDp, surfaceOverrides.weatherCalendar.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.WEATHER_CALENDAR) }
    val folderShape = remember(cornerRadiusDp, surfaceOverrides.folder.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.FOLDER) }
    val notifRadiusDp = resolveSurfaceCornerRadiusDp(LauncherSurfaceTarget.NOTIFICATIONS, cornerRadiusDp, surfaceOverrides).coerceIn(0, 24)
    val notifShape = remember(notifRadiusDp) { RoundedCornerShape(notifRadiusDp.dp) }
    val innerRadius = (notifRadiusDp * 0.72f).roundToInt().coerceIn(0, 16).dp
    val innerShape = remember(innerRadius) { RoundedCornerShape(innerRadius) }
    val itemsShape = remember(cornerRadiusDp, surfaceOverrides.itemsWidget.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.ITEMS_WIDGET) }
    val drawerShape = remember(cornerRadiusDp, surfaceOverrides.appDrawer.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.APP_DRAWER) }
    val dockShape = remember(cornerRadiusDp, surfaceOverrides.dock.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.DOCK) }
    val menuShape = remember(cornerRadiusDp, surfaceOverrides.menusAndSheets.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.MENUS_AND_SHEETS) }
    val azShape = remember(cornerRadiusDp, surfaceOverrides.azPad.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.AZ_PAD) }
    val pagesShape = remember(cornerRadiusDp, surfaceOverrides.pagesOverview.cornerRadiusDp) { previewShapeFor(LauncherSurfaceTarget.PAGES_OVERVIEW) }
    val outerFrameShape = remember { RoundedCornerShape(18.dp) }
    val pillShape = remember { PillShape }

    val wcPal = remember(homePalette, surfaceOverrides.weatherCalendar) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.WEATHER_CALENDAR, surfaceOverrides.weatherCalendar)
    }
    val notifPal = remember(homePalette, surfaceOverrides.notifications) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.NOTIFICATIONS, surfaceOverrides.notifications)
    }
    val folderPal = remember(homePalette, surfaceOverrides.folder) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.FOLDER, surfaceOverrides.folder)
    }
    val itemsPal = remember(homePalette, surfaceOverrides.itemsWidget) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.ITEMS_WIDGET, surfaceOverrides.itemsWidget)
    }
    val drawerPal = remember(homePalette, surfaceOverrides.appDrawer) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.APP_DRAWER, surfaceOverrides.appDrawer)
    }
    val dockPal = remember(homePalette, surfaceOverrides.dock) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.DOCK, surfaceOverrides.dock)
    }
    val menuPal = remember(homePalette, surfaceOverrides.menusAndSheets) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, surfaceOverrides.menusAndSheets)
    }
    val azPal = remember(homePalette, surfaceOverrides.azPad) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.AZ_PAD, surfaceOverrides.azPad)
    }
    val pagesPal = remember(homePalette, surfaceOverrides.pagesOverview) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.PAGES_OVERVIEW, surfaceOverrides.pagesOverview)
    }

    val wallpaperBrush = remember(homePalette.extractedWallpaperColors, homePalette.dialogSurface, homePalette.primary, homePalette.secondary, homePalette.tertiary) {
        val c1 = homePalette.extractedWallpaperColors.getOrNull(0) ?: homePalette.primary
        val c2 = homePalette.extractedWallpaperColors.getOrNull(1) ?: homePalette.secondary
        val c3 = homePalette.extractedWallpaperColors.getOrNull(2) ?: homePalette.tertiary
        val base = homePalette.dialogSurface.copy(alpha = 1f)
        Brush.linearGradient(
            colors = listOf(
                ColorMath.mixOklab(base, c1, 0.44f),
                ColorMath.mixOklab(base, c2, 0.38f),
                ColorMath.mixOklab(base, c3, 0.34f)
            )
        )
    }

    fun Modifier.focusRing(target: LauncherSurfaceTarget, shape: RoundedCornerShape): Modifier =
        if (!isComparing && focusedSurface == target) {
            this.border(1.75.dp, homePalette.primary, shape)
        } else {
            this
        }

    CompositionLocalProvider(
        LocalLauncherPalette provides homePalette,
        LocalSurfaceColorOverrides provides surfaceOverrides
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(outerFrameShape)
                .background(wallpaperBrush)
                .border(0.75.dp, homePalette.borderSubtle, outerFrameShape)
        ) {
            if (wallpaperThumbnail != null) {
                Image(
                    bitmap = wallpaperThumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Preview control strip: Home / Overlays switcher + Tap hint + Hold-to-Compare
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PreviewScene.entries.forEach { option ->
                            val selected = scene == option
                            val bg = if (selected) {
                                homePalette.primary
                            } else {
                                homePalette.dialogSurface.copy(alpha = 0.72f)
                            }
                            val fg = if (selected) homePalette.onPrimary else homePalette.textPrimary
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(bg)
                                    .clickable { onSelectScene(option) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = fg
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isComparing) {
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(homePalette.primaryContainer)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Default",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = homePalette.onPrimaryContainer
                                )
                            }
                        }
                        if (canCompare) {
                            Row(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(homePalette.dialogSurface.copy(alpha = 0.78f))
                                    .border(0.75.dp, homePalette.borderSubtle, pillShape)
                                    .semantics(mergeDescendants = true) {
                                        role = Role.Button
                                        contentDescription = if (isComparing) {
                                            "Showing original theme. Tap to return to edited theme."
                                        } else {
                                            "Hold or tap to compare original theme"
                                        }
                                        onClick {
                                            onComparingChange(!isComparing)
                                            true
                                        }
                                    }
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                latestOnComparingChange(true)
                                                try {
                                                    tryAwaitRelease()
                                                } finally {
                                                    latestOnComparingChange(false)
                                                }
                                            }
                                        )
                                    }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    painter = painterResource(if (isComparing) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                    contentDescription = null,
                                    tint = homePalette.textPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Compare",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = homePalette.textPrimary
                                )
                            }
                        }
                    }
                }

                if (scene == PreviewScene.HOME) {
                    // Row 1: Weather & Calendar + Folder
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProvideSurfaceTextScale(LauncherSurfaceTarget.WEATHER_CALENDAR) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .frostedGlassSurface(
                                        palette = wcPal,
                                        shape = wcShape,
                                        surfaceColor = wcPal.cardSurfaceSubtle,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.WEATHER_CALENDAR, if (showWidgetBorders) 0.75f else 0f),
                                        elevatedSheen = false
                                    )
                                    .focusRing(LauncherSurfaceTarget.WEATHER_CALENDAR, wcShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.WEATHER_CALENDAR) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_weather),
                                    contentDescription = null,
                                    tint = wcPal.tertiary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "24° • Sunny",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = wcPal.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Feels 25° • 3:00 PM",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = wcPal.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        ProvideSurfaceTextScale(LauncherSurfaceTarget.FOLDER) {
                            Row(
                                modifier = Modifier
                                    .frostedGlassSurface(
                                        palette = folderPal,
                                        shape = folderShape,
                                        surfaceColor = folderPal.dialogSurface,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.FOLDER, 0.75f),
                                        elevatedSheen = true
                                    )
                                    .focusRing(LauncherSurfaceTarget.FOLDER, folderShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.FOLDER) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_folder),
                                    contentDescription = null,
                                    tint = folderPal.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Column {
                                    Text(
                                        text = "Folder",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = folderPal.textPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Apps",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = folderPal.textMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Row 2: Notifications Widget Preview
                    ProvideSurfaceTextScale(LauncherSurfaceTarget.NOTIFICATIONS) {
                        val outerNotifBg = if (
                            notifPal.isTransparentTheme &&
                            surfaceOverrides.notifications.background == null &&
                            surfaceOverrides.notifications.backgroundOpacityPercent == null
                        ) {
                            notifPal.cardSurfaceSubtle
                        } else {
                            notifPal.cardSurface
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .frostedGlassSurface(
                                    palette = notifPal,
                                    shape = notifShape,
                                    surfaceColor = outerNotifBg,
                                    borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.NOTIFICATIONS, if (showWidgetBorders) 1f else 0f),
                                    elevatedSheen = false
                                )
                                .focusRing(LauncherSurfaceTarget.NOTIFICATIONS, notifShape)
                                .clickable { onTapSurface(LauncherSurfaceTarget.NOTIFICATIONS) }
                                .padding(7.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(innerShape)
                                    .background(notifPal.cardSurfaceElevated)
                                    .border(0.75.dp, notifPal.borderSubtle, innerShape)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(notifPal.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_notifications),
                                        contentDescription = null,
                                        tint = notifPal.onPrimaryContainer,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Notifications",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = notifPal.textPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Secondary body & muted timestamp",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = notifPal.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(pillShape)
                                        .background(notifPal.primary)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Reply",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = notifPal.onPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Row 3: Items Widget + Home Wallpaper Icon Label
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProvideSurfaceTextScale(LauncherSurfaceTarget.ITEMS_WIDGET) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .frostedGlassSurface(
                                        palette = itemsPal,
                                        shape = itemsShape,
                                        surfaceColor = itemsPal.cardSurfaceSubtle,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.ITEMS_WIDGET, if (showWidgetBorders) 0.75f else 0f),
                                        elevatedSheen = false
                                    )
                                    .focusRing(LauncherSurfaceTarget.ITEMS_WIDGET, itemsShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.ITEMS_WIDGET) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_star),
                                    contentDescription = null,
                                    tint = itemsPal.textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Items Widget",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = itemsPal.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "• Pinned",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = itemsPal.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Sample Home wallpaper icon label (previews homeTextPrimary & homeTextOpacityPercent)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(homePalette.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_home),
                                    contentDescription = null,
                                    tint = homePalette.onPrimaryContainer,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            Text(
                                text = "Home Label",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    shadow = Shadow(
                                        color = homePalette.homeTextShadow,
                                        offset = Offset(0f, 1.5f),
                                        blurRadius = 3f
                                    )
                                ),
                                fontWeight = FontWeight.Medium,
                                color = homePalette.homeTextPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    // Row 4: App Drawer + Dock Preview
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProvideSurfaceTextScale(LauncherSurfaceTarget.APP_DRAWER) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .frostedGlassSurface(
                                        palette = drawerPal,
                                        shape = drawerShape,
                                        surfaceColor = drawerPal.drawerBackground,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.APP_DRAWER, 0.75f),
                                        elevatedSheen = false
                                    )
                                    .focusRing(LauncherSurfaceTarget.APP_DRAWER, drawerShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.APP_DRAWER) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_search),
                                    contentDescription = null,
                                    tint = drawerPal.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "App Drawer",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = drawerPal.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Search…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = drawerPal.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        ProvideSurfaceTextScale(LauncherSurfaceTarget.DOCK) {
                            val dockBg = if (
                                dockPal.isTransparentTheme &&
                                surfaceOverrides.dock.background == null &&
                                surfaceOverrides.dock.backgroundOpacityPercent == null
                            ) {
                                dockPal.cardSurfaceSubtle
                            } else {
                                dockPal.cardSurface
                            }
                            Row(
                                modifier = Modifier
                                    .frostedGlassSurface(
                                        palette = dockPal,
                                        shape = dockShape,
                                        surfaceColor = dockBg,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.DOCK, if (showWidgetBorders) 1f else 0f),
                                        elevatedSheen = false
                                    )
                                    .focusRing(LauncherSurfaceTarget.DOCK, dockShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.DOCK) }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(R.drawable.ic_apps, R.drawable.ic_search, R.drawable.ic_settings).forEachIndexed { idx, iconRes ->
                                    Box(
                                        modifier = Modifier
                                            .size(21.dp)
                                            .clip(CircleShape)
                                            .background(if (idx == 0) dockPal.primaryContainer else dockPal.cardSurfaceSubtle)
                                            .border(0.75.dp, dockPal.borderSubtle, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(iconRes),
                                            contentDescription = null,
                                            tint = if (idx == 0) dockPal.onPrimaryContainer else dockPal.textPrimary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // OVERLAYS SCENE: Menus & Sheets + A-Z Pad + Pages Overview + Key Role Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Menus & Sheets preview
                        ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .frostedGlassSurface(
                                        palette = menuPal,
                                        shape = menuShape,
                                        surfaceColor = menuPal.dialogSurface,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.MENUS_AND_SHEETS, 0.75f),
                                        elevatedSheen = true
                                    )
                                    .focusRing(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.MENUS_AND_SHEETS) }
                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_more_vert),
                                        contentDescription = null,
                                        tint = menuPal.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Menus & Sheets",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = menuPal.textPrimary,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = "Edit • Pin • Settings",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = menuPal.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // A-Z Quick Pad preview
                        ProvideSurfaceTextScale(LauncherSurfaceTarget.AZ_PAD) {
                            Column(
                                modifier = Modifier
                                    .frostedGlassSurface(
                                        palette = azPal,
                                        shape = azShape,
                                        surfaceColor = azPal.dialogSurface,
                                        borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.AZ_PAD, 0.75f),
                                        elevatedSheen = true
                                    )
                                    .focusRing(LauncherSurfaceTarget.AZ_PAD, azShape)
                                    .clickable { onTapSurface(LauncherSurfaceTarget.AZ_PAD) }
                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "A–Z Pad",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = azPal.textPrimary,
                                    maxLines = 1
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("A", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = azPal.primary)
                                    Text("B", style = MaterialTheme.typography.labelSmall, color = azPal.textPrimary)
                                    Text("C", style = MaterialTheme.typography.labelSmall, color = azPal.textMuted)
                                }
                            }
                        }
                    }

                    // Pages Overview preview
                    ProvideSurfaceTextScale(LauncherSurfaceTarget.PAGES_OVERVIEW) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .frostedGlassSurface(
                                    palette = pagesPal,
                                    shape = pagesShape,
                                    surfaceColor = pagesPal.dialogSurface,
                                    borderWidth = previewBorderWidthFor(LauncherSurfaceTarget.PAGES_OVERVIEW, 0.75f),
                                    elevatedSheen = true
                                )
                                .focusRing(LauncherSurfaceTarget.PAGES_OVERVIEW, pagesShape)
                                .clickable { onTapSurface(LauncherSurfaceTarget.PAGES_OVERVIEW) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pages Overview",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pagesPal.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Page 1 of 3 • Primary Home",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pagesPal.textSecondary,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(pagesPal.primary)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "+ Page",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pagesPal.onPrimary
                                )
                            }
                        }
                    }
                }

                // Bottom Key Container / on*Container Live Pills (visible in both scenes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PreviewRolePill("Primary", homePalette.primaryContainer, homePalette.onPrimaryContainer)
                    PreviewRolePill("Secondary", homePalette.secondaryContainer, homePalette.onSecondaryContainer)
                    PreviewRolePill("Tertiary", homePalette.tertiaryContainer, homePalette.onTertiaryContainer)
                    PreviewRolePill("Error", homePalette.errorContainer, homePalette.onErrorContainer)
                }
            }
        }
    }
}

@Composable
private fun PreviewRolePill(
    label: String,
    bg: Color,
    fg: Color
) {
    Box(
        modifier = Modifier
            .clip(PillShape)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = fg
        )
    }
}
