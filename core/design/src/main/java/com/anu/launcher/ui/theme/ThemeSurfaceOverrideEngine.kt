package com.anu.launcher.ui.theme
import android.util.LruCache
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeRoleSeedAdjustment
import com.anu.launcher.model.ThemeToneSlot
import com.materialkolor.ktx.from
import com.materialkolor.ktx.toneColor
import com.materialkolor.palettes.TonalPalette

private val tonalPaletteCacheLock = Any()
private val tonalPaletteCache = LruCache<Int, TonalPalette>(32)

internal data class TunedColorSchemeResult(
    val scheme: ColorScheme,
    val primarySeed: Color,
    val secondarySeed: Color,
    val tertiarySeed: Color
)

fun resolveAdjustedRoleSeedColor(
    baseSeed: Color,
    adjustment: ThemeRoleSeedAdjustment
): Color {
    if (adjustment.isEmpty) return baseSeed
    val baseLch = ColorMath.toOklch(baseSeed.copy(alpha = 1f))
    val targetHue = (adjustment.hueDegrees?.toFloat() ?: baseLch.h).let { ((it % 360f) + 360f) % 360f }
    val chromaPct = (adjustment.chromaPercent ?: ThemeAppearanceConfig.DEFAULT_SEED_CHROMA_PERCENT)
        .coerceIn(ThemeAppearanceConfig.MIN_SEED_CHROMA_PERCENT, ThemeAppearanceConfig.MAX_SEED_CHROMA_PERCENT)
    if (chromaPct == 0) {
        return ColorMath.fromOklch(l = 0.55f, c = 0f, h = 0f)
    }
    val baseChroma = if (baseLch.c < 0.025f) 0.14f else baseLch.c
    val targetChroma = (baseChroma * (chromaPct / 100f)).coerceIn(0f, 0.32f)
    return ColorMath.fromOklch(l = 0.56f, c = targetChroma, h = targetHue)
}

internal fun applyRoleSeedAdjustmentsToColorScheme(
    scheme: ColorScheme,
    colorOverrides: ThemeColorOverrides,
    isDark: Boolean,
    contrast: ThemeContrastOption
): TunedColorSchemeResult {
    if (!colorOverrides.hasSeedAdjustments) {
        return TunedColorSchemeResult(
            scheme = scheme,
            primarySeed = scheme.primary,
            secondarySeed = scheme.secondary,
            tertiarySeed = scheme.tertiary
        )
    }

    data class RoleQuad(
        val seed: Color,
        val main: Color,
        val onMain: Color,
        val container: Color,
        val onContainer: Color
    )

    fun buildQuad(baseSeed: Color, adj: ThemeRoleSeedAdjustment): RoleQuad {
        val tunedSeed = resolveAdjustedRoleSeedColor(baseSeed, adj)
        val tp = cachedTonalPalette(tunedSeed)
        val (mainT, onMainT, contT, onContT) = when {
            isDark && contrast == ThemeContrastOption.HIGH -> listOf(92, 8, 42, 98)
            isDark && contrast == ThemeContrastOption.MEDIUM -> listOf(86, 14, 36, 94)
            isDark -> listOf(80, 20, 30, 90)
            contrast == ThemeContrastOption.HIGH -> listOf(26, 100, 80, 4)
            contrast == ThemeContrastOption.MEDIUM -> listOf(34, 100, 86, 8)
            else -> listOf(40, 100, 90, 10)
        }
        val minRatio = when (contrast) {
            ThemeContrastOption.HIGH -> 7.0f
            ThemeContrastOption.MEDIUM -> 5.6f
            ThemeContrastOption.STANDARD -> 4.5f
        }
        val main = tp.toneColor(mainT)
        val onMain = ColorMath.ensureContrast(
            foreground = tp.toneColor(onMainT),
            background = main,
            minRatio = minRatio,
            preferLighter = !isDark
        )
        val container = tp.toneColor(contT)
        val onContainer = ColorMath.ensureContrast(
            foreground = tp.toneColor(onContT),
            background = container,
            minRatio = minRatio,
            preferLighter = isDark
        )
        return RoleQuad(tunedSeed, main, onMain, container, onContainer)
    }

    var out = scheme
    var priSeed = scheme.primary
    var secSeed = scheme.secondary
    var terSeed = scheme.tertiary

    val priAdj = colorOverrides.seedFor(ThemeColorRole.PRIMARY)
    if (!priAdj.isEmpty) {
        val q = buildQuad(scheme.primary, priAdj)
        priSeed = q.seed
        out = out.copy(
            primary = q.main,
            onPrimary = q.onMain,
            primaryContainer = q.container,
            onPrimaryContainer = q.onContainer
        )
    }
    val secAdj = colorOverrides.seedFor(ThemeColorRole.SECONDARY)
    if (!secAdj.isEmpty) {
        val q = buildQuad(scheme.secondary, secAdj)
        secSeed = q.seed
        out = out.copy(
            secondary = q.main,
            onSecondary = q.onMain,
            secondaryContainer = q.container,
            onSecondaryContainer = q.onContainer
        )
    }
    val terAdj = colorOverrides.seedFor(ThemeColorRole.TERTIARY)
    if (!terAdj.isEmpty) {
        val q = buildQuad(scheme.tertiary, terAdj)
        terSeed = q.seed
        out = out.copy(
            tertiary = q.main,
            onTertiary = q.onMain,
            tertiaryContainer = q.container,
            onTertiaryContainer = q.onContainer
        )
    }
    return TunedColorSchemeResult(
        scheme = out,
        primarySeed = priSeed,
        secondarySeed = secSeed,
        tertiarySeed = terSeed
    )
}

