package com.anu.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.WidgetProviderItem
import com.anu.launcher.ui.theme.LocalLauncherPalette

data class LauncherBuiltinWidgetOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val iconRes: Int,
    val searchKeywords: String = "",
    val onSelect: () -> Unit
)

data class LauncherBuiltinShortcutOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val iconRes: Int,
    val searchKeywords: String = "",
    val onSelect: () -> Unit
)

private fun matchesBuiltinQuery(label: String, subtitle: String, keywords: String, query: String): Boolean =
    query.isEmpty() ||
        label.contains(query, ignoreCase = true) ||
        subtitle.contains(query, ignoreCase = true) ||
        keywords.contains(query, ignoreCase = true) ||
        "launcher".contains(query, ignoreCase = true)

private fun matchesAppItemQuery(label: String, appName: String, packageName: String, query: String): Boolean =
    query.isEmpty() ||
        label.contains(query, ignoreCase = true) ||
        appName.contains(query, ignoreCase = true) ||
        AppSearchMatcher.packageMatchRank(packageName, query) >= 0

@Composable
fun WidgetPickerDialog(
    title: String = "Add Widget",
    builtInWidgets: List<LauncherBuiltinWidgetOption> = emptyList(),
    widgets: List<WidgetProviderItem>,
    appIconsByPackage: Map<String, ImageBitmap?> = emptyMap(),
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSelectWidget: (WidgetProviderItem) -> Unit
) {
    val hideImeAnd = rememberHideImeAction()
    var query by remember { mutableStateOf("") }

    val filteredBuiltIn = remember(builtInWidgets, query) {
        val q = query.trim()
        builtInWidgets.filter { matchesBuiltinQuery(it.label, it.subtitle, it.searchKeywords, q) }
    }
    val groups = remember(widgets, query) {
        val q = query.trim()
        widgets
            .filter { matchesAppItemQuery(it.label, it.appName, it.providerInfo.provider.packageName, q) }
            .groupBy { it.providerInfo.provider.packageName }
            .map { (pkg, list) ->
                PickerAppGroupData(
                    packageName = pkg,
                    appName = list.first().appName,
                    entries = list.sortedBy { it.label.lowercase() }
                )
            }
            .sortedBy { it.appName.lowercase() }
    }

    PickerGroupedSheet(
        title = title,
        searchPlaceholder = stringResource(R.string.search_widgets_placeholder),
        query = query,
        onQueryChange = { query = it },
        builtInItems = filteredBuiltIn,
        builtInKeyOf = { it.id },
        builtInCountLabel = { if (it == 1) "1 widget" else "$it widgets" },
        groups = groups,
        groupCountLabel = { if (it == 1) "1 widget" else "$it widgets" },
        groupFallbackIconRes = R.drawable.ic_widgets,
        entryKeyOf = { "witem_${it.providerInfo.provider.flattenToShortString()}" },
        appIconsByPackage = appIconsByPackage,
        isLoading = isLoading,
        loadingMessage = "Loading widgets…",
        loadingMoreMessage = "Loading app widgets…",
        emptyMessage = stringResource(R.string.no_widgets_found),
        keyPrefix = "w",
        onDismiss = onDismiss,
        builtInRow = { option ->
            PickerBuiltInOptionRow(
                label = option.label,
                subtitle = option.subtitle,
                iconRes = option.iconRes,
                iconBoxSize = 54.dp,
                iconSize = 26.dp,
                subtitleMaxLines = 2,
                cornerRadiusDp = 15,
                onClick = { hideImeAnd(option.onSelect) }
            )
        },
        entryRow = { item ->
            PickerGroupedEntryRow(
                label = item.label,
                subtitle = "${item.defaultColSpan}×${item.defaultRowSpan} cells",
                icon = item.preview,
                fallbackIconRes = R.drawable.ic_widgets,
                iconSize = 54.dp,
                iconCornerRadius = 10.dp,
                cornerRadiusDp = 15,
                onClick = { hideImeAnd { onSelectWidget(item) } }
            )
        }
    )
}

private sealed interface GroupedShortcutEntry {
    val stableKey: String
    val label: String

    data class AppShortcutEntry(val item: AvailableAppShortcutItem) : GroupedShortcutEntry {
        override val stableKey: String get() = "app_sc_${item.packageName}_${item.shortcutInfo.id}"
        override val label: String get() = item.label
    }

    data class CreateActivityEntry(val item: CreateShortcutActivityItem) : GroupedShortcutEntry {
        override val stableKey: String get() = "create_sc_${item.packageName}_${item.activityName}"
        override val label: String get() = item.label
    }
}

