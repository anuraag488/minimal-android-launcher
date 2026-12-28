package com.anu.launcher.feature.themeeditor
import com.anu.launcher.core.ui.ExpressiveConnectedButtonGroup
import com.anu.launcher.core.ui.ExpressiveOptionChip
import com.anu.launcher.core.ui.SettingSliderRow
import com.anu.launcher.ui.theme.PillShape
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.updateModeHomeTextColorMode
import com.anu.launcher.data.updateModeHomeTextOpacity
import com.anu.launcher.data.updateModeHomeTextShadowStrength
import com.anu.launcher.data.updateModePrimaryTextOpacity
import com.anu.launcher.data.updateModeSecondaryTextOpacity
import com.anu.launcher.data.updateSurfaceTextScalePercent
import com.anu.launcher.model.HomeTextColorMode
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.ThemeToneSlot
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import kotlin.math.roundToInt

@Composable
internal fun ThemeEditorKeyColorsTab(
    modeLabel: String,
    homePreviewPalette: LauncherPalette,
    overrides: ThemeColorOverrides,
    expandedRole: ThemeColorRole?,
    onToggleRole: (ThemeColorRole) -> Unit,
    onSetSlotTone: (ThemeToneSlot, Int?, Long) -> Unit,
    onSetRoleSeedHue: (ThemeColorRole, Int?, Long) -> Unit,
    onSetRoleSeedChroma: (ThemeColorRole, Int?, Long) -> Unit,
    onResetRoleSeed: (ThemeColorRole) -> Unit,
    onResetRole: (ThemeColorRole) -> Unit,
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
            text = "$modeLabel mode key tones (T0–T100) for Material 3 roles, containers & on* text",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.weight(1f)
        )
        if (!overrides.isEmpty) {
            TextButton(onClick = onClearAllKeyColors) {
                Text("Reset", color = palette.danger, style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    ThemeColorRole.entries.forEach { role ->
        key(role) {
        val roleSlots = remember(role) { ThemeToneSlot.forKeyRole(role) }
        val roleOverrideCount = overrides.countForRole(role)
        val isExpanded = expandedRole == role
        val cardShape = MaterialTheme.shapes.medium
        var selectedSlot by rememberSaveable(role.storageKey) { mutableStateOf(roleSlots.first()) }
        val primaryPreviewColor = liveColorForSlot(homePreviewPalette, roleSlots.first()).copy(alpha = 1f)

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
                        .background(primaryPreviewColor)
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
                        if (roleOverrideCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(PillShape)
                                    .background(palette.primaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "$roleOverrideCount tuned",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Text(
                        text = role.subtitle,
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
                    roleSlots.forEach { slot ->
                        val col = liveColorForSlot(homePreviewPalette, slot).copy(alpha = 1f)
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(0.5.dp, palette.borderStrong, CircleShape)
                        )
                    }
                }
                if (roleOverrideCount > 0) {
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
                val activeSlot = if (selectedSlot in roleSlots) selectedSlot else roleSlots.first()
                val slotCustomTone = overrides.toneFor(activeSlot)
                val liveSlotColor = liveColorForSlot(homePreviewPalette, activeSlot)
                val effectiveTone = slotCustomTone ?: approxToneOf(liveSlotColor)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = palette.divider)

                    if (role.supportsSeedTuning) {
                        RoleSeedHueChromaEditor(
                            role = role,
                            seedAdjustment = overrides.seedFor(role),
                            liveSeedColor = homePreviewPalette.keySeedFor(role),
                            onSetHue = { hueDeg, debounceMs ->
                                onSetRoleSeedHue(role, hueDeg, debounceMs)
                            },
                            onSetChroma = { chromaPct, debounceMs ->
                                onSetRoleSeedChroma(role, chromaPct, debounceMs)
                            },
                            onResetSeed = { onResetRoleSeed(role) }
                        )
                        HorizontalDivider(color = palette.divider)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        roleSlots.forEach { slot ->
                            val customT = overrides.toneFor(slot)
                            val label = if (customT != null) "${slot.shortLabel} (T$customT)" else slot.shortLabel
                            ExpressiveOptionChip(
                                label = label,
                                selected = activeSlot == slot,
                                onClick = { selectedSlot = slot },
                                horizontalPadding = 10.dp,
                                verticalPadding = 6.dp,
                                compactText = true
                            )
                        }
                    }

                    TonalPaletteStripAndSlider(
                        homePreviewPalette = homePreviewPalette,
                        keyRole = role,
                        title = activeSlot.label,
                        selectedTone = slotCustomTone,
                        fallbackTone = effectiveTone,
                        onSelectTone = { nextTone, debounceMs ->
                            onSetSlotTone(activeSlot, nextTone, debounceMs)
                        }
                    )
                }
            }
        }
        }
    }
}


