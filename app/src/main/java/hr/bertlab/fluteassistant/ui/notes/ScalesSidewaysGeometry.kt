// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.unit.Dp
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.ui.common.FingeringGeometry
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import kotlin.math.floor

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
     * What the staff is given beside the words: five columns of notes under a key of two signs (its 10 dp margin, the clef and two
     * signs and their air, the slot's pill, and 5 x [ScaleStaffGeometry.COLUMN_STEP], which is 334 dp) and 6 dp over, so that what a
     * layout rounds away does not cost the fifth. The words take the rest, between [TEXT_LEAST] and [TEXT_MOST].
     */
    const val STAFF_WANT = 340f

    /** The words' least: the chart's 205 dp, the tuner's least, which Hold keeps beside its balloon, so a fingering after a second miss is as big as there. */
    const val TEXT_LEAST = SidewaysGeometry.FINGERING_MIN

    /** The words' most, the chart's own full width: the tuner's sideways chart (and Hold's). */
    const val TEXT_MOST = FingeringGeometry.WIDTH

    /** The dots' strip across the card's foot: the dots' own 32 and 4 under them. */
    const val FOOT = ScaleStaffGeometry.DOTS_HEIGHT + 4f

    /**
     * What the dots' strip keeps free of the card's inside either side (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "The
     * new kinds in a round"): a round of 49 dots fills the room it is given, and the card's corners are 32 dp round. The lowest dots
     * stand 7.5 dp over the card's foot, where the outline's inside curve is 9.5 dp in from the card's inside edge, so a dot at the
     * row's end clears it by 6 dp. A row that fits (two octaves of a scale, 287 dp) is centred and never reaches it.
     */
    const val FOOT_SIDE = 16f

    /** The room the dots' row has across the foot of a card [inner] wide inside: what [FOOT_SIDE] either side leaves. */
    fun dotsRoom(inner: Float): Float = inner - 2 * FOOT_SIDE

    /**
     * Whether the staff goes over the words, full width, instead of beside them: where a card [inner] wide cannot give the staff its
     * [STAFF_WANT] and the words their [TEXT_LEAST] (a card under 567 dp inside; 640 x 360's is 426, 800 x 360's 586).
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

    /** The picker's side room and its title's height; the rest of its rows are the upright picker's. */
    const val TITLE_HEIGHT = 40f

    /**
     * Down the picker's card: the top room (the stickers' stars hang over the first row), the title, a [ScalesPickerGeometry.GROUP_GAP] under
     * it and between the two sticker rows, [ScalesPickerGeometry.FORMS_GAP] at least (upright's, so the chips' tap areas never meet the
     * stickers'; 2026-12-07), the row of chips Minor as, the bottom room, and each sticker row's shadow (the rule and the rows Play and How
     * far went on 2026-12-04). What is left of the card's height goes to the stickers, between [ScalesPickerGeometry.MIN_KEY_HEIGHT] and
     * [ScalesPickerGeometry.MAX_KEY_HEIGHT].
     */
    private val FIXED_HEIGHT: Float =
        ScalesPickerGeometry.TOP_PAD.value + TITLE_HEIGHT + 2 * ScalesPickerGeometry.GROUP_GAP.value +
            ScalesPickerGeometry.FORMS_GAP.value + ScalesPickerGeometry.CHIP_ROW.value +
            ScalesPickerGeometry.BOTTOM_PAD.value + 2 * NoteKeyDepth.value

    /**
     * The stickers' grid in a card [width] x [height] inside: the nine majors in one line and the eight minors in one under it,
     * each as wide as the room beside the label gives (at most [ScalesPickerGeometry.MAX_KEY_WIDTH]: 34 dp at 640, 51 at 800, 56 at 915)
     * and as tall as the height left allows, in whole dp.
     */
    fun pickerKeys(width: Float, height: Float): ScalesPickerGeometry.Keys {
        val columns = ScaleKey.MAJORS.size
        // The upright picker's own sums, in whole dp here: a line of nine rounds each child to whole pixels ([ROW_SLACK]).
        val keyWidth = floor(ScalesPickerGeometry.keyWidth(ScalesPickerGeometry.across(Dp(width)), columns).value)
            .coerceIn(1f, ScalesPickerGeometry.MAX_KEY_WIDTH.value)
        val keyHeight = floor((height - FIXED_HEIGHT) / 2)
            .coerceIn(ScalesPickerGeometry.MIN_KEY_HEIGHT.value, ScalesPickerGeometry.MAX_KEY_HEIGHT.value)
        return ScalesPickerGeometry.Keys(columns, Dp(keyWidth), Dp(keyHeight))
    }

    /**
     * What a layout rounds up: each of the nineteen children of a sticker line (the label, a gap, nine stickers and eight gaps between)
     * is rounded to whole pixels, up to half a pixel each, and at the 1.5 px a dp of the 800 x 360 test window that was 5.3 dp, which
     * squeezed the ninth major to 46 dp for 51 (found by the picker's first test). The picker's column is this much wider than its line, and
     * the chips leave it free at their end, so that they end where the stickers do; the screen moves the column half of it
     * right, so that the line stands in the middle of the card. The room for it is the [ScalesPickerGeometry.SIDE_PAD] either side that
     * [pickerKeys] keeps free.
     */
    const val ROW_SLACK = 12f

    /** The width of the picker's column: a sticker line ([ScalesPickerGeometry.rowWidth]) and [ROW_SLACK]. */
    fun pickerRowWidth(keys: ScalesPickerGeometry.Keys): Float = ScalesPickerGeometry.rowWidth(keys).value + ROW_SLACK

    /** The emoji before a level's title in Pick's card on its side (the four pictures' 🎒, a page's own), a picture in dp. */
    const val TITLE_EMOJI = 30f

    /**
     * Pick's four pictures on its side (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "Pick": one row of four, as the grid's
     * tiles stand on their side): the row [PICTURES_SIDE] in from the card's inside, the tiles [PICTURES_GAP] apart in it
     * ([tileWidth]), each with [SIDEWAYS_TILE_AIR] of air across inside its outline. Tighter than upright's (14, 12 and
     * [ScalesPickerGeometry.TILE_AIR], 8 dp) and the grid's (8, 12 and 10), because the column takes its share of the width: on the
     * cutout's 595 dp phone (a card 381 dp inside) a tile is 85 dp and its word has 67, where the longest, "Septakordi" and "Kromatske",
     * need 62 at the 12 dp floor (`WordFloor`). The emoji stands over the word on its side ([TILE_EMOJI]): beside it, "🔻 Septakordi"
     * needs 80 dp at the floor, more than a tile at 640 or 595 dp gives.
     */
    const val PICTURES_SIDE = 8f
    const val PICTURES_GAP = 8f
    const val SIDEWAYS_TILE_AIR = 6f

    /** The emoji over a tile's word on its side, a picture in dp: about as large as the upright tile's emoji in its 20 sp word. */
    const val TILE_EMOJI = 24f

    /**
     * A tile's width in the row of four [row] wide (the card's inside less the [PICTURES_SIDE] the screen pads either side): a quarter of it,
     * the gaps taken off. The screen asks it of its row's own width and sizes the tiles' beads and pictures by it.
     */
    fun tileWidth(row: Float): Float {
        val tiles = ScaleKind.entries.size
        return (row - (tiles - 1) * PICTURES_GAP) / tiles
    }

    /** The room a [tile] wide gives its word and its picture: the tile less its outline and its air, each side. */
    fun tileWordRoom(tile: Float): Float = tile - 2 * OutlineWidth.value - 2 * SIDEWAYS_TILE_AIR

    /**
     * How many times its upright size ([ScalesPickerGeometry.TILE_PICTURE]) a [tile]'s picture is drawn: as wide as the word's room, between
     * the grid's [SidePictureLeast] and [SidePictureMost] (a tile no wider than its outline and air would ask for a density of nothing or
     * less, which is an error). The picture is drawn whole at that size, as the grid's sideways pictures are ([PictureAtScale]), so a narrow
     * tile's heads and sharps keep their room from each other: 1.36 times at 915 dp, 1.14 at 800, 0.75 at 640 and 0.65 at 595.
     */
    fun tilePictureScale(tile: Float): Float =
        minOf(SidePictureMost, tileWordRoom(tile) / ScalesPickerGeometry.TILE_PICTURE.width.value).coerceAtLeast(SidePictureLeast)
}