private fun cachedTonalPalette(seed: Color): TonalPalette {
    val key = seed.toArgb() or (0xFF shl 24)
    synchronized(tonalPaletteCacheLock) {
        tonalPaletteCache.get(key)?.let { return it }
    }
    val created = TonalPalette.from(Color(key))
    synchronized(tonalPaletteCacheLock) {
        tonalPaletteCache.put(key, created)
    }
    return created
}

fun LauncherPalette.resolveKeyColorTone(role: ThemeColorRole, tone: Int): Color =
    cachedTonalPalette(keySeedFor(role)).toneColor(tone.coerceIn(0, 100))

internal fun applySlotToneOverridesToPalette(
    base: LauncherPalette,
    overrides: ThemeColorOverrides
): LauncherPalette {
    var out = base
    val tones = overrides.slotTones
    if (tones.isEmpty()) return out

    fun toneColorOf(role: ThemeColorRole, tone: Int): Color =
        out.resolveKeyColorTone(role, tone)

    tones[ThemeToneSlot.PRIMARY]?.let { t ->
        val c = toneColorOf(ThemeColorRole.PRIMARY, t)
        out = out.copy(
            primary = c,
            outgoingBubbleBorder = c.copy(alpha = out.outgoingBubbleBorder.alpha),
            pillBackground = if (!out.isTransparentTheme) c.copy(alpha = if (out.isDark) 0.22f else 0.14f) else out.pillBackground
        )
    }
    tones[ThemeToneSlot.ON_PRIMARY]?.let { t ->
        out = out.copy(onPrimary = toneColorOf(ThemeColorRole.PRIMARY, t))
    }
    tones[ThemeToneSlot.PRIMARY_CONTAINER]?.let { t ->
        val c = toneColorOf(ThemeColorRole.PRIMARY, t)
        out = out.copy(
            primaryContainer = c.copy(alpha = out.primaryContainer.alpha),
            outgoingBubbleSurface = c.copy(alpha = out.outgoingBubbleSurface.alpha)
        )
    }
    tones[ThemeToneSlot.ON_PRIMARY_CONTAINER]?.let { t ->
        out = out.copy(onPrimaryContainer = toneColorOf(ThemeColorRole.PRIMARY, t))
    }

    tones[ThemeToneSlot.SECONDARY]?.let { t ->
        out = out.copy(secondary = toneColorOf(ThemeColorRole.SECONDARY, t))
    }
    tones[ThemeToneSlot.ON_SECONDARY]?.let { t ->
        out = out.copy(onSecondary = toneColorOf(ThemeColorRole.SECONDARY, t))
    }
    tones[ThemeToneSlot.SECONDARY_CONTAINER]?.let { t ->
        val c = toneColorOf(ThemeColorRole.SECONDARY, t)
        out = out.copy(secondaryContainer = c.copy(alpha = out.secondaryContainer.alpha))
    }
    tones[ThemeToneSlot.ON_SECONDARY_CONTAINER]?.let { t ->
        out = out.copy(onSecondaryContainer = toneColorOf(ThemeColorRole.SECONDARY, t))
    }

    tones[ThemeToneSlot.TERTIARY]?.let { t ->
        out = out.copy(tertiary = toneColorOf(ThemeColorRole.TERTIARY, t))
    }
    tones[ThemeToneSlot.ON_TERTIARY]?.let { t ->
        out = out.copy(onTertiary = toneColorOf(ThemeColorRole.TERTIARY, t))
    }
    tones[ThemeToneSlot.TERTIARY_CONTAINER]?.let { t ->
        val c = toneColorOf(ThemeColorRole.TERTIARY, t)
        out = out.copy(tertiaryContainer = c.copy(alpha = out.tertiaryContainer.alpha))
    }
    tones[ThemeToneSlot.ON_TERTIARY_CONTAINER]?.let { t ->
        out = out.copy(onTertiaryContainer = toneColorOf(ThemeColorRole.TERTIARY, t))
    }

    tones[ThemeToneSlot.ERROR]?.let { t ->
        out = out.copy(danger = toneColorOf(ThemeColorRole.ERROR, t))
    }
    tones[ThemeToneSlot.ON_ERROR]?.let { t ->
        out = out.copy(onDanger = toneColorOf(ThemeColorRole.ERROR, t))
    }
    tones[ThemeToneSlot.ERROR_CONTAINER]?.let { t ->
        val c = toneColorOf(ThemeColorRole.ERROR, t)
        out = out.copy(errorContainer = c.copy(alpha = out.errorContainer.alpha))
    }
    tones[ThemeToneSlot.ON_ERROR_CONTAINER]?.let { t ->
        out = out.copy(onErrorContainer = toneColorOf(ThemeColorRole.ERROR, t))
    }

    tones[ThemeToneSlot.NEUTRAL_SURFACE]?.let { t ->
        val surf = toneColorOf(ThemeColorRole.NEUTRAL, t)
        val subtleTone = if (t < 50) (t + 5).coerceAtMost(100) else (t - 4).coerceAtLeast(0)
        val subtle = toneColorOf(ThemeColorRole.NEUTRAL, subtleTone)
        out = out.copy(
            drawerBackground = surf.copy(alpha = out.drawerBackground.alpha),
            dialogSurface = surf.copy(alpha = out.dialogSurface.alpha),
            cardSurface = if (out.isTransparentTheme) out.cardSurface else surf.copy(alpha = out.cardSurface.alpha),
            cardSurfaceSubtle = subtle.copy(alpha = out.cardSurfaceSubtle.alpha),
            folderIconSurface = surf.copy(alpha = out.folderIconSurface.alpha)
        )
    }
    tones[ThemeToneSlot.NEUTRAL_ELEVATED]?.let { t ->
        val elev = toneColorOf(ThemeColorRole.NEUTRAL, t)
        val mediaMix = ColorMath.mixOklab(elev, out.primary, if (out.isDark) 0.18f else 0.14f)
        out = out.copy(
            cardSurfaceElevated = elev.copy(alpha = out.cardSurfaceElevated.alpha),
            mediaRowSurface = mediaMix.copy(alpha = out.mediaRowSurface.alpha)
        )
    }
    tones[ThemeToneSlot.NEUTRAL_ON_SURFACE]?.let { t ->
        val txt = toneColorOf(ThemeColorRole.NEUTRAL, t).copy(alpha = 1f)
        val hintTone = if (t >= 50) (t - 26).coerceAtLeast(10) else (t + 28).coerceAtMost(90)
        out = out.copy(
            textPrimary = txt,
            textHint = toneColorOf(ThemeColorRole.NEUTRAL, hintTone).copy(alpha = 1f)
        )
    }

    tones[ThemeToneSlot.NEUTRAL_VARIANT_OUTLINE]?.let { t ->
        val line = toneColorOf(ThemeColorRole.NEUTRAL_VARIANT, t)
        out = out.copy(
            borderSubtle = line.copy(alpha = out.borderSubtle.alpha.coerceAtLeast(0.45f)),
            borderStrong = line.copy(alpha = out.borderStrong.alpha.coerceAtLeast(0.75f)),
            divider = line.copy(alpha = out.divider.alpha.coerceAtLeast(0.32f)),
            folderIconBorder = line.copy(alpha = out.folderIconBorder.alpha.coerceAtLeast(0.55f))
        )
    }
    tones[ThemeToneSlot.NEUTRAL_VARIANT_ON_SURFACE]?.let { t ->
        val sec = toneColorOf(ThemeColorRole.NEUTRAL_VARIANT, t).copy(alpha = 1f)
        val mutedTone = if (t >= 50) (t - 10).coerceAtLeast(10) else (t + 10).coerceAtMost(90)
        val hintTone = if (t >= 50) (t - 20).coerceAtLeast(10) else (t + 20).coerceAtMost(90)
        out = out.copy(
            textSecondary = sec,
            textMuted = toneColorOf(ThemeColorRole.NEUTRAL_VARIANT, mutedTone).copy(alpha = 1f),
            textHint = toneColorOf(ThemeColorRole.NEUTRAL_VARIANT, hintTone).copy(alpha = 1f)
        )
    }

    return out
}

