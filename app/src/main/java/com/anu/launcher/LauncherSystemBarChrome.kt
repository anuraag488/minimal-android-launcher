package com.anu.launcher

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Shared solid-black system bar scrims drawn when transparent system bars are disabled.
 * Used at top z-order in both [MainActivity] and [LauncherSettingsActivity].
 */
@Composable
internal fun BoxScope.LauncherSystemBarScrims(
    transparentStatusBar: Boolean,
    transparentNavigationBar: Boolean
) {
    if (!transparentStatusBar) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Color.Black)
        )
    }

    if (!transparentNavigationBar) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.navigationBars)
                .background(Color.Black)
        )
    }
}

/**
 * Shared system bar host coordinating native edge-to-edge bar styling (Color.BLACK when opaque)
 * with top z-order [LauncherSystemBarScrims] so [MainActivity] and [LauncherSettingsActivity]
 * stay visually identical without duplicated chrome code.
 */
@Composable
internal fun LauncherSystemBarChromeBox(
    activity: ComponentActivity,
    lightStatusBarIcons: Boolean,
    lightNavBarIcons: Boolean,
    transparentStatusBar: Boolean,
    transparentNavigationBar: Boolean,
    content: @Composable BoxScope.() -> Unit
) {
    val effectiveLightStatus = transparentStatusBar && lightStatusBarIcons
    val effectiveLightNav = transparentNavigationBar && lightNavBarIcons
    LaunchedEffect(
        activity,
        effectiveLightStatus,
        effectiveLightNav,
        transparentStatusBar,
        transparentNavigationBar
    ) {
        LauncherSystemIntentHelper.applyEdgeToEdgeSystemBars(
            activity = activity,
            lightStatusBarIcons = effectiveLightStatus,
            lightNavBarIcons = effectiveLightNav,
            transparentStatusBar = transparentStatusBar,
            transparentNavBar = transparentNavigationBar
        )
    }
    Box(modifier = Modifier.fillMaxSize()) {
        content()
        LauncherSystemBarScrims(
            transparentStatusBar = transparentStatusBar,
            transparentNavigationBar = transparentNavigationBar
        )
    }
}
