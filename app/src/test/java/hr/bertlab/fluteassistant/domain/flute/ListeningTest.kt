// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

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
}
