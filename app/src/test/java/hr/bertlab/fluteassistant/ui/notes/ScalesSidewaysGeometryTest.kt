// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.ui.common.OutlineWidth
import hr.bertlab.fluteassistant.ui.common.StageShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * The scales game's numbers on a phone on its side, which the gate of 2026-12-03 settled from the drawings at 915 x 411, 800 x 360
 * and 640 x 360 dp. A card's inside is its page card (683 x 395, 592 x 344, 432 x 344) less the 3 dp outline on every side.
 */
class ScalesSidewaysGeometryTest {

    private val inside = listOf(677f to 389f, 586f to 338f, 426f to 338f)

    private fun keyOf(key: ScaleKey): KeySignature =
        ScaleNotes.keyFor(Scale(key.tonicFor(Span.TWO_OCTAVES), if (key.minor) Mode.NATURAL_MINOR else Mode.MAJOR, Span.TWO_OCTAVES, Shape.SCALE))

    /** On its side the staff is given four columns under two signs at 16 dp (2026-12-08; five at 10 dp before), and 6 dp over. */
    @Test
    fun `on its side the staff is given four columns under two signs`() {
        assertEquals(346f, ScalesSidewaysGeometry.STAFF_WANT, 0f)
        assertEquals(4, ScaleStaffGeometry.columns(ScalesSidewaysGeometry.STAFF_WANT, KeySignature(2)))
        assertEquals(4, ScaleStaffGeometry.columns(ScalesSidewaysGeometry.STAFF_WANT - 6f, KeySignature(2)))
        assertFalse("800 x 360: beside the words", ScalesSidewaysGeometry.stacked(586f))
        assertTrue("640 x 360: over the words", ScalesSidewaysGeometry.stacked(426f))
    }

    @Test
    fun `the words get what the staff's four columns leave, between the chart's 205 and the tuner's 340`() {
        assertEquals(309f, ScalesSidewaysGeometry.textWidth(677f), 0.01f)
        assertEquals(218f, ScalesSidewaysGeometry.textWidth(586f), 0.01f)
        assertEquals("never under the tuner's chart", 205f, ScalesSidewaysGeometry.textWidth(426f), 0.01f)
        assertEquals("never wider than the tuner's chart", 340f, ScalesSidewaysGeometry.textWidth(1_000f), 0.01f)
    }

    @Test
    fun `the staff beside the words is 346 dp where the room allows it`() {
        assertEquals(346f, ScalesSidewaysGeometry.staffWidth(677f), 0.01f)
        assertEquals(346f, ScalesSidewaysGeometry.staffWidth(586f), 0.01f)
        assertEquals("at 640 it would be 199", 199f, ScalesSidewaysGeometry.staffWidth(426f), 0.01f)
    }

    @Test
    fun `the staff is beside the words at 915 and 800 and over them at 640`() {
        assertEquals(listOf(false, false, true), inside.map { (width, _) -> ScalesSidewaysGeometry.stacked(width) })
        assertTrue("under 573 dp inside", ScalesSidewaysGeometry.stacked(572.9f))
        assertFalse("from 573 dp inside", ScalesSidewaysGeometry.stacked(573f))
    }

    /** The reason for stacking: beside the words the narrow phone's staff has one column of notes, upright's has 3 to 5. */
    @Test
    fun `beside the words 640 would show one note and over them five, the wide phones four`() {
        val d = keyOf(ScaleKey.D_MAJOR)
        assertEquals(4, ScaleStaffGeometry.columns(ScalesSidewaysGeometry.staffWidth(677f), d))
        assertEquals(4, ScaleStaffGeometry.columns(ScalesSidewaysGeometry.staffWidth(586f), d))
        assertEquals("beside, at 640", 1, ScaleStaffGeometry.columns(ScalesSidewaysGeometry.staffWidth(426f), d))
        assertEquals("over, at 640: the card's whole width", 5, ScaleStaffGeometry.columns(426f, d))
        // The keys with the most signs keep at least three beside the words on the wide phones and five over them at 640.
        listOf(ScaleKey.E_MAJOR, ScaleKey.A_FLAT_MAJOR, ScaleKey.F_MINOR).forEach { key ->
            assertTrue("$key beside, 586: ${ScaleStaffGeometry.columns(346f, keyOf(key))}", ScaleStaffGeometry.columns(346f, keyOf(key)) >= 3)
            assertTrue("$key over, 640: ${ScaleStaffGeometry.columns(426f, keyOf(key))}", ScaleStaffGeometry.columns(426f, keyOf(key)) >= 5)
        }
    }

