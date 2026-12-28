package com.anu.launcher.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.anu.launcher.model.ThemeAppearanceConfig
import kotlin.math.roundToInt

private val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

/**
 * Centralized transition animation configuration driven by [LauncherSettings.transitionDurationMs]
 * and system reduced-motion settings. When [durationMs] is `0`, every spec returns [snap] and
 * every enter/exit transition returns [EnterTransition.None] / [ExitTransition.None].
 */
@Immutable
data class LauncherTransitionConfig(
    val durationMs: Int = ThemeAppearanceConfig.DEFAULT_TRANSITION_DURATION_MS,
    val expressive: Boolean = true
) {
    val enabled: Boolean get() = durationMs > 0

    fun scaledMs(scale: Float = 1f): Int =
        if (durationMs <= 0) 0 else (durationMs * scale).roundToInt().coerceAtLeast(1)

    private val enterEasing get() = if (expressive) EmphasizedDecelerateEasing else FastOutSlowInEasing
    private val exitEasing get() = if (expressive) EmphasizedAccelerateEasing else FastOutLinearInEasing

    fun <T> enterSpec(scale: Float = 1f): FiniteAnimationSpec<T> =
        if (!enabled) snap() else tween(durationMillis = scaledMs(scale), easing = enterEasing)

    fun <T> exitSpec(scale: Float = 0.78f): FiniteAnimationSpec<T> =
        if (!enabled) snap() else tween(durationMillis = scaledMs(scale), easing = exitEasing)

    fun <T> spatialSpec(scale: Float = 1f): FiniteAnimationSpec<T> =
        if (!enabled) snap() else tween(durationMillis = scaledMs(scale), easing = enterEasing)

    fun <T> effectsSpec(scale: Float = 0.8f): FiniteAnimationSpec<T> =
        if (!enabled) snap() else tween(durationMillis = scaledMs(scale), easing = LinearOutSlowInEasing)

    fun drawerEnter(): EnterTransition = if (!enabled) {
        EnterTransition.None
    } else {
        fadeIn(animationSpec = effectsSpec(0.75f)) +
            slideInVertically(animationSpec = enterSpec(1.0f)) { (it * 0.10f).roundToInt() } +
            scaleIn(animationSpec = enterSpec(1.0f), initialScale = 0.97f)
    }

    fun drawerExit(): ExitTransition = if (!enabled) {
        ExitTransition.None
    } else {
        fadeOut(animationSpec = exitSpec(0.70f)) +
            slideOutVertically(animationSpec = exitSpec(0.80f)) { (it * 0.08f).roundToInt() } +
            scaleOut(animationSpec = exitSpec(0.80f), targetScale = 0.97f)
    }

    fun pagesOverviewEnter(): EnterTransition = if (!enabled) {
        EnterTransition.None
    } else {
        fadeIn(animationSpec = effectsSpec(0.80f)) +
            scaleIn(animationSpec = enterSpec(1.0f), initialScale = 1.06f)
    }

    fun pagesOverviewExit(): ExitTransition = if (!enabled) {
        ExitTransition.None
    } else {
        fadeOut(animationSpec = exitSpec(0.72f)) +
            scaleOut(animationSpec = exitSpec(0.80f), targetScale = 1.06f)
    }

    fun popupExit(): ExitTransition = if (!enabled) {
        ExitTransition.None
    } else {
        fadeOut(animationSpec = exitSpec(0.68f)) +
            scaleOut(animationSpec = exitSpec(0.75f), targetScale = 0.93f)
    }

    fun expandEnter(): EnterTransition = if (!enabled) {
        EnterTransition.None
    } else {
        expandVertically(animationSpec = enterSpec(0.95f)) +
            fadeIn(animationSpec = effectsSpec(0.80f))
    }

    fun shrinkExit(): ExitTransition = if (!enabled) {
        ExitTransition.None
    } else {
        shrinkVertically(animationSpec = exitSpec(0.78f)) +
            fadeOut(animationSpec = exitSpec(0.68f))
    }

    fun keyboardEnter(): EnterTransition = if (!enabled) {
        EnterTransition.None
    } else {
        slideInVertically(animationSpec = enterSpec(0.90f)) { it / 3 } +
            expandVertically(animationSpec = enterSpec(0.90f)) +
            fadeIn(animationSpec = effectsSpec(0.75f))
    }

    fun keyboardExit(): ExitTransition = if (!enabled) {
        ExitTransition.None
    } else {
        slideOutVertically(animationSpec = exitSpec(0.75f)) { it / 3 } +
            shrinkVertically(animationSpec = exitSpec(0.75f)) +
            fadeOut(animationSpec = exitSpec(0.65f))
    }

    fun topBarEnter(): EnterTransition = if (!enabled) {
        EnterTransition.None
    } else {
        slideInVertically(animationSpec = enterSpec(0.85f)) { -it } +
            fadeIn(animationSpec = effectsSpec(0.75f))
    }

    fun topBarExit(): ExitTransition = if (!enabled) {
        ExitTransition.None
    } else {
        slideOutVertically(animationSpec = exitSpec(0.70f)) { -it } +
            fadeOut(animationSpec = exitSpec(0.65f))
    }

    fun edgeIndicatorEnter(direction: Int): EnterTransition = if (!enabled) {
        EnterTransition.None
    } else {
        slideInHorizontally(animationSpec = enterSpec(0.75f)) { if (direction < 0) -it else it } +
            fadeIn(animationSpec = effectsSpec(0.70f))
    }

    fun edgeIndicatorExit(direction: Int): ExitTransition = if (!enabled) {
        ExitTransition.None
    } else {
        slideOutHorizontally(animationSpec = exitSpec(0.65f)) { if (direction < 0) -it else it } +
            fadeOut(animationSpec = exitSpec(0.60f))
    }

    fun azPadExit(): ExitTransition = if (!enabled) {
        ExitTransition.None
    } else {
        fadeOut(animationSpec = exitSpec(0.58f)) +
            scaleOut(animationSpec = exitSpec(0.62f), targetScale = 0.95f)
    }
}

val LocalLauncherTransitions = staticCompositionLocalOf { LauncherTransitionConfig() }
