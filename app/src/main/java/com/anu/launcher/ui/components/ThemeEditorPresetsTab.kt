package com.anu.launcher.ui.components
import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.runQuietly

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.anu.launcher.R
import com.anu.launcher.data.BuiltInThemePreset
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.ThemePresetCodec
import com.anu.launcher.data.applyThemePresetConfig
import com.anu.launcher.data.deleteThemePreset
import com.anu.launcher.data.importThemePreset
import com.anu.launcher.data.renameThemePreset
import com.anu.launcher.data.saveCurrentThemeAsPreset
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SavedThemePreset
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemePresetConfig
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalSurfaceColorOverrides
import com.anu.launcher.ui.theme.ProvideSurfaceTextScale
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.resolveAdjustedRoleSeedColor
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import com.anu.launcher.ui.theme.withSurfaceOverride

private sealed interface PresetDialogState {
    data object SaveNew : PresetDialogState
    data class Rename(val preset: SavedThemePreset) : PresetDialogState
    data class ConfirmOverwrite(val preset: SavedThemePreset) : PresetDialogState
    data class ConfirmDelete(val preset: SavedThemePreset) : PresetDialogState
    data class ExportJson(val title: String, val jsonText: String) : PresetDialogState
    data object ImportJson : PresetDialogState
}

private fun presetSummaryLine(config: ThemePresetConfig): String = buildList {
    add(config.themeMode.label)
    add(
        when {
            config.transparentSurfaces -> if (config.useAmoledInDarkMode) "Smoked Glass" else "Frosted Glass"
            config.surfaceOpacityPercent >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT &&
                (config.lightThemeAdjustments.surfaceOpacityPercent ?: 100) >= 100 &&
                (config.darkThemeAdjustments.surfaceOpacityPercent ?: 100) >= 100 ->
                if (config.useAmoledInDarkMode) "AMOLED Solid" else "Solid"
            else -> if (config.useAmoledInDarkMode) "AMOLED" else "Translucent"
        }
    )
    add(config.themeAccent.label)
    val customTotal = config.lightThemeAdjustments.overrideCount +
        config.darkThemeAdjustments.overrideCount +
        config.sharedSurfaceMetrics.sharedMetricsOverrideCount
    if (customTotal > 0) add("$customTotal tuned")
}.joinToString(" • ")

private fun previewColorsForConfig(config: ThemePresetConfig): List<Color> {
    val isLightPreset = config.themeMode == com.anu.launcher.model.ThemeModeOption.LIGHT
    val baseSeed = when (config.themeAccent) {
        ThemeAccentOption.CUSTOM -> Color(config.customAccentColorArgb or (0xFF shl 24))
        ThemeAccentOption.MONO -> Color(
            (if (isLightPreset) ThemeAccentOption.MONO.lightPrimaryArgb else ThemeAccentOption.MONO.darkPrimaryArgb)!!
        )
        else -> {
            val fallbackArgb = (if (isLightPreset) ThemeAccentOption.COBALT.lightPrimaryArgb else ThemeAccentOption.COBALT.darkPrimaryArgb)!!
            val argb = if (isLightPreset) config.themeAccent.lightPrimaryArgb else config.themeAccent.darkPrimaryArgb
            Color(argb ?: fallbackArgb)
        }
    }
    val modeOverrides = if (isLightPreset) {
        config.lightThemeAdjustments.colorOverrides
    } else {
        config.darkThemeAdjustments.colorOverrides
    }
    val pri = resolveAdjustedRoleSeedColor(baseSeed, modeOverrides.seedFor(ThemeColorRole.PRIMARY))
    val baseLch = ColorMath.toOklch(pri)
    val secL = if (isLightPreset) 0.48f else 0.62f
    val terL = if (isLightPreset) 0.52f else 0.66f
    val defaultSec = ColorMath.fromOklch(secL, (baseLch.c * 0.55f).coerceAtLeast(0.04f), (baseLch.h + 30f) % 360f)
    val defaultTer = ColorMath.fromOklch(terL, (baseLch.c * 0.85f).coerceAtLeast(0.06f), (baseLch.h + 90f) % 360f)
    val sec = resolveAdjustedRoleSeedColor(defaultSec, modeOverrides.seedFor(ThemeColorRole.SECONDARY))
    val ter = resolveAdjustedRoleSeedColor(defaultTer, modeOverrides.seedFor(ThemeColorRole.TERTIARY))
    val bg = when {
        isLightPreset && config.transparentSurfaces -> ColorMath.mixOklab(Color(0xFFE2E8F0), pri, 0.16f)
        isLightPreset -> ColorMath.mixOklab(Color(0xFFF8FAFC), pri, 0.08f)
        config.useAmoledInDarkMode -> Color(0xFF000000)
        config.transparentSurfaces -> ColorMath.mixOklab(Color(0xFF1E293B), pri, 0.25f)
        else -> ColorMath.mixOklab(Color(0xFF141821), pri, 0.14f)
    }
    return listOf(bg, pri, sec, ter)
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun readClipboardText(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = cm.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0)?.coerceToText(context)?.toString()
}

