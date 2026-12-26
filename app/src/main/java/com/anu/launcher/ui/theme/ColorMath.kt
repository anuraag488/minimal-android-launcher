package com.anu.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal data class Oklch(
    val l: Float,
    val c: Float,
    val h: Float
)

internal object ColorMath {

    private fun srgbToLinear(channel: Float): Float {
        val c = channel.coerceIn(0f, 1f)
        return if (c <= 0.04045f) {
            c / 12.92f
        } else {
            ((c + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
        }
    }

    private fun linearToSrgb(channel: Float): Float {
        val c = channel.coerceIn(0f, 1f)
        return if (c <= 0.0031308f) {
            12.92f * c
        } else {
            (1.055 * c.toDouble().pow(1.0 / 2.4) - 0.055).toFloat().coerceIn(0f, 1f)
        }
    }

    /**
     * Exact WCAG 2.1 relative luminance in linear light [0f..1f].
     */
    fun wcagLuminance(color: Color): Float {
        val r = srgbToLinear(color.red)
        val g = srgbToLinear(color.green)
        val b = srgbToLinear(color.blue)
        return (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
    }

    /**
     * Exact WCAG 2.1 contrast ratio [1f..21f].
     */
    fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = wcagLuminance(foreground)
        val l2 = wcagLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    /**
     * Alpha-composites [foreground] over opaque [background] in sRGB.
     */
    fun compositeOver(foreground: Color, background: Color): Color {
        val a = foreground.alpha.coerceIn(0f, 1f)
        val inv = 1f - a
        return Color(
            red = (foreground.red * a + background.red * inv).coerceIn(0f, 1f),
            green = (foreground.green * a + background.green * inv).coerceIn(0f, 1f),
            blue = (foreground.blue * a + background.blue * inv).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    /**
     * Picks whichever ink ([darkInk] or [lightInk]) achieves the higher WCAG contrast ratio
     * against [background].
     */
    fun bestOnColor(
        background: Color,
        darkInk: Color = Color(0xFF0A0F1A),
        lightInk: Color = Color(0xFFF8FAFC)
    ): Color {
        val darkRatio = contrastRatio(darkInk, background)
        val lightRatio = contrastRatio(lightInk, background)
        return if (darkRatio >= lightRatio) darkInk else lightInk
    }

    private fun toOklab(color: Color): Triple<Float, Float, Float> {
        val r = srgbToLinear(color.red)
        val g = srgbToLinear(color.green)
        val b = srgbToLinear(color.blue)

        val l = 0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b
        val m = 0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b
        val s = 0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b

        val lCbrt = cbrt(l.toDouble()).toFloat()
        val mCbrt = cbrt(m.toDouble()).toFloat()
        val sCbrt = cbrt(s.toDouble()).toFloat()

        val okL = 0.2104542553f * lCbrt + 0.7936177850f * mCbrt - 0.0040720468f * sCbrt
        val okA = 1.9779984951f * lCbrt - 2.4285922050f * mCbrt + 0.4505937099f * sCbrt
        val okB = 0.0259040371f * lCbrt + 0.7827717662f * mCbrt - 0.8086757660f * sCbrt
        return Triple(okL.coerceIn(0f, 1f), okA, okB)
    }

    private fun fromOklab(okL: Float, okA: Float, okB: Float, alpha: Float = 1f): Color {
        val clampedL = okL.coerceIn(0f, 1f)
        if (clampedL <= 0.0001f) return Color(0f, 0f, 0f, alpha.coerceIn(0f, 1f))
        if (clampedL >= 0.9999f) return Color(1f, 1f, 1f, alpha.coerceIn(0f, 1f))

        var rgb = oklabToLinearRgb(clampedL, okA, okB)
        if (!isInSrgbGamut(rgb.first, rgb.second, rgb.third) && (okA != 0f || okB != 0f)) {
            var lo = 0f
            var hi = 1f
            repeat(10) {
                val mid = (lo + hi) * 0.5f
                val probe = oklabToLinearRgb(clampedL, okA * mid, okB * mid)
                if (isInSrgbGamut(probe.first, probe.second, probe.third)) {
                    lo = mid
                    rgb = probe
                } else {
                    hi = mid
                }
            }
            rgb = oklabToLinearRgb(clampedL, okA * lo, okB * lo)
        }
        return Color(
            red = linearToSrgb(rgb.first),
            green = linearToSrgb(rgb.second),
            blue = linearToSrgb(rgb.third),
            alpha = alpha.coerceIn(0f, 1f)
        )
    }

    fun toOklch(color: Color): Oklch {
        val (okL, okA, okB) = toOklab(color)
        val chroma = sqrt(okA * okA + okB * okB)
        var hueDeg = (atan2(okB.toDouble(), okA.toDouble()) * 180.0 / PI).toFloat()
        if (hueDeg < 0f) hueDeg += 360f
        return Oklch(
            l = okL,
            c = chroma.coerceAtLeast(0f),
            h = if (chroma < 1e-4f) 0f else hueDeg
        )
    }

    private fun oklabToLinearRgb(okL: Float, okA: Float, okB: Float): Triple<Float, Float, Float> {
        val lCbrt = okL + 0.3963377774f * okA + 0.2158037573f * okB
        val mCbrt = okL - 0.1055613458f * okA - 0.0638541728f * okB
        val sCbrt = okL - 0.0894841775f * okA - 1.2914855480f * okB

        val l = lCbrt * lCbrt * lCbrt
        val m = mCbrt * mCbrt * mCbrt
        val s = sCbrt * sCbrt * sCbrt

        val r = +4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s
        val g = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s
        val b = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s
        return Triple(r, g, b)
    }

    private fun isInSrgbGamut(r: Float, g: Float, b: Float): Boolean {
        val eps = 0.0005f
        return r >= -eps && r <= 1f + eps &&
            g >= -eps && g <= 1f + eps &&
            b >= -eps && b <= 1f + eps
    }

    /**
     * Converts OKLCH to sRGB [Color], binary-searching chroma inward whenever the requested
     * (L, C, H) lies outside the sRGB gamut so perceived lightness and hue remain exact.
     */
    fun fromOklch(l: Float, c: Float, h: Float, alpha: Float = 1f): Color {
        val clampedL = l.coerceIn(0f, 1f)
        if (clampedL <= 0.0001f) return Color(0f, 0f, 0f, alpha.coerceIn(0f, 1f))
        if (clampedL >= 0.9999f) return Color(1f, 1f, 1f, alpha.coerceIn(0f, 1f))

        val clampedC = c.coerceAtLeast(0f)
        val rad = ((h % 360f) + 360f) % 360f * (PI.toFloat() / 180f)
        val cosH = cos(rad.toDouble()).toFloat()
        val sinH = sin(rad.toDouble()).toFloat()

        var rgb = oklabToLinearRgb(clampedL, clampedC * cosH, clampedC * sinH)
        if (!isInSrgbGamut(rgb.first, rgb.second, rgb.third) && clampedC > 0f) {
            var lo = 0f
            var hi = clampedC
            repeat(10) {
                val mid = (lo + hi) * 0.5f
                val probe = oklabToLinearRgb(clampedL, mid * cosH, mid * sinH)
                if (isInSrgbGamut(probe.first, probe.second, probe.third)) {
                    lo = mid
                    rgb = probe
                } else {
                    hi = mid
                }
            }
            rgb = oklabToLinearRgb(clampedL, lo * cosH, lo * sinH)
        }
        return Color(
            red = linearToSrgb(rgb.first),
            green = linearToSrgb(rgb.second),
            blue = linearToSrgb(rgb.third),
            alpha = alpha.coerceIn(0f, 1f)
        )
    }

    /**
     * Perceptually uniform mixing in OKLab space (avoids muddy sRGB midpoints).
     */
    fun mixOklab(a: Color, b: Color, fraction: Float): Color {
        val t = fraction.coerceIn(0f, 1f)
        if (t <= 0f) return a
        if (t >= 1f) return b

        val (aL, aA, aB) = toOklab(a)
        val (bL, bA, bB) = toOklab(b)
        val inv = 1f - t
        return fromOklab(
            okL = aL * inv + bL * t,
            okA = aA * inv + bA * t,
            okB = aB * inv + bB * t,
            alpha = a.alpha * inv + b.alpha * t
        )
    }

    /**
     * Adjusts [foreground] lightness in OKLCH space (preserving hue) until its WCAG contrast
     * ratio against opaque [background] meets [minRatio].
     */
    fun ensureContrast(
        foreground: Color,
        background: Color,
        minRatio: Float,
        preferLighter: Boolean
    ): Color {
        val opaqueBg = if (background.alpha < 0.999f) {
            compositeOver(background, if (preferLighter) Color(0xFF0A0E16) else Color(0xFFF6F8FC))
        } else {
            background
        }
        val currentRatio = contrastRatio(foreground.copy(alpha = 1f), opaqueBg)
        if (currentRatio >= minRatio) return foreground

        val src = toOklch(foreground)
        val alpha = foreground.alpha

        fun searchDirection(goLighter: Boolean): Pair<Color, Float> {
            var lo = if (goLighter) src.l else 0f
            var hi = if (goLighter) 1f else src.l
            var best = fromOklch(if (goLighter) 1f else 0f, 0f, src.h, alpha)
            var bestRatio = contrastRatio(best.copy(alpha = 1f), opaqueBg)
            repeat(12) {
                val midL = (lo + hi) * 0.5f
                val edgeTaper = if (goLighter) {
                    (1f - ((midL - 0.82f) / 0.18f).coerceIn(0f, 1f) * 0.65f)
                } else {
                    (1f - ((0.28f - midL) / 0.28f).coerceIn(0f, 1f) * 0.55f)
                }
                val candidate = fromOklch(midL, src.c * edgeTaper, src.h, alpha)
                val ratio = contrastRatio(candidate.copy(alpha = 1f), opaqueBg)
                if (ratio >= minRatio) {
                    best = candidate
                    bestRatio = ratio
                    if (goLighter) hi = midL else lo = midL
                } else {
                    if (goLighter) lo = midL else hi = midL
                }
            }
            return best to bestRatio
        }

        val primaryTry = searchDirection(preferLighter)
        if (primaryTry.second >= minRatio) return primaryTry.first
        val fallbackTry = searchDirection(!preferLighter)
        return if (fallbackTry.second > primaryTry.second) fallbackTry.first else primaryTry.first
    }

    fun smoothstep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
}

/**
 * Perceptual OKLCH tonal ramp (0 = pure black, 100 = pure white) modeled after Material 3
 * tonal palettes with smooth chroma tapering at extreme lightness values.
 */
internal class TonalRamp(
    val hue: Float,
    val baseChroma: Float
) {
    fun tone(level: Int): Color {
        val t = level.coerceIn(0, 100)
        if (t == 0) return Color.Black
        if (t == 100) return Color.White
        val l = (t / 100f).coerceIn(0.01f, 0.99f)
        // Bell-like chroma taper so dark and very bright tones stay clean and gamut-stable
        val bell = when {
            l < 0.22f -> (l / 0.22f).coerceIn(0.28f, 1f)
            l > 0.82f -> ((1f - l) / 0.18f).coerceIn(0.18f, 1f)
            else -> 1f
        }
        return ColorMath.fromOklch(l = l, c = baseChroma * bell, h = hue)
    }
}
