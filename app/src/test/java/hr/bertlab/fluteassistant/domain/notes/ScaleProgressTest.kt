// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleProgressTest {

    private val gScale = KeyScale(ScaleKey.G_MAJOR)
    private val gArpeggio = KeyArpeggio(ScaleKey.G_MAJOR)

    private fun after(rounds: Int, item: ScaleItem = gScale, start: ScaleProgress = ScaleProgress.EMPTY): ScaleProgress {
        var progress = start
        repeat(rounds) { progress = progress.afterRound(item, shown = false) }
        return progress
    }

    /** This progress after [rounds] more of [item], none with a note shown. */
    private fun ScaleProgress.then(rounds: Int, item: ScaleItem): ScaleProgress = after(rounds, item, this)

    /** The stored sets of [progress], as the store hands them to [ScaleProgress.decode]. */
    private fun stored(progress: ScaleProgress): Map<ScaleKind, Set<String>?> = ScaleKind.entries.associateWith { progress.encode(it) }

    @Test
    fun `a round with no shown note fills a fifth`() {
        val one = ScaleProgress.EMPTY.afterRound(gScale, shown = false)

        assertEquals(1, one.fifthsOf(gScale))
        assertEquals(2, one.afterRound(gScale, shown = false).fifthsOf(gScale))
        assertEquals("another key is not touched", 0, one.fifthsOf(KeyScale(ScaleKey.D_MAJOR)))
    }

    @Test
    fun `a round with a shown note takes a fifth back, never below empty`() {
        val one = after(1)

        assertEquals(0, one.afterRound(gScale, shown = true).fifthsOf(gScale))
        assertEquals(0, ScaleProgress.EMPTY.afterRound(gScale, shown = true).fifthsOf(gScale))
        assertEquals(3, after(4).afterRound(gScale, shown = true).fifthsOf(gScale))
    }

    @Test
    fun `a round with a note the phone did not hear neither fills nor takes back`() {
        val two = after(2)

        assertEquals("no fifth more", two, two.afterRound(gScale, shown = false, unheard = true))
        assertEquals("nothing on an empty key", ScaleProgress.EMPTY, ScaleProgress.EMPTY.afterRound(gScale, shown = false, unheard = true))
        assertEquals("a shown note still takes one back", 1, two.afterRound(gScale, shown = true, unheard = true).fifthsOf(gScale))
        val learned = after(ScaleProgress.LEARNED_AT)
        assertEquals("a learned key stays learned", learned, learned.afterRound(gScale, shown = false, unheard = true))
    }

    @Test
    fun `at five fifths a thing is learned and keeps it`() {
        val four = after(ScaleProgress.LEARNED_AT - 1)
        assertFalse(four.isLearned(gScale))

        val learned = four.afterRound(gScale, shown = false)
        assertEquals(5, learned.fifthsOf(gScale))
        assertTrue(learned.isLearned(gScale))

        assertEquals("a shown note takes nothing from it", learned, learned.afterRound(gScale, shown = true))
        assertEquals("a sixth round adds nothing", learned, learned.afterRound(gScale, shown = false))
        assertTrue(learned.afterRound(gScale, shown = true).isLearned(gScale))
    }

    @Test
    fun `a thing never met is not learned and keeps nothing`() {
        assertEquals(0, ScaleProgress.EMPTY.fifthsOf(KeyScale(ScaleKey.F_SHARP_MINOR)))
        assertFalse(ScaleProgress.EMPTY.isLearned(KeyScale(ScaleKey.F_SHARP_MINOR)))
        assertFalse(ScaleProgress.EMPTY.isLearned(SeventhChord.DIMINISHED_FROM_E_FLAT))
        assertEquals(5, ScaleProgress.LEARNED_AT)
    }

    @Test
    fun `a fifth taken back to nothing leaves no entry, so what means the same is equal`() {
        assertEquals(ScaleProgress.EMPTY, after(1).afterRound(gScale, shown = true))
        assertEquals(ScaleProgress.EMPTY, ScaleProgress.EMPTY.afterRound(gScale, shown = true))
    }

    @Test
    fun `each thing keeps its own count`() {
        val aMinor = KeyScale(ScaleKey.A_MINOR)
        val progress = after(2, gScale).then(3, aMinor).then(4, ChromaticScale.FROM_C_SHARP)

        assertEquals(2, progress.fifthsOf(gScale))
        assertEquals(3, progress.fifthsOf(aMinor))
        assertEquals(4, progress.fifthsOf(ChromaticScale.FROM_C_SHARP))
        assertEquals(1, progress.afterRound(gScale, shown = true).fifthsOf(gScale))
        assertEquals(3, progress.afterRound(gScale, shown = true).fifthsOf(aMinor))
    }

    @Test
    fun `a scale's and an arpeggio's progress of one key are apart`() {
        val progress = after(3, gScale).then(1, gArpeggio)

        assertEquals(3, progress.fifthsOf(gScale))
        assertEquals(1, progress.fifthsOf(gArpeggio))
        assertEquals(2, progress.afterRound(gArpeggio, shown = false).fifthsOf(gArpeggio))
        assertEquals("the scale's is not touched by the arpeggio's round", 3, progress.afterRound(gArpeggio, shown = false).fifthsOf(gScale))
        assertFalse(after(5, gScale).isLearned(gArpeggio))
    }

    @Test
    fun `encode by kind and decode round-trip and leave zeros out`() {
        val progress = after(2, KeyScale(ScaleKey.B_FLAT_MAJOR)).then(1, KeyScale(ScaleKey.F_SHARP_MINOR))
            .then(1, gScale).afterRound(gScale, shown = true)
            .then(3, KeyArpeggio(ScaleKey.B_FLAT_MAJOR))
            .then(5, ChromaticScale.FROM_G)
            .then(2, SeventhChord.DOMINANT_IN_B_FLAT)

        assertEquals(setOf("B_FLAT_MAJOR:2", "F_SHARP_MINOR:1"), progress.encode(ScaleKind.SCALE))
        assertEquals(setOf("B_FLAT_MAJOR:3"), progress.encode(ScaleKind.ARPEGGIO))
        assertEquals(setOf("FROM_G:5"), progress.encode(ScaleKind.CHROMATIC))
        assertEquals(setOf("DOMINANT_IN_B_FLAT:2"), progress.encode(ScaleKind.SEVENTH))
        assertEquals(progress, ScaleProgress.decode(stored(progress)))
        ScaleKind.entries.forEach { assertEquals(emptySet<String>(), ScaleProgress.EMPTY.encode(it)) }
    }

    @Test
    fun `an old scale_progress set reads as the scales' progress`() {
        // A build of 2026-12-03 kept each key's sticker under `scale_progress`, filled by its scales and its arpeggios alike.
        val old = ScaleProgress.decode(mapOf(ScaleKind.SCALE to setOf("G_MAJOR:3", "E_MINOR:5")))

        assertEquals(ScaleProgress(mapOf(gScale to 3, KeyScale(ScaleKey.E_MINOR) to 5)), old)
        assertEquals("the arpeggios start empty", 0, old.fifthsOf(gArpeggio))
    }

    @Test
    fun `stored fifths read back leniently`() {
        val decoded = ScaleProgress.decode(
            mapOf(
                ScaleKind.SCALE to setOf(
                    "G_MAJOR:3", "H_MAJOR:2", "D_MAJOR:99", "A_MINOR:0", "E_MINOR:-4", "B_MINOR:x", "nonsense", "F_MINOR:2:1", ":2",
                    "C_MAJOR:5", "FROM_G:2",
                ),
                ScaleKind.SEVENTH to setOf("G_MAJOR:2", "DIMINISHED_FROM_E_FLAT:4"),
                ScaleKind.CHROMATIC to null,
            ),
        )

        assertEquals(
            mapOf(gScale to 3, KeyScale(ScaleKey.D_MAJOR) to 5, KeyScale(ScaleKey.C_MAJOR) to 5, SeventhChord.DIMINISHED_FROM_E_FLAT to 4),
            decoded.fifths,
        )
        assertTrue(decoded.isLearned(KeyScale(ScaleKey.D_MAJOR)))
        assertEquals("a zero is not kept", 0, decoded.fifthsOf(KeyScale(ScaleKey.A_MINOR)))
    }

    @Test
    fun `decode of nothing is empty`() {
        assertEquals(ScaleProgress.EMPTY, ScaleProgress.decode(emptyMap()))
        assertEquals(ScaleProgress.EMPTY, ScaleProgress.decode(ScaleKind.entries.associateWith { null }))
        assertEquals(ScaleProgress.EMPTY, ScaleProgress.decode(ScaleKind.entries.associateWith { emptySet() }))
        assertEquals(ScaleProgress.EMPTY, ScaleProgress.decode(mapOf(ScaleKind.SCALE to setOf("G_MAJOR:0"))))
    }
}
