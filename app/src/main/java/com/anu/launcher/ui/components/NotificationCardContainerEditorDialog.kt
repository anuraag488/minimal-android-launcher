package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.CompactChipConfig
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationCardContainerConfig
import com.anu.launcher.model.NotificationCardContainerSource
import com.anu.launcher.model.NotificationCardContainerSortMode
import com.anu.launcher.model.NotificationCardContainerStyle
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationCardContainerEditorDialog(
    existing: NotificationCardItemContainer?,
    launcherState: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onSave: (NotificationCardItemContainer) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var enabled by remember(existing) { mutableStateOf(existing?.enabled ?: true) }
    var selectedSources by remember(existing) {
        mutableStateOf(
            existing?.sources?.takeIf { it.isNotEmpty() } ?: listOf(NotificationCardContainerSource.PINNED)
        )
    }
    var style by remember(existing) { mutableStateOf(existing?.style ?: NotificationCardContainerStyle.GRID) }
    var columns by remember(existing) {
        mutableIntStateOf(existing?.columns ?: NotificationCardContainerConfig.DEFAULT_COLUMNS)
    }
    var maxItems by remember(existing) {
        mutableIntStateOf(existing?.maxItems ?: NotificationCardContainerConfig.DEFAULT_MAX_ITEMS)
    }
    var showHeader by remember(existing) { mutableStateOf(existing?.showHeader ?: true) }
    var autoCollapse by remember(existing) { mutableStateOf((existing?.autoCollapse ?: false) && (existing?.showHeader ?: true)) }
    var pinnedAtTop by remember(existing) { mutableStateOf(existing?.pinnedAtTop ?: false) }
    var includeApps by remember(existing) { mutableStateOf(existing?.includeApps ?: true) }
    var includeShortcuts by remember(existing) { mutableStateOf(existing?.includeShortcuts ?: true) }
    var includeContacts by remember(existing) { mutableStateOf(existing?.includeContacts ?: true) }
    var includeFolders by remember(existing) { mutableStateOf(existing?.includeFolders ?: true) }
    var manualTokens by remember(existing) { mutableStateOf(existing?.manualItemTokens ?: emptyList()) }
    var sortMode by remember(existing) {
        mutableStateOf(existing?.sortMode ?: NotificationCardContainerSortMode.SOURCE_ORDER)
    }
    var customItemOrder by remember(existing) { mutableStateOf(existing?.customItemOrder ?: emptyList()) }
    var excludeShownAbove by remember(existing) { mutableStateOf(existing?.excludeShownAbove ?: false) }
    var excludedContainerIds by remember(existing) { mutableStateOf(existing?.excludedContainerIds ?: emptyList()) }
    var excludedSources by remember(existing) { mutableStateOf(existing?.excludedSources ?: emptyList()) }
    var excludeHomeApps by remember(existing) { mutableStateOf(existing?.excludeHomeApps ?: false) }
    var excludeFolderItems by remember(existing) { mutableStateOf(existing?.excludeFolderItems ?: false) }
    var excludedItemTokens by remember(existing) { mutableStateOf(existing?.excludedItemTokens ?: emptyList()) }
    var chipSizePercent by remember(existing) { mutableStateOf(existing?.chipSizePercent) }
    var chipColumns by remember(existing) {
        mutableIntStateOf(
            CompactChipConfig.sanitizeColumns(existing?.chipColumns ?: CompactChipConfig.DEFAULT_COLUMNS)
        )
    }
    var sourceMaxItems by remember(existing) {
        mutableStateOf(
            if (existing != null && existing.sources.size >= 2 && existing.sourceMaxItems.isNotEmpty()) {
                existing.sourceMaxItems
            } else {
                emptyMap()
            }
        )
    }
    var selectedSourceFolderIds by remember(existing) {
        mutableStateOf(existing?.sourceFolderIds ?: emptyList())
    }
    var folderSourceSearch by remember { mutableStateOf("") }
    var showExcludedItemsPicker by remember { mutableStateOf(false) }
    var excludeItemSearch by remember { mutableStateOf("") }
    var manualSearch by remember { mutableStateOf("") }
    val notifiedAppKeys = LocalNotifiedAppKeys.current
    val otherContainers = remember(launcherState.notificationCardContainers, existing?.id) {
        launcherState.notificationCardContainers.filter { it.id != existing?.id }
    }

    val resolvedTitle = title.trim().ifEmpty {
        if (selectedSources == listOf(NotificationCardContainerSource.FOLDER_CONTENTS) && selectedSourceFolderIds.isNotEmpty()) {
            val names = selectedSourceFolderIds.mapNotNull { fid ->
                launcherState.resolveFolder(fid, appsByKey.keys, notifiedAppKeys = notifiedAppKeys)?.name
            }
            names.take(2).joinToString(" & ").ifEmpty { "Folder contents" }
        } else {
            selectedSources.joinToString(" & ") { it.label }.ifEmpty { "Quick Items" }
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (existing != null) "Edit Quick Container" else "New Quick Container",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Container title") },
                    placeholder = { Text(resolvedTitle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Included sources (combine one or more)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotificationCardContainerSource.entries.forEach { src ->
                        val isSel = src in selectedSources
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable {
                                    val nextSources = if (isSel) {
                                        if (selectedSources.size > 1) selectedSources - src else selectedSources
                                    } else {
                                        selectedSources + src
                                    }
                                    selectedSources = nextSources
                                    if (!isSel && src == NotificationCardContainerSource.FOLDER_CONTENTS && selectedSourceFolderIds.isEmpty()) {
                                        launcherState.folders.values
                                            .minByOrNull { it.name.lowercase() }
                                            ?.let { firstFolder -> selectedSourceFolderIds = listOf(firstFolder.id) }
                                    }
                                    if (sourceMaxItems.isNotEmpty()) {
                                        sourceMaxItems = NotificationCardContainerConfig.syncSourceSplitForSources(
                                            nextSources = nextSources,
                                            current = sourceMaxItems,
                                            totalMax = maxItems
                                        )
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = src.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) palette.onPrimaryContainer else palette.textSecondary
                            )
                        }
                    }
                }

                if (selectedSources.size >= 2 && sortMode == NotificationCardContainerSortMode.SOURCE_ORDER) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Source order",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        selectedSources.forEachIndexed { idx, src ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${src.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val mut = selectedSources.toMutableList()
                                            mut.add(idx - 1, mut.removeAt(idx))
                                            selectedSources = mut
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_up),
                                        contentDescription = "Move source up",
                                        tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < selectedSources.lastIndex) {
                                            val mut = selectedSources.toMutableList()
                                            mut.add(idx + 1, mut.removeAt(idx))
                                            selectedSources = mut
                                        }
                                    },
                                    enabled = idx < selectedSources.lastIndex,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_arrow_down),
                                        contentDescription = "Move source down",
                                        tint = if (idx < selectedSources.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (NotificationCardContainerSource.FOLDER_CONTENTS in selectedSources) {
                    val userFoldersSorted = remember(launcherState.folders) {
                        launcherState.folders.values.sortedBy { it.name.lowercase() }
                    }
                    val filteredFolders = remember(userFoldersSorted, folderSourceSearch) {
                        val q = folderSourceSearch.trim()
                        if (q.isEmpty()) userFoldersSorted
                        else userFoldersSorted.filter { it.name.contains(q, ignoreCase = true) }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Select folder(s) (${selectedSourceFolderIds.size} selected)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            if (selectedSourceFolderIds.isNotEmpty()) {
                                TextButton(onClick = { selectedSourceFolderIds = emptyList() }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (userFoldersSorted.isEmpty()) {
                            Text(
                                text = "No folders created yet. Create a folder in the App Drawer or Home Screen first.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        } else {
                            if (selectedSourceFolderIds.size >= 2) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 120.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.cardSurfaceElevated)
                                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    selectedSourceFolderIds.forEachIndexed { idx, fid ->
                                        val f = launcherState.resolveFolder(fid, appsByKey.keys, notifiedAppKeys = notifiedAppKeys)
                                        val fname = f?.name ?: fid
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${idx + 1}.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.primary,
                                                modifier = Modifier.width(22.dp)
                                            )
                                            if (f != null) {
                                                FolderPreviewIcon(
                                                    folder = f,
                                                    appsByKey = appsByKey,
                                                    isLinked = false,
                                                    size = 20.dp,
                                                    iconShape = launcherState.settings.iconShape,
                                                    showNotificationBadge = false
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                            }
                                            Text(
                                                text = fname,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (idx > 0) {
                                                        val mut = selectedSourceFolderIds.toMutableList()
                                                        mut.add(idx - 1, mut.removeAt(idx))
                                                        selectedSourceFolderIds = mut
                                                    }
                                                },
                                                enabled = idx > 0,
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_up),
                                                    contentDescription = "Move up",
                                                    tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (idx < selectedSourceFolderIds.lastIndex) {
                                                        val mut = selectedSourceFolderIds.toMutableList()
                                                        mut.add(idx + 1, mut.removeAt(idx))
                                                        selectedSourceFolderIds = mut
                                                    }
                                                },
                                                enabled = idx < selectedSourceFolderIds.lastIndex,
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_arrow_down),
                                                    contentDescription = "Move down",
                                                    tint = if (idx < selectedSourceFolderIds.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { selectedSourceFolderIds = selectedSourceFolderIds - fid },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_close),
                                                    contentDescription = "Remove",
                                                    tint = palette.textMuted,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (userFoldersSorted.size > 6) {
                                OutlinedTextField(
                                    value = folderSourceSearch,
                                    onValueChange = { folderSourceSearch = it },
                                    placeholder = { Text("Search folders…") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                filteredFolders.forEach { folder ->
                                    val isChecked = folder.id in selectedSourceFolderIds
                                    val count = folder.appKeys.size +
                                        folder.shortcutIds.size +
                                        folder.contactLookupKeys.size +
                                        folder.childFolderIds.size
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedSourceFolderIds = if (isChecked) {
                                                    selectedSourceFolderIds - folder.id
                                                } else {
                                                    (selectedSourceFolderIds + folder.id).distinct()
                                                }
                                            }
                                            .padding(vertical = 3.dp, horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                selectedSourceFolderIds = if (checked) {
                                                    (selectedSourceFolderIds + folder.id).distinct()
                                                } else {
                                                    selectedSourceFolderIds - folder.id
                                                }
                                            }
                                        )
                                        FolderPreviewIcon(
                                            folder = folder,
                                            appsByKey = appsByKey,
                                            isLinked = false,
                                            size = 22.dp,
                                            iconShape = launcherState.settings.iconShape,
                                            showNotificationBadge = false
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = folder.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "$count item${if (count == 1) "" else "s"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (NotificationCardContainerSource.MANUAL in selectedSources) {
                    val manualCandidates = remember(launcherState, allApps) {
                        buildList<Triple<String, String, String>> {
                            launcherState.folders.values
                                .sortedBy { it.name.lowercase() }
                                .forEach { add(Triple("folder:${it.id}", it.name, "Folder")) }
                            launcherState.pinnedShortcuts.values
                                .sortedBy { it.label.lowercase() }
                                .forEach { add(Triple("shortcut:${it.id}", it.label, "Shortcut")) }
                            launcherState.cachedContacts.values
                                .sortedBy { it.displayName.lowercase() }
                                .forEach { add(Triple("contact:${it.lookupKey}", it.displayName, "Contact")) }
                            allApps
                                .sortedBy { it.label.lowercase() }
                                .forEach { add(Triple("app:${it.key}", it.label, "App")) }
                        }
                    }
                    val filteredCandidates = remember(manualCandidates, manualSearch) {
                        val q = manualSearch.trim()
                        if (q.isEmpty()) manualCandidates
                        else manualCandidates.mapNotNull { cand ->
                            val pkg = if (cand.first.startsWith("app:")) cand.first.removePrefix("app:").substringBefore('/') else ""
                            val rank = AppSearchMatcher.labelOrPackageMatchRank(cand.second, pkg, q)
                            if (rank >= 0) cand to rank else null
                        }.sortedWith(compareBy<Pair<Triple<String, String, String>, Int>> { it.second }.thenBy { it.first.second.lowercase() })
                            .map { it.first }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Manual picks (${manualTokens.size} selected)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            if (manualTokens.isNotEmpty()) {
                                TextButton(onClick = { manualTokens = emptyList() }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (manualTokens.isNotEmpty()) {
                            val labelByToken = remember(manualCandidates) {
                                manualCandidates.associate { it.first to it.second }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 150.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.cardSurfaceElevated)
                                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                manualTokens.forEachIndexed { idx, tok ->
                                    val lbl = labelByToken[tok] ?: tok.substringAfter(':')
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary,
                                            modifier = Modifier.width(22.dp)
                                        )
                                        ContainerTokenSmallIcon(
                                            token = tok,
                                            launcherState = launcherState,
                                            appsByKey = appsByKey,
                                            appIconByPackage = appIconByPackage,
                                            shortcutIcons = shortcutIcons,
                                            cachedContactPhotos = cachedContactPhotos
                                        )
                                        Text(
                                            text = lbl,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    val mut = manualTokens.toMutableList()
                                                    mut.add(idx - 1, mut.removeAt(idx))
                                                    manualTokens = mut
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_up),
                                                contentDescription = "Move up",
                                                tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (idx < manualTokens.lastIndex) {
                                                    val mut = manualTokens.toMutableList()
                                                    mut.add(idx + 1, mut.removeAt(idx))
                                                    manualTokens = mut
                                                }
                                            },
                                            enabled = idx < manualTokens.lastIndex,
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_down),
                                                contentDescription = "Move down",
                                                tint = if (idx < manualTokens.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { manualTokens = manualTokens - tok },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_close),
                                                contentDescription = "Remove",
                                                tint = palette.textMuted,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = manualSearch,
                            onValueChange = { manualSearch = it },
                            placeholder = { Text("Search apps, folders, shortcuts, contacts…") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filteredCandidates.take(80).forEach { (tok, lbl, kind) ->
                                val isChecked = tok in manualTokens
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            manualTokens = if (isChecked) manualTokens - tok else manualTokens + tok
                                        }
                                        .padding(vertical = 3.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = {
                                            manualTokens = if (it) (manualTokens + tok).distinct() else manualTokens - tok
                                        }
                                    )
                                    val iconShape = launcherState.settings.iconShape
                                    when {
                                        tok.startsWith("app:") -> appsByKey[tok.removePrefix("app:")]?.let { app ->
                                            AppIconImage(app = app, size = 22.dp, iconShape = iconShape)
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        tok.startsWith("shortcut:") -> launcherState.pinnedShortcuts[tok.removePrefix("shortcut:")]?.let { sc ->
                                            PinnedShortcutIcon(
                                                shortcut = sc,
                                                icon = shortcutIcons[sc.id],
                                                parentAppIcon = appIconByPackage[sc.packageName],
                                                size = 22.dp,
                                                iconShape = iconShape
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        tok.startsWith("contact:") -> launcherState.cachedContacts[tok.removePrefix("contact:")]?.let { c ->
                                            ContactAvatarIcon(
                                                displayName = c.displayName,
                                                photo = cachedContactPhotos[c.lookupKey],
                                                size = 22.dp,
                                                iconShape = iconShape,
                                                showBadge = false
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        tok.startsWith("folder:") -> launcherState.resolveFolder(tok.removePrefix("folder:"), appsByKey.keys, notifiedAppKeys = notifiedAppKeys)?.let { f ->
                                            FolderPreviewIcon(
                                                folder = f,
                                                appsByKey = appsByKey,
                                                isLinked = false,
                                                size = 22.dp,
                                                iconShape = iconShape
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                    }
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = kind,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Include item types",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                Text(
                    text = "Choose which item types can appear in this container (applies to Recently Used, Most Used, Folder contents, etc.)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsFilterChip(
                        label = "Apps",
                        iconRes = R.drawable.ic_apps,
                        selected = includeApps,
                        onClick = { includeApps = !includeApps },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsFilterChip(
                        label = "Shortcuts",
                        iconRes = R.drawable.ic_shortcut,
                        selected = includeShortcuts,
                        onClick = { includeShortcuts = !includeShortcuts },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsFilterChip(
                        label = "Contacts",
                        iconRes = R.drawable.ic_person,
                        selected = includeContacts,
                        onClick = { includeContacts = !includeContacts },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsFilterChip(
                        label = "Folders",
                        iconRes = R.drawable.ic_folder,
                        selected = includeFolders,
                        onClick = { includeFolders = !includeFolders },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!includeApps && !includeShortcuts && !includeContacts && !includeFolders) {
                    Text(
                        text = "Select at least one item type to show items in this container.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.danger
                    )
                }

                Text(
                    text = "Item sort order",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotificationCardContainerSortMode.entries.forEach { mode ->
                        val isSel = mode == sortMode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable { sortMode = mode }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) palette.onPrimaryContainer else palette.textSecondary
                            )
                        }
                    }
                }

                if (sortMode == NotificationCardContainerSortMode.CUSTOM) {
                    val previewBridge = remember(
                        launcherState,
                        allApps,
                        appsByKey,
                        appIconByPackage,
                        shortcutIcons,
                        cachedContactPhotos,
                        notifiedAppKeys
                    ) {
                        NotificationCardQuickHubBridge(
                            launcherState = launcherState,
                            allApps = allApps,
                            appsByKey = appsByKey,
                            appIconByPackage = appIconByPackage,
                            shortcutIcons = shortcutIcons,
                            cachedContactPhotos = cachedContactPhotos,
                            notifiedAppKeys = notifiedAppKeys
                        )
                    }
                    val customPreviewItems = remember(
                        selectedSources,
                        selectedSourceFolderIds,
                        manualTokens,
                        customItemOrder,
                        maxItems,
                        excludedSources,
                        excludeHomeApps,
                        excludeFolderItems,
                        excludedItemTokens,
                        includeApps,
                        includeShortcuts,
                        includeContacts,
                        includeFolders,
                        previewBridge
                    ) {
                        resolveQuickHubItems(
                            container = NotificationCardItemContainer(
                                id = existing?.id ?: "preview",
                                title = resolvedTitle,
                                sources = selectedSources,
                                maxItems = maxItems,
                                manualItemTokens = manualTokens,
                                sortMode = NotificationCardContainerSortMode.CUSTOM,
                                customItemOrder = customItemOrder,
                                excludedSources = excludedSources,
                                excludeHomeApps = excludeHomeApps,
                                excludeFolderItems = excludeFolderItems,
                                excludedItemTokens = excludedItemTokens,
                                sourceFolderIds = selectedSourceFolderIds,
                                includeApps = includeApps,
                                includeShortcuts = includeShortcuts,
                                includeContacts = includeContacts,
                                includeFolders = includeFolders
                            ),
                            bridge = previewBridge,
                            applyMaxLimit = false
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Custom order (${customPreviewItems.size} items)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            if (customPreviewItems.size >= 2) {
                                TextButton(
                                    onClick = {
                                        customItemOrder = customPreviewItems
                                            .sortedBy { it.label.lowercase() }
                                            .map { it.uniqueKey }
                                    }
                                ) {
                                    Text("Sort A–Z", color = palette.primary, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (customPreviewItems.isEmpty()) {
                            Text(
                                text = "No items currently available from the selected sources.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                customPreviewItems.forEachIndexed { idx, tile ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary,
                                            modifier = Modifier.width(24.dp)
                                        )
                                        ContainerTokenSmallIcon(
                                            token = tile.uniqueKey,
                                            launcherState = launcherState,
                                            appsByKey = appsByKey,
                                            appIconByPackage = appIconByPackage,
                                            shortcutIcons = shortcutIcons,
                                            cachedContactPhotos = cachedContactPhotos
                                        )
                                        Text(
                                            text = tile.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    val orderedKeys = customPreviewItems.map { it.uniqueKey }.toMutableList()
                                                    orderedKeys.add(idx - 1, orderedKeys.removeAt(idx))
                                                    customItemOrder = orderedKeys
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_up),
                                                contentDescription = "Move up",
                                                tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (idx < customPreviewItems.lastIndex) {
                                                    val orderedKeys = customPreviewItems.map { it.uniqueKey }.toMutableList()
                                                    orderedKeys.add(idx + 1, orderedKeys.removeAt(idx))
                                                    customItemOrder = orderedKeys
                                                }
                                            },
                                            enabled = idx < customPreviewItems.lastIndex,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_arrow_down),
                                                contentDescription = "Move down",
                                                tint = if (idx < customPreviewItems.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.4f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Exclusions & deduplication",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingToggleRow(
                        title = "Hide items already shown above",
                        subtitle = "Skip items displayed in containers above this one and backfill with next items",
                        checked = excludeShownAbove,
                        onCheckedChange = { excludeShownAbove = it }
                    )

                    SettingToggleRow(
                        title = "Hide Home screen apps",
                        subtitle = "Exclude apps already placed on Home pages or Home folders",
                        checked = excludeHomeApps,
                        onCheckedChange = { excludeHomeApps = it }
                    )

                    SettingToggleRow(
                        title = "Hide items inside folders",
                        subtitle = "Exclude apps, shortcuts, contacts & nested folders already inside a folder",
                        checked = excludeFolderItems,
                        onCheckedChange = { excludeFolderItems = it }
                    )

                    if (otherContainers.isNotEmpty()) {
                        Text(
                            text = "Exclude specific containers",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            otherContainers.forEach { other ->
                                val isEx = other.id in excludedContainerIds
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (isEx) palette.dangerContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isEx) 1.5.dp else 1.dp,
                                            color = if (isEx) palette.danger else palette.borderSubtle,
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                        .clickable {
                                            excludedContainerIds = if (isEx) {
                                                excludedContainerIds - other.id
                                            } else {
                                                excludedContainerIds + other.id
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = if (isEx) "✕ ${other.title}" else other.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isEx) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isEx) Color.White else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    val excludableSources = remember(selectedSources) {
                        NotificationCardContainerSource.entries.filter {
                            it != NotificationCardContainerSource.MANUAL &&
                                it != NotificationCardContainerSource.FOLDER_CONTENTS &&
                                it !in selectedSources
                        }
                    }
                    if (excludableSources.isNotEmpty()) {
                        Text(
                            text = "Exclude sources",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            excludableSources.forEach { src ->
                                val isEx = src in excludedSources
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (isEx) palette.dangerContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isEx) 1.5.dp else 1.dp,
                                            color = if (isEx) palette.danger else palette.borderSubtle,
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                        .clickable {
                                            excludedSources = if (isEx) excludedSources - src else excludedSources + src
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = if (isEx) "✕ ${src.label}" else src.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isEx) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isEx) Color.White else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showExcludedItemsPicker = !showExcludedItemsPicker }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (excludedItemTokens.isNotEmpty()) {
                                "Hide specific items (${excludedItemTokens.size} hidden)"
                            } else {
                                "Hide specific items…"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primary
                        )
                        Icon(
                            painter = painterResource(if (showExcludedItemsPicker) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (showExcludedItemsPicker) {
                        val excludeCandidates = remember(launcherState, allApps) {
                            buildList<Triple<String, String, String>> {
                                launcherState.folders.values
                                    .sortedBy { it.name.lowercase() }
                                    .forEach { add(Triple("folder:${it.id}", it.name, "Folder")) }
                                launcherState.pinnedShortcuts.values
                                    .sortedBy { it.label.lowercase() }
                                    .forEach { add(Triple("shortcut:${it.id}", it.label, "Shortcut")) }
                                launcherState.cachedContacts.values
                                    .sortedBy { it.displayName.lowercase() }
                                    .forEach { add(Triple("contact:${it.lookupKey}", it.displayName, "Contact")) }
                                allApps
                                    .sortedBy { it.label.lowercase() }
                                    .forEach { add(Triple("app:${it.key}", it.label, "App")) }
                            }
                        }
                        val filteredExcludeCandidates = remember(excludeCandidates, excludeItemSearch, excludedItemTokens) {
                            val q = excludeItemSearch.trim()
                            val baseList = if (q.isEmpty()) {
                                excludeCandidates.sortedByDescending { it.first in excludedItemTokens }
                            } else {
                                excludeCandidates.mapNotNull { cand ->
                                    val pkg = if (cand.first.startsWith("app:")) cand.first.removePrefix("app:").substringBefore('/') else ""
                                    val rank = AppSearchMatcher.labelOrPackageMatchRank(cand.second, pkg, q)
                                    if (rank >= 0) cand to rank else null
                                }.sortedWith(
                                    compareBy<Pair<Triple<String, String, String>, Int>> { it.second }
                                        .thenBy { it.first.second.lowercase() }
                                ).map { it.first }
                            }
                            baseList
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = excludeItemSearch,
                                onValueChange = { excludeItemSearch = it },
                                placeholder = { Text("Search items to hide…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (excludedItemTokens.isNotEmpty()) {
                                TextButton(onClick = { excludedItemTokens = emptyList() }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 160.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filteredExcludeCandidates.take(60).forEach { (tok, lbl, kind) ->
                                val isHidden = tok in excludedItemTokens
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            excludedItemTokens = if (isHidden) {
                                                excludedItemTokens - tok
                                            } else {
                                                (excludedItemTokens + tok).distinct()
                                            }
                                        }
                                        .padding(vertical = 2.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isHidden,
                                        onCheckedChange = { checked ->
                                            excludedItemTokens = if (checked) {
                                                (excludedItemTokens + tok).distinct()
                                            } else {
                                                excludedItemTokens - tok
                                            }
                                        }
                                    )
                                    ContainerTokenSmallIcon(
                                        token = tok,
                                        launcherState = launcherState,
                                        appsByKey = appsByKey,
                                        appIconByPackage = appIconByPackage,
                                        shortcutIcons = shortcutIcons,
                                        cachedContactPhotos = cachedContactPhotos
                                    )
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = kind,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Layout style",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationCardContainerStyle.entries.forEach { option ->
                        val isSel = option == style
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { style = option }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) palette.onPrimaryContainer else palette.textPrimary
                            )
                        }
                    }
                }

                if (style == NotificationCardContainerStyle.GRID) {
                    GridStepperRow(
                        title = "Grid columns",
                        value = columns,
                        min = NotificationCardContainerConfig.MIN_COLUMNS,
                        max = NotificationCardContainerConfig.MAX_COLUMNS,
                        onChange = { columns = it }
                    )
                }

                if (style == NotificationCardContainerStyle.CHIPS) {
                    GridStepperRow(
                        title = if (chipColumns == CompactChipConfig.AUTO_COLUMNS) "Chip columns (Auto)" else "Chip columns",
                        value = chipColumns,
                        min = CompactChipConfig.AUTO_COLUMNS,
                        max = CompactChipConfig.MAX_COLUMNS,
                        step = 1,
                        onChange = { chipColumns = it }
                    )
                    val globalChipSize = launcherState.settings.compactChipSizePercent
                    val effectiveChipSize = chipSizePercent ?: globalChipSize
                    SettingSliderRow(
                        title = "Compact chip size",
                        subtitle = if (chipSizePercent == null) {
                            "Using global chip size ($globalChipSize%)"
                        } else {
                            "Custom override for this container (global is $globalChipSize%)"
                        },
                        value = effectiveChipSize,
                        min = CompactChipConfig.MIN_SIZE_PERCENT,
                        max = CompactChipConfig.MAX_SIZE_PERCENT,
                        step = CompactChipConfig.SIZE_STEP_PERCENT,
                        valueSuffix = "%",
                        onValueChange = { chipSizePercent = it }
                    )
                    if (chipSizePercent != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { chipSizePercent = null }) {
                                Text(
                                    text = "Use global ($globalChipSize%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary
                                )
                            }
                        }
                    }
                }

                GridStepperRow(
                    title = if (maxItems == 0) "Max items (All)" else "Max items",
                    value = maxItems,
                    min = NotificationCardContainerConfig.MIN_MAX_ITEMS,
                    max = NotificationCardContainerConfig.MAX_MAX_ITEMS,
                    step = 1,
                    onChange = { newMax ->
                        maxItems = newMax
                        if (selectedSources.size >= 2 && sourceMaxItems.isNotEmpty()) {
                            if (newMax > 0) {
                                sourceMaxItems = NotificationCardContainerConfig.rescaleSourceSplitToTotal(
                                    sources = selectedSources,
                                    current = sourceMaxItems,
                                    newTotal = newMax
                                )
                            }
                        }
                    }
                )

                if (selectedSources.size >= 2) {
                    val splitEnabled = sourceMaxItems.isNotEmpty()
                    SettingToggleRow(
                        title = "Split items per source",
                        subtitle = if (maxItems > 0) {
                            "Balance slots per source totaling $maxItems (shortfalls auto-fill from other sources)"
                        } else {
                            "Set an optional max cap for each source individually (0 = All)"
                        },
                        checked = splitEnabled,
                        onCheckedChange = { enable ->
                            sourceMaxItems = if (enable) {
                                NotificationCardContainerConfig.buildBalancedSourceSplit(selectedSources, maxItems)
                            } else {
                                emptyMap()
                            }
                        }
                    )

                    if (splitEnabled) {
                        val effectiveSplit = if (maxItems > 0) {
                            val sum = selectedSources.sumOf { (sourceMaxItems[it] ?: 0).coerceAtLeast(0) }
                            if (sum == maxItems) {
                                sourceMaxItems
                            } else {
                                NotificationCardContainerConfig.rescaleSourceSplitToTotal(
                                    sources = selectedSources,
                                    current = sourceMaxItems,
                                    newTotal = maxItems
                                )
                            }
                        } else {
                            sourceMaxItems
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (maxItems > 0) {
                                        "Per-source quota (total = $maxItems)"
                                    } else {
                                        "Per-source limits (0 = All)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary
                                )
                                if (maxItems > 0) {
                                    TextButton(
                                        onClick = {
                                            sourceMaxItems = NotificationCardContainerConfig.buildBalancedSourceSplit(
                                                selectedSources,
                                                maxItems
                                            )
                                        }
                                    ) {
                                        Text(
                                            text = "Balance",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary
                                        )
                                    }
                                }
                            }
                            selectedSources.forEach { src ->
                                val qVal = effectiveSplit[src] ?: 0
                                val qMax = if (maxItems > 0) maxItems else NotificationCardContainerConfig.MAX_MAX_ITEMS
                                GridStepperRow(
                                    title = if (maxItems == 0 && qVal == 0) "${src.label} (All)" else src.label,
                                    value = qVal,
                                    min = 0,
                                    max = qMax,
                                    step = 1,
                                    onChange = { nextVal ->
                                        sourceMaxItems = NotificationCardContainerConfig.adjustLinkedSourceQuota(
                                            sources = selectedSources,
                                            current = effectiveSplit,
                                            changedSource = src,
                                            requestedValue = nextVal,
                                            totalMax = maxItems
                                        )
                                    }
                                )
                            }
                            if (maxItems > 0) {
                                Text(
                                    text = "Adjusting one source automatically rebalances the others. If a source has fewer unique items available, other sources backfill the leftover slots.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }

                SettingToggleRow(
                    title = "Show container header",
                    subtitle = "Show collapsible title bar with item count above this container",
                    checked = showHeader,
                    onCheckedChange = {
                        showHeader = it
                        if (!it) autoCollapse = false
                    }
                )

                SettingToggleRow(
                    title = "Pin at top",
                    subtitle = "Keep this container fixed at the top of Smart Hub while scrolling other sections",
                    checked = pinnedAtTop,
                    onCheckedChange = { pinnedAtTop = it }
                )

                SettingToggleRow(
                    title = "Auto-collapse container",
                    subtitle = "Start collapsed and automatically collapse after launching an item or returning Home",
                    checked = autoCollapse,
                    onCheckedChange = {
                        autoCollapse = it
                        if (it) showHeader = true
                    }
                )

                SettingToggleRow(
                    title = "Enabled",
                    subtitle = "Display this container inside Smart Hub",
                    checked = enabled,
                    onCheckedChange = { enabled = it }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = {
                        onSave(
                            NotificationCardItemContainer(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                title = resolvedTitle,
                                enabled = enabled,
                                sources = selectedSources,
                                style = style,
                                columns = columns,
                                maxItems = maxItems,
                                showHeader = showHeader,
                                manualItemTokens = manualTokens,
                                sortMode = sortMode,
                                customItemOrder = customItemOrder,
                                excludeShownAbove = excludeShownAbove,
                                excludedContainerIds = excludedContainerIds.filter { it != existing?.id },
                                excludedSources = excludedSources.filter { it !in selectedSources },
                                excludeHomeApps = excludeHomeApps,
                                excludeFolderItems = excludeFolderItems,
                                excludedItemTokens = excludedItemTokens,
                                chipSizePercent = if (style == NotificationCardContainerStyle.CHIPS) chipSizePercent else null,
                                chipColumns = if (style == NotificationCardContainerStyle.CHIPS) {
                                    CompactChipConfig.sanitizeColumns(chipColumns)
                                } else {
                                    CompactChipConfig.DEFAULT_COLUMNS
                                },
                                sourceMaxItems = if (selectedSources.size >= 2 && sourceMaxItems.isNotEmpty()) {
                                    if (maxItems > 0) {
                                        NotificationCardContainerConfig.rescaleSourceSplitToTotal(
                                            sources = selectedSources,
                                            current = sourceMaxItems,
                                            newTotal = maxItems
                                        )
                                    } else {
                                        LinkedHashMap<NotificationCardContainerSource, Int>().apply {
                                            selectedSources.forEach { src ->
                                                put(
                                                    src,
                                                    (sourceMaxItems[src] ?: 0).coerceIn(
                                                        0,
                                                        NotificationCardContainerConfig.MAX_MAX_ITEMS
                                                    )
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    emptyMap()
                                },
                                sourceFolderIds = if (NotificationCardContainerSource.FOLDER_CONTENTS in selectedSources) {
                                    selectedSourceFolderIds.distinct()
                                } else {
                                    emptyList()
                                },
                                autoCollapse = autoCollapse && showHeader,
                                pinnedAtTop = pinnedAtTop,
                                includeApps = includeApps,
                                includeShortcuts = includeShortcuts,
                                includeContacts = includeContacts,
                                includeFolders = includeFolders
                            )
                        )
                    }
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}
@Composable
private fun ContainerTokenSmallIcon(
    token: String,
    launcherState: LauncherState,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>
) {
    val iconShape = launcherState.settings.iconShape
    when {
        token.startsWith("app:") -> appsByKey[token.removePrefix("app:")]?.let { app ->
            AppIconImage(app = app, size = 20.dp, iconShape = iconShape)
            Spacer(modifier = Modifier.width(8.dp))
        }
        token.startsWith("shortcut:") -> launcherState.pinnedShortcuts[token.removePrefix("shortcut:")]?.let { sc ->
            PinnedShortcutIcon(
                shortcut = sc,
                icon = shortcutIcons[sc.id],
                parentAppIcon = appIconByPackage[sc.packageName],
                size = 20.dp,
                iconShape = iconShape
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        token.startsWith("contact:") -> launcherState.cachedContacts[token.removePrefix("contact:")]?.let { c ->
            ContactAvatarIcon(
                displayName = c.displayName,
                photo = cachedContactPhotos[c.lookupKey],
                size = 20.dp,
                iconShape = iconShape,
                showBadge = false
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        token.startsWith("folder:") -> launcherState.resolveFolder(token.removePrefix("folder:"), appsByKey.keys, notifiedAppKeys = LocalNotifiedAppKeys.current)?.let { f ->
            FolderPreviewIcon(
                folder = f,
                appsByKey = appsByKey,
                isLinked = false,
                size = 20.dp,
                iconShape = iconShape
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}