/**
 * Applies a per-surface Key Color + Tone override to this [LauncherPalette] for a specific
 * launcher surface ([LauncherSurfaceTarget]) while preserving surface opacity/glass alpha and
 * ensuring readable ink when only background is customized.
 */
fun LauncherPalette.withSurfaceOverride(
    target: LauncherSurfaceTarget,
    override: SurfaceColorOverride
): LauncherPalette {
    if (override.isEmpty) return this
    var out = this
    override.background?.let { bgRef ->
        val bg = resolveKeyColorTone(bgRef.keyRole, bgRef.tone)
        val bgIsDark = bgRef.tone < 50
        val subtleTone = if (bgIsDark) (bgRef.tone + 5).coerceAtMost(100) else (bgRef.tone - 4).coerceAtLeast(0)
        val elevTone = if (bgIsDark) (bgRef.tone + 9).coerceAtMost(100) else (bgRef.tone + 4).coerceAtMost(100)
        val subtleRgb = resolveKeyColorTone(bgRef.keyRole, subtleTone)
        val elevRgb = resolveKeyColorTone(bgRef.keyRole, elevTone)
        val mediaRgb = ColorMath.mixOklab(elevRgb, out.primary, if (bgIsDark) 0.20f else 0.14f)
        val glassCardAlpha = out.cardSurfaceSubtle.alpha
        out = when (target) {
            LauncherSurfaceTarget.APP_DRAWER -> out.copy(
                drawerBackground = bg.copy(alpha = out.drawerBackground.alpha),
                cardSurface = bg.copy(alpha = out.cardSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
            LauncherSurfaceTarget.DOCK -> out.copy(
                cardSurface = bg.copy(alpha = if (out.isTransparentTheme) glassCardAlpha else out.cardSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
            LauncherSurfaceTarget.FOLDER -> out.copy(
                dialogSurface = bg.copy(alpha = out.dialogSurface.alpha),
                folderIconSurface = bg.copy(alpha = out.folderIconSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
            LauncherSurfaceTarget.WEATHER_CALENDAR -> out.copy(
                cardSurface = bg.copy(alpha = if (out.isTransparentTheme) glassCardAlpha else out.cardSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
            LauncherSurfaceTarget.NOTIFICATIONS -> out.copy(
                cardSurface = bg.copy(alpha = if (out.isTransparentTheme) glassCardAlpha else out.cardSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha),
                mediaRowSurface = mediaRgb.copy(alpha = out.mediaRowSurface.alpha)
            )
            LauncherSurfaceTarget.ITEMS_WIDGET -> out.copy(
                cardSurface = bg.copy(alpha = if (out.isTransparentTheme) glassCardAlpha else out.cardSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
            LauncherSurfaceTarget.MENUS_AND_SHEETS,
            LauncherSurfaceTarget.AZ_PAD,
            LauncherSurfaceTarget.PAGES_OVERVIEW -> out.copy(
                dialogSurface = bg.copy(alpha = out.dialogSurface.alpha),
                cardSurfaceSubtle = subtleRgb.copy(alpha = out.cardSurfaceSubtle.alpha),
                cardSurfaceElevated = elevRgb.copy(alpha = out.cardSurfaceElevated.alpha)
            )
        }
        // Auto-protect ink & border legibility if user changed background without setting custom text tones
        if (override.text == null && ColorMath.contrastRatio(out.textPrimary, bg) < 4.5f) {
            val autoInk = ColorMath.ensureContrast(
                resolveKeyColorTone(bgRef.keyRole, if (bgIsDark) 92 else 10).copy(alpha = 1f),
                bg,
                minRatio = 7.0f,
                preferLighter = bgIsDark
            ).copy(alpha = 1f)
            val autoSec = ColorMath.ensureContrast(
                resolveKeyColorTone(bgRef.keyRole, if (bgIsDark) 82 else 24).copy(alpha = 1f),
                bg,
                minRatio = 5.2f,
                preferLighter = bgIsDark
            ).copy(alpha = 1f)
            val autoMuted = ColorMath.ensureContrast(
                resolveKeyColorTone(bgRef.keyRole, if (bgIsDark) 72 else 36).copy(alpha = 1f),
                bg,
                minRatio = 4.7f,
                preferLighter = bgIsDark
            ).copy(alpha = 1f)
            val autoHint = ColorMath.ensureContrast(
                resolveKeyColorTone(bgRef.keyRole, if (bgIsDark) 62 else 46).copy(alpha = 1f),
                bg,
                minRatio = 4.5f,
                preferLighter = bgIsDark
            ).copy(alpha = 1f)
            out = out.copy(
                textPrimary = autoInk.copy(alpha = out.textPrimary.alpha),
                textSecondary = if (override.secondaryText == null) autoSec.copy(alpha = out.textSecondary.alpha) else out.textSecondary,
                textMuted = if (override.secondaryText == null) autoMuted.copy(alpha = out.textMuted.alpha) else out.textMuted,
                textHint = if (override.secondaryText == null) autoHint.copy(alpha = out.textHint.alpha) else out.textHint,
                borderSubtle = autoInk.copy(alpha = if (bgIsDark) 0.22f else 0.16f),
                borderStrong = autoInk.copy(alpha = if (bgIsDark) 0.42f else 0.32f),
                divider = autoInk.copy(alpha = if (bgIsDark) 0.16f else 0.12f),
                folderIconBorder = autoInk.copy(alpha = if (bgIsDark) 0.30f else 0.24f)
            )
        }
        // Re-contrast accent & semantic roles when background polarity flips
        if (bgIsDark != out.isDark) {
            val rePrimary = if (override.accentText == null) {
                ColorMath.ensureContrast(out.primary.copy(alpha = 1f), bg, minRatio = 4.5f, preferLighter = bgIsDark)
            } else out.primary
            val reDanger = ColorMath.ensureContrast(out.danger.copy(alpha = 1f), bg, minRatio = 4.5f, preferLighter = bgIsDark)
            val reSuccess = ColorMath.ensureContrast(out.success.copy(alpha = 1f), bg, minRatio = 4.5f, preferLighter = bgIsDark)
            val reWarning = ColorMath.ensureContrast(out.warning.copy(alpha = 1f), bg, minRatio = 4.5f, preferLighter = bgIsDark)
            out = out.copy(
                primary = rePrimary,
                danger = reDanger,
                success = reSuccess,
                warning = reWarning
            )
        }
    }
    override.text?.let { txtRef ->
        val txt = resolveKeyColorTone(txtRef.keyRole, txtRef.tone).copy(alpha = out.textPrimary.alpha)
        out = if (override.secondaryText == null) {
            val lightInk = txtRef.tone >= 50
            val secTone = if (lightInk) (txtRef.tone - 10).coerceAtLeast(10) else (txtRef.tone + 12).coerceAtMost(90)
            val mutedTone = if (lightInk) (txtRef.tone - 20).coerceAtLeast(10) else (txtRef.tone + 24).coerceAtMost(90)
            val hintTone = if (lightInk) (txtRef.tone - 30).coerceAtLeast(10) else (txtRef.tone + 34).coerceAtMost(90)
            out.copy(
                textPrimary = txt,
                textSecondary = resolveKeyColorTone(txtRef.keyRole, secTone).copy(alpha = out.textSecondary.alpha),
                textMuted = resolveKeyColorTone(txtRef.keyRole, mutedTone).copy(alpha = out.textMuted.alpha),
                textHint = resolveKeyColorTone(txtRef.keyRole, hintTone).copy(alpha = out.textHint.alpha)
            )
        } else {
            out.copy(textPrimary = txt)
        }
    }
    override.secondaryText?.let { secRef ->
        val sec = resolveKeyColorTone(secRef.keyRole, secRef.tone).copy(alpha = out.textSecondary.alpha)
        val lightSec = secRef.tone >= 50
        val mutedTone = if (lightSec) (secRef.tone - 10).coerceAtLeast(10) else (secRef.tone + 10).coerceAtMost(90)
        val hintTone = if (lightSec) (secRef.tone - 20).coerceAtLeast(10) else (secRef.tone + 20).coerceAtMost(90)
        out = out.copy(
            textSecondary = sec,
            textMuted = resolveKeyColorTone(secRef.keyRole, mutedTone).copy(alpha = out.textMuted.alpha),
            textHint = resolveKeyColorTone(secRef.keyRole, hintTone).copy(alpha = out.textHint.alpha)
        )
    }
    override.accentText?.let { accRef ->
        val acc = resolveKeyColorTone(accRef.keyRole, accRef.tone)
        val onAcc = ColorMath.bestOnColor(acc)
        val pillBg = acc.copy(alpha = if (out.isDark) 0.22f else 0.14f)
        val containerBackdrop = ColorMath.compositeOver(
            out.primaryContainer,
            out.cardSurfaceElevated.copy(alpha = 1f)
        )
        val safeOnPrimaryContainer = ColorMath.ensureContrast(
            foreground = acc,
            background = containerBackdrop,
            minRatio = 4.5f,
            preferLighter = ColorMath.wcagLuminance(containerBackdrop) < 0.35f
        )
        out = when (target) {
            LauncherSurfaceTarget.WEATHER_CALENDAR,
            LauncherSurfaceTarget.FOLDER,
            LauncherSurfaceTarget.APP_DRAWER,
            LauncherSurfaceTarget.MENUS_AND_SHEETS,
            LauncherSurfaceTarget.PAGES_OVERVIEW -> out.copy(
                primary = acc,
                onPrimary = onAcc,
                secondary = acc,
                onSecondary = onAcc,
                tertiary = acc,
                onTertiary = onAcc,
                onPrimaryContainer = safeOnPrimaryContainer,
                pillBackground = pillBg
            )
            LauncherSurfaceTarget.NOTIFICATIONS -> out.copy(
                primary = acc,
                onPrimary = onAcc,
                onPrimaryContainer = safeOnPrimaryContainer,
                outgoingBubbleBorder = acc.copy(alpha = out.outgoingBubbleBorder.alpha),
                pillBackground = pillBg
            )
            LauncherSurfaceTarget.DOCK,
            LauncherSurfaceTarget.AZ_PAD -> out.copy(
                primary = acc,
                onPrimary = onAcc,
                onPrimaryContainer = safeOnPrimaryContainer,
                pillBackground = pillBg
            )
            LauncherSurfaceTarget.ITEMS_WIDGET -> out.copy(
                primary = acc,
                onPrimary = onAcc,
                pillBackground = pillBg
            )
        }
    }
    override.backgroundOpacityPercent?.let { pct ->
        val bgAlpha = pct.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_OVERRIDE_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_OVERRIDE_OPACITY_PERCENT
        ) / 100f
        fun scaledAlpha(ratio: Float): Float = when {
            bgAlpha <= 0.001f -> 0f
            bgAlpha >= 0.999f -> 1f
            else -> (bgAlpha * ratio).coerceIn(0f, 1f)
        }
        val baseCardRgb = if (out.cardSurface == Color.Transparent) out.cardSurfaceSubtle else out.cardSurface
        out = when (target) {
            LauncherSurfaceTarget.APP_DRAWER -> out.copy(
                drawerBackground = out.drawerBackground.copy(alpha = bgAlpha),
                cardSurface = baseCardRgb.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = scaledAlpha(0.88f)),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(0.95f))
            )
            LauncherSurfaceTarget.DOCK -> out.copy(
                cardSurface = baseCardRgb.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = bgAlpha),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(1.06f))
            )
            LauncherSurfaceTarget.FOLDER -> out.copy(
                dialogSurface = out.dialogSurface.copy(alpha = bgAlpha),
                folderIconSurface = out.folderIconSurface.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = scaledAlpha(0.88f)),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(0.95f))
            )
            LauncherSurfaceTarget.WEATHER_CALENDAR,
            LauncherSurfaceTarget.ITEMS_WIDGET -> out.copy(
                cardSurface = baseCardRgb.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = bgAlpha),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(1.06f))
            )
            LauncherSurfaceTarget.NOTIFICATIONS -> out.copy(
                cardSurface = baseCardRgb.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = bgAlpha),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(1.08f)),
                mediaRowSurface = out.mediaRowSurface.copy(alpha = scaledAlpha(1.12f))
            )
            LauncherSurfaceTarget.MENUS_AND_SHEETS,
            LauncherSurfaceTarget.AZ_PAD,
            LauncherSurfaceTarget.PAGES_OVERVIEW -> out.copy(
                dialogSurface = out.dialogSurface.copy(alpha = bgAlpha),
                cardSurfaceSubtle = out.cardSurfaceSubtle.copy(alpha = scaledAlpha(0.88f)),
                cardSurfaceElevated = out.cardSurfaceElevated.copy(alpha = scaledAlpha(0.95f))
            )
        }
    }
    override.textOpacityPercent?.let { pct ->
        val a = pct.coerceIn(
            ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
        ) / 100f
        out = if (override.secondaryText == null && override.secondaryTextOpacityPercent == null) {
            out.copy(
                textPrimary = out.textPrimary.copy(alpha = a),
                textSecondary = out.textSecondary.copy(alpha = a),
                textMuted = out.textMuted.copy(alpha = a),
                textHint = out.textHint.copy(alpha = a)
            )
        } else {
            out.copy(textPrimary = out.textPrimary.copy(alpha = a))
        }
    }
    override.secondaryTextOpacityPercent?.let { pct ->
        val a = pct.coerceIn(
            ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
        ) / 100f
        out = out.copy(
            textSecondary = out.textSecondary.copy(alpha = a),
            textMuted = out.textMuted.copy(alpha = a),
            textHint = out.textHint.copy(alpha = a)
        )
    }
    override.accentTextOpacityPercent?.let { pct ->
        val a = pct.coerceIn(
            ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
        ) / 100f
        out = when (target) {
            LauncherSurfaceTarget.WEATHER_CALENDAR,
            LauncherSurfaceTarget.FOLDER,
            LauncherSurfaceTarget.APP_DRAWER,
            LauncherSurfaceTarget.MENUS_AND_SHEETS,
            LauncherSurfaceTarget.PAGES_OVERVIEW -> out.copy(
                primary = out.primary.copy(alpha = a),
                secondary = out.secondary.copy(alpha = a),
                tertiary = out.tertiary.copy(alpha = a),
                onPrimaryContainer = out.onPrimaryContainer.copy(alpha = a)
            )
            LauncherSurfaceTarget.NOTIFICATIONS,
            LauncherSurfaceTarget.DOCK,
            LauncherSurfaceTarget.AZ_PAD -> out.copy(
                primary = out.primary.copy(alpha = a),
                onPrimaryContainer = out.onPrimaryContainer.copy(alpha = a)
            )
            LauncherSurfaceTarget.ITEMS_WIDGET -> out.copy(
                primary = out.primary.copy(alpha = a)
            )
        }
    }
    override.border?.let { bRef ->
        val bCol = resolveKeyColorTone(bRef.keyRole, bRef.tone)
        out = out.copy(
            borderSubtle = bCol.copy(alpha = out.borderSubtle.alpha.coerceAtLeast(0.32f)),
            borderStrong = bCol.copy(alpha = out.borderStrong.alpha.coerceAtLeast(0.52f)),
            divider = bCol.copy(alpha = out.divider.alpha.coerceAtLeast(0.24f)),
            folderIconBorder = bCol.copy(alpha = out.folderIconBorder.alpha.coerceAtLeast(0.38f)),
            glassRimTop = bCol.copy(alpha = out.glassRimTop.alpha.coerceAtLeast(0.42f)),
            glassRimMid = bCol.copy(alpha = out.glassRimMid.alpha.coerceAtLeast(0.28f)),
            glassRimBottom = bCol.copy(alpha = out.glassRimBottom.alpha.coerceAtLeast(0.20f))
        )
    }
    override.borderOpacityPercent?.let { pct ->
        val a = pct.coerceIn(
            ThemeAppearanceConfig.MIN_BORDER_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_BORDER_OPACITY_PERCENT
        ) / 100f
        out = if (a <= 0.001f) {
            out.copy(
                borderSubtle = Color.Transparent,
                borderStrong = Color.Transparent,
                divider = Color.Transparent,
                folderIconBorder = Color.Transparent,
                glassRimTop = Color.Transparent,
                glassRimMid = Color.Transparent,
                glassRimBottom = Color.Transparent
            )
        } else {
            out.copy(
                borderSubtle = out.borderSubtle.copy(alpha = a),
                borderStrong = out.borderStrong.copy(alpha = (a * 1.15f).coerceAtMost(1f)),
                divider = out.divider.copy(alpha = (a * 0.78f).coerceIn(0f, 1f)),
                folderIconBorder = out.folderIconBorder.copy(alpha = a),
                glassRimTop = out.glassRimTop.copy(alpha = a),
                glassRimMid = out.glassRimMid.copy(alpha = (a * 0.72f).coerceIn(0f, 1f)),
                glassRimBottom = out.glassRimBottom.copy(alpha = (a * 0.55f).coerceIn(0f, 1f))
            )
        }
    }
    return out
}

