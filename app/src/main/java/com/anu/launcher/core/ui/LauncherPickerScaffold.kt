package com.anu.launcher.core.ui

import com.anu.launcher.ui.theme.PillShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.ui.theme.LocalLauncherPalette

internal const val LAUNCHER_BUILTIN_GROUP_KEY = "__launcher_builtin__"

@Composable
internal fun rememberHideImeAction(): ((() -> Unit) -> Unit) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    return remember(focusManager, keyboardController) {
        { action ->
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            action()
        }
    }
}

@Composable
internal fun PickerSheetHeader(
    title: String,
    subtitle: String? = null,
    useLargeTitle: Boolean = false,
    trailingAction: (@Composable () -> Unit)? = null,
    onClose: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (useLargeTitle) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                fontWeight = if (useLargeTitle) FontWeight.Normal else FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailingAction?.invoke()
        CompactIconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.cancel),
                tint = if (useLargeTitle) palette.textPrimary else palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun PickerSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    showLeadingIcon: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        colors = launcherOutlinedTextFieldColors(),
        placeholder = { Text(placeholder, color = palette.textHint) },
        leadingIcon = if (showLeadingIcon) {
            {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            null
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                CompactIconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(32.dp)) {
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
}

@Composable
internal fun <T> PickerFilterChipStrip(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    isVisible: (T) -> Boolean = { true },
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { opt ->
            if (!isVisible(opt)) return@forEach
            val isSelected = opt == selected
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceSubtle)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.primary else palette.borderSubtle,
                        shape = PillShape
                    )
                    .clickable { onSelect(opt) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = labelOf(opt),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.onPrimaryContainer else palette.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PickerStatusPlaceholder(
    message: String,
    isLoading: Boolean = false,
    height: Dp = 180.dp,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (isLoading) {
            LoadingIndicator(
                color = palette.primary,
                modifier = Modifier.size(38.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = onAction) {
                Text(actionLabel, color = palette.primary)
            }
        }
    }
}

@Composable
internal fun PickerBuiltInOptionRow(
    label: String,
    subtitle: String,
    iconRes: Int,
    iconBoxSize: Dp = 34.dp,
    iconSize: Dp = 18.dp,
    subtitleMaxLines: Int = 1,
    cornerRadiusDp: Int = 14,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp)
            .clip(shape)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.primary.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(iconBoxSize)
                .clip(rememberLauncherIconShape())
                .background(palette.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = palette.onPrimaryContainer,
                modifier = Modifier.size(iconSize)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = if (subtitleMaxLines > 1) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = subtitleMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun PickerGroupedEntryRow(
    label: String,
    subtitle: String? = null,
    subtitleColor: Color? = null,
    icon: ImageBitmap?,
    fallbackIconRes: Int,
    fallbackIconTint: Color? = null,
    iconSize: Dp = 34.dp,
    iconCornerRadius: Dp? = null,
    cornerRadiusDp: Int = 14,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val cardShape = RoundedCornerShape(cornerRadiusDp.dp)
    val imgShape = if (iconCornerRadius != null) RoundedCornerShape(iconCornerRadius) else rememberLauncherIconShape()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp)
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, cardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = label,
                modifier = Modifier
                    .size(iconSize)
                    .clip(imgShape)
                    .then(if (iconCornerRadius != null) Modifier.background(palette.divider) else Modifier)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .clip(imgShape)
                    .background(palette.borderSubtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(fallbackIconRes),
                    contentDescription = null,
                    tint = fallbackIconTint ?: palette.textPrimary,
                    modifier = Modifier.size((iconSize * 0.52f).coerceIn(16.dp, 24.dp))
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor ?: palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal data class PickerAppGroupData<E>(
    val packageName: String,
    val appName: String,
    val entries: List<E>
)

@Composable
internal fun <B, E> PickerGroupedSheet(
    title: String,
    searchPlaceholder: String,
    query: String,
    onQueryChange: (String) -> Unit,
    builtInItems: List<B>,
    builtInKeyOf: (B) -> String,
    builtInCountLabel: (Int) -> String,
    groups: List<PickerAppGroupData<E>>,
    groupCountLabel: (Int) -> String,
    groupFallbackIconRes: Int,
    entryKeyOf: (E) -> String,
    appIconsByPackage: Map<String, ImageBitmap?>,
    isLoading: Boolean,
    loadingMessage: String,
    loadingMoreMessage: String,
    emptyMessage: String,
    keyPrefix: String,
    onDismiss: () -> Unit,
    bannerContent: (@Composable () -> Unit)? = null,
    builtInRow: @Composable (B) -> Unit,
    entryRow: @Composable (E) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val hideImeAnd = rememberHideImeAction()
    var expandedPackages by remember(builtInItems.isNotEmpty()) {
        mutableStateOf(
            if (builtInItems.isNotEmpty()) setOf(LAUNCHER_BUILTIN_GROUP_KEY) else emptySet()
        )
    }
    val isSearching = query.isNotBlank()
    val allGroupKeys = remember(builtInItems, groups) {
        buildSet {
            if (builtInItems.isNotEmpty()) add(LAUNCHER_BUILTIN_GROUP_KEY)
            groups.forEach { add(it.packageName) }
        }
    }
    val allExpanded = allGroupKeys.isNotEmpty() && allGroupKeys.all { it in expandedPackages }

    fun toggleGroup(key: String) {
        expandedPackages = if (key in expandedPackages) expandedPackages - key else expandedPackages + key
    }

    LauncherBottomSheetDialog(onDismiss = { hideImeAnd(onDismiss) }) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            PickerSheetHeader(
                title = title,
                useLargeTitle = true,
                trailingAction = if (!isSearching && allGroupKeys.size > 1) {
                    {
                        TextButton(
                            onClick = { expandedPackages = if (allExpanded) emptySet() else allGroupKeys },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (allExpanded) "Collapse all" else "Expand all",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary
                            )
                        }
                    }
                } else {
                    null
                },
                onClose = { hideImeAnd(onDismiss) }
            )

            Spacer(modifier = Modifier.height(8.dp))
            PickerSearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = searchPlaceholder
            )
            bannerContent?.invoke()
            Spacer(modifier = Modifier.height(10.dp))

            when {
                isLoading && builtInItems.isEmpty() -> {
                    PickerStatusPlaceholder(message = loadingMessage, isLoading = true)
                }
                !isLoading && builtInItems.isEmpty() && groups.isEmpty() -> {
                    PickerStatusPlaceholder(message = emptyMessage)
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (builtInItems.isNotEmpty()) {
                            val launcherExpanded = isSearching || LAUNCHER_BUILTIN_GROUP_KEY in expandedPackages
                            item(key = "${keyPrefix}_launcher_builtin") {
                                PickerAppGroupHeader(
                                    appName = "Launcher",
                                    countText = builtInCountLabel(builtInItems.size),
                                    appIcon = null,
                                    fallbackIconRes = R.drawable.ic_home,
                                    expanded = launcherExpanded,
                                    onToggle = { toggleGroup(LAUNCHER_BUILTIN_GROUP_KEY) }
                                )
                            }
                            if (launcherExpanded) {
                                items(items = builtInItems, key = { "${keyPrefix}_b_${builtInKeyOf(it)}" }, contentType = { "builtin_item" }) { opt ->
                                    builtInRow(opt)
                                }
                            }
                            if (isLoading) {
                                item(key = "${keyPrefix}_loading_more") {
                                    Text(
                                        text = loadingMoreMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        groups.forEach { group ->
                            val isExpanded = isSearching || group.packageName in expandedPackages
                            item(key = "${keyPrefix}_grp_${group.packageName}") {
                                PickerAppGroupHeader(
                                    appName = group.appName,
                                    countText = groupCountLabel(group.entries.size),
                                    appIcon = appIconsByPackage[group.packageName],
                                    fallbackIconRes = groupFallbackIconRes,
                                    expanded = isExpanded,
                                    onToggle = { toggleGroup(group.packageName) }
                                )
                            }
                            if (isExpanded) {
                                items(items = group.entries, key = { entryKeyOf(it) }, contentType = { "group_entry" }) { entry ->
                                    entryRow(entry)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
