// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.flute.TestTunes.j
import hr.bertlab.fluteassistant.domain.flute.TestTunes.q
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.n
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What Listen to me hears as one note (since 2026-11-16, the ⌒ key; over the line since 2026-11-26): a note slurred to
 * one of its letter, a tie or an octave slur. `JoinsTest`'s listening half.
 */
class HeardAsOneTest {

    @Test
    fun `an octave is heard as one`() {
        val tune = listOf(q(60), j(72))
        assertTrue(HeardAsOne.withBefore(tune, 1))
        assertFalse(HeardAsOne.fromOtherLetter(tune, 1))
    }

    @Test
    fun `a slur from c3 to c4 is one note to Listen to me`() {
        val tune = listOf(q(84), j(96), q(86))
        assertTrue(HeardAsOne.withBefore(tune, 1))
        assertEquals(1, HeardAsOne.last(tune, 0))
    }

    @Test
    fun `notes heard as one end where the letter changes`() {
        val tune = listOf(q(60), j(60), j(72), j(62), q(62))
        assertEquals(2, HeardAsOne.last(tune, 0))
        assertTrue(HeardAsOne.fromOtherLetter(tune, 3))
        assertEquals(3, HeardAsOne.last(tune, 3))
        assertEquals(4, HeardAsOne.last(tune, 4))
        assertFalse(HeardAsOne.withBefore(tune, 0))
        assertFalse("not joined: a written repeat", HeardAsOne.withBefore(tune, 4))
    }

    @Test
    fun `a walk across notes heard as one stands on the note it has reached`() {
        val tune = listOf(q(60), j(60), j(72), q(62)) // a tie and an octave slur: three quarters heard as one
        assertEquals(0 to Duration(0), HeardAsOne.placeOf(tune, 0, Duration(0)))
        assertEquals(0 to Duration(2), HeardAsOne.placeOf(tune, 0, Duration(2)))
        assertEquals("the second note's head", 1 to Duration(0), HeardAsOne.placeOf(tune, 0, Duration(4)))
        assertEquals(2 to Duration(2), HeardAsOne.placeOf(tune, 0, Duration(10)))
        assertEquals("past them all it stays on the last", 2 to Duration(8), HeardAsOne.placeOf(tune, 0, Duration(16)))
        assertEquals("a note with nothing joined on keeps its own sixteenths", 3 to Duration(10), HeardAsOne.placeOf(tune, 3, Duration(10)))
    }

    @Test
    fun `a tie that is one note goes on into its octave slur`() {
        val tune = listOf(n(60, 8), n(72, 4, slurred = true), q(62))
        assertEquals(1, HeardAsOne.last(tune, 0))
        assertEquals("the tie's own sixteenths before the octave", 0 to Duration(7), HeardAsOne.placeOf(tune, 0, Duration(7)))
        assertEquals(1 to Duration(0), HeardAsOne.placeOf(tune, 0, Duration(8)))
    }

    @Test
    fun `black notes join by pitch class as the white ones do`() {
        assertTrue(HeardAsOne.fromOtherLetter(listOf(q(65), j(66)), 1))
        assertTrue(HeardAsOne.withBefore(listOf(q(66), j(78)), 1))
    }

    @Test
    fun `the note at a step is its midi number`() = assertEquals(72, listOf(q(60), j(72)).midiAt(1))
}
