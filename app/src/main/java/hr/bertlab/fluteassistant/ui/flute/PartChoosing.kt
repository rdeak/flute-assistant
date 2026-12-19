// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.domain.engrave.LineMark
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.score.LineItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Where the first screen's page finds what a finger is on, for choosing a part (since 2026-12-15): the page itself (its
 * gesture's own place), the flute's staff, the piano's half, the ✕'s touch target and each handle's, the strip at a
 * flute-alone page's foot, which has a tap of its own (the 🎹 ＋, the review's second and third rounds, or since 2026-12-17
 * the folded piano), and since 2026-12-17 ▴'s touch target ([FoldKey]) and the two 🗑️ keys' ([ClearKey]: the flute's,
 * [bin], and the open piano's, [pianoBin]), as each was last laid out, set from `onPlaced`. Read
 * by the page's gesture alone ([choosingParts]), never drawn.
 */
internal class PartTouch {
    var page: LayoutCoordinates? = null
    var flute: LayoutCoordinates? = null
    var piano: LayoutCoordinates? = null
    var close: LayoutCoordinates? = null
    var first: LayoutCoordinates? = null
    var last: LayoutCoordinates? = null
    var strip: LayoutCoordinates? = null
    var fold: LayoutCoordinates? = null
    var bin: LayoutCoordinates? = null
    var pianoBin: LayoutCoordinates? = null

    /**
     * Whether [at] is on the strip, which keeps a tap of its own under a hold, as the ✕, ▴ and the handles do: the dashed 🎹 ＋
     * or, since 2026-12-17, the folded piano's ([PianoFoldStrip], which opens it). The corner pictures and the divider take no
     * finger: a tap there is whatever lies under it, the flute's lines or the piano's, or since 2026-12-17 nothing. Never once
     * the strip has gone.
     */
    fun ownTap(at: Offset): Boolean = on(strip, at)

    /** [target]'s box in the page's gesture's own place as it stands now; null for one that has gone. */
    private fun box(target: LayoutCoordinates?): Rect? {
        val page = page?.takeIf { it.isAttached } ?: return null
        if (target == null || !target.isAttached) return null
        return page.localBoundingBoxOf(target, clipBounds = false)
    }

    /** Whether [at], in the page's gesture's own place, is inside [target] as it stands now; never for one that has gone. */
    fun on(target: LayoutCoordinates?, at: Offset): Boolean = box(target)?.contains(at) == true

    /**
     * Of the two handles both under [at], whether the first is the nearer ([PartGeometry.nearerIsFirst], by their touch
     * targets' middles); with one of them gone, the other.
     */
    fun nearerIsFirst(at: Offset): Boolean {
        val first = box(first)?.center?.x ?: return false
        val last = box(last)?.center?.x ?: return true
        return PartGeometry.nearerIsFirst(first, last, at.x)
    }

    /** [at] in the flute's staff's own place; null while the page or the staff is not laid out. */
    fun onFlute(at: Offset): Offset? {
        val page = page?.takeIf { it.isAttached } ?: return null
        val flute = flute?.takeIf { it.isAttached } ?: return null
        return flute.localPositionOf(page, at)
    }

    /** The flute's staff's width in px; 0 while it is not laid out. */
    val fluteWidth: Float get() = flute?.takeIf { it.isAttached }?.size?.width?.toFloat() ?: 0f
}

/**
 * What the page's gesture chooses a part on, as the page stands now: the child's [line] (which the staff keeps the child's
 * place on, and a part is chosen within: the page's row goes on past it with Play's rest to the piano's end, at rest too
 * since 2026-12-16, `FluteUiState.pageScore`: a hold there holds nothing, and a drag onto it stays on the line's last step)
 * and whether it [hasNote]
 * ([FluteUiState.hasNote], which the page also offers a screen reader a part by), its [marks] starting at [starts] (dp at rest, the row's own `itemStarts` at [scale]), the row's left
 * [clip] dp into the flute's staff, the chosen [part] and the row's [place]; the [actions] it calls and the [haptics] a long
 * press is felt by. Null, handed to [choosingParts], while the tune runs.
 */
internal class Choosing(
    val line: List<LineItem>,
    val hasNote: Boolean,
    val marks: List<LineMark>,
    val starts: List<Float>,
    val scale: Float,
    val clip: Float,
    val part: ChosenPart?,
    val place: RowPlace,
    val actions: FluteActions,
    val haptics: HapticFeedback,
)

/**
 * Choosing a part on the first screen's page (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`, "Choosing
 * it"): the page's own watcher of fingers, first in its chain, which sees each event in the Initial pass before any child
 * (the flute's staff and its lines' tap, its row, the piano's lines) or the page's own swipe do. [now] is the page as it stands, null
 * while the tune runs: then, and on the ✕, it does nothing.
 *
 * A down on a handle ([PartHandle]) is the handle's: every change of that finger is taken, so no child and no swipe sees it,
 * and a drag moves the part's end under it step by step (the other end stays), settled as [PartHow.HANDLE] at the lift if it
 * moved; a tap does nothing. A down on the flute's staff or the piano's half that stays within the touch slop for the long
 * press's time, on a step of the row (right of its clip: [StaffGeometry.stepAt]; on the piano's lines, the flute's step
 * sounding there), is a long press: felt, the step chosen alone, and from then on every change of that finger taken, so no
 * child sees the drag or the lift; the part runs from the held step to the step under the finger, and the lift settles it as
 * [PartHow.HOLD]. Held anywhere else on the page, off a step (the clef, the time figures, the page's rest past the child's
 * line, since 2026-12-17), on a corner picture or the divider, in the air round the staff or in the page's padding, it does
 * nothing at all, and its every change is taken all the same, so its lift opens no writing (the review of 2026-12-16 and its
 * rounds: "a long press anywhere else on the page does nothing", the spec). The strip keeps its own tap, a hold's lift too
 * ([PartTouch.ownTap]: the 🎹 ＋, or since 2026-12-17 the folded piano); the ✕ and, since 2026-12-17, ▴ ([PartTouch.fold], its
 * whole touch box, which reaches into both parts) take their own taps, and a handle the finger that goes down on it.
 * Choosing is only where a part can be chosen: a tune with no note (only rests, or the empty slot) has no part gesture, and
 * a hold there is a tap, its lift opening writing on the lines as a tap does (since 2026-12-17 the lines alone open writing:
 * [TuneStaff]'s `onLinesTap`). Until the press's time nothing is taken: a swipe scrolls and a tap on the lines opens writing
 * as before. Each choosing first marks the row the child's place ([LetGoPlace.placed]), so the page does not scroll to the
 * part's new first step. Held within [PartGeometry.EDGE_ZONE] of the row's left or right edge, once the finger has moved
 * past the slop towards that edge, the row scrolls that way at [PartGeometry.EDGE_SPEED] and the end under the finger
 * follows; to the right no further than the child's line's end standing at the row's right edge (since 2026-12-17,
 * [lineEndRoom]).
 */
internal fun Modifier.choosingParts(touch: PartTouch, now: () -> Choosing?): Modifier = pointerInput(touch) {
    coroutineScope {
        val scope = this
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val at = now() ?: return@awaitEachGesture
            val onFirst = at.part != null && touch.on(touch.first, down.position)
            val onLast = at.part != null && touch.on(touch.last, down.position)
            when {
                touch.on(touch.close, down.position) || touch.on(touch.fold, down.position) ||
                    touch.on(touch.bin, down.position) || touch.on(touch.pianoBin, down.position) -> Unit
                onFirst || onLast -> {
                    down.consume()
                    val first = if (onFirst && onLast) touch.nearerIsFirst(down.position) else onFirst
                    dragHandle(down.id, down.position, first, touch, at, scope)
                }
                touch.ownTap(down.position) -> Unit
                else -> {
                    val onParts = touch.on(touch.flute, down.position) || touch.on(touch.piano, down.position)
                    longPress(down.id, down.position, onParts, touch, now, scope)
                }
            }
        }
    }
}