private fun shareThemeJson(context: Context, title: String, jsonText: String) {
    runQuietly {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Minimal Launcher Theme: $title")
            putExtra(Intent.EXTRA_TEXT, jsonText)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share theme JSON"))
    }
}

@Composable
internal fun ThemeEditorPresetsTab(
    stateHolder: LauncherStateHolder,
    onRecordUndo: (String?) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current
    val savedPresets = stateHolder.state.savedThemePresets
    val settings = stateHolder.state.settings
    val cardShape = MaterialTheme.shapes.medium
    val chipShape = MaterialTheme.shapes.small

    var dialogState by remember { mutableStateOf<PresetDialogState?>(null) }

    // Top Actions Card: Save Current + Export JSON + Import JSON
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, cardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Theme Presets & JSON Sharing",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        Text(
            text = "Save complete Light + Dark theme looks or share theme-only JSON without changing your layout or widgets.",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(chipShape)
                    .background(palette.primary)
                    .clickable { dialogState = PresetDialogState.SaveNew }
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    tint = palette.onPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Save Current",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onPrimary
                )
            }

            Row(
                modifier = Modifier
                    .clip(chipShape)
                    .background(palette.cardSurfaceElevated)
                    .border(1.dp, palette.borderSubtle, chipShape)
                    .clickable {
                        val json = ThemePresetCodec.encodeToJson(
                            name = "${settings.themeAccent.label} Theme",
                            config = settings.toThemePresetConfig()
                        )
                        dialogState = PresetDialogState.ExportJson(
                            title = "Current Theme",
                            jsonText = json
                        )
                    }
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_share),
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Export JSON",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.textPrimary
                )
            }

            Row(
                modifier = Modifier
                    .clip(chipShape)
                    .background(palette.cardSurfaceElevated)
                    .border(1.dp, palette.borderSubtle, chipShape)
                    .clickable { dialogState = PresetDialogState.ImportJson }
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_restore),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Import JSON",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.textPrimary
                )
            }
        }
    }

    // Saved Presets Section
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Saved Presets (${savedPresets.size}/${ThemeAppearanceConfig.MAX_SAVED_THEME_PRESETS})",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.primary
        )
    }

    if (savedPresets.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.cardSurfaceSubtle)
                .border(1.dp, palette.borderSubtle, cardShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "No saved presets yet",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = "Tap Save Current above to snapshot your Light & Dark theme setup for one-tap switching later.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
    } else {
        savedPresets.forEach { preset ->
            val swatches = remember(preset.config) { previewColorsForConfig(preset.config) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.cardSurfaceSubtle)
                    .border(1.dp, palette.borderSubtle, cardShape)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PresetSwatchCluster(swatches = swatches)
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
                            text = presetSummaryLine(preset.config),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(palette.primaryContainer)
                            .clickable {
                                onRecordUndo(null)
                                stateHolder.applyThemePresetConfig(preset.config)
                                onShowToast("Applied \"${preset.name}\"")
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Apply",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onPrimaryContainer
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PresetActionMiniChip(
                        iconRes = R.drawable.ic_backup,
                        label = "Update",
                        onClick = { dialogState = PresetDialogState.ConfirmOverwrite(preset) }
                    )
                    PresetActionMiniChip(
                        iconRes = R.drawable.ic_share,
                        label = "JSON",
                        onClick = {
                            val json = ThemePresetCodec.encodeToJson(preset.name, preset.config)
                            dialogState = PresetDialogState.ExportJson(preset.name, json)
                        }
                    )
                    PresetActionMiniChip(
                        iconRes = R.drawable.ic_edit,
                        label = "Rename",
                        onClick = { dialogState = PresetDialogState.Rename(preset) }
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { dialogState = PresetDialogState.ConfirmDelete(preset) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Delete ${preset.name}",
                            tint = palette.danger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }

    // Built-in Curated Starter Presets
    Text(
        text = "Starter Presets",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = palette.primary,
        modifier = Modifier.padding(top = 6.dp)
    )
    Text(
        text = "Ready-made Light + Dark themes you can apply and customize (Undo supported)",
        style = MaterialTheme.typography.bodySmall,
        color = palette.textMuted
    )

    ThemePresetCodec.builtInPresets.forEach { starter: BuiltInThemePreset ->
        val swatches = remember(starter.id) { starter.previewSwatchesArgb.map { Color(it) } }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(palette.cardSurfaceSubtle)
                .border(1.dp, palette.borderSubtle, cardShape)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PresetSwatchCluster(swatches = swatches)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = starter.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = starter.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(palette.primaryContainer)
                    .clickable {
                        onRecordUndo(null)
                        stateHolder.applyThemePresetConfig(starter.config)
                        onShowToast("Applied \"${starter.name}\"")
                    }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Apply",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onPrimaryContainer
                )
            }
        }
    }

    // Dialogs
    when (val dlg = dialogState) {
        PresetDialogState.SaveNew -> {
            PresetNameDialog(
                title = "Save Theme Preset",
                initialName = "${settings.themeAccent.label} ${if (settings.transparentSurfaces) "Glass" else "Theme"}",
                confirmLabel = "Save",
                onDismiss = { dialogState = null },
                onConfirm = { enteredName ->
                    dialogState = null
                    val saved = stateHolder.saveCurrentThemeAsPreset(enteredName)
                    onShowToast("Saved preset \"${saved.name}\"")
                }
            )
        }

        is PresetDialogState.Rename -> {
            PresetNameDialog(
                title = "Rename Preset",
                initialName = dlg.preset.name,
                confirmLabel = "Rename",
                onDismiss = { dialogState = null },
                onConfirm = { enteredName ->
                    dialogState = null
                    stateHolder.renameThemePreset(dlg.preset.id, enteredName)
                    onShowToast("Renamed to \"$enteredName\"")
                }
            )
        }

        is PresetDialogState.ConfirmOverwrite -> {
            ConfirmDeleteItemDialog(
                title = "Update preset?",
                itemLabel = dlg.preset.name,
                itemSubtitle = "Replaces saved colors, borders, opacities & typography with your current theme",
                message = "Overwrite \"${dlg.preset.name}\" with your current Light + Dark theme settings?",
                confirmLabel = "Update",
                previewIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_backup),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp)
                    )
                },
                onDismiss = { dialogState = null },
                onConfirm = {
                    dialogState = null
                    stateHolder.saveCurrentThemeAsPreset(dlg.preset.name, overwriteId = dlg.preset.id)
                    onShowToast("Updated \"${dlg.preset.name}\"")
                }
            )
        }

        is PresetDialogState.ConfirmDelete -> {
            ConfirmDeleteItemDialog(
                title = "Delete preset?",
                itemLabel = dlg.preset.name,
                itemSubtitle = presetSummaryLine(dlg.preset.config),
                message = "Remove \"${dlg.preset.name}\" from your saved presets? Your active theme won't change.",
                confirmLabel = "Delete",
                previewIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = null,
                        tint = palette.danger,
                        modifier = Modifier.size(22.dp)
                    )
                },
                onDismiss = { dialogState = null },
                onConfirm = {
                    dialogState = null
                    stateHolder.deleteThemePreset(dlg.preset.id)
                    onShowToast("Deleted \"${dlg.preset.name}\"")
                }
            )
        }

        is PresetDialogState.ExportJson -> {
            ExportThemeJsonDialog(
                title = dlg.title,
                jsonText = dlg.jsonText,
                onCopy = {
                    copyTextToClipboard(context, "Anu Theme JSON", dlg.jsonText)
                    onShowToast("Theme JSON copied to clipboard")
                },
                onShare = {
                    shareThemeJson(context, dlg.title, dlg.jsonText)
                },
                onDismiss = { dialogState = null }
            )
        }

        PresetDialogState.ImportJson -> {
            ImportThemeJsonDialog(
                onReadClipboard = { readClipboardText(context) },
                onImport = { name, config, applyNow, savePreset ->
                    dialogState = null
                    if (applyNow) {
                        onRecordUndo(null)
                    }
                    stateHolder.importThemePreset(
                        name = name,
                        config = config,
                        applyImmediately = applyNow,
                        saveAsPreset = savePreset
                    )
                    val msg = when {
                        applyNow && savePreset -> "Imported & applied \"$name\""
                        applyNow -> "Applied imported theme \"$name\""
                        else -> "Saved imported preset \"$name\""
                    }
                    onShowToast(msg)
                },
                onDismiss = { dialogState = null }
            )
        }

        null -> Unit
    }
}

