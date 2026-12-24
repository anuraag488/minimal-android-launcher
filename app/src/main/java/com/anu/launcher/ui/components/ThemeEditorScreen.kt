package com.anu.launcher.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import com.anu.launcher.data.ThemePresetCodec
import com.anu.launcher.data.applyThemePreset
import com.anu.launcher.data.clearThemeColorOverrides
import com.anu.launcher.data.deleteThemePreset
import com.anu.launcher.data.importThemePresetJson
import com.anu.launcher.data.renameThemePreset
import com.anu.launcher.data.resetThemeAndSurfacesToDefaults
import com.anu.launcher.data.saveCurrentThemeAsPreset
import com.anu.launcher.data.updateThemeColorOverride
import com.anu.launcher.model.BuiltInThemePresets
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SavedThemePreset
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalHomePreviewPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.LocalWallpaperBlurStatus
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.ui.theme.WallpaperBlurStatus
import com.anu.launcher.ui.theme.frostedGlassSurface
import kotlin.math.roundToInt

private enum class ThemeEditorTab(val label: String) {
    PRESETS("Presets"),
    COLORS("Colors"),
    STYLE("Style"),
    SURFACES("Surfaces")
}

private enum class EditorSurfaceStyle(val label: String) {
    SOLID("Solid"),
    TRANSLUCENT("Translucent"),
    FROSTED_GLASS("Frosted Glass")
}

