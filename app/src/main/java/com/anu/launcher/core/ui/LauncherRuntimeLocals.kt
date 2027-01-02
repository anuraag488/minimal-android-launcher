package com.anu.launcher.core.ui

import androidx.compose.runtime.compositionLocalOf

/**
 * Process/activity-wide lifecycle and system clock CompositionLocals shared across
 * all Home, Weather, and Notification features without cross-feature coupling.
 */
val LocalIsLauncherStarted = compositionLocalOf { true }
val LocalIsHomeContentVisible = compositionLocalOf { true }
val LocalIsCurrentHomePage = compositionLocalOf { true }
val LocalSystemTimeChangeTick = compositionLocalOf { 0 }