@Composable
private fun PresetSwatchCluster(swatches: List<Color>) {
    val palette = LocalLauncherPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            swatches.take(2).forEach { col ->
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(col)
                        .border(0.75.dp, palette.borderStrong, CircleShape)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            swatches.drop(2).take(2).forEach { col ->
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(col)
                        .border(0.75.dp, palette.borderStrong, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun PresetActionMiniChip(
    iconRes: Int,
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val shape = MaterialTheme.shapes.small
    Row(
        modifier = Modifier
            .clip(shape)
            .background(palette.cardSurfaceElevated)
            .border(0.75.dp, palette.borderSubtle, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun PresetNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val menuOverride = LocalSurfaceColorOverrides.current.menusAndSheets
    val palette = remember(basePalette, menuOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuOverride)
    }
    val dialogShape = menuOverride.cornerRadiusDp?.let {
        RoundedCornerShape(it.coerceIn(0, 32).dp)
    } ?: MaterialTheme.shapes.extraLarge
    var nameText by remember(initialName) { mutableStateOf(initialName) }
    val trimmed = nameText.trim()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wallpaperBlurBackdrop(shape = dialogShape, ignoreParentBlur = true)
                            .frostedGlassSurface(
                                palette = palette,
                                shape = dialogShape,
                                surfaceColor = palette.dialogSurface,
                                borderWidth = 1.dp,
                                elevatedSheen = true
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        OutlinedTextField(
                            value = nameText,
                            onValueChange = {
                                if (it.length <= ThemeAppearanceConfig.MAX_THEME_PRESET_NAME_LENGTH) {
                                    nameText = it
                                }
                            },
                            singleLine = true,
                            label = { Text("Preset name") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                cursorColor = palette.primary,
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.borderSubtle,
                                focusedLabelColor = palette.primary,
                                unfocusedLabelColor = palette.textMuted,
                                focusedPlaceholderColor = palette.textHint,
                                unfocusedPlaceholderColor = palette.textHint
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text("Cancel", color = palette.textSecondary)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = { if (trimmed.isNotEmpty()) onConfirm(trimmed) },
                                enabled = trimmed.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary
                                )
                            ) {
                                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportThemeJsonDialog(
    title: String,
    jsonText: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val menuOverride = LocalSurfaceColorOverrides.current.menusAndSheets
    val palette = remember(basePalette, menuOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuOverride)
    }
    val dialogShape = menuOverride.cornerRadiusDp?.let {
        RoundedCornerShape(it.coerceIn(0, 32).dp)
    } ?: MaterialTheme.shapes.extraLarge
    val codeBoxShape = MaterialTheme.shapes.small

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wallpaperBlurBackdrop(shape = dialogShape, ignoreParentBlur = true)
                            .frostedGlassSurface(
                                palette = palette,
                                shape = dialogShape,
                                surfaceColor = palette.dialogSurface,
                                borderWidth = 1.dp,
                                elevatedSheen = true
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Export Theme JSON",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "$title • Theme-only JSON (excludes Home layout, widgets & private settings)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp)
                                .clip(codeBoxShape)
                                .background(palette.cardSurfaceSubtle)
                                .border(1.dp, palette.borderSubtle, codeBoxShape)
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp)
                        ) {
                            Text(
                                text = jsonText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = palette.textSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text("Close", color = palette.textSecondary)
                            }
                            TextButton(onClick = onShare) {
                                Text("Share", color = palette.primary)
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Button(
                                onClick = onCopy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary
                                )
                            ) {
                                Text("Copy JSON", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportThemeJsonDialog(
    onReadClipboard: () -> String?,
    onImport: (name: String, config: ThemePresetConfig, applyNow: Boolean, savePreset: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val basePalette = LocalLauncherPalette.current
    val menuOverride = LocalSurfaceColorOverrides.current.menusAndSheets
    val palette = remember(basePalette, menuOverride) {
        basePalette.withSurfaceOverride(LauncherSurfaceTarget.MENUS_AND_SHEETS, menuOverride)
    }
    val dialogShape = menuOverride.cornerRadiusDp?.let {
        RoundedCornerShape(it.coerceIn(0, 32).dp)
    } ?: MaterialTheme.shapes.extraLarge

    var rawJson by remember { mutableStateOf("") }
    var applyNow by remember { mutableStateOf(true) }
    var savePreset by remember { mutableStateOf(true) }
    val parsed = remember(rawJson) {
        if (rawJson.isBlank()) null else ThemePresetCodec.decodeFromJson(rawJson)
    }
    val parsedPair = parsed?.getOrNull()
    val errorMsg = parsed?.exceptionOrNull()?.message

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            ProvideSurfaceTextScale(LauncherSurfaceTarget.MENUS_AND_SHEETS) {
                com.anu.launcher.ui.theme.ProvideSurfacePalette(palette) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wallpaperBlurBackdrop(shape = dialogShape, ignoreParentBlur = true)
                            .frostedGlassSurface(
                                palette = palette,
                                shape = dialogShape,
                                surfaceColor = palette.dialogSurface,
                                borderWidth = 1.dp,
                                elevatedSheen = true
                            )
                            .padding(18.dp),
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
                                    onReadClipboard()?.let { rawJson = it }
                                }
                            ) {
                                Text("Paste", color = palette.primary)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = rawJson,
                                onValueChange = { rawJson = it },
                                placeholder = { Text("Paste exported theme JSON here…") },
                                minLines = 4,
                                maxLines = 7,
                                textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary,
                                    cursorColor = palette.primary,
                                    focusedBorderColor = palette.primary,
                                    unfocusedBorderColor = palette.borderSubtle,
                                    focusedPlaceholderColor = palette.textHint,
                                    unfocusedPlaceholderColor = palette.textHint
                                )
                            )

                            if (parsedPair != null) {
                                val (decodedName, decodedConfig) = parsedPair
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.small)
                                        .background(palette.primaryContainer.copy(alpha = 0.55f))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PresetSwatchCluster(swatches = previewColorsForConfig(decodedConfig))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Valid: $decodedName",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = presetSummaryLine(decodedConfig),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            } else if (errorMsg != null) {
                                Text(
                                    text = "Invalid theme JSON: $errorMsg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.danger,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            SettingToggleRow(
                                title = "Apply immediately",
                                subtitle = "Switch active theme to imported look right away",
                                checked = applyNow,
                                onCheckedChange = { applyNow = it }
                            )
                            SettingToggleRow(
                                title = "Save to Presets list",
                                subtitle = "Keep a named copy in your Saved Presets",
                                checked = savePreset,
                                onCheckedChange = { savePreset = it }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text("Cancel", color = palette.textSecondary)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = {
                                    if (parsedPair != null && (applyNow || savePreset)) {
                                        onImport(parsedPair.first, parsedPair.second, applyNow, savePreset)
                                    }
                                },
                                enabled = parsedPair != null && (applyNow || savePreset),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary
                                )
                            ) {
                                Text("Import", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