private val RoleAccentQuickSwatches = listOf(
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

private val RoleSurfaceQuickSwatches = listOf(
    0xFF000000.toInt(),
    0xFF0B0F17.toInt(),
    0xFF141B26.toInt(),
    0xFF1E293B.toInt(),
    0xFF27272A.toInt(),
    0xFF231F20.toInt(),
    0xFFE2E8F0.toInt(),
    0xFFF1F5F9.toInt(),
    0xFFF5EFE6.toInt(),
    0xFFFFFFFF.toInt()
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

private fun generatedToneSwatchesForRole(palette: LauncherPalette, role: ThemeColorRole): List<Color> = when (role) {
    ThemeColorRole.PRIMARY -> listOf(palette.primary, palette.primaryContainer, palette.onPrimaryContainer)
    ThemeColorRole.SECONDARY -> listOf(palette.secondary, palette.secondaryContainer, palette.onSecondaryContainer)
    ThemeColorRole.TERTIARY -> listOf(palette.tertiary, palette.tertiaryContainer, palette.onTertiaryContainer)
    ThemeColorRole.NEUTRAL -> listOf(
        palette.dialogSurface.copy(alpha = 1f),
        palette.cardSurfaceElevated.copy(alpha = 1f),
        palette.textPrimary
    )
    ThemeColorRole.NEUTRAL_VARIANT -> listOf(
        palette.borderStrong.copy(alpha = 1f),
        palette.textSecondary.copy(alpha = 1f),
        palette.textMuted.copy(alpha = 1f)
    )
    ThemeColorRole.ERROR -> listOf(palette.danger, palette.errorContainer, palette.onErrorContainer)
}

@Composable
fun ThemeEditorScreen(
    stateHolder: LauncherStateHolder,
    onBack: () -> Unit,
    onRequestWallpaperBlurPermission: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val uiPalette = LocalLauncherPalette.current
    val homePreviewPalette = LocalHomePreviewPalette.current
    val state = stateHolder.state
    val settings = state.settings
    val overrides = settings.themeColorOverrides
    val savedPresets = state.savedThemePresets

    var activeTab by rememberSaveable { mutableStateOf(ThemeEditorTab.PRESETS) }
    var expandedRole by remember { mutableStateOf<ThemeColorRole?>(ThemeColorRole.PRIMARY) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var renamingPreset by remember { mutableStateOf<SavedThemePreset?>(null) }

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
                    if (!overrides.isEmpty) {
                        append(" • ${overrides.overrideCount} override${if (overrides.overrideCount == 1) "" else "s"}")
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
            FilledTonalButton(
                onClick = { showSavePresetDialog = true },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = uiPalette.primaryContainer,
                    contentColor = uiPalette.onPrimaryContainer
                )
            ) {
                Text("Save", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }

        // Pinned Multi-Component Home Preview Canvas
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            ThemeEditorHomePreviewCanvas(
                homePalette = homePreviewPalette,
                cornerRadiusDp = settings.cardCornerRadiusDp,
                showWidgetBorders = settings.showWidgetBorders
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Tab Bar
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
                ThemeEditorTab.PRESETS -> {
                    ThemeEditorPresetsTab(
                        savedPresets = savedPresets,
                        onOpenSaveDialog = { showSavePresetDialog = true },
                        onOpenImportDialog = { showImportJsonDialog = true },
                        onApplyPreset = { preset ->
                            stateHolder.applyThemePreset(preset)
                            onShowToast("Applied '${preset.name}'")
                        },
                        onRenamePreset = { renamingPreset = it },
                        onCopyPresetJson = { preset ->
                            val json = ThemePresetCodec.exportSinglePresetJson(preset)
                            val cm = context.getSystemService(ClipboardManager::class.java)
                            cm?.setPrimaryClip(ClipData.newPlainText("Theme Preset", json))
                            onShowToast("Copied '${preset.name}' JSON to clipboard")
                        },
                        onDeletePreset = { preset ->
                            stateHolder.deleteThemePreset(preset.id)
                            onShowToast("Deleted '${preset.name}'")
                        }
                    )
                }

                ThemeEditorTab.COLORS -> {
                    ThemeEditorColorOverridesTab(
                        homePreviewPalette = homePreviewPalette,
                        overrides = overrides,
                        expandedRole = expandedRole,
                        onToggleRole = { role ->
                            expandedRole = if (expandedRole == role) null else role
                        },
                        onSetRoleColor = { role, argb, debounceMs ->
                            stateHolder.updateThemeColorOverride(role, argb, debounceSaveMs = debounceMs)
                        },
                        onClearAllOverrides = {
                            stateHolder.clearThemeColorOverrides()
                            onShowToast("Cleared all custom color overrides")
                        }
                    )
                }

                ThemeEditorTab.STYLE -> {
                    ThemeEditorStyleTab(
                        stateHolder = stateHolder,
                        homePreviewPalette = homePreviewPalette
                    )
                }

                ThemeEditorTab.SURFACES -> {
                    ThemeEditorSurfacesTab(
                        stateHolder = stateHolder,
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

    if (showSavePresetDialog) {
        SaveThemePresetSheetDialog(
            existingPresets = savedPresets,
            onDismiss = { showSavePresetDialog = false },
            onSave = { name, overwriteId ->
                val saved = stateHolder.saveCurrentThemeAsPreset(name, overwriteId)
                showSavePresetDialog = false
                onShowToast("Saved theme '${saved.name}'")
            }
        )
    }

    if (showImportJsonDialog) {
        ImportThemePresetJsonDialog(
            onDismiss = { showImportJsonDialog = false },
            onImport = { raw ->
                stateHolder.importThemePresetJson(raw)
                    .onSuccess { imported ->
                        showImportJsonDialog = false
                        onShowToast("Imported & applied '${imported.name}'")
                    }
                    .onFailure { err ->
                        onShowToast(err.localizedMessage ?: "Invalid theme JSON")
                    }
            }
        )
    }

    renamingPreset?.let { target ->
        RenameThemePresetDialog(
            currentName = target.name,
            onDismiss = { renamingPreset = null },
            onConfirm = { nextName ->
                stateHolder.renameThemePreset(target.id, nextName)
                renamingPreset = null
                onShowToast("Renamed to '$nextName'")
            }
        )
    }
}

@Composable
private fun ThemeEditorHomePreviewCanvas(
    homePalette: LauncherPalette,
    cornerRadiusDp: Int,
    showWidgetBorders: Boolean
) {
    val cardRadius = cornerRadiusDp.coerceIn(0, 24).dp
    val cardShape = remember(cardRadius) { RoundedCornerShape(cardRadius) }
    val innerRadius = (cornerRadiusDp * 0.72f).roundToInt().coerceIn(0, 18).dp
    val innerShape = remember(innerRadius) { RoundedCornerShape(innerRadius) }
    val pillShape = RoundedCornerShape(999.dp)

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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Mini Notification Widget (outer cardSurface + inner cardSurfaceElevated + primary action pill)
            val outerNotifSurface = if (homePalette.isTransparentTheme) homePalette.cardSurfaceSubtle else homePalette.cardSurface
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .frostedGlassSurface(
                        palette = homePalette,
                        shape = cardShape,
                        surfaceColor = outerNotifSurface,
                        borderWidth = if (showWidgetBorders) 1.dp else 0.dp,
                        elevatedSheen = false
                    )
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(innerShape)
                        .background(homePalette.cardSurfaceElevated)
                        .border(0.75.dp, homePalette.borderSubtle, innerShape)
                        .padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(homePalette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = homePalette.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notification Card",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = homePalette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Live preview of card, row & accent tokens",
                            style = MaterialTheme.typography.labelSmall,
                            color = homePalette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(homePalette.primary)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Reply",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = homePalette.onPrimary
                        )
                    }
                }
            }

            // Mini Dock + Drawer Search preview row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mini Drawer Search chip using dialogSurface
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .frostedGlassSurface(
                            palette = homePalette,
                            shape = cardShape,
                            surfaceColor = homePalette.dialogSurface,
                            borderWidth = 1.dp,
                            elevatedSheen = true
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        tint = homePalette.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Drawer & Dialog",
                        style = MaterialTheme.typography.labelSmall,
                        color = homePalette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(homePalette.secondary)
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(homePalette.tertiary)
                    )
                }

                // Mini Dock pill using dock surface
                Row(
                    modifier = Modifier
                        .frostedGlassSurface(
                            palette = homePalette,
                            shape = cardShape,
                            surfaceColor = if (homePalette.isTransparentTheme) homePalette.cardSurfaceSubtle else homePalette.cardSurface,
                            borderWidth = if (showWidgetBorders) 1.dp else 0.dp,
                            elevatedSheen = false
                        )
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(R.drawable.ic_apps, R.drawable.ic_folder, R.drawable.ic_settings).forEach { iconRes ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(homePalette.cardSurfaceSubtle)
                                .border(0.75.dp, homePalette.borderSubtle, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = homePalette.textPrimary,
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
private fun ThemeEditorPresetsTab(
    savedPresets: List<SavedThemePreset>,
    onOpenSaveDialog: () -> Unit,
    onOpenImportDialog: () -> Unit,
    onApplyPreset: (SavedThemePreset) -> Unit,
    onRenamePreset: (SavedThemePreset) -> Unit,
    onCopyPresetJson: (SavedThemePreset) -> Unit,
    onDeletePreset: (SavedThemePreset) -> Unit
) {
    val palette = LocalLauncherPalette.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(
            onClick = onOpenSaveDialog,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = palette.primaryContainer,
                contentColor = palette.onPrimaryContainer
            )
        ) {
            Icon(painter = painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save current", style = MaterialTheme.typography.labelLarge)
        }
        FilledTonalButton(
            onClick = onOpenImportDialog,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = palette.cardSurfaceElevated,
                contentColor = palette.textPrimary
            )
        ) {
            Icon(painter = painterResource(R.drawable.ic_restore), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Import JSON", style = MaterialTheme.typography.labelLarge)
        }
    }

    SettingsGroupSubheader("Your Saved Themes (${savedPresets.size})", addTopDivider = false)
    if (savedPresets.isEmpty()) {
        Text(
            text = "No custom themes saved yet. Customize colors or surfaces and tap Save to store named presets.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.padding(vertical = 6.dp)
        )
    } else {
        savedPresets.forEach { preset ->
            ThemePresetCardRow(
                preset = preset,
                onApply = { onApplyPreset(preset) },
                onRename = { onRenamePreset(preset) },
                onCopyJson = { onCopyPresetJson(preset) },
                onDelete = { onDeletePreset(preset) }
            )
        }
    }

    SettingsGroupSubheader("Starter Presets")
    BuiltInThemePresets.ALL.forEach { preset ->
        ThemePresetCardRow(
            preset = preset,
            onApply = { onApplyPreset(preset) },
            onRename = null,
            onCopyJson = { onCopyPresetJson(preset) },
            onDelete = null
        )
    }
}

@Composable
private fun ThemePresetCardRow(
    preset: SavedThemePreset,
    onApply: () -> Unit,
    onRename: (() -> Unit)?,
    onCopyJson: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val palette = LocalLauncherPalette.current
    val cardShape = MaterialTheme.shapes.medium
    val primarySwatch = Color(
        preset.colorOverrides.primaryArgb
            ?: (if (preset.themeAccent == ThemeAccentOption.CUSTOM) preset.customAccentColorArgb else null)
            ?: (if (preset.themeMode == ThemeModeOption.LIGHT) preset.themeAccent.lightPrimaryArgb else preset.themeAccent.darkPrimaryArgb)
            ?: palette.primary.toArgb()
    )
    val secondarySwatch = Color(
        preset.colorOverrides.secondaryArgb
            ?: ColorMath.mixOklab(primarySwatch, Color(0xFF64748B), 0.45f).toArgb()
    )
    val neutralSwatch = Color(
        preset.colorOverrides.neutralArgb
            ?: if (preset.themeMode == ThemeModeOption.LIGHT) 0xFFF2F4F8.toInt()
            else if (preset.useAmoledInDarkMode) 0xFF000000.toInt()
            else 0xFF1A202C.toInt()
    )
    val summary = buildString {
        append(preset.themeMode.label)
        append(" • ")
        when {
            preset.transparentSurfaces -> append("Glass ${preset.surfaceOpacityPercent}%")
            preset.surfaceOpacityPercent >= 100 -> append(if (preset.useAmoledInDarkMode && preset.themeMode != ThemeModeOption.LIGHT) "AMOLED Solid" else "Solid")
            else -> append("Translucent ${preset.surfaceOpacityPercent}%")
        }
        append(" • ${preset.themeAccent.label}")
        if (!preset.colorOverrides.isEmpty) {
            append(" • ${preset.colorOverrides.overrideCount} custom")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, cardShape)
            .clickable(onClick = onApply)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Mini 3-dot key-color swatch preview
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(primarySwatch, secondarySwatch, neutralSwatch).forEach { col ->
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(col)
                        .border(0.75.dp, palette.borderStrong, CircleShape)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onCopyJson, modifier = Modifier.size(32.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_copy),
                contentDescription = "Copy theme JSON",
                tint = palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        if (onRename != null) {
            IconButton(onClick = onRename, modifier = Modifier.size(32.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = "Rename preset",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = "Delete preset",
                    tint = palette.danger,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ThemeEditorColorOverridesTab(
    homePreviewPalette: LauncherPalette,
    overrides: com.anu.launcher.model.ThemeColorOverrides,
    expandedRole: ThemeColorRole?,
    onToggleRole: (ThemeColorRole) -> Unit,
    onSetRoleColor: (role: ThemeColorRole, argb: Int?, debounceMs: Long) -> Unit,
    onClearAllOverrides: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (overrides.isEmpty) {
                "Customize any Material 3 key color — every surface, container, border & text tone adapts automatically"
            } else {
                "${overrides.overrideCount} key color override${if (overrides.overrideCount == 1) "" else "s"} active • surfaces & text auto-generated"
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.weight(1f)
        )
        if (!overrides.isEmpty) {
            TextButton(onClick = onClearAllOverrides) {
                Text("Reset all", color = palette.danger, style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    ThemeColorRole.entries.forEach { role ->
        val customArgb = overrides.colorFor(role)
        val effectiveColor = livePaletteColorForRole(homePreviewPalette, role).copy(alpha = 1f)
        val effectiveArgb = customArgb ?: (effectiveColor.toArgb() or (0xFF shl 24))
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
                        .background(Color(effectiveArgb))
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
                        if (customArgb != null) {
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
                        text = "${formatEditorHex(effectiveArgb)} • ${role.subtitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    generatedToneSwatchesForRole(homePreviewPalette, role).forEach { toneCol ->
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(toneCol)
                                .border(0.5.dp, palette.borderStrong, CircleShape)
                        )
                    }
                }
                if (customArgb != null) {
                    IconButton(
                        onClick = { onSetRoleColor(role, null, 0L) },
                        modifier = Modifier.size(30.dp)
                    ) {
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
                ThemeRoleColorPickerBody(
                    role = role,
                    currentArgb = effectiveArgb,
                    isOverridden = customArgb != null,
                    onColorChange = { nextArgb, debounceMs -> onSetRoleColor(role, nextArgb, debounceMs) },
                    onResetRole = { onSetRoleColor(role, null, 0L) }
                )
            }
        }
    }
}

@Composable
private fun ThemeRoleColorPickerBody(
    role: ThemeColorRole,
    currentArgb: Int,
    isOverridden: Boolean,
    onColorChange: (Int, Long) -> Unit,
    onResetRole: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val activeColor = remember(currentArgb) { Color(currentArgb or (0xFF shl 24)) }
    val lch = remember(currentArgb) { ColorMath.toOklch(activeColor) }
    val hueDeg = lch.h.roundToInt().coerceIn(0, 360)
    val chromaPct = ((lch.c / 0.28f) * 100f).roundToInt().coerceIn(0, 100)
    val lightnessPct = (lch.l * 100f).roundToInt().coerceIn(0, 100)
    var hexText by remember(currentArgb) { mutableStateOf(formatEditorHex(currentArgb)) }
    val isHexValid = parseEditorHexOrNull(hexText) != null
    val swatches = if (role.isNeutralKey) {
        RoleSurfaceQuickSwatches + RoleAccentQuickSwatches
    } else {
        RoleAccentQuickSwatches + RoleSurfaceQuickSwatches
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalDivider(color = palette.divider)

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
                TextButton(onClick = onResetRole) {
                    Text("Use Auto", color = palette.primary)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            swatches.forEach { swatchArgb ->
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
                val next = ColorMath.fromOklch(
                    l = (lightnessPct / 100f).coerceIn(0.02f, 0.99f),
                    c = (chromaPct.coerceAtLeast(4) / 100f) * 0.28f,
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
                val next = ColorMath.fromOklch(
                    l = (lightnessPct / 100f).coerceIn(0.0f, 1.0f),
                    c = (nextChroma / 100f) * 0.28f,
                    h = hueDeg.toFloat()
                )
                onColorChange(next.toArgb() or (0xFF shl 24), LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS)
            }
        )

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

@Composable
private fun ThemeEditorStyleTab(
    stateHolder: LauncherStateHolder,
    homePreviewPalette: LauncherPalette
) {
    val settings = stateHolder.state.settings
    val palette = LocalLauncherPalette.current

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

    SettingsGroupSubheader("Contrast & Surface Tint")
    ThemeContrastPickerRow(
        selectedContrast = settings.themeContrast,
        onSelectContrast = { stateHolder.updateSettings { copy(themeContrast = it) } }
    )
    Spacer(modifier = Modifier.height(6.dp))
    ThemeSurfaceTintPickerRow(
        selectedTint = settings.themeSurfaceTint,
        onSelectTint = { stateHolder.updateSettings { copy(themeSurfaceTint = it) } }
    )
}

@Composable
private fun ThemeEditorSurfacesTab(
    stateHolder: LauncherStateHolder,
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

    SettingsGroupSubheader("Surface Style", addTopDivider = false)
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

    if (surfaceStyle != EditorSurfaceStyle.SOLID) {
        SettingsGroupSubheader("Blur")
        SettingToggleRow(
            title = "Blur wallpaper inside cards",
            subtitle = "Blurs your static wallpaper inside Built-in Widgets, Dock, Folders & Drawer",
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

    SettingsGroupSubheader("Typography & Motion")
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
        label = "Reset theme & overrides to defaults",
        tint = palette.danger,
        onClick = onResetTheme
    )
}

@Composable
private fun SaveThemePresetSheetDialog(
    existingPresets: List<SavedThemePreset>,
    onDismiss: () -> Unit,
    onSave: (name: String, overwriteId: String?) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var name by remember { mutableStateOf("") }
    var selectedOverwriteId by remember { mutableStateOf<String?>(null) }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Save Theme Preset",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text("Theme name") },
                placeholder = { Text("e.g. Midnight Glass") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (existingPresets.isNotEmpty()) {
                Text(
                    text = "Or tap an existing preset to overwrite:",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    existingPresets.forEach { preset ->
                        val selected = selectedOverwriteId == preset.id
                        ExpressiveOptionChip(
                            label = preset.name,
                            selected = selected,
                            onClick = {
                                if (selected) {
                                    selectedOverwriteId = null
                                } else {
                                    selectedOverwriteId = preset.id
                                    name = preset.name
                                }
                            },
                            horizontalPadding = 10.dp,
                            verticalPadding = 6.dp
                        )
                    }
                }
            }
            HorizontalDivider(color = palette.divider)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = palette.textSecondary)
                }
                TextButton(
                    enabled = name.trim().isNotEmpty(),
                    onClick = { onSave(name.trim(), selectedOverwriteId) }
                ) {
                    Text(
                        text = if (selectedOverwriteId != null) "Overwrite" else "Save",
                        fontWeight = FontWeight.SemiBold,
                        color = if (name.trim().isNotEmpty()) palette.primary else palette.textHint
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportThemePresetJsonDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    var rawJson by remember { mutableStateOf("") }

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Import Theme JSON",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(ClipboardManager::class.java)
                        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (clip.isNotBlank()) rawJson = clip
                    }
                ) {
                    Text("Paste", color = palette.primary)
                }
            }
            OutlinedTextField(
                value = rawJson,
                onValueChange = { rawJson = it },
                label = { Text("Theme preset JSON") },
                placeholder = { Text("{ \"name\": \"...\", \"themeMode\": \"dark\", ... }") },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = palette.divider)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = palette.textSecondary)
                }
                TextButton(
                    enabled = rawJson.trim().isNotEmpty(),
                    onClick = { onImport(rawJson) }
                ) {
                    Text(
                        text = "Import & Apply",
                        fontWeight = FontWeight.SemiBold,
                        color = if (rawJson.trim().isNotEmpty()) palette.primary else palette.textHint
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameThemePresetDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var draft by remember(currentName) { mutableStateOf(currentName) }
    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Rename Theme Preset",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(40) },
                label = { Text("Theme name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = palette.textSecondary)
                }
                TextButton(
                    enabled = draft.trim().isNotEmpty(),
                    onClick = { onConfirm(draft.trim()) }
                ) {
                    Text("Rename", fontWeight = FontWeight.SemiBold, color = palette.primary)
                }
            }
        }
    }
}