/**
 * A finger held still on the page: a long press once it stays the press's time, and then the part follows it if it went down
 * [onParts], on the flute's staff or the piano's half, over a step.
 */
private suspend fun AwaitPointerEventScope.longPress(
    pointer: PointerId,
    start: Offset,
    onParts: Boolean,
    touch: PartTouch,
    now: () -> Choosing?,
    scope: CoroutineScope,
) {
    var finger = start
    // Not null when the finger lifted or moved past the slop before the press's time: a tap or a swipe, nothing taken.
    val gone = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == pointer }
            if (change == null || !change.pressed || (change.position - start).getDistance() > viewConfiguration.touchSlop) break
            finger = change.position
        }
        true
    }
    if (gone != null) return
    val at = now() ?: return
    // No note, no part to choose: the page has no part gesture, so nothing is taken and the lift is a tap (on the lines, writing).
    if (!at.hasNote) return
    // Off the parts' boxes no step is held, though the row is read along x alone.
    val step = if (onParts) heldStep(touch, finger, at) else null
    if (step == null) {
        // Off a step: the press does nothing, and its finger is the page's all the same, so its lift opens no writing ("A
        // long press anywhere else on the page does nothing", the spec; the review of 2026-12-16 and its second round).
        swallow(pointer)
        return
    }
    at.haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    at.place.letGo.placed(at.line)
    at.actions.onPartMove(step, step)
    var far = step
    follow(pointer, finger, touch, at, scope, offset = 0f) { to ->
        if (to != far) {
            far = to
            at.actions.onPartMove(step, to)
        }
    }
    at.actions.onPartSettled(PartHow.HOLD)
}

