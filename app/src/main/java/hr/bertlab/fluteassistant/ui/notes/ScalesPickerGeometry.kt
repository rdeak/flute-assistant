// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.BigActionHeight
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import kotlin.math.floor

/**
 * The scales picker's numbers (2026-12-03, `ScalesPicker.kt`), counted in one place so the card's height is exact: the picker
 * has to fit the notes tab at its minimum (602 dp tall, 430 dp of card once the dots stand aside) with nothing scrolling.
 *
 * Since 2026-12-04 (spec `2026-12-04-scales-lighter-pick-design.md`, "Pick") the picker is four pictures ([PICTURES_MIN_HEIGHT],
 * `ScalePictures.kt`) and a page for each kind ([keys], [minHeight]). Down a page's card: [TOP_PAD] (room for the stars that hang 10
 * dp over the first row's keys, clear of the card's 3 dp outline), its stickers, a [SECTION_GAP] at least, OK (the app's 84 dp big
 * button, with its shadow), and [BOTTOM_PAD]. The scales' page and the arpeggios' have the nine majors and the eight minors, wrapping
 * under each other beside their labels, and the scales' page the row of chips Minor as under them, [FORMS_GAP] apart (their tap areas
 * never meet); the two short pages stand each line under its label ([OVER_LABEL]): the chromatic scales' one line of four, the sevenths'
 * lines of three and one, [SHORT_GROUP_GAP] apart. The stickers take what height is left, between [MIN_KEY_HEIGHT] and [MAX_KEY_HEIGHT]
 * (the notes picker's keys are 50 tall, the drawing's 44): the most from a card of 382 dp on the scales' page, so at the tab's minimum
 * too, where the card is 430 dp tall, since the rows Play and How far and the rule went (2026-12-04; 36 dp there until then). The card's
 * width sets how many stand in a line and how wide each is, the same width on every page.
 */
internal object ScalesPickerGeometry {

    /** A sticker line's way across: the sides' room, the label's column and its gap to the stickers, the gap between stickers. */
    val SIDE_PAD = 14.dp
    val LABEL_WIDTH = 46.dp
    val LABEL_GAP = 6.dp
    val KEY_GAP = 5.dp

    /** Down the card. */
    val TOP_PAD = 13.dp
    val BOTTOM_PAD = 6.dp
    val SECTION_GAP = 6.dp
    val LINE_GAP = 5.dp
    val GROUP_GAP = 10.dp

    /**
     * A chip, its shadow, and how much taller than its row a chip takes taps (half of it above and half below, as when three rows
     * of chips stood this far apart, until 2026-12-04); and OK as every screen's big button is, with its shadow.
     */
    val CHIP_HEIGHT = 32.dp
    val CHIP_DEPTH = 3.dp
    val CHIP_ROW_GAP = 6.dp

    /**
     * A row of chips is a chip and its shadow tall; its label's room is as tall. The scales' page's lower part, upright and on its side,
     * is one: Minor as.
     */
    val CHIP_ROW = CHIP_HEIGHT + CHIP_DEPTH

    /** The least a tap target is, either way: the platform's own. Every sticker and chip takes taps in at least this (`HitAreas`). */
    val MIN_TOUCH = 48.dp

    /**
     * How far past its drawing a tap still takes a thing, over and under it (`HitAreas`, `ScalesPicker.kt`). A key page's sticker reaches
     * half the room to the next line, its shadow's and [LINE_GAP] (4.5 dp), so two lines' areas meet halfway; that holds for a sticker 39 dp
     * tall or more, whose area is then taller than [MIN_TOUCH] (the key pages' stickers are 46 dp wherever the tab is its least or taller).
     * A chip reaches what [MIN_TOUCH] leaves of its [CHIP_HEIGHT] (8 dp), as its row and [CHIP_ROW_GAP] come to less.
     */
    val STICKER_REACH = (NoteKeyDepth + LINE_GAP) / 2
    val CHIP_REACH = (maxOf(MIN_TOUCH, CHIP_ROW + CHIP_ROW_GAP) - CHIP_HEIGHT) / 2

    /**
     * What a layout may round the gap between the stickers and the chips by: the sticker, its line and the gap under it each come to whole
     * pixels, up to half a pixel each, which is a dp and a half where a dp is a pixel and less on every phone.
     */
    val ROUNDING_ROOM = 1.5.dp

    /**
     * The gap between the minors' stickers and the row of chips Minor as under them (2026-12-07): their tap areas never meet, at any
     * density, so a tap just over a chip takes the chip and one just under a sticker the sticker. It is a sticker's [STICKER_REACH] and a
     * chip's [CHIP_REACH], less the shadow's room under the stickers' last line, which stands between them already, and [ROUNDING_ROOM]:
     * 10 dp. With [SECTION_GAP]'s 6 the two areas met by 2.5 dp, and on the emulator a tap 6 dp over "natural" took the C minor sticker
     * 3.9 dp over it, the nearer.
     */
    val FORMS_GAP = STICKER_REACH + CHIP_REACH - NoteKeyDepth + ROUNDING_ROOM
    val OK_HEIGHT = BigActionHeight
    val OK_DEPTH = BIG_ACTION_DEPTH.dp

