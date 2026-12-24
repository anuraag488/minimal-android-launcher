package com.anu.launcher.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.clearAllSurfaceColorOverrides
import com.anu.launcher.data.clearThemeColorOverrides
import com.anu.launcher.data.resetSurfaceColorOverride
import com.anu.launcher.data.resetThemeAndSurfacesToDefaults
import com.anu.launcher.data.resetThemeKeyColorRole
import com.anu.launcher.data.updateGlobalTextColorOverride
import com.anu.launcher.data.updateSurfaceBackgroundColor
import com.anu.launcher.data.updateSurfaceTextColor
import com.anu.launcher.data.updateThemeColorOverride
import com.anu.launcher.data.updateThemeKeyTone
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalHomePreviewPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.LocalWallpaperBlurStatus
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.ui.theme.WallpaperBlurStatus
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.withSurfaceOverride
import com.materialkolor.ktx.from
import com.materialkolor.ktx.toneColor
import com.materialkolor.palettes.TonalPalette
import kotlin.math.roundToInt

private enum class ThemeEditorTab(val label: String) {
    KEY_COLORS("Key Colors"),
    SURFACES("Surfaces"),
    STYLE("Style")
}

private enum class SurfaceChannelTab(val label: String) {
    BACKGROUND("Background"),
    TEXT("Text")
}

private enum class EditorSurfaceStyle(val label: String) {
    SOLID("Solid"),
    TRANSLUCENT("Translucent"),
    FROSTED_GLASS("Frosted Glass")
}

private val QuickToneSteps = listOf(10, 20, 30, 40, 50, 60, 70, 80, 90, 95)

private val AccentQuickSwatches = listOf(
    0xFF6366F1.toInt(),
    0xFF3B82F6.toInt(),
    0xFF06B6D4.toInt(),
    0xFF10B981.toInt(),
    0xFF84CC16.toInt(),
    0xFFF59E0B.toInt(),
    0xFFF97316.toInt(),
    0xFFEF4444.toInt(),
    0xFFEC4899.toInt(),
    0xFFA855F7.toInt()
)

private val SurfaceQuickSwatches = listOf(
    0xFF000000.toInt(),
    0xFF0B0F17.toInt(),
    0xFF141B26.toInt(),
    0xFF1E293B.toInt(),
    0xFF27272A.toInt(),
    0xFF334155.toInt(),
    0xFFE2E8F0.toInt(),
    0xFFF1F5F9.toInt(),
    0xFFF5EFE6.toInt(),
    0xFFFFFFFF.toInt()
)

private val TextQuickSwatches = listOf(
    0xFFFFFFFF.toInt(),
    0xFFF8FAFC.toInt(),
    0xFFE2E8F0.toInt(),
    0xFFCBD5E1.toInt(),
    0xFFFDE68A.toInt(),
    0xFFA7F3D0.toInt(),
    0xFFBFDBFE.toInt(),
    0xFF334155.toInt(),
    0xFF0F172A.toInt(),
    0xFF000000.toInt()
)

private fun formatEditorHex(argb: Int): String =
    String.format("#%06X", argb and 0x00FFFFFF)

private fun parseEditorHexOrNull(raw: String): Int? {
    val clean = raw.trim().removePrefix("#")
    if (clean.length != 6) return null
    val rgb = clean.toIntOrNull(16) ?: return null
    return rgb or (0xFF shl 24)
}

private fun livePaletteColorForRole(palette: LauncherPalette, role: ThemeColorRole): Color = when (role) {
    ThemeColorRole.PRIMARY -> palette.primary
    ThemeColorRole.SECONDARY -> palette.secondary
    ThemeColorRole.TERTIARY -> palette.tertiary
    ThemeColorRole.NEUTRAL -> if (palette.isTransparentTheme) palette.cardSurfaceSubtle else palette.cardSurface
    ThemeColorRole.NEUTRAL_VARIANT -> palette.borderStrong
    ThemeColorRole.ERROR -> palette.danger
}

private fun liveBackgroundForSurface(palette: LauncherPalette, target: LauncherSurfaceTarget): Color = when (target) {
    LauncherSurfaceTarget.APP_DRAWER -> palette.drawerBackground
    LauncherSurfaceTarget.DOCK -> if (palette.isTransparentTheme) palette.cardSurfaceSubtle else palette.cardSurface
    LauncherSurfaceTarget.FOLDER -> palette.dialogSurface
    LauncherSurfaceTarget.WEATHER_CALENDAR -> palette.cardSurfaceSubtle
    LauncherSurfaceTarget.NOTIFICATIONS -> if (palette.isTransparentTheme) palette.cardSurfaceSubtle else palette.cardSurface
}

