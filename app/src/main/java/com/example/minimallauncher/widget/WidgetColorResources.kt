package com.example.minimallauncher.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.SparseIntArray
import androidx.annotation.RequiresApi
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Zero-dependency Material You widget color resource builder using sRGB <-> Oklab/OkLCH
 * with CIE L* tone-to-Oklab lightness mapping and sRGB gamut clamping.
 *
 * Strictly populates the 65 validated AOSP tonal stops
 * (android.R.color.system_neutral1_0 .. android.R.color.system_accent3_1000) accepted by
 * [android.appwidget.AppWidgetHostView.setColorResources] across Android 12–17+.
 */
object WidgetColorResources {

    private data class OkLch(val l: Double, val c: Double, val h: Double)

    private val MATERIAL_STOPS = intArrayOf(
        0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000
    )

    private val NEUTRAL1_IDS = intArrayOf(
        android.R.color.system_neutral1_0,
        android.R.color.system_neutral1_10,
        android.R.color.system_neutral1_50,
        android.R.color.system_neutral1_100,
        android.R.color.system_neutral1_200,
        android.R.color.system_neutral1_300,
        android.R.color.system_neutral1_400,
        android.R.color.system_neutral1_500,
        android.R.color.system_neutral1_600,
        android.R.color.system_neutral1_700,
        android.R.color.system_neutral1_800,
        android.R.color.system_neutral1_900,
        android.R.color.system_neutral1_1000
    )

    private val NEUTRAL2_IDS = intArrayOf(
        android.R.color.system_neutral2_0,
        android.R.color.system_neutral2_10,
        android.R.color.system_neutral2_50,
        android.R.color.system_neutral2_100,
        android.R.color.system_neutral2_200,
        android.R.color.system_neutral2_300,
        android.R.color.system_neutral2_400,
        android.R.color.system_neutral2_500,
        android.R.color.system_neutral2_600,
        android.R.color.system_neutral2_700,
        android.R.color.system_neutral2_800,
        android.R.color.system_neutral2_900,
        android.R.color.system_neutral2_1000
    )

    private val ACCENT1_IDS = intArrayOf(
        android.R.color.system_accent1_0,
        android.R.color.system_accent1_10,
        android.R.color.system_accent1_50,
        android.R.color.system_accent1_100,
        android.R.color.system_accent1_200,
        android.R.color.system_accent1_300,
        android.R.color.system_accent1_400,
        android.R.color.system_accent1_500,
        android.R.color.system_accent1_600,
        android.R.color.system_accent1_700,
        android.R.color.system_accent1_800,
        android.R.color.system_accent1_900,
        android.R.color.system_accent1_1000
    )

    private val ACCENT2_IDS = intArrayOf(
        android.R.color.system_accent2_0,
        android.R.color.system_accent2_10,
        android.R.color.system_accent2_50,
        android.R.color.system_accent2_100,
        android.R.color.system_accent2_200,
        android.R.color.system_accent2_300,
        android.R.color.system_accent2_400,
        android.R.color.system_accent2_500,
        android.R.color.system_accent2_600,
        android.R.color.system_accent2_700,
        android.R.color.system_accent2_800,
        android.R.color.system_accent2_900,
        android.R.color.system_accent2_1000
    )

    private val ACCENT3_IDS = intArrayOf(
        android.R.color.system_accent3_0,
        android.R.color.system_accent3_10,
        android.R.color.system_accent3_50,
        android.R.color.system_accent3_100,
        android.R.color.system_accent3_200,
        android.R.color.system_accent3_300,
        android.R.color.system_accent3_400,
        android.R.color.system_accent3_500,
        android.R.color.system_accent3_600,
        android.R.color.system_accent3_700,
        android.R.color.system_accent3_800,
        android.R.color.system_accent3_900,
        android.R.color.system_accent3_1000
    )

    fun isSystemInDarkMode(context: Context): Boolean {
        val mask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mask == Configuration.UI_MODE_NIGHT_YES
    }

    fun buildCacheKey(
        primaryArgb: Int,
        secondaryArgb: Int,
        tertiaryArgb: Int,
        surfaceArgb: Int,
        isDark: Boolean,
        isAmoled: Boolean,
        systemIsDark: Boolean
    ): String {
        return "$primaryArgb|$secondaryArgb|$tertiaryArgb|$surfaceArgb|$isDark|$isAmoled|$systemIsDark"
    }

