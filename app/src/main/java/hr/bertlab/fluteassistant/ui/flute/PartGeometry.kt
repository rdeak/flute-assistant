// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * The chosen part's numbers, in dp (since 2026-12-15, spec `2026-12-15-flute-play-a-part-design.md`): its band's end edges,
 * its ✕ and the handles, the edge scroll and the veil.
 */
internal object PartGeometry {
    /** The band's edge at each end, in `FluteColors.caret`. */
    const val EDGE = 3f

    /** The ✕ as drawn: a round key on the band's top edge, the page's chip. */
    const val CLOSE = PageGeometry.CHIP

    /** The ✕'s ring, in `FluteColors.caret`. */
    const val CLOSE_RING = PageGeometry.CHIP_RING

    /** The ✕ and the handles to the touch. */
    const val TOUCH = PageGeometry.TOUCH

    /** A handle as drawn. */
    const val HANDLE = 24f

    /**
     * How far inside the card's visible shape a handle is kept, beyond where the rule reckons it (since 2026-12-16, the stage 1
     * gate): a device places the handle in whole pixels, its touch box, its drawing's offset and the band's foot each rounded,
     * and the emulator drew a handle 0.71 dp past the corner's arc where the JVM reckoned 0.46 (a turned last handle at the
     * row's end on the 800 x 360 phone on its side). [leavesCard] asks of the shape shrunk by it, and [duetFoot] stands it
     * over the outline.
     */
    const val SLACK = 1f

    /** How near the row's edge a finger choosing holds to scroll the row on. */
    const val EDGE_ZONE = 24f

    /** How fast the row scrolls on then, in dp a second on screen. */
    const val EDGE_SPEED = 320f

    /** The veil over the steps before the part through the count-in of Play or Listen to me: the card's colour at this. */
    const val VEIL = 0.82f

    /**
     * The ✕'s middle across, in dp on screen, for a band from [bandLeft] to [bandRight] on a row shown from [viewLeft] (its
     * clip, after the clef) to [viewRight]: at the band's right end, on its middle when the band is narrower than the ✕, but
     * never nearer either of the row's edges than half a ✕, so it stays in view while any of the band is (as a long note's name
     * stays in view as it slides out) and never stands over the clef; the right edge wins on a row too narrow for both. Null
     * when none of the band is in view.
     */
    fun closeX(bandLeft: Float, bandRight: Float, viewLeft: Float, viewRight: Float): Float? {
        if (bandRight <= viewLeft || bandLeft >= viewRight) return null
        val end = if (bandRight - bandLeft < CLOSE) (bandLeft + bandRight) / 2 else bandRight
        return minOf(maxOf(end, viewLeft + CLOSE / 2), viewRight - CLOSE / 2)
    }

    /**
     * Whether words [wordsWidth] wide and [wordsHeight] tall on one line, measured at their floor, stand whole in a box
     * [boxWidth] wide with [padding] at each side and [boxHeight] tall (all in px; a laid-out line is whole pixels wide and tall,
     * its measure rounded up, so a part of one counts as one: words as tall as their box fit, and a box a pixel shorter leaves
     * them out). Where they do not, no words are drawn: they are never cut (the words that say how to choose a part,
     * `PartWords`). The height since the stage 1 gate (2026-12-16): the auto-size alone held it until then, with 0.1 dp to
     * spare on the shortest box built (a flute tune up to c⁴ with marks under it, on a 640 x 360 phone on its side).
     */
    fun wordsFit(wordsWidth: Float, wordsHeight: Float, boxWidth: Float, boxHeight: Float, padding: Float = 0f): Boolean =
        ceil(wordsWidth) <= boxWidth - 2 * padding && ceil(wordsHeight) <= boxHeight

    /**
     * A handle's middle across, in dp, for the band's end at [tip]: hanging [left] of it (the first one, and the last where
     * hanging right would be cut, [lastHangsLeft]) or right of it (the last one), its point (the one square corner, as a phone's
     * text handle's) on the band's foot at that end. Its touch target, [TOUCH] across, has the same middle.
     */
    fun handleX(tip: Float, left: Boolean): Float = if (left) tip - HANDLE / 2 else tip + HANDLE / 2

    /**
     * Whether the last handle, its point at [tip] on the band's [foot], hangs left of it, in the first one's shape (since
     * 2026-12-16, the review's rulings), as a phone's text handle turns at the screen's edge: wherever hanging right it would
     * leave the card's visible shape ([leavesCard]), past its side at [cardRight] or, standing within the corner's height (the
     * duet's foot is on the outline), past its bottom right corner's arc, [corner] round, whose foot is [cardBottom]. The first
     * one always hangs left: its end never stands left of the row's clip.
     */
    fun lastHangsLeft(tip: Float, foot: Float, cardRight: Float, cardBottom: Float, corner: Float): Boolean =
        leavesCard(handleX(tip, left = false), handleY(foot), cardRight, cardBottom, corner)

