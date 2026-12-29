package com.anu.launcher.core.ui

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity

/**
 * Shared overscroll-at-boundary gesture tracker for scrollable Home pages, built-in widgets cards,
 * standalone Notification cards, and the App Drawer / App Drawer widgets.
 */
internal class BoundaryOverscrollTracker {
    var startedAtTop: Boolean = false
    var startedAtBottom: Boolean = false
    var consumedScroll: Boolean = false
    var movedUpDuringDown: Boolean = false
    var movedDownDuringUp: Boolean = false
    var accumulatedDownPx: Float = 0f
    var accumulatedUpPx: Float = 0f
    var triggered: Boolean = false

    fun onTouchDown(isRestingAtTop: Boolean, isRestingAtBottom: Boolean) {
        startedAtTop = isRestingAtTop
        startedAtBottom = isRestingAtBottom
        consumedScroll = false
        movedUpDuringDown = false
        movedDownDuringUp = false
        accumulatedDownPx = 0f
        accumulatedUpPx = 0f
        triggered = false
    }

    fun canTriggerDown(): Boolean =
        startedAtTop && !consumedScroll && !movedUpDuringDown && !triggered

    fun canTriggerUp(): Boolean =
        startedAtBottom && !consumedScroll && !movedDownDuringUp && !triggered

    fun markMovedUp() {
        movedUpDuringDown = true
        accumulatedDownPx = 0f
    }

    fun markMovedDown() {
        movedDownDuringUp = true
        accumulatedUpPx = 0f
    }

    fun markScrolled() {
        consumedScroll = true
        accumulatedDownPx = 0f
        accumulatedUpPx = 0f
    }

    fun invalidate() {
        startedAtTop = false
        startedAtBottom = false
        consumedScroll = true
        accumulatedDownPx = 0f
        accumulatedUpPx = 0f
        triggered = true
    }
}

/**
 * Coordinates touch suppression between scrollable Home widgets (Android AppWidgets and built-in
 * scrollable cards) and HomeScreen's root vertical-swipe / double-tap / page-overscroll gestures.
 */
internal class HomeGestureTouchGuard {
    var suppressVerticalSwipeForGesture: Boolean = false
    var suppressDoubleTapForGesture: Boolean = false
    var lastWidgetScrollEndUptimeMs: Long = 0L

    fun onHomeTouchDown() {
        suppressVerticalSwipeForGesture = false
        suppressDoubleTapForGesture = false
    }

    fun suppressVerticalSwipe() {
        suppressVerticalSwipeForGesture = true
    }

    fun suppressDoubleTap() {
        suppressDoubleTapForGesture = true
    }

    fun markWidgetScrolled(nowUptimeMs: Long = SystemClock.uptimeMillis()) {
        suppressVerticalSwipeForGesture = true
        lastWidgetScrollEndUptimeMs = nowUptimeMs
    }

    fun isVerticalSwipeBlocked(cooldownMs: Long = 300L): Boolean {
        if (suppressVerticalSwipeForGesture) return true
        val last = lastWidgetScrollEndUptimeMs
        return last > 0L && (SystemClock.uptimeMillis() - last) < cooldownMs
    }
}

internal val LocalHomeGestureTouchGuard = compositionLocalOf<HomeGestureTouchGuard?> { null }

@Composable
internal fun Modifier.suppressHomeGesturesWhileScrollable(
    isScrollable: () -> Boolean,
    isScrolling: () -> Boolean
): Modifier {
    val guard = LocalHomeGestureTouchGuard.current ?: return this
    val latestIsScrollable by rememberUpdatedState(isScrollable)
    val latestIsScrolling by rememberUpdatedState(isScrolling)

    LaunchedEffect(guard) {
        var wasScrolling = false
        snapshotFlow { latestIsScrolling() }.collect { scrolling ->
            if (scrolling || wasScrolling) {
                guard.markWidgetScrolled()
            }
            wasScrolling = scrolling
        }
    }

    return this.pointerInput(guard) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            if (latestIsScrollable() || latestIsScrolling()) {
                guard.suppressVerticalSwipe()
            }
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (latestIsScrolling()) {
                    guard.markWidgetScrolled()
                }
                val primary = event.changes.firstOrNull { it.id == down.id }
                if (primary == null || !primary.pressed) {
                    break
                }
            }
        }
    }
}

@Composable
internal fun rememberBoundaryOverscrollConnection(
    tracker: BoundaryOverscrollTracker,
    enableDown: Boolean,
    enableUp: Boolean = enableDown,
    dragThresholdPx: Float,
    flingThresholdPx: Float,
    isAtTop: () -> Boolean,
    isAtBottom: () -> Boolean,
    isGestureAllowed: () -> Boolean = { true },
    onSwipeDown: () -> Unit,
    onSwipeUp: () -> Unit
): NestedScrollConnection {
    val latestEnableDown by rememberUpdatedState(enableDown)
    val latestEnableUp by rememberUpdatedState(enableUp)
    val latestIsAtTop by rememberUpdatedState(isAtTop)
    val latestIsAtBottom by rememberUpdatedState(isAtBottom)
    val latestIsGestureAllowed by rememberUpdatedState(isGestureAllowed)
    val latestOnSwipeDown by rememberUpdatedState(onSwipeDown)
    val latestOnSwipeUp by rememberUpdatedState(onSwipeUp)

    return remember(tracker, dragThresholdPx, flingThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if ((!latestEnableDown && !latestEnableUp) || !latestIsGestureAllowed()) {
                    tracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (available.y < -2f) {
                        tracker.markMovedUp()
                    } else if (available.y > 2f) {
                        tracker.markMovedDown()
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if ((!latestEnableDown && !latestEnableUp) || !latestIsGestureAllowed()) {
                    tracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (consumed.y != 0f) {
                        tracker.markScrolled()
                    } else {
                        if (latestEnableDown && available.y > 0f && tracker.canTriggerDown() && latestIsAtTop()) {
                            tracker.accumulatedDownPx += available.y
                            if (tracker.accumulatedDownPx >= dragThresholdPx) {
                                tracker.invalidate()
                                latestOnSwipeDown()
                            }
                        } else if (latestEnableUp && available.y < 0f && tracker.canTriggerUp() && latestIsAtBottom()) {
                            tracker.accumulatedUpPx += -available.y
                            if (tracker.accumulatedUpPx >= dragThresholdPx) {
                                tracker.invalidate()
                                latestOnSwipeUp()
                            }
                        }
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!latestIsGestureAllowed()) {
                    tracker.invalidate()
                    return Velocity.Zero
                }
                if (available.y <= 0f) tracker.markMovedUp()
                if (available.y >= 0f) tracker.markMovedDown()
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if ((latestEnableDown || latestEnableUp) && latestIsGestureAllowed() && consumed.y == 0f) {
                    val triggerDown = latestEnableDown &&
                        tracker.canTriggerDown() &&
                        latestIsAtTop() &&
                        available.y > flingThresholdPx
                    val triggerUp = !triggerDown &&
                        latestEnableUp &&
                        tracker.canTriggerUp() &&
                        latestIsAtBottom() &&
                        available.y < -flingThresholdPx
                    tracker.invalidate()
                    if (triggerDown) {
                        latestOnSwipeDown()
                    } else if (triggerUp) {
                        latestOnSwipeUp()
                    }
                } else {
                    tracker.invalidate()
                }
                return Velocity.Zero
            }
        }
    }
}
