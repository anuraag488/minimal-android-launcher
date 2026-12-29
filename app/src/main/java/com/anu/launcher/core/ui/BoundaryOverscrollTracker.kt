package com.anu.launcher.core.ui

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs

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
 * Direction-aware coordinator between scrollable Home widgets (Android AppWidgets and built-in
 * scrollable cards) and HomeScreen's vertical-swipe / double-tap / page-overscroll gestures.
 *
 * - When a widget is resting at its TOP edge (cannot scroll backward), Swipe Down remains enabled.
 * - When a widget is resting at its BOTTOM edge (cannot scroll forward), Swipe Up remains enabled.
 * - When a widget actually scrolls in a gesture (or is actively coasting/flinging), BOTH vertical
 *   gestures are blocked for that gesture plus a brief post-scroll cooldown so hitting an edge
 *   mid-scroll never triggers a launcher gesture.
 */
internal class HomeGestureTouchGuard {
    var blockSwipeUpForGesture: Boolean = false
    var blockSwipeDownForGesture: Boolean = false
    var scrolledInGesture: Boolean = false
    var suppressDoubleTapForGesture: Boolean = false
    var lastWidgetScrollEndUptimeMs: Long = 0L
    private var lastVerticalSwipeTriggerUptimeMs: Long = 0L

    fun onHomeTouchDown() {
        blockSwipeUpForGesture = false
        blockSwipeDownForGesture = false
        scrolledInGesture = false
        suppressDoubleTapForGesture = false
    }

    fun blockSwipeUpForGesture() {
        blockSwipeUpForGesture = true
    }

    fun blockSwipeDownForGesture() {
        blockSwipeDownForGesture = true
    }

    fun suppressDoubleTap() {
        suppressDoubleTapForGesture = true
    }

    fun markWidgetScrolled(nowUptimeMs: Long = SystemClock.uptimeMillis()) {
        scrolledInGesture = true
        blockSwipeUpForGesture = true
        blockSwipeDownForGesture = true
        lastWidgetScrollEndUptimeMs = nowUptimeMs
    }

    fun isScrollCooldownActive(cooldownMs: Long = 220L): Boolean {
        val last = lastWidgetScrollEndUptimeMs
        return last > 0L && (SystemClock.uptimeMillis() - last) < cooldownMs
    }

    fun isSwipeUpBlocked(cooldownMs: Long = 220L): Boolean =
        scrolledInGesture || blockSwipeUpForGesture || isScrollCooldownActive(cooldownMs)

    fun isSwipeDownBlocked(cooldownMs: Long = 220L): Boolean =
        scrolledInGesture || blockSwipeDownForGesture || isScrollCooldownActive(cooldownMs)

    fun tryClaimVerticalSwipe(dedupeWindowMs: Long = 350L): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - lastVerticalSwipeTriggerUptimeMs < dedupeWindowMs) {
            return false
        }
        lastVerticalSwipeTriggerUptimeMs = now
        return true
    }
}

internal val LocalHomeGestureTouchGuard = compositionLocalOf<HomeGestureTouchGuard?> { null }

/**
 * Attaches directional touch-down checks and a consumed-scroll observer to any Compose scrollable
 * widget (`LazyColumn`, `LazyVerticalGrid`, or `Modifier.verticalScroll`). Must be placed BEFORE
 * `.verticalScroll(...)` (or directly on `LazyColumn`/`LazyVerticalGrid`'s modifier) so its
 * `NestedScrollConnection` observes actual scroll consumption (`consumed.y != 0f`).
 */
@Composable
internal fun Modifier.guardHomeGesturesForScrollableWidget(
    canScrollBackward: () -> Boolean,
    canScrollForward: () -> Boolean
): Modifier {
    val guard = LocalHomeGestureTouchGuard.current ?: return this
    val latestCanScrollBackward by rememberUpdatedState(canScrollBackward)
    val latestCanScrollForward by rememberUpdatedState(canScrollForward)

    val scrollObserver = remember(guard) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed.y != 0f) {
                    guard.markWidgetScrolled()
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (consumed.y != 0f) {
                    guard.markWidgetScrolled()
                }
                return Velocity.Zero
            }
        }
    }

    return this
        .pointerInput(guard) {
            awaitEachGesture {
                awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial
                )
                if (latestCanScrollBackward()) {
                    guard.blockSwipeDownForGesture()
                }
                if (latestCanScrollForward()) {
                    guard.blockSwipeUpForGesture()
                }
            }
        }
        .nestedScroll(scrollObserver)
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
    isDownAllowed: () -> Boolean = { true },
    isUpAllowed: () -> Boolean = { true },
    onSwipeDown: () -> Unit,
    onSwipeUp: () -> Unit
): NestedScrollConnection {
    val latestEnableDown by rememberUpdatedState(enableDown)
    val latestEnableUp by rememberUpdatedState(enableUp)
    val latestIsAtTop by rememberUpdatedState(isAtTop)
    val latestIsAtBottom by rememberUpdatedState(isAtBottom)
    val latestIsDownAllowed by rememberUpdatedState(isDownAllowed)
    val latestIsUpAllowed by rememberUpdatedState(isUpAllowed)
    val latestOnSwipeDown by rememberUpdatedState(onSwipeDown)
    val latestOnSwipeUp by rememberUpdatedState(onSwipeUp)

    return remember(tracker, dragThresholdPx, flingThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!latestEnableDown && !latestEnableUp) {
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
                if (!latestEnableDown && !latestEnableUp) {
                    tracker.invalidate()
                    return Offset.Zero
                }
                if (source == NestedScrollSource.UserInput) {
                    if (consumed.y != 0f) {
                        tracker.markScrolled()
                    } else if (abs(available.y) >= abs(available.x)) {
                        if (
                            latestEnableDown &&
                            latestIsDownAllowed() &&
                            available.y > 0f &&
                            tracker.canTriggerDown() &&
                            latestIsAtTop()
                        ) {
                            tracker.accumulatedDownPx += available.y
                            if (tracker.accumulatedDownPx >= dragThresholdPx) {
                                tracker.invalidate()
                                latestOnSwipeDown()
                            }
                        } else if (
                            latestEnableUp &&
                            latestIsUpAllowed() &&
                            available.y < 0f &&
                            tracker.canTriggerUp() &&
                            latestIsAtBottom()
                        ) {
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
                if (available.y <= 0f) tracker.markMovedUp()
                if (available.y >= 0f) tracker.markMovedDown()
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (
                    (latestEnableDown || latestEnableUp) &&
                    consumed.y == 0f &&
                    abs(available.y) >= abs(available.x)
                ) {
                    val triggerDown = latestEnableDown &&
                        latestIsDownAllowed() &&
                        tracker.canTriggerDown() &&
                        latestIsAtTop() &&
                        available.y > flingThresholdPx
                    val triggerUp = !triggerDown &&
                        latestEnableUp &&
                        latestIsUpAllowed() &&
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
