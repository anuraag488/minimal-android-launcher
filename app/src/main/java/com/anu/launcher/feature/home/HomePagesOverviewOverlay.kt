package com.anu.launcher.feature.home
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.CompactIconButton
import com.anu.launcher.core.ui.ConfirmableDangerIconButton
import com.anu.launcher.core.ui.ContactAvatarIcon
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.feature.folder.FolderPreviewIcon
import com.anu.launcher.feature.notifications.LocalNotificationLiveFeed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize

@Composable
fun HomePagesOverviewOverlay(
    state: LauncherState,
    currentPageIndex: Int,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onSelectPage: (Int) -> Unit,
    onSetPrimaryPage: (Int) -> Unit,
    onMovePage: (fromIndex: Int, toIndex: Int) -> Unit,
    onAddPageLeft: () -> Unit,
    onAddPageRight: () -> Unit,
    onRemovePage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val pagesOverride = LocalSurfaceColorOverrides.current.pagesOverview
    val palette = remember(basePalette, pagesOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.PAGES_OVERVIEW, pagesOverride)
    }
    val isEditLocked = state.settings.lockLayoutEditing
    val pages = state.pages
    val primaryIdx = state.safePrimaryPageIndex

    ProvideSurfaceTextScale(LauncherSurfaceTarget.PAGES_OVERVIEW) {
    com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.scrimOverlayLight.copy(alpha = if (palette.isDark) 0.56f else 0.36f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Top bar
            val defaultTopBarShape = MaterialTheme.shapes.large
            val topBarShape = remember(pagesOverride.cornerRadiusDp, defaultTopBarShape) {
                pagesOverride.cornerRadiusDp?.let { RoundedCornerShape(it.coerceIn(0, 32).dp) } ?: defaultTopBarShape
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .wallpaperBlurBackdrop(shape = topBarShape, ignoreParentBlur = true)
                    .frostedGlassSurface(
                        palette = palette,
                        shape = topBarShape,
                        surfaceColor = palette.dialogSurface,
                        borderWidth = 1.dp,
                        elevatedSheen = true
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Home Pages (${pages.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Tap a page to jump • Star sets main page",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isEditLocked && pages.size < HomeGridConfig.MAX_PAGES) {
                        Box(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(palette.primaryContainer)
                                .border(0.75.dp, palette.primary, MaterialTheme.shapes.small)
                                .clickable(onClick = onAddPageLeft)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "+ Left",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onPrimaryContainer
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(palette.primaryContainer)
                                .border(0.75.dp, palette.primary, MaterialTheme.shapes.small)
                                .clickable(onClick = onAddPageRight)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "+ Right",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onPrimaryContainer
                            )
                        }
                    }
                    CompactIconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Close pages overview",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(pages.size, key = { idx -> pages[idx].id }, contentType = { "page_preview" }) { idx ->
                    val page = pages[idx]
                    val isCurrent = idx == currentPageIndex
                    val isPrimary = idx == primaryIdx
                    PageOverviewCard(
                        state = state,
                        page = page,
                        pageIndex = idx,
                        pageCount = pages.size,
                        isCurrent = isCurrent,
                        isPrimary = isPrimary,
                        isEditLocked = isEditLocked,
                        appsByKey = appsByKey,
                        appIconByPackage = appIconByPackage,
                        shortcutIcons = shortcutIcons,
                        cachedContactPhotos = cachedContactPhotos,
                        onSelect = { onSelectPage(idx) },
                        onSetPrimary = { onSetPrimaryPage(idx) },
                        onMoveLeft = if (!isEditLocked && idx > 0) ({ onMovePage(idx, idx - 1) }) else null,
                        onMoveRight = if (!isEditLocked && idx < pages.lastIndex) ({ onMovePage(idx, idx + 1) }) else null,
                        onRemove = if (!isEditLocked && pages.size > 1) ({ onRemovePage(idx) }) else null
                    )
                }
            }
        }
    }
    }
    }
}