    /** A 640 dp window less a camera cutout (about 45 dp, taken off after the window is called sideways) gives the tab 595 dp: a card 381 dp inside. */
    @Test
    fun `the cutout's 595 dp window stacks the staff over the words with four columns, and its stickers are 29 dp`() {
        assertTrue(ScalesSidewaysGeometry.stacked(381f))
        assertEquals(4, ScaleStaffGeometry.columns(381f, keyOf(ScaleKey.D_MAJOR)))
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
        assertEquals(44f, ScalesSidewaysGeometry.FOOT, 0f)
        assertEquals(ScaleStaffGeometry.DOTS_HEIGHT + 4f, ScalesSidewaysGeometry.FOOT, 0f)
        // Two octaves' 29 dots are 460 dp at 12 dp and 4 apart: the 915 and 800 x 360 phones' cards hold them (645 and 554 dp of room), the
        // 640 x 360's (394 dp, 426 inside) does not, and they fill its room, 11.66 dp and 2 apart.
        listOf(677f, 586f).forEach { inner ->
            val wide = ScaleStaffGeometry.dotsLook(29, ScalesSidewaysGeometry.dotsRoom(inner))
            assertEquals("$inner", 12f, wide.size, 0f)
            assertEquals("$inner", 4f, wide.gap, 0f)
        }
        val look = ScaleStaffGeometry.dotsLook(29, ScalesSidewaysGeometry.dotsRoom(426f))
        assertEquals(394f, ScaleStaffGeometry.dotsWidth(29, look), 0.001f)
        assertEquals(11.66f, look.size, 0.01f)
        assertEquals(2f, look.gap, 0f)
    }

    /**
     * What the dots' strip takes of the staff's height on 640 x 360: the card's 338 dp inside less the row of words and the strip, 218 dp
     * (226 with the 36 dp strip of 2026-12-04), which gives the tallest round's staff, over places 1 to 20, a line gap of 15.6 dp and
     * not the 16 it has where the staff has more (spec `2026-12-08-scales-bigger-staff-and-pick-tray-design.md`, "The staff").
     */
    @Test
    fun `the strip leaves the staff 218 dp at 640 x 360, a line gap of 15 point 6 for the tallest round`() {
        val staff = inside[2].second - ScalesSidewaysGeometry.ROW_HEIGHT - ScalesSidewaysGeometry.FOOT
        assertEquals(218f, staff, 0f)
        assertEquals(15.6f, ScaleStaffGeometry.lineGap(staff, 1..20), 0.01f)
        assertEquals("a shorter round keeps the full 16", ScaleStaffGeometry.MAX_LINE_GAP, ScaleStaffGeometry.lineGap(staff, 1..15), 0f)
        // Beside the words the staff has the card's height less the strip: 345 dp at 915 x 411 and 294 at 800 x 360, both room for 16.
        assertEquals(16f, ScaleStaffGeometry.lineGap(inside[0].second - ScalesSidewaysGeometry.FOOT, 1..20), 0f)
        assertEquals(16f, ScaleStaffGeometry.lineGap(inside[1].second - ScalesSidewaysGeometry.FOOT, 1..20), 0f)
    }

    /**
     * The inside curve of a card's corner: the page's card is [StageShape], 32 dp round, and its outline of [OutlineWidth] is drawn inside it,
     * so the curve is a circle of 29 dp whose middle stands 29 dp in from the card's inside edge and 29 dp up from its foot.
     */
    private val cornerRadius =
        StageShape.topStart.toPx(Size(200f, 200f), Density(1f)) - OutlineWidth.value

    /**
     * How far from the inside curve of the card's corner the edge of a dot [size] dp wide stands, at the end of a row that is [footSide] in from
     * the card's inside and at its lowest (a round's first note stands at the foot of the hill, and its last too, bar a dominant seventh's):
     * the curve's radius less the distance from its middle to the dot's middle less the dot's own radius. The dot's middle is [footSide] and
     * a radius in from the card's edge, and as far over its foot as the strip puts the lowest dot: [ScalesSidewaysGeometry.FOOT] less the
     * inset round the row less where [ScaleStaffGeometry.dotCenterY] stands it from the row's top.
     */
    private fun cornerClearance(size: Float, footSide: Float = ScalesSidewaysGeometry.FOOT_SIDE): Float {
        val look = ScaleStaffGeometry.DotsLook(size, ScaleStaffGeometry.DOT_GAP_LEAST, rise = 0f)
        val inset = (ScalesSidewaysGeometry.FOOT - ScaleStaffGeometry.DOTS_HEIGHT) / 2
        val up = ScalesSidewaysGeometry.FOOT - inset - ScaleStaffGeometry.dotCenterY(0, look)
        val across = footSide + size / 2
        return cornerRadius - hypot(cornerRadius - across, cornerRadius - up) - size / 2
    }

