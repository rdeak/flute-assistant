// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.score.Hand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The piano's keys (spec `2026-12-08-flute-piano-design.md`, "Writing it (stage 2)"): the letters in four octaves, C2 to B5. */
class PianoKeysTest {

    @Test
    fun `the octaves are C2 to B5, and C3 to B3 comes first`() {
        assertEquals(2..5, PianoKeys.octaves)
        assertEquals(3, PianoKeys.FIRST_OCTAVE)
        assertEquals(36, PianoKeys.whiteIn(0, 2)) // C2
        assertEquals(83, PianoKeys.whiteIn(6, 5)) // B5
        assertEquals(listOf(48, 50, 52, 53, 55, 57, 59), (0..6).map { PianoKeys.inOctave(it, signed = false, PianoKeys.FIRST_OCTAVE) })
        assertNull("an octave the pills do not have", PianoKeys.inOctave(0, signed = false, 1))
        assertNull(PianoKeys.inOctave(0, signed = false, 6))
        assertNull("a letter the keys do not have", PianoKeys.inOctave(7, signed = false, 3))
    }

    @Test
    fun `with the sign the letters write C sharp, E flat, F sharp, G sharp, B flat, and D and A write none`() {
        assertEquals(listOf(49, null, 51, 54, 56, null, 58), (0..6).map { PianoKeys.inOctave(it, signed = true, 3) })
        assertEquals(37, PianoKeys.inOctave(0, signed = true, 2)) // C♯2
        assertEquals(82, PianoKeys.inOctave(6, signed = true, 5)) // B♭5
    }

    @Test
    fun `a note from c1 up is the upper hand's, B3 and below the lower's`() {
        assertEquals(Hand.UPPER, PianoKeys.handOf(60))
        assertEquals(Hand.UPPER, PianoKeys.handOf(83))
        assertEquals(Hand.LOWER, PianoKeys.handOf(59))
        assertEquals(Hand.LOWER, PianoKeys.handOf(36))
    }
}
