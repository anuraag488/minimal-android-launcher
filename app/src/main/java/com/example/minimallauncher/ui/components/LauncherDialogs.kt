package com.example.minimallauncher.ui.components

import android.appwidget.AppWidgetManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.CachedContact
import com.example.minimallauncher.model.ContactInfo
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.CalendarWidgetConfig
import com.example.minimallauncher.model.DrawerAzRailPosition
import com.example.minimallauncher.model.DrawerLayoutConfig
import com.example.minimallauncher.model.DrawerSearchBarPosition
import com.example.minimallauncher.model.AppShortcutItem
import com.example.minimallauncher.model.AvailableAppShortcutItem
import com.example.minimallauncher.model.CreateShortcutActivityItem
import com.example.minimallauncher.model.FolderLocation
import com.example.minimallauncher.model.FolderWidget
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.IconAppearanceConfig
import com.example.minimallauncher.model.IconShapeOption
import com.example.minimallauncher.model.LayoutSpacingConfig
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherSettings
import com.example.minimallauncher.model.MostUsedEntry
import com.example.minimallauncher.model.NotificationWidgetConfig
import com.example.minimallauncher.model.PinDestination
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.SmartFolders
import com.example.minimallauncher.model.ThemeAccentOption
import com.example.minimallauncher.model.ThemeAppearanceConfig
import com.example.minimallauncher.model.ThemeModeOption
import com.example.minimallauncher.model.WallpaperColorSource
import com.example.minimallauncher.model.WallpaperThemeVariant
import com.example.minimallauncher.model.WeatherConfig
import com.example.minimallauncher.model.RecentSearchConfig
import com.example.minimallauncher.model.RecentSearchStyleOption
import com.example.minimallauncher.model.WidgetProviderItem
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import com.example.minimallauncher.widget.LauncherAppWidgetHost
import kotlin.math.roundToInt

@Composable
fun AppLongPressMenuOverlay(
    app: AppInfo,
    shortcuts: List<AppShortcutItem>,
    hasShortcutPermission: Boolean,
    isOnHomeContext: Boolean,
    inUserFolderName: String?,
    isPointerStillDown: Boolean,
    anchorRect: Rect? = null,
    folders: List<LauncherFolder>,
    onDismiss: () -> Unit,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onPinShortcutToHome: (AppShortcutItem) -> Unit,
    onPinShortcutToDrawer: (AppShortcutItem) -> Unit,
    onPinShortcutToFolder: (AppShortcutItem, String) -> Unit,
    onPinOrRemoveHome: () -> Unit,
    onRemoveFromCurrentFolder: (() -> Unit)?,
    onAddToFolder: (String) -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onRemoveFromRecentSearches: (() -> Unit)? = null
) {
    var pickingFolder by remember(app.key) { mutableStateOf(false) }
    var pickingFolderForShortcut by remember(app.key) { mutableStateOf<AppShortcutItem?>(null) }

    val palette = LocalLauncherPalette.current
    val popupShape = RoundedCornerShape(22.dp)
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        maxPopupWidth = 304.dp,
        maxPopupHeightFraction = 0.66f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier
                .fillMaxWidth()
                .heightIn(max = 520.dp),
            shape = popupShape,
            color = Color.Transparent,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .clip(popupShape)
                    .background(palette.dialogSurface)
                    .border(1.dp, palette.borderSubtle, popupShape)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIconImage(app = app, size = 40.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = LocalLauncherPalette.current.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPointerStillDown) {
                                "Lift to select • Drag to move"
                            } else {
                                app.packageName
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPointerStillDown) LocalLauncherPalette.current.primary else LocalLauncherPalette.current.textHint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (pickingFolder || pickingFolderForShortcut != null) {
                    val targetShortcut = pickingFolderForShortcut
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = LocalLauncherPalette.current.divider)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (targetShortcut != null) {
                            "Add '${targetShortcut.label}' to folder"
                        } else {
                            "Add to folder"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalLauncherPalette.current.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        items(folders, key = { it.id }) { folder ->
                            val alreadyIn = targetShortcut == null && app.key in folder.appKeys
                            ActionMenuRow(
                                iconRes = R.drawable.ic_folder,
                                label = if (alreadyIn) "${folder.name} (already inside)" else folder.name,
                                onClick = {
                                    if (targetShortcut != null) {
                                        onPinShortcutToFolder(targetShortcut, folder.id)
                                    } else {
                                        onAddToFolder(folder.id)
                                    }
                                    onDismiss()
                                }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                pickingFolder = false
                                pickingFolderForShortcut = null
                            }
                        ) {
                            Text("Back")
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(LocalLauncherPalette.current.cardSurfaceSubtle)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        QuickIconAction(
                            iconRes = if (isOnHomeContext) R.drawable.ic_close else R.drawable.ic_home,
                            label = if (isOnHomeContext) "Remove" else "To Home",
                            onClick = {
                                onPinOrRemoveHome()
                                onDismiss()
                            }
                        )
                        if (onRemoveFromCurrentFolder != null && inUserFolderName != null) {
                            QuickIconAction(
                                iconRes = R.drawable.ic_remove,
                                label = "Unfolder",
                                tint = LocalLauncherPalette.current.warning,
                                onClick = {
                                    onRemoveFromCurrentFolder()
                                    onDismiss()
                                }
                            )
                        }
                        if (folders.isNotEmpty()) {
                            QuickIconAction(
                                iconRes = R.drawable.ic_folder_add,
                                label = "Folder",
                                onClick = { pickingFolder = true }
                            )
                        }
                        QuickIconAction(
                            iconRes = R.drawable.ic_info,
                            label = "Info",
                            onClick = {
                                onAppInfo()
                                onDismiss()
                            }
                        )
                        QuickIconAction(
                            iconRes = R.drawable.ic_delete,
                            label = "Uninstall",
                            tint = LocalLauncherPalette.current.danger,
                            onClick = {
                                onUninstall()
                                onDismiss()
                            }
                        )
                    }

                    if (shortcuts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = LocalLauncherPalette.current.divider)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Shortcuts",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLauncherPalette.current.textMuted,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            shortcuts.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onDismiss()
                                            onLaunchShortcut(item)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (item.icon != null) {
                                        Image(
                                            bitmap = item.icon,
                                            contentDescription = item.label,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(LocalLauncherPalette.current.borderSubtle),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_shortcut),
                                                contentDescription = null,
                                                tint = LocalLauncherPalette.current.textPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LocalLauncherPalette.current.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            onPinShortcutToHome(item)
                                            onDismiss()
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_home),
                                            contentDescription = "Pin shortcut to Home",
                                            tint = LocalLauncherPalette.current.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onPinShortcutToDrawer(item)
                                            onDismiss()
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_apps),
                                            contentDescription = "Add shortcut to App Drawer",
                                            tint = LocalLauncherPalette.current.tertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    if (folders.isNotEmpty()) {
                                        IconButton(
                                            onClick = { pickingFolderForShortcut = item },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_folder_add),
                                                contentDescription = "Add shortcut to folder",
                                                tint = LocalLauncherPalette.current.secondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (!hasShortcutPermission) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Set Minimal Launcher as your default Home app to view app shortcuts.",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLauncherPalette.current.textHint,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }

                    if (onRemoveFromRecentSearches != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(4.dp))
                        ActionMenuRow(
                            iconRes = R.drawable.ic_close,
                            label = "Remove from recently searched",
                            tint = palette.warning
                        ) {
                            onDismiss()
                            onRemoveFromRecentSearches()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickIconAction(
    iconRes: Int,
    label: String,
    tint: Color = LocalLauncherPalette.current.textPrimary,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}

@Composable
fun HomeBackgroundMenuDialog(
    currentPageIndex: Int,
    pageCount: Int,
    isPrimaryPage: Boolean,
    hasMostUsedFolderOnHome: Boolean,
    onDismiss: () -> Unit,
    onAddWidget: () -> Unit,
    onAddShortcut: () -> Unit,
    onAddContact: () -> Unit,
    onAddNotificationCard: () -> Unit,
    onAddLockShortcut: () -> Unit,
    onAddMostUsedFolder: () -> Unit,
    onAddFolder: () -> Unit,
    onAddPageLeft: () -> Unit,
    onAddPageRight: () -> Unit,
    onSetAsPrimaryPage: () -> Unit,
    onRemoveCurrentPage: () -> Unit,
    onChangeWallpaper: () -> Unit,
    onOpenSettings: () -> Unit
) {
    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.78f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
                val mainSuffix = if (isPrimaryPage && pageCount > 1) " • Main" else ""
                Text(
                    text = "Home Screen (Page ${currentPageIndex + 1} of $pageCount$mainSuffix)",
                    style = MaterialTheme.typography.titleMedium,
                    color = LocalLauncherPalette.current.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))

                ActionMenuRow(R.drawable.ic_widgets, "Add widget") {
                    onDismiss()
                    onAddWidget()
                }
                ActionMenuRow(R.drawable.ic_shortcut, stringResource(R.string.add_shortcut)) {
                    onDismiss()
                    onAddShortcut()
                }
                ActionMenuRow(R.drawable.ic_person, stringResource(R.string.add_contact)) {
                    onDismiss()
                    onAddContact()
                }
                ActionMenuRow(R.drawable.ic_notifications, stringResource(R.string.add_notification_card)) {
                    onDismiss()
                    onAddNotificationCard()
                }
                ActionMenuRow(R.drawable.ic_lock, stringResource(R.string.add_lock_shortcut)) {
                    onDismiss()
                    onAddLockShortcut()
                }
                if (!hasMostUsedFolderOnHome) {
                    ActionMenuRow(R.drawable.ic_star, "Add Most Used folder") {
                        onDismiss()
                        onAddMostUsedFolder()
                    }
                }
                ActionMenuRow(R.drawable.ic_folder_add, "Create Home folder") {
                    onDismiss()
                    onAddFolder()
                }
                if (pageCount < 8) {
                    ActionMenuRow(R.drawable.ic_page_add, "Add page to left") {
                        onDismiss()
                        onAddPageLeft()
                    }
                    ActionMenuRow(R.drawable.ic_page_add, "Add page to right") {
                        onDismiss()
                        onAddPageRight()
                    }
                }
                if (!isPrimaryPage && pageCount > 1) {
                    ActionMenuRow(R.drawable.ic_home, "Set as main Home page") {
                        onDismiss()
                        onSetAsPrimaryPage()
                    }
                }
                if (pageCount > 1) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = "Remove this page",
                        tint = LocalLauncherPalette.current.danger
                    ) {
                        onDismiss()
                        onRemoveCurrentPage()
                    }
                }
                HorizontalDivider(
                    color = LocalLauncherPalette.current.divider,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                ActionMenuRow(R.drawable.ic_wallpaper, "Change wallpaper") {
                    onDismiss()
                    onChangeWallpaper()
                }
                ActionMenuRow(R.drawable.ic_settings, "Launcher settings") {
                    onDismiss()
                    onOpenSettings()
                }
            }
    }
}

