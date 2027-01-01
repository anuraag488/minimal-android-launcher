package com.anu.launcher.feature.drawer
import com.anu.launcher.core.ui.CompactIconButton
import com.anu.launcher.ui.theme.PillShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.core.ui.R
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.core.ui.launcherLongPressDrag
import com.anu.launcher.core.ui.iconComposeShape
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.model.ContactDynamicActionKind
import com.anu.launcher.core.ui.LocalOnLaunchContactDynamicAction

private class DrawerTilePositionHolder {
    var coords: LayoutCoordinates? = null
    var rootPosition: Offset = Offset.Zero
    var lastBounds: Rect? = null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppShortcutSearchResultRow(
    shortcut: AvailableAppShortcutItem,
    parentAppIcon: ImageBitmap?,
    iconShape: IconShapeOption,
    onLaunch: () -> Unit,
    onPin: () -> Unit,
    onStartDrag: ((DragPayload, Offset) -> Unit)? = null,
    onEndDrag: ((Boolean) -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val containerShape = remember(iconShape) { iconComposeShape(iconShape) }
    val dragKey = "${shortcut.packageName}_${shortcut.shortcutInfo.id}"
    val posHolder = remember(dragKey) { DrawerTilePositionHolder() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                posHolder.coords = coords
                posHolder.rootPosition = coords.positionInRoot()
            }
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .clickable(onClick = onLaunch)
            .launcherLongPressDrag(
                dragKey = dragKey,
                resolveStartRoot = { localOffset ->
                    posHolder.coords
                        ?.takeIf { it.isAttached }
                        ?.localToRoot(localOffset)
                        ?: (posHolder.rootPosition + localOffset)
                },
                onDragStart = { startRoot ->
                    if (onStartDrag != null) {
                        onStartDrag(DragPayload.SearchAppShortcut(shortcut), startRoot)
                    } else {
                        onPin()
                    }
                },
                onDragEnd = { wasShort ->
                    if (onStartDrag != null) {
                        onEndDrag?.invoke(wasShort)
                    }
                }
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(40.dp)) {
            val shortcutIcon = shortcut.icon
            if (shortcutIcon != null) {
                Image(
                    bitmap = shortcutIcon,
                    contentDescription = shortcut.label,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(containerShape)
                        .background(palette.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shortcut),
                        contentDescription = shortcut.label,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (parentAppIcon != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(palette.cardSurfaceElevated)
                        .border(1.dp, palette.borderStrong, CircleShape)
                        .padding(1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = parentAppIcon,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = shortcut.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = shortcut.appName,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        CompactIconButton(
            onClick = onPin,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = "Place ${shortcut.label}",
                tint = palette.primary,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ContactSearchResultRow(
    contact: ContactInfo,
    iconShape: IconShapeOption,
    onOpen: () -> Unit,
    onDial: () -> Unit,
    onMessage: () -> Unit,
    onLongClick: () -> Unit,
    onStartDrag: ((DragPayload, Offset) -> Unit)? = null,
    onEndDrag: ((Boolean) -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val launchDynamicAction = LocalOnLaunchContactDynamicAction.current
    val posHolder = remember(contact.lookupKey) { DrawerTilePositionHolder() }
    val primaryPerApp = remember(contact.dynamicActions) {
        if (contact.dynamicActions.isEmpty()) {
            emptyList()
        } else {
            contact.dynamicActions
                .groupBy { it.packageName }
                .values
                .map { group -> group.minBy { it.kind.ordinal } }
        }
    }
    val extraActionCount = (contact.dynamicActions.size - primaryPerApp.size).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                posHolder.coords = coords
                posHolder.rootPosition = coords.positionInRoot()
            }
            .clip(MaterialTheme.shapes.medium)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, MaterialTheme.shapes.medium)
            .clickable(onClick = onOpen)
            .launcherLongPressDrag(
                dragKey = contact.lookupKey,
                performHaptic = onStartDrag != null,
                resolveStartRoot = { localOffset ->
                    posHolder.coords
                        ?.takeIf { it.isAttached }
                        ?.localToRoot(localOffset)
                        ?: (posHolder.rootPosition + localOffset)
                },
                onDragStart = { startRoot ->
                    if (onStartDrag != null) {
                        onStartDrag(DragPayload.SearchContact(contact), startRoot)
                    } else {
                        onLongClick()
                    }
                },
                onDragEnd = { wasShort ->
                    if (onStartDrag != null) {
                        onEndDrag?.invoke(wasShort)
                    }
                }
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactAvatarIcon(
                displayName = contact.displayName,
                photo = contact.photo,
                size = 40.dp,
                iconShape = iconShape,
                showBadge = false
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val primaryPhone = contact.primaryPhone?.takeIf { it.isNotBlank() }
                if (primaryPhone != null) {
                    Text(
                        text = primaryPhone,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!contact.primaryPhone.isNullOrBlank()) {
                CompactIconButton(
                    onClick = onDial,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_call),
                        contentDescription = "Dial ${contact.displayName}",
                        tint = palette.secondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                CompactIconButton(
                    onClick = onMessage,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_message),
                        contentDescription = "Message ${contact.displayName}",
                        tint = palette.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        if (primaryPerApp.isNotEmpty()) {
            Spacer(modifier = Modifier.height(7.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                primaryPerApp.forEach { action ->
                    val pillLabel = when (action.kind) {
                        ContactDynamicActionKind.MESSAGE -> action.appName
                        ContactDynamicActionKind.VOICE_CALL -> "${action.appName} • Call"
                        ContactDynamicActionKind.VIDEO_CALL -> "${action.appName} • Video"
                        ContactDynamicActionKind.OTHER -> action.appName
                    }
                    Row(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(palette.cardSurfaceElevated)
                            .border(0.75.dp, palette.borderSubtle, PillShape)
                            .clickable {
                                if (launchDynamicAction != null) {
                                    launchDynamicAction(contact.toCachedContact(), action)
                                } else {
                                    ContactsRepository.launchContactDynamicAction(context, action)
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val actionIcon = action.appIcon
                        if (actionIcon != null) {
                            Image(
                                bitmap = actionIcon,
                                contentDescription = action.appName,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_apps),
                                contentDescription = action.appName,
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = pillLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (extraActionCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(palette.cardSurfaceElevated)
                            .border(0.75.dp, palette.borderSubtle, PillShape)
                            .clickable(onClick = onOpen)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "+$extraActionCount",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.primary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DraggableDrawerTile(
    payload: DragPayload,
    boundsKey: String,
    isBeingDragged: Boolean,
    isMergeHighlighted: Boolean,
    tilePadding: Dp = 4.dp,
    tileHeight: Dp? = null,
    onBoundsChanged: (Rect) -> Unit,
    onDisposeBounds: () -> Unit,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val posHolder = remember(boundsKey) { DrawerTilePositionHolder() }
    val latestOnDisposeBounds by rememberUpdatedState(onDisposeBounds)
    val latestBoundsChanged by rememberUpdatedState(onBoundsChanged)

    DisposableEffect(boundsKey) {
        onDispose { latestOnDisposeBounds() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (tileHeight != null) Modifier.height(tileHeight) else Modifier)
            .alpha(if (isBeingDragged) 0.28f else 1f)
            .onGloballyPositioned { coords ->
                posHolder.coords = coords
                posHolder.rootPosition = coords.positionInRoot()
                val bounds = coords.boundsInRoot()
                if (bounds != posHolder.lastBounds) {
                    posHolder.lastBounds = bounds
                    latestBoundsChanged(bounds)
                }
            }
            .clip(MaterialTheme.shapes.medium)
            .then(
                if (isMergeHighlighted) {
                    Modifier
                        .background(LocalLauncherPalette.current.secondary.copy(alpha = 0.28f))
                        .border(2.dp, LocalLauncherPalette.current.secondary, MaterialTheme.shapes.medium)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .launcherLongPressDrag(
                dragKey = boundsKey,
                resolveStartRoot = { localOffset ->
                    posHolder.coords
                        ?.takeIf { it.isAttached }
                        ?.localToRoot(localOffset)
                        ?: (posHolder.rootPosition + localOffset)
                },
                onDragStart = { startRoot -> onStartDrag(payload, startRoot) },
                onDragEnd = onEndDrag
            )
            .padding(tilePadding),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}

@Composable
internal fun Modifier.drawerTileClickAndDrag(
    dragKey: String,
    payload: DragPayload,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit
): Modifier {
    val posHolder = remember(dragKey) { DrawerTilePositionHolder() }
    return this
        .onGloballyPositioned { coords ->
            posHolder.coords = coords
            posHolder.rootPosition = coords.positionInRoot()
        }
        .clickable(onClick = onClick)
        .launcherLongPressDrag(
            dragKey = dragKey,
            resolveStartRoot = { localOffset ->
                posHolder.coords
                    ?.takeIf { it.isAttached }
                    ?.localToRoot(localOffset)
                    ?: (posHolder.rootPosition + localOffset)
            },
            onDragStart = { startRoot -> onStartDrag(payload, startRoot) },
            onDragEnd = onEndDrag
        )
}
