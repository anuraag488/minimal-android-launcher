package com.anu.launcher.feature.themeeditor
import com.anu.launcher.core.ui.ExpressiveOptionChip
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
import com.anu.launcher.model.KeyColorToneRef
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.resolveKeyColorTone
import com.anu.launcher.ui.theme.withSurfaceOverride
import kotlin.math.roundToInt

@Composable
internal fun ThemeEditorSurfacesTab(
    modeLabel: String,
    isFrostedGlass: Boolean,
    modeSurfaceOpacityOverride: Int?,
    resolvedModeSurfaceOpacity: Int,
    globalCornerRadiusDp: Int,
    homePreviewPalette: LauncherPalette,
    surfaceOverrides: LauncherSurfaceColorOverrides,
    expandedSurface: LauncherSurfaceTarget?,
    onToggleSurface: (LauncherSurfaceTarget) -> Unit,
    onSetModeSurfaceOpacity: (Int?, Long) -> Unit,
    onSetSurfaceBg: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceText: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceSecondaryText: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceAccentText: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceBorder: (LauncherSurfaceTarget, KeyColorToneRef?, Long) -> Unit,
    onSetSurfaceTextScale: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceCornerRadius: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceBgOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceTextOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceSecondaryTextOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceAccentTextOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onSetSurfaceBorderOpacity: (LauncherSurfaceTarget, Int?, Long) -> Unit,
    onCopySurfaceStyle: (LauncherSurfaceTarget) -> Unit,
    onResetSurface: (LauncherSurfaceTarget) -> Unit,
    onClearAllSurfaces: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val transitions = LocalLauncherTransitions.current
    val cardShape = MaterialTheme.shapes.medium

    // Mode-specific global surface opacity card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.borderSubtle, cardShape)
            .padding(12.dp)
    ) {
        OptionalOpacitySliderRow(
            title = if (isFrostedGlass) "$modeLabel glass frost density" else "$modeLabel base surface opacity",
            subtitle = if (modeSurfaceOpacityOverride == null) {
                "Auto ($resolvedModeSurfaceOpacity% default across all $modeLabel surfaces)"
            } else {
                "Custom global opacity for $modeLabel mode (0% = clear, 100% = solid)"
            },
            opacityPercent = modeSurfaceOpacityOverride,
            fallbackPercent = resolvedModeSurfaceOpacity,
            minPercent = ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            onChange = onSetModeSurfaceOpacity
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$modeLabel mode per-surface colors & opacities (tap preview tiles to jump)",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.weight(1f)
        )
        if (surfaceOverrides.colorAndOpacityOverrideCount > 0) {
            TextButton(onClick = onClearAllSurfaces) {
                Text("Reset", color = palette.danger, style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    LauncherSurfaceTarget.entries.forEach { target ->
        key(target) {
        val ov: SurfaceColorOverride = surfaceOverrides.forTarget(target)
        val liveSurfacePal = remember(homePreviewPalette, target, ov) {
            homePreviewPalette.withSurfaceOverride(target, ov)
        }
        val liveBgRaw = liveBackgroundForSurface(liveSurfacePal, target)
        val liveBg = liveBgRaw.copy(alpha = 1f)
        val liveTxtRaw = liveSurfacePal.textPrimary
        val liveTxt = liveTxtRaw.copy(alpha = 1f)
        val liveSecTxtRaw = liveSurfacePal.textSecondary
        val liveSecTxt = liveSecTxtRaw.copy(alpha = 1f)
        val liveAccTxtRaw = liveSurfacePal.primary
        val liveAccTxt = liveAccTxtRaw.copy(alpha = 1f)
        val liveBorderRaw = if (liveSurfacePal.isTransparentTheme) liveSurfacePal.glassRimTop else liveSurfacePal.borderSubtle
        val liveBorder = liveBorderRaw.copy(alpha = 1f)
        val isExpanded = expandedSurface == target
        val availableChannels = remember(target) {
            buildList {
                add(SurfaceChannelTab.BACKGROUND)
                add(SurfaceChannelTab.PRIMARY_TEXT)
                if (target.supportsSecondaryText) add(SurfaceChannelTab.SECONDARY_TEXT)
                if (target.supportsAccentText) add(SurfaceChannelTab.ACCENT_TEXT)
                add(SurfaceChannelTab.BORDER)
            }
        }
        var channel by rememberSaveable(target.storageKey) { mutableStateOf(SurfaceChannelTab.BACKGROUND) }
        val activeChannel = if (channel in availableChannels) channel else SurfaceChannelTab.BACKGROUND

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
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(palette.cardSurfaceElevated)
                        .background(liveBgRaw)
                        .border(1.5.dp, palette.borderStrong, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Aa",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = liveTxtRaw
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = target.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    val summaryLine = remember(ov, target) {
                        buildList {
                        when {
                            ov.background != null && ov.backgroundOpacityPercent != null ->
                                add("BG ${ov.background.keyRole.shortLabel} T${ov.background.tone} ${ov.backgroundOpacityPercent}%")
                            ov.background != null ->
                                add("BG ${ov.background.keyRole.shortLabel} T${ov.background.tone}")
                            ov.backgroundOpacityPercent != null ->
                                add("BG ${ov.backgroundOpacityPercent}%")
                        }
                        when {
                            ov.text != null && ov.textOpacityPercent != null ->
                                add("Pri ${ov.text.keyRole.shortLabel} T${ov.text.tone} ${ov.textOpacityPercent}%")
                            ov.text != null ->
                                add("Pri ${ov.text.keyRole.shortLabel} T${ov.text.tone}")
                            ov.textOpacityPercent != null ->
                                add("Pri ${ov.textOpacityPercent}%")
                        }
                        when {
                            ov.secondaryText != null && ov.secondaryTextOpacityPercent != null ->
                                add("Sec ${ov.secondaryText.keyRole.shortLabel} T${ov.secondaryText.tone} ${ov.secondaryTextOpacityPercent}%")
                            ov.secondaryText != null ->
                                add("Sec ${ov.secondaryText.keyRole.shortLabel} T${ov.secondaryText.tone}")
                            ov.secondaryTextOpacityPercent != null ->
                                add("Sec ${ov.secondaryTextOpacityPercent}%")
                        }
                        when {
                            ov.accentText != null && ov.accentTextOpacityPercent != null ->
                                add("Acc ${ov.accentText.keyRole.shortLabel} T${ov.accentText.tone} ${ov.accentTextOpacityPercent}%")
                            ov.accentText != null ->
                                add("Acc ${ov.accentText.keyRole.shortLabel} T${ov.accentText.tone}")
                            ov.accentTextOpacityPercent != null ->
                                add("Acc ${ov.accentTextOpacityPercent}%")
                        }
                        when {
                            ov.border != null && ov.borderOpacityPercent != null ->
                                add("Bdr ${ov.border.keyRole.shortLabel} T${ov.border.tone} ${ov.borderOpacityPercent}%")
                            ov.border != null ->
                                add("Bdr ${ov.border.keyRole.shortLabel} T${ov.border.tone}")
                            ov.borderOpacityPercent != null ->
                                add("Bdr ${ov.borderOpacityPercent}%")
                        }
                        ov.cornerRadiusDp?.let { add("${it}dp") }
                        ov.textScalePercent?.let { add("Size $it%") }
                        }.joinToString(" • ").ifEmpty { "Auto (${target.subtitle})" }
                    }
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ov.isEmpty) palette.textMuted else palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    if (target.supportsSecondaryText) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(liveSecTxt)
                                .border(0.5.dp, palette.borderStrong, CircleShape)
                        )
                    }
                    if (target.supportsAccentText) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(liveAccTxt)
                                .border(0.5.dp, palette.borderStrong, CircleShape)
                        )
                    }
                }
                if (ov.colorAndOpacityOverrideCount > 0 || isExpanded) {
                    IconButton(onClick = { onCopySurfaceStyle(target) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_copy),
                            contentDescription = "Copy ${target.label} style to other surfaces",
                            tint = palette.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                if (ov.colorAndOpacityOverrideCount > 0) {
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
                val activeRef = when (activeChannel) {
                    SurfaceChannelTab.BACKGROUND -> ov.background
                    SurfaceChannelTab.PRIMARY_TEXT -> ov.text
                    SurfaceChannelTab.SECONDARY_TEXT -> ov.secondaryText
                    SurfaceChannelTab.ACCENT_TEXT -> ov.accentText
                    SurfaceChannelTab.BORDER -> ov.border
                }
                val defaultTone = when (activeChannel) {
                    SurfaceChannelTab.BACKGROUND -> approxToneOf(liveBg)
                    SurfaceChannelTab.PRIMARY_TEXT -> approxToneOf(liveTxt)
                    SurfaceChannelTab.SECONDARY_TEXT -> approxToneOf(liveSecTxt)
                    SurfaceChannelTab.ACCENT_TEXT -> approxToneOf(liveAccTxt)
                    SurfaceChannelTab.BORDER -> approxToneOf(liveBorder)
                }
                val defaultRole = when (activeChannel) {
                    SurfaceChannelTab.BACKGROUND, SurfaceChannelTab.PRIMARY_TEXT -> ThemeColorRole.NEUTRAL
                    SurfaceChannelTab.SECONDARY_TEXT, SurfaceChannelTab.BORDER -> ThemeColorRole.NEUTRAL_VARIANT
                    SurfaceChannelTab.ACCENT_TEXT -> ThemeColorRole.PRIMARY
                }
                val activeRole = activeRef?.keyRole ?: defaultRole

                fun applyChannelRef(nextRef: KeyColorToneRef?, debounceMs: Long) {
                    when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> onSetSurfaceBg(target, nextRef, debounceMs)
                        SurfaceChannelTab.PRIMARY_TEXT -> onSetSurfaceText(target, nextRef, debounceMs)
                        SurfaceChannelTab.SECONDARY_TEXT -> onSetSurfaceSecondaryText(target, nextRef, debounceMs)
                        SurfaceChannelTab.ACCENT_TEXT -> onSetSurfaceAccentText(target, nextRef, debounceMs)
                        SurfaceChannelTab.BORDER -> onSetSurfaceBorder(target, nextRef, debounceMs)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = palette.divider)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableChannels.forEach { ch ->
                            ExpressiveOptionChip(
                                label = ch.label,
                                selected = activeChannel == ch,
                                onClick = { channel = ch },
                                horizontalPadding = 11.dp,
                                verticalPadding = 7.dp,
                                compactText = true
                            )
                        }
                    }

                    Text(
                        text = when (activeChannel) {
                            SurfaceChannelTab.BACKGROUND -> "$modeLabel surface background palette"
                            SurfaceChannelTab.PRIMARY_TEXT -> "$modeLabel primary text & titles palette"
                            SurfaceChannelTab.SECONDARY_TEXT -> "$modeLabel secondary, body & muted text palette"
                            SurfaceChannelTab.ACCENT_TEXT -> "$modeLabel accent text, headers & icons palette"
                            SurfaceChannelTab.BORDER -> "$modeLabel surface border & glass rim palette"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = palette.textSecondary
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpressiveOptionChip(
                            label = "Auto",
                            selected = activeRef == null,
                            onClick = { applyChannelRef(null, 0L) },
                            horizontalPadding = 10.dp,
                            verticalPadding = 6.dp,
                            compactText = true
                        )
                        ThemeColorRole.entries.forEach { role ->
                            val isSelected = activeRef?.keyRole == role
                            val swatchTone = if (homePreviewPalette.isDark) 70 else 45
                            val seedSwatch = remember(homePreviewPalette.keySeedFor(role), role, swatchTone) {
                                homePreviewPalette.resolveKeyColorTone(role, swatchTone)
                            }
                            val chipShape = MaterialTheme.shapes.small
                            Row(
                                modifier = Modifier
                                    .clip(chipShape)
                                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) palette.primary else palette.borderSubtle,
                                        shape = chipShape
                                    )
                                    .clickable {
                                        val nextRef = KeyColorToneRef(
                                            keyRole = role,
                                            tone = activeRef?.tone ?: defaultTone
                                        )
                                        applyChannelRef(nextRef, 0L)
                                    }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(seedSwatch)
                                        .border(0.75.dp, palette.borderStrong, CircleShape)
                                )
                                Text(
                                    text = role.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary
                                )
                            }
                        }
                    }

                    TonalPaletteStripAndSlider(
                        homePreviewPalette = homePreviewPalette,
                        keyRole = activeRole,
                        title = if (activeRef != null) {
                            "${activeRef.keyRole.label} tone"
                        } else {
                            "Pick a tone (${activeRole.label})"
                        },
                        selectedTone = activeRef?.tone,
                        fallbackTone = defaultTone,
                        onSelectTone = { nextTone, debounceMs ->
                            val nextRef = nextTone?.let { KeyColorToneRef(keyRole = activeRole, tone = it) }
                            applyChannelRef(nextRef, debounceMs)
                        }
                    )

                    // Live WCAG Contrast Meter + One-Tap Fix on text channels
                    if (activeChannel != SurfaceChannelTab.BACKGROUND && activeChannel != SurfaceChannelTab.BORDER) {
                        val backdropBase = homePreviewPalette.dialogSurface.copy(alpha = 1f)
                        val effectiveBg = ColorMath.compositeOver(liveBgRaw, backdropBase)
                        val activeFgRaw = when (activeChannel) {
                            SurfaceChannelTab.PRIMARY_TEXT -> liveTxtRaw
                            SurfaceChannelTab.SECONDARY_TEXT -> liveSecTxtRaw
                            SurfaceChannelTab.ACCENT_TEXT -> liveAccTxtRaw
                            SurfaceChannelTab.BACKGROUND, SurfaceChannelTab.BORDER -> liveTxtRaw
                        }
                        val minTargetRatio = if (activeChannel == SurfaceChannelTab.SECONDARY_TEXT) 3.5f else 4.5f
                        val compositedFg = ColorMath.compositeOver(activeFgRaw, effectiveBg)
                        val contrast = ColorMath.contrastRatio(compositedFg, effectiveBg)
                        SurfaceContrastMeterRow(
                            contrastRatio = contrast,
                            minTargetRatio = minTargetRatio,
                            bgSample = effectiveBg,
                            fgSample = compositedFg,
                            onFixContrast = {
                                val fixedTone = findBestLegibleTone(
                                    palette = homePreviewPalette,
                                    role = activeRole,
                                    effectiveBgOpaque = effectiveBg,
                                    currentTone = activeRef?.tone ?: defaultTone,
                                    textAlpha = activeFgRaw.alpha,
                                    targetRatio = minTargetRatio
                                )
                                applyChannelRef(KeyColorToneRef(keyRole = activeRole, tone = fixedTone), 0L)
                            }
                        )
                    }

                    val channelOpacity = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> ov.backgroundOpacityPercent
                        SurfaceChannelTab.PRIMARY_TEXT -> ov.textOpacityPercent
                        SurfaceChannelTab.SECONDARY_TEXT -> ov.secondaryTextOpacityPercent
                        SurfaceChannelTab.ACCENT_TEXT -> ov.accentTextOpacityPercent
                        SurfaceChannelTab.BORDER -> ov.borderOpacityPercent
                    }
                    val liveChannelAlphaPct = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> (liveBgRaw.alpha * 100f).roundToInt().coerceIn(0, 100)
                        SurfaceChannelTab.PRIMARY_TEXT -> (liveTxtRaw.alpha * 100f).roundToInt().coerceIn(10, 100)
                        SurfaceChannelTab.SECONDARY_TEXT -> (liveSecTxtRaw.alpha * 100f).roundToInt().coerceIn(10, 100)
                        SurfaceChannelTab.ACCENT_TEXT -> (liveAccTxtRaw.alpha * 100f).roundToInt().coerceIn(10, 100)
                        SurfaceChannelTab.BORDER -> (liveBorderRaw.alpha * 100f).roundToInt().coerceIn(0, 100)
                    }
                    val opacityMin = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> ThemeAppearanceConfig.MIN_SURFACE_OVERRIDE_OPACITY_PERCENT
                        SurfaceChannelTab.BORDER -> ThemeAppearanceConfig.MIN_BORDER_OPACITY_PERCENT
                        else -> ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT
                    }
                    val opacityTitle = when (activeChannel) {
                        SurfaceChannelTab.BACKGROUND -> "$modeLabel background opacity"
                        SurfaceChannelTab.PRIMARY_TEXT -> "$modeLabel primary text opacity"
                        SurfaceChannelTab.SECONDARY_TEXT -> "$modeLabel secondary & muted text opacity"
                        SurfaceChannelTab.ACCENT_TEXT -> "$modeLabel accent text & icon opacity"
                        SurfaceChannelTab.BORDER -> "$modeLabel border & rim opacity"
                    }
                    val opacitySubtitle = when {
                        channelOpacity == null -> "Auto (~$liveChannelAlphaPct%)"
                        activeChannel == SurfaceChannelTab.BACKGROUND && channelOpacity == 0 -> "Completely transparent (0%)"
                        activeChannel == SurfaceChannelTab.BORDER && channelOpacity == 0 -> "Border hidden (0%)"
                        else -> "Custom opacity for ${target.label} ($modeLabel)"
                    }
                    OptionalOpacitySliderRow(
                        title = opacityTitle,
                        subtitle = opacitySubtitle,
                        opacityPercent = channelOpacity,
                        fallbackPercent = liveChannelAlphaPct,
                        minPercent = opacityMin,
                        onChange = { nextPct, debounceMs ->
                            when (activeChannel) {
                                SurfaceChannelTab.BACKGROUND -> onSetSurfaceBgOpacity(target, nextPct, debounceMs)
                                SurfaceChannelTab.PRIMARY_TEXT -> onSetSurfaceTextOpacity(target, nextPct, debounceMs)
                                SurfaceChannelTab.SECONDARY_TEXT -> onSetSurfaceSecondaryTextOpacity(target, nextPct, debounceMs)
                                SurfaceChannelTab.ACCENT_TEXT -> onSetSurfaceAccentTextOpacity(target, nextPct, debounceMs)
                                SurfaceChannelTab.BORDER -> onSetSurfaceBorderOpacity(target, nextPct, debounceMs)
                            }
                        }
                    )

                    HorizontalDivider(color = palette.divider)

                    SurfaceCornerRadiusSliderRow(
                        title = "Corner radius (shared)",
                        subtitle = if (ov.cornerRadiusDp == null) {
                            "Following global corner radius (${globalCornerRadiusDp}dp)"
                        } else if (ov.cornerRadiusDp == 0) {
                            "Sharp corners (0dp)"
                        } else {
                            "Custom corner roundness for ${target.label}"
                        },
                        cornerRadiusDp = ov.cornerRadiusDp,
                        fallbackRadiusDp = globalCornerRadiusDp,
                        onChange = { nextDp, debounceMs ->
                            onSetSurfaceCornerRadius(target, nextDp, debounceMs)
                        }
                    )

                    SurfaceTextSizeSliderRow(
                        title = "Surface text size (shared)",
                        subtitle = if (ov.textScalePercent == null) {
                            "Following global text size (100%)"
                        } else {
                            "Custom text size override for ${target.label}"
                        },
                        scalePercent = ov.textScalePercent,
                        onChange = { nextPct, debounceMs ->
                            onSetSurfaceTextScale(target, nextPct, debounceMs)
                        }
                    )

                    HorizontalDivider(color = palette.divider)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .background(palette.primaryContainer.copy(alpha = 0.55f))
                            .clickable { onCopySurfaceStyle(target) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_copy),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Copy ${target.label} style to other surfaces…",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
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

