// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleProgressTest {

    private fun after(rounds: Int, key: ScaleKey = ScaleKey.G_MAJOR, start: ScaleProgress = ScaleProgress.EMPTY): ScaleProgress {
        var progress = start
        repeat(rounds) { progress = progress.afterRound(key, shown = false) }
        return progress
    }

    @Test
    fun `a round with no shown note fills a fifth`() {
        val one = ScaleProgress.EMPTY.afterRound(ScaleKey.G_MAJOR, shown = false)

        assertEquals(1, one.fifthsOf(ScaleKey.G_MAJOR))
        assertEquals(2, one.afterRound(ScaleKey.G_MAJOR, shown = false).fifthsOf(ScaleKey.G_MAJOR))
        assertEquals("another key is not touched", 0, one.fifthsOf(ScaleKey.D_MAJOR))
    }

    @Test
    fun `a round with a shown note takes a fifth back, never below empty`() {
        val one = after(1)

        assertEquals(0, one.afterRound(ScaleKey.G_MAJOR, shown = true).fifthsOf(ScaleKey.G_MAJOR))
        assertEquals(0, ScaleProgress.EMPTY.afterRound(ScaleKey.G_MAJOR, shown = true).fifthsOf(ScaleKey.G_MAJOR))
        assertEquals(3, after(4).afterRound(ScaleKey.G_MAJOR, shown = true).fifthsOf(ScaleKey.G_MAJOR))
    }

    @Test
    fun `a round with a note the phone did not hear neither fills nor takes back`() {
        val two = after(2)

        assertEquals("no fifth more", two, two.afterRound(ScaleKey.G_MAJOR, shown = false, unheard = true))
        assertEquals("nothing on an empty key", ScaleProgress.EMPTY, ScaleProgress.EMPTY.afterRound(ScaleKey.G_MAJOR, shown = false, unheard = true))
        assertEquals("a shown note still takes one back", 1, two.afterRound(ScaleKey.G_MAJOR, shown = true, unheard = true).fifthsOf(ScaleKey.G_MAJOR))
        val learned = after(ScaleProgress.LEARNED_AT)
        assertEquals("a learned key stays learned", learned, learned.afterRound(ScaleKey.G_MAJOR, shown = false, unheard = true))
    }

    @Test
    fun `at five fifths a key is learned and keeps it`() {
        val four = after(ScaleProgress.LEARNED_AT - 1)
        assertFalse(four.isLearned(ScaleKey.G_MAJOR))

        val learned = four.afterRound(ScaleKey.G_MAJOR, shown = false)
        assertEquals(5, learned.fifthsOf(ScaleKey.G_MAJOR))
        assertTrue(learned.isLearned(ScaleKey.G_MAJOR))

        assertEquals("a shown note takes nothing from it", learned, learned.afterRound(ScaleKey.G_MAJOR, shown = true))
        assertEquals("a sixth round adds nothing", learned, learned.afterRound(ScaleKey.G_MAJOR, shown = false))
        assertTrue(learned.afterRound(ScaleKey.G_MAJOR, shown = true).isLearned(ScaleKey.G_MAJOR))
    }

    @Test
    fun `a key never met is not learned and keeps nothing`() {
        assertEquals(0, ScaleProgress.EMPTY.fifthsOf(ScaleKey.F_SHARP_MINOR))
        assertFalse(ScaleProgress.EMPTY.isLearned(ScaleKey.F_SHARP_MINOR))
        assertEquals(5, ScaleProgress.LEARNED_AT)
    }

    @Test
    fun `a fifth taken back to nothing leaves no entry, so what means the same is equal`() {
        assertEquals(ScaleProgress.EMPTY, after(1).afterRound(ScaleKey.G_MAJOR, shown = true))
        assertEquals(ScaleProgress.EMPTY, ScaleProgress.EMPTY.afterRound(ScaleKey.G_MAJOR, shown = true))
    }

    @Test
    fun `each key keeps its own count`() {
        val progress = after(2, ScaleKey.G_MAJOR).let { after(3, ScaleKey.A_MINOR, it) }

        assertEquals(2, progress.fifthsOf(ScaleKey.G_MAJOR))
        assertEquals(3, progress.fifthsOf(ScaleKey.A_MINOR))
        assertEquals(1, progress.afterRound(ScaleKey.G_MAJOR, shown = true).fifthsOf(ScaleKey.G_MAJOR))
        assertEquals(3, progress.afterRound(ScaleKey.G_MAJOR, shown = true).fifthsOf(ScaleKey.A_MINOR))
    }

    @Test
    fun `encode and decode round-trip and leave zeros out`() {
        val progress = after(2, ScaleKey.B_FLAT_MAJOR).let { after(1, ScaleKey.F_SHARP_MINOR, it) }
            .let { after(1, ScaleKey.G_MAJOR, it) }.afterRound(ScaleKey.G_MAJOR, shown = true)

        assertEquals(setOf("B_FLAT_MAJOR:2", "F_SHARP_MINOR:1"), progress.encode())
        assertEquals(progress, ScaleProgress.decode(progress.encode()))
        assertEquals(emptySet<String>(), ScaleProgress.EMPTY.encode())
    }

    @Test
    fun `stored fifths read back leniently`() {
        val decoded = ScaleProgress.decode(
            setOf(
                "G_MAJOR:3", "H_MAJOR:2", "D_MAJOR:99", "A_MINOR:0", "E_MINOR:-4", "B_MINOR:x", "nonsense", "F_MINOR:2:1", ":2",
                "C_MAJOR:5",
            ),
        )

        assertEquals(mapOf(ScaleKey.G_MAJOR to 3, ScaleKey.D_MAJOR to 5, ScaleKey.C_MAJOR to 5), decoded.fifths)
        assertTrue(decoded.isLearned(ScaleKey.D_MAJOR))
        assertEquals("a zero is not kept", 0, decoded.fifthsOf(ScaleKey.A_MINOR))
    }

    @Test
    fun `decode of nothing is empty`() {
        assertEquals(ScaleProgress.EMPTY, ScaleProgress.decode(null))
        assertEquals(ScaleProgress.EMPTY, ScaleProgress.decode(emptySet()))
        assertEquals(ScaleProgress.EMPTY, ScaleProgress.decode(setOf("G_MAJOR:0")))
    }
}
