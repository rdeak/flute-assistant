// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.domain.flute.Songbook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SweetTest {

    @Test
    fun `every book on the shelf has its own sweet`() {
        assertEquals(Songbook.SIZE, Sweet.entries.size)
    }

    @Test
    fun `the sweets keep the shelf's order`() {
        assertEquals(listOf("🍭", "🍪", "🧁", "🍩", "🍦", "🍬"), Sweet.entries.map { it.emoji })
    }

    /**
     * The drawer's upright tiles take the same rule since 2026-12-10: on a 360 dp phone a tile is 98.7 dp wide and 124 tall,
     * 63.7 dp of room between its spine and its edge and 120 under its depth, and the sweet is the mockup's 40 (upright's
     * half of the width gave 32); on a 412 dp phone, 81 by 142, a third of the height, 45.
     */
    @Test
    fun `an upright tile's sweet is the mockup's 40 dp on a 360 dp phone and 45 on a 412 dp one`() {
        assertEquals(40.dp, coverSweetSize(width = 63.7.dp, height = 120.dp))
        assertEquals(45.4f, coverSweetSize(width = 81.dp, height = 142.dp).value, 0.1f)
    }

    @Test
    fun `the sideways sweet is the mockup's 58 dp on the widest books and 47 on the next`() {
        // 915 x 411: 92.8 dp of room on a 300 dp cover. Upright's half of the width gave 46 here.
        assertEquals(58f, coverSweetSize(width = 92.8.dp, height = 300.dp).value, 0.1f)
        // 800 x 360: 75 dp of room.
        assertEquals(46.9f, coverSweetSize(width = 75.dp, height = 300.dp).value, 0.1f)
    }

    @Test
    fun `the sideways sweet on the narrowest books keeps 40 dp`() {
        // 640 x 360: 48.3 dp of room, where a share of the width alone gives 30 dp.
        assertEquals(40.dp, coverSweetSize(width = 48.3.dp, height = 300.dp))
    }

    /**
     * Every sideways window is at least 600 dp wide, which leaves each of the six books 41.7 dp of
     * room, so the sweet never falls under the book button's: the bound holds from about 31 dp up,
     * not only on the 640 wide phone, and for every cover height.
     */
    @Test
    fun `the sideways sweet never falls under the book button's in any sideways window`() {
        for (width in generateSequence(41.7f) { it + 0.5f }.takeWhile { it <= 120f }) {
            for (height in listOf(100f, 200f, 300f, 400f)) {
                val sweet = coverSweetSize(width = width.dp, height = height.dp)
                assertTrue("$width x $height gives $sweet", sweet >= CornerSweetSize)
            }
        }
        // The least room that keeps it over: 0.85 of the width is the book button's 26 dp.
        assertTrue(coverSweetSize(width = 31.dp, height = 300.dp) >= CornerSweetSize)
        assertTrue(coverSweetSize(width = 30.dp, height = 300.dp) < CornerSweetSize)
    }

    @Test
    fun `a sideways sweet is no bigger than a third of its cover's height`() {
        assertEquals(40.dp, coverSweetSize(width = 200.dp, height = 100.dp))
        assertEquals(64f, coverSweetSize(width = 200.dp, height = 200.dp).value, 0.01f)
    }

    @Test
    fun `a sideways label shows as many of the first notes as fit`() {
        // A 22 dp bubble takes 24 with its gap, and the label's padding and outline take 10 more.
        // The 915 x 411 phone's label (about 92 dp) holds three, as the mockup draws it.
        assertEquals(3, coverNotesThatFit(90.dp))
        // Five fit exactly at 128 dp, the upright label's width.
        assertEquals(5, coverNotesThatFit(128.dp))
        // One short of five stays at four.
        assertEquals(4, coverNotesThatFit(127.dp))
        // Never none, even on a label too narrow for one bubble.
        assertEquals(1, coverNotesThatFit(20.dp))
    }

    @Test
    fun `a sideways label never shows more notes than a book's cover holds`() {
        assertEquals(Songbook.COVER_NOTES, coverNotesThatFit(400.dp))
    }
}
