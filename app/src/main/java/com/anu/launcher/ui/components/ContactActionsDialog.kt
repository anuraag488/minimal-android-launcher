package com.anu.launcher.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactActionDetails
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.model.ContactDynamicActionKind
import com.anu.launcher.model.ContactPhoneEntry
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.theme.LocalLauncherPalette

/**
 * Provides direct launching of a dynamic third-party contact action (e.g. WhatsApp, Telegram)
 * from search result rows while keeping contact interaction telemetry and drawer dismissal synced.
 */
val LocalOnLaunchContactDynamicAction = compositionLocalOf<((CachedContact, ContactDynamicAction) -> Unit)?> { null }

@Composable
fun ContactActionsDialog(
    contact: CachedContact,
    photo: ImageBitmap?,
    iconShape: IconShapeOption,
    details: ContactActionDetails?,
    isLoading: Boolean,
    onDial: (String) -> Unit,
    onMessage: (String) -> Unit,
    onEmail: (String) -> Unit,
    onLaunchDynamicAction: (ContactDynamicAction) -> Unit,
    onOpenContactCard: () -> Unit,
    onCopiedToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val phones = remember(details, contact.primaryPhone) {
        val loaded = details?.phones.orEmpty()
        if (loaded.isNotEmpty()) {
            loaded
        } else {
            contact.primaryPhone?.trim()?.takeIf { it.isNotEmpty() }?.let {
                listOf(ContactPhoneEntry(number = it, typeLabel = "Phone"))
            }.orEmpty()
        }
    }
    var selectedPhoneIdx by remember(contact.lookupKey, phones.size) { mutableIntStateOf(0) }
    val activePhone = phones.getOrNull(selectedPhoneIdx)?.number ?: phones.firstOrNull()?.number
    val emails = details?.emails.orEmpty()
    val groupedApps = remember(details?.dynamicActions) {
        details?.dynamicActions.orEmpty().groupBy { it.packageName }.values.toList()
    }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            // Header: Avatar, name, selected number & open-card chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ContactAvatarIcon(
                    displayName = contact.displayName,
                    photo = photo,
                    size = 50.dp,
                    iconShape = iconShape,
                    showBadge = false
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = contact.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activePhone ?: "No phone number",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!activePhone.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText(contact.displayName, activePhone))
                                onCopiedToast("Phone number copied")
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Copy",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            // Multiple phone number selector pills
            if (phones.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    phones.forEachIndexed { idx, entry ->
                        val selected = idx == selectedPhoneIdx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (selected) 1.25.dp else 0.75.dp,
                                    color = if (selected) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable { selectedPhoneIdx = idx }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${entry.typeLabel}: ${entry.number}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Primary built-in actions: Call & SMS
            if (!activePhone.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ContactPrimaryActionTile(
                        label = "Call",
                        iconRes = R.drawable.ic_call,
                        accentColor = palette.secondary,
                        modifier = Modifier.weight(1f),
                        onClick = { onDial(activePhone) }
                    )
                    ContactPrimaryActionTile(
                        label = "SMS",
                        iconRes = R.drawable.ic_message,
                        accentColor = palette.primary,
                        modifier = Modifier.weight(1f),
                        onClick = { onMessage(activePhone) }
                    )
                }
            }

            // Scrollable dynamic apps + email actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isLoading && groupedApps.isEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Checking available apps…",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }

                if (groupedApps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Available apps",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                    groupedApps.forEach { appActions ->
                        val first = appActions.first()
                        val kindCounts = appActions.groupingBy { it.kind }.eachCount()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                .then(
                                    if (appActions.size == 1) {
                                        Modifier.clickable { onLaunchDynamicAction(first) }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (first.appIcon != null) {
                                    Image(
                                        bitmap = first.appIcon,
                                        contentDescription = first.appName,
                                        modifier = Modifier.size(30.dp)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(iconComposeShape(iconShape))
                                            .background(palette.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_apps),
                                            contentDescription = first.appName,
                                            tint = palette.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = first.appName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (appActions.size == 1) {
                                        Text(
                                            text = first.detailLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (appActions.size > 1) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    appActions.forEach { action ->
                                        val duplicateKind = (kindCounts[action.kind] ?: 0) > 1
                                        val chipText = if (duplicateKind && action.detailLabel.isNotBlank()) {
                                            action.detailLabel
                                        } else {
                                            action.actionLabel
                                        }
                                        val chipIconRes = when (action.kind) {
                                            ContactDynamicActionKind.MESSAGE -> R.drawable.ic_message
                                            ContactDynamicActionKind.VOICE_CALL,
                                            ContactDynamicActionKind.VIDEO_CALL -> R.drawable.ic_call
                                            ContactDynamicActionKind.OTHER -> R.drawable.ic_apps
                                        }
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(palette.cardSurfaceElevated)
                                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                                                .clickable { onLaunchDynamicAction(action) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                painter = painterResource(chipIconRes),
                                                contentDescription = null,
                                                tint = palette.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = chipText,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.textPrimary,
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

                if (emails.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Email",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                    emails.forEach { email ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .clickable { onEmail(email.address) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_message),
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = email.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = email.typeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onOpenContactCard) {
                    Icon(
                        painter = painterResource(R.drawable.ic_person),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Open in Contacts",
                        color = palette.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Close",
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactPrimaryActionTile(
    label: String,
    iconRes: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accentColor.copy(alpha = 0.14f))
            .border(0.75.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1
        )
    }
}
