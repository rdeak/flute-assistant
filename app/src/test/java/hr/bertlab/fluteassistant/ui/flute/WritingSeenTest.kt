// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When a writing row looks at where it stands ([WritingSeen], the flute's writing staff's and the piano's writing row's one
 * rule since 2026-12-15): after a write (the row's content changed, or a key let go), never while a step is chosen; and after
 * a tap (the caret or the choice changed, nothing else).
 */
class WritingSeenTest {

    private fun seen(content: String = "a", held: Int? = null) = WritingSeen<String>().apply { came(content, held) }

    @Test
    fun `a change of content is a write, looked at once`() {
        val seen = seen()
        assertTrue(seen.wrote("ab", chosen = null, held = null))
        seen.looked()
        assertFalse("looked at", seen.wrote("ab", chosen = null, held = null))
    }

    @Test
    fun `the content it came with is no write`() {
        assertFalse(seen().wrote("a", chosen = null, held = null))
    }

    @Test
    fun `a key let go is a write though the content stays`() {
        val seen = seen()
        assertTrue(seen.wrote("ab", chosen = null, held = 1))
        seen.looked()
        assertFalse("held on, unchanged", seen.wrote("ab", chosen = null, held = 1))
        assertTrue("let go", seen.wrote("ab", chosen = null, held = null))
    }

    @Test
    fun `a key held at the stage's coming and let go is a write`() {
        assertTrue(seen(held = 0).wrote("a", chosen = null, held = null))
    }

    @Test
    fun `a chosen step holds the row, and its choice let go moves nothing`() {
        val seen = seen()
        // A key held on the chosen step changes the content under it.
        assertFalse(seen.wrote("b", chosen = 0, held = 0))
        // Let go: the key and the choice go together, the content as it was written.
        assertTrue("the key let go is a write", seen.wrote("b", chosen = null, held = null))
        seen.looked()
        // A choice let go with no key: nothing waits.
        assertFalse(seen.wrote("b", chosen = 0, held = null))
        assertFalse(seen.wrote("b", chosen = null, held = null))
        // The content changed while a step is chosen and no key is held (a write the chosen step holds): it is cleared, and
        // the choice let go after it finds nothing waiting.
        assertFalse(seen.wrote("c", chosen = 0, held = null))
        assertFalse("the chosen step cleared the write", seen.wrote("c", chosen = null, held = null))
    }

    @Test
    fun `a write not looked at, cancelled by a newer change, waits for the next look`() {
        val seen = seen()
        assertTrue(seen.wrote("ab", chosen = null, held = null))
        // No look: a newer change of the same content cancelled the move.
        assertTrue(seen.wrote("ab", chosen = null, held = null))
    }

    @Test
    fun `a tap is the caret or the choice changed with the content the same and no key held`() {
        val seen = seen()
        assertFalse("nothing seen before", seen.tapped("a", caret = 1, chosen = null, held = null))
        assertFalse("nothing changed", seen.tapped("a", caret = 1, chosen = null, held = null))
        assertTrue("the caret moved", seen.tapped("a", caret = 0, chosen = null, held = null))
        assertTrue("a step chosen", seen.tapped("a", caret = 0, chosen = 0, held = null))
        assertTrue("the choice let go", seen.tapped("a", caret = 0, chosen = null, held = null))
    }

    @Test
    fun `a write or a key is no tap`() {
        val seen = seen()
        seen.tapped("a", caret = 1, chosen = null, held = null)
        assertFalse("the content changed with the caret", seen.tapped("ab", caret = 2, chosen = null, held = null))
        assertFalse("a key down", seen.tapped("ab", caret = 2, chosen = null, held = 1))
        assertFalse("the key let go, the choice with it", seen.tapped("ab", caret = 2, chosen = null, held = null))
        // A caret that moves while a key is held, after a state with none: no tap.
        seen.tapped("ab", caret = 2, chosen = null, held = null)
        assertFalse("the caret moved under a key held now", seen.tapped("ab", caret = 3, chosen = null, held = 1))
        // A key held on a chosen step and let go: the choice goes as the key does, which is no tap.
        seen.tapped("ab", caret = 2, chosen = 1, held = null)
        seen.tapped("ab", caret = 2, chosen = 1, held = 1)
        assertFalse(seen.tapped("ab", caret = 2, chosen = null, held = null))
    }
}