    /**
     * Whether a handle whose middle stands at [x], [y] leaves the card's visible shape, the outline's inner edge ([shows]):
     * [cardRight] across, its bottom right corner an arc [corner] round (the card's corner less its outline) ending at
     * [cardBottom]. A handle is a circle [HANDLE] across but for its one square corner, which points up, into the card, and
     * never leaves first; so it leaves past the side where its circle reaches past [cardRight], and past the corner where its
     * middle stands right of and under the arc's middle and further from it than the arc's radius less half a handle. Each
     * with [SLACK] to spare: the shape is shrunk by it (its side [SLACK] in, its arc [SLACK] smaller round the same middle),
     * so a device's whole pixels cannot take a handle the rule kept inside past the outline's inner edge. Its bottom is not
     * asked about: the band's foot keeps a handle over what is under it, the card's bottom with a piano ([duetFoot], [SLACK]
     * over it) and the strip without ([soloFoot]).
     */
    fun leavesCard(x: Float, y: Float, cardRight: Float, cardBottom: Float, corner: Float): Boolean {
        val half = HANDLE / 2
        if (x + half > cardRight - SLACK) return true
        val dx = x - (cardRight - corner)
        val dy = y - (cardBottom - corner)
        return dx > 0 && dy > 0 && hypot(dx, dy) + half > corner - SLACK
    }

    /**
     * As far as the card shows past the page's inside, which ends at [inner] (across or down), in a card that pads the page by
     * [padding] and draws its outline [outline] thick over its edge: the outline's inner edge.
     */
    fun shows(inner: Float, padding: Float, outline: Float): Float = inner + (padding - outline)

    /**
     * Of two handles whose touch targets both hold a finger at [x], whether the first is the one it takes: the one whose middle
     * ([first], [last]) is the nearer, the first on a tie.
     */
    fun nearerIsFirst(first: Float, last: Float, x: Float): Boolean = abs(first - x) <= abs(last - x)

    /** A handle's middle down, in dp, under the band's [foot]: its top on the foot. */
    fun handleY(foot: Float): Float = foot + HANDLE / 2

    /**
     * The band's foot on a page with the piano, in dp down the page's inside, which ends at [innerBottom], in a card that pads
     * the page by [padding] and draws its outline [outline] thick (since 2026-12-16): a [HANDLE] and [SLACK] over the outline's
     * inner edge, so the handles hanging under it stand whole in the card, a turned last handle at the row's very end too,
     * whose round reaches into the card's corner, wherever a device's pixels place it (the stage 1 gate; a [HANDLE] alone
     * before, which left that handle 0.46 dp past the corner's arc, and 0.71 on the emulator). It goes by the page and the
     * card alone, never by the piano's lines, so the band stands where it stood when Play starts. The flute alone has its own
     * ([soloFoot]).
     */
    fun duetFoot(innerBottom: Float, padding: Float, outline: Float): Float = shows(innerBottom, padding, outline) - HANDLE - SLACK

    /**
     * The band's foot with the flute alone (since 2026-12-16, the review's ruling: the duet's rule made general, the foot
     * never lower than what is under it, less a [HANDLE]): its own, just under the flute's names ([namesFoot]), but never
     * lower than a handle over the strip's top ([stripTop], the 🎹 ＋ or the folded piano), so the handles hang whole above
     * the strip. Only a short page's moves.
     */
    fun soloFoot(namesFoot: Float, stripTop: Float): Float = minOf(namesFoot, stripTop - HANDLE)

    /**
     * Where a handle's touch target ends down the page, in dp, under a band whose foot is [foot]: [TOUCH] tall round the drawn
     * handle, but never past [floor], what stands under the band (the strip's top with the flute alone, the card's outline
     * with the piano), so a finger there is the strip's and never a handle's (since 2026-12-16).
     */
    fun touchFoot(foot: Float, floor: Float): Float = minOf(handleY(foot) + TOUCH / 2, floor)

    /**
     * Whether a handle whose point stands at [tip] shows: while the band's end is in the row's view, from [viewLeft] (its clip,
     * after the clef) to [viewRight]. A handle out of view is out of view: a swipe brings it back.
     */
    fun tipInView(tip: Float, viewLeft: Float, viewRight: Float): Boolean = tip in viewLeft..viewRight

    /**
     * Which way the row scrolls on while a finger choosing a part stands at [x] on a row shown from [left] (its clip) to [right]
     * (all dp across): -1, back towards the tune's start, within [EDGE_ZONE] of its left or past it; 1, on, within it of its
     * right or past it; else 0.
     */
    fun edge(x: Float, left: Float, right: Float): Int = when {
        x < left + EDGE_ZONE -> -1
        x > right - EDGE_ZONE -> 1
        else -> 0
    }
}
