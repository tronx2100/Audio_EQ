package com.audioeq.ui.components

import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange

/** How a touch on a control ended before it was grabbed. */
internal enum class GrabOutcome { TAP, MOVED }

/** Rest time on a control before it can be dragged (scrolling fingers move right away). */
internal const val HOLD_TO_GRAB_MS = 200L

/**
 * Hold-to-grab for controls inside a scrolling page: returns null when the finger rested on the control
 * for [HOLD_TO_GRAB_MS] (→ grabbed, start dragging), [GrabOutcome.MOVED] when it moved beyond the touch
 * slop first (→ the page scrolls, the control stays untouched) and [GrabOutcome.TAP] when it was lifted
 * early.
 */
internal suspend fun AwaitPointerEventScope.awaitHoldToGrab(down: PointerInputChange): GrabOutcome? {
    val slop = viewConfiguration.touchSlop
    return withTimeoutOrNull(HOLD_TO_GRAB_MS) {
        var outcome: GrabOutcome? = null
        while (outcome == null) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id }
            outcome = when {
                ch == null || !ch.pressed -> GrabOutcome.TAP
                ch.isConsumed || (ch.position - down.position).getDistance() > slop -> GrabOutcome.MOVED
                else -> null
            }
        }
        outcome
    }
}