/**
 * The step or breath a long press at [finger] holds: on the flute's row right of its clip ([StaffGeometry.stepAt]; on the
 * piano's lines, the flute's step sounding there; in the empty room past the row's last step, that step). None over the clef
 * or the time figures, left of the clip, whatever the row has under it, and none while the row lays nothing out. None on the
 * page's rest to the piano's end either, the flute's row or the piano's lines over it (since 2026-12-17, the user's yes): it
 * is no step of the child's line, and the line's last step it chose until then stood out of view on a long outro, the band
 * and the ✕ with it.
 */
private fun AwaitPointerEventScope.heldStep(touch: PartTouch, finger: Offset, at: Choosing): Int? {
    if ((touch.onFlute(finger)?.x ?: return null) < at.clip.dp.toPx()) return null
    val x = rowX(touch, finger, at) ?: return null
    return StaffGeometry.stepAt(at.marks, at.starts, x)?.takeIf { it <= at.line.lastIndex }
}

/**
 * [step] on the page's row, as a step of the child's line: past its end, on the page's rest to the piano's end (since
 * 2026-12-16), the line's last, so a handle or a hold's far end dragged onto that rest stays there, and a handle moves no end
 * and logs nothing.
 */
private fun lastOf(step: Int, at: Choosing): Int = step.coerceAtMost(at.line.lastIndex)

/** Takes every change of the finger [pointer] until it lifts, the lift too, so no child of the page and not its swipe sees them. */
private suspend fun AwaitPointerEventScope.swallow(pointer: PointerId) {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == pointer } ?: return
        change.consume()
        if (!change.pressed) return
    }
}

/** A finger on a handle: its end of the part follows the finger, the other stays. */
private suspend fun AwaitPointerEventScope.dragHandle(
    pointer: PointerId,
    start: Offset,
    first: Boolean,
    touch: PartTouch,
    at: Choosing,
    scope: CoroutineScope,
) {
    val part = at.part ?: return
    val own = if (first) part.first else part.last
    val other = if (first) part.last else part.first
    // The finger stands for the middle of its end's step, wherever on the handle it went down: a move within half a step moves
    // nothing. Read as the follow reads the finger, at the row's nearer edge when it is past the view (the first handle hangs
    // over the clef when its end stands at the row's clip), so a wiggle there moves no end; a drag on past the edge waits for
    // the edge scroll.
    val mark = StaffGeometry.markOf(at.marks, own)
    val from = rowX(touch, start, at)
    val offset = if (mark >= 0 && from != null) (at.starts[mark] + at.starts[mark + 1]) / 2 - from else 0f
    var end = own
    var moved = false
    follow(pointer, start, touch, at, scope, offset) { to ->
        if (to != end) {
            if (!moved) at.place.letGo.placed(at.line)
            end = to
            moved = true
            at.actions.onPartMove(other, to)
        }
    }
    if (moved) at.actions.onPartSettled(PartHow.HANDLE)
}

/**
 * Follows the finger [pointer] from [start] until it lifts, taking every change of it in the Initial pass, the lift too, so
 * no child of the page and not its swipe sees them: [to] is handed the step under the finger, [offset] dp at rest further
 * along the row, at each move and at each frame the row scrolls at its edge ([edgeScroll]; at the right edge only until the
 * child's line ends there, [lineEndRoom], since 2026-12-17). An edge counts only for a finger
 * moving towards it, past the slop from the farthest it has been the other way: a finger that went down in an edge's zone (the
 * first handle over the clef, a step at the row's left) and moves away from that edge never scrolls the row back.
 */
