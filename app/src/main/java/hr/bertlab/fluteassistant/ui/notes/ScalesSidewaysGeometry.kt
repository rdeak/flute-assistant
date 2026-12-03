// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.unit.Dp
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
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
    const val TEXT_LEAST = 205f

    /** The words' most, the tuner's sideways chart (and Hold's). */
    const val TEXT_MOST = 340f

    /** From this width on the line is the wide one (two lines at 40 sp); under it the narrow one (three at 28), as Hold's. */
    const val WIDE_ROOM = 300f

    /** The dots' strip across the card's foot: the dots' own 32 and 4 under them. */
    const val FOOT = ScaleStaffGeometry.DOTS_HEIGHT + 4f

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
     * it and between the two sticker rows, the rule with a [ScalesPickerGeometry.SECTION_GAP] either side, the three chip rows, the bottom room,
     * and each sticker row's shadow. What is left of the card's height goes to the stickers, between [ScalesPickerGeometry.MIN_KEY_HEIGHT]
     * and [ScalesPickerGeometry.MAX_KEY_HEIGHT].
     */
    private val FIXED_HEIGHT: Float =
        ScalesPickerGeometry.TOP_PAD.value + TITLE_HEIGHT + 2 * ScalesPickerGeometry.GROUP_GAP.value +
            2 * ScalesPickerGeometry.SECTION_GAP.value + ScalesPickerGeometry.RULE_HEIGHT.value +
            3 * (ScalesPickerGeometry.CHIP_HEIGHT.value + ScalesPickerGeometry.CHIP_DEPTH.value) +
            2 * ScalesPickerGeometry.CHIP_ROW_GAP.value + ScalesPickerGeometry.BOTTOM_PAD.value + 2 * NoteKeyDepth.value

    /**
     * The stickers' grid in a card [width] x [height] inside: the nine majors in one line and the eight minors in one under it,
     * each as wide as the room beside the label gives (at most [ScalesPickerGeometry.MAX_KEY_WIDTH]: 34 dp at 640, 51 at 800, 56 at 915)
     * and as tall as the height left allows, in whole dp.
     */
    fun pickerKeys(width: Float, height: Float): ScalesPickerGeometry.Keys {
        val columns = ScaleKey.MAJORS.size
        val across = width - 2 * ScalesPickerGeometry.SIDE_PAD.value - ScalesPickerGeometry.LABEL_WIDTH.value - ScalesPickerGeometry.LABEL_GAP.value
        val keyWidth = floor((across - ScalesPickerGeometry.KEY_GAP.value * (columns - 1)) / columns)
            .coerceIn(1f, ScalesPickerGeometry.MAX_KEY_WIDTH.value)
        val keyHeight = floor((height - FIXED_HEIGHT) / 2)
            .coerceIn(ScalesPickerGeometry.MIN_KEY_HEIGHT.value, ScalesPickerGeometry.MAX_KEY_HEIGHT.value)
        return ScalesPickerGeometry.Keys(columns, Dp(keyWidth), Dp(keyHeight))
    }

    /**
     * What a layout rounds up: each of the nineteen children of a sticker line (the label, a gap, nine stickers and eight gaps between)
     * is rounded to whole pixels, up to half a pixel each, and at the 1.5 px a dp of the 800 x 360 test window that was 5.3 dp, which
     * squeezed the ninth major to 46 dp for 51 (found by the picker's first test). The picker's column is this much wider than its line, and
     * the rule and the chips leave it free at their end, so that they end where the stickers do; the screen moves the column half of it
     * right, so that the line stands in the middle of the card. The room for it is the [ScalesPickerGeometry.SIDE_PAD] either side that
     * [pickerKeys] keeps free.
     */
    const val ROW_SLACK = 12f

    /** The width of the picker's column: a sticker line (the label, its gap and [columns] stickers with the air between) and [ROW_SLACK]. */
    fun pickerRowWidth(keys: ScalesPickerGeometry.Keys): Float =
        ScalesPickerGeometry.LABEL_WIDTH.value + ScalesPickerGeometry.LABEL_GAP.value +
            keys.columns * keys.width.value + (keys.columns - 1) * ScalesPickerGeometry.KEY_GAP.value + ROW_SLACK
}
