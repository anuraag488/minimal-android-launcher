package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.core.ui.iconComposeShape
import com.anu.launcher.feature.folder.FolderPreviewIcon
import com.anu.launcher.ui.theme.PillShape
import androidx.compose.runtime.remember


import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.core.ui.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DragOrigin
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DraggedEntity
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.outerElevationShadow

/**
 * AOSP Launcher3-style lifted DragView: lifts the actual icon directly above the user's thumb
 * with spring lift elevation, subtle shrink on folder-merge/remove targets, and an optional
 * compact action chip only when hovering an actionable target.
 */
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
    val entity = payload.entity
    val origin = payload.origin
    val palette = LocalLauncherPalette.current

    val actionChipText: String? = when (hoverTarget) {
        is HoverTarget.HomeApp -> "Create folder"
        is HoverTarget.HomeFolder -> {
            val name = folders[hoverTarget.folderId]?.name ?: "Folder"
            when {
                origin is DragOrigin.Home && entity is DraggedEntity.Folder -> "Swap"
                entity is DraggedEntity.Widget -> "Add to $name"
                else -> "Add to $name"
            }
        }
        is HoverTarget.DrawerApp -> "Create folder"
        is HoverTarget.DrawerFolder -> "Add to ${folders[hoverTarget.folderId]?.name ?: "Folder"}"
        HoverTarget.TopRemoveZone -> "Remove"
        HoverTarget.TopUninstallZone -> "Uninstall"
        HoverTarget.BottomCancelZone -> "Cancel"
        is HoverTarget.TopPageDropZone -> "Page ${hoverTarget.pageIndex + 1}"
        is HoverTarget.TopNewPageDropZone -> "New page"
        else -> null
    }

    val isDangerHover = hoverTarget == HoverTarget.TopRemoveZone ||
        hoverTarget == HoverTarget.TopUninstallZone ||
        hoverTarget == HoverTarget.BottomCancelZone
    val isMergeHover = hoverTarget is HoverTarget.HomeApp ||
        hoverTarget is HoverTarget.HomeFolder ||
        hoverTarget is HoverTarget.DrawerApp ||
        hoverTarget is HoverTarget.DrawerFolder

    val targetScale = when {
        isDangerHover -> 0.84f
        isMergeHover -> 0.90f
        else -> 1.14f
    }
    val transitions = LocalLauncherTransitions.current
    val liftScaleState = animateFloatAsState(
        targetValue = targetScale,
        animationSpec = transitions.spatialSpec(0.80f),
        label = "aosp_drag_lift_scale"
    )
    val chipColor = when {
        isDangerHover -> palette.danger
        isMergeHover -> palette.secondary
        else -> palette.primary
    }

    val isWidgetDrag = entity is DraggedEntity.Widget || entity is DraggedEntity.BuiltinWidget

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (actionChipText != null) {
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(palette.dialogSurface.copy(alpha = 0.96f))
                    .border(1.25.dp, chipColor, PillShape)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = actionChipText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = chipColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        if (isWidgetDrag) {
            val previewShape = MaterialTheme.shapes.large
            val (iconRes, title) = when (entity) {
                is DraggedEntity.Widget -> R.drawable.ic_widgets to "Widget"
                is DraggedEntity.BuiltinWidget -> {
                    val ic = when (entity.type) {
                        BuiltinWidgetType.WEATHER_CALENDAR -> R.drawable.ic_weather
                        BuiltinWidgetType.NOTIFICATIONS -> R.drawable.ic_notifications
                        BuiltinWidgetType.ITEMS -> R.drawable.ic_apps
                        BuiltinWidgetType.APP_DRAWER -> R.drawable.ic_apps
                        BuiltinWidgetType.DOCK -> R.drawable.ic_apps
                        BuiltinWidgetType.EMPTY -> R.drawable.ic_resize
                    }
                    ic to entity.type.defaultTitle
                }
            }
            val useOpaquePreviewShadow = !palette.isTransparentTheme && palette.dialogSurface.alpha >= 0.99f && !isDangerHover
            Surface(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = liftScaleState.value
                        scaleY = liftScaleState.value
                        if (useOpaquePreviewShadow) {
                            alpha = 0.94f
                        }
                    }
                    .then(
                        if (!useOpaquePreviewShadow) {
                            Modifier.outerElevationShadow(
                                elevation = 12.dp,
                                shape = previewShape,
                                isDark = palette.isDark,
                                isTransparentTheme = palette.isTransparentTheme,
                                alphaProvider = { if (isDangerHover) 0.78f else 0.94f }
                            )
                        } else {
                            Modifier
                        }
                    ),
                shape = previewShape,
                color = if (useOpaquePreviewShadow) palette.dialogSurface else palette.dialogSurface.copy(alpha = if (isDangerHover) 0.78f else 0.94f),
                shadowElevation = if (useOpaquePreviewShadow) 14.dp else 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .border(1.5.dp, chipColor, previewShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DragPreviewIconBadge(iconRes, iconShape)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            val iconSize = 56.dp
            val shaped = remember(iconShape) { iconComposeShape(iconShape) }
            val useOpaqueDragIconShadow = entity !is DraggedEntity.Folder ||
                (!palette.isTransparentTheme && palette.folderIconSurface.alpha >= 0.99f)
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = liftScaleState.value
                        scaleY = liftScaleState.value
                        if (useOpaqueDragIconShadow) {
                            alpha = if (isDangerHover) 0.72f else 0.98f
                        }
                    }
                    .then(
                        if (useOpaqueDragIconShadow) {
                            Modifier.shadow(elevation = 14.dp, shape = shaped, clip = false)
                        } else {
                            Modifier.outerElevationShadow(
                                elevation = 12.dp,
                                shape = shaped,
                                isDark = palette.isDark,
                                isTransparentTheme = palette.isTransparentTheme,
                                alphaProvider = { if (isDangerHover) 0.72f else 0.98f }
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when (entity) {
                    is DraggedEntity.App -> {
                        val app = appsByKey[entity.appKey]
                        if (app != null) {
                            AppIconImage(app = app, size = iconSize, iconShape = iconShape)
                        }
                    }
                    is DraggedEntity.Folder -> {
                        val folder = folders[entity.folderId]
                        if (folder != null) {
                            FolderPreviewIcon(
                                folder = folder,
                                appsByKey = appsByKey,
                                isLinked = origin is DragOrigin.Drawer,
                                size = iconSize,
                                iconShape = iconShape,
                                pinnedShortcuts = pinnedShortcuts,
                                shortcutIcons = shortcutIcons,
                                cachedContacts = cachedContacts,
                                cachedContactPhotos = cachedContactPhotos,
                                allFolders = folders
                            )
                        }
                    }
                    is DraggedEntity.Shortcut -> {
                        val sc = pinnedShortcuts[entity.shortcutId]
                        if (sc != null) {
                            val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                            PinnedShortcutIcon(
                                shortcut = sc,
                                icon = shortcutIcons[sc.id],
                                parentAppIcon = parentIcon,
                                size = iconSize,
                                iconShape = iconShape
                            )
                        }
                    }
                    is DraggedEntity.Contact -> {
                        val contact = cachedContacts[entity.lookupKey]
                        if (contact != null) {
                            ContactAvatarIcon(
                                displayName = contact.displayName,
                                photo = cachedContactPhotos[contact.lookupKey],
                                size = iconSize,
                                iconShape = iconShape
                            )
                        }
                    }
                    is DraggedEntity.SearchShortcut -> {
                        val sc = entity.shortcut
                        val iconBmp = sc.icon
                        if (iconBmp != null) {
                            Image(
                                bitmap = iconBmp,
                                contentDescription = sc.label,
                                modifier = Modifier
                                    .size(iconSize)
                                    .clip(shaped)
                            )
                        } else {
                            DragPreviewIconBadge(R.drawable.ic_shortcut, iconShape, size = iconSize)
                        }
                    }
                    is DraggedEntity.SearchContact -> {
                        ContactAvatarIcon(
                            displayName = entity.contact.displayName,
                            photo = entity.contact.photo,
                            size = iconSize,
                            iconShape = iconShape
                        )
                    }
                    is DraggedEntity.Widget, is DraggedEntity.BuiltinWidget -> Unit
                }
            }
        }
    }
}

@Composable
private fun DragPreviewIconBadge(
    iconRes: Int,
    iconShape: IconShapeOption,
    size: androidx.compose.ui.unit.Dp = 38.dp
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .size(size)
            .clip(remember(iconShape) { iconComposeShape(iconShape) })
            .background(palette.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = palette.onPrimaryContainer,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}
