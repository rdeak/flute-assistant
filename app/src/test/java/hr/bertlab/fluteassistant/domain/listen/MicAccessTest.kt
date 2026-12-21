// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.listen

import org.junit.Assert.assertEquals
import org.junit.Test

/** What the phone says of the microphone, the one rule the tuner, the flute and the notes tab's listening games keep. */
class MicAccessTest {

    @Test
    fun `nothing is known before the phone was asked`() {
        assertEquals(MicAccess(granted = false, blocked = false), MicAccess())
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `a yes to the question is a grant with no block`() {
        assertEquals(MicAccess(granted = true), MicAccess.answered(granted = true, canAskAgain = true))
        // The phone says nothing useful of asking again after a yes: a grant is never a block.
        assertEquals(MicAccess(granted = true), MicAccess.answered(granted = true, canAskAgain = false))
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `a no the phone will ask about again is no block`() {
        assertEquals(MicAccess(granted = false, blocked = false), MicAccess.answered(granted = false, canAskAgain = true))
    }

    @Suppress("KotlinMisorderedAssertEqualsArguments")
    @Test
    fun `a no the phone will not ask about again is a block`() {
        assertEquals(MicAccess(granted = false, blocked = true), MicAccess.answered(granted = false, canAskAgain = false))
    }

    @Test
    fun `a look that finds a yes ends the block`() {
        assertEquals(MicAccess(granted = true), MicAccess(blocked = true).seen(granted = true))
    }

    @Test
    fun `a look that finds a no keeps what was known of the block`() {
        assertEquals(MicAccess(blocked = true), MicAccess(blocked = true).seen(granted = false))
        assertEquals(MicAccess(), MicAccess().seen(granted = false))
    }

    @Test
    fun `a permission taken away in the phone's settings is no block by itself`() {
        assertEquals(MicAccess(), MicAccess(granted = true).seen(granted = false))
    }
}