private suspend fun AwaitPointerEventScope.follow(
    pointer: PointerId,
    start: Offset,
    touch: PartTouch,
    at: Choosing,
    scope: CoroutineScope,
    offset: Float,
    to: (Int) -> Unit,
) {
    var finger = start
    var leftmost = start.x
    var rightmost = start.x
    var way = 0
    var scrolling: Job? = null
    val speed = PartGeometry.EDGE_SPEED.dp.toPx()
    val slop = viewConfiguration.touchSlop
    fun reach() {
        val x = rowX(touch, finger, at) ?: return
        to(lastOf(StaffGeometry.stepAt(at.marks, at.starts, x + offset) ?: 0, at))
    }
    try {
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == pointer } ?: break
            change.consume()
            if (!change.pressed) break
            finger = change.position
            leftmost = minOf(leftmost, finger.x)
            rightmost = maxOf(rightmost, finger.x)
            val edge = when (edgeOf(touch, finger, at)) {
                -1 -> if (finger.x < rightmost - slop) -1 else 0
                1 -> if (finger.x > leftmost + slop) 1 else 0
                else -> 0
            }
            if (edge != way) {
                scrolling?.cancel()
                way = edge
                // Towards the end no further than the child's line's end at the row's right edge (since 2026-12-17).
                val room: () -> Float = if (way > 0) { { lineEndRoom(touch, at) } } else { { Float.POSITIVE_INFINITY } }
                scrolling = if (way == 0) null else scope.launch { edgeScroll(at.place.list, way * speed, room, ::reach) }
            }
            reach()
        }
    } finally {
        scrolling?.cancel()
    }
}

/** Which way the row scrolls under [finger] near its edge ([PartGeometry.edge]): -1 at its left, 1 at its right, else 0. */
private fun AwaitPointerEventScope.edgeOf(touch: PartTouch, finger: Offset, at: Choosing): Int {
    val x = touch.onFlute(finger)?.x ?: return 0
    return PartGeometry.edge(x.toDp().value, left = at.clip, right = touch.fluteWidth.toDp().value)
}

/**
 * The row scrolls at [speed] px a second (below 0, towards its start), by each frame's share but never further than the
 * [room] px it has that way, [reach]ing after each, until it can go no further, its room is spent or the finger leaves the
 * edge (the job is cancelled).
 */
private suspend fun edgeScroll(list: LazyListState, speed: Float, room: () -> Float, reach: () -> Unit) {
    list.scroll(MutatePriority.UserInput) {
        var last = withFrameNanos { it }
        while (true) {
            val time = withFrameNanos { it }
            val share = speed * (time - last) / 1_000_000_000f
            last = time
            val most = room()
            val by = share.coerceIn(-most, most)
            if (share != 0f && by == 0f) break
            if (by != 0f && scrollBy(by) == 0f) break
            reach()
        }
    }
}

/**
 * How far, in px, the row can still scroll towards its end before the child's line's end (its last step and the bar line
 * closing it) stands at the row's right edge; 0 once it does, or is further left, and while the row lays nothing out. Past it
 * is the page's rest to the piano's end, or the row's end room, where no end of a part goes: held at the right edge, the row
 * scrolled on through a long outro's rest and took the band and its ✕ out of view (the user's yes of 2026-12-17).
 */
private fun AwaitPointerEventScope.lineEndRoom(touch: PartTouch, at: Choosing): Float {
    val mark = StaffGeometry.markOf(at.marks, at.line.lastIndex)
    if (mark < 0) return 0f
    val end = if (at.marks.getOrNull(mark + 1) == LineMark.BarLine) mark + 2 else mark + 1
    val px = rowPx(at.place.list, at.starts, at.starts[end], at.scale) ?: return 0f
    return (px - (touch.fluteWidth - at.clip.dp.toPx())).coerceAtLeast(0f)
}

/**
 * The place along the row, in dp at rest from its first mark, under [at] in the page: a finger past the row's view (over the
 * clef, the page's padding) stands at its nearer edge. Null while the row lays nothing out.
 */
private fun AwaitPointerEventScope.rowX(touch: PartTouch, at: Offset, choosing: Choosing): Float? {
    val x = touch.onFlute(at)?.x ?: return null
    val clip = choosing.clip.dp.toPx()
    return rowAt(choosing.place.list, choosing.starts, x.coerceIn(clip, maxOf(clip, touch.fluteWidth)) - clip, choosing.scale)
}
