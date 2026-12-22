// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.ui.common.FingeringGeometry
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry

/**
 * The scales game's numbers on a phone on its side (2026-12-03, `ScalesSideways.kt`), in dp as plain floats, so the JVM tests pin
 * them. Everything is counted from the card's inside: the page's card less its outline (3 dp each side), which is what the
 * screens' `BoxWithConstraints` measure. The three phones the layout is drawn for are 915 x 411, 800 x 360 and 640 x 360 dp, whose
 * cards are 683 x 395, 592 x 344 and 432 x 344, and 677 x 389, 586 x 338 and 426 x 338 inside.
 */
internal object ScalesSidewaysGeometry {

    /** The card's padding right of the words, and the air between the staff and the words. */
    const val SIDE = 10f
    const val GAP = 12f

    /**
     * What the staff is given beside the words: four columns of notes under a key of two signs at the 16 dp staff space of 2026-12-08
     * (its 10 dp margin, the clef and two signs and their air, the slot's 56.4 dp, and 4 x [ScaleStaffGeometry.COLUMN_STEP], which
     * is 339.9 dp) and 6 dp over, so that what a layout rounds away does not cost the fourth. The words take the rest, between
     * [TEXT_LEAST] and [TEXT_MOST]. It was 340 for five columns at 10 dp.
     */
    const val STAFF_WANT = 346f

    /** The words' least: the chart's 205 dp, the tuner's least, which Hold keeps beside its balloon, so a fingering after a second miss is as big as there. */
    const val TEXT_LEAST = SidewaysGeometry.FINGERING_MIN

    /** The words' most, the chart's own full width: the tuner's sideways chart (and Hold's). */
    const val TEXT_MOST = FingeringGeometry.WIDTH

    /**
     * The dots' strip across the card's foot: the dots' own [ScaleStaffGeometry.DOTS_HEIGHT], 40 dp, and 4 under them (36 dp until
     * 2026-12-08, for the 32 dp row). The row stands in the middle of it, 2 dp clear above and under, and the lowest dot has 2 dp of air
     * under it in the row ([ScaleStaffGeometry.dotCenterY]): its foot is 4 dp over the card's. The staff's height on a phone with the
     * words under it is what this takes off the card: 218 dp on 640 x 360, which gives the tallest round (places 1 to 20) a line gap of
     * 15.6 dp, not 16.
     */
    const val FOOT = ScaleStaffGeometry.DOTS_HEIGHT + 4f

    /**
     * What the dots' strip keeps free of the card's inside either side (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "The
     * new kinds in a round"; worked out again 2026-12-08 for the 12 dp dot, spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`,
     * "The dots"): a longer round's row fills the room it is given, and the card's corners are round. The card is `StageShape`
     * (`ui/common/Stage.kt`), 32 dp round, and its 3 dp outline is drawn inside it, so the curve the dots must clear is a circle of 29 dp,
     * its middle 29 dp in from the card's inside edge and 29 dp up from its foot. A dot at the row's end, at its lowest (a round's first
     * note stands at the foot of the hill, and its last too, bar a dominant seventh's), has its middle [FOOT_SIDE] and a radius in from the
     * edge and 4 dp and a radius over the foot. How far its edge stands from the curve is 29 dp less the distance from the curve's middle to
     * the dot's middle, less the dot's radius:
     *
     * - the 7 dp dot of 2026-12-04 at 16 dp: middle (19.5, 7.5), 29 - 23.51 - 3.5 = 1.99 dp (the 6.5 dp of air across at the height of its
     *   middle, which this comment called 6 dp until 2026-12-08, is not the nearest the dot comes);
     * - a 12 dp dot at 16 dp: middle (22, 10), 29 - 20.25 - 6 = 2.75 dp, more than the 7 dp dot had;
     * - a 12 dp dot would keep 1.99 dp down to 14.04 dp, but a row that fills its room has dots of 7 dp at its end wherever the round is long
     *   (49 dots on 640 x 360), and at 15 dp they would stand 1.57 dp from the curve, nearer than before.
     *
     * So 16 dp stays: a bigger dot clears the corner by more, and the smaller ones are as near as they were. `ScalesSidewaysGeometryTest`
     * pins the sum.
     */
    const val FOOT_SIDE = 16f

