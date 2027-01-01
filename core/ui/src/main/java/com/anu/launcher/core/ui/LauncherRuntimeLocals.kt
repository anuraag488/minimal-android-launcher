package com.anu.launcher.core.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf

@Immutable
data class SystemBarTransparencyConfig(
    val transparentStatusBar: Boolean = true,
    val transparentNavigationBar: Boolean = true
)

/**
 * Process/activity-wide lifecycle and system clock CompositionLocals shared across
 * all Home, Weather, and Notification features without cross-feature coupling.
 */
val LocalIsLauncherStarted = compositionLocalOf { true }
val LocalIsCurrentHomePage = compositionLocalOf { true }
val LocalIsHomeVisible = compositionLocalOf { true }
val LocalSystemTimeChangeTick = compositionLocalOf { 0 }
val LocalCalendarBoundaryTick = compositionLocalOf { 0 }
val LocalSystemBarTransparency = compositionLocalOf { SystemBarTransparencyConfig() }
