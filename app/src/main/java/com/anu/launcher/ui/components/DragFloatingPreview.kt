package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.foundation.Image

@Composable
fun DragFloatingPreview(
    payload: DragPayload,
    hoverTarget: HoverTarget?,
    folders: Map<String, LauncherFolder>,
    appsByKey: Map<String, AppInfo>,
    pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    cachedContacts: Map<String, CachedContact> = emptyMap(),
    cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    modifier: Modifier = Modifier
) {
    val subtitle = when (hoverTarget) {
        is HoverTarget.DrawerApp -> "Drop to create drawer folder"
        is HoverTarget.HomeApp -> when (payload) {
            is DragPayload.HomeFolder,
            is DragPayload.HomePinnedShortcut,
            is DragPayload.HomeContact -> "Drop to swap"
            else -> "Drop to create folder"
        }
        is HoverTarget.DrawerFolder -> {
            val name = folders[hoverTarget.folderId]?.name ?: "folder"
            "Drop to add to $name"
        }
        is HoverTarget.HomeFolder -> {
            val name = folders[hoverTarget.folderId]?.name ?: "folder"
            when (payload) {
                is DragPayload.HomeFolder -> "Drop to swap"
                is DragPayload.HomeWidget -> "Drop to place widget in $name"
                else -> "Drop to add to $name"
            }
        }
        is HoverTarget.HomeSmartHubCard -> "Drop to add to Smart Hub"
        is HoverTarget.HomeAppDrawerCard -> "Drop to add to App Drawer"
        is HoverTarget.HomeGridSlot -> {
            if (hoverTarget.canPlace) "Drop to place here" else "Space occupied"
        }
        HoverTarget.TopHomeDropZone -> "Release or move onto Home"
        HoverTarget.TopRemoveZone -> "Release to remove"
        HoverTarget.TopUninstallZone -> "Release to uninstall"
        HoverTarget.BottomCancelZone -> "Release to cancel"
        is HoverTarget.TopPageDropZone -> "Drop to move to Page ${hoverTarget.pageIndex + 1}"
        is HoverTarget.TopNewPageDropZone -> if (hoverTarget.atLeft) "Drop to place on new left page" else "Drop to place on new page"
        null -> when (payload) {
            is DragPayload.DrawerFolder -> if (SmartFolders.isSmartFolder(payload.folderId)) {
                "Drag up to link on Home"
            } else {
                "Drop on folder to nest, or drag up for Home"
            }
            is DragPayload.DrawerApp -> "Drop on app to fold, or drag up for Home"
            is DragPayload.DrawerShortcut -> "Drop on folder, or drag up for Home"
            is DragPayload.HomeApp -> "Drop anywhere on grid, on app to fold, or top to remove"
            is DragPayload.HomeFolder -> "Drop anywhere on grid, or top to remove"
            is DragPayload.HomeWidget -> "Drop on grid, onto a folder, or top to remove"
            is DragPayload.HomeSmartHub -> "Drop on grid, or top to remove"
            is DragPayload.HomeWeatherCalendarWidget -> "Drop on grid, or top to remove"
            is DragPayload.HomeNotificationsWidget -> "Drop on grid, or top to remove"
            is DragPayload.HomeAppDrawerWidget -> "Drop on grid, or top to remove"
            is DragPayload.HomePinnedShortcut -> "Drop on grid, onto a folder, or top to remove"
            is DragPayload.DrawerContact -> "Drop on folder, or drag up for Home"
            is DragPayload.SearchAppShortcut -> "Drop on page, folder, Smart Hub, or Drawer"
            is DragPayload.SearchContact -> "Drop on page, folder, Smart Hub, or Drawer"
            is DragPayload.HomeContact -> "Drop on grid, onto a folder, or top to remove"
            is DragPayload.FolderApp -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
            is DragPayload.FolderShortcut -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
            is DragPayload.FolderContact -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
            is DragPayload.FolderSubfolder -> if (payload.fromLocation == FolderLocation.HOME) {
                "Drop on Home grid, another folder, or top to remove"
            } else {
                "Drop on another folder, Drawer, or drag up for Home"
            }
        }
    }

    val palette = LocalLauncherPalette.current
    val accentColor = when (hoverTarget) {
        HoverTarget.TopRemoveZone, HoverTarget.TopUninstallZone, HoverTarget.BottomCancelZone -> palette.danger
        is HoverTarget.HomeGridSlot -> if (hoverTarget.canPlace) palette.primary else palette.danger
        is HoverTarget.TopPageDropZone, is HoverTarget.TopNewPageDropZone -> palette.primary
        is HoverTarget.DrawerApp, is HoverTarget.HomeApp, is HoverTarget.DrawerFolder, is HoverTarget.HomeFolder, is HoverTarget.HomeSmartHubCard, is HoverTarget.HomeAppDrawerCard -> palette.secondary
        else -> palette.primary
    }

    val previewShape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier,
        shape = previewShape,
        color = palette.dialogSurface,
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .border(1.5.dp, accentColor, previewShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (payload) {
                is DragPayload.DrawerFolder -> {
                    val folder = folders[payload.folderId]
                    if (folder != null) {
                        FolderPreviewIcon(folder, appsByKey, isLinked = true, size = 40.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(folder.name, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeFolder -> {
                    val folder = folders[payload.folderId]
                    if (folder != null) {
                        FolderPreviewIcon(folder, appsByKey, isLinked = false, size = 40.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(folder.name, subtitle, accentColor)
                    }
                }
                is DragPayload.DrawerApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
                is DragPayload.HomeWidget -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_widgets),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Widget (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.HomeSmartHub -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Smart Hub (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.HomeWeatherCalendarWidget -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Weather & Calendar (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.HomeNotificationsWidget -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("Notifications (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.HomeAppDrawerWidget -> {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_apps),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels("App Drawer (${HomeGridConfig.formatSubSpan(payload.colSpan)}×${HomeGridConfig.formatSubSpan(payload.rowSpan)})", subtitle, accentColor)
                }
                is DragPayload.DrawerShortcut -> {
                    val sc = pinnedShortcuts[payload.shortcutId]
                    if (sc != null) {
                        val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(sc.label, subtitle, accentColor)
                    }
                }
                is DragPayload.HomePinnedShortcut -> {
                    val sc = pinnedShortcuts[payload.shortcutId]
                    if (sc != null) {
                        val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(sc.label, subtitle, accentColor)
                    }
                }
                is DragPayload.DrawerContact -> {
                    val contact = cachedContacts[payload.lookupKey]
                    if (contact != null) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(contact.displayName, subtitle, accentColor)
                    }
                }
                is DragPayload.SearchAppShortcut -> {
                    val sc = payload.shortcut
                    val iconBmp = sc.icon
                    if (iconBmp != null) {
                        Image(
                            bitmap = iconBmp,
                            contentDescription = sc.label,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(iconComposeShape(iconShape))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(iconComposeShape(iconShape))
                                .background(palette.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_shortcut),
                                contentDescription = null,
                                tint = palette.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels(sc.label, subtitle, accentColor)
                }
                is DragPayload.SearchContact -> {
                    ContactAvatarIcon(
                        displayName = payload.contact.displayName,
                        photo = payload.contact.photo,
                        size = 38.dp,
                        iconShape = iconShape
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    DragPreviewLabels(payload.contact.displayName, subtitle, accentColor)
                }
                is DragPayload.HomeContact -> {
                    val contact = cachedContacts[payload.lookupKey]
                    if (contact != null) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(contact.displayName, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderApp -> {
                    val app = appsByKey[payload.appKey]
                    if (app != null) {
                        AppIconImage(app = app, size = 38.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(app.label, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderShortcut -> {
                    val sc = pinnedShortcuts[payload.shortcutId]
                    if (sc != null) {
                        val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = parentIcon,
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(sc.label, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderContact -> {
                    val contact = cachedContacts[payload.lookupKey]
                    if (contact != null) {
                        ContactAvatarIcon(
                            displayName = contact.displayName,
                            photo = cachedContactPhotos[contact.lookupKey],
                            size = 38.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(contact.displayName, subtitle, accentColor)
                    }
                }
                is DragPayload.FolderSubfolder -> {
                    val child = folders[payload.childFolderId]
                    if (child != null) {
                        FolderPreviewIcon(
                            folder = child,
                            appsByKey = appsByKey,
                            isLinked = false,
                            size = 40.dp,
                            iconShape = iconShape,
                            pinnedShortcuts = pinnedShortcuts,
                            shortcutIcons = shortcutIcons,
                            cachedContacts = cachedContacts,
                            cachedContactPhotos = cachedContactPhotos,
                            allFolders = folders
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        DragPreviewLabels(child.name, subtitle, accentColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun DragPreviewLabels(title: String, subtitle: String, accentColor: Color) {
    val palette = LocalLauncherPalette.current
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