    /** The room the dots' row has across the foot of a card [inner] wide inside: what [FOOT_SIDE] either side leaves. */
    fun dotsRoom(inner: Float): Float = inner - 2 * FOOT_SIDE

    /**
     * Whether the staff goes over the words, full width, instead of beside them: where a card [inner] wide cannot give the staff its
     * [STAFF_WANT] and the words their [TEXT_LEAST] (a card under 573 dp inside; 640 x 360's is 426, 800 x 360's 586).
     */
    fun stacked(inner: Float): Boolean = inner < STAFF_WANT + SIDE + GAP + TEXT_LEAST

    /**
     * The words' row when the staff is over them: the line (two lines of 28 sp) and the name, 76 dp tall like the line, with [ROW_SIDE] of
     * the card's side room either side (the staff's own margin, so the line starts where the clef does) and [ROW_GAP] between them. The room
     * is the line's: 153 dp beside the name's 205 at 600 dp wide, and less on the phone the app really gives, a 640 dp window less a camera
     * cutout (about 45 dp, taken off the tab's width after the window is called sideways): 595 dp wide, 148 for the line. The longest Croatian
     * line is then still set at a 25 dp font (30 dp a line) and more at twice the text, the bar `NotesSidewaysTest` holds every line to.
     */
    const val ROW_HEIGHT = 76f
    const val ROW_SIDE = 10f
    const val ROW_GAP = 8f

    /** The name's (or fingering's) width in that row: a share of the card, at least the chart's 205 dp and at most the tuner's chart. */
    fun nameWidth(inner: Float): Float = (inner * 0.45f).coerceIn(TEXT_LEAST, TEXT_MOST)

    /** The words' width in a card [inner] wide: what the staff's [STAFF_WANT] leaves, within [TEXT_LEAST] and [TEXT_MOST]. */
    fun textWidth(inner: Float): Float = (inner - SIDE - GAP - STAFF_WANT).coerceIn(TEXT_LEAST, TEXT_MOST)

    /** The staff's width in a card [inner] wide: what the words leave. */
    fun staffWidth(inner: Float): Float = inner - SIDE - GAP - textWidth(inner)

    /** The title over the four pictures and over the stickers, and the air between it and the tiles (and over it in the stickers' card). */
    const val TITLE_HEIGHT = 40f
    const val TITLE_GAP = 10f

    /**
     * The four pictures on its side: one row, as the grid's tiles stand there, the tiles [PICTURES_GAP] apart in it ([tileWidth]), each with
     * [SIDEWAYS_TILE_AIR] of air across inside its outline, tighter than the grid's (12 and 10), because the column takes its share of the
     * width: on the cutout's 595 dp phone the row is 387 dp and a tile 90, and its word has 72, where the longest, "Septakordi" and
     * "Kromatske", need 62 at the 12 dp floor (`WordFloor`). The emoji stands over the word on its side ([TILE_EMOJI]): beside it,
     * "🔻 Septakordi" needs 80 dp at the floor.
     */
    const val PICTURES_GAP = 8f
    const val SIDEWAYS_TILE_AIR = 6f

    /** The emoji over a tile's word on its side, a picture in dp: about as large as the upright tile's emoji in its 20 sp word. */
    const val TILE_EMOJI = 24f

    /** A tile's width in the row of four, [row] wide: a quarter of it, the gaps taken off. The screen sizes the tiles' pictures by it. */
    fun tileWidth(row: Float): Float {
        val tiles = ScaleKind.entries.size
        return (row - (tiles - 1) * PICTURES_GAP) / tiles
    }

    /** The room a [tile] wide gives its word and its picture: the tile less its outline and its air, each side. */
    fun tileWordRoom(tile: Float): Float = tile - 2 * OutlineWidth.value - 2 * SIDEWAYS_TILE_AIR

    /**
     * How many times its upright size (the grid's picture, [TilePictureWidth] wide) a [tile]'s picture is drawn: as wide as the word's room,
     * between the grid's least and most ([sidePictureScale]). It is drawn whole at that size ([PictureAtScale]), so a narrow tile's heads and
     * sharps keep their room from each other.
     */
    fun tilePictureScale(tile: Float): Float = sidePictureScale(tileWordRoom(tile), TilePictureWidth.value)
}