    /** A sticker's least and most size: a key a finger can press, and the drawing's. */
    val MIN_KEY_WIDTH = 40.dp
    val MAX_KEY_WIDTH = 56.dp
    val MIN_KEY_HEIGHT = 34.dp
    val MAX_KEY_HEIGHT = 46.dp

    /**
     * A short page's label over its line (2026-12-04: "Diminished, start on" is too long for the [LABEL_WIDTH] column): its room at
     * most, which a label at twice the text fills and shrinks into; the gap under it, the stars' 10 dp hang ([NoteKeyOverhang]), so a
     * learned sticker's star stays off the label's words; the room between the sevenths' two lines and their labels (the drawing's 18);
     * and how far the label and its line stand in from the card's side room (the drawing's 26 dp from the card's edge).
     */
    val OVER_LABEL = 30.dp
    val OVER_LABEL_GAP = NoteKeyOverhang
    val SHORT_GROUP_GAP = 18.dp
    val SHORT_INDENT = 12.dp

    /** The stickers' grid: [columns] to a line, each [width] by [height]. */
    data class Keys(val columns: Int, val width: Dp, val height: Dp)

    /** The room for the stickers across, beside the label: what a card [width] wide leaves (the sideways picker counts with it too). */
    fun across(width: Dp): Dp = width - 2 * SIDE_PAD - LABEL_WIDTH - LABEL_GAP

    /** Lines of stickers when [columns] stand in a line: the majors', then the minors'. */
    private fun lines(columns: Int): Int = lineCount(ScaleKey.MAJORS.size, columns) + lineCount(ScaleKey.MINORS.size, columns)

    private fun lineCount(keys: Int, columns: Int) = (keys + columns - 1) / columns

    /** A sticker's width when [columns] of them share the room [across], the gaps between taken off. */
    fun keyWidth(across: Dp, columns: Int): Dp = (across - KEY_GAP * (columns - 1)) / columns

    /** A sticker line's width: the label, its gap and the stickers of [keys] with the air between. */
    fun rowWidth(keys: Keys): Dp = LABEL_WIDTH + LABEL_GAP + keys.columns * keys.width + (keys.columns - 1) * KEY_GAP

    /** Everything down a page's card but its stickers and its own rows: pads, OK, and a gap at least between the stickers and OK. */
    private val FRAME = TOP_PAD + SECTION_GAP + OK_HEIGHT + OK_DEPTH + BOTTOM_PAD

    /** Everything down the scales' page but the stickers' own heights: the frame, and the row of chips [FORMS_GAP] under the stickers. */
    private val FIXED = FRAME + FORMS_GAP + CHIP_ROW

    /**
     * What the two key pages' stickers take down the card at [height] each, with [columns] to a line: their depth under each, the gaps,
     * the group's gap.
     */
    private fun stickersAt(height: Dp, columns: Int): Dp {
        val lines = lines(columns)
        return lines * (height + NoteKeyDepth) + (lines - 2) * LINE_GAP + GROUP_GAP
    }

    /** The lengths of a short page's lines, each under its label, as the page has them ([shortLines], `ScalesPicker.kt`). */
    private fun shortLineLengths(kind: ScaleKind): List<Int> = shortLines(kind).map { it.items.size }

    /** What a short page's lines take down the card at [height] a sticker: each its label's room, the gap, the sticker and its depth; gaps between. */
    private fun shortAt(height: Dp, kind: ScaleKind): Dp {
        val groups = shortLineLengths(kind).size
        return groups * (OVER_LABEL + OVER_LABEL_GAP + height + NoteKeyDepth) + (groups - 1) * SHORT_GROUP_GAP
    }

    /** What [kind]'s page takes down the card with its stickers [height] tall and [columns] to a key page's line. */
    private fun pageAt(kind: ScaleKind, height: Dp, columns: Int): Dp = when {
        !kind.isKeyPage -> FRAME + shortAt(height, kind)
        kind.hasForms -> FIXED + stickersAt(height, columns)
        else -> FRAME + stickersAt(height, columns)
    }

    /** The key pages' columns for a card [width] wide: six to a line where that leaves each [MIN_KEY_WIDTH] wide, five where it does not. */
    private fun columns(width: Dp): Int = if (keyWidth(across(width), 6) >= MIN_KEY_WIDTH) 6 else 5

    /** How many of a page's stickers stand in a line: a key page's [columns], a short page's longest line. */
    private fun lineLength(kind: ScaleKind, width: Dp): Int = shortLineLengths(kind).maxOrNull() ?: columns(width)