@Composable
fun ThemeEditorScreen(
    stateHolder: LauncherStateHolder,
    onBack: () -> Unit,
    onRequestWallpaperBlurPermission: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val uiPalette = LocalLauncherPalette.current
    val homePreviewPalette = LocalHomePreviewPalette.current
    val surfaceOverrides = LocalSurfaceColorOverrides.current
    val settings = stateHolder.state.settings
    val keyOverrides = settings.themeColorOverrides

    var activeTab by rememberSaveable { mutableStateOf(ThemeEditorTab.KEY_COLORS) }
    var expandedKeyRole by remember { mutableStateOf<ThemeColorRole?>(ThemeColorRole.PRIMARY) }
    var globalTextExpanded by remember { mutableStateOf(false) }
    var expandedSurface by remember { mutableStateOf<LauncherSurfaceTarget?>(LauncherSurfaceTarget.NOTIFICATIONS) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(uiPalette.dialogSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up),
                    contentDescription = "Back",
                    tint = uiPalette.textPrimary,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(-90f)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Theme Editor",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = uiPalette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append(settings.themeMode.label)
                    append(" • ")
                    append(settings.themeAccent.label)
                    val total = keyOverrides.overrideCount + surfaceOverrides.overrideCount
                    if (total > 0) {
                        append(" • $total custom")
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = uiPalette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val hasAnyOverride = !keyOverrides.isEmpty || !surfaceOverrides.isEmpty
            if (hasAnyOverride) {
                TextButton(
                    onClick = {
                        stateHolder.clearThemeColorOverrides()
                        stateHolder.clearAllSurfaceColorOverrides()
                        onShowToast("Cleared all custom color & surface overrides")
                    }
                ) {
                    Text("Reset colors", style = MaterialTheme.typography.labelMedium, color = uiPalette.danger)
                }
            }
        }

        // Pinned Multi-Surface Live Home Preview Canvas
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            ThemeEditorHomePreviewCanvas(
                homePalette = homePreviewPalette,
                surfaceOverrides = surfaceOverrides,
                cornerRadiusDp = settings.cardCornerRadiusDp,
                showWidgetBorders = settings.showWidgetBorders
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 3 Focused Tabs: Key Colors | Surfaces | Style
        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
            ExpressiveConnectedButtonGroup(
                options = ThemeEditorTab.entries,
                selected = activeTab,
                labelOf = { it.label },
                onSelect = { activeTab = it }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = uiPalette.divider)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                ThemeEditorTab.KEY_COLORS -> {
                    ThemeEditorKeyColorsTab(
                        homePreviewPalette = homePreviewPalette,
                        overrides = keyOverrides,
                        expandedRole = expandedKeyRole,
                        globalTextExpanded = globalTextExpanded,
                        onToggleRole = { role ->
                            expandedKeyRole = if (expandedKeyRole == role) null else role
                        },
                        onToggleGlobalText = { globalTextExpanded = !globalTextExpanded },
                        onSetRoleColor = { role, argb, debounceMs ->
                            stateHolder.updateThemeColorOverride(role, argb, debounceSaveMs = debounceMs)
                        },
                        onSetRoleTone = { role, tone, debounceMs ->
                            stateHolder.updateThemeKeyTone(role, tone, debounceSaveMs = debounceMs)
                        },
                        onResetRole = { role -> stateHolder.resetThemeKeyColorRole(role) },
                        onSetGlobalTextColor = { argb, debounceMs ->
                            stateHolder.updateGlobalTextColorOverride(argb, debounceSaveMs = debounceMs)
                        },
                        onClearAllKeyColors = {
                            stateHolder.clearThemeColorOverrides()
                            onShowToast("Reset all key colors, tones & global text")
                        }
                    )
                }

                ThemeEditorTab.SURFACES -> {
                    ThemeEditorSurfacesColorTab(
                        homePreviewPalette = homePreviewPalette,
                        surfaceOverrides = surfaceOverrides,
                        expandedSurface = expandedSurface,
                        onToggleSurface = { target ->
                            expandedSurface = if (expandedSurface == target) null else target
                        },
                        onSetSurfaceBg = { target, argb, debounceMs ->
                            stateHolder.updateSurfaceBackgroundColor(target, argb, debounceSaveMs = debounceMs)
                        },
                        onSetSurfaceText = { target, argb, debounceMs ->
                            stateHolder.updateSurfaceTextColor(target, argb, debounceSaveMs = debounceMs)
                        },
                        onResetSurface = { target ->
                            stateHolder.resetSurfaceColorOverride(target)
                        },
                        onClearAllSurfaces = {
                            stateHolder.clearAllSurfaceColorOverrides()
                            onShowToast("Reset all per-surface background & text colors")
                        }
                    )
                }

                ThemeEditorTab.STYLE -> {
                    ThemeEditorStyleAndAppearanceTab(
                        stateHolder = stateHolder,
                        homePreviewPalette = homePreviewPalette,
                        onRequestWallpaperBlurPermission = onRequestWallpaperBlurPermission,
                        onResetTheme = {
                            stateHolder.resetThemeAndSurfacesToDefaults()
                            onShowToast("Theme & surfaces reset to defaults")
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ThemeEditorHomePreviewCanvas(
    homePalette: LauncherPalette,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    cornerRadiusDp: Int,
    showWidgetBorders: Boolean
) {
    val cardRadius = cornerRadiusDp.coerceIn(0, 22).dp
    val cardShape = remember(cardRadius) { RoundedCornerShape(cardRadius) }
    val innerRadius = (cornerRadiusDp * 0.72f).roundToInt().coerceIn(0, 16).dp
    val innerShape = remember(innerRadius) { RoundedCornerShape(innerRadius) }
    val pillShape = RoundedCornerShape(999.dp)

    val wcPal = remember(homePalette, surfaceOverrides.weatherCalendar) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.WEATHER_CALENDAR, surfaceOverrides.weatherCalendar)
    }
    val notifPal = remember(homePalette, surfaceOverrides.notifications) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.NOTIFICATIONS, surfaceOverrides.notifications)
    }
    val folderPal = remember(homePalette, surfaceOverrides.folder) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.FOLDER, surfaceOverrides.folder)
    }
    val drawerPal = remember(homePalette, surfaceOverrides.appDrawer) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.APP_DRAWER, surfaceOverrides.appDrawer)
    }
    val dockPal = remember(homePalette, surfaceOverrides.dock) {
        homePalette.withSurfaceOverride(LauncherSurfaceTarget.DOCK, surfaceOverrides.dock)
    }

    val wallpaperBrush = remember(homePalette.extractedWallpaperColors, homePalette.isDark, homePalette.primary, homePalette.secondary) {
        val c1 = homePalette.extractedWallpaperColors.getOrNull(0) ?: homePalette.primary
        val c2 = homePalette.extractedWallpaperColors.getOrNull(1) ?: homePalette.secondary
        val c3 = homePalette.extractedWallpaperColors.getOrNull(2) ?: homePalette.tertiary
        val base = if (homePalette.isDark) Color(0xFF0C1220) else Color(0xFFDCE6F4)
        Brush.linearGradient(
            colors = listOf(
                ColorMath.mixOklab(base, c1, 0.48f),
                ColorMath.mixOklab(base, c2, 0.40f),
                ColorMath.mixOklab(base, c3, 0.36f)
            )
        )
    }

    CompositionLocalProvider(LocalLauncherPalette provides homePalette) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(wallpaperBrush)
                .border(0.75.dp, homePalette.borderSubtle, RoundedCornerShape(18.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Row 1: Weather & Calendar + Folder mini cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .frostedGlassSurface(
                            palette = wcPal,
                            shape = cardShape,
                            surfaceColor = wcPal.cardSurfaceSubtle,
                            borderWidth = if (showWidgetBorders) 0.75.dp else 0.dp,
                            elevatedSheen = false
                        )
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_weather),
                        contentDescription = null,
                        tint = wcPal.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "24° • Calendar",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = wcPal.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .frostedGlassSurface(
                            palette = folderPal,
                            shape = cardShape,
                            surfaceColor = folderPal.dialogSurface,
                            borderWidth = 0.75.dp,
                            elevatedSheen = true
                        )
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder),
                        contentDescription = null,
                        tint = folderPal.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Folder",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = folderPal.textPrimary,
                        maxLines = 1
                    )
                }
            }

            // Row 2: Notifications Widget Preview
            val outerNotifBg = if (notifPal.isTransparentTheme && surfaceOverrides.notifications.backgroundArgb == null) {
                notifPal.cardSurfaceSubtle
            } else {
                notifPal.cardSurface
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .frostedGlassSurface(
                        palette = notifPal,
                        shape = cardShape,
                        surfaceColor = outerNotifBg,
                        borderWidth = if (showWidgetBorders) 1.dp else 0.dp,
                        elevatedSheen = false
                    )
                    .padding(7.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(innerShape)
                        .background(notifPal.cardSurfaceElevated)
                        .border(0.75.dp, notifPal.borderSubtle, innerShape)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(notifPal.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = notifPal.onPrimaryContainer,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notifications",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = notifPal.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Card, row, action & text colors",
                            style = MaterialTheme.typography.labelSmall,
                            color = notifPal.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(notifPal.primary)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "Reply",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = notifPal.onPrimary
                        )
                    }
                }
            }

            // Row 3: App Drawer + Dock Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .frostedGlassSurface(
                            palette = drawerPal,
                            shape = cardShape,
                            surfaceColor = drawerPal.drawerBackground,
                            borderWidth = 0.75.dp,
                            elevatedSheen = false
                        )
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        tint = drawerPal.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "App Drawer",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = drawerPal.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(drawerPal.tertiary)
                    )
                }

                val dockBg = if (dockPal.isTransparentTheme && surfaceOverrides.dock.backgroundArgb == null) {
                    dockPal.cardSurfaceSubtle
                } else {
                    dockPal.cardSurface
                }
                Row(
                    modifier = Modifier
                        .frostedGlassSurface(
                            palette = dockPal,
                            shape = cardShape,
                            surfaceColor = dockBg,
                            borderWidth = if (showWidgetBorders) 1.dp else 0.dp,
                            elevatedSheen = false
                        )
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(R.drawable.ic_apps, R.drawable.ic_search, R.drawable.ic_settings).forEach { iconRes ->
                        Box(
                            modifier = Modifier
                                .size(21.dp)
                                .clip(CircleShape)
                                .background(dockPal.cardSurfaceSubtle)
                                .border(0.75.dp, dockPal.borderSubtle, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = dockPal.textPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeEditorKeyColorsTab(
    homePreviewPalette: LauncherPalette,
    overrides: ThemeColorOverrides,
    expandedRole: ThemeColorRole?,
    globalTextExpanded: Boolean,
    onToggleRole: (ThemeColorRole) -> Unit,
    onToggleGlobalText: () -> Unit,
    onSetRoleColor: (ThemeColorRole, Int?, Long) -> Unit,
    onSetRoleTone: (ThemeColorRole, Int?, Long) -> Unit,
    onResetRole: (ThemeColorRole) -> Unit,
    onSetGlobalTextColor: (Int?, Long) -> Unit,
    onClearAllKeyColors: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Tune Material 3 key colors & exact tones (0–100)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.weight(1f)
        )
        if (!overrides.isEmpty) {
            TextButton(onClick = onClearAllKeyColors) {
                Text("Reset all", color = palette.danger, style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    ThemeColorRole.entries.forEach { role ->
        val customColor = overrides.colorFor(role)
        val customTone = overrides.toneFor(role)
        val hasOverride = overrides.hasRoleOverride(role)
        val liveColor = livePaletteColorForRole(homePreviewPalette, role).copy(alpha = 1f)
        val baseSeedArgb = customColor ?: (liveColor.toArgb() or (0xFF shl 24))
        val isExpanded = expandedRole == role
        val cardShape = MaterialTheme.shapes.medium

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.cardSurfaceSubtle)
                .border(
                    width = if (isExpanded) 1.25.dp else 1.dp,
                    color = if (isExpanded) palette.primary.copy(alpha = 0.65f) else palette.borderSubtle,
                    shape = cardShape
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleRole(role) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(liveColor)
                        .border(1.5.dp, palette.borderStrong, CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = role.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        if (customTone != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.primaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "T$customTone",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onPrimaryContainer
                                )
                            }
                        } else if (customColor != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.primaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "Custom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Text(
                        text = "${formatEditorHex(liveColor.toArgb())} • ${role.subtitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasOverride) {
                    IconButton(onClick = { onResetRole(role) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = "Reset ${role.label}",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Icon(
                    painter = painterResource(if (isExpanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                    contentDescription = null,
                    tint = if (isExpanded) palette.primary else palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = transitions.expandEnter(),
                exit = transitions.shrinkExit()
            ) {
                KeyColorAndTonePickerBody(
                    role = role,
                    seedArgb = baseSeedArgb,
                    liveColor = liveColor,
                    selectedTone = customTone,
                    hasCustomColor = customColor != null,
                    onSetColor = { nextArgb, debounce -> onSetRoleColor(role, nextArgb, debounce) },
                    onSetTone = { nextTone, debounce -> onSetRoleTone(role, nextTone, debounce) },
                    onResetAll = { onResetRole(role) }
                )
            }
        }
    }

    // Global Text Color Override Card
    val globalTextArgb = overrides.textPrimaryArgb
    val effectiveTextColor = homePreviewPalette.textPrimary.copy(alpha = 1f)
    val effectiveTextArgb = globalTextArgb ?: (effectiveTextColor.toArgb() or (0xFF shl 24))
    val textCardShape = MaterialTheme.shapes.medium

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(textCardShape)
            .background(palette.cardSurfaceSubtle)
            .border(
                width = if (globalTextExpanded) 1.25.dp else 1.dp,
                color = if (globalTextExpanded) palette.primary.copy(alpha = 0.65f) else palette.borderSubtle,
                shape = textCardShape
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleGlobalText)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(effectiveTextArgb))
                    .border(1.5.dp, palette.borderStrong, CircleShape)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Global Text Color",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    if (globalTextArgb != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.primaryContainer)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text("Custom", style = MaterialTheme.typography.labelSmall, color = palette.onPrimaryContainer)
                        }
                    }
                }
                Text(
                    text = "${formatEditorHex(effectiveTextArgb)} • Default text & icon color across launcher surfaces",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (globalTextArgb != null) {
                IconButton(onClick = { onSetGlobalTextColor(null, 0L) }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = "Reset text color",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Icon(
                painter = painterResource(if (globalTextExpanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = null,
                tint = if (globalTextExpanded) palette.primary else palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(
            visible = globalTextExpanded,
            enter = transitions.expandEnter(),
            exit = transitions.shrinkExit()
        ) {
            CompactColorPickerControls(
                currentArgb = effectiveTextArgb,
                isOverridden = globalTextArgb != null,
                quickSwatches = TextQuickSwatches + AccentQuickSwatches,
                onColorChange = { argb, debounce -> onSetGlobalTextColor(argb, debounce) },
                onReset = { onSetGlobalTextColor(null, 0L) }
            )
        }
    }
}

@Composable
private fun KeyColorAndTonePickerBody(
    role: ThemeColorRole,
    seedArgb: Int,
    liveColor: Color,
    selectedTone: Int?,
    hasCustomColor: Boolean,
    onSetColor: (Int?, Long) -> Unit,
    onSetTone: (Int?, Long) -> Unit,
    onResetAll: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val tonalPalette = remember(seedArgb) { TonalPalette.from(Color(seedArgb or (0xFF shl 24))) }
    val inferredTone = remember(liveColor) {
        (ColorMath.toOklch(liveColor).l * 100f).roundToInt().coerceIn(0, 100)
    }
    val sliderTone = selectedTone ?: inferredTone

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalDivider(color = palette.divider)

        // Material 3 Tonal Strip (10..95)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (selectedTone != null) "Tone: T$selectedTone" else "Tone: Auto (~T$inferredTone)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            if (selectedTone != null) {
                TextButton(onClick = { onSetTone(null, 0L) }) {
                    Text("Auto tone", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickToneSteps.forEach { t ->
                val toneColor = remember(tonalPalette, t) { tonalPalette.toneColor(t) }
                val isSelected = selectedTone == t
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(toneColor)
                        .border(
                            width = if (isSelected) 2.dp else 0.75.dp,
                            color = if (isSelected) palette.primary else palette.borderStrong,
                            shape = CircleShape
                        )
                        .clickable { onSetTone(t, 0L) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$t",
                        style = MaterialTheme.typography.labelSmall,
                        color = ColorMath.bestOnColor(toneColor),
                        maxLines = 1
                    )
                }
            }
        }

        SettingSliderRow(
            title = "Tone level",
            subtitle = "0 = black, 100 = white",
            value = sliderTone,
            min = ThemeAppearanceConfig.MIN_KEY_TONE,
            max = ThemeAppearanceConfig.MAX_KEY_TONE,
            step = 2,
            valueSuffix = "",
            valueFormatter = { "T$it" },
            onValueChange = { nextTone ->
                onSetTone(nextTone, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )

        HorizontalDivider(color = palette.divider)

        // Key Color Hue / Vividness / Hex Picker
        CompactColorPickerControls(
            currentArgb = seedArgb,
            isOverridden = hasCustomColor || selectedTone != null,
            quickSwatches = if (role.isNeutralKey) SurfaceQuickSwatches + AccentQuickSwatches else AccentQuickSwatches + SurfaceQuickSwatches,
            includeLightnessSlider = false,
            withOuterPadding = false,
            onColorChange = { nextArgb, debounce -> onSetColor(nextArgb, debounce) },
            onReset = onResetAll
        )
    }
}

@Composable
private fun ThemeEditorSurfacesColorTab(
    homePreviewPalette: LauncherPalette,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    expandedSurface: LauncherSurfaceTarget?,
    onToggleSurface: (LauncherSurfaceTarget) -> Unit,
    onSetSurfaceBg: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceText: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onResetSurface: (LauncherSurfaceTarget) -> Unit,
    onClearAllSurfaces: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Customize background & text color per launcher surface",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.weight(1f)
        )
        if (!surfaceOverrides.isEmpty) {
            TextButton(onClick = onClearAllSurfaces) {
                Text("Reset all", color = palette.danger, style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    LauncherSurfaceTarget.entries.forEach { target ->
        val ov: SurfaceColorOverride = surfaceOverrides.forTarget(target)
        val liveSurfacePal = remember(homePreviewPalette, target, ov) {
            homePreviewPalette.withSurfaceOverride(target, ov)
        }
        val liveBg = liveBackgroundForSurface(liveSurfacePal, target).copy(alpha = 1f)
        val liveTxt = liveSurfacePal.textPrimary.copy(alpha = 1f)
        val effectiveBgArgb = ov.backgroundArgb ?: (liveBg.toArgb() or (0xFF shl 24))
        val effectiveTxtArgb = ov.textArgb ?: (liveTxt.toArgb() or (0xFF shl 24))
        val isExpanded = expandedSurface == target
        val cardShape = MaterialTheme.shapes.medium
        var channel by rememberSaveable(target.storageKey) { mutableStateOf(SurfaceChannelTab.BACKGROUND) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.cardSurfaceSubtle)
                .border(
                    width = if (isExpanded) 1.25.dp else 1.dp,
                    color = if (isExpanded) palette.primary.copy(alpha = 0.65f) else palette.borderSubtle,
                    shape = cardShape
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleSurface(target) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Dual swatch badge: background circle with "Aa" in text color
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(liveBg)
                        .border(1.5.dp, palette.borderStrong, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aa",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = liveTxt
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = target.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        if (!ov.isEmpty) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.primaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                val badgeLabel = when {
                                    ov.backgroundArgb != null && ov.textArgb != null -> "BG + Text"
                                    ov.backgroundArgb != null -> "BG"
                                    else -> "Text"
                                }
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Text(
                        text = target.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!ov.isEmpty) {
                    IconButton(onClick = { onResetSurface(target) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = "Reset ${target.label}",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Icon(
                    painter = painterResource(if (isExpanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                    contentDescription = null,
                    tint = if (isExpanded) palette.primary else palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = transitions.expandEnter(),
                exit = transitions.shrinkExit()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = palette.divider)
                    ExpressiveConnectedButtonGroup(
                        options = SurfaceChannelTab.entries,
                        selected = channel,
                        labelOf = { it.label },
                        onSelect = { channel = it }
                    )
                    if (channel == SurfaceChannelTab.BACKGROUND) {
                        CompactColorPickerControls(
                            currentArgb = effectiveBgArgb,
                            isOverridden = ov.backgroundArgb != null,
                            quickSwatches = SurfaceQuickSwatches + AccentQuickSwatches,
                            includeLightnessSlider = true,
                            withOuterPadding = false,
                            onColorChange = { nextArgb, debounce -> onSetSurfaceBg(target, nextArgb, debounce) },
                            onReset = { onSetSurfaceBg(target, null, 0L) }
                        )
                    } else {
                        CompactColorPickerControls(
                            currentArgb = effectiveTxtArgb,
                            isOverridden = ov.textArgb != null,
                            quickSwatches = TextQuickSwatches + AccentQuickSwatches,
                            includeLightnessSlider = true,
                            withOuterPadding = false,
                            onColorChange = { nextArgb, debounce -> onSetSurfaceText(target, nextArgb, debounce) },
                            onReset = { onSetSurfaceText(target, null, 0L) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactColorPickerControls(
    currentArgb: Int,
    isOverridden: Boolean,
    quickSwatches: List<Int>,
    includeLightnessSlider: Boolean = true,
    withOuterPadding: Boolean = true,
    onColorChange: (Int, Long) -> Unit,
    onReset: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val activeColor = remember(currentArgb) { Color(currentArgb or (0xFF shl 24)) }
    val lch = remember(currentArgb) { ColorMath.toOklch(activeColor) }
    val hueDeg = lch.h.roundToInt().coerceIn(0, 360)
    val chromaPct = ((lch.c / 0.28f) * 100f).roundToInt().coerceIn(0, 100)
    val lightnessPct = (lch.l * 100f).roundToInt().coerceIn(0, 100)
    var hexText by remember(currentArgb) { mutableStateOf(formatEditorHex(currentArgb)) }
    val isHexValid = parseEditorHexOrNull(hexText) != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (withOuterPadding) Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp) else Modifier),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (withOuterPadding) HorizontalDivider(color = palette.divider)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = hexText,
                onValueChange = { input ->
                    val filtered = input.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                    hexText = filtered
                    parseEditorHexOrNull(filtered)?.let { parsed ->
                        if (parsed != (currentArgb or (0xFF shl 24))) {
                            onColorChange(parsed, 0L)
                        }
                    }
                },
                label = { Text("Hex (#RRGGBB)") },
                singleLine = true,
                isError = hexText.isNotEmpty() && !isHexValid,
                modifier = Modifier.weight(1f)
            )
            if (isOverridden) {
                TextButton(onClick = onReset) {
                    Text("Auto", color = palette.primary)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickSwatches.forEach { swatchArgb ->
                val swatchColor = Color(swatchArgb)
                val selected = (swatchArgb and 0x00FFFFFF) == (currentArgb and 0x00FFFFFF)
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) palette.primary else palette.borderStrong,
                            shape = CircleShape
                        )
                        .clickable { onColorChange(swatchArgb, 0L) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = ColorMath.bestOnColor(swatchColor),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        SettingSliderRow(
            title = "Hue",
            subtitle = "",
            value = hueDeg,
            min = 0,
            max = 360,
            step = 5,
            valueSuffix = "°",
            onValueChange = { nextHue ->
                val baseL = if (includeLightnessSlider) (lightnessPct / 100f).coerceIn(0.05f, 0.96f) else 0.62f
                val next = ColorMath.fromOklch(
                    l = baseL,
                    c = (chromaPct.coerceAtLeast(8) / 100f) * 0.28f,
                    h = nextHue.toFloat()
                )
                onColorChange(next.toArgb() or (0xFF shl 24), LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )

        SettingSliderRow(
            title = "Vividness",
            subtitle = "",
            value = chromaPct,
            min = 0,
            max = 100,
            step = 4,
            valueSuffix = "%",
            onValueChange = { nextChroma ->
                val baseL = if (includeLightnessSlider) (lightnessPct / 100f).coerceIn(0.0f, 1.0f) else 0.62f
                val next = ColorMath.fromOklch(
                    l = baseL,
                    c = (nextChroma / 100f) * 0.28f,
                    h = hueDeg.toFloat()
                )
                onColorChange(next.toArgb() or (0xFF shl 24), LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )

        if (includeLightnessSlider) {
            SettingSliderRow(
                title = "Lightness",
                subtitle = "",
                value = lightnessPct,
                min = 0,
                max = 100,
                step = 2,
                valueSuffix = "%",
                onValueChange = { nextLight ->
                    val next = when {
                        nextLight <= 0 -> Color.Black
                        nextLight >= 100 -> Color.White
                        else -> ColorMath.fromOklch(
                            l = nextLight / 100f,
                            c = (chromaPct / 100f) * 0.28f,
                            h = hueDeg.toFloat()
                        )
                    }
                    onColorChange(next.toArgb() or (0xFF shl 24), LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
                }
            )
        }
    }
}

@Composable
private fun ThemeEditorStyleAndAppearanceTab(
    stateHolder: LauncherStateHolder,
    homePreviewPalette: LauncherPalette,
    onRequestWallpaperBlurPermission: () -> Unit,
    onResetTheme: () -> Unit
) {
    val context = LocalContext.current
    val settings = stateHolder.state.settings
    val palette = LocalLauncherPalette.current
    val widgetBlurStatus = LocalWallpaperBlurStatus.current
    val maxTranslucentOpacity = ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT -
        ThemeAppearanceConfig.SURFACE_OPACITY_STEP_PERCENT
    var lastTranslucentOpacity by rememberSaveable {
        mutableIntStateOf(
            if (!settings.transparentSurfaces && settings.surfaceOpacityPercent < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                settings.surfaceOpacityPercent
            } else {
                ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT
            }
        )
    }
    val surfaceStyle = when {
        settings.transparentSurfaces -> EditorSurfaceStyle.FROSTED_GLASS
        settings.surfaceOpacityPercent >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT -> EditorSurfaceStyle.SOLID
        else -> EditorSurfaceStyle.TRANSLUCENT
    }

    SettingsGroupSubheader("Brightness Mode", addTopDivider = false)
    ThemeModePickerRow(
        selectedMode = settings.themeMode,
        onSelectMode = { stateHolder.updateSettings { copy(themeMode = it) } }
    )
    if (settings.themeMode != ThemeModeOption.LIGHT) {
        SettingToggleRow(
            title = "AMOLED black in dark mode",
            subtitle = "Use pure black OLED base surfaces whenever dark mode is active",
            checked = settings.useAmoledInDarkMode,
            onCheckedChange = { stateHolder.updateSettings { copy(useAmoledInDarkMode = it) } }
        )
    }

    SettingsGroupSubheader("Base Palette Seed")
    ThemeAccentPickerRow(
        selectedAccent = settings.themeAccent,
        isDark = homePreviewPalette.isDark,
        customAccentColorArgb = settings.customAccentColorArgb,
        wallpaperSwatchIndex = settings.wallpaperSwatchIndex,
        onSelectAccent = { stateHolder.updateSettings { copy(themeAccent = it) } }
    )
    if (settings.themeAccent == ThemeAccentOption.CUSTOM) {
        CustomAccentColorEditor(
            colorArgb = settings.customAccentColorArgb,
            onColorChange = { nextArgb -> stateHolder.updateSettings { copy(customAccentColorArgb = nextArgb) } }
        )
    }
    if (
        settings.themeAccent == ThemeAccentOption.WALLPAPER ||
        (settings.transparentSurfaces && homePreviewPalette.extractedWallpaperColors.isNotEmpty())
    ) {
        ExtractedWallpaperColorsStrip(
            swatches = homePreviewPalette.extractedWallpaperColors,
            selectedIndex = settings.wallpaperSwatchIndex,
            selectable = settings.themeAccent == ThemeAccentOption.WALLPAPER,
            onSelectIndex = { idx -> stateHolder.updateSettings { copy(wallpaperSwatchIndex = idx) } }
        )
    }

    if (settings.themeAccent != ThemeAccentOption.MONO) {
        SettingsGroupSubheader("Color Scheme Style")
        Text(
            text = settings.themeSchemeStyle.description,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
        ThemeSchemeStylePickerRow(
            selectedStyle = settings.themeSchemeStyle,
            onSelectStyle = { stateHolder.updateSettings { copy(themeSchemeStyle = it) } }
        )
    }

    SettingsGroupSubheader("Surface Finish & Blur")
    ExpressiveConnectedButtonGroup(
        options = EditorSurfaceStyle.entries,
        selected = surfaceStyle,
        labelOf = { it.label },
        onSelect = { next ->
            when (next) {
                EditorSurfaceStyle.SOLID -> {
                    if (!settings.transparentSurfaces && settings.surfaceOpacityPercent < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                        lastTranslucentOpacity = settings.surfaceOpacityPercent
                    }
                    stateHolder.updateSettings {
                        copy(
                            transparentSurfaces = false,
                            surfaceOpacityPercent = ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT,
                            widgetBlurEnabled = false
                        )
                    }
                }
                EditorSurfaceStyle.TRANSLUCENT -> {
                    val restored = lastTranslucentOpacity.coerceIn(
                        ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                        maxTranslucentOpacity
                    )
                    stateHolder.updateSettings {
                        copy(transparentSurfaces = false, surfaceOpacityPercent = restored)
                    }
                }
                EditorSurfaceStyle.FROSTED_GLASS -> {
                    if (!settings.transparentSurfaces && settings.surfaceOpacityPercent < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                        lastTranslucentOpacity = settings.surfaceOpacityPercent
                    }
                    stateHolder.updateSettings { copy(transparentSurfaces = true) }
                }
            }
        }
    )

    if (surfaceStyle != EditorSurfaceStyle.SOLID) {
        val sliderMax = if (surfaceStyle == EditorSurfaceStyle.FROSTED_GLASS) {
            ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        } else {
            maxTranslucentOpacity
        }
        SettingSliderRow(
            title = if (surfaceStyle == EditorSurfaceStyle.FROSTED_GLASS) "Glass frost density" else "Surface opacity",
            subtitle = "0% = clear, higher = stronger tinted fill on Home",
            value = settings.surfaceOpacityPercent.coerceIn(ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT, sliderMax),
            min = ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            max = sliderMax,
            step = ThemeAppearanceConfig.SURFACE_OPACITY_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { next ->
                if (surfaceStyle == EditorSurfaceStyle.TRANSLUCENT) lastTranslucentOpacity = next
                stateHolder.updateClampedInt(next, ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT, ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(surfaceOpacityPercent = it) }
            }
        )
        SettingToggleRow(
            title = "Blur wallpaper inside cards",
            subtitle = "Blurs your static wallpaper inside Widgets, Dock, Folders & Drawer",
            checked = settings.widgetBlurEnabled,
            onCheckedChange = { enabled ->
                stateHolder.updateSettings { copy(widgetBlurEnabled = enabled) }
                if (enabled && !WallpaperBlurRepository.hasWallpaperReadAccess(context)) {
                    onRequestWallpaperBlurPermission()
                }
            }
        )
        if (settings.widgetBlurEnabled) {
            if (widgetBlurStatus == WallpaperBlurStatus.PERMISSION_REQUIRED) {
                ActionMenuRow(
                    iconRes = R.drawable.ic_wallpaper,
                    label = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "Grant All Files Access for wallpaper blur" else "Grant Storage permission",
                    tint = palette.warning,
                    onClick = onRequestWallpaperBlurPermission
                )
            }
            SettingSliderRow(
                title = "Card wallpaper blur radius",
                subtitle = "",
                value = settings.widgetBlurRadiusDp,
                min = ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
                max = ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP,
                step = ThemeAppearanceConfig.WIDGET_BLUR_STEP_DP,
                valueSuffix = "dp",
                onValueChange = { stateHolder.updateClampedInt(it, ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP, ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(widgetBlurRadiusDp = it) } }
            )
            SettingSliderRow(
                title = "Glass vibrancy",
                subtitle = "",
                value = settings.widgetBlurVibrancyPercent,
                min = ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
                max = ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT,
                step = ThemeAppearanceConfig.GLASS_VIBRANCY_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.updateClampedInt(it, ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT, ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(widgetBlurVibrancyPercent = it) } }
            )
            SettingToggleRow(
                title = "Subtle frost grain",
                subtitle = "Fine acrylic texture over blurred surfaces",
                checked = settings.widgetBlurGrainEnabled,
                onCheckedChange = { stateHolder.updateSettings { copy(widgetBlurGrainEnabled = it) } }
            )
        }
    }

    SettingSliderRow(
        title = "Corner radius",
        subtitle = "Roundness of cards, widgets, folders, dialogs & search bars",
        value = settings.cardCornerRadiusDp,
        min = NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        max = NotificationWidgetConfig.MAX_CORNER_RADIUS_DP,
        step = NotificationWidgetConfig.CORNER_RADIUS_STEP_DP,
        valueSuffix = "dp",
        onValueChange = { stateHolder.updateClampedInt(it, NotificationWidgetConfig.MIN_CORNER_RADIUS_DP, NotificationWidgetConfig.MAX_CORNER_RADIUS_DP, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(cardCornerRadiusDp = it) } }
    )
    SettingToggleRow(
        title = "Show widget borders",
        subtitle = "Display subtle outlines / glass rims around built-in widgets",
        checked = settings.showWidgetBorders,
        onCheckedChange = { stateHolder.updateSettings { copy(showWidgetBorders = it) } }
    )

    SettingsGroupSubheader("Contrast, Tint, Font & Motion")
    ThemeContrastPickerRow(
        selectedContrast = settings.themeContrast,
        onSelectContrast = { stateHolder.updateSettings { copy(themeContrast = it) } }
    )
    Spacer(modifier = Modifier.height(6.dp))
    ThemeSurfaceTintPickerRow(
        selectedTint = settings.themeSurfaceTint,
        onSelectTint = { stateHolder.updateSettings { copy(themeSurfaceTint = it) } }
    )
    Spacer(modifier = Modifier.height(6.dp))
    ThemeFontStylePickerRow(
        selectedFontStyle = settings.themeFontStyle,
        onSelectFontStyle = { stateHolder.updateSettings { copy(themeFontStyle = it) } }
    )
    Spacer(modifier = Modifier.height(6.dp))
    ThemeMotionStylePickerRow(
        selectedMotionStyle = settings.themeMotionStyle,
        onSelectMotionStyle = { stateHolder.updateSettings { copy(themeMotionStyle = it) } }
    )
    SettingSliderRow(
        title = "Transition animation duration",
        subtitle = "0 = disabled",
        value = settings.transitionDurationMs,
        min = ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS,
        max = ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS,
        step = ThemeAppearanceConfig.TRANSITION_DURATION_STEP_MS,
        valueSuffix = "ms",
        valueFormatter = { ms -> if (ms <= 0) "Off" else "${ms}ms" },
        onValueChange = { stateHolder.updateClampedInt(it, ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS, ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS, LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS) { copy(transitionDurationMs = it) } }
    )

    SettingsGroupSubheader("System Bars & Reset")
    SettingToggleRow(
        title = "Transparent status bar",
        subtitle = "Show wallpaper behind the top status bar on Home",
        checked = settings.transparentStatusBar,
        onCheckedChange = { stateHolder.updateSettings { copy(transparentStatusBar = it) } }
    )
    SettingToggleRow(
        title = "Transparent navigation bar",
        subtitle = "Show wallpaper behind the bottom navigation bar on Home",
        checked = settings.transparentNavigationBar,
        onCheckedChange = { stateHolder.updateSettings { copy(transparentNavigationBar = it) } }
    )
    ActionMenuRow(
        iconRes = R.drawable.ic_refresh,
        label = "Reset all theme, key color & surface overrides",
        tint = palette.danger,
        onClick = onResetTheme
    )
}
