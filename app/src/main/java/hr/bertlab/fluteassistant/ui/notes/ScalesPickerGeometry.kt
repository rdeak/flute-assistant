// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.ui.common.BIG_ACTION_DEPTH
import hr.bertlab.fluteassistant.ui.common.BigActionHeight
import kotlin.math.floor

/**
 * The scales picker's numbers (2026-12-03, `ScalesPicker.kt`), counted in one place so the card's height is exact: the picker
 * has to fit the notes tab at its minimum (602 dp tall, 430 dp of card once the dots stand aside) with nothing scrolling.
 *
 * Down the card: [TOP_PAD] (room for the stars that hang 10 dp over the first row's keys, clear of the card's 3 dp outline),
 * the stickers (nine majors and eight minors, wrapping under each other beside their labels), a [SECTION_GAP] at least, the
 * rule, the three rows of chips, OK (the app's 84 dp big button, with its shadow), and [BOTTOM_PAD]. The stickers take what
 * height is left, between [MIN_KEY_HEIGHT] and [MAX_KEY_HEIGHT] (the notes picker's keys are 50 tall, the drawing's 44): 36 dp
 * at the tab's minimum, where the card is 430 dp tall, and the most from a card of about 470 dp, which a phone like the
 * Galaxy A55's has (a tab of 653 dp). The card's width sets how many stand in a line and how wide each is.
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
    val RULE_HEIGHT = 2.dp

    /** A chip, its shadow, the gap between rows of them, and OK as every screen's big button is, with its shadow. */
    val CHIP_HEIGHT = 32.dp
    val CHIP_DEPTH = 3.dp
    val CHIP_ROW_GAP = 6.dp

    /** A row of chips is a chip and its shadow tall; its label's room is as tall. */
    val CHIP_ROW = CHIP_HEIGHT + CHIP_DEPTH

    /** The rule and the three rows of chips under it, with the gaps between the rows: the picker's lower part, upright and on its side. */
    val RULE_AND_CHIPS = RULE_HEIGHT + 3 * CHIP_ROW + 2 * CHIP_ROW_GAP
    val OK_HEIGHT = BigActionHeight
    val OK_DEPTH = BIG_ACTION_DEPTH.dp

    /** A sticker's least and most size: a key a finger can press, and the drawing's. */
    val MIN_KEY_WIDTH = 40.dp
    val MAX_KEY_WIDTH = 56.dp
    val MIN_KEY_HEIGHT = 34.dp
    val MAX_KEY_HEIGHT = 46.dp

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

    /** Everything down the card but the stickers' own heights: pads, rule, chips, OK, and a gap at least between the four parts. */
    private val FIXED = TOP_PAD + RULE_AND_CHIPS + OK_HEIGHT + OK_DEPTH + BOTTOM_PAD + 3 * SECTION_GAP

    /** What the stickers take down the card at [height] each, with [columns] to a line: their depth under each, the gaps, the group's gap. */
    private fun stickersAt(height: Dp, columns: Int): Dp {
        val lines = lines(columns)
        return lines * (height + NoteKeyDepth) + (lines - 2) * LINE_GAP + GROUP_GAP
    }

    /**
     * The grid for a picker [room] big: six stickers to a line where that leaves each [MIN_KEY_WIDTH] wide (the drawing's, on a
     * 411 dp phone), five where it does not (a 360 dp one), each as wide as the room gives, at most [MAX_KEY_WIDTH]; and as tall as
     * the height left allows, in whole dp, between [MIN_KEY_HEIGHT] and [MAX_KEY_HEIGHT].
     */
    fun keys(room: DpSize): Keys {
        val across = across(room.width)
        val columns = if (keyWidth(across, 6) >= MIN_KEY_WIDTH) 6 else 5
        val width = keyWidth(across, columns).coerceAtMost(MAX_KEY_WIDTH)
        val lines = lines(columns)
        val spare = room.height - FIXED - stickersAt(0.dp, columns)
        val height = floor((spare / lines).value).dp.coerceIn(MIN_KEY_HEIGHT, MAX_KEY_HEIGHT)
        return Keys(columns, width, height)
    }

    /** The least height the picker needs, stickers at [MIN_KEY_HEIGHT]: under it the picker scrolls. */
    fun minHeight(room: DpSize): Dp = FIXED + stickersAt(MIN_KEY_HEIGHT, keys(room).columns)
}