private enum class SettingsSectionId {
    THEME,
    GRID,
    SPACING,
    ICONS,
    MOST_USED,
    NOTIFICATIONS,
    SYSTEM
}

@Composable
fun LauncherSettingsDialog(
    settings: LauncherSettings,
    notificationRuleCount: Int = 0,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasContactsPermission: Boolean,
    onDismiss: () -> Unit,
    onToggleClockAndDate: (Boolean) -> Unit,
    onTogglePageIndicator: (Boolean) -> Unit,
    onHomeHorizontalMarginChange: (Int) -> Unit,
    onHomeVerticalMarginChange: (Int) -> Unit,
    onIconTilePaddingChange: (Int) -> Unit,
    onResetLayoutSpacing: () -> Unit,
    onToggleHideDrawerFolderApps: (Boolean) -> Unit,
    onToggleSubGridPositioning: (Boolean) -> Unit,
    onToggleShowMostUsedAppsInDrawer: (Boolean) -> Unit,
    onToggleShowMostUsedFolderInDrawer: (Boolean) -> Unit,
    onToggleShowDrawerSections: (Boolean) -> Unit,
    onToggleShowMostUsedFolderSections: (Boolean) -> Unit,
    onToggleMostUsedIncludeApps: (Boolean) -> Unit,
    onToggleMostUsedIncludeShortcuts: (Boolean) -> Unit,
    onToggleMostUsedIncludeContacts: (Boolean) -> Unit,
    onMostUsedFolderLimitChange: (Int) -> Unit,
    onToggleShowRecentSearchesInDrawer: (Boolean) -> Unit,
    onRecentSearchLimitChange: (Int) -> Unit,
    onRecentSearchStyleChange: (RecentSearchStyleOption) -> Unit,
    onRecentSearchCornerRadiusChange: (Int) -> Unit,
    onClearRecentSearches: () -> Unit,
    onResetMostUsedHistory: () -> Unit,
    onIconSizePercentChange: (Int) -> Unit,
    onIconShapeChange: (IconShapeOption) -> Unit,
    onToggleReshapeLegacyIcons: (Boolean) -> Unit,
    onToggleRemoveWidgetPadding: (Boolean) -> Unit,
    onToggleTransparentStatusBar: (Boolean) -> Unit,
    onToggleTransparentNavigationBar: (Boolean) -> Unit,
    onThemeModeChange: (ThemeModeOption) -> Unit,
    onWallpaperThemeVariantChange: (WallpaperThemeVariant) -> Unit,
    onWallpaperColorSourceChange: (WallpaperColorSource) -> Unit,
    onThemeAccentChange: (ThemeAccentOption) -> Unit,
    onSurfaceOpacityChange: (Int) -> Unit,
    onToggleHideOngoingNotifications: (Boolean) -> Unit,
    onToggleNotificationDynamicHeight: (Boolean) -> Unit,
    onNotificationMaxHeightChange: (Int) -> Unit,
    onToggleNotificationSwipeToCancel: (Boolean) -> Unit,
    onSetNotificationCloseButtonMode: (show: Boolean, onLeft: Boolean) -> Unit,
    onNotificationCornerRadiusChange: (Int) -> Unit,
    onOpenNotificationRules: () -> Unit,
    onToggleShowWeatherInNotificationCard: (Boolean) -> Unit,
    onConfigureWeatherClick: () -> Unit,
    onToggleShowCalendarInNotificationCard: (Boolean) -> Unit,
    onCalendarEventCountChange: (Int) -> Unit,
    onHomeGridSizeChange: (columns: Int, rows: Int) -> Unit,
    onDrawerColumnsChange: (Int) -> Unit,
    onDrawerHeightPercentChange: (Int) -> Unit,
    onDrawerSearchBarPositionChange: (DrawerSearchBarPosition) -> Unit,
    onDrawerAzRailPositionChange: (DrawerAzRailPosition) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
    onRestartLauncher: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    var expandedSections by remember { mutableStateOf<Set<SettingsSectionId>>(emptySet()) }
    val allExpanded = expandedSections.size == SettingsSectionId.entries.size

    fun toggleSection(id: SettingsSectionId) {
        expandedSections = if (id in expandedSections) {
            expandedSections - id
        } else {
            expandedSections + id
        }
    }

    val themeSummary = buildString {
        append(settings.themeMode.label)
        if (settings.themeMode == ThemeModeOption.WALLPAPER) {
            val srcShort = if (settings.wallpaperColorSource == WallpaperColorSource.DIRECT) "Direct" else "Material You"
            append(" (${settings.wallpaperThemeVariant.label}, $srcShort)")
        }
        if (settings.themeAccent != ThemeAccentOption.AUTO) {
            append(" • ${settings.themeAccent.label}")
        }
        append(" • ${settings.surfaceOpacityPercent}% opacity")
    }

    val gridSummary = buildString {
        append("Home ${settings.homeColumns}×${settings.homeRows} • Drawer ${settings.drawerColumns} cols")
        if (settings.drawerHeightPercent < 100) append(" • ${settings.drawerHeightPercent}% height")
        if (settings.drawerSearchBarPosition == DrawerSearchBarPosition.BOTTOM) append(" • Bottom search")
        if (settings.drawerAzRailPosition != DrawerAzRailPosition.OFF) append(" • A–Z ${settings.drawerAzRailPosition.label}")
    }

    val spacingSummary = "Side ${settings.homeHorizontalMarginDp}dp • Vert ${settings.homeVerticalMarginDp}dp • Pad ${settings.iconTilePaddingDp}dp"

    val iconsSummary = "${settings.iconSizePercent}% • ${settings.iconShape.label}" +
        if (settings.reshapeLegacyIcons) " • Legacy reshaped" else ""

    val includedTypes = buildList {
        if (settings.mostUsedIncludeApps) add("Apps")
        if (settings.mostUsedIncludeShortcuts) add("Shortcuts")
        if (settings.mostUsedIncludeContacts) add("Contacts")
    }
    val mostUsedSummary = buildString {
        append(if (includedTypes.isEmpty()) "Nothing included" else includedTypes.joinToString(", "))
        append(" • Limit ${settings.mostUsedFolderLimit}")
    }

    val notifSummary = buildList {
        if (notificationRuleCount > 0) {
            add("$notificationRuleCount rule${if (notificationRuleCount == 1) "" else "s"}")
        }
        if (settings.showWeatherInNotificationCard) {
            add(if (settings.weatherUseFahrenheit) "Weather (°F)" else "Weather (°C)")
        }
        if (settings.showCalendarInNotificationCard) {
            add("Calendar (${settings.calendarEventCount})")
        }
        add("${settings.notificationCornerRadiusDp}dp radius")
    }.joinToString(" • ")

    val enabledPermissionsCount = listOf(
        hasNotificationAccess,
        hasLockAccessibility,
        hasContactsPermission
    ).count { it }
    val systemSummary = "$enabledPermissionsCount/3 permissions • Backup & Restore"

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
    ) {
                // Sticky top header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Launcher Settings",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TextButton(
                        onClick = {
                            expandedSections = if (allExpanded) {
                                emptySet()
                            } else {
                                SettingsSectionId.entries.toSet()
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (allExpanded) "Collapse all" else "Expand all",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.done),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                HorizontalDivider(color = palette.divider)

                // Collapsible settings sections
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Theme & System Bars
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_wallpaper,
                        title = "Theme & System Bars",
                        summary = themeSummary,
                        expanded = SettingsSectionId.THEME in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.THEME) }
                    ) {
                        ThemeModePickerRow(
                            selectedMode = settings.themeMode,
                            onSelectMode = onThemeModeChange
                        )

                        if (settings.themeMode == ThemeModeOption.WALLPAPER) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Wallpaper theme variant",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WallpaperVariantPickerRow(
                                selectedVariant = settings.wallpaperThemeVariant,
                                onSelectVariant = onWallpaperThemeVariantChange
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Wallpaper color source",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            WallpaperColorSourcePickerRow(
                                selectedSource = settings.wallpaperColorSource,
                                supportsMaterialYou = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                                onSelectSource = onWallpaperColorSourceChange
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (settings.wallpaperColorSource == WallpaperColorSource.DIRECT) {
                                    "Extracts primary, secondary & tertiary colors directly from your wallpaper on all Android versions"
                                } else {
                                    "Follows Android 12+ system Wallpaper & style Material You palette"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textHint
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            ExtractedWallpaperColorsStrip(
                                swatches = palette.extractedWallpaperColors
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Accent color",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ThemeAccentPickerRow(
                            selectedAccent = settings.themeAccent,
                            isDark = palette.isDark,
                            onSelectAccent = onThemeAccentChange
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        SettingSliderRow(
                            title = "Surface opacity",
                            subtitle = "Adjust translucency of cards, folders, drawer, and dialogs",
                            value = settings.surfaceOpacityPercent,
                            min = ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                            max = ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT,
                            step = ThemeAppearanceConfig.SURFACE_OPACITY_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = onSurfaceOpacityChange
                        )


                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Transparent status bar",
                            subtitle = "Show wallpaper behind the top status bar (turn off for a solid black bar)",
                            checked = settings.transparentStatusBar,
                            onCheckedChange = onToggleTransparentStatusBar
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Transparent navigation bar",
                            subtitle = "Show wallpaper behind the bottom navigation bar (turn off for a solid black bar)",
                            checked = settings.transparentNavigationBar,
                            onCheckedChange = onToggleTransparentNavigationBar
                        )
                    }

                    // 2. Grid & Layout
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_widgets,
                        title = "Grid & Layout",
                        summary = gridSummary,
                        expanded = SettingsSectionId.GRID in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.GRID) }
                    ) {
                        GridStepperRow(
                            title = "Home columns",
                            value = settings.homeColumns,
                            min = HomeGridConfig.MIN_COLUMNS,
                            max = HomeGridConfig.MAX_COLUMNS,
                            onChange = { newCols -> onHomeGridSizeChange(newCols, settings.homeRows) }
                        )
                        GridStepperRow(
                            title = "Home rows",
                            value = settings.homeRows,
                            min = HomeGridConfig.MIN_ROWS,
                            max = HomeGridConfig.MAX_ROWS,
                            onChange = { newRows -> onHomeGridSizeChange(settings.homeColumns, newRows) }
                        )
                        GridStepperRow(
                            title = "Drawer columns",
                            value = settings.drawerColumns,
                            min = HomeGridConfig.MIN_DRAWER_COLUMNS,
                            max = HomeGridConfig.MAX_DRAWER_COLUMNS,
                            onChange = onDrawerColumnsChange
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SettingToggleRow(
                            title = "Sub-grid positioning (0.5 cell)",
                            subtitle = "Place icons & folders on half-cell steps; widgets always support 0.5-cell sub-grid resizing",
                            checked = settings.subGridPositioning,
                            onCheckedChange = onToggleSubGridPositioning
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show clock & date",
                            subtitle = "Display the time and date header on the first Home page",
                            checked = settings.showClockAndDate,
                            onCheckedChange = onToggleClockAndDate
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show page indicator",
                            subtitle = "Display page indicator dots at the bottom of multi-page Home screens",
                            checked = settings.showPageIndicator,
                            onCheckedChange = onTogglePageIndicator
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Hide apps in drawer folders",
                            subtitle = "Keep drawer apps hidden from the main list once placed in a drawer folder (still searchable)",
                            checked = settings.hideAppsInDrawerFolders,
                            onCheckedChange = onToggleHideDrawerFolderApps
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Remove widget padding",
                            subtitle = "Remove outer frame, margin, and Android system padding around widgets",
                            checked = settings.removeWidgetPadding,
                            onCheckedChange = onToggleRemoveWidgetPadding
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "One-Handed App Drawer",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        SettingSliderRow(
                            title = "App Drawer height",
                            subtitle = "Dock the drawer at the bottom at reduced height for easier thumb reach (100% = full screen)",
                            value = settings.drawerHeightPercent,
                            min = DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
                            max = DrawerLayoutConfig.MAX_HEIGHT_PERCENT,
                            step = DrawerLayoutConfig.HEIGHT_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = onDrawerHeightPercentChange
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Drawer search bar position",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Place the search bar & menu at the bottom of the App Drawer for one-handed reach",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DrawerSearchBarPosition.entries.forEach { pos ->
                                val isSelected = pos == settings.drawerSearchBarPosition
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onDrawerSearchBarPositionChange(pos) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = pos.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "A–Z fast-scroll rail",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Scrub along the left or right edge of the App Drawer to jump straight to any letter",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DrawerAzRailPosition.entries.forEach { pos ->
                                val isSelected = pos == settings.drawerAzRailPosition
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onDrawerAzRailPositionChange(pos) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = pos.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // 3. Page Margins & Icon Padding
                    val isCustomSpacing = settings.homeHorizontalMarginDp != LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP ||
                        settings.homeVerticalMarginDp != LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP ||
                        settings.iconTilePaddingDp != LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP

                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_resize,
                        title = "Page Margins & Padding",
                        summary = spacingSummary,
                        expanded = SettingsSectionId.SPACING in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.SPACING) }
                    ) {
                        SettingSliderRow(
                            title = "Home side margin",
                            subtitle = "Left & right edge padding on Home pages",
                            value = settings.homeHorizontalMarginDp,
                            min = LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP,
                            max = LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP,
                            step = 2,
                            valueSuffix = "dp",
                            onValueChange = onHomeHorizontalMarginChange
                        )

                        SettingSliderRow(
                            title = "Home top & bottom margin",
                            subtitle = "Vertical edge padding on Home pages",
                            value = settings.homeVerticalMarginDp,
                            min = LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
                            max = LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP,
                            step = 2,
                            valueSuffix = "dp",
                            onValueChange = onHomeVerticalMarginChange
                        )

                        SettingSliderRow(
                            title = "Icon tile padding",
                            subtitle = "Inner spacing around icons & labels on Home and Drawer",
                            value = settings.iconTilePaddingDp,
                            min = LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
                            max = LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP,
                            step = 1,
                            valueSuffix = "dp",
                            onValueChange = onIconTilePaddingChange
                        )

                        if (isCustomSpacing) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = onResetLayoutSpacing) {
                                    Text("Reset spacing to defaults", color = palette.primary)
                                }
                            }
                        }
                    }

                    // 4. Icons & Appearance
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_apps,
                        title = "Icons & Appearance",
                        summary = iconsSummary,
                        expanded = SettingsSectionId.ICONS in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.ICONS) }
                    ) {
                        SettingSliderRow(
                            title = "Icon size",
                            subtitle = "Scale icons across Home, Drawer, and Folders (auto-fits cell width)",
                            value = settings.iconSizePercent,
                            min = IconAppearanceConfig.MIN_SIZE_PERCENT,
                            max = IconAppearanceConfig.MAX_SIZE_PERCENT,
                            step = IconAppearanceConfig.SIZE_STEP_PERCENT,
                            valueSuffix = "%",
                            onValueChange = onIconSizePercentChange
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Icon shape",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        IconShapePickerGrid(
                            selectedShape = settings.iconShape,
                            onSelectShape = onIconShapeChange
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingToggleRow(
                            title = "Reshape legacy icons",
                            subtitle = "Place older non-adaptive icons onto a matching shaped plate for a uniform look",
                            checked = settings.reshapeLegacyIcons,
                            onCheckedChange = onToggleReshapeLegacyIcons
                        )
                    }

                    // 5. Most Used & Search
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_star,
                        title = "Most Used & Search",
                        summary = mostUsedSummary,
                        expanded = SettingsSectionId.MOST_USED in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.MOST_USED) }
                    ) {
                        SettingToggleRow(
                            title = "Show Most Used in Drawer",
                            subtitle = "Show up to 2 rows of your most-used items right after Folders in the App Drawer (7-day half-life)",
                            checked = settings.showMostUsedAppsInDrawer,
                            onCheckedChange = onToggleShowMostUsedAppsInDrawer
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show Most Used folder in Drawer",
                            subtitle = "Display an auto-updated Most Used smart folder (can also be pinned to Home)",
                            checked = settings.showMostUsedFolderInDrawer,
                            onCheckedChange = onToggleShowMostUsedFolderInDrawer
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show sections in App Drawer",
                            subtitle = "Separate Folders, Most Used, and remaining apps with section headers and dividers",
                            checked = settings.showDrawerSections,
                            onCheckedChange = onToggleShowDrawerSections
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show sections in Most Used folder",
                            subtitle = "Group Most Used folder items into Apps, Shortcuts, and Contacts sections",
                            checked = settings.showMostUsedFolderSections,
                            onCheckedChange = onToggleShowMostUsedFolderSections
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Include in Most Used",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Choose which item types appear in Most Used (Drawer & Smart Folder)",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SettingsFilterChip(
                                label = "Apps",
                                iconRes = R.drawable.ic_apps,
                                selected = settings.mostUsedIncludeApps,
                                onClick = { onToggleMostUsedIncludeApps(!settings.mostUsedIncludeApps) },
                                modifier = Modifier.weight(1f)
                            )
                            SettingsFilterChip(
                                label = "Shortcuts",
                                iconRes = R.drawable.ic_shortcut,
                                selected = settings.mostUsedIncludeShortcuts,
                                onClick = { onToggleMostUsedIncludeShortcuts(!settings.mostUsedIncludeShortcuts) },
                                modifier = Modifier.weight(1f)
                            )
                            SettingsFilterChip(
                                label = "Contacts",
                                iconRes = R.drawable.ic_person,
                                selected = settings.mostUsedIncludeContacts,
                                onClick = { onToggleMostUsedIncludeContacts(!settings.mostUsedIncludeContacts) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingSliderRow(
                            title = "Most Used folder limit",
                            subtitle = "Maximum items shown inside the Most Used smart folder",
                            value = settings.mostUsedFolderLimit,
                            min = SmartFolders.MIN_FOLDER_LIMIT,
                            max = SmartFolders.MAX_FOLDER_LIMIT,
                            step = SmartFolders.FOLDER_LIMIT_STEP,
                            valueSuffix = " items",
                            onValueChange = onMostUsedFolderLimitChange
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show recently searched in Drawer",
                            subtitle = "Show recently searched apps, folders, shortcuts & contacts at the top of the App Drawer",
                            checked = settings.showRecentSearchesInDrawer,
                            onCheckedChange = onToggleShowRecentSearchesInDrawer
                        )

                        if (settings.showRecentSearchesInDrawer) {
                            Spacer(modifier = Modifier.height(6.dp))
                            SettingSliderRow(
                                title = "Recently searched items",
                                subtitle = "Maximum number of recently searched items shown in the App Drawer",
                                value = settings.recentSearchLimit,
                                min = RecentSearchConfig.MIN_LIMIT,
                                max = RecentSearchConfig.MAX_LIMIT,
                                step = RecentSearchConfig.LIMIT_STEP,
                                valueSuffix = " items",
                                onValueChange = onRecentSearchLimitChange
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Recently searched layout",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Display as a multi-row icon grid like Most Used, or a compact chip strip",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RecentSearchStyleOption.entries.forEach { option ->
                                    val isSelected = option == settings.recentSearchStyle
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                            .border(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) palette.primary else palette.borderSubtle,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { onRecentSearchStyleChange(option) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            SettingSliderRow(
                                title = "Recently searched corner radius",
                                subtitle = "Adjust corner roundness of recent search chips & item highlights",
                                value = settings.recentSearchCornerRadiusDp,
                                min = RecentSearchConfig.MIN_CORNER_RADIUS_DP,
                                max = RecentSearchConfig.MAX_CORNER_RADIUS_DP,
                                step = RecentSearchConfig.CORNER_RADIUS_STEP_DP,
                                valueSuffix = "dp",
                                onValueChange = onRecentSearchCornerRadiusChange
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(4.dp))

                        ActionMenuRow(
                            iconRes = R.drawable.ic_close,
                            label = "Clear recent searches",
                            tint = palette.textSecondary
                        ) {
                            onClearRecentSearches()
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_delete,
                            label = "Reset most-used history",
                            tint = palette.danger
                        ) {
                            onResetMostUsedHistory()
                        }
                    }

                    // 6. Notifications, Weather & Calendar
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_notifications,
                        title = "Notifications, Weather & Calendar",
                        summary = notifSummary,
                        expanded = SettingsSectionId.NOTIFICATIONS in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.NOTIFICATIONS) }
                    ) {
                        SettingToggleRow(
                            title = "Hide ongoing & non-clearable notifications",
                            subtitle = "Hide persistent & foreground items (media notifications always stay visible at the top)",
                            checked = settings.hideOngoingNotifications,
                            onCheckedChange = onToggleHideOngoingNotifications
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Dynamic widget height",
                            subtitle = "Auto-size the Notification widget to fit active items up to the max height below",
                            checked = settings.notificationDynamicHeight,
                            onCheckedChange = onToggleNotificationDynamicHeight
                        )

                        if (settings.notificationDynamicHeight) {
                            Spacer(modifier = Modifier.height(4.dp))
                            GridStepperRow(
                                title = "Max height",
                                value = settings.notificationMaxHeightDp,
                                min = NotificationWidgetConfig.MIN_MAX_HEIGHT_DP,
                                max = NotificationWidgetConfig.MAX_MAX_HEIGHT_DP,
                                step = NotificationWidgetConfig.HEIGHT_STEP_DP,
                                valueSuffix = "dp",
                                onChange = onNotificationMaxHeightChange
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Swipe to cancel notification",
                            subtitle = "Swipe left or right on clearable notifications to dismiss them",
                            checked = settings.notificationSwipeToCancel,
                            onCheckedChange = onToggleNotificationSwipeToCancel
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Dismiss × button",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Choose where to place the close button on notification cards, or hide it",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val closeOptions = listOf(
                                Triple("Hidden", false, settings.notificationCloseButtonOnLeft),
                                Triple("Left", true, true),
                                Triple("Right", true, false)
                            )
                            closeOptions.forEach { (label, show, onLeft) ->
                                val isSelected = if (!show) {
                                    !settings.showNotificationCloseButton
                                } else {
                                    settings.showNotificationCloseButton && settings.notificationCloseButtonOnLeft == onLeft
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.primary else palette.borderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSetNotificationCloseButtonMode(show, onLeft) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingSliderRow(
                            title = "Notification widget corner radius",
                            subtitle = "Uniformly adjusts outer frame, cards, actions, badges, and conversation bubbles",
                            value = settings.notificationCornerRadiusDp,
                            min = NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
                            max = NotificationWidgetConfig.MAX_CORNER_RADIUS_DP,
                            step = NotificationWidgetConfig.CORNER_RADIUS_STEP_DP,
                            valueSuffix = "dp",
                            onValueChange = onNotificationCornerRadiusChange
                        )

                        ActionMenuRow(
                            iconRes = R.drawable.ic_rule,
                            label = if (notificationRuleCount > 0) {
                                "Notification rules ($notificationRuleCount active)"
                            } else {
                                "Notification rules"
                            },
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onOpenNotificationRules()
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = palette.divider)
                        Spacer(modifier = Modifier.height(8.dp))

                        SettingToggleRow(
                            title = "Show weather (Google Weather API)",
                            subtitle = "Display live temperature, feels-like & rain chance at the top of the Notification card",
                            checked = settings.showWeatherInNotificationCard,
                            onCheckedChange = onToggleShowWeatherInNotificationCard
                        )

                        if (settings.showWeatherInNotificationCard) {
                            val weatherConfigLabel = buildString {
                                append("Google Weather API & location (")
                                append(if (settings.weatherApiKey.isNotBlank()) "Key set" else "Set API key")
                                if (settings.weatherManualLocation.isNotBlank()) {
                                    append(" • ${settings.weatherManualLocation}")
                                }
                                append(" • ${WeatherConfig.formatIntervalLabel(settings.weatherUpdateIntervalMinutes)}")
                                append(if (settings.weatherUseFahrenheit) " • °F)" else " • °C)")
                            }
                            ActionMenuRow(
                                iconRes = R.drawable.ic_weather,
                                label = weatherConfigLabel,
                                tint = palette.primary
                            ) {
                                onDismiss()
                                onConfigureWeatherClick()
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        SettingToggleRow(
                            title = "Show upcoming calendar events",
                            subtitle = "Display your next upcoming calendar events inside the Notification card",
                            checked = settings.showCalendarInNotificationCard,
                            onCheckedChange = onToggleShowCalendarInNotificationCard
                        )

                        if (settings.showCalendarInNotificationCard) {
                            Spacer(modifier = Modifier.height(4.dp))
                            GridStepperRow(
                                title = "Upcoming events shown",
                                value = settings.calendarEventCount,
                                min = CalendarWidgetConfig.MIN_EVENT_COUNT,
                                max = CalendarWidgetConfig.MAX_EVENT_COUNT,
                                onChange = onCalendarEventCountChange
                            )
                        }
                    }

                    // 7. Permissions, Backup & System
                    CollapsibleSettingsSection(
                        iconRes = R.drawable.ic_backup,
                        title = "Permissions, Backup & System",
                        summary = systemSummary,
                        expanded = SettingsSectionId.SYSTEM in expandedSections,
                        onToggle = { toggleSection(SettingsSectionId.SYSTEM) }
                    ) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_notifications,
                            label = if (hasNotificationAccess) {
                                "Notification access (Enabled)"
                            } else {
                                "Notification access (Tap to enable)"
                            }
                        ) {
                            onDismiss()
                            onOpenNotificationAccessSettings()
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_lock,
                            label = if (hasLockAccessibility) {
                                "Lock screen accessibility (Enabled)"
                            } else {
                                "Lock screen accessibility (Tap to enable)"
                            }
                        ) {
                            onDismiss()
                            onOpenAccessibilitySettings()
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_person,
                            label = if (hasContactsPermission) {
                                "Contacts search access (Enabled)"
                            } else {
                                "Contacts search access (Tap to enable)"
                            }
                        ) {
                            onDismiss()
                            onRequestContactsPermission()
                        }

                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        ActionMenuRow(
                            iconRes = R.drawable.ic_backup,
                            label = stringResource(R.string.backup_layout)
                        ) {
                            onDismiss()
                            onBackupLayout()
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_restore,
                            label = stringResource(R.string.restore_layout)
                        ) {
                            onDismiss()
                            onRestoreLayout()
                        }

                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        ActionMenuRow(
                            iconRes = R.drawable.ic_home,
                            label = "Default Home app settings"
                        ) {
                            onDismiss()
                            onOpenDefaultHomeSettings()
                        }

                        ActionMenuRow(
                            iconRes = R.drawable.ic_refresh,
                            label = "Restart launcher"
                        ) {
                            onDismiss()
                            onRestartLauncher()
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                // Sticky bottom footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.done))
                    }
                }
    }
}

@Composable
private fun CollapsibleSettingsSection(
    iconRes: Int,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (expanded) palette.cardSurface else palette.cardSurfaceSubtle)
            .border(
                width = 1.dp,
                color = if (expanded) palette.primary.copy(alpha = 0.45f) else palette.borderSubtle,
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (expanded) palette.primaryContainer else palette.cardSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (expanded) palette.primary else palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = if (expanded) palette.primary else palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
            ) {
                HorizontalDivider(color = palette.divider)
                Spacer(modifier = Modifier.height(10.dp))
                content()
            }
        }
    }
}

@Composable
private fun SettingsFilterChip(
    label: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) palette.primaryContainer else palette.cardSurfaceElevated)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.primary else palette.borderSubtle,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(if (selected) R.drawable.ic_check else iconRes),
            contentDescription = null,
            tint = if (selected) palette.onPrimaryContainer else palette.textMuted,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GridStepperRow(
    title: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    valueSuffix: String = "",
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = LocalLauncherPalette.current.textPrimary
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { if (value > min) onChange((value - step).coerceAtLeast(min)) },
                enabled = value > min,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_remove),
                    contentDescription = "Decrease $title",
                    tint = if (value > min) LocalLauncherPalette.current.textPrimary else LocalLauncherPalette.current.borderSubtle,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = "$value$valueSuffix",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = LocalLauncherPalette.current.primary,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
            IconButton(
                onClick = { if (value < max) onChange((value + step).coerceAtMost(max)) },
                enabled = value < max,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = "Increase $title",
                    tint = if (value < max) LocalLauncherPalette.current.textPrimary else LocalLauncherPalette.current.borderSubtle,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingSliderRow(
    title: String,
    subtitle: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    valueSuffix: String = "dp",
    onValueChange: (Int) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val safeStep = step.coerceAtLeast(1)
    val totalSteps = (((max - min) / safeStep) - 1).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.pillBackground)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "$value$valueSuffix",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
            }
        }
        Slider(
            value = value.coerceIn(min, max).toFloat(),
            onValueChange = { raw ->
                val snapped = min + (((raw - min) / safeStep).roundToInt() * safeStep)
                val clamped = snapped.coerceIn(min, max)
                if (clamped != value) {
                    onValueChange(clamped)
                }
            },
            valueRange = min.toFloat()..max.toFloat(),
            steps = totalSteps,
            colors = SliderDefaults.colors(
                thumbColor = palette.primary,
                activeTrackColor = palette.primary,
                inactiveTrackColor = palette.borderSubtle,
                activeTickColor = palette.onPrimary.copy(alpha = 0.5f),
                inactiveTickColor = palette.textHint.copy(alpha = 0.4f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = LocalLauncherPalette.current.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LocalLauncherPalette.current.textMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun PickFolderForWidgetDialog(
    folders: List<LauncherFolder>,
    onDismiss: () -> Unit,
    onSelectFolder: (LauncherFolder) -> Unit
) {
    val palette = LocalLauncherPalette.current
    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.56f
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.move_to_folder),
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
            ) {
                items(folders, key = { it.id }) { folder ->
                    ActionMenuRow(
                        iconRes = R.drawable.ic_folder,
                        label = folder.name
                    ) {
                        onSelectFolder(folder)
                        onDismiss()
                    }
                }
            }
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

/**
 * In-window Folder overlay displaying live hosted widgets (if any) and the folder's app grid.
 * Supports long-pressing any app icon inside the folder to open its contextual menu immediately.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderOpenOverlay(
    folder: LauncherFolder,
    isLinked: Boolean,
    location: FolderLocation,
    isDraggingOutOfFolder: Boolean,
    heldFolderTileKey: String? = null,
    anchorRect: Rect? = null,
    smartMostUsedEntries: List<MostUsedEntry> = emptyList(),
    showSmartFolderSections: Boolean = false,
    iconSizePercent: Int,
    iconShape: IconShapeOption,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContacts: Map<String, CachedContact>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onStartFolderDrag: (DragPayload, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onEndFolderDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelFolderDrag: () -> Unit,
    onRenameClick: () -> Unit,
    onManageAppsClick: () -> Unit,
    onAddWidgetClick: () -> Unit,
    onAddShortcutClick: (() -> Unit)? = null,
    onAddContactClick: (() -> Unit)? = null,
    defaultRemoveWidgetPadding: Boolean = false,
    onResizeFolderWidget: (folderWidgetId: String, deltaDp: Int) -> Unit,
    onOpenFolderWidgetSettings: (appWidgetId: Int) -> Unit,
    onToggleFolderWidgetPadding: (folderWidgetId: String) -> Unit,
    onMoveFolderWidgetToHome: (folderWidgetId: String) -> Unit,
    onRebindFolderWidget: (FolderWidget) -> Unit,
    onRemoveFolderWidget: (folderWidgetId: String) -> Unit,
    onLinkToggle: () -> Unit,
    onDeleteOrUnlinkClick: () -> Unit,
    onDeleteEverywhereClick: (() -> Unit)? = null,
    onResetMostUsedClick: (() -> Unit)? = null
) {
    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val resolvedAppIconByPackage = remember(appIconByPackage, appsByKey) {
        appIconByPackage.ifEmpty { appsByKey.values.associate { it.packageName to it.icon } }
    }
    val folderApps = remember(folder.appKeys, appsByKey) {
        folder.appKeys.mapNotNull { appsByKey[it] }
    }
    val folderShortcuts = remember(folder.shortcutIds, pinnedShortcuts) {
        folder.shortcutIds.mapNotNull { pinnedShortcuts[it] }
    }
    val folderContacts = remember(folder.contactLookupKeys, cachedContacts) {
        folder.contactLookupKeys.mapNotNull { cachedContacts[it] }
    }
    val folderIconSize = (46.dp * (iconSizePercent / 100f)).coerceIn(32.dp, 76.dp)
    var editingWidgetId by remember(folder.id) { mutableStateOf<String?>(null) }
    var overflowMenuExpanded by remember(folder.id) { mutableStateOf(false) }

    val hasAnyContent = if (isSmart) {
        smartMostUsedEntries.isNotEmpty()
    } else {
        folder.widgets.isNotEmpty() || folderApps.isNotEmpty() || folderShortcuts.isNotEmpty() || folderContacts.isNotEmpty()
    }

    // Keep modifier node structure constant across drag states so active pointerInput is never cancelled
    val overlayPalette = LocalLauncherPalette.current
    val folderPopupShape = RoundedCornerShape(24.dp)
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = heldFolderTileKey != null,
        preferFolderZonePlacement = true,
        isHiddenForDrag = isDraggingOutOfFolder,
        maxPopupWidth = 396.dp,
        maxPopupHeightFraction = 0.74f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier
                .fillMaxWidth()
                .heightIn(max = 600.dp),
            shape = folderPopupShape,
            color = Color.Transparent,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .clip(folderPopupShape)
                    .background(overlayPalette.dialogSurface)
                    .border(1.dp, overlayPalette.borderSubtle, folderPopupShape)
                    .padding(16.dp)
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
                            color = LocalLauncherPalette.current.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (heldFolderTileKey != null && !isDraggingOutOfFolder) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Drag out to move • Release for options",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalLauncherPalette.current.primary,
                                fontWeight = FontWeight.Medium
                            )
                        } else if (isSmart) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(LocalLauncherPalette.current.warningContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_star),
                                    contentDescription = null,
                                    tint = LocalLauncherPalette.current.tertiary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Recency-weighted • 7-day half-life",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalLauncherPalette.current.warning
                                )
                            }
                        } else if (isLinked) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(LocalLauncherPalette.current.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_link),
                                    contentDescription = null,
                                    tint = LocalLauncherPalette.current.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Linked in Home & Drawer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalLauncherPalette.current.primary
                                )
                            }
                        }
                    }

                    Box {
                        val palette = LocalLauncherPalette.current
                        IconButton(
                            onClick = { overflowMenuExpanded = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = stringResource(R.string.more_options),
                                tint = palette.textSecondary
                            )
                        }

                        DropdownMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false }
                        ) {
                            if (!isSmart) {
                                DropdownMenuItem(
                                    text = { Text("Add / manage apps") },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_add),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onManageAppsClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.add_widget_to_folder)) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_widgets),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onAddWidgetClick()
                                    }
                                )
                                if (onAddShortcutClick != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.add_shortcut)) },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_shortcut),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onAddShortcutClick()
                                        }
                                    )
                                }
                                if (onAddContactClick != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.add_contact)) },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_person),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onAddContactClick()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Rename folder") },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_edit),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onRenameClick()
                                    }
                                )
                                HorizontalDivider(color = palette.divider)
                            }

                            if (!isLinked) {
                                val linkLabel = if (location == FolderLocation.DRAWER) {
                                    if (isSmart) "Pin to Home" else "Link to Home"
                                } else {
                                    if (isSmart) "Show in Drawer" else "Link to Drawer"
                                }
                                val linkIcon = when {
                                    !isSmart -> R.drawable.ic_link
                                    location == FolderLocation.DRAWER -> R.drawable.ic_home
                                    else -> R.drawable.ic_apps
                                }
                                DropdownMenuItem(
                                    text = { Text(linkLabel) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(linkIcon),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onLinkToggle()
                                    }
                                )
                            }

                            if (isLinked || isSmart) {
                                val unlinkLabel = if (location == FolderLocation.HOME) {
                                    if (isSmart) "Remove from Home" else "Unlink from Home"
                                } else {
                                    if (isSmart) "Hide in Drawer" else "Unlink from Drawer"
                                }
                                DropdownMenuItem(
                                    text = { Text(unlinkLabel, color = palette.danger) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_close),
                                            contentDescription = null,
                                            tint = palette.danger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onDeleteOrUnlinkClick()
                                    }
                                )
                            }

                            if (isSmart && onResetMostUsedClick != null && hasAnyContent) {
                                DropdownMenuItem(
                                    text = { Text("Reset most-used history", color = palette.danger) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_delete),
                                            contentDescription = null,
                                            tint = palette.danger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onResetMostUsedClick()
                                    }
                                )
                            } else if (!isSmart) {
                                val deleteAction = if (!isLinked) onDeleteOrUnlinkClick else onDeleteEverywhereClick
                                if (deleteAction != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (isLinked) "Delete folder everywhere" else "Delete folder",
                                                color = palette.danger
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_delete),
                                                contentDescription = null,
                                                tint = palette.danger,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            deleteAction()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!hasAnyContent) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSmart) {
                            Text(
                                text = "Launch apps, shortcuts, or contacts and your most-used ones will appear here automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalLauncherPalette.current.textMuted
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                TextButton(onClick = onManageAppsClick) {
                                    Text("Add apps to folder")
                                }
                                if (onAddContactClick != null) {
                                    TextButton(onClick = onAddContactClick) {
                                        Text("Add contact to folder")
                                    }
                                }
                                TextButton(onClick = onAddWidgetClick) {
                                    Text("Add widget to folder")
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 500.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isSmart) {
                            if (showSmartFolderSections) {
                                val smartApps = remember(smartMostUsedEntries) {
                                    smartMostUsedEntries.filterIsInstance<MostUsedEntry.App>()
                                }
                                val smartShortcuts = remember(smartMostUsedEntries) {
                                    smartMostUsedEntries.filterIsInstance<MostUsedEntry.Shortcut>()
                                }
                                val smartContacts = remember(smartMostUsedEntries) {
                                    smartMostUsedEntries.filterIsInstance<MostUsedEntry.Contact>()
                                }
                                val sections = buildList<Triple<String, Color, List<MostUsedEntry>>> {
                                    if (smartApps.isNotEmpty()) add(Triple("Apps", overlayPalette.primary, smartApps))
                                    if (smartShortcuts.isNotEmpty()) add(Triple("Shortcuts", overlayPalette.tertiary, smartShortcuts))
                                    if (smartContacts.isNotEmpty()) add(Triple("Contacts", overlayPalette.secondary, smartContacts))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    sections.forEachIndexed { idx, (sectionTitle, accentColor, sectionEntries) ->
                                        if (idx > 0) {
                                            HorizontalDivider(color = overlayPalette.divider)
                                        }
                                        Text(
                                            text = sectionTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accentColor,
                                            modifier = Modifier.padding(start = 2.dp)
                                        )
                                        SmartFolderEntriesGrid(
                                            entries = sectionEntries,
                                            folderId = folder.id,
                                            location = location,
                                            heldFolderTileKey = heldFolderTileKey,
                                            folderIconSize = folderIconSize,
                                            iconShape = iconShape,
                                            appsByKey = appsByKey,
                                            appIconByPackage = resolvedAppIconByPackage,
                                            pinnedShortcuts = pinnedShortcuts,
                                            shortcutIcons = shortcutIcons,
                                            cachedContactPhotos = cachedContactPhotos,
                                            onDismiss = onDismiss,
                                            onLaunchApp = onLaunchApp,
                                            onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                            onOpenContact = onOpenContact,
                                            onStartFolderDrag = onStartFolderDrag,
                                            onFolderDragDelta = onFolderDragDelta,
                                            onEndFolderDrag = onEndFolderDrag,
                                            onCancelFolderDrag = onCancelFolderDrag
                                        )
                                    }
                                }
                            } else {
                                // Unified section-less ranked grid for Most Used (apps, shortcuts & contacts together)
                                SmartFolderEntriesGrid(
                                    entries = smartMostUsedEntries,
                                    folderId = folder.id,
                                    location = location,
                                    heldFolderTileKey = heldFolderTileKey,
                                    folderIconSize = folderIconSize,
                                    iconShape = iconShape,
                                    appsByKey = appsByKey,
                                    appIconByPackage = resolvedAppIconByPackage,
                                    pinnedShortcuts = pinnedShortcuts,
                                    shortcutIcons = shortcutIcons,
                                    cachedContactPhotos = cachedContactPhotos,
                                    onDismiss = onDismiss,
                                    onLaunchApp = onLaunchApp,
                                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                    onOpenContact = onOpenContact,
                                    onStartFolderDrag = onStartFolderDrag,
                                    onFolderDragDelta = onFolderDragDelta,
                                    onEndFolderDrag = onEndFolderDrag,
                                    onCancelFolderDrag = onCancelFolderDrag
                                )
                            }
                        } else {
                            // Live widgets inside this folder
                            if (folder.widgets.isNotEmpty()) {
                                folder.widgets.forEach { fw ->
                                    key(fw.id) {
                                        FolderWidgetCard(
                                            folderWidget = fw,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager,
                                            isEditing = editingWidgetId == fw.id,
                                            removePadding = fw.removePadding ?: defaultRemoveWidgetPadding,
                                            onLongPress = { editingWidgetId = fw.id },
                                            onFinishEdit = { editingWidgetId = null },
                                            onResizeDeltaDp = { delta ->
                                                onResizeFolderWidget(fw.id, delta)
                                            },
                                            onWidgetSettingsClick = {
                                                editingWidgetId = null
                                                onOpenFolderWidgetSettings(fw.appWidgetId)
                                            },
                                            onToggleRemovePadding = {
                                                onToggleFolderWidgetPadding(fw.id)
                                            },
                                            onMoveToHome = {
                                                editingWidgetId = null
                                                onMoveFolderWidgetToHome(fw.id)
                                            },
                                            onRebindWidgetClick = { onRebindFolderWidget(fw) },
                                            onRemove = {
                                                if (editingWidgetId == fw.id) editingWidgetId = null
                                                onRemoveFolderWidget(fw.id)
                                            }
                                        )
                                    }
                                }
                                Text(
                                    text = "Long-press a folder widget to resize, move to Home, or remove",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalLauncherPalette.current.textHint
                                )
                            }

                            // Apps grid inside this folder (hold & drag out to Home, Drawer, or another folder!)
                            if (folderApps.isNotEmpty()) {
                                val rows = remember(folderApps) { folderApps.chunked(4) }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    rows.forEach { rowApps ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            rowApps.forEach { app ->
                                                val tileKey = "folder_app:${folder.id}:${app.key}"
                                                DraggableFolderTile(
                                                    tileKey = tileKey,
                                                    payload = DragPayload.FolderApp(
                                                        folderId = folder.id,
                                                        appKey = app.key,
                                                        fromLocation = location,
                                                        isSmartFolder = false
                                                    ),
                                                    isHeld = heldFolderTileKey == tileKey,
                                                    onClick = {
                                                        onDismiss()
                                                        onLaunchApp(app)
                                                    },
                                                    onStartDrag = onStartFolderDrag,
                                                    onDragDelta = onFolderDragDelta,
                                                    onEndDrag = onEndFolderDrag,
                                                    onCancelDrag = onCancelFolderDrag,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    AppIconImage(app = app, size = folderIconSize, iconShape = iconShape)
                                                    Spacer(modifier = Modifier.height(5.dp))
                                                    GridTileLabel(app.label)
                                                }
                                            }
                                            repeat(4 - rowApps.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }

                            // Pinned shortcuts inside this folder (hold & drag out!)
                            if (folderShortcuts.isNotEmpty()) {
                                if (folderApps.isNotEmpty()) {
                                    HorizontalDivider(color = LocalLauncherPalette.current.divider)
                                }
                                val shortcutRows = remember(folderShortcuts) { folderShortcuts.chunked(4) }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    shortcutRows.forEach { rowShortcuts ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            rowShortcuts.forEach { sc ->
                                                val parentIcon = resolvedAppIconByPackage[sc.packageName]
                                                val tileKey = "folder_sc:${folder.id}:${sc.id}"
                                                DraggableFolderTile(
                                                    tileKey = tileKey,
                                                    payload = DragPayload.FolderShortcut(
                                                        folderId = folder.id,
                                                        shortcutId = sc.id,
                                                        fromLocation = location,
                                                        isSmartFolder = false
                                                    ),
                                                    isHeld = heldFolderTileKey == tileKey,
                                                    onClick = {
                                                        onDismiss()
                                                        onLaunchPinnedShortcut(sc)
                                                    },
                                                    onStartDrag = onStartFolderDrag,
                                                    onDragDelta = onFolderDragDelta,
                                                    onEndDrag = onEndFolderDrag,
                                                    onCancelDrag = onCancelFolderDrag,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    PinnedShortcutIcon(
                                                        shortcut = sc,
                                                        icon = shortcutIcons[sc.id],
                                                        parentAppIcon = parentIcon,
                                                        size = folderIconSize,
                                                        iconShape = iconShape
                                                    )
                                                    Spacer(modifier = Modifier.height(5.dp))
                                                    GridTileLabel(sc.label)
                                                }
                                            }
                                            repeat(4 - rowShortcuts.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }

                            // Contacts inside this folder (hold & drag out!)
                            if (folderContacts.isNotEmpty()) {
                                if (folderApps.isNotEmpty() || folderShortcuts.isNotEmpty()) {
                                    HorizontalDivider(color = LocalLauncherPalette.current.divider)
                                }
                                val contactRows = remember(folderContacts) { folderContacts.chunked(4) }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    contactRows.forEach { rowContacts ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            rowContacts.forEach { contact ->
                                                val tileKey = "folder_contact:${folder.id}:${contact.lookupKey}"
                                                DraggableFolderTile(
                                                    tileKey = tileKey,
                                                    payload = DragPayload.FolderContact(
                                                        folderId = folder.id,
                                                        lookupKey = contact.lookupKey,
                                                        fromLocation = location,
                                                        isSmartFolder = false
                                                    ),
                                                    isHeld = heldFolderTileKey == tileKey,
                                                    onClick = {
                                                        onDismiss()
                                                        onOpenContact(contact)
                                                    },
                                                    onStartDrag = onStartFolderDrag,
                                                    onDragDelta = onFolderDragDelta,
                                                    onEndDrag = onEndFolderDrag,
                                                    onCancelDrag = onCancelFolderDrag,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    ContactAvatarIcon(
                                                        displayName = contact.displayName,
                                                        photo = cachedContactPhotos[contact.lookupKey],
                                                        size = folderIconSize,
                                                        iconShape = iconShape
                                                    )
                                                    Spacer(modifier = Modifier.height(5.dp))
                                                    GridTileLabel(contact.displayName)
                                                }
                                            }
                                            repeat(4 - rowContacts.size) {
                                                Spacer(modifier = Modifier.weight(1f))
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
private fun SmartFolderEntriesGrid(
    entries: List<MostUsedEntry>,
    folderId: String,
    location: FolderLocation,
    heldFolderTileKey: String?,
    folderIconSize: Dp,
    iconShape: IconShapeOption,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onStartFolderDrag: (DragPayload, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onEndFolderDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelFolderDrag: () -> Unit
) {
    val rankedRows = remember(entries) { entries.chunked(4) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rankedRows.forEach { rowEntries ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowEntries.forEach { entry ->
                    when (entry) {
                        is MostUsedEntry.App -> {
                            val app = appsByKey[entry.appKey]
                            if (app != null) {
                                val tileKey = "folder_app:$folderId:${app.key}"
                                DraggableFolderTile(
                                    tileKey = tileKey,
                                    payload = DragPayload.FolderApp(
                                        folderId = folderId,
                                        appKey = app.key,
                                        fromLocation = location,
                                        isSmartFolder = true
                                    ),
                                    isHeld = heldFolderTileKey == tileKey,
                                    onClick = {
                                        onDismiss()
                                        onLaunchApp(app)
                                    },
                                    onStartDrag = onStartFolderDrag,
                                    onDragDelta = onFolderDragDelta,
                                    onEndDrag = onEndFolderDrag,
                                    onCancelDrag = onCancelFolderDrag,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AppIconImage(app = app, size = folderIconSize, iconShape = iconShape)
                                    Spacer(modifier = Modifier.height(5.dp))
                                    GridTileLabel(app.label)
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        is MostUsedEntry.Shortcut -> {
                            val sc = pinnedShortcuts[entry.shortcutId]
                            if (sc != null) {
                                val parentIcon = appIconByPackage[sc.packageName]
                                val tileKey = "folder_sc:$folderId:${sc.id}"
                                DraggableFolderTile(
                                    tileKey = tileKey,
                                    payload = DragPayload.FolderShortcut(
                                        folderId = folderId,
                                        shortcutId = sc.id,
                                        fromLocation = location,
                                        isSmartFolder = true
                                    ),
                                    isHeld = heldFolderTileKey == tileKey,
                                    onClick = {
                                        onDismiss()
                                        onLaunchPinnedShortcut(sc)
                                    },
                                    onStartDrag = onStartFolderDrag,
                                    onDragDelta = onFolderDragDelta,
                                    onEndDrag = onEndFolderDrag,
                                    onCancelDrag = onCancelFolderDrag,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    PinnedShortcutIcon(
                                        shortcut = sc,
                                        icon = shortcutIcons[sc.id],
                                        parentAppIcon = parentIcon,
                                        size = folderIconSize,
                                        iconShape = iconShape
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    GridTileLabel(sc.label)
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        is MostUsedEntry.Contact -> {
                            val contact = entry.contact
                            val tileKey = "folder_contact:$folderId:${contact.lookupKey}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderContact(
                                    folderId = folderId,
                                    lookupKey = contact.lookupKey,
                                    fromLocation = location,
                                    isSmartFolder = true
                                ),
                                isHeld = heldFolderTileKey == tileKey,
                                onClick = {
                                    onDismiss()
                                    onOpenContact(contact)
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = folderIconSize,
                                    iconShape = iconShape
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(contact.displayName)
                            }
                        }
                    }
                }
                repeat(4 - rowEntries.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private class FolderTilePositionHolder {
    var rootPosition: Offset = Offset.Zero
    var tileCoords: LayoutCoordinates? = null
}

@Composable
private fun DraggableFolderTile(
    tileKey: String,
    payload: DragPayload,
    isHeld: Boolean,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalLauncherPalette.current
    val dragSlopPx = with(LocalDensity.current) { 7.dp.toPx() }
    val posHolder = remember(tileKey) { FolderTilePositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStart by rememberUpdatedState(onStartDrag)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onEndDrag)
    val latestCancel by rememberUpdatedState(onCancelDrag)

    Column(
        modifier = modifier
            .onGloballyPositioned { coords ->
                posHolder.tileCoords = coords
                posHolder.rootPosition = coords.positionInRoot()
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (isHeld) palette.primaryContainer.copy(alpha = 0.7f) else Color.Transparent)
            .border(
                width = if (isHeld) 1.5.dp else 0.dp,
                color = if (isHeld) palette.primary else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .pointerInput(tileKey) {
                var movedDistance = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        movedDistance = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val startRoot = posHolder.tileCoords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(localOffset)
                            ?: (posHolder.rootPosition + localOffset)
                        latestStart(latestPayload, startRoot)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        movedDistance += dragAmount.getDistance()
                        latestDelta(dragAmount)
                    },
                    onDragEnd = {
                        latestEnd(movedDistance < dragSlopPx)
                    },
                    onDragCancel = {
                        latestCancel()
                    }
                )
            }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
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

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.84f
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = LocalLauncherPalette.current.textPrimary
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
                                color = LocalLauncherPalette.current.textPrimary,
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
                        color = LocalLauncherPalette.current.textMuted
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

@Composable
fun RenameFolderDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    val palette = LocalLauncherPalette.current

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.44f
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(
                text = "Rename folder",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                TextButton(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isNotEmpty()) onConfirm(trimmed)
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

@Composable
fun FolderOptionsOverlay(
    folder: LauncherFolder,
    location: FolderLocation,
    isLinked: Boolean,
    isPointerStillDown: Boolean,
    anchorRect: Rect? = null,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onAddWidget: () -> Unit,
    onRename: () -> Unit,
    onManageApps: () -> Unit,
    onLinkToOther: () -> Unit,
    onUnlinkCurrent: () -> Unit,
    onDeleteEverywhere: () -> Unit,
    onResetMostUsed: (() -> Unit)? = null,
    onRemoveFromRecentSearches: (() -> Unit)? = null
) {
    val isSmart = SmartFolders.isSmartFolder(folder.id)

    val palette = LocalLauncherPalette.current
    val popupShape = RoundedCornerShape(22.dp)
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        maxPopupWidth = 280.dp,
        maxPopupHeightFraction = 0.64f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier.fillMaxWidth(),
            shape = popupShape,
            color = Color.Transparent,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .clip(popupShape)
                    .background(palette.dialogSurface)
                    .border(1.dp, palette.borderSubtle, popupShape)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = LocalLauncherPalette.current.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                val subtitleText = when {
                    isPointerStillDown -> "Lift to select • Drag to move"
                    isSmart -> "Recency-weighted • 7-day half-life"
                    isLinked -> "Linked between Drawer & Home"
                    else -> null
                }
                if (subtitleText != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSmart && !isPointerStillDown) LocalLauncherPalette.current.warning else LocalLauncherPalette.current.primary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OptionRow("Open folder") { onDismiss(); onOpen() }
                if (!isSmart) {
                    OptionRow("Add widget to folder") { onDismiss(); onAddWidget() }
                    OptionRow("Rename folder") { onDismiss(); onRename() }
                    OptionRow("Add / remove apps") { onDismiss(); onManageApps() }
                }
                if (!isLinked) {
                    val linkLabel = if (location == FolderLocation.DRAWER) {
                        if (isSmart) "Pin to Home Screen" else "Link to Home Screen"
                    } else {
                        if (isSmart) "Show in App Drawer" else "Link to App Drawer"
                    }
                    OptionRow(linkLabel) { onDismiss(); onLinkToOther() }
                } else {
                    val unlinkLabel = if (location == FolderLocation.HOME) {
                        if (isSmart) "Remove from Home" else "Unlink from Home (keep in Drawer)"
                    } else {
                        if (isSmart) "Hide in App Drawer" else "Unlink from Drawer (keep on Home)"
                    }
                    OptionRow(unlinkLabel) { onDismiss(); onUnlinkCurrent() }
                }
                if (isSmart && onResetMostUsed != null) {
                    OptionRow(
                        label = "Reset most-used history",
                        tint = LocalLauncherPalette.current.danger
                    ) {
                        onDismiss()
                        onResetMostUsed()
                    }
                } else if (!isSmart) {
                    OptionRow(
                        label = if (isLinked) "Delete folder everywhere" else "Delete folder",
                        tint = LocalLauncherPalette.current.danger
                    ) {
                        onDismiss()
                        onDeleteEverywhere()
                    }
                }
                if (onRemoveFromRecentSearches != null) {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    OptionRow(
                        label = "Remove from recently searched",
                        tint = palette.warning
                    ) {
                        onDismiss()
                        onRemoveFromRecentSearches()
                    }
                }
            }
        }
    }
}

private data class WidgetAppGroup(
    val packageName: String,
    val appName: String,
    val items: List<WidgetProviderItem>
)

@Composable
fun WidgetPickerDialog(
    title: String = "Add Widget",
    widgets: List<WidgetProviderItem>,
    appIconsByPackage: Map<String, ImageBitmap?> = emptyMap(),
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSelectWidget: (WidgetProviderItem) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var query by remember { mutableStateOf("") }
    var expandedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }

    val groups = remember(widgets, query) {
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            widgets
        } else {
            widgets.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.appName.contains(trimmed, ignoreCase = true)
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
    val allExpanded = groups.isNotEmpty() && groups.all { it.packageName in expandedPackages }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.86f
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
                if (!isSearching && groups.size > 1) {
                    TextButton(
                        onClick = {
                            expandedPackages = if (allExpanded) {
                                emptySet()
                            } else {
                                groups.map { it.packageName }.toSet()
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
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textPrimary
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

            Spacer(modifier = Modifier.height(10.dp))

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Loading widgets…", color = palette.textSecondary)
                    }
                }
                groups.isEmpty() -> {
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
                            .heightIn(max = 460.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                                            .clickable { onSelectWidget(item) }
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
private fun ActionMenuRow(
    iconRes: Int,
    label: String,
    tint: Color = LocalLauncherPalette.current.textPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            color = tint,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun OptionRow(
    label: String,
    tint: Color = LocalLauncherPalette.current.textPrimary,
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

@Composable
fun LockShortcutOptionsOverlay(
    hasAccessibilityEnabled: Boolean,
    isPointerStillDown: Boolean,
    anchorRect: Rect? = null,
    onDismiss: () -> Unit,
    onLockNow: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRemoveFromHome: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val popupShape = RoundedCornerShape(22.dp)
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        maxPopupWidth = 272.dp,
        maxPopupHeightFraction = 0.56f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier.fillMaxWidth(),
            shape = popupShape,
            color = Color.Transparent,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .clip(popupShape)
                    .background(palette.dialogSurface)
                    .border(1.dp, palette.borderSubtle, popupShape)
                    .padding(16.dp)
            ) {
                Text(
                    text = "Lock Screen Shortcut",
                    style = MaterialTheme.typography.titleLarge,
                    color = LocalLauncherPalette.current.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                if (isPointerStillDown) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Lift to select • Drag to move",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalLauncherPalette.current.primary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OptionRow("Lock screen now") {
                    onDismiss()
                    onLockNow()
                }
                OptionRow(
                    if (hasAccessibilityEnabled) {
                        "Accessibility settings (Enabled)"
                    } else {
                        "Enable Accessibility service"
                    }
                ) {
                    onDismiss()
                    onOpenAccessibilitySettings()
                }
                OptionRow(
                    label = "Remove from Home",
                    tint = LocalLauncherPalette.current.danger
                ) {
                    onDismiss()
                    onRemoveFromHome()
                }
            }
        }
    }
}

@Composable
private fun IconShapePickerGrid(
    selectedShape: IconShapeOption,
    onSelectShape: (IconShapeOption) -> Unit
) {
    val rows = remember { IconShapeOption.entries.chunked(3) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowShapes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowShapes.forEach { option ->
                    val isSelected = option == selectedShape
                    val previewShape = remember(option) { iconComposeShape(option) }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) LocalLauncherPalette.current.primaryContainer else LocalLauncherPalette.current.cardSurfaceSubtle)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) LocalLauncherPalette.current.primary else LocalLauncherPalette.current.borderSubtle,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectShape(option) }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(previewShape)
                                .background(if (isSelected) LocalLauncherPalette.current.primary else LocalLauncherPalette.current.textHint)
                                .border(1.dp, if (isSelected) LocalLauncherPalette.current.textPrimary else LocalLauncherPalette.current.borderStrong, previewShape)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) LocalLauncherPalette.current.textPrimary else LocalLauncherPalette.current.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PinnedShortcutOptionsOverlay(
    shortcut: PinnedShortcut,
    icon: ImageBitmap?,
    parentAppIcon: ImageBitmap?,
    iconShape: IconShapeOption,
    isOnHomeContext: Boolean,
    isInDrawerContext: Boolean = false,
    isAlreadyInDrawer: Boolean = false,
    isMostUsedOnly: Boolean = false,
    isPointerStillDown: Boolean,
    anchorRect: Rect? = null,
    folders: List<LauncherFolder>,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onMoveToHome: (() -> Unit)?,
    onAddToDrawer: (() -> Unit)? = null,
    onMoveToFolder: (String) -> Unit,
    onRemove: () -> Unit,
    onRemoveFromRecentSearches: (() -> Unit)? = null
) {
    var pickingFolder by remember(shortcut.id) { mutableStateOf(false) }

    val palette = LocalLauncherPalette.current
    val popupShape = RoundedCornerShape(22.dp)
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        maxPopupWidth = 290.dp,
        maxPopupHeightFraction = 0.64f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier.fillMaxWidth(),
            shape = popupShape,
            color = Color.Transparent,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .clip(popupShape)
                    .background(palette.dialogSurface)
                    .border(1.dp, palette.borderSubtle, popupShape)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PinnedShortcutIcon(
                        shortcut = shortcut,
                        icon = icon,
                        parentAppIcon = parentAppIcon,
                        size = 40.dp,
                        iconShape = iconShape
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = shortcut.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = LocalLauncherPalette.current.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPointerStillDown) {
                                "Lift to select • Drag to move"
                            } else {
                                shortcut.packageName.ifBlank { "Pinned shortcut" }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPointerStillDown) LocalLauncherPalette.current.primary else LocalLauncherPalette.current.textHint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (pickingFolder) {
                    HorizontalDivider(color = LocalLauncherPalette.current.divider)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Move shortcut to folder",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalLauncherPalette.current.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        items(folders, key = { it.id }) { folder ->
                            ActionMenuRow(
                                iconRes = R.drawable.ic_folder,
                                label = folder.name,
                                onClick = {
                                    onMoveToFolder(folder.id)
                                    onDismiss()
                                }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { pickingFolder = false }) {
                            Text("Back")
                        }
                    }
                } else {
                    OptionRow("Open shortcut") {
                        onDismiss()
                        onOpen()
                    }
                    if (!isOnHomeContext && onMoveToHome != null) {
                        OptionRow(if (isInDrawerContext || isMostUsedOnly) "Pin to Home Screen" else "Move to Home Screen") {
                            onDismiss()
                            onMoveToHome()
                        }
                    }
                    if (!isInDrawerContext && !isAlreadyInDrawer && onAddToDrawer != null) {
                        OptionRow("Add to App Drawer") {
                            onDismiss()
                            onAddToDrawer()
                        }
                    }
                    if ((isOnHomeContext || isInDrawerContext || isMostUsedOnly) && folders.isNotEmpty()) {
                        OptionRow("Move to folder") {
                            pickingFolder = true
                        }
                    }
                    if (onRemoveFromRecentSearches != null) {
                        OptionRow(
                            label = "Remove from recently searched",
                            tint = palette.warning
                        ) {
                            onDismiss()
                            onRemoveFromRecentSearches()
                        }
                    }
                    OptionRow(
                        label = when {
                            isOnHomeContext -> "Remove from Home"
                            isMostUsedOnly -> "Remove from Most Used"
                            isInDrawerContext -> "Remove from App Drawer"
                            else -> "Remove from folder"
                        },
                        tint = LocalLauncherPalette.current.danger
                    ) {
                        onDismiss()
                        onRemove()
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
    onDismiss: () -> Unit,
    onConfirm: (PinDestination) -> Unit
) {
    var pickingFolder by remember(title, isWidget) { mutableStateOf(false) }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.72f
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
                        .clip(RoundedCornerShape(16.dp))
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
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                    ) {
                        items(folders, key = { it.id }) { folder ->
                            ActionMenuRow(
                                iconRes = R.drawable.ic_folder,
                                label = folder.name,
                                onClick = { onConfirm(PinDestination.FolderTarget(folder.id)) }
                            )
                        }
                    }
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

                    if (folders.isNotEmpty()) {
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
@Composable
private fun ThemeModePickerRow(
    selectedMode: ThemeModeOption,
    onSelectMode: (ThemeModeOption) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val rows = remember {
        listOf(
            listOf(ThemeModeOption.DARK, ThemeModeOption.AMOLED, ThemeModeOption.LIGHT),
            listOf(ThemeModeOption.SYSTEM, ThemeModeOption.WALLPAPER)
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowModes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowModes.forEach { option ->
                    val isSelected = option == selectedMode
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) palette.primary else palette.borderSubtle,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectMode(option) }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeAccentPickerRow(
    selectedAccent: ThemeAccentOption,
    isDark: Boolean,
    onSelectAccent: (ThemeAccentOption) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ThemeAccentOption.entries.forEach { option ->
            val isSelected = option == selectedAccent
            val swatchArgb = if (isDark) option.darkPrimaryArgb else option.lightPrimaryArgb
            val swatchColor = when {
                option == ThemeAccentOption.WALLPAPER -> palette.extractedWallpaperColors.firstOrNull() ?: palette.primary
                swatchArgb != null -> Color(swatchArgb)
                else -> palette.primary
            }
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.primary else palette.borderSubtle,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectAccent(option) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(1.dp, palette.borderStrong, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = if (isDark && option == ThemeAccentOption.MONO) Color.Black else Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.onPrimaryContainer else palette.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}


@Composable
private fun WallpaperVariantPickerRow(
    selectedVariant: WallpaperThemeVariant,
    onSelectVariant: (WallpaperThemeVariant) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WallpaperThemeVariant.entries.forEach { variant ->
            val isSelected = variant == selectedVariant
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceSubtle)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.primary else palette.borderSubtle,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectVariant(variant) }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = variant.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun WallpaperColorSourcePickerRow(
    selectedSource: WallpaperColorSource,
    supportsMaterialYou: Boolean,
    onSelectSource: (WallpaperColorSource) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val options = if (supportsMaterialYou) {
        WallpaperColorSource.entries
    } else {
        listOf(WallpaperColorSource.DIRECT)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { source ->
            val isSelected = source == selectedSource || (!supportsMaterialYou && source == WallpaperColorSource.DIRECT)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceSubtle)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.primary else palette.borderSubtle,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectSource(source) }
                    .padding(vertical = 8.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = source.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ExtractedWallpaperColorsStrip(
    swatches: List<Color>
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (swatches.isNotEmpty()) "Extracted wallpaper colors" else "No wallpaper colors reported",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (swatches.isNotEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                swatches.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(1.dp, palette.borderStrong, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun WeatherConfigDialog(
    currentApiKey: String,
    currentManualLocation: String,
    currentUseFahrenheit: Boolean,
    currentUpdateIntervalMinutes: Int,
    hasLocationPermission: Boolean,
    onDismiss: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onSave: (apiKey: String, manualLocation: String, useFahrenheit: Boolean, updateIntervalMinutes: Int) -> Unit
) {
    var apiKey by remember(currentApiKey) { mutableStateOf(currentApiKey) }
    var manualLocation by remember(currentManualLocation) { mutableStateOf(currentManualLocation) }
    var useFahrenheit by remember(currentUseFahrenheit) { mutableStateOf(currentUseFahrenheit) }
    var updateIntervalMinutes by remember(currentUpdateIntervalMinutes) { mutableStateOf(currentUpdateIntervalMinutes) }
    val palette = LocalLauncherPalette.current

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.84f
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_weather),
                        contentDescription = null,
                        tint = palette.tertiary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Google Weather Settings",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Uses Google Maps Platform Weather API (weather.googleapis.com/v1/currentConditions:lookup). Enable \"Weather API\" on your Google Cloud project and paste your API key below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )

                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Google Weather API Key") },
                    placeholder = { Text("AIza...") }
                )

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = manualLocation,
                    onValueChange = { manualLocation = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("City or lat,lon (optional)") },
                    placeholder = { Text("Leave blank for device location") }
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (manualLocation.isBlank()) {
                        if (hasLocationPermission) {
                            "Using automatic device location (updates every ${WeatherConfig.formatIntervalLabel(updateIntervalMinutes)})."
                        } else {
                            "Location permission is not granted yet — allow Location or enter a city name."
                        }
                    } else {
                        "Using manual location: $manualLocation"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )

                if (manualLocation.isBlank() && !hasLocationPermission) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = onRequestLocationPermission) {
                        Text("Grant Location permission")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Update interval",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "How often weather refreshes automatically while on Home",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WeatherConfig.PRESET_INTERVALS_MINUTES.forEach { mins ->
                        val selected = updateIntervalMinutes == mins
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable { updateIntervalMinutes = mins }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = WeatherConfig.formatIntervalLabel(mins),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Use Fahrenheit (°F)",
                    subtitle = "Switch between Metric (°C) and Imperial (°F) units",
                    checked = useFahrenheit,
                    onCheckedChange = { useFahrenheit = it }
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    TextButton(
                        onClick = {
                            onSave(apiKey.trim(), manualLocation.trim(), useFahrenheit, updateIntervalMinutes)
                            onDismiss()
                        }
                    ) {
                        Text(stringResource(R.string.save))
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
    var query by remember { mutableStateOf("") }
    var expandedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }

    val groups = remember(appShortcuts, createActivities, query) {
        val q = query.trim()
        val matchedAppSc = if (q.isEmpty()) {
            appShortcuts
        } else {
            appShortcuts.filter {
                it.label.contains(q, ignoreCase = true) ||
                    it.appName.contains(q, ignoreCase = true)
            }
        }
        val matchedCreate = if (q.isEmpty()) {
            createActivities
        } else {
            createActivities.filter {
                it.label.contains(q, ignoreCase = true) ||
                    it.appName.contains(q, ignoreCase = true)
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
    val allExpanded = groups.isNotEmpty() && groups.all { it.packageName in expandedPackages }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.86f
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
                if (!isSearching && groups.size > 1) {
                    TextButton(
                        onClick = {
                            expandedPackages = if (allExpanded) {
                                emptySet()
                            } else {
                                groups.map { it.packageName }.toSet()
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
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textPrimary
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
                placeholder = { Text(stringResource(R.string.search_shortcuts_placeholder)) }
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
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Loading shortcuts…", color = palette.textSecondary)
                    }
                }

                groups.isEmpty() -> {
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
                            .heightIn(max = 460.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                                                    .clickable { onSelectAppShortcut(item) }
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
                                                    .clickable { onSelectCreateActivity(item) }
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
fun ContactOptionsOverlay(
    contact: CachedContact,
    photo: ImageBitmap?,
    iconShape: IconShapeOption,
    isOnHomeContext: Boolean = false,
    isInDrawerContext: Boolean = false,
    isInFolderContext: Boolean = false,
    isAlreadyInDrawer: Boolean = false,
    isInMostUsed: Boolean = false,
    isPointerStillDown: Boolean = false,
    anchorRect: Rect? = null,
    folders: List<LauncherFolder> = emptyList(),
    onDismiss: () -> Unit,
    onOpenContact: () -> Unit,
    onDial: (() -> Unit)?,
    onMessage: (() -> Unit)?,
    onPinOrMoveToHome: (() -> Unit)? = null,
    onAddToDrawer: (() -> Unit)? = null,
    onMoveToFolder: ((String) -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onRemoveFromRecentSearches: (() -> Unit)? = null
) {
    val palette = LocalLauncherPalette.current
    var pickingFolder by remember(contact.lookupKey) { mutableStateOf(false) }

    val popupShape = RoundedCornerShape(22.dp)
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        maxPopupWidth = 296.dp,
        maxPopupHeightFraction = 0.66f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier.fillMaxWidth(),
            shape = popupShape,
            color = Color.Transparent,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .clip(popupShape)
                    .background(palette.dialogSurface)
                    .border(1.dp, palette.borderSubtle, popupShape)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ContactAvatarIcon(
                        displayName = contact.displayName,
                        photo = photo,
                        size = 42.dp,
                        iconShape = iconShape,
                        showBadge = false
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = contact.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = when {
                            isPointerStillDown -> "Lift to select • Drag to move"
                            !contact.primaryPhone.isNullOrBlank() -> contact.primaryPhone
                            else -> "Contact"
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPointerStillDown) palette.primary else palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (pickingFolder && onMoveToFolder != null) {
                    HorizontalDivider(color = palette.divider)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isOnHomeContext || isInFolderContext) "Move contact to folder" else "Add contact to folder",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        items(folders, key = { it.id }) { folder ->
                            ActionMenuRow(
                                iconRes = R.drawable.ic_folder,
                                label = folder.name,
                                onClick = {
                                    onMoveToFolder(folder.id)
                                    onDismiss()
                                }
                            )
                        }
                    }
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
                        iconRes = R.drawable.ic_person,
                        label = "Open contact"
                    ) {
                        onDismiss()
                        onOpenContact()
                    }
                    if (onDial != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_call,
                            label = "Dial ${contact.primaryPhone.orEmpty()}",
                            tint = palette.secondary
                        ) {
                            onDismiss()
                            onDial()
                        }
                    }
                    if (onMessage != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_message,
                            label = "Send message",
                            tint = palette.primary
                        ) {
                            onDismiss()
                            onMessage()
                        }
                    }

                    val hasPlacementActions = (!isOnHomeContext && onPinOrMoveToHome != null) ||
                        (!isInDrawerContext && !isAlreadyInDrawer && onAddToDrawer != null) ||
                        (onMoveToFolder != null && folders.isNotEmpty())

                    if (hasPlacementActions) {
                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    if (!isOnHomeContext && onPinOrMoveToHome != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_home,
                            label = if (isInFolderContext) "Move to Home Screen" else "Pin to Home Screen"
                        ) {
                            onDismiss()
                            onPinOrMoveToHome()
                        }
                    }
                    if (!isInDrawerContext && !isAlreadyInDrawer && onAddToDrawer != null) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_apps,
                            label = "Add to App Drawer"
                        ) {
                            onDismiss()
                            onAddToDrawer()
                        }
                    }
                    if (onMoveToFolder != null && folders.isNotEmpty()) {
                        ActionMenuRow(
                            iconRes = R.drawable.ic_folder_add,
                            label = if (isOnHomeContext || isInFolderContext) "Move to folder" else "Add to folder"
                        ) {
                            pickingFolder = true
                        }
                    }

                    if (onRemove != null) {
                        val removeLabel = when {
                            isOnHomeContext -> "Remove from Home"
                            isInFolderContext -> "Remove from folder"
                            isInDrawerContext -> "Remove from App Drawer"
                            isInMostUsed -> "Remove from Most Used"
                            else -> "Remove"
                        }
                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        ActionMenuRow(
                            iconRes = R.drawable.ic_delete,
                            label = removeLabel,
                            tint = palette.danger
                        ) {
                            onDismiss()
                            onRemove()
                        }
                    }

                    if (onRemoveFromRecentSearches != null) {
                        if (onRemove == null) {
                            HorizontalDivider(
                                color = palette.divider,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        ActionMenuRow(
                            iconRes = R.drawable.ic_close,
                            label = "Remove from recently searched",
                            tint = palette.warning
                        ) {
                            onDismiss()
                            onRemoveFromRecentSearches()
                        }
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
    var query by remember { mutableStateOf("") }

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
        onDismiss = onDismiss,
        maxHeightFraction = 0.84f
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
                    IconButton(onClick = onDismiss) {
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
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text(stringResource(R.string.search_contacts_placeholder)) }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        isLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                contentAlignment = Alignment.Center
                            ) {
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
                                    .heightIn(max = 390.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(
                                    items = filtered,
                                    key = { it.lookupKey }
                                ) { contact ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(palette.cardSurfaceSubtle)
                                            .clickable { onSelectContact(contact) }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ContactAvatarIcon(
                                            displayName = contact.displayName,
                                            photo = contact.photo,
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
