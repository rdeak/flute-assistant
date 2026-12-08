// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.unit.dp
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
    fun `the dots' room is what 16 dp clear of the card's inside either side leaves`() {
        assertEquals(394f, ScalesSidewaysGeometry.dotsRoom(426f), 0f)
        assertEquals(349f, ScalesSidewaysGeometry.dotsRoom(381f), 0f)
        assertEquals(645f, ScalesSidewaysGeometry.dotsRoom(677f), 0f)
    }

    @Test
    fun `the dots' strip is the dots and four dp`() {
        assertEquals(36f, ScalesSidewaysGeometry.FOOT, 0f)
        // Two octaves' 29 dots are 287 dp: they stand as they did across the narrowest of the cards, 426 dp inside.
        val look = ScaleStaffGeometry.dotsLook(29, ScalesSidewaysGeometry.dotsRoom(426f))
        assertEquals(287f, ScaleStaffGeometry.dotsWidth(29, look), 0f)
        assertEquals(7f, look.size, 0f)
        assertEquals(3f, look.gap, 0f)
    }

    /**
     * A chromatic round over two octaves is 49 dots (2026-12-04): 371.8 dp at the least gap and today's size, which the 640 dp phone's
     * card (426 dp inside, 394 dp of room) holds at 7 dp a dot and the cutout's 595 dp one (381, 349 of room) only smaller. The strip
     * keeps 16 dp clear either side: the card's corners are 32 dp round.
     */
    @Test
    fun `49 dots fill the strip where 487 dp is more than it holds, 16 dp clear of its inside either side`() {
        assertEquals(16f, ScalesSidewaysGeometry.FOOT_SIDE, 0f)
        val cards = inside.map { it.first } + 381f
        // 49 dots of 7 dp and 3 apart are 487 dp: the two phones with room for it keep them so, and the other two cards' rows fill their room.
        val todays = ScaleStaffGeometry.fullWidth(49)
        assertEquals(487f, todays, 0f)
        assertEquals(listOf(426f, 381f), cards.filter { todays > ScalesSidewaysGeometry.dotsRoom(it) })
        cards.forEach { inner ->
            val room = ScalesSidewaysGeometry.dotsRoom(inner)
            val look = ScaleStaffGeometry.dotsLook(49, room)
            val width = ScaleStaffGeometry.dotsWidth(49, look)
            assertTrue("$inner: $width dp over the room $room", width <= room + 0.001f)
            assertTrue("$inner: a dot of ${look.size} dp is under 4", look.size >= 4f)
            if (todays > room) {
                assertEquals("$inner: the row is as wide as the room", room, width, 0.01f)
            } else {
                assertEquals("$inner: a dot stays 7 dp", 7f, look.size, 0f)
                assertEquals("$inner: and the gap 3 dp", 3f, look.gap, 0f)
                assertEquals("$inner: so the row is 487 dp", todays, width, 0.01f)
            }
        }
        assertEquals("a dot stays 7 dp at 640 dp", 7f, ScaleStaffGeometry.dotsLook(49, ScalesSidewaysGeometry.dotsRoom(426f)).size, 0f)
        assertTrue("and shrinks at the cutout's 595 dp", ScaleStaffGeometry.dotsLook(49, ScalesSidewaysGeometry.dotsRoom(381f)).size < 7f)
    }

    @Test
    fun `the picker's majors stand in one line, 56 dp wide at 915, 51 at 800 and 34 at 640, and 46 dp tall`() {
        val keys = inside.map { (width, height) -> ScalesSidewaysGeometry.pickerKeys(width, height) }
        assertEquals(listOf(9, 9, 9), keys.map { it.columns })
        assertEquals(listOf(56f, 51f, 34f), keys.map { it.width.value })
        assertEquals(listOf(46f, 46f, 46f), keys.map { it.height.value })
    }

    /**
     * A card shorter than the three phones' lowers the stickers to their least before anything scrolls: 46 from 224 dp inside, 34 from
     * 201 (220 and 197 until the chips' least gap grew to [ScalesPickerGeometry.FORMS_GAP], 2026-12-07; 310 and 286 until the rows Play and
     * How far and the rule went, 2026-12-04).
     */
    @Test
    fun `the picker's stickers are as tall as the height leaves, between 34 and 46`() {
        assertEquals(46f, ScalesSidewaysGeometry.pickerKeys(426f, 224f).height.value, 0f)
        assertEquals(45f, ScalesSidewaysGeometry.pickerKeys(426f, 223f).height.value, 0f)
        assertEquals(36f, ScalesSidewaysGeometry.pickerKeys(426f, 204f).height.value, 0f)
        assertEquals(34f, ScalesSidewaysGeometry.pickerKeys(426f, 201f).height.value, 0f)
        assertEquals(34f, ScalesSidewaysGeometry.pickerKeys(426f, 150f).height.value, 0f)
    }

    /** The cards' insides of the three phones and the cutout's 595 dp one. */
    private val widths = inside.map { it.first } + 381f

    /** A tile's width in a card [inner] wide inside: a quarter of the row the screen pads [ScalesSidewaysGeometry.PICTURES_SIDE] in from it. */
    private fun tileIn(inner: Float): Float = ScalesSidewaysGeometry.tileWidth(inner - 2 * ScalesSidewaysGeometry.PICTURES_SIDE)

    /**
     * Pick's four pictures on its side (2026-12-04): one row of four, 8 dp in from the card's inside and 8 apart, so a tile is 159.25,
     * 136.5, 96.5 and 85.25 dp wide on the three phones and the cutout's 595 dp one.
     */
    @Test
    fun `the four pictures stand in one row, a quarter of the card each`() {
        assertEquals(listOf(159.25f, 136.5f, 96.5f, 85.25f), widths.map(::tileIn))
        widths.forEach { width ->
            val row = 4 * tileIn(width) + 3 * ScalesSidewaysGeometry.PICTURES_GAP + 2 * ScalesSidewaysGeometry.PICTURES_SIDE
            assertEquals("$width: the row is the card's inside", width, row, 0.01f)
        }
    }

    /**
     * A tile's word has the tile less its outline and 6 dp of air either side: 67.25 dp at 595, where the longest word, "Septakordi" (and
     * "Kromatske"), needs 62 at the 12 dp floor (Nunito, measured 2026-12-04; the emoji stands over the word on its side, so it needs none).
     */
    @Test
    fun `a tile's word has room for the longest word at the floor on the narrowest phone`() {
        assertEquals(listOf(141.25f, 118.5f, 78.5f, 67.25f), widths.map { ScalesSidewaysGeometry.tileWordRoom(tileIn(it)) })
        assertTrue("4 dp or more beside \"Septakordi\" at 595", ScalesSidewaysGeometry.tileWordRoom(tileIn(381f)) - 62f >= 4f)
    }

    /** A tile's small staff is drawn as wide as its word's room, its upright 104 dp times this, at most one and a half times (as the grid's pictures). */
    @Test
    fun `a tile's picture grows with the tile up to one and a half times`() {
        val scales = widths.map { ScalesSidewaysGeometry.tilePictureScale(tileIn(it)) }
        listOf(141.25f, 118.5f, 78.5f, 67.25f).zip(scales).forEach { (room, scale) -> assertEquals(room / 104f, scale, 0.001f) }
        assertEquals("never more than one and a half times", 1.5f, ScalesSidewaysGeometry.tilePictureScale(400f), 0f)
    }

    /**
     * Never less than the grid's least either ([SidePictureLeast]): a tile no wider than its outline and air would make the scale nothing or
     * less, and a density of nothing or less is an error. The two share their most and their least.
     */
    @Test
    fun `a tile's picture is never drawn at nothing or less, the grid's least`() {
        assertEquals(SidePictureLeast, ScalesSidewaysGeometry.tilePictureScale(18f), 0f)
        assertEquals(SidePictureLeast, ScalesSidewaysGeometry.tilePictureScale(10f), 0f)
        assertEquals(SidePictureLeast, ScalesSidewaysGeometry.tilePictureScale(-40f), 0f)
        assertEquals(SidePictureMost, ScalesSidewaysGeometry.tilePictureScale(400f), 0f)
    }

    /** As many beads as the tile's width gives, with its own air, the plain "…" counted: six at 915, five at 800, three at 640 and two at 595. */
    @Test
    fun `a tile on its side holds six beads at 915, five at 800, three at 640 and two at 595`() {
        val holds = widths.map { ScalesPickerGeometry.tileBeads(tileIn(it).dp, ScalesSidewaysGeometry.SIDEWAYS_TILE_AIR.dp) }
        assertEquals(listOf(6, 5, 3, 2), holds)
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
