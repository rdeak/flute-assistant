// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_HEIGHT
import hr.bertlab.fluteassistant.ui.common.FINGERING_ASPECT_RATIO
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabPaddingHeight

/**
 * The first screen's page, upright (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The page's size";
 * plan, call 4), in plain dp: one card from under the speed row to [PAGE_TO_PLAY] over Play, holding the flute and, with a
 * piano, the piano's half under it.
 *
 * The staves are drawn at the largest size at which every running screen holds its content in the page's inside, capped
 * at today's running sizes ([StaffGeometry.runningScale] alone, [StaffGeometry.duetCap] with a piano) and never under
 * [LEAST_SCALE] (or the cap, where that is less), below which the screen scrolls. There is no running parameter: at rest
 * and in a run the page is the same, so nothing resizes when a run starts. The flute's part always holds the names' and
 * marks' rows ([StaffGeometry.TOTAL_HEIGHT]), blank at rest.
 */
internal object PageGeometry {
    /** The speed row over the page: the knob and its shadow. */
    const val SPEED_ROW = StaffGeometry.CORNER_BUTTON + StaffGeometry.CORNER_SHADOW

    /** The air between the page and the Play row. */
    const val PAGE_TO_PLAY = 16f

    /** Play's and Listen to me's line, the advice line's height; with a piano, the band between the halves. */
    const val LINE = 28f

    /** Listen to me's gaps: between the staff and the fingering, and between the fingering and the line. */
    const val LISTEN_GAP = 12f

    /** The small flat picture of a part, 🪈 or 🎹, at its top left with a piano. */
    const val CORNER_PICTURE = 32f

    /** The air nothing drawn comes within of a corner picture. */
    const val CORNER_AIR = 4f

    /** The dashed 🎹 ＋ strip at the foot of a page with the flute alone. */
    const val PIANO_STRIP = 48f

    /** The least scale before the screen scrolls. */
    const val LEAST_SCALE = 0.8f

    /** The Play row and its shadow. */
    private const val PLAY_ROW = BIG_ACTION_HEIGHT + BIG_ACTION_DEPTH

    /**
     * The page's inside in a tab [tabHeight] tall: the tab less its padding, the speed row, the gap over Play, the Play row
     * and its shadow, and the page's own padding. 399 on the least tab (618), 432 on an A55 (651).
     */
    fun pageInner(tabHeight: Float): Float =
        tabHeight - TabPaddingHeight.value - SPEED_ROW - PAGE_TO_PLAY - PLAY_ROW - StagePadding.value * 2

    /** The flute's part at [scale]: the staff with [needed] over it, [under] under it, and its names' and marks' rows. */
    fun flute(scale: Float, needed: Float, under: Float): Float = (StaffGeometry.TOTAL_HEIGHT + needed + under) * scale

    /** What Listen to me holds under the flute in a page [width] wide inside: a gap, the fingering at that width, a gap and the line. */
    fun listenRoom(width: Float): Float = LISTEN_GAP + width / FINGERING_ASPECT_RATIO + LISTEN_GAP + LINE

    /** What a duet holds under the flute: the line's band and the piano's card. */
    private const val DUET_ROOM = LINE + PianoGeometry.CARD

    /**
     * The scale the staves are drawn at in a page [inner] tall and [width] wide inside, for a tune that needs [needed] over
     * its staff and [under] under it, with a [piano] or not: the largest at which the flute and Listen to me's room fit,
     * and with a piano the line and the piano's card too, between [LEAST_SCALE] (or the cap, where that is less) and the cap.
     */
    fun scale(inner: Float, width: Float, needed: Float, under: Float, piano: Boolean): Float {
        val cap = if (piano) StaffGeometry.duetCap(needed) else StaffGeometry.runningScale(needed)
        val height = StaffGeometry.TOTAL_HEIGHT + needed + under
        val listen = (inner - listenRoom(width)) / height
        val most = if (piano) minOf(listen, (inner - DUET_ROOM) / height) else listen
        return most.coerceIn(minOf(LEAST_SCALE, cap), cap)
    }

    /** Whether the page's content at [scale] fits its inside; false: the screen scrolls. */
    fun fits(inner: Float, width: Float, needed: Float, under: Float, piano: Boolean): Boolean =
        content(scale(inner, width, needed, under, piano), width, needed, under, piano) <= inner + FLOAT_SLACK

    /** The page's content at [scale]: the flute, then the larger of Listen to me's room and, with a [piano], the duet's. */
    fun content(scale: Float, width: Float, needed: Float, under: Float, piano: Boolean): Float =
        flute(scale, needed, under) + if (piano) maxOf(listenRoom(width), DUET_ROOM) else listenRoom(width)

    /** A duet's page: the flute's half, the line's band between, the piano's half. */
    data class Split(val flute: Float, val divider: Float, val piano: Float)

    /**
     * How a page [inner] tall shares its room between the flute at [scale] (with [needed] over it and [under] under it), the
     * line's band and the piano's card: each part its content and half the spare, so each stands in the middle of its half.
     * A page with no spare (it scrolls) gives each part its content.
     */
    fun split(inner: Float, scale: Float, needed: Float, under: Float): Split {
        val flute = flute(scale, needed, under)
        val spare = maxOf(0f, inner - flute - DUET_ROOM)
        return Split(flute + spare / 2, LINE, PianoGeometry.CARD + spare / 2)
    }

    /** A hundredth of a dp over is float rounding, not a page too tall. */
    private const val FLOAT_SLACK = 0.01f
}
