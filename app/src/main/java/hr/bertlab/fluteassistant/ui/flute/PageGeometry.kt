// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_HEIGHT
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.ui.common.StagePadding
import hr.bertlab.fluteassistant.ui.common.TabPaddingHeight

/**
 * The first screen's page (since 2026-12-10, spec `2026-12-10-flute-tab-redesign-design.md`, "The page's size"; plan, call 4),
 * in plain dp: one card under the row of the knob and the tune's tab ([ROW]), holding the flute and, with a piano, the piano's
 * half under it. Upright it ends [PAGE_TO_PLAY] over Play; on a phone on its side (since stage 5, 2026-12-11) at the tab's
 * margin, with Play and Listen to me in a column beside it.
 *
 * The staves are drawn at the largest size at which every screen holds its content in the page's inside, capped at today's
 * running sizes ([StaffGeometry.runningScale] alone, [StaffGeometry.duetCap] with a piano). Upright never under [LEAST_SCALE]
 * (or the cap, where that is less), below which the screen scrolls, and the piano's lines are Play's card
 * ([PianoGeometry.CARD]). On its side both parts are always in view (the user's yes to the fifth drawing of stage 5): the
 * piano's lines at what they need at their least gap ([PianoGeometry.sidewaysHeight]) and the flute as large as both then
 * allow, never under [SIDEWAYS_LEAST]. There is no running parameter: at rest and in a run the page is the same, so nothing
 * resizes when a run starts (but Listen to me of a tune with a piano, whose page is a flute-only tune's,
 * `FluteUiState.showsPiano`, since 2026-12-11). The flute's part holds the names' and marks' rows
 * ([StaffGeometry.TOTAL_HEIGHT]), the names blank at rest; on its side with a piano it has no names row ([namesRow], since
 * 2026-12-11, the user's pick A), and beside the piano, upright or on its side, no marks row ([marksRow], the same evening,
 * the user: "give it to music"): that room goes to the music. Since 2026-12-11 the page holds only the music: the run's words and a
 * refused file's stand in the row's place, and Listen to me shows no fingering (the user: "fingering on these screen can be
 * dropped"), so with the flute alone the most it holds is the flute's part and the 🎹 ＋ strip, at rest.
 */
internal object PageGeometry {
    /** The knob and its shadow. */
    const val SPEED_ROW = StaffGeometry.CORNER_BUTTON + StaffGeometry.CORNER_SHADOW

    /** The air between the knob's shadow and the page (stage 5, the user: "metronome is maybe to close"). */
    const val ROW_AIR = 8f

    /** The row over the page: the knob and its air, or the words; writing's top row of the tabs and ✓ OK is as tall. */
    const val ROW = SPEED_ROW + ROW_AIR

    /** The air between the page and the Play row. */
    const val PAGE_TO_PLAY = 16f

    /** With a piano, the band between the halves: the divider, and in Play the piano's key over its middle. */
    const val BAND = 28f

    /** The small flat picture of a part, 🪈 or 🎹, at its top left with a piano. */
    const val CORNER_PICTURE = 32f

    /** The air nothing drawn comes within of a corner picture. */
    const val CORNER_AIR = 4f

    /**
     * On a phone on its side, with a piano, the room at the parts' left where the corner pictures and the nap keys stand
     * (stage 5, ruling R2): a nap key, [CORNER_KEY] across, standing out of the flat picture's place by half the difference,
     * and [CORNER_AIR]. At the sideways scale the clef's tip and the first step would stand under them.
     */
    const val GUTTER = CORNER_KEY - (CORNER_KEY - CORNER_PICTURE) / 2 + CORNER_AIR

    /** The dashed 🎹 ＋ strip at the foot of a page with the flute alone. */
    const val PIANO_STRIP = 48f

    /** The least scale before the screen scrolls, upright. */
    const val LEAST_SCALE = 0.8f

    /**
     * The least on a phone on its side (stage 5, ruling R3). With no names row and no marks row in a duet (since 2026-12-11)
     * a duet up to c⁴ with marks on a phone 360 dp tall is drawn at 0.38, and a plain tune over a piano crowding its lines
     * (150) at 0.35; the two together go under it, and the screen scrolls 16 dp.
     */
    const val SIDEWAYS_LEAST = 0.3f

    /** The Play row and its shadow. */
    private const val PLAY_ROW = BIG_ACTION_HEIGHT + BIG_ACTION_DEPTH

    /**
     * The page's inside upright in a tab [tabHeight] tall: the tab less its padding, the row, the gap over Play, the Play row
     * and its shadow, and the page's own padding. 391 on the least tab (618), 424 on an A55 (651).
     */
    fun pageInner(tabHeight: Float): Float =
        tabHeight - TabPaddingHeight.value - ROW - PAGE_TO_PLAY - PLAY_ROW - StagePadding.value * 2

    /**
     * The page's inside on a phone on its side in a tab [tabHeight] tall: the tab less its margins over and under, the row and
     * the page's own padding. 245 on a phone 360 dp tall, 296 on an A55 (411).
     */
    fun sidewaysInner(tabHeight: Float): Float =
        tabHeight - SidewaysGeometry.MARGIN * 2 - ROW - StagePadding.value * 2

