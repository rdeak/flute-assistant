// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_HEIGHT
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabPaddingHeight

/**
 * The first screen's page, upright (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The page's size";
 * plan, call 4), in plain dp: one card from under the speed row to [PAGE_TO_PLAY] over Play, holding the flute and, with a
 * piano, the piano's half under it.
 *
 * The staves are drawn at the largest size at which every screen holds its content in the page's inside, capped at today's
 * running sizes ([StaffGeometry.runningScale] alone, [StaffGeometry.duetCap] with a piano) and never under [LEAST_SCALE] (or
 * the cap, where that is less), below which the screen scrolls. There is no running parameter: at rest and in a run the page
 * is the same, so nothing resizes when a run starts (but Listen to me of a tune with a piano, whose page is a flute-only
 * tune's, `FluteUiState.showsPiano`, since 2026-12-11). The flute's part always holds the names' and marks' rows
 * ([StaffGeometry.TOTAL_HEIGHT]), blank at rest. Since 2026-12-11 the page holds only the music: the run's words and a
 * refused file's stand in the speed row's place, and Listen to me shows no fingering (the user: "fingering on these screen
 * can be dropped"), so with the flute alone the most it holds is the flute's part and the 🎹 ＋ strip, at rest.
 */
internal object PageGeometry {
    /** The speed row over the page: the knob and its shadow. */
    const val SPEED_ROW = StaffGeometry.CORNER_BUTTON + StaffGeometry.CORNER_SHADOW

    /** The air between the page and the Play row. */
    const val PAGE_TO_PLAY = 16f

    /** With a piano, the band between the halves: the divider, and in Play the piano's key over its middle. */
    const val BAND = 28f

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

    /** What a duet holds under the flute: the band and the piano's card. */
    private const val DUET_ROOM = BAND + PianoGeometry.CARD

    /** What the flute alone has under its part: the 🎹 ＋ strip, at rest (in a run its room is the page's air). */
    private const val SOLO_ROOM = PIANO_STRIP

    /**
     * The scale the staves are drawn at in a page [inner] tall inside, for a tune that needs [needed] over its staff and
     * [under] under it, with a [piano] or not: the largest at which the flute and the strip fit, or with a piano the flute,
     * the band and the piano's card, between [LEAST_SCALE] (or the cap, where that is less) and the cap.
     */
    fun scale(inner: Float, needed: Float, under: Float, piano: Boolean): Float {
        val cap = if (piano) StaffGeometry.duetCap(needed) else StaffGeometry.runningScale(needed)
        val height = StaffGeometry.TOTAL_HEIGHT + needed + under
        val most = (inner - if (piano) DUET_ROOM else SOLO_ROOM) / height
        return most.coerceIn(minOf(LEAST_SCALE, cap), cap)
    }

    /** Whether the page's content at [scale] fits its inside; false: the screen scrolls. */
    fun fits(inner: Float, needed: Float, under: Float, piano: Boolean): Boolean =
        content(scale(inner, needed, under, piano), needed, under, piano) <= inner + FLOAT_SLACK

    /** The page's content at [scale]: the flute, then the strip, or with a [piano] the band and the piano's card. */
    fun content(scale: Float, needed: Float, under: Float, piano: Boolean): Float =
        flute(scale, needed, under) + if (piano) DUET_ROOM else SOLO_ROOM

    /**
     * How far down a page [inner] tall the flute alone's part stands (since 2026-12-11, the user's "distribute empty space"):
     * as near the middle as the 🎹 ＋ strip under it allows, at rest and in a run alike, so nothing moves when a run starts.
     * Half the spare over the part, less where the strip would not fit under it; with no spare, the top.
     */
    fun fluteTop(inner: Float, scale: Float, needed: Float, under: Float): Float {
        val spare = inner - flute(scale, needed, under)
        return minOf(spare / 2, spare - SOLO_ROOM).coerceAtLeast(0f)
    }

    /** A duet's page: the flute's half, the band between, the piano's half. */
    data class Split(val flute: Float, val divider: Float, val piano: Float)

    /**
     * How a page [inner] tall shares its room between the flute at [scale] (with [needed] over it and [under] under it), the
     * band and the piano's card: each part its content and half the spare, so each stands in the middle of its half.
     * A page with no spare (it scrolls) gives each part its content.
     */
    fun split(inner: Float, scale: Float, needed: Float, under: Float): Split {
        val flute = flute(scale, needed, under)
        val spare = maxOf(0f, inner - flute - DUET_ROOM)
        return Split(flute + spare / 2, BAND, PianoGeometry.CARD + spare / 2)
    }

    /** A hundredth of a dp over is float rounding, not a page too tall. */
    private const val FLOAT_SLACK = 0.01f
}
