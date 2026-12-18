package com.anu.launcher.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.FolderIconCategory
import com.anu.launcher.model.FolderIconDefaults
import com.anu.launcher.model.FolderIconGroup
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.ui.theme.LocalLauncherPalette

internal fun folderCategoryDrawableResForKey(storageKey: String?): Int? {
    val category = FolderIconCategory.fromStorageKeyOrNull(storageKey) ?: return null
    return folderCategoryDrawableRes(category)
}

internal fun folderCategoryDrawableRes(category: FolderIconCategory): Int = when (category) {
    // Work & Study
    FolderIconCategory.WORK -> R.drawable.ic_cat_work
    FolderIconCategory.NOTES -> R.drawable.ic_cat_notes
    FolderIconCategory.TASKS -> R.drawable.ic_cat_tasks
    FolderIconCategory.CALENDAR -> R.drawable.ic_calendar
    FolderIconCategory.SCHOOL -> R.drawable.ic_cat_school
    FolderIconCategory.BOOKS -> R.drawable.ic_cat_books
    FolderIconCategory.NEWS -> R.drawable.ic_cat_news
    FolderIconCategory.DOCUMENT -> R.drawable.ic_cat_document
    FolderIconCategory.CALCULATOR -> R.drawable.ic_cat_calculator
    FolderIconCategory.CHART -> R.drawable.ic_cat_chart
    FolderIconCategory.TRANSLATE -> R.drawable.ic_cat_translate
    FolderIconCategory.SCIENCE -> R.drawable.ic_cat_science

    // Communication
    FolderIconCategory.CHAT -> R.drawable.ic_message
    FolderIconCategory.CALL -> R.drawable.ic_call
    FolderIconCategory.MAIL -> R.drawable.ic_cat_mail
    FolderIconCategory.SOCIAL -> R.drawable.ic_cat_social
    FolderIconCategory.FORUM -> R.drawable.ic_cat_forum
    FolderIconCategory.VIDEO_CALL -> R.drawable.ic_cat_video_call
    FolderIconCategory.CONTACTS -> R.drawable.ic_person
    FolderIconCategory.BROADCAST -> R.drawable.ic_cat_broadcast
    FolderIconCategory.SEND -> R.drawable.ic_send
    FolderIconCategory.SHARE -> R.drawable.ic_share
    FolderIconCategory.LINK -> R.drawable.ic_link

    // Media
    FolderIconCategory.CAMERA -> R.drawable.ic_cat_camera
    FolderIconCategory.GALLERY -> R.drawable.ic_cat_gallery
    FolderIconCategory.MUSIC -> R.drawable.ic_cat_music
    FolderIconCategory.HEADPHONES -> R.drawable.ic_cat_headphones
    FolderIconCategory.VIDEO -> R.drawable.ic_cat_video
    FolderIconCategory.TV -> R.drawable.ic_cat_tv
    FolderIconCategory.PLAY -> R.drawable.ic_media_play
    FolderIconCategory.MIC -> R.drawable.ic_cat_mic
    FolderIconCategory.RADIO -> R.drawable.ic_cat_radio
    FolderIconCategory.PALETTE -> R.drawable.ic_cat_palette
    FolderIconCategory.BRUSH -> R.drawable.ic_cat_brush
    FolderIconCategory.TICKET -> R.drawable.ic_cat_ticket

    // Finance & Shopping
    FolderIconCategory.FINANCE -> R.drawable.ic_cat_finance
    FolderIconCategory.BANK -> R.drawable.ic_cat_bank
    FolderIconCategory.CARD -> R.drawable.ic_cat_card
    FolderIconCategory.MONEY -> R.drawable.ic_cat_money
    FolderIconCategory.STOCKS -> R.drawable.ic_cat_stocks
    FolderIconCategory.SAVINGS -> R.drawable.ic_cat_savings
    FolderIconCategory.RECEIPT -> R.drawable.ic_cat_receipt
    FolderIconCategory.SHOPPING -> R.drawable.ic_cat_shopping
    FolderIconCategory.CART -> R.drawable.ic_cat_cart
    FolderIconCategory.STORE -> R.drawable.ic_cat_store
    FolderIconCategory.TAG -> R.drawable.ic_cat_tag

    // Travel & Food
    FolderIconCategory.TRAVEL -> R.drawable.ic_cat_travel
    FolderIconCategory.MAPS -> R.drawable.ic_cat_maps
    FolderIconCategory.CAR -> R.drawable.ic_cat_car
    FolderIconCategory.TRANSIT -> R.drawable.ic_cat_transit
    FolderIconCategory.BIKE -> R.drawable.ic_cat_bike
    FolderIconCategory.HOTEL -> R.drawable.ic_cat_hotel
    FolderIconCategory.LUGGAGE -> R.drawable.ic_cat_luggage
    FolderIconCategory.COMPASS -> R.drawable.ic_cat_compass
    FolderIconCategory.FOOD -> R.drawable.ic_cat_food
    FolderIconCategory.COFFEE -> R.drawable.ic_cat_coffee
    FolderIconCategory.PIZZA -> R.drawable.ic_cat_pizza
    FolderIconCategory.GIFT -> R.drawable.ic_cat_gift

    // Home & Health
    FolderIconCategory.HOME -> R.drawable.ic_home
    FolderIconCategory.HEALTH -> R.drawable.ic_cat_health
    FolderIconCategory.RUN -> R.drawable.ic_cat_run
    FolderIconCategory.HEART -> R.drawable.ic_media_favorite
    FolderIconCategory.MEDICAL -> R.drawable.ic_cat_medical
    FolderIconCategory.SLEEP -> R.drawable.ic_cat_sleep
    FolderIconCategory.WEATHER -> R.drawable.ic_weather
    FolderIconCategory.LIGHT -> R.drawable.ic_cat_light
    FolderIconCategory.POWER -> R.drawable.ic_cat_power
    FolderIconCategory.PETS -> R.drawable.ic_cat_pets
    FolderIconCategory.NATURE -> R.drawable.ic_cat_nature
    FolderIconCategory.CLOCK -> R.drawable.ic_cat_clock

    // Tech & Tools
    FolderIconCategory.TOOLS -> R.drawable.ic_cat_tools
    FolderIconCategory.CODE -> R.drawable.ic_cat_code
    FolderIconCategory.TERMINAL -> R.drawable.ic_cat_terminal
    FolderIconCategory.WEB -> R.drawable.ic_cat_web
    FolderIconCategory.CLOUD -> R.drawable.ic_cat_cloud
    FolderIconCategory.STORAGE -> R.drawable.ic_cat_storage
    FolderIconCategory.DOWNLOAD -> R.drawable.ic_cat_download
    FolderIconCategory.SECURITY -> R.drawable.ic_lock
    FolderIconCategory.SHIELD -> R.drawable.ic_cat_shield
    FolderIconCategory.KEY -> R.drawable.ic_cat_key
    FolderIconCategory.WIFI -> R.drawable.ic_cat_wifi
    FolderIconCategory.SETTINGS -> R.drawable.ic_settings

    // Games & More
    FolderIconCategory.GAMES -> R.drawable.ic_cat_games
    FolderIconCategory.SPORTS -> R.drawable.ic_cat_sports
    FolderIconCategory.TROPHY -> R.drawable.ic_cat_trophy
    FolderIconCategory.SPARKLE -> R.drawable.ic_cat_sparkle
    FolderIconCategory.ROCKET -> R.drawable.ic_cat_rocket
    FolderIconCategory.FIRE -> R.drawable.ic_cat_fire
    FolderIconCategory.FAVORITES -> R.drawable.ic_star
    FolderIconCategory.ALERTS -> R.drawable.ic_notifications
    FolderIconCategory.WIDGETS -> R.drawable.ic_widgets
    FolderIconCategory.APPS -> R.drawable.ic_apps
}