@Composable
fun ShortcutPickerDialog(
    title: String = "Add Shortcut",
    builtInShortcuts: List<LauncherBuiltinShortcutOption> = emptyList(),
    appShortcuts: List<AvailableAppShortcutItem>,
    createActivities: List<CreateShortcutActivityItem>,
    appIconsByPackage: Map<String, ImageBitmap?> = emptyMap(),
    hasShortcutPermission: Boolean,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSelectAppShortcut: (AvailableAppShortcutItem) -> Unit,
    onSelectCreateActivity: (CreateShortcutActivityItem) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val hideImeAnd = rememberHideImeAction()
    var query by remember { mutableStateOf("") }

    val filteredBuiltIn = remember(builtInShortcuts, query) {
        val q = query.trim()
        builtInShortcuts.filter { matchesBuiltinQuery(it.label, it.subtitle, it.searchKeywords, q) }
    }
    val groups = remember(appShortcuts, createActivities, query) {
        val q = query.trim()
        val byPkg = linkedMapOf<String, MutableList<GroupedShortcutEntry>>()
        val namesByPkg = hashMapOf<String, String>()
        appShortcuts.forEach { item ->
            if (matchesAppItemQuery(item.label, item.appName, item.packageName, q)) {
                namesByPkg.putIfAbsent(item.packageName, item.appName)
                byPkg.getOrPut(item.packageName) { mutableListOf() }.add(GroupedShortcutEntry.AppShortcutEntry(item))
            }
        }
        createActivities.forEach { item ->
            if (matchesAppItemQuery(item.label, item.appName, item.packageName, q)) {
                namesByPkg.putIfAbsent(item.packageName, item.appName)
                byPkg.getOrPut(item.packageName) { mutableListOf() }.add(GroupedShortcutEntry.CreateActivityEntry(item))
            }
        }
        byPkg.map { (pkg, list) ->
            PickerAppGroupData(
                packageName = pkg,
                appName = namesByPkg[pkg] ?: pkg,
                entries = list.sortedBy { it.label.lowercase() }
            )
        }.sortedBy { it.appName.lowercase() }
    }

    PickerGroupedSheet(
        title = title,
        searchPlaceholder = stringResource(R.string.search_shortcuts_placeholder),
        query = query,
        onQueryChange = { query = it },
        builtInItems = filteredBuiltIn,
        builtInKeyOf = { it.id },
        builtInCountLabel = { if (it == 1) "1 shortcut" else "$it shortcuts" },
        groups = groups,
        groupCountLabel = { if (it == 1) "1 shortcut" else "$it shortcuts" },
        groupFallbackIconRes = R.drawable.ic_shortcut,
        entryKeyOf = { it.stableKey },
        appIconsByPackage = appIconsByPackage,
        isLoading = isLoading,
        loadingMessage = "Loading shortcuts…",
        loadingMoreMessage = "Loading app shortcuts…",
        emptyMessage = stringResource(R.string.no_shortcuts_found),
        keyPrefix = "s",
        onDismiss = onDismiss,
        bannerContent = if (!hasShortcutPermission && !isLoading) {
            {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Set Minimal Launcher as your default Home app to list all app shortcuts. Custom shortcuts below are always available.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        } else {
            null
        },
        builtInRow = { option ->
            PickerBuiltInOptionRow(
                label = option.label,
                subtitle = option.subtitle,
                iconRes = option.iconRes,
                onClick = { hideImeAnd(option.onSelect) }
            )
        },
        entryRow = { entry ->
            when (entry) {
                is GroupedShortcutEntry.AppShortcutEntry -> PickerGroupedEntryRow(
                    label = entry.item.label,
                    icon = entry.item.icon,
                    fallbackIconRes = R.drawable.ic_shortcut,
                    onClick = { hideImeAnd { onSelectAppShortcut(entry.item) } }
                )
                is GroupedShortcutEntry.CreateActivityEntry -> PickerGroupedEntryRow(
                    label = entry.item.label,
                    subtitle = "Configure shortcut",
                    subtitleColor = palette.secondary,
                    icon = entry.item.icon,
                    fallbackIconRes = R.drawable.ic_add,
                    fallbackIconTint = palette.secondary,
                    onClick = { hideImeAnd { onSelectCreateActivity(entry.item) } }
                )
            }
        }
    )
}

@Composable
internal fun PickerAppGroupHeader(
    appName: String,
    countText: String,
    appIcon: ImageBitmap?,
    fallbackIconRes: Int,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (expanded) palette.cardSurfaceElevated else palette.cardSurfaceSubtle)
            .border(
                width = if (expanded) 1.dp else 0.75.dp,
                color = if (expanded) palette.primary.copy(alpha = 0.45f) else palette.borderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (appIcon != null) {
            Image(
                bitmap = appIcon,
                contentDescription = appName,
                modifier = Modifier
                    .size(30.dp)
                    .clip(rememberLauncherIconShape())
            )
        } else {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(rememberLauncherIconShape())
                    .background(palette.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(fallbackIconRes),
                    contentDescription = null,
                    tint = palette.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = appName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = countText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                maxLines = 1
            )
        }
        Icon(
            painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
            contentDescription = if (expanded) "Collapse" else "Expand",
            tint = palette.textSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}
