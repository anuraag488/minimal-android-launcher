package com.anu.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ColorMathTest {

    @Test
    fun wcagContrastMatchesBlackAndWhiteExtremes() {
        assertEquals(21.0f, ColorMath.contrastRatio(Color.White, Color.Black), 0.05f)
        assertEquals(1.0f, ColorMath.contrastRatio(Color(0xFF336699), Color(0xFF336699)), 0.001f)
    }

    @Test
    fun bestOnColorPicksHighContrastInk() {
        val onDark = ColorMath.bestOnColor(Color(0xFF0F172A))
        val onLight = ColorMath.bestOnColor(Color(0xFFF8FAFC))

        assertTrue(ColorMath.contrastRatio(onDark, Color(0xFF0F172A)) >= 12f)
        assertTrue(ColorMath.contrastRatio(onLight, Color(0xFFF8FAFC)) >= 12f)
    }

    @Test
    fun oklchRoundTripPreservesSrgbColor() {
        val sample = Color(0xFF3B82F6)
        val oklch = ColorMath.toOklch(sample)
        val roundTripped = ColorMath.fromOklch(oklch.l, oklch.c, oklch.h, sample.alpha)

        assertTrue(abs(sample.red - roundTripped.red) < 0.02f)
        assertTrue(abs(sample.green - roundTripped.green) < 0.02f)
        assertTrue(abs(sample.blue - roundTripped.blue) < 0.02f)
    }

    @Test
    fun ensureContrastRaisesLowContrastForegroundToTargetRatio() {
        val darkBg = Color(0xFF121620)
        val lowContrastFg = Color(0xFF283044)
        val adjustedDark = ColorMath.ensureContrast(
            foreground = lowContrastFg,
            background = darkBg,
            minRatio = 4.5f,
            preferLighter = true
        )
        assertTrue(ColorMath.contrastRatio(adjustedDark, darkBg) >= 4.5f)

        val lightBg = Color(0xFFF8FAFC)
        val paleFg = Color(0xFFCBD5E1)
        val adjustedLight = ColorMath.ensureContrast(
            foreground = paleFg,
            background = lightBg,
            minRatio = 4.5f,
            preferLighter = false
        )
        assertTrue(ColorMath.contrastRatio(adjustedLight, lightBg) >= 4.5f)
    }
}
