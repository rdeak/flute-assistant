// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What came in from outside, one at a time, until the shelf deals with it (stage 2, spec "The shelf"). */
class TuneInboxTest {
    @Test
    fun `a second file takes the first one's place, and clear empties it`() {
        val inbox = TuneInbox()
        assertNull(inbox.opened.value)
        inbox.offer(Opened.Tune(score(n(67, 4))))
        inbox.offer(Opened.Refused(Refusal.OFF_THE_FLUTE))
        assertEquals(Opened.Refused(Refusal.OFF_THE_FLUTE), inbox.opened.value)
        inbox.clear()
        assertNull(inbox.opened.value)
    }

    @Test
    fun `a file is expected until it comes or is let go`() {
        val inbox = TuneInbox()
        assertFalse(inbox.reading.value)
        inbox.expect()
        assertTrue(inbox.reading.value)
        inbox.offer(Opened.Refused(Refusal.NOT_A_TUNE))
        assertFalse(inbox.reading.value)
        inbox.expect()
        inbox.clear()
        assertFalse(inbox.reading.value)
    }
}