@Composable
private fun PageOverviewCard(
    state: LauncherState,
    page: HomePage,
    pageIndex: Int,
    pageCount: Int,
    isCurrent: Boolean,
    isPrimary: Boolean,
    isEditLocked: Boolean,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onSelect: () -> Unit,
    onSetPrimary: () -> Unit,
    onMoveLeft: (() -> Unit)?,
    onMoveRight: (() -> Unit)?,
    onRemove: (() -> Unit)?
) {
    val palette = LocalLauncherPalette.current
    val pagesOverride = LocalSurfaceColorOverrides.current.pagesOverview
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val defaultCardShape = MaterialTheme.shapes.large
    val cardShape = remember(pagesOverride.cornerRadiusDp, defaultCardShape) {
        pagesOverride.cornerRadiusDp?.let { RoundedCornerShape(it.coerceIn(0, 32).dp) } ?: defaultCardShape
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wallpaperBlurBackdrop(shape = cardShape, ignoreParentBlur = true)
            .frostedGlassSurface(
                palette = palette,
                shape = cardShape,
                surfaceColor = palette.dialogSurface,
                borderWidth = if (isCurrent) 0.dp else 1.dp,
                elevatedSheen = isCurrent
            )
            .then(
                if (isCurrent) Modifier.border(2.dp, palette.primary, cardShape) else Modifier
            )
            .clip(cardShape)
            .clickable(onClick = onSelect)
            .padding(8.dp)
    ) {
        // Card header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Page ${pageIndex + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isCurrent) palette.primary else palette.textPrimary,
                    maxLines = 1
                )
                if (isPrimary) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "• Main",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        maxLines = 1
                    )
                }
            }
            CompactIconButton(
                onClick = onSetPrimary,
                enabled = !isEditLocked && !isPrimary,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    painter = painterResource(if (isPrimary) R.drawable.ic_home else R.drawable.ic_star),
                    contentDescription = if (isPrimary) "Main Home page" else "Set as main Home page",
                    tint = if (isPrimary) palette.primary else palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Miniature proportional Home grid preview
        val defaultPreviewShape = MaterialTheme.shapes.medium
        val previewShape = remember(pagesOverride.cornerRadiusDp, defaultPreviewShape) {
            pagesOverride.cornerRadiusDp?.let { RoundedCornerShape((it.coerceIn(0, 32) * 0.65f).toInt().dp) } ?: defaultPreviewShape
        }
        val previewDensity = LocalDensity.current
        var previewSizePx by remember(page.id) { mutableStateOf(IntSize.Zero) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.62f)
                .clip(previewShape)
                .background(palette.cardSurfaceSubtle.copy(alpha = 0.78f))
                .border(0.75.dp, palette.borderSubtle, previewShape)
                .padding(5.dp)
                .onSizeChanged { if (it != previewSizePx) previewSizePx = it }
        ) {
            val previewWidthDp = if (previewSizePx.width > 0) with(previewDensity) { previewSizePx.width.toDp() } else 120.dp
            val previewHeightDp = if (previewSizePx.height > 0) with(previewDensity) { previewSizePx.height.toDp() } else 194.dp
            val maxBottomDp = page.items
                .maxOfOrNull { it.freeform.bottomDp }
                ?: FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
            val previewCanvasHeightDp = maxOf(
                FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP,
                maxBottomDp
            )

            if (page.items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Empty page",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textHint
                    )
                }
            } else {
                page.items.forEach { item ->
                    key(item.id) {
                    val ff = item.freeform
                    val x = previewWidthDp * ff.xFrac
                    val y = previewHeightDp * (ff.yDp / previewCanvasHeightDp)
                    val w = (previewWidthDp * ff.wFrac).coerceAtLeast(10.dp)
                    val h = (previewHeightDp * (ff.hDp / previewCanvasHeightDp)).coerceAtLeast(10.dp)
                    Box(
                        modifier = Modifier
                            .offset(x = x, y = y)
                            .width(w)
                            .height(h)
                            .padding(1.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (item) {
                            is HomeItem.AppShortcut -> {
                                val app = appsByKey[item.appKey]
                                val iconSz = minOf(w, h) * 0.76f
                                if (app != null) {
                                    AppIconImage(
                                        app = app,
                                        size = iconSz.coerceIn(10.dp, 26.dp),
                                        iconShape = state.settings.iconShape
                                    )
                                }
                            }
                            is HomeItem.FolderRef -> {
                                val notifiedAppKeys = if (item.folderId == SmartFolders.NOTIFICATIONS_ID) {
                                    LocalNotificationLiveFeed.current.notifiedAppKeys
                                } else {
                                    emptyList()
                                }
                                val folder = state.resolveFolder(
                                    folderId = item.folderId,
                                    availableAppKeys = if (item.folderId == SmartFolders.OTHER_APPS_ID) {
                                        SmartFolders.personalAndCloneAppKeys(appsByKey)
                                    } else {
                                        appsByKey.keys
                                    },
                                    notifiedAppKeys = notifiedAppKeys
                                )
                                val iconSz = minOf(w, h) * 0.76f
                                if (folder != null) {
                                    FolderPreviewIcon(
                                        folder = folder,
                                        appsByKey = appsByKey,
                                        isLinked = state.isFolderLinked(folder.id),
                                        size = iconSz.coerceIn(10.dp, 26.dp),
                                        iconShape = state.settings.iconShape,
                                        pinnedShortcuts = state.pinnedShortcuts,
                                        shortcutIcons = shortcutIcons,
                                        cachedContacts = state.cachedContacts,
                                        cachedContactPhotos = cachedContactPhotos,
                                        allFolders = state.folders
                                    )
                                }
                            }
                            is HomeItem.PinnedShortcutRef -> {
                                val sc = state.pinnedShortcuts[item.shortcutId]
                                val iconSz = minOf(w, h) * 0.76f
                                if (sc != null) {
                                    PinnedShortcutIcon(
                                        shortcut = sc,
                                        icon = shortcutIcons[sc.id],
                                        parentAppIcon = appIconByPackage[sc.packageName],
                                        size = iconSz.coerceIn(10.dp, 26.dp),
                                        iconShape = state.settings.iconShape
                                    )
                                }
                            }
                            is HomeItem.ContactRef -> {
                                val contact = state.cachedContacts[item.lookupKey]
                                val iconSz = minOf(w, h) * 0.76f
                                if (contact != null) {
                                    ContactAvatarIcon(
                                        displayName = contact.displayName,
                                        photo = cachedContactPhotos[contact.lookupKey],
                                        size = iconSz.coerceIn(10.dp, 26.dp),
                                        iconShape = state.settings.iconShape,
                                        showBadge = false
                                    )
                                }
                            }
                            is HomeItem.Widget -> {
                                val wName = item.providerComponent
                                    ?.substringAfterLast('/')
                                    ?.substringAfterLast('.')
                                    ?.removeSuffix("Provider")
                                    ?.removeSuffix("Widget")
                                    ?.takeIf { it.isNotBlank() }
                                    ?: "Widget"
                                MiniWidgetBlock(
                                    label = wName,
                                    accent = palette.tertiary,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            is HomeItem.BuiltinWidget -> {
                                val bLabel = when (item.type) {
                                    BuiltinWidgetType.ITEMS -> item.itemsConfig?.title?.takeIf { it.isNotBlank() } ?: item.type.defaultTitle
                                    else -> item.type.defaultTitle
                                }
                                MiniWidgetBlock(
                                    label = bLabel,
                                    accent = if (item.type == BuiltinWidgetType.WEATHER_CALENDAR) palette.secondary else palette.primary,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Bottom page action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onMoveLeft != null) {
                    Box(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(palette.cardSurfaceSubtle)
                            .clickable(onClick = onMoveLeft)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isRtl) "›" else "‹",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                if (onMoveRight != null) {
                    Box(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(palette.cardSurfaceSubtle)
                            .clickable(onClick = onMoveRight)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isRtl) "‹" else "›",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                    }
                }
                if (onMoveLeft == null && onMoveRight == null) {
                    Text(
                        text = "${page.items.size} item${if (page.items.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            if (onRemove != null && pageCount > 1) {
                ConfirmableDangerIconButton(
                    contentDescription = "Remove Page ${pageIndex + 1}",
                    iconSize = 15.dp,
                    buttonSize = 32.dp,
                    onConfirm = onRemove
                )
            }
        }
    }
}

@Composable
private fun MiniWidgetBlock(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val shape = MaterialTheme.shapes.extraSmall
    Box(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = 0.22f))
            .border(0.75.dp, accent.copy(alpha = 0.65f), shape)
            .padding(horizontal = 3.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Medium
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


