package com.anu.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMathTest {

    @Test
    fun wcagLuminanceAndContrastRatioEndpoints() {
        assertEquals(0f, ColorMath.wcagLuminance(Color.Black), 0.0001f)
        assertEquals(1f, ColorMath.wcagLuminance(Color.White), 0.0001f)
        assertEquals(21f, ColorMath.contrastRatio(Color.Black, Color.White), 0.05f)
        assertEquals(1f, ColorMath.contrastRatio(Color(0xFF336699), Color(0xFF336699)), 0.0001f)
        val a = Color(0xFF2563EB)
        val b = Color(0xFFF8FAFC)
        assertEquals(ColorMath.contrastRatio(a, b), ColorMath.contrastRatio(b, a), 0.0001f)
    }

    @Test
    fun bestOnColorPicksHigherContrastInk() {
        val darkInk = Color(0xFF0A0F1A)
        val lightInk = Color(0xFFF8FAFC)
        assertEquals(lightInk, ColorMath.bestOnColor(Color(0xFF111827), darkInk, lightInk))
        assertEquals(darkInk, ColorMath.bestOnColor(Color(0xFFF1F5F9), darkInk, lightInk))
    }

    @Test
    fun compositeOverBlendsAlphaCorrectly() {
        assertEquals(Color.Black, ColorMath.compositeOver(Color.White.copy(alpha = 0f), Color.Black))
        assertEquals(Color.White, ColorMath.compositeOver(Color.White.copy(alpha = 1f), Color.Black))
        val mid = ColorMath.compositeOver(Color.White.copy(alpha = 0.5f), Color.Black)
        assertEquals(0.5f, mid.red, 0.01f)
        assertEquals(0.5f, mid.green, 0.01f)
        assertEquals(0.5f, mid.blue, 0.01f)
        assertEquals(1f, mid.alpha, 0.001f)
    }

    @Test
    fun oklchRoundTripPreservesSrgbColor() {
        val samples = listOf(
            Color(0xFF2563EB),
            Color(0xFF10B981),
            Color(0xFFF59E0B),
            Color(0xFF8B5CF6),
            Color(0xFF64748B)
        )
        for (c in samples) {
            val lch = ColorMath.toOklch(c)
            val roundTripped = ColorMath.fromOklch(lch.l, lch.c, lch.h, c.alpha)
            assertEquals(c.red, roundTripped.red, 0.02f)
            assertEquals(c.green, roundTripped.green, 0.02f)
            assertEquals(c.blue, roundTripped.blue, 0.02f)
        }
    }

    @Test
    fun ensureContrastMeetsTargetRatiosInDarkAndLightModes() {
        val darkSurface = Color(0xFF141821)
        val lowContrastDark = Color(0xFF2A3244)
        val lifted = ColorMath.ensureContrast(lowContrastDark, darkSurface, minRatio = 4.5f, preferLighter = true)
        assertTrue(ColorMath.contrastRatio(lifted, darkSurface) >= 4.5f)

        val lightSurface = Color(0xFFF5F7FB)
        val lowContrastLight = Color(0xFFD0D9E8)
        val darkened = ColorMath.ensureContrast(lowContrastLight, lightSurface, minRatio = 7.0f, preferLighter = false)
        assertTrue(ColorMath.contrastRatio(darkened, lightSurface) >= 7.0f)
    }

    @Test
    fun tonalRampIsMonotonicFromBlackToWhite() {
        val ramp = TonalRamp.fromSeed(Color(0xFF2563EB))
        assertEquals(Color.Black, ramp.tone(0))
        assertEquals(Color.White, ramp.tone(100))
        val lum15 = ColorMath.wcagLuminance(ramp.tone(15))
        val lum50 = ColorMath.wcagLuminance(ramp.tone(50))
        val lum85 = ColorMath.wcagLuminance(ramp.tone(85))
        assertTrue(lum15 < lum50)
        assertTrue(lum50 < lum85)
    }
}
