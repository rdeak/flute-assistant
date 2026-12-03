// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.KeySignature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The scales game's numbers on a phone on its side, which the gate of 2026-12-03 settled from the drawings at 915 x 411, 800 x 360
 * and 640 x 360 dp. A card's inside is its page card (683 x 395, 592 x 344, 432 x 344) less the 3 dp outline on every side.
 */
class ScalesSidewaysGeometryTest {

    private val inside = listOf(677f to 389f, 586f to 338f, 426f to 338f)

    private fun keyOf(key: ScaleKey): KeySignature =
        ScaleNotes.keyFor(Scale(key.tonicFor(Span.TWO_OCTAVES), if (key.minor) Mode.NATURAL_MINOR else Mode.MAJOR, Span.TWO_OCTAVES, Shape.SCALE))

    @Test
    fun `the words get what the staff's five columns leave, between the chart's 205 and the tuner's 340`() {
        assertEquals(315f, ScalesSidewaysGeometry.textWidth(677f), 0.01f)
        assertEquals(224f, ScalesSidewaysGeometry.textWidth(586f), 0.01f)
        assertEquals("never under the tuner's chart", 205f, ScalesSidewaysGeometry.textWidth(426f), 0.01f)
        assertEquals("never wider than the tuner's chart", 340f, ScalesSidewaysGeometry.textWidth(1_000f), 0.01f)
    }

    @Test
    fun `the staff beside the words is 340 dp where the room allows it`() {
        assertEquals(340f, ScalesSidewaysGeometry.staffWidth(677f), 0.01f)
        assertEquals(340f, ScalesSidewaysGeometry.staffWidth(586f), 0.01f)
        assertEquals("at 640 it would be 199", 199f, ScalesSidewaysGeometry.staffWidth(426f), 0.01f)
    }

    @Test
    fun `the staff is beside the words at 915 and 800 and over them at 640`() {
        assertEquals(listOf(false, false, true), inside.map { (width, _) -> ScalesSidewaysGeometry.stacked(width) })
        assertTrue("under 567 dp inside", ScalesSidewaysGeometry.stacked(566.9f))
        assertFalse("from 567 dp inside", ScalesSidewaysGeometry.stacked(567f))
    }

    /** The reason for stacking: beside the words the narrow phone's staff has one column of notes, upright's has 4 to 5. */
    @Test
    fun `beside the words 640 would show one note and over them seven, the wide phones five`() {
        val d = keyOf(ScaleKey.D_MAJOR)
        assertEquals(5, ScaleStaffGeometry.columns(ScalesSidewaysGeometry.staffWidth(677f), d))
        assertEquals(5, ScaleStaffGeometry.columns(ScalesSidewaysGeometry.staffWidth(586f), d))
        assertEquals("beside, at 640", 1, ScaleStaffGeometry.columns(ScalesSidewaysGeometry.staffWidth(426f), d))
        assertEquals("over, at 640: the card's whole width", 7, ScaleStaffGeometry.columns(426f, d))
        // The keys with the most signs keep at least four beside the words on the wide phones and six over them at 640.
        listOf(ScaleKey.E_MAJOR, ScaleKey.A_FLAT_MAJOR, ScaleKey.F_MINOR).forEach { key ->
            assertTrue("$key beside, 586: ${ScaleStaffGeometry.columns(340f, keyOf(key))}", ScaleStaffGeometry.columns(340f, keyOf(key)) >= 4)
            assertTrue("$key over, 640: ${ScaleStaffGeometry.columns(426f, keyOf(key))}", ScaleStaffGeometry.columns(426f, keyOf(key)) >= 6)
        }
    }

    /** A 640 dp window less a camera cutout (about 45 dp, taken off after the window is called sideways) gives the tab 595 dp: a card 381 dp inside. */
    @Test
    fun `the cutout's 595 dp window stacks the staff over the words with six columns, and its stickers are 29 dp`() {
        assertTrue(ScalesSidewaysGeometry.stacked(381f))
        assertEquals(6, ScaleStaffGeometry.columns(381f, keyOf(ScaleKey.D_MAJOR)))
        val keys = ScalesSidewaysGeometry.pickerKeys(381f, 338f)
        assertEquals(29f, keys.width.value, 0f)
        assertEquals(46f, keys.height.value, 0f)
        assertTrue("the column ${ScalesSidewaysGeometry.pickerRowWidth(keys)} is inside the card", ScalesSidewaysGeometry.pickerRowWidth(keys) <= 381f)
    }

    @Test
    fun `the dots' strip is the dots and four dp`() {
        assertEquals(36f, ScalesSidewaysGeometry.FOOT, 0f)
        assertTrue("two octaves' 29 dots are 287 dp, which stand across any of the three cards", ScaleStaffGeometry.dotsWidth(29) <= 426f)
    }

    @Test
    fun `the picker's majors stand in one line, 56 dp wide at 915, 51 at 800 and 34 at 640, and 46 dp tall`() {
        val keys = inside.map { (width, height) -> ScalesSidewaysGeometry.pickerKeys(width, height) }
        assertEquals(listOf(9, 9, 9), keys.map { it.columns })
        assertEquals(listOf(56f, 51f, 34f), keys.map { it.width.value })
        assertEquals(listOf(46f, 46f, 46f), keys.map { it.height.value })
    }

    /** A card shorter than the three phones' lowers the stickers to their least before anything scrolls: 46 from 310 dp inside, 34 from 286. */
    @Test
    fun `the picker's stickers are as tall as the height leaves, between 34 and 46`() {
        assertEquals(46f, ScalesSidewaysGeometry.pickerKeys(426f, 310f).height.value, 0f)
        assertEquals(36f, ScalesSidewaysGeometry.pickerKeys(426f, 290f).height.value, 0f)
        assertEquals(34f, ScalesSidewaysGeometry.pickerKeys(426f, 270f).height.value, 0f)
        assertEquals(34f, ScalesSidewaysGeometry.pickerKeys(426f, 200f).height.value, 0f)
    }

    /**
     * The picker's column is the line and the rounding of its nineteen children, moved half the slack right so that the line is centred:
     * it stands inside its card with room right of the last key for its star (9 dp beside it).
     */
    @Test
    fun `the picker's column fits the card with room for the stars`() {
        inside.forEach { (width, height) ->
            val column = ScalesSidewaysGeometry.pickerRowWidth(ScalesSidewaysGeometry.pickerKeys(width, height))
            assertTrue("$width: the column $column is inside the card", column <= width)
            val right = (width - column) / 2 + ScalesSidewaysGeometry.ROW_SLACK / 2
            assertTrue("$width: $right dp right of the last key, its star needs 9", right >= 9f)
        }
    }
}
