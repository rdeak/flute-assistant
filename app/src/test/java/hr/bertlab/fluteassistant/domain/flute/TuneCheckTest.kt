// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.listen.TestFrames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [TuneCheck.isNote]: whether a note heard is the written one. Its note-by-note check of the tune, the old run's, went in
 * Task 12 of 2026-11-27; these are the pitch band's pins, which the beat run keeps.
 */
class TuneCheckTest {

    /** The frequency of [midi] [cents] off it: where a note locked. */
    private fun hz(midi: Int, cents: Double) = TestFrames.hz(midi, cents)

    private val check = TuneCheck()

    @Test
    fun `the written note in any octave is that note, and another letter is not`() {
        assertTrue(check.isNote(60, null, 60))
        assertTrue(check.isNote(72, null, 60))
        assertTrue(check.isNote(48, hz(48, 0.0), 60))
        assertFalse(check.isNote(62, null, 60))
        assertFalse("C sharp is not C", check.isNote(61, null, 60))
    }

    // Since 2026-11-14 ("feedback, not stars"): the right fingering blown high is the written note.

    @Test
    fun `a note up to 75 cents above the written one is the written note blown high`() {
        assertTrue(check.isNote(72, hz(71, 71.0), 71)) // the highest of 2026-11-14 was 71.04
        assertTrue(check.isNote(72, hz(71, 48.0), 71))
    }

    @Test
    fun `a note 76 cents above, or with no pitch known, is another note`() {
        assertFalse(check.isNote(72, hz(71, 76.0), 71))
        assertFalse(check.isNote(72, null, 71))
    }

    @Test
    fun `a note under the written one is another note however near`() {
        // 2026-11-13: an f sharp fingered for g came out 52 to 72 cents under the g.
        assertFalse(check.isNote(66, hz(67, -60.0), 67))
    }

    @Test
    fun `with the band at nothing a note above is another note, as before 2026-11-14`() {
        assertFalse(TuneCheck(highCents = 0.0).isNote(72, hz(71, 60.0), 71))
    }

    @Test
    fun `a note blown high is the written note in any octave too`() {
        assertTrue(check.isNote(84, hz(83, 60.0), 71))
    }

    @Test
    fun `a slur up a semitone onto a note a little flat is that note`() {
        assertTrue(check.isNote(72, hz(72, -30.0), 72))
    }

    @Test
    fun `cents from a written note are read in its nearest octave`() {
        assertEquals(60.0, TuneCheck.centsFrom(hz(83, 60.0), 71), 1e-6)
        assertEquals(-40.0, TuneCheck.centsFrom(hz(59, -40.0), 71), 1e-6)
        assertEquals(-60.0, TuneCheck.centsFrom(hz(66, 40.0), 67), 1e-6)
    }
}