    @RequiresApi(Build.VERSION_CODES.S)
    fun buildColorResources(
        primaryArgb: Int,
        secondaryArgb: Int,
        tertiaryArgb: Int,
        surfaceArgb: Int,
        isDark: Boolean,
        isAmoled: Boolean,
        systemIsDark: Boolean
    ): SparseIntArray {
        val primary = argbToOklch(primaryArgb)
        val secondary = argbToOklch(secondaryArgb)
        val tertiary = argbToOklch(tertiaryArgb)
        val surface = argbToOklch(surfaceArgb)

        val isMonochrome = primary.c < 0.015
        val accent1Chroma = if (isMonochrome) 0.0 else primary.c.coerceIn(0.06, 0.165)
        val accent2Hue = if (secondary.c > 0.025) secondary.h else primary.h
        val accent2Chroma = if (isMonochrome) 0.0 else secondary.c.coerceIn(0.035, 0.075)
        val accent3Hue = if (tertiary.c > 0.025) tertiary.h else (primary.h + Math.PI / 3.0)
        val accent3Chroma = if (isMonochrome) 0.0 else tertiary.c.coerceIn(0.06, 0.125)

        val neutralHue = if (surface.c > 0.008) surface.h else primary.h
        val neutral1Chroma = when {
            isMonochrome -> 0.0
            isAmoled -> 0.006
            else -> surface.c.coerceIn(0.008, 0.018)
        }
        val neutral2Chroma = when {
            isMonochrome -> 0.0
            isAmoled -> 0.012
            else -> (neutral1Chroma * 1.65).coerceIn(0.014, 0.028)
        }

        val invertForNightMismatch = isDark != systemIsDark

        val map = SparseIntArray(65)

        fun putTonalRamp(ids: IntArray, chroma: Double, hue: Double, isNeutral: Boolean) {
            for (i in MATERIAL_STOPS.indices) {
                val baseTone = 100.0 - (MATERIAL_STOPS[i] / 10.0)
                val orientedTone = if (invertForNightMismatch) 100.0 - baseTone else baseTone
                val finalTone = if (isNeutral && isAmoled && isDark) {
                    applyAmoledToneCurve(orientedTone)
                } else {
                    orientedTone
                }
                map.put(ids[i], oklchToneToArgb(finalTone, chroma, hue))
            }
        }

        putTonalRamp(NEUTRAL1_IDS, neutral1Chroma, neutralHue, isNeutral = true)
        putTonalRamp(NEUTRAL2_IDS, neutral2Chroma, neutralHue, isNeutral = true)
        putTonalRamp(ACCENT1_IDS, accent1Chroma, primary.h, isNeutral = false)
        putTonalRamp(ACCENT2_IDS, accent2Chroma, accent2Hue, isNeutral = false)
        putTonalRamp(ACCENT3_IDS, accent3Chroma, accent3Hue, isNeutral = false)

        return map
    }

    private fun applyAmoledToneCurve(tone: Double): Double = when {
        tone <= 12.0 -> (tone * 0.25).coerceAtLeast(0.0)
        tone <= 25.0 -> 3.0 + ((tone - 12.0) / 13.0) * 9.0
        tone <= 40.0 -> 12.0 + ((tone - 25.0) / 15.0) * 18.0
        else -> tone
    }

    private fun toneToOkLightness(tone: Double): Double {
        val t = tone.coerceIn(0.0, 100.0)
        if (t <= 0.0) return 0.0
        if (t >= 100.0) return 1.0
        val y = if (t <= 8.0) {
            t / 903.2962962
        } else {
            val f = (t + 16.0) / 116.0
            f * f * f
        }
        return cbrt(y)
    }

    private fun srgbToLinear(c: Double): Double {
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun linearToSrgb(c: Double): Double {
        if (c <= 0.0) return 0.0
        if (c >= 1.0) return 1.0
        return if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1.0 / 2.4) - 0.055
    }

    private fun argbToOklch(argb: Int): OkLch {
        val r = srgbToLinear(((argb ushr 16) and 0xFF) / 255.0)
        val g = srgbToLinear(((argb ushr 8) and 0xFF) / 255.0)
        val b = srgbToLinear((argb and 0xFF) / 255.0)

        val lCbrt = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val mCbrt = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val sCbrt = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)

        val l = 0.2104542553 * lCbrt + 0.7936177850 * mCbrt - 0.0040720468 * sCbrt
        val a = 1.9779984951 * lCbrt - 2.4285922050 * mCbrt + 0.4505937099 * sCbrt
        val bLab = 0.0259040371 * lCbrt + 0.7827717662 * mCbrt - 0.8086757660 * sCbrt

        return OkLch(l = l, c = hypot(a, bLab), h = atan2(bLab, a))
    }

    private fun oklchToneToArgb(tone: Double, chroma: Double, hue: Double): Int {
        val l = toneToOkLightness(tone)
        if (l <= 0.0) return 0xFF000000.toInt()
        if (l >= 1.0) return 0xFFFFFFFF.toInt()

        val cosH = cos(hue)
        val sinH = sin(hue)

        fun toLinearRgb(c: Double): Triple<Double, Double, Double> {
            val a = c * cosH
            val b = c * sinH
            val lCbrt = l + 0.3963377774 * a + 0.2158037573 * b
            val mCbrt = l - 0.1055613458 * a - 0.0638541728 * b
            val sCbrt = l - 0.0894841775 * a - 1.2914855480 * b

            val lLin = lCbrt * lCbrt * lCbrt
            val mLin = mCbrt * mCbrt * mCbrt
            val sLin = sCbrt * sCbrt * sCbrt

            val r = +4.0767416621 * lLin - 3.3077115913 * mLin + 0.2309699292 * sLin
            val g = -1.2684380046 * lLin + 2.6097574011 * mLin - 0.3413193965 * sLin
            val bOut = -0.0041960863 * lLin - 0.7034186147 * mLin + 1.7076147010 * sLin
            return Triple(r, g, bOut)
        }

        fun inGamut(rgb: Triple<Double, Double, Double>): Boolean {
            return rgb.first in -1e-4..1.0001 &&
                rgb.second in -1e-4..1.0001 &&
                rgb.third in -1e-4..1.0001
        }

        var rgb = toLinearRgb(chroma)
        if (!inGamut(rgb) && chroma > 0.0) {
            var lo = 0.0
            var hi = chroma
            repeat(12) {
                val mid = (lo + hi) * 0.5
                val cand = toLinearRgb(mid)
                if (inGamut(cand)) lo = mid else hi = mid
            }
            rgb = toLinearRgb(lo)
        }

        val ri = (linearToSrgb(rgb.first) * 255.0).roundToInt().coerceIn(0, 255)
        val gi = (linearToSrgb(rgb.second) * 255.0).roundToInt().coerceIn(0, 255)
        val bi = (linearToSrgb(rgb.third) * 255.0).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
    }
}
