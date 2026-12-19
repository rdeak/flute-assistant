// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The part a child chooses on the flute's first screen (since 2026-12-15): which steps it holds, and how two touches make it. */
class ChosenPartTest {
    // Eight notes, a to h as MIDI 60 to 67, four sixteenths each.
    private val eight: List<LineItem> = List(8) { n(60 + it, 4) }

    @Test
    fun `a part holds the steps from first to last`() {
        val part = ChosenPart(2, 4)
        assertEquals(2..4, part.steps)
        assertTrue(2 in part)
        assertTrue(3 in part)
        assertTrue(4 in part)
        assertFalse(1 in part)
        assertFalse(5 in part)
    }

    @Test
    fun `one step is a part`() {
        assertEquals(listOf(3), ChosenPart(3, 3).steps.toList())
    }

    @Test
    fun `a part whose first is after its last is refused`() {
        assertThrows(IllegalArgumentException::class.java) { ChosenPart(4, 3) }
    }

    @Test
    fun `a part before the line's first step is refused`() {
        assertThrows(IllegalArgumentException::class.java) { ChosenPart(-1, 2) }
    }

    @Test
    fun `a part is the two steps in either order`() {
        assertEquals(ChosenPart(2, 5), ChosenPart.of(eight, 5, 2))
        assertEquals(ChosenPart(2, 5), ChosenPart.of(eight, 2, 5))
    }

    @Test
    fun `one step held and let go is that step`() {
        assertEquals(ChosenPart(3, 3), ChosenPart.of(eight, 3, 3))
    }

    @Test
    fun `an end on a breath moves inward`() {
        val line = listOf(n(60, 4), Breath, n(62, 4), n(64, 4))
        // The first end is the breath: it moves to the step after it.
        assertEquals(ChosenPart(2, 3), ChosenPart.of(line, 1, 3))
        assertEquals(ChosenPart(2, 3), ChosenPart.of(line, 3, 1))
        // The last end is the breath: it moves to the step before it.
        assertEquals(ChosenPart(0, 0), ChosenPart.of(line, 0, 1))
        // Both ends on a breath.
        val two = listOf(n(60, 4), Breath, n(62, 4), n(64, 4), Breath, n(65, 4))
        assertEquals(ChosenPart(2, 3), ChosenPart.of(two, 1, 4))
    }

    @Test
    fun `a breath alone chooses the step after it, at the end the one before`() {
        val inside = listOf(n(60, 4), Breath, n(62, 4))
        assertEquals(ChosenPart(2, 2), ChosenPart.of(inside, 1, 1))
        val atEnd = listOf(n(60, 4), n(62, 4), Breath)
        assertEquals(ChosenPart(1, 1), ChosenPart.of(atEnd, 2, 2))
    }

    @Test
    fun `a line with no note has no part`() {
        assertNull(ChosenPart.of(listOf(s(4)), 0, 0))
        assertNull(ChosenPart.of(listOf(s(4), Breath, s(8)), 0, 2))
        assertNull(ChosenPart.of(emptyList(), 0, 0))
    }

    @Test
    fun `a rest can be an end`() {
        val line = listOf(n(60, 4), s(4), n(62, 4))
        assertEquals(ChosenPart(1, 1), ChosenPart.of(line, 1, 1))
        assertEquals(ChosenPart(0, 1), ChosenPart.of(line, 0, 1))
        assertEquals(ChosenPart(1, 2), ChosenPart.of(line, 2, 1))
    }

    @Test
    fun `a step past the line is the line's last step`() {
        assertEquals(ChosenPart(6, 7), ChosenPart.of(eight, 6, 20))
        assertEquals(ChosenPart(0, 2), ChosenPart.of(eight, -3, 2))
    }

    @Test
    fun `a part through the line's last note goes through the end`() {
        assertTrue(ChosenPart(5, 7).throughEnd(eight))
        assertTrue("the whole line", ChosenPart(0, 7).throughEnd(eight))
        assertTrue("one step, the last", ChosenPart(7, 7).throughEnd(eight))
    }

    @Test
    fun `only breaths after the part leave it going through the end`() {
        val oneBreath = listOf(n(60, 4), n(62, 4), n(64, 4), Breath)
        assertTrue(ChosenPart(1, 2).throughEnd(oneBreath))
        val two = listOf(n(60, 4), n(62, 4), Breath, Breath)
        assertTrue("a line can end on more than one breath", ChosenPart(0, 1).throughEnd(two))
    }

    @Test
    fun `a note or a rest after the part leaves it short of the end`() {
        assertFalse(ChosenPart(2, 4).throughEnd(eight))
        assertFalse("one note after", ChosenPart(0, 6).throughEnd(eight))
        val rest = listOf(n(60, 4), n(62, 4), s(4))
        assertFalse("a rest is time, never a breath", ChosenPart(0, 1).throughEnd(rest))
        val restThenBreath = listOf(n(60, 4), n(62, 4), s(4), Breath)
        assertFalse(ChosenPart(0, 1).throughEnd(restThenBreath))
        val breathThenNote = listOf(n(60, 4), n(62, 4), Breath, n(64, 4))
        assertFalse("a breath between the part and a note", ChosenPart(0, 1).throughEnd(breathThenNote))
    }
}
