package com.anu.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import com.anu.launcher.data.ContactsRepository
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinDestination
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

private const val LAUNCHER_BUILTIN_GROUP_KEY = "__launcher_builtin__"

private data class WidgetAppGroup(
    val packageName: String,
    val appName: String,
    val items: List<WidgetProviderItem>
)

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
    val palette = LocalLauncherPalette.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val hideImeAnd: (() -> Unit) -> Unit = { action ->
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        action()
    }
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    var expandedPackages by remember {
        mutableStateOf(
            if (builtInWidgets.isNotEmpty()) setOf(LAUNCHER_BUILTIN_GROUP_KEY) else emptySet()
        )
    }

    val filteredBuiltIn = remember(builtInWidgets, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            builtInWidgets
        } else {
            builtInWidgets.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.subtitle.contains(trimmed, ignoreCase = true) ||
                    it.searchKeywords.contains(trimmed, ignoreCase = true) ||
                    "launcher".contains(trimmed, ignoreCase = true)
            }
        }
    }

    val groups = remember(widgets, query) {
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            widgets
        } else {
            widgets.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.appName.contains(trimmed, ignoreCase = true) ||
                    AppSearchMatcher.packageMatchRank(it.providerInfo.provider.packageName, trimmed) >= 0
            }
        }
        filtered
            .groupBy { it.providerInfo.provider.packageName }
            .map { (pkg, list) ->
                WidgetAppGroup(
                    packageName = pkg,
                    appName = list.first().appName,
                    items = list.sortedBy { it.label.lowercase() }
                )
            }
            .sortedBy { it.appName.lowercase() }
    }

    val isSearching = query.isNotBlank()
    val allGroupKeys = remember(filteredBuiltIn, groups) {
        buildSet {
            if (filteredBuiltIn.isNotEmpty()) add(LAUNCHER_BUILTIN_GROUP_KEY)
            groups.forEach { add(it.packageName) }
        }
    }
    val allExpanded = allGroupKeys.isNotEmpty() && allGroupKeys.all { it in expandedPackages }

    LauncherBottomSheetDialog(
        onDismiss = { hideImeAnd(onDismiss) },
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!isSearching && allGroupKeys.size > 1) {
                    TextButton(
                        onClick = {
                            expandedPackages = if (allExpanded) {
                                emptySet()
                            } else {
                                allGroupKeys
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (allExpanded) "Collapse all" else "Expand all",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }
                }
                IconButton(onClick = { hideImeAnd(onDismiss) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                state = queryState,
                modifier = Modifier.fillMaxWidth(),
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = MaterialTheme.shapes.medium,
                placeholder = { Text(stringResource(R.string.search_widgets_placeholder)) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { queryState.clearText() }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Clear search",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    null
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            when {
                isLoading && filteredBuiltIn.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                        LoadingIndicator(
                            color = palette.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Loading widgets…", color = palette.textSecondary)
                    }
                }
                !isLoading && filteredBuiltIn.isEmpty() && groups.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.no_widgets_found),
                            color = palette.textSecondary
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (filteredBuiltIn.isNotEmpty()) {
                            val launcherExpanded = isSearching || LAUNCHER_BUILTIN_GROUP_KEY in expandedPackages
                            val countText = if (filteredBuiltIn.size == 1) "1 widget" else "${filteredBuiltIn.size} widgets"
                            item(key = "wgrp_launcher_builtin") {
                                PickerAppGroupHeader(
                                    appName = "Launcher",
                                    countText = countText,
                                    appIcon = null,
                                    fallbackIconRes = R.drawable.ic_home,
                                    expanded = launcherExpanded,
                                    onToggle = {
                                        expandedPackages = if (LAUNCHER_BUILTIN_GROUP_KEY in expandedPackages) {
                                            expandedPackages - LAUNCHER_BUILTIN_GROUP_KEY
                                        } else {
                                            expandedPackages + LAUNCHER_BUILTIN_GROUP_KEY
                                        }
                                    }
                                )
                            }
                            if (launcherExpanded) {
                                items(
                                    items = filteredBuiltIn,
                                    key = { "wbuiltin_${it.id}" }
                                ) { option ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp)
                                            .clip(RoundedCornerShape(15.dp))
                                            .background(palette.cardSurfaceSubtle)
                                            .border(0.75.dp, palette.primary.copy(alpha = 0.35f), RoundedCornerShape(15.dp))
                                            .clickable { hideImeAnd(option.onSelect) }
                                            .padding(11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(palette.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(option.iconRes),
                                                contentDescription = option.label,
                                                tint = palette.onPrimaryContainer,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = option.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (isLoading) {
                                item(key = "wbuiltin_loading_more") {
                                    Text(
                                        text = "Loading app widgets…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        groups.forEach { group ->
                            val isExpanded = isSearching || group.packageName in expandedPackages
                            val appIcon = appIconsByPackage[group.packageName]
                            val countText = if (group.items.size == 1) "1 widget" else "${group.items.size} widgets"

                            item(key = "wgrp_${group.packageName}") {
                                PickerAppGroupHeader(
                                    appName = group.appName,
                                    countText = countText,
                                    appIcon = appIcon,
                                    fallbackIconRes = R.drawable.ic_widgets,
                                    expanded = isExpanded,
                                    onToggle = {
                                        expandedPackages = if (group.packageName in expandedPackages) {
                                            expandedPackages - group.packageName
                                        } else {
                                            expandedPackages + group.packageName
                                        }
                                    }
                                )
                            }

                            if (isExpanded) {
                                items(
                                    items = group.items,
                                    key = { "witem_${it.providerInfo.provider.flattenToShortString()}" }
                                ) { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp)
                                            .clip(RoundedCornerShape(15.dp))
                                            .background(palette.cardSurfaceSubtle)
                                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(15.dp))
                                            .clickable { hideImeAnd { onSelectWidget(item) } }
                                            .padding(11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (item.preview != null) {
                                            Image(
                                                bitmap = item.preview,
                                                contentDescription = item.label,
                                                modifier = Modifier
                                                    .size(54.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(palette.divider)
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(54.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(palette.borderSubtle),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_widgets),
                                                    contentDescription = null,
                                                    tint = palette.textPrimary
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${item.defaultColSpan}×${item.defaultRowSpan} cells",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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
    }
}

@Composable
fun ConfirmExternalPinDialog(
    isWidget: Boolean,
    title: String,
    sourceAppName: String,
    previewIcon: ImageBitmap?,
    currentPageIndex: Int,
    folders: List<LauncherFolder>,
    defaultFolderLocation: FolderLocation = FolderLocation.HOME,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)? = null,
    onDismiss: () -> Unit,
    onConfirm: (PinDestination) -> Unit
) {
    var pickingFolder by remember(title, isWidget) { mutableStateOf(false) }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text(
                    text = if (isWidget) "Add Widget?" else "Add Shortcut?",
                    style = MaterialTheme.typography.titleLarge,
                    color = LocalLauncherPalette.current.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(LocalLauncherPalette.current.cardSurfaceSubtle)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (previewIcon != null) {
                        Image(
                            bitmap = previewIcon,
                            contentDescription = title,
                            modifier = Modifier
                                .size(if (isWidget) 56.dp else 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(LocalLauncherPalette.current.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(if (isWidget) R.drawable.ic_widgets else R.drawable.ic_shortcut),
                                contentDescription = null,
                                tint = LocalLauncherPalette.current.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = LocalLauncherPalette.current.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (sourceAppName.isNotBlank()) {
                            Text(
                                text = "Requested by $sourceAppName",
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalLauncherPalette.current.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (pickingFolder) {
                    Text(
                        text = "Choose a folder",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalLauncherPalette.current.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FolderPickerWithCreateSection(
                        folders = folders,
                        defaultLocation = defaultFolderLocation,
                        currentPageIndex = currentPageIndex,
                        confirmActionLabel = "Create & Add",
                        onSelectFolder = { folder ->
                            onConfirm(PinDestination.FolderTarget(folder.id))
                        },
                        onCreateFolder = onCreateFolder,
                        listMaxHeight = 220.dp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { pickingFolder = false }) {
                            Text("Back")
                        }
                    }
                } else {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_home,
                        label = "Add to Home (Page ${currentPageIndex + 1})",
                        tint = LocalLauncherPalette.current.primary
                    ) {
                        onConfirm(PinDestination.HomePageTarget(currentPageIndex))
                    }

                    if (!isWidget) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_apps,
                            label = "Add to App Drawer",
                            tint = LocalLauncherPalette.current.tertiary
                        ) {
                            onConfirm(PinDestination.DrawerTarget)
                        }
                    }

                    if (folders.isNotEmpty() || onCreateFolder != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_folder_add,
                            label = "Add to a Folder",
                            tint = LocalLauncherPalette.current.secondary
                        ) {
                            pickingFolder = true
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                }
            }
    }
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

private data class ShortcutAppGroup(
    val packageName: String,
    val appName: String,
    val entries: List<GroupedShortcutEntry>
)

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
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val hideImeAnd: (() -> Unit) -> Unit = { action ->
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        action()
    }
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    var expandedPackages by remember {
        mutableStateOf(
            if (builtInShortcuts.isNotEmpty()) setOf(LAUNCHER_BUILTIN_GROUP_KEY) else emptySet()
        )
    }

    val filteredBuiltIn = remember(builtInShortcuts, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            builtInShortcuts
        } else {
            builtInShortcuts.filter {
                it.label.contains(q, ignoreCase = true) ||
                    it.subtitle.contains(q, ignoreCase = true) ||
                    it.searchKeywords.contains(q, ignoreCase = true) ||
                    "launcher".contains(q, ignoreCase = true)
            }
        }
    }

    val groups = remember(appShortcuts, createActivities, query) {
        val q = query.trim()
        val matchedAppSc = if (q.isEmpty()) {
            appShortcuts
        } else {
            appShortcuts.filter {
                it.label.contains(q, ignoreCase = true) ||
                    it.appName.contains(q, ignoreCase = true) ||
                    AppSearchMatcher.packageMatchRank(it.packageName, q) >= 0
            }
        }
        val matchedCreate = if (q.isEmpty()) {
            createActivities
        } else {
            createActivities.filter {
                it.label.contains(q, ignoreCase = true) ||
                    it.appName.contains(q, ignoreCase = true) ||
                    AppSearchMatcher.packageMatchRank(it.packageName, q) >= 0
            }
        }

        val byPkg = linkedMapOf<String, MutableList<GroupedShortcutEntry>>()
        val namesByPkg = hashMapOf<String, String>()

        matchedAppSc.forEach { item ->
            namesByPkg.putIfAbsent(item.packageName, item.appName)
            byPkg.getOrPut(item.packageName) { mutableListOf() }
                .add(GroupedShortcutEntry.AppShortcutEntry(item))
        }
        matchedCreate.forEach { item ->
            namesByPkg.putIfAbsent(item.packageName, item.appName)
            byPkg.getOrPut(item.packageName) { mutableListOf() }
                .add(GroupedShortcutEntry.CreateActivityEntry(item))
        }

        byPkg.map { (pkg, list) ->
            ShortcutAppGroup(
                packageName = pkg,
                appName = namesByPkg[pkg] ?: pkg,
                entries = list.sortedBy { it.label.lowercase() }
            )
        }.sortedBy { it.appName.lowercase() }
    }

    val isSearching = query.isNotBlank()
    val allGroupKeys = remember(filteredBuiltIn, groups) {
        buildSet {
            if (filteredBuiltIn.isNotEmpty()) add(LAUNCHER_BUILTIN_GROUP_KEY)
            groups.forEach { add(it.packageName) }
        }
    }
    val allExpanded = allGroupKeys.isNotEmpty() && allGroupKeys.all { it in expandedPackages }

    LauncherBottomSheetDialog(
        onDismiss = { hideImeAnd(onDismiss) },
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!isSearching && allGroupKeys.size > 1) {
                    TextButton(
                        onClick = {
                            expandedPackages = if (allExpanded) {
                                emptySet()
                            } else {
                                allGroupKeys
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (allExpanded) "Collapse all" else "Expand all",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }
                }
                IconButton(onClick = { hideImeAnd(onDismiss) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                state = queryState,
                modifier = Modifier.fillMaxWidth(),
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = MaterialTheme.shapes.medium,
                placeholder = { Text(stringResource(R.string.search_shortcuts_placeholder)) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { queryState.clearText() }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Clear search",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    null
                }
            )

            if (!hasShortcutPermission && !isLoading) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Set Minimal Launcher as your default Home app to list all app shortcuts. Custom shortcuts below are always available.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            when {
                isLoading && filteredBuiltIn.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                        LoadingIndicator(
                            color = palette.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Loading shortcuts…", color = palette.textSecondary)
                    }
                }

                !isLoading && filteredBuiltIn.isEmpty() && groups.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.no_shortcuts_found),
                            color = palette.textSecondary
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (filteredBuiltIn.isNotEmpty()) {
                            val launcherExpanded = isSearching || LAUNCHER_BUILTIN_GROUP_KEY in expandedPackages
                            val countText = if (filteredBuiltIn.size == 1) "1 shortcut" else "${filteredBuiltIn.size} shortcuts"
                            item(key = "sgrp_launcher_builtin") {
                                PickerAppGroupHeader(
                                    appName = "Launcher",
                                    countText = countText,
                                    appIcon = null,
                                    fallbackIconRes = R.drawable.ic_home,
                                    expanded = launcherExpanded,
                                    onToggle = {
                                        expandedPackages = if (LAUNCHER_BUILTIN_GROUP_KEY in expandedPackages) {
                                            expandedPackages - LAUNCHER_BUILTIN_GROUP_KEY
                                        } else {
                                            expandedPackages + LAUNCHER_BUILTIN_GROUP_KEY
                                        }
                                    }
                                )
                            }
                            if (launcherExpanded) {
                                items(
                                    items = filteredBuiltIn,
                                    key = { "sbuiltin_${it.id}" }
                                ) { option ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.cardSurfaceSubtle)
                                            .border(0.75.dp, palette.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                            .clickable { hideImeAnd(option.onSelect) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(palette.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(option.iconRes),
                                                contentDescription = option.label,
                                                tint = palette.onPrimaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (option.subtitle.isNotBlank()) {
                                                Text(
                                                    text = option.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (isLoading) {
                                item(key = "sbuiltin_loading_more") {
                                    Text(
                                        text = "Loading app shortcuts…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        groups.forEach { group ->
                            val isExpanded = isSearching || group.packageName in expandedPackages
                            val appIcon = appIconsByPackage[group.packageName]
                            val countText = if (group.entries.size == 1) "1 shortcut" else "${group.entries.size} shortcuts"

                            item(key = "sgrp_${group.packageName}") {
                                PickerAppGroupHeader(
                                    appName = group.appName,
                                    countText = countText,
                                    appIcon = appIcon,
                                    fallbackIconRes = R.drawable.ic_shortcut,
                                    expanded = isExpanded,
                                    onToggle = {
                                        expandedPackages = if (group.packageName in expandedPackages) {
                                            expandedPackages - group.packageName
                                        } else {
                                            expandedPackages + group.packageName
                                        }
                                    }
                                )
                            }

                            if (isExpanded) {
                                items(
                                    items = group.entries,
                                    key = { it.stableKey }
                                ) { entry ->
                                    when (entry) {
                                        is GroupedShortcutEntry.AppShortcutEntry -> {
                                            val item = entry.item
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 10.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(palette.cardSurfaceSubtle)
                                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                                    .clickable { hideImeAnd { onSelectAppShortcut(item) } }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (item.icon != null) {
                                                    Image(
                                                        bitmap = item.icon,
                                                        contentDescription = item.label,
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(RoundedCornerShape(9.dp))
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(RoundedCornerShape(9.dp))
                                                            .background(palette.borderSubtle),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(R.drawable.ic_shortcut),
                                                            contentDescription = null,
                                                            tint = palette.textPrimary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text(
                                                    text = item.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }

                                        is GroupedShortcutEntry.CreateActivityEntry -> {
                                            val item = entry.item
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 10.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(palette.cardSurfaceSubtle)
                                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                                    .clickable { hideImeAnd { onSelectCreateActivity(item) } }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (item.icon != null) {
                                                    Image(
                                                        bitmap = item.icon,
                                                        contentDescription = item.label,
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(RoundedCornerShape(9.dp))
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(RoundedCornerShape(9.dp))
                                                            .background(palette.borderSubtle),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(R.drawable.ic_add),
                                                            contentDescription = null,
                                                            tint = palette.secondary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.label,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Medium,
                                                        color = palette.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "Configure shortcut",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.secondary,
                                                        maxLines = 1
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
            }
        }
    }
}

@Composable
private fun PickerAppGroupHeader(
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
                    .clip(RoundedCornerShape(8.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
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

@Composable
fun ContactPickerDialog(
    title: String = "Add Contact",
    contacts: List<ContactInfo>,
    hasContactsPermission: Boolean,
    isLoading: Boolean,
    iconShape: IconShapeOption,
    onDismiss: () -> Unit,
    onRequestPermission: () -> Unit,
    onCreateNewContact: () -> Unit,
    onSelectContact: (ContactInfo) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val hideImeAnd: (() -> Unit) -> Unit = { action ->
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        action()
    }
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()

    val filtered = remember(contacts, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            contacts
        } else {
            contacts.filter {
                it.displayName.contains(q, ignoreCase = true) ||
                    (it.primaryPhone?.contains(q, ignoreCase = true) == true)
            }
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = { hideImeAnd(onDismiss) },
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { hideImeAnd(onDismiss) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.cancel),
                            tint = palette.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Prominent "Create new contact" action right inside the picker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.primaryContainer)
                        .border(0.75.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .clickable { onCreateNewContact() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.create_contact),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onPrimaryContainer
                        )
                        Text(
                            text = "Save a new contact and place it here",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!hasContactsPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Grant Contacts permission to pick existing contacts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(onClick = onRequestPermission) {
                                Text("Grant Contacts access", color = palette.primary)
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        state = queryState,
                        modifier = Modifier.fillMaxWidth(),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        shape = MaterialTheme.shapes.medium,
                        placeholder = { Text(stringResource(R.string.search_contacts_placeholder)) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { queryState.clearText() }, modifier = Modifier.size(30.dp)) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = "Clear search",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else {
                            null
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        isLoading -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                                LoadingIndicator(
                                    color = palette.primary,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Loading contacts…", color = palette.textSecondary)
                            }
                        }
                        filtered.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.no_contacts_found),
                                    color = palette.textSecondary
                                )
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(
                                    items = filtered,
                                    key = { it.lookupKey }
                                ) { contact ->
                                    val rowContext = LocalContext.current
                                    var rowPhoto by remember(contact.lookupKey, contact.photoUri, iconShape) {
                                        mutableStateOf(
                                            contact.photo ?: contact.photoUri?.let { uri ->
                                                ContactsRepository.getCachedPickerPhoto(rowContext, uri, iconShape)
                                            }
                                        )
                                    }
                                    LaunchedEffect(contact.lookupKey, contact.photoUri, iconShape) {
                                        if (rowPhoto == null && !contact.photoUri.isNullOrBlank()) {
                                            rowPhoto = ContactsRepository.loadSingleContactPhoto(
                                                context = rowContext,
                                                photoUri = contact.photoUri,
                                                iconShape = iconShape
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.cardSurfaceSubtle)
                                            .clickable { hideImeAnd { onSelectContact(contact) } }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ContactAvatarIcon(
                                            displayName = contact.displayName,
                                            photo = rowPhoto,
                                            size = 38.dp,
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
                                            if (!contact.primaryPhone.isNullOrBlank()) {
                                                Text(
                                                    text = contact.primaryPhone,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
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
    }
}