    /** The flute's part at [scale]: the staff with [needed] over it, [under] under it, its names' row ([namesRow]) and its marks'. */
    fun flute(scale: Float, needed: Float, under: Float, namesRow: Boolean, marksRow: Boolean = true): Float =
        (StaffGeometry.totalHeight(namesRow, marksRow) + needed + under) * scale

    /**
     * Whether the flute's part has its marks row: only on a page with no piano ([piano] null), upright or on its side (since
     * 2026-12-11, the user: "give it to music"). The marks stand on Listen to me's page alone, which never shows the piano
     * (`FluteUiState.showsPiano`), so beside the piano the row was always empty.
     */
    fun marksRow(piano: Float?): Boolean = piano == null

    /** What the flute alone has under its part: the 🎹 ＋ strip, at rest (in a run its room is the page's air). */
    private const val SOLO_ROOM = PIANO_STRIP

    /** What a page holds under the flute: with a piano whose lines are [piano] tall, the band and them; alone, the strip. */
    private fun room(piano: Float?): Float = if (piano != null) BAND + piano else SOLO_ROOM

    /**
     * The scale the staves are drawn at in a page [inner] tall inside, for a tune that needs [needed] over its staff and
     * [under] under it, with a piano whose lines are [piano] tall (null: the flute alone): the largest at which the flute and
     * the strip fit, or with a piano the flute, the band and the piano's lines, between the least (upright [LEAST_SCALE], on
     * its side, [sideways], [SIDEWAYS_LEAST]; or the cap, where that is less) and the cap.
     */
    fun scale(inner: Float, needed: Float, under: Float, piano: Float?, sideways: Boolean = false): Float {
        val cap = if (piano != null) StaffGeometry.duetCap(needed) else StaffGeometry.runningScale(needed)
        val height = StaffGeometry.totalHeight(namesRow(piano, sideways), marksRow(piano)) + needed + under
        val most = (inner - room(piano)) / height
        return most.coerceIn(minOf(if (sideways) SIDEWAYS_LEAST else LEAST_SCALE, cap), cap)
    }

    /** Whether the page's content at its [scale] fits its inside; false: the screen scrolls. */
    fun fits(inner: Float, needed: Float, under: Float, piano: Float?, sideways: Boolean = false): Boolean {
        return content(scale(inner, needed, under, piano, sideways), needed, under, piano, namesRow(piano, sideways)) <= inner + FLOAT_SLACK
    }

    /**
     * Whether the flute's part has its names row: everywhere but on its side with a piano (since 2026-12-11, the user's pick
     * A; the stage 5 review found a duet's names cut there), where its room goes to the music. One rule on every page: a
     * tablet's taller page too, where weighing whole names against the page made the row come and go with the tune (the
     * review of the same day). Without it the page is the same at rest and in Play.
     */
    fun namesRow(piano: Float?, sideways: Boolean): Boolean = !(sideways && piano != null)

    /**
     * The page's content at [scale]: the flute (its names row, [namesRow], and its marks row, [marksRow]: none beside the
     * piano), then the strip, or with a piano [piano] tall the band and its lines.
     */
    fun content(scale: Float, needed: Float, under: Float, piano: Float?, namesRow: Boolean, marksRow: Boolean = marksRow(piano)): Float =
        flute(scale, needed, under, namesRow, marksRow) + room(piano)

    /**
     * How far down a page [inner] tall the flute alone's part stands (since 2026-12-11, the user's "distribute empty space"):
     * as near the middle as the 🎹 ＋ strip under it allows, at rest and in a run alike, so nothing moves when a run starts.
     * Half the spare over the part, less where the strip would not fit under it; with no spare, the top.
     */
    fun fluteTop(inner: Float, scale: Float, needed: Float, under: Float): Float {
        val spare = inner - flute(scale, needed, under, namesRow = true)
        return minOf(spare / 2, spare - SOLO_ROOM).coerceAtLeast(0f)
    }

    /** A duet's page: the flute's half, the band between, the piano's half. */
    data class Split(val flute: Float, val divider: Float, val piano: Float)

    /**
     * How a page [inner] tall shares its room between the flute at [scale] (with [needed] over it and [under] under it), the
     * band and the piano's lines, [piano] tall: each part its content (the flute's with its names row, [namesRow], or none,
     * and no marks row, [marksRow]) and half the spare, so each stands in the middle of its half. A page with no spare (it
     * scrolls) gives each part its content.
     */
    fun split(inner: Float, scale: Float, needed: Float, under: Float, piano: Float, namesRow: Boolean): Split {
        val flute = flute(scale, needed, under, namesRow, marksRow(piano))
        val spare = maxOf(0f, inner - flute - BAND - piano)
        return Split(flute + spare / 2, BAND, piano + spare / 2)
    }

    /** A hundredth of a dp over is float rounding, not a page too tall. */
    private const val FLOAT_SLACK = 0.01f
}
