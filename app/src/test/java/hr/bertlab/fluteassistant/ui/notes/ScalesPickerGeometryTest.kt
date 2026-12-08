// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class ScalesPickerGeometryTest {

    /** The picker's room: the card's width, 20 a side of the phone, and its height with the dots gone. */
    private fun room(phone: Int, card: Int) = DpSize((phone - 40).dp, card.dp)

    @Test
    fun `a 411 dp phone stands six stickers to a line as the drawing has them`() {
        val keys = ScalesPickerGeometry.keys(room(411, 430))
        assertEquals(6, keys.columns)
        assertTrue("a sticker is ${keys.width} wide, about the drawing's 42", keys.width.value in 42f..46f)
    }

    @Test
    fun `a 360 dp phone stands five to a line, each still a key to press`() {
        val keys = ScalesPickerGeometry.keys(room(360, 430))
        assertEquals(5, keys.columns)
        assertTrue("a sticker is ${keys.width} wide", keys.width >= ScalesPickerGeometry.MIN_KEY_WIDTH)
    }

    /**
     * Since the rows Play and How far and the rule went (2026-12-04), the card's least, 430 dp, gives the stickers their most: the
     * rows left 90 dp more for four lines of stickers. Below it they come down a dp a line at a time to the least. The most needs a card
     * of 382 dp since the chips stand [ScalesPickerGeometry.FORMS_GAP] under the stickers (2026-12-07; 378 with a 6 dp gap).
     */
    @Test
    fun `the stickers are as tall as the card allows in whole dp, between the least and the most`() {
        assertEquals(ScalesPickerGeometry.MAX_KEY_HEIGHT, ScalesPickerGeometry.keys(room(411, 430)).height)
        assertEquals("the most from a card of 382 dp", ScalesPickerGeometry.MAX_KEY_HEIGHT, ScalesPickerGeometry.keys(room(411, 382)).height)
        assertEquals(45.dp, ScalesPickerGeometry.keys(room(411, 381)).height)
        assertEquals(35.dp, ScalesPickerGeometry.keys(room(411, 338)).height)
        assertEquals(ScalesPickerGeometry.MAX_KEY_HEIGHT, ScalesPickerGeometry.keys(room(411, 481)).height) // a tab of 653 dp: the Galaxy A55's
        assertEquals(ScalesPickerGeometry.MIN_KEY_HEIGHT, ScalesPickerGeometry.keys(room(411, 300)).height)
        assertEquals("the same on a 360 dp phone, four lines too", 35.dp, ScalesPickerGeometry.keys(room(360, 338)).height)
        val grown = listOf(300, 338, 360, 382, 430, 560).map { ScalesPickerGeometry.keys(room(411, it)).height }
        assertEquals("a taller card never shrinks a sticker", grown.sorted(), grown)
    }

    /**
     * Every level of Pick fits the tab at its minimum on both phones (since 2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`,
     * "Pick"): the four pictures and each page, at its least (the stickers at their least, the tiles at theirs), within the card.
     */
    @Test
    fun `each page and the four pictures fit the tab at its minimum on both phones`() {
        // 602 dp of tab less 20 of padding, the back row 48, the hero row 76 and two gaps of 14: 430 dp of card.
        listOf(360, 411, 412).forEach { phone ->
            val card = room(phone, 430)
            ScaleKind.entries.forEach { kind ->
                val least = ScalesPickerGeometry.minHeight(kind, card)
                assertTrue("at $phone dp the page of $kind needs $least", least <= 430.dp)
            }
        }
        assertTrue("the four pictures need ${ScalesPickerGeometry.PICTURES_MIN_HEIGHT}", ScalesPickerGeometry.PICTURES_MIN_HEIGHT <= 430.dp)
    }

    /** A page's stickers are as tall as its room gives, within the least and the most: the short pages and the arpeggios' at the most. */
    @Test
    fun `each page's stickers take the room it gives, within the least and the most`() {
        listOf(360, 411).forEach { phone ->
            val card = room(phone, 430)
            ScaleKind.entries.forEach { kind ->
                val keys = ScalesPickerGeometry.keys(kind, card)
                assertEquals("$phone dp, $kind: the most at the card's least", ScalesPickerGeometry.MAX_KEY_HEIGHT, keys.height)
                assertTrue("$phone dp, $kind: ${keys.width} wide", keys.width >= ScalesPickerGeometry.MIN_KEY_WIDTH && keys.width <= ScalesPickerGeometry.MAX_KEY_WIDTH)
            }
            assertEquals("a sticker is as wide on every page", setOf(ScalesPickerGeometry.keys(card).width), ScaleKind.entries.map { ScalesPickerGeometry.keys(it, card).width }.toSet())
        }
        assertEquals("a short card brings them down", ScalesPickerGeometry.MIN_KEY_HEIGHT, ScalesPickerGeometry.keys(ScaleKind.ARPEGGIO, room(411, 250)).height)
        val grown = listOf(250, 300, 338, 360, 430).map { ScalesPickerGeometry.keys(ScaleKind.ARPEGGIO, room(411, it)).height }
        assertEquals("a taller card never shrinks a sticker", grown.sorted(), grown)
    }

    /**
     * The row of chips Minor as stands [ScalesPickerGeometry.FORMS_GAP] under the minors' last line of stickers (2026-12-07), so that a
     * sticker's tap area and a chip's never meet, at any density from a pixel a dp to four: worked out as a layout rounds, the sticker, its
     * line and the gap each to whole pixels, half up. At the tab's least the stickers are tall enough that each reaches
     * [ScalesPickerGeometry.STICKER_REACH] and no further; a chip reaches [ScalesPickerGeometry.CHIP_REACH]. With the 6 dp gap of before,
     * the two met by 2.5 dp on the emulator (2.625 px a dp).
     */
    @Test
    fun `a chip's tap area never meets a sticker's at any density`() {
        assertEquals(10.dp, ScalesPickerGeometry.FORMS_GAP)
        listOf(360, 411).forEach { phone ->
            val height = ScalesPickerGeometry.keys(room(phone, 430)).height
            val stickerArea = height + 2 * ScalesPickerGeometry.STICKER_REACH
            assertTrue("$phone dp: a $height sticker's area is no less than the least", stickerArea >= ScalesPickerGeometry.MIN_TOUCH)
            val chipArea = ScalesPickerGeometry.CHIP_HEIGHT + 2 * ScalesPickerGeometry.CHIP_REACH
            var steps = 0
            while (steps <= 600) {
                val density = 1f + steps * 0.005f
                fun px(dp: Dp) = (dp.value * density).roundToInt()
                val gap = px(height + NoteKeyDepth) - px(height) + px(ScalesPickerGeometry.FORMS_GAP)
                val stickerReach = (stickerArea.value * density - px(height)) / 2
                val chipReach = (chipArea.value * density - px(ScalesPickerGeometry.CHIP_HEIGHT)) / 2
                assertTrue("$phone dp at $density px a dp: a gap of $gap px, the two reach ${stickerReach + chipReach}", gap >= stickerReach + chipReach)
                steps++
            }
        }
    }

    /** A tile holds as many beads as its width gives, the plain "…" bead among them: six on a 411 dp phone, five on a 360 dp one, as the drawing. */
    @Test
    fun `a tile holds as many beads as its width gives`() {
        assertEquals(6, ScalesPickerGeometry.tileBeads(ScalesPickerGeometry.tileWidth(room(411, 430).width)))
        assertEquals(5, ScalesPickerGeometry.tileBeads(ScalesPickerGeometry.tileWidth(room(360, 430).width)))
        assertEquals("never fewer than two, a bead and the plain one", 2, ScalesPickerGeometry.tileBeads(40.dp))
    }

    /**
     * The row Minor as stands on the scales' page alone, a key page, and the page counts its room: the one place that says so is
     * [hasForms], which the page, the page on its side and the geometry ask.
     */
    @Test
    fun `only the scales' page has the row Minor as`() {
        assertEquals(listOf(ScaleKind.SCALE), ScaleKind.entries.filter { it.hasForms })
        assertTrue("a page with the row is a key page", ScaleKind.entries.filter { it.hasForms }.all { it.isKeyPage })
        val room = room(411, 430)
        assertTrue(
            "the scales' page needs the row's room more than the arpeggios'",
            ScalesPickerGeometry.minHeight(ScaleKind.SCALE, room) > ScalesPickerGeometry.minHeight(ScaleKind.ARPEGGIO, room),
        )
    }

    @Test
    fun `a sticker is never wider than the most, however wide the card`() {
        assertEquals(ScalesPickerGeometry.MAX_KEY_WIDTH, ScalesPickerGeometry.keys(room(800, 430)).width)
    }
}
