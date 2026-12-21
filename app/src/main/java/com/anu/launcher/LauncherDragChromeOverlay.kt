package com.anu.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.components.DragFloatingPreview
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlin.math.roundToInt
import com.anu.launcher.model.AppProfileType

@Composable
internal fun BoxScope.LauncherDragChromeOverlay(
    ui: LauncherUiState,
    launcherState: LauncherState,
    currentPageIndex: Int,
    hoverTarget: HoverTarget?,
    appsByKey: Map<String, AppInfo>,
    notifiedAppKeys: List<String>,
    resumeTick: Int
) {
    val palette = LocalLauncherPalette.current
    val drag = ui.activeDrag ?: return

    val isDrawerToHomeDrag = drag.isOverHomeCanvas && (
        drag.payload is DragPayload.DrawerFolder ||
            drag.payload is DragPayload.DrawerApp ||
            drag.payload is DragPayload.DrawerShortcut ||
            drag.payload is DragPayload.DrawerContact ||
            drag.payload is DragPayload.SearchAppShortcut ||
            drag.payload is DragPayload.SearchContact
        )
    val isFolderToHomeDrag = drag.isDraggingOutOfFolder && drag.isOverHomeCanvas
    val isHomeItemDrag = drag.payload is DragPayload.HomeApp ||
        drag.payload is DragPayload.HomeFolder ||
        drag.payload is DragPayload.HomeResizable ||
        drag.payload is DragPayload.HomePinnedShortcut ||
        drag.payload is DragPayload.HomeContact

    if (drag.hasEnteredDragMode && (isHomeItemDrag || isFolderToHomeDrag || isDrawerToHomeDrag)) {
        val pageCount = launcherState.pages.size
        val canAddLeft = pageCount < HomeGridConfig.MAX_PAGES && launcherState.pages.firstOrNull()?.items?.isNotEmpty() == true
        val canAddRight = pageCount < HomeGridConfig.MAX_PAGES && launcherState.pages.lastOrNull()?.items?.isNotEmpty() == true

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        val nextBottom = coords.boundsInRoot().bottom
                        if (ui.layout.topActionRowBottomY != nextBottom) {
                            ui.layout.topActionRowBottomY = nextBottom
                            ui.layout.bumpDragLayoutVersion()
                        }
                    },
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
            ) {
                when {
                    isDrawerToHomeDrag -> {
                        val isCancelling = hoverTarget == HoverTarget.BottomCancelZone
                        TopDropZonePill(
                            iconRes = R.drawable.ic_close,
                            label = if (isCancelling) "Release to cancel" else "Cancel",
                            isActive = isCancelling,
                            activeColor = palette.dangerContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    isFolderToHomeDrag -> {
                        val isCancelling = hoverTarget == HoverTarget.BottomCancelZone
                        TopDropZonePill(
                            iconRes = R.drawable.ic_delete,
                            label = "Remove",
                            isActive = hoverTarget == HoverTarget.TopRemoveZone,
                            activeColor = Color(0xDDDC2626),
                            modifier = Modifier.weight(1f)
                        )
                        TopDropZonePill(
                            iconRes = R.drawable.ic_close,
                            label = if (isCancelling) "Release to cancel" else "Cancel",
                            isActive = isCancelling,
                            activeColor = palette.dangerContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    else -> {
                        TopDropZonePill(
                            iconRes = R.drawable.ic_close,
                            label = "Remove",
                            isActive = hoverTarget == HoverTarget.TopRemoveZone,
                            activeColor = Color(0xDDDC2626),
                            modifier = Modifier.weight(1f)
                        )
                        if (drag.payload is DragPayload.HomeApp) {
                            TopDropZonePill(
                                iconRes = R.drawable.ic_delete,
                                label = "Uninstall",
                                isActive = hoverTarget == HoverTarget.TopUninstallZone,
                                activeColor = Color(0xDDB91C1C),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Interactive Page Drop Bar: drop on a page pill to move directly, or hover 0.3s to flip pages
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.dialogSurface.copy(alpha = 0.94f))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DisposableEffect(canAddLeft, canAddRight, pageCount) {
                    if (!canAddLeft) ui.layout.topPagePillBounds.remove("new_left")
                    if (!canAddRight) ui.layout.topPagePillBounds.remove("new_right")
                    ui.layout.topPagePillBounds.keys.toList().forEach { key ->
                        if (key.startsWith("page:")) {
                            val idx = key.removePrefix("page:").toIntOrNull()
                            if (idx == null || idx !in 0 until pageCount) {
                                ui.layout.topPagePillBounds.remove(key)
                            }
                        }
                    }
                    onDispose {}
                }

                if (canAddLeft) {
                    val isHoveredLeft = hoverTarget == HoverTarget.TopNewPageDropZone(atLeft = true)
                    TopPageDropPill(
                        label = "+",
                        isCurrent = false,
                        isHovered = isHoveredLeft,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            val nextRect = coords.boundsInRoot()
                            if (ui.layout.topPagePillBounds["new_left"] != nextRect) {
                                ui.layout.topPagePillBounds["new_left"] = nextRect
                                ui.layout.bumpDragLayoutVersion()
                            }
                        }
                    )
                }

                for (idx in 0 until pageCount) {
                    val isHoveredPage = hoverTarget == HoverTarget.TopPageDropZone(idx)
                    TopPageDropPill(
                        label = "P${idx + 1}",
                        isCurrent = idx == currentPageIndex,
                        isHovered = isHoveredPage,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            val nextRect = coords.boundsInRoot()
                            val key = "page:$idx"
                            if (ui.layout.topPagePillBounds[key] != nextRect) {
                                ui.layout.topPagePillBounds[key] = nextRect
                                ui.layout.bumpDragLayoutVersion()
                            }
                        }
                    )
                }

                if (canAddRight) {
                    val isHoveredRight = hoverTarget == HoverTarget.TopNewPageDropZone(atLeft = false)
                    TopPageDropPill(
                        label = "+",
                        isCurrent = false,
                        isHovered = isHoveredRight,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            val nextRect = coords.boundsInRoot()
                            if (ui.layout.topPagePillBounds["new_right"] != nextRect) {
                                ui.layout.topPagePillBounds["new_right"] = nextRect
                                ui.layout.bumpDragLayoutVersion()
                            }
                        }
                    )
                }
            }
        }
    }

    if (drag.hasEnteredDragMode) {
        val foldersWithSmart = remember(launcherState.folders, launcherState.usageStats, appsByKey, notifiedAppKeys, resumeTick) {
            buildMap {
                putAll(launcherState.folders)
                launcherState.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys)?.let { put(it.id, it) }
                launcherState.resolveFolder(
                    SmartFolders.NOTIFICATIONS_ID,
                    appsByKey.keys,
                    notifiedAppKeys = notifiedAppKeys
                )?.let { put(it.id, it) }
                val personalKeys = appsByKey.values
                    .asSequence()
                    .filter { it.profileType == AppProfileType.PERSONAL || it.profileType == AppProfileType.CLONE }
                    .mapTo(LinkedHashSet()) { it.key }
                launcherState.resolveFolder(SmartFolders.OTHER_APPS_ID, personalKeys)?.let { put(it.id, it) }
            }
        }
        DragFloatingPreview(
            payload = drag.payload,
            hoverTarget = hoverTarget,
            folders = foldersWithSmart,
            appsByKey = appsByKey,
            pinnedShortcuts = launcherState.pinnedShortcuts,
            shortcutIcons = ui.shortcutIcons,
            cachedContacts = launcherState.cachedContacts,
            cachedContactPhotos = ui.cachedContactPhotos,
            iconShape = launcherState.settings.iconShape,
            modifier = Modifier.offset {
                IntOffset(
                    x = (drag.currentPosition.x - 170f).roundToInt().coerceAtLeast(16),
                    y = (drag.currentPosition.y - 125f).roundToInt().coerceAtLeast(16)
                )
            }
        )
    }
}

@Composable
private fun TopDropZonePill(
    iconRes: Int,
    label: String,
    isActive: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val fg = if (isActive) Color.White else palette.textPrimary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isActive) activeColor else palette.dialogSurface)
            .border(
                width = 1.5.dp,
                color = if (isActive) Color.White else palette.borderStrong,
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg
        )
    }
}

@Composable
private fun TopPageDropPill(
    label: String,
    isCurrent: Boolean,
    isHovered: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val bg = when {
        isHovered -> palette.primary
        isCurrent -> palette.primaryContainer
        else -> palette.cardSurfaceSubtle
    }
    val borderColor = when {
        isHovered -> palette.onPrimary
        isCurrent -> palette.primary
        else -> palette.borderSubtle
    }
    val fg = when {
        isHovered -> palette.onPrimary
        isCurrent -> palette.onPrimaryContainer
        else -> palette.textPrimary
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(if (isHovered || isCurrent) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(999.dp))
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isHovered || isCurrent) FontWeight.Bold else FontWeight.Medium,
            color = fg
        )
    }
}
