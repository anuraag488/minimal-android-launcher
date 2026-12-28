package com.anu.launcher.core.ui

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.anu.launcher.data.ContactsRepository
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinDestination
import com.anu.launcher.ui.theme.LocalLauncherPalette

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
                                .clip(MaterialTheme.shapes.medium)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(rememberLauncherIconShape())
                                .background(LocalLauncherPalette.current.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(if (isWidget) R.drawable.ic_widgets else R.drawable.ic_shortcut),
                                contentDescription = null,
                                tint = LocalLauncherPalette.current.onPrimaryContainer,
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
                            Text("Back", color = LocalLauncherPalette.current.textSecondary)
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
                            Text(stringResource(R.string.cancel), color = LocalLauncherPalette.current.textSecondary)
                        }
                    }
                }
            }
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
    val hideImeAnd = rememberHideImeAction()
    var query by remember { mutableStateOf("") }

    val filtered = remember(contacts, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            contacts
        } else {
            val digitsQuery = q.filter { it.isDigit() }
            contacts
                .mapNotNull { contact ->
                    val rank = ContactsRepository.matchRank(contact.toCachedContact(), q, digitsQuery)
                    if (rank >= 0) rank to contact else null
                }
                .sortedWith(compareBy<Pair<Int, ContactInfo>> { it.first }.thenBy { it.second.displayName.lowercase() })
                .map { it.second }
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = { hideImeAnd(onDismiss) },
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                PickerSheetHeader(
                    title = title,
                    useLargeTitle = true,
                    onClose = { hideImeAnd(onDismiss) }
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Prominent "Create new contact" action right inside the picker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(palette.primaryContainer)
                        .border(0.75.dp, palette.primary.copy(alpha = 0.55f), MaterialTheme.shapes.medium)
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
                            color = palette.onPrimaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!hasContactsPermission) {
                    PickerStatusPlaceholder(
                        message = "Grant Contacts permission to pick existing contacts.",
                        height = 170.dp,
                        actionLabel = "Grant Contacts access",
                        onAction = onRequestPermission
                    )
                } else {
                    PickerSearchField(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = stringResource(R.string.search_contacts_placeholder)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        isLoading -> PickerStatusPlaceholder(message = "Loading contacts…", isLoading = true)
                        filtered.isEmpty() -> PickerStatusPlaceholder(message = stringResource(R.string.no_contacts_found))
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
                                    key = { it.lookupKey },
                                    contentType = { "contact_row" }
                                ) { contact ->
                                    val rowContext = LocalContext.current
                                    var rowPhoto by remember(contact.lookupKey, contact.photoUri, iconShape) {
                                        mutableStateOf(
                                            contact.photo ?: contact.photoUri?.let { uri ->
                                                ContactsRepository.getCachedPickerPhoto(rowContext, uri, iconShape)
                                            }
                                        )
                                    }
                                    LaunchedEffect(contact.lookupKey, contact.contactId, contact.photoUri, contact.primaryPhone, iconShape) {
                                        if (rowPhoto == null) {
                                            rowPhoto = ContactsRepository.loadSingleContactPhoto(
                                                context = rowContext,
                                                photoUri = contact.photoUri.orEmpty(),
                                                iconShape = iconShape,
                                                contactId = contact.contactId,
                                                lookupKey = contact.lookupKey,
                                                primaryPhone = contact.primaryPhone
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.medium)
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
                                    }
                                }
                            }
                        }
                    }
                }
            }
    }
}