/**
 * Produces an opaque, crisp solid-surface variant of this palette for dedicated full-screen
 * activities (such as [com.anu.launcher.LauncherSettingsActivity]) where no live wallpaper sits
 * behind the window, while preserving all accent colors, text hierarchy, and per-role overrides.
 */
internal fun LauncherPalette.toSolidSurfacePalette(): LauncherPalette {
    val baseBg = dialogSurface.copy(alpha = 1f)
    val liftTarget = if (isDark) Color.White else Color.Black
    val cardSolid = if (cardSurface.alpha > 0.05f) {
        ColorMath.compositeOver(cardSurface, baseBg)
    } else {
        ColorMath.mixOklab(baseBg, liftTarget, if (isDark) 0.045f else 0.025f)
    }
    val subtleSolid = ColorMath.mixOklab(
        ColorMath.compositeOver(cardSurfaceSubtle, baseBg),
        liftTarget,
        if (isDark) 0.055f else 0.03f
    )
    val elevSolid = ColorMath.mixOklab(
        ColorMath.compositeOver(cardSurfaceElevated, baseBg),
        liftTarget,
        if (isDark) 0.065f else 0.05f
    )
    val subtleBorder = if (isTransparentTheme) textPrimary.copy(alpha = if (isDark) 0.16f else 0.14f) else borderSubtle
    val strongBorder = if (isTransparentTheme) textPrimary.copy(alpha = if (isDark) 0.32f else 0.28f) else borderStrong
    val divColor = if (isTransparentTheme) textPrimary.copy(alpha = if (isDark) 0.12f else 0.11f) else divider
    return copy(
        isTransparentTheme = false,
        dialogSurface = baseBg,
        drawerBackground = baseBg,
        folderIconSurface = ColorMath.compositeOver(folderIconSurface, baseBg),
        cardSurface = cardSolid,
        cardSurfaceSubtle = subtleSolid,
        cardSurfaceElevated = elevSolid,
        mediaRowSurface = ColorMath.compositeOver(mediaRowSurface, baseBg),
        outgoingBubbleSurface = ColorMath.compositeOver(outgoingBubbleSurface, baseBg),
        primaryContainer = ColorMath.compositeOver(primaryContainer, baseBg),
        secondaryContainer = ColorMath.compositeOver(secondaryContainer, baseBg),
        tertiaryContainer = ColorMath.compositeOver(tertiaryContainer, baseBg),
        dangerContainer = ColorMath.compositeOver(dangerContainer, baseBg),
        warningContainer = ColorMath.compositeOver(warningContainer, baseBg),
        successContainer = ColorMath.compositeOver(successContainer, baseBg),
        errorContainer = ColorMath.compositeOver(errorContainer, baseBg),
        pillBackground = ColorMath.compositeOver(pillBackground, baseBg),
        borderSubtle = subtleBorder,
        borderStrong = strongBorder,
        divider = divColor
    )
}