@Composable
internal fun ThemeEditorTextTab(
    modeLabel: String,
    editingDark: Boolean,
    editingPreviewPalette: LauncherPalette,
    modePrimaryTextOpacity: Int?,
    modeSecondaryTextOpacity: Int?,
    modeHomeTextOpacity: Int?,
    modeHomeTextColorMode: HomeTextColorMode,
    modeHomeTextShadowStrength: Int?,
    stateHolder: LauncherStateHolder,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    onRecordUndo: (String?) -> Unit,
    onShowToast: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = stateHolder.state.settings
    val cardShape = MaterialTheme.shapes.medium

    // Per-mode text opacities card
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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$modeLabel mode text opacity",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            if (
                modePrimaryTextOpacity != null ||
                modeSecondaryTextOpacity != null ||
                modeHomeTextOpacity != null ||
                modeHomeTextColorMode != HomeTextColorMode.AUTO ||
                modeHomeTextShadowStrength != null
            ) {
                TextButton(
                    onClick = {
                        onRecordUndo(null)
                        stateHolder.updateSettings {
                            val resetMode: (ThemeModeAdjustments) -> ThemeModeAdjustments = { adj ->
                                adj.copy(
                                    primaryTextOpacityPercent = null,
                                    secondaryTextOpacityPercent = null,
                                    homeTextOpacityPercent = null,
                                    homeTextColorMode = HomeTextColorMode.AUTO,
                                    homeTextShadowStrengthPercent = null
                                )
                            }
                            if (editingDark) {
                                copy(darkThemeAdjustments = resetMode(darkThemeAdjustments))
                            } else {
                                copy(lightThemeAdjustments = resetMode(lightThemeAdjustments))
                            }
                        }
                        onShowToast("$modeLabel text & wallpaper ink reset")
                    }
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }

        OptionalOpacitySliderRow(
            title = "Primary text opacity",
            subtitle = if (modePrimaryTextOpacity == null) "Auto (100%)" else "Titles, labels & main text in $modeLabel mode",
            opacityPercent = modePrimaryTextOpacity,
            fallbackPercent = (editingPreviewPalette.textPrimary.alpha * 100f).roundToInt().coerceIn(10, 100),
            minPercent = ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            onChange = { nextPct, debounceMs ->
                onRecordUndo(if (debounceMs > 0L) "mPriOp:$editingDark" else null)
                stateHolder.updateModePrimaryTextOpacity(editingDark, nextPct, debounceSaveMs = debounceMs)
            }
        )

        OptionalOpacitySliderRow(
            title = "Secondary & muted text opacity",
            subtitle = if (modeSecondaryTextOpacity == null) {
                "Auto (100%)"
            } else {
                "Subtitles, timestamps & hints in $modeLabel mode"
            },
            opacityPercent = modeSecondaryTextOpacity,
            fallbackPercent = (editingPreviewPalette.textSecondary.alpha * 100f).roundToInt().coerceIn(10, 100),
            minPercent = ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            onChange = { nextPct, debounceMs ->
                onRecordUndo(if (debounceMs > 0L) "mSecOp:$editingDark" else null)
                stateHolder.updateModeSecondaryTextOpacity(editingDark, nextPct, debounceSaveMs = debounceMs)
            }
        )

        OptionalOpacitySliderRow(
            title = "Home wallpaper text opacity",
            subtitle = if (modeHomeTextOpacity == null) "Auto (100%)" else "Icon labels & hints over Home wallpaper ($modeLabel)",
            opacityPercent = modeHomeTextOpacity,
            fallbackPercent = (editingPreviewPalette.homeTextPrimary.alpha * 100f).roundToInt().coerceIn(10, 100),
            minPercent = ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            onChange = { nextPct, debounceMs ->
                onRecordUndo(if (debounceMs > 0L) "mHomeOp:$editingDark" else null)
                stateHolder.updateModeHomeTextOpacity(editingDark, nextPct, debounceSaveMs = debounceMs)
            }
        )

        HorizontalDivider(color = palette.divider)

        Text(
            text = "Home wallpaper text color",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = when (modeHomeTextColorMode) {
                HomeTextColorMode.AUTO -> "Auto-switches between white & dark ink from wallpaper brightness"
                HomeTextColorMode.LIGHT -> "Forces crisp white icon labels & system bar icons on Home"
                HomeTextColorMode.DARK -> "Forces dark ink icon labels & system bar icons on Home"
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
        ExpressiveConnectedButtonGroup(
            options = HomeTextColorMode.entries,
            selected = modeHomeTextColorMode,
            labelOf = { it.label },
            onSelect = { nextMode ->
                if (nextMode != modeHomeTextColorMode) {
                    onRecordUndo(null)
                    stateHolder.updateModeHomeTextColorMode(editingDark, nextMode)
                }
            }
        )

        val fallbackShadowPct = (editingPreviewPalette.homeTextShadow.alpha * 100f).roundToInt().coerceIn(0, 100)
        OptionalOpacitySliderRow(
            title = "Home text shadow strength",
            subtitle = when {
                modeHomeTextShadowStrength == null -> "Auto (~$fallbackShadowPct%)"
                modeHomeTextShadowStrength == 0 -> "Shadow disabled (0%)"
                else -> "Drop shadow contrast behind Home icon labels ($modeLabel)"
            },
            opacityPercent = modeHomeTextShadowStrength,
            fallbackPercent = fallbackShadowPct,
            minPercent = ThemeAppearanceConfig.MIN_HOME_TEXT_SHADOW_PERCENT,
            stepPercent = ThemeAppearanceConfig.HOME_TEXT_SHADOW_STEP_PERCENT,
            onChange = { nextPct, debounceMs ->
                onRecordUndo(if (debounceMs > 0L) "mHomeSh:$editingDark" else null)
                stateHolder.updateModeHomeTextShadowStrength(editingDark, nextPct, debounceSaveMs = debounceMs)
            }
        )
    }

    // Shared global typography controls card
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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Global text & font (shared)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            if (
                settings.themeTextScalePercent != ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT ||
                settings.themeFontStyle != ThemeFontStyleOption.SYSTEM ||
                settings.iconLabelSizeSp != IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP
            ) {
                TextButton(
                    onClick = {
                        onRecordUndo(null)
                        stateHolder.updateSettings {
                            copy(
                                themeTextScalePercent = ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT,
                                themeFontStyle = ThemeFontStyleOption.SYSTEM,
                                iconLabelSizeSp = IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP
                            )
                        }
                        onShowToast("Global text settings reset")
                    }
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                }
            }
        }

        SettingSliderRow(
            title = "Global text size",
            subtitle = "Master text scale across launcher widgets, drawer, folders, menus & dialogs",
            value = settings.themeTextScalePercent,
            min = ThemeAppearanceConfig.MIN_TEXT_SCALE_PERCENT,
            max = ThemeAppearanceConfig.MAX_TEXT_SCALE_PERCENT,
            step = ThemeAppearanceConfig.TEXT_SCALE_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { next ->
                onRecordUndo("globalTextScale")
                stateHolder.updateClampedInt(
                    next,
                    ThemeAppearanceConfig.MIN_TEXT_SCALE_PERCENT,
                    ThemeAppearanceConfig.MAX_TEXT_SCALE_PERCENT,
                    LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS
                ) { copy(themeTextScalePercent = it) }
            }
        )

        SettingSliderRow(
            title = "Icon label size",
            subtitle = "App, folder, shortcut & contact labels on Home, Drawer & Folders",
            value = settings.iconLabelSizeSp,
            min = IconAppearanceConfig.MIN_LABEL_SIZE_SP,
            max = IconAppearanceConfig.MAX_LABEL_SIZE_SP,
            step = IconAppearanceConfig.LABEL_SIZE_STEP_SP,
            valueSuffix = "sp",
            onValueChange = { next ->
                onRecordUndo("iconLabelSize")
                stateHolder.updateClampedInt(
                    next,
                    IconAppearanceConfig.MIN_LABEL_SIZE_SP,
                    IconAppearanceConfig.MAX_LABEL_SIZE_SP,
                    LauncherStateHolder.SLIDER_SAVE_DEBOUNCE_MS
                ) { copy(iconLabelSizeSp = it) }
            }
        )

        Text(
            text = "Font style",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        ThemeFontStylePickerRow(
            selectedFontStyle = settings.themeFontStyle,
            onSelectFontStyle = {
                onRecordUndo(null)
                stateHolder.updateSettings { copy(themeFontStyle = it) }
            }
        )
    }

    // Per-surface text size cards (shared)
    Text(
        text = "Per-surface text size (shared)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = palette.primary,
        modifier = Modifier.padding(top = 4.dp)
    )
    Text(
        text = "Fine-tune text size independently for any launcher surface (shared across Light & Dark)",
        style = MaterialTheme.typography.bodySmall,
        color = palette.textMuted
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, cardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LauncherSurfaceTarget.entries.forEachIndexed { idx, target ->
            key(target) {
            if (idx > 0) {
                HorizontalDivider(color = palette.divider)
            }
            val currentPct = surfaceOverrides.forTarget(target).textScalePercent
            SurfaceTextSizeSliderRow(
                title = target.label,
                subtitle = if (currentPct == null) "Auto (100%)" else "Custom scale",
                scalePercent = currentPct,
                onChange = { nextPct, debounceMs ->
                    onRecordUndo(if (debounceMs > 0L) "sScale:${target.storageKey}" else null)
                    stateHolder.updateSurfaceTextScalePercent(target, nextPct, debounceSaveMs = debounceMs)
                }
            )
            }
        }
    }
}
