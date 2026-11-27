// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** [Listening]: the one line under the staff, and when a run's ended screen stands. */
class ListeningTest {

    @Test
    fun `early says wait for the tick, late says a little sooner`() {
        assertEquals(TunerAdvice.WAIT_FOR_TICK, Listening(index = 0, remark = StepMark.EARLY).advice)
        assertEquals(TunerAdvice.SOONER, Listening(index = 0, remark = StepMark.LATE).advice)
    }

    @Test
    fun `a line about length outranks the time's`() {
        assertEquals(TunerAdvice.TOO_LONG, Listening(index = 0, remark = StepMark.LONG).advice)
    }

    @Test
    fun `the ended line stands the ended screen`() {
        assertTrue(Listening(index = 0, often = Often.LATE).ended)
        assertFalse(Listening(index = 0).ended)
    }

    /** The order both runs kept (pinned with the old run's tests until they went in Task 12 of 2026-11-27). */
    @Test
    fun `the microphone's lines come first, then the note's pitch, the arrow, too short, and the fingers last`() {
        val wrong = WrongNote(0, 64)
        assertEquals(TunerAdvice.CHECK_FINGERS, Listening(index = 0, wrong = wrong).advice)
        assertEquals(TunerAdvice.COME_CLOSER, Listening(index = 0, wrong = wrong, hearing = Hearing.QUIET_UNCLEAR).advice)
        assertEquals(TunerAdvice.CLEAR_NOTE, Listening(index = 0, wrong = wrong, hearing = Hearing.LOUD_UNCLEAR).advice)
        assertEquals(TunerAdvice.HOLD_LONGER, Listening(index = 0, remark = StepMark.SHORT).advice)
        assertEquals(TunerAdvice.COME_CLOSER, Listening(index = 0, remark = StepMark.SHORT, hearing = Hearing.QUIET_UNCLEAR).advice)
        assertEquals(TunerAdvice.CLEAR_NOTE, Listening(index = 0, remark = StepMark.SHORT, hearing = Hearing.LOUD_UNCLEAR).advice)
        assertEquals(TunerAdvice.HOLD_LONGER, Listening(index = 0, remark = StepMark.SHORT, wrong = wrong).advice)
        assertEquals(TunerAdvice.COME_CLOSER, Listening(index = 0, pitch = Pitch.HIGH, hearing = Hearing.QUIET_UNCLEAR).advice)
        assertEquals(TunerAdvice.TOO_LOW, Listening(index = 0, pitch = Pitch.LOW, wrong = wrong).advice)
        assertEquals(TunerAdvice.TOO_HIGH, Listening(index = 1, remark = StepMark.HIGH).advice)
    }

    @Test
    fun `a note let go too early that faded asks, maybe, about the air`() {
        assertEquals(TunerAdvice.OUT_OF_AIR, Listening(index = 0, remark = StepMark.SHORT, faded = true, wrong = WrongNote(0, 64)).advice)
    }
}
