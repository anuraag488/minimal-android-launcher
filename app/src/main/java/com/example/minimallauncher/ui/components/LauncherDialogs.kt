package com.example.minimallauncher.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.FolderLocation
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.WidgetProviderItem

@Composable
fun FolderOpenDialog(
    folder: LauncherFolder,
    isLinked: Boolean,
    location: FolderLocation,
    appsByKey: Map<String, AppInfo>,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onRenameClick: () -> Unit,
    onManageAppsClick: () -> Unit,
    onLinkToggle: () -> Unit,
    onDeleteOrUnlinkClick: () -> Unit
) {
    val folderApps = remember(folder.appKeys, appsByKey) {
        folder.appKeys.mapNotNull { appsByKey[it] }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .heightIn(max = 560.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF0111827)
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isLinked) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0x332563EB))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_link),
                                    contentDescription = null,
                                    tint = Color(0xFF93C5FD),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Linked in Home & Drawer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF93C5FD)
                                )
                            }
                        }
                    }

                    Row {
                        IconButton(onClick = onRenameClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_edit),
                                contentDescription = "Rename folder",
                                tint = Color(0xCCFFFFFF)
                            )
                        }
                        IconButton(onClick = onManageAppsClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = "Manage apps",
                                tint = Color(0xCCFFFFFF)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (folderApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(onClick = onManageAppsClick) {
                            Text("No apps yet — tap to add apps")
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(folderApps, key = { it.key }) { app ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onDismiss()
                                        onLaunchApp(app)
                                    }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppIconImage(app = app, size = 48.dp)
                                Spacer(modifier = Modifier.height(6.dp))
                                GridTileLabel(app.label)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = Color(0x22FFFFFF))
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isLinked) {
                        TextButton(onClick = onLinkToggle) {
                            Text(
                                text = if (location == FolderLocation.DRAWER) {
                                    "Link to Home"
                                } else {
                                    "Link to Drawer"
                                }
                            )
                        }
                    } else {
                        TextButton(onClick = onDeleteOrUnlinkClick) {
                            Text(
                                text = if (location == FolderLocation.HOME) {
                                    "Unlink from Home"
                                } else {
                                    "Unlink from Drawer"
                                },
                                color = Color(0xFFFCA5A5)
                            )
                        }
                    }

                    Row {
                        if (!isLinked) {
                            TextButton(onClick = onDeleteOrUnlinkClick) {
                                Text("Delete", color = Color(0xFFFCA5A5))
                            }
                        }
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.done))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateOrEditFolderAppsDialog(
    title: String,
    initialName: String?,
    allApps: List<AppInfo>,
    initialSelectedKeys: Set<String>,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (folderName: String, selectedAppKeys: List<String>) -> Unit
) {
    var folderName by remember { mutableStateOf(initialName ?: "") }
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(initialSelectedKeys) }

    val filtered = remember(allApps, search) {
        val q = search.trim()
        if (q.isEmpty()) allApps else allApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF5111827)
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )

                if (initialName != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Folder name") },
                        placeholder = { Text("e.g. Social, Work, Tools") }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Filter apps…") }
                )

                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filtered, key = { it.key }) { app ->
                        val isChecked = app.key in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selected = if (isChecked) selected - app.key else selected + app.key
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + app.key else selected - app.key
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AppIconImage(app = app, size = 34.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selected.size} selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xB3FFFFFF)
                    )
                    Row {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel))
                        }
                        TextButton(
                            onClick = {
                                val orderedKeys = allApps
                                    .filter { it.key in selected }
                                    .map { it.key }
                                onConfirm(folderName.trim().ifEmpty { "Folder" }, orderedKeys)
                            }
                        ) {
                            Text(confirmLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RenameFolderDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename folder") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) onConfirm(trimmed)
                }
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun FolderOptionsDialog(
    folder: LauncherFolder,
    location: FolderLocation,
    isLinked: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onManageApps: () -> Unit,
    onLinkToOther: () -> Unit,
    onUnlinkCurrent: () -> Unit,
    onDeleteEverywhere: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(folder.name)
                if (isLinked) {
                    Text(
                        text = "Linked between Drawer & Home",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF93C5FD)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OptionRow("Open folder") { onDismiss(); onOpen() }
                OptionRow("Rename folder") { onDismiss(); onRename() }
                OptionRow("Add / remove apps") { onDismiss(); onManageApps() }
                if (!isLinked) {
                    val linkLabel = if (location == FolderLocation.DRAWER) {
                        "Link to Home Screen"
                    } else {
                        "Link to App Drawer"
                    }
                    OptionRow(linkLabel) { onDismiss(); onLinkToOther() }
                } else {
                    val unlinkLabel = if (location == FolderLocation.HOME) {
                        "Unlink from Home (keep in Drawer)"
                    } else {
                        "Unlink from Drawer (keep on Home)"
                    }
                    OptionRow(unlinkLabel) { onDismiss(); onUnlinkCurrent() }
                }
                OptionRow(
                    label = if (isLinked) "Delete folder everywhere" else "Delete folder",
                    tint = Color(0xFFFCA5A5)
                ) {
                    onDismiss()
                    onDeleteEverywhere()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun AppOptionsDialog(
    app: AppInfo,
    isOnHomeContext: Boolean,
    folders: List<LauncherFolder>,
    onDismiss: () -> Unit,
    onPinOrRemoveHome: () -> Unit,
    onAddToFolder: (String) -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit
) {
    var pickingFolder by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.label) },
        text = {
            if (pickingFolder) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Choose a folder:",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xCCFFFFFF)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    folders.forEach { folder ->
                        val alreadyIn = app.key in folder.appKeys
                        OptionRow(
                            label = if (alreadyIn) "${folder.name} (added)" else folder.name
                        ) {
                            onAddToFolder(folder.id)
                            onDismiss()
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OptionRow(
                        if (isOnHomeContext) "Remove from Home Screen" else "Add to Home Screen"
                    ) {
                        onPinOrRemoveHome()
                        onDismiss()
                    }
                    if (folders.isNotEmpty()) {
                        OptionRow("Add to folder…") {
                            pickingFolder = true
                        }
                    }
                    OptionRow(stringResource(R.string.app_info)) {
                        onAppInfo()
                        onDismiss()
                    }
                    OptionRow(
                        label = stringResource(R.string.uninstall),
                        tint = Color(0xFFFCA5A5)
                    ) {
                        onUninstall()
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun WidgetPickerDialog(
    widgets: List<WidgetProviderItem>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSelectWidget: (WidgetProviderItem) -> Unit
) {
    var query by remember { mutableStateOf("") }

    val filtered = remember(widgets, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            widgets
        } else {
            widgets.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.appName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xF5111827)
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Add Widget",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.cancel),
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text(stringResource(R.string.search_widgets_placeholder)) }
                )

                Spacer(modifier = Modifier.height(12.dp))

                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Loading widgets…", color = Color(0xCCFFFFFF))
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
                                text = stringResource(R.string.no_widgets_found),
                                color = Color(0xCCFFFFFF)
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = filtered,
                                key = { it.providerInfo.provider.flattenToShortString() }
                            ) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0x551F2937))
                                        .clickable { onSelectWidget(item) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (item.preview != null) {
                                        Image(
                                            bitmap = item.preview,
                                            contentDescription = item.label,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0x22FFFFFF))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0x33FFFFFF)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_widgets),
                                                contentDescription = null,
                                                tint = Color.White
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.appName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xB3FFFFFF),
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

@Composable
private fun OptionRow(
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Text(
        text = label,
        color = tint,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    )
}