@Composable
fun FolderIconPickerDialog(
    folder: LauncherFolder,
    isLinked: Boolean,
    iconShape: IconShapeOption,
    appsByKey: Map<String, AppInfo>,
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContacts: Map<String, CachedContact>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onSave: (iconCategory: String?, iconColorArgb: Int?) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val initialCategory = remember(folder.iconCategory) {
        FolderIconCategory.fromStorageKeyOrNull(folder.iconCategory)
    }
    var useCategoryIcon by remember(folder.id) { mutableStateOf(initialCategory != null) }
    var selectedCategory by remember(folder.id) {
        mutableStateOf(initialCategory ?: FolderIconCategory.WORK)
    }
    var selectedGroup by remember(folder.id) {
        mutableStateOf<FolderIconGroup?>(initialCategory?.group)
    }
    var selectedColorArgb by remember(folder.id) { mutableStateOf(folder.iconColorArgb) }
    val searchState = remember(folder.id) { TextFieldState() }
    val searchQuery = searchState.text.toString()

    val previewFolder = remember(folder, useCategoryIcon, selectedCategory, selectedColorArgb) {
        folder.copy(
            iconCategory = if (useCategoryIcon) selectedCategory.storageKey else null,
            iconColorArgb = if (useCategoryIcon) selectedColorArgb else null
        )
    }

    val filteredCategories = remember(searchQuery, selectedGroup) {
        val q = searchQuery.trim()
        if (q.isNotEmpty()) {
            // Search across all categories regardless of selected tab
            FolderIconCategory.entries.filter { cat ->
                AppSearchMatcher.labelOrPackageMatchRank(cat.label, "", q) >= 0 ||
                    cat.keywords.contains(q, ignoreCase = true) ||
                    cat.group.label.contains(q, ignoreCase = true)
            }
        } else if (selectedGroup != null) {
            FolderIconCategory.entries.filter { it.group == selectedGroup }
        } else {
            FolderIconCategory.entries
        }
    }
    val categoryRows = remember(filteredCategories) { filteredCategories.chunked(4) }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Folder Icon",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live folder preview + 2x2 / Category Icon switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FolderPreviewIcon(
                    folder = previewFolder,
                    appsByKey = appsByKey,
                    isLinked = isLinked,
                    size = 58.dp,
                    iconShape = iconShape,
                    pinnedShortcuts = pinnedShortcuts,
                    shortcutIcons = shortcutIcons,
                    cachedContacts = cachedContacts,
                    cachedContactPhotos = cachedContactPhotos
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Icon style",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val modes = listOf(false to "2×2 Grid", true to "Category Icon")
                        modes.forEach { (isCat, label) ->
                            val isSel = useCategoryIcon == isCat
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) palette.primaryContainer else palette.cardSurfaceElevated)
                                    .border(
                                        width = if (isSel) 1.5.dp else 1.dp,
                                        color = if (isSel) palette.primary else palette.borderSubtle,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { useCategoryIcon = isCat }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSel) palette.onPrimaryContainer else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (useCategoryIcon) {
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Icon color",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FolderIconDefaults.COLOR_PRESETS_ARGB.forEach { (argb, label) ->
                        val isSel = selectedColorArgb == argb
                        val swatchColor = argb?.let { Color(it) } ?: palette.primary
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedColorArgb = argb }
                                .padding(horizontal = 3.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (isSel) 2.5.dp else 1.dp,
                                        color = if (isSel) palette.textPrimary else palette.borderSubtle,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSel) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_check),
                                        contentDescription = label,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSel) palette.primary else palette.textMuted,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    state = searchState,
                    placeholder = { Text("Search ${FolderIconCategory.entries.size} icons (bank, train, tv, vpn…)") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchState.clearText() }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = "Clear search",
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (searchQuery.isBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allSelected = selectedGroup == null
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (allSelected) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (allSelected) 1.5.dp else 1.dp,
                                    color = if (allSelected) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable { selectedGroup = null }
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "All (${FolderIconCategory.entries.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (allSelected) palette.onPrimaryContainer else palette.textSecondary
                            )
                        }
                        FolderIconGroup.entries.forEach { grp ->
                            val isSel = selectedGroup == grp
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (isSel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                    .border(
                                        width = if (isSel) 1.5.dp else 1.dp,
                                        color = if (isSel) palette.primary else palette.borderSubtle,
                                        shape = RoundedCornerShape(999.dp)
                                    )
                                    .clickable { selectedGroup = grp }
                                    .padding(horizontal = 11.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = grp.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSel) palette.onPrimaryContainer else palette.textSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val activeTint = selectedColorArgb?.let { Color(it) } ?: palette.primary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (categoryRows.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No icons match '${searchQuery.trim()}'",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                    } else {
                        categoryRows.forEach { rowCats ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowCats.forEach { cat ->
                                    val isSel = cat == selectedCategory
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isSel) activeTint.copy(alpha = if (palette.isDark) 0.22f else 0.14f)
                                                else palette.cardSurfaceSubtle
                                            )
                                            .border(
                                                width = if (isSel) 1.5.dp else 0.75.dp,
                                                color = if (isSel) activeTint else palette.borderSubtle,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { selectedCategory = cat }
                                            .padding(vertical = 10.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            painter = painterResource(folderCategoryDrawableRes(cat)),
                                            contentDescription = cat.label,
                                            tint = if (isSel) activeTint else palette.textPrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = cat.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSel) activeTint else palette.textSecondary,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                repeat(4 - rowCats.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Displays a live 2×2 preview of the first 4 items inside this folder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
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
                        if (useCategoryIcon) {
                            onSave(selectedCategory.storageKey, selectedColorArgb)
                        } else {
                            onSave(null, null)
                        }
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
