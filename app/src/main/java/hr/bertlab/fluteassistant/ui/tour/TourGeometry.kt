// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.tour

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/** Where the robot stands to the lit part. */
internal enum class TourSide { OVER, UNDER, BESIDE }

/** The room the robot and its bubble have, [rect], against its edge nearest the lit part; [compact]: one row of words, a smaller robot. */
internal data class TourRoom(val side: TourSide, val rect: Rect, val compact: Boolean = false)

/** The tour's places, every number in dp and in the window less the phone's own bars. */
internal object TourGeometry {
    /** Round the lit part: air, then the yellow ring. */
    const val LIT_AIR = 6f
    const val RING = 5f
    const val CORNER = 26f

    /** The same round the robot in its corner, whose "?" badge hangs over the edge and stands whole in the light. */
    const val LOGO_AIR = 9f
    const val LOGO_CORNER = 17f

    /** From the lit part to the bubble, its air and ring included. */
    const val GAP = 18f

    /** The robot beside its bubble with two rows of words, the bubble's shadow under it. */
    const val SAY_HEIGHT = 84f

    /** The same with one row of words and the robot as tall as they are. */
    const val COMPACT_HEIGHT = 54f
    private const val COMPACT_TOP = 4f

    /** Its gap to the lit part: the ring's own room and a hair, as the row beside the ✕ is low. */
    private const val COMPACT_GAP = LIT_AIR + RING + 1f

    /** The room's sides, and the ✕'s: a key of [CLOSE] at the top end corner, right over the flag upright, its shadow under it. */
    const val MARGIN = 20f
    const val CLOSE = 48f
    const val CLOSE_TOP = 12f
    private const val CLOSE_SHADOW = 5f

    /** Narrower than this the robot stands over its bubble and not before it. */
    const val ROW_LEAST = 260f

    /** The ✕'s place: the top end corner, or before [lit] where that part has the corner itself (a phone on its side). */
    fun closeKey(window: Size, lit: Rect? = null): Rect {
        val corner = Rect(window.width - MARGIN - CLOSE, CLOSE_TOP, window.width - MARGIN, CLOSE_TOP + CLOSE + CLOSE_SHADOW)
        if (lit == null || !corner.overlaps(lit)) return corner
        val before = corner.translate(lit.left - GAP - corner.right, 0f)
        return if (before.left >= MARGIN) before else corner
    }

    /** The drawn hand's size, how far the low one's finger comes into the light, and the height of a part that it can stand in. */
    const val HAND = 44f
    private const val FINGERTIP = 18f
    private const val TALL = 4 * HAND

    /** Where [hand] is drawn for [lit], its air included, in a [window] in dp. */
    fun hand(hand: TourHand, lit: Rect, window: Size): Rect {
        val low = hand == TourHand.TAP_LOW
        val foot = low && lit.bottom - FINGERTIP + HAND > window.height
        val middle = lit.center.x - HAND / 2
        val x = when {
            hand == TourHand.SLIDE -> lit.center.x - HAND
            hand == TourHand.TAP_END -> lit.right - HAND - 8f
            foot && lit.height < TALL -> minOf(lit.right - HAND * 0.6f, window.width - HAND)
            else -> middle
        }
        val y = when {
            hand == TourHand.SLIDE -> lit.top + lit.height * 0.62f
            hand == TourHand.TAP_END -> lit.bottom - 40f // under the word, on a tall button too
            low && !foot -> lit.bottom - FINGERTIP
            foot && lit.height < TALL -> window.height - HAND
            else -> minOf(lit.center.y, lit.bottom - 32f)
        }
        return Rect(x, y, x + HAND, y + HAND)
    }

    /** [lit] with the low hand that hangs under it, so the bubble under a part leaves the hand its room. */
    fun withHand(hand: TourHand, lit: Rect, window: Size): Rect =
        if (hand == TourHand.TAP_LOW) lit.copy(bottom = maxOf(lit.bottom, minOf(window.height, hand(hand, lit, window).bottom - GAP / 2))) else lit

    /**
     * The room for the robot by [lit] in [window]: under a part in the window's upper half and over one in its lower, the other
     * way round where that is too low. A phone on its side often leaves neither: then beside the part where a row of words has
     * room there (the tabs, a key), else in the ✕'s own row, which the lit lines leave free and the scales game's pictures on a small phone,
     * else beside it, however narrow.
     */
    fun room(lit: Rect, window: Size): TourRoom {
        val top = closeKey(window).bottom
        val over = Rect(MARGIN, top, window.width - MARGIN, maxOf(top, lit.top - GAP))
        val under = Rect(MARGIN, maxOf(top, lit.bottom + GAP), window.width - MARGIN, window.height - RING)
        val near = if (lit.center.y < window.height / 2) TourSide.UNDER to under else TourSide.OVER to over
        val far = if (near.first == TourSide.UNDER) TourSide.OVER to over else TourSide.UNDER to under
        for ((side, rect) in listOf(near, far)) if (rect.height >= SAY_HEIGHT) return TourRoom(side, rect)
        val right = Rect(lit.right + GAP, top, window.width - RING * 2, window.height - RING)
        val left = Rect(RING * 2, top, lit.left - GAP, window.height - RING)
        val beside = TourRoom(TourSide.BESIDE, if (right.width >= left.width) right else left)
        if (beside.rect.width >= ROW_LEAST) return beside
        val row = Rect(MARGIN, COMPACT_TOP, closeKey(window).left - RING * 2, lit.top - COMPACT_GAP)
        return if (row.height >= COMPACT_HEIGHT) TourRoom(TourSide.OVER, row, compact = true) else beside
    }
}
