// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.ui.unit.dp
import hr.bertlab.fluteassistant.domain.flute.Songbook
import org.junit.Assert.assertEquals
import org.junit.Test

/** A slot drawer cover's face: the slots' numbers (since 2026-12-12), the size of the number, how many first notes its label shows and how. */
class SlotNumberTest {

    /** Three notes whose names stand in their 22 dp bubbles take the label's 70 dp of room, as every cover's did before fixed do. */
    @Test
    fun `bubbles whose names fit fill the label`() {
        assertEquals(List(3) { CoverMark(22f, named = true) }, coverMarks(listOf(22f, 22f, 22f, 22f, 22f), bubble = 22f, room = 70f, gap = 2f))
    }

    /**
     * A name too long for its bubble widens it into a pill, and the label shows the marks that fit in order (2026-12-17, four more
     * languages, the user's yes: "Sol³" 30 dp and "Do♯⁴" 34 take the room of three bubbles, a third note does not fit after them).
     */
    @Test
    fun `pills take their width and the label shows the marks that fit`() {
        assertEquals(
            listOf(CoverMark(30f, named = true), CoverMark(34f, named = true)),
            coverMarks(listOf(30f, 34f, 22f), bubble = 22f, room = 70f, gap = 2f),
        )
        // A bubble after a pill where it still fits; nothing is skipped to fit a later one.
        assertEquals(
            listOf(CoverMark(30f, named = true), CoverMark(22f, named = true)),
            coverMarks(listOf(30f, 22f, 40f, 22f), bubble = 22f, room = 70f, gap = 2f),
        )
    }

    /** Where even the first note's pill is wider than the label (the 18 dp cover of a 640 dp phone on its side), it shows its colour alone. */
    @Test
    fun `a first pill wider than the label shows its colour alone`() {
        assertEquals(listOf(CoverMark(18f, named = false)), coverMarks(listOf(25f, 18f), bubble = 18f, room = 18f, gap = 2f))
        assertEquals(listOf(CoverMark(18f, named = true)), coverMarks(listOf(18f, 25f), bubble = 18f, room = 18f, gap = 2f))
    }

    @Test
    fun `no notes are no marks`() {
        assertEquals(emptyList<CoverMark>(), coverMarks(emptyList(), bubble = 22f, room = 70f, gap = 2f))
    }

    @Test
    fun `the six slots are numbered 1 to 6 in their order`() {
        assertEquals((1..6).toList(), (0 until Songbook.SIZE).map(::slotNumber))
    }

    /**
     * The drawer's upright tiles take the same rule since 2026-12-10: on a 360 dp phone a tile is 98.7 dp wide and 124 tall,
     * 63.7 dp of room between its spine and its edge and 120 under its depth, and the mark is the mockup's 40 (upright's
     * half of the width gave 32); on a 412 dp phone, 81 by 142, a third of the height, 45.
     */
    @Test
    fun `an upright tile's mark is the mockup's 40 dp on a 360 dp phone and 45 on a 412 dp one`() {
        assertEquals(40.dp, coverMarkSize(width = 63.7.dp, height = 120.dp))
        assertEquals(45.4f, coverMarkSize(width = 81.dp, height = 142.dp).value, 0.1f)
    }

    @Test
    fun `the sideways mark is the mockup's 58 dp on the widest books and 47 on the next`() {
        // 915 x 411: 92.8 dp of room on a 300 dp cover. Upright's half of the width gave 46 here.
        assertEquals(58f, coverMarkSize(width = 92.8.dp, height = 300.dp).value, 0.1f)
        // 800 x 360: 75 dp of room.
        assertEquals(46.9f, coverMarkSize(width = 75.dp, height = 300.dp).value, 0.1f)
    }

    @Test
    fun `the sideways mark on the narrowest books keeps 40 dp`() {
        // 640 x 360: 48.3 dp of room, where a share of the width alone gives 30 dp.
        assertEquals(40.dp, coverMarkSize(width = 48.3.dp, height = 300.dp))
    }

    @Test
    fun `a sideways mark is no bigger than a third of its cover's height`() {
        assertEquals(40.dp, coverMarkSize(width = 200.dp, height = 100.dp))
        assertEquals(64f, coverMarkSize(width = 200.dp, height = 200.dp).value, 0.01f)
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
