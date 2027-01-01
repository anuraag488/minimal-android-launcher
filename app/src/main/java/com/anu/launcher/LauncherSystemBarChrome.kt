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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.anu.launcher.core.ui.LocalSystemBarTransparency
import com.anu.launcher.core.ui.SystemBarTransparencyConfig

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
 * Shared edge-to-edge system bar appearance side-effect applying solid Color.BLACK when
 * transparent system bars are disabled.
 */
@Composable
internal fun LauncherSystemBarEffect(
    activity: ComponentActivity,
    lightStatusBarIcons: Boolean,
    lightNavBarIcons: Boolean,
    transparentStatusBar: Boolean,
    transparentNavigationBar: Boolean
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
}

/**
 * Shared system bar host coordinating native edge-to-edge bar styling (Color.BLACK when opaque)
 * with top z-order [LauncherSystemBarScrims] and [LocalSystemBarTransparency] so [MainActivity]
 * and [LauncherSettingsActivity] stay visually identical without duplicated chrome code.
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
    LauncherSystemBarEffect(
        activity = activity,
        lightStatusBarIcons = lightStatusBarIcons,
        lightNavBarIcons = lightNavBarIcons,
        transparentStatusBar = transparentStatusBar,
        transparentNavigationBar = transparentNavigationBar
    )
    val barConfig = remember(transparentStatusBar, transparentNavigationBar) {
        SystemBarTransparencyConfig(
            transparentStatusBar = transparentStatusBar,
            transparentNavigationBar = transparentNavigationBar
        )
    }
    CompositionLocalProvider(LocalSystemBarTransparency provides barConfig) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
            LauncherSystemBarScrims(
                transparentStatusBar = transparentStatusBar,
                transparentNavigationBar = transparentNavigationBar
            )
        }
    }
}