    /**
     * The scales' page's grid for a picker [room] big: six stickers to a line where that leaves each [MIN_KEY_WIDTH] wide (the drawing's,
     * on a 411 dp phone), five where it does not (a 360 dp one), each as wide as the room gives, at most [MAX_KEY_WIDTH]; and as tall as
     * the height left allows, in whole dp, between [MIN_KEY_HEIGHT] and [MAX_KEY_HEIGHT].
     */
    fun keys(room: DpSize): Keys = keys(ScaleKind.SCALE, room)

    /**
     * [kind]'s page's grid for a picker [room] big: its stickers as wide as the scales' page has them (the key pages' columns set it, so
     * a sticker is one size on every page, as the drawing has them), each line as long as the page's ([lineLength]), and as tall as the
     * height its page leaves allows, in whole dp, between [MIN_KEY_HEIGHT] and [MAX_KEY_HEIGHT].
     */
    fun keys(kind: ScaleKind, room: DpSize): Keys {
        val columns = columns(room.width)
        val width = keyWidth(across(room.width), columns).coerceAtMost(MAX_KEY_WIDTH)
        val rows = if (kind.isKeyPage) lines(columns) else shortLineLengths(kind).size
        val spare = room.height - pageAt(kind, 0.dp, columns)
        val height = floor((spare / rows).value).dp.coerceIn(MIN_KEY_HEIGHT, MAX_KEY_HEIGHT)
        return Keys(lineLength(kind, room.width), width, height)
    }

    /** The least height the scales' page needs, stickers at [MIN_KEY_HEIGHT]: under it the page scrolls. */
    fun minHeight(room: DpSize): Dp = minHeight(ScaleKind.SCALE, room)

    /** The least height [kind]'s page needs, stickers at [MIN_KEY_HEIGHT]: under it the page scrolls. */
    fun minHeight(kind: ScaleKind, room: DpSize): Dp = pageAt(kind, MIN_KEY_HEIGHT, columns(room.width))

    /**
     * The four pictures (2026-12-04, `ScalePictures`): two tiles to a row, [TILE_GAP] apart across and [TILE_GAP] down (a tile's own
     * shadow under it, [TILE_DEPTH]), over OK. A tile's inside, top to bottom: its picture [TILE_PICTURE] (a small staff, as wide as the
     * tile gives up to its width), its word in a line of [TILE_WORD_LINE] at most (the word shrinks into it at large text), and the
     * beads, [TILE_BEAD] across and [TILE_BEAD_GAP] apart, [TILE_INNER_GAP] between the three, [TILE_AIR] from the outline across
     * and [TILE_AIR_DOWN] down.
     */
    val TILE_GAP = 12.dp
    val TILE_DEPTH = 5.dp
    val TILE_PICTURE = DpSize(104.dp, 50.dp)
    val TILE_WORD_LINE = 28.dp
    val TILE_BEAD = 20.dp
    val TILE_BEAD_GAP = 4.dp
    val TILE_INNER_GAP = 6.dp
    val TILE_AIR = 8.dp
    val TILE_AIR_DOWN = 6.dp

    /** The least a tile is tall, its shadow under it: its outline, its air, the picture, the word's line and the beads with the gaps between. */
    val TILE_MIN_HEIGHT =
        2 * OutlineWidth + 2 * TILE_AIR_DOWN + TILE_PICTURE.height + TILE_WORD_LINE + TILE_BEAD + 2 * TILE_INNER_GAP + TILE_DEPTH

    /** A tile's width in a picker [width] wide: two across between the side rooms, [TILE_GAP] between them. */
    fun tileWidth(width: Dp): Dp = (width - 2 * SIDE_PAD - TILE_GAP) / 2

    /**
     * How many beads a tile [tileWidth] wide holds inside its outline and [air] (upright's [TILE_AIR], or a tile's on its side), the plain
     * "…" one counted: six on a 411 dp phone and five on a 360 dp one (five things and "…", four and "…", as the approved drawing has them),
     * never fewer than two (a bead and the plain one).
     */
    fun tileBeads(tileWidth: Dp, air: Dp = TILE_AIR): Int {
        val room = tileWidth - 2 * OutlineWidth - 2 * air
        return floor(((room + TILE_BEAD_GAP) / (TILE_BEAD + TILE_BEAD_GAP))).toInt().coerceAtLeast(2)
    }

    /** The least height the four pictures need, each tile at [TILE_MIN_HEIGHT], whatever the card's width: under it they scroll. */
    val PICTURES_MIN_HEIGHT = TOP_PAD + 2 * TILE_MIN_HEIGHT + TILE_GAP + SECTION_GAP + OK_HEIGHT + OK_DEPTH + BOTTOM_PAD
}
