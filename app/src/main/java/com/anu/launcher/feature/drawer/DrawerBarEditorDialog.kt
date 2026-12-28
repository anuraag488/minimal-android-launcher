package com.anu.launcher.feature.drawer
import com.anu.launcher.core.ui.BoundSettingSliderRow
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.SettingsSegmentedOptionRow
import com.anu.launcher.core.ui.iconComposeShape
import com.anu.launcher.core.ui.launcherActionIconRes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.addDrawerBarToken
import com.anu.launcher.data.matchDrawerBarToDock
import com.anu.launcher.data.moveDrawerBarToken
import com.anu.launcher.data.removeDrawerBarToken
import com.anu.launcher.data.resetDrawerBarToDefaults
import com.anu.launcher.model.DockAppearanceConfig
import com.anu.launcher.model.DrawerBarTokens
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.theme.LocalLauncherPalette

private enum class DrawerBarEditorTab(val label: String) {
    ORDER("Order & Size"),
    CONTROLS("Controls & Actions")
}

private fun drawerBarTokenIconRes(token: String): Int = when {
    token == DrawerBarTokens.DRAWER_SEARCH -> R.drawable.ic_search
    token == DrawerBarTokens.DRAWER_SORT -> R.drawable.ic_sort
    token == DrawerBarTokens.DRAWER_FILTER -> R.drawable.ic_filter_list
    token == DrawerBarTokens.DRAWER_MENU -> R.drawable.ic_more_vert
    token == DrawerBarTokens.DRAWER_CLOSE -> R.drawable.ic_close
    token == DrawerBarTokens.ACTION_NOTIFICATION_HISTORY -> R.drawable.ic_history
    DrawerBarTokens.actionFrom(token) != null -> launcherActionIconRes(DrawerBarTokens.actionFrom(token)!!)
    else -> R.drawable.ic_apps
}

internal fun drawerBarTokenMeta(token: String): Pair<String, String> = when {
    token == DrawerBarTokens.DRAWER_SEARCH -> "Search & A–Z Pad" to "Tap to search, swipe up for A–Z letter pad"
    token == DrawerBarTokens.DRAWER_SORT -> "Sort" to "Switch between Smart, Name, Installed & Updated"
    token == DrawerBarTokens.DRAWER_FILTER -> "Filter" to "Filter All, Folders, Added, or Hidden items"
    token == DrawerBarTokens.DRAWER_MENU -> "Menu" to "Folders, shortcuts, drawer view & settings"
    token == DrawerBarTokens.DRAWER_CLOSE -> "Close Drawer" to "Dismiss App Drawer back to Home"
    token == DrawerBarTokens.ACTION_NOTIFICATION_HISTORY -> "Notification History" to "Open saved notification history log"
    DrawerBarTokens.actionFrom(token) != null -> {
        val action = DrawerBarTokens.actionFrom(token)!!
        val sub = if (action.needsAccessibility) "Requires Accessibility service" else "Quick launcher action"
        action.label to sub
    }
    else -> token to "Drawer control"
}