    /**
     * The 7 dp dot of 2026-12-04, at the end of a row 16 dp in, in the strip of 36 dp round a row of 32 (2 dp each side) with 2 dp of air under the
     * dot: its middle 19.5 dp in and 7.5 dp over the foot, 1.99 dp from the curve. (This file called the 6.5 dp between the dot's edge and
     * the curve across, at the height of its middle, "6 dp"; the nearest the dot's edge comes to the curve is the 1.99.) Written out from
     * the numbers it had, not from the geometry's, so that a change to them cannot move what it is measured against.
     */
    private val clearanceOfBefore = 29f - hypot(29f - 19.5f, 29f - 7.5f) - 3.5f

    @Test
    fun `the lowest dot at the row's end clears the card's round corner as far as the 7 dp dot did`() {
        assertEquals(29f, cornerRadius, 0f)
        assertEquals(1.99f, clearanceOfBefore, 0.01f)
        assertEquals("the sum agrees with the numbers it was written from", clearanceOfBefore, cornerClearance(7f), 0.001f)
        // A 12 dp dot stands further in and over the foot with its middle, and its edge is 2.75 dp from the curve: a bigger dot clears more.
        assertEquals(2.75f, cornerClearance(12f), 0.01f)
        assertTrue("12 dp clears ${cornerClearance(12f)}, 7 dp ${cornerClearance(7f)}", cornerClearance(12f) >= clearanceOfBefore)
        // Every dot size a row that fills its room can have at its end, from the 7 dp of the longer rounds to the 12 dp of the shorter.
        generateSequence(7f) { it + 0.25f }.takeWhile { it <= 12f }.forEach { size ->
            assertTrue("a dot of $size dp clears ${cornerClearance(size)}, under $clearanceOfBefore", cornerClearance(size) >= clearanceOfBefore - 0.001f)
        }
        // 16 dp is the least that keeps it so. The 12 dp dot would have enough at 14.1, but a row that fills its room has 7 dp dots at its end
        // where the round is long, and they stand nearer the corner the nearer the row comes.
        assertTrue("12 dp at 14.1 dp", cornerClearance(12f, 14.1f) >= clearanceOfBefore)
        assertTrue("7 dp at 15 dp is nearer than before: ${cornerClearance(7f, 15f)}", cornerClearance(7f, 15f) < clearanceOfBefore)
        assertEquals(16f, ScalesSidewaysGeometry.FOOT_SIDE, 0f)
    }

    /**
     * A chromatic round over two octaves is 49 dots (2026-12-04), 780 dp at the largest dots and their gap (2026-12-08): more than any
     * card's room, so on every phone the row fills it, closer and smaller. The 915 and 800 x 360 phones' rows stand at 11.2 and 9.4 dp, the
     * 640 x 360's at 7 dp (1.06 apart) and the cutout's 595 dp one (381 dp inside, 349 of room) only smaller. The strip keeps 16 dp clear
     * either side: the card's corners are 32 dp round, and the test above holds the dots clear of them.
     */
    @Test
    fun `49 dots fill the strip on every phone, 16 dp clear of its inside either side`() {
        assertEquals(16f, ScalesSidewaysGeometry.FOOT_SIDE, 0f)
        val cards = inside.map { it.first } + 381f
        val widest = ScaleStaffGeometry.fullWidth(49)
        assertEquals(780f, widest, 0f)
        val sizes = cards.map { inner ->
            val room = ScalesSidewaysGeometry.dotsRoom(inner)
            val look = ScaleStaffGeometry.dotsLook(49, room)
            val width = ScaleStaffGeometry.dotsWidth(49, look)
            assertTrue("$inner: $widest dp is over the room $room", widest > room)
            assertEquals("$inner: the row is as wide as the room", room, width, 0.01f)
            assertTrue("$inner: a dot of ${look.size} dp is under 4", look.size >= 4f)
            look.size
        }
        listOf(11.2f, 9.35f, 7f, 6.53f).zip(sizes).forEachIndexed { index, (want, got) -> assertEquals("card $index", want, got, 0.01f) }
        assertEquals("a dot stays 7 dp at 640 dp, 1.06 apart", 1.0625f, ScaleStaffGeometry.dotsLook(49, ScalesSidewaysGeometry.dotsRoom(426f)).gap, 0.001f)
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
     * The picker's column is the line and the rounding of its nineteen children, moved half the slack right so that the line is centered:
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