@Composable
internal fun DrawerBarEditorDialog(
    stateHolder: LauncherStateHolder,
    hasLockAccessibility: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val iconShape = LocalLauncherIconShape.current
    val btnShape = remember(iconShape) { iconComposeShape(iconShape) }
    val cardShape = MaterialTheme.shapes.medium
    val state = stateHolder.state
    val currentTokens = remember(state.settings.drawerBarTokens) {
        DrawerBarTokens.sanitize(state.settings.drawerBarTokens)
    }
    val currentTokenSet = remember(currentTokens) { currentTokens.toSet() }
    val isCustomBar = currentTokens != DrawerBarTokens.DEFAULT_TOKENS ||
        state.settings.drawerBarIconSizePercent != DockAppearanceConfig.DEFAULT_ICON_SIZE_PERCENT

    var activeTab by remember { mutableStateOf(DrawerBarEditorTab.ORDER) }

    val allActionTokens = remember {
        buildList {
            addAll(DrawerBarTokens.ALL_DRAWER_CONTROLS)
            add(DrawerBarTokens.ACTION_NOTIFICATION_HISTORY)
            LauncherActionType.entries.forEach { action ->
                if (action != LauncherActionType.APP_DRAWER && action != LauncherActionType.SEARCH) {
                    add(DrawerBarTokens.forAction(action))
                }
            }
        }
    }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Drawer Bar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${currentTokens.size}/${DrawerBarTokens.MAX_TOKENS} buttons • align Search to your thumb",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = {
                        stateHolder.matchDrawerBarToDock()
                        onShowToast("Aligned Drawer bar & size to Home Dock")
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Match Dock",
                        color = palette.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Live interactive preview strip (scrolls cleanly when > 6 buttons)
            val previewScrollable = currentTokens.size > 6
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, cardShape)
                    .then(
                        if (previewScrollable) Modifier.horizontalScroll(rememberScrollState())
                        else Modifier
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = if (previewScrollable) {
                    Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                } else {
                    Arrangement.SpaceEvenly
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                currentTokens.forEach { tok ->
                    androidx.compose.runtime.key(tok) {
                    val isSearch = tok == DrawerBarTokens.DRAWER_SEARCH
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(btnShape)
                            .background(if (isSearch) palette.primaryContainer else palette.cardSurfaceElevated)
                            .border(
                                width = if (isSearch) 1.dp else 0.75.dp,
                                color = if (isSearch) palette.primary else palette.borderSubtle,
                                shape = btnShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(drawerBarTokenIconRes(tok)),
                            contentDescription = drawerBarTokenMeta(tok).first,
                            tint = if (isSearch) palette.onPrimaryContainer else palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            SettingsSegmentedOptionRow(
                options = DrawerBarEditorTab.entries,
                selected = activeTab,
                labelOf = { it.label },
                onSelect = { activeTab = it }
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            when (activeTab) {
                DrawerBarEditorTab.ORDER -> {
                    BoundSettingSliderRow(
                        stateHolder = stateHolder,
                        title = "Button size",
                        subtitle = "Match your Home Dock button size (100% = 44dp)",
                        value = state.settings.drawerBarIconSizePercent,
                        min = DockAppearanceConfig.MIN_ICON_SIZE_PERCENT,
                        max = DockAppearanceConfig.MAX_ICON_SIZE_PERCENT,
                        step = DockAppearanceConfig.ICON_SIZE_STEP_PERCENT,
                        valueSuffix = "%",
                        debounce = true
                    ) { copy(drawerBarIconSizePercent = it) }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = palette.divider.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(6.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 310.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(
                            items = currentTokens,
                            key = { _, t -> "ord_$t" },
                            contentType = { _, _ -> "drawer_bar_token" }
                        ) { idx, token ->
                            val (title, subtitle) = drawerBarTokenMeta(token)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, cardShape)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(btnShape)
                                        .background(palette.cardSurfaceElevated)
                                        .border(0.75.dp, palette.borderSubtle, btnShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(drawerBarTokenIconRes(token)),
                                        contentDescription = null,
                                        tint = if (token == DrawerBarTokens.DRAWER_SEARCH) palette.primary else palette.textPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. $title",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { stateHolder.moveDrawerBarToken(token, -1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = "Move left",
                                        tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { stateHolder.moveDrawerBarToken(token, +1) },
                                    enabled = idx < currentTokens.lastIndex,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_down),
                                        contentDescription = "Move right",
                                        tint = if (idx < currentTokens.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (!stateHolder.removeDrawerBarToken(token)) {
                                            onShowToast("Keep at least 1 button in the drawer bar")
                                        }
                                    },
                                    enabled = currentTokens.size > 1,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = "Remove",
                                        tint = if (currentTokens.size > 1) palette.danger else palette.textHint.copy(alpha = 0.35f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                DrawerBarEditorTab.CONTROLS -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = allActionTokens,
                            key = { "act_$it" },
                            contentType = { "drawer_bar_action" }
                        ) { token ->
                            val isAdded = token in currentTokenSet
                            val (title, subtitle) = drawerBarTokenMeta(token)
                            val action = DrawerBarTokens.actionFrom(token)
                            val needsAccess = action?.needsAccessibility == true && !hasLockAccessibility
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(if (isAdded) palette.primaryContainer.copy(alpha = 0.45f) else palette.cardSurfaceSubtle)
                                    .border(
                                        width = if (isAdded) 1.dp else 0.75.dp,
                                        color = if (isAdded) palette.primary else palette.borderSubtle,
                                        shape = cardShape
                                    )
                                    .clickable {
                                        if (isAdded) {
                                            if (!stateHolder.removeDrawerBarToken(token)) {
                                                onShowToast("Keep at least 1 button in the drawer bar")
                                            }
                                        } else {
                                            if (!stateHolder.addDrawerBarToken(token)) {
                                                onShowToast("Drawer bar can hold up to ${DrawerBarTokens.MAX_TOKENS} buttons")
                                            } else if (needsAccess) {
                                                onOpenAccessibilitySettings()
                                            }
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(btnShape)
                                        .background(if (isAdded) palette.primary else palette.cardSurfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(drawerBarTokenIconRes(token)),
                                        contentDescription = null,
                                        tint = if (isAdded) palette.onPrimary else palette.textPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isAdded) FontWeight.SemiBold else FontWeight.Medium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (needsAccess) "Enable Accessibility service to use" else subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (needsAccess) palette.tertiary else palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    painter = painterResource(if (isAdded) R.drawable.ic_check else R.drawable.ic_add),
                                    contentDescription = if (isAdded) "Added" else "Add",
                                    tint = if (isAdded) palette.primary else palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCustomBar) {
                    TextButton(
                        onClick = {
                            stateHolder.resetDrawerBarToDefaults()
                            onShowToast("Drawer bar reset to defaults")
                        }
                    ) {
                        Text("Reset", color = palette.textSecondary)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text("Done", color = palette.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
