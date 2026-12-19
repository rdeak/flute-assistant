// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.score.Hand.LOWER
import hr.bertlab.fluteassistant.domain.score.Hand.UPPER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The piano part as the spec's "The piano part" says: its own time, its steps worked out from its notes, A0 to C8. */
class PianoPartTest {

    private fun t(ticks: Int) = PianoTime(ticks)

    private fun note(midi: Int, start: Int, end: Int, hand: Hand = UPPER) = PianoNote(Pitch.of(midi), t(start), t(end - start), hand)

    @Test
    fun `a sixteenth is 12 and a quarter 48`() {
        assertEquals(48, PianoTime.PER_QUARTER)
        assertEquals(t(12), PianoTime.of(Duration.SIXTEENTH))
        assertEquals(t(48), PianoTime.of(Duration.QUARTER))
        assertEquals(t(144), PianoTime.of(Duration.HALF + Duration.QUARTER))
        assertEquals(t(60), t(48) + t(12))
        assertEquals(t(36), t(48) - t(12))
    }

    @Test
    fun `notes begun together in both hands are one step`() {
        val part = PianoPart.of(listOf(note(48, 0, 96, LOWER), note(60, 0, 48), note(64, 0, 48)))
        assertEquals(listOf(PianoStep(t(0), t(96), part.notes)), part.steps)
        assertEquals(t(96), part.end)
        // In order: by start, the upper hand first, low to high.
        assertEquals(listOf(60, 64, 48), part.notes.map { it.pitch.midi })
    }

    @Test
    fun `a time when nothing sounds is a step with no notes`() {
        val c = note(60, 0, 48)
        val e = note(64, 96, 144)
        val part = PianoPart.of(listOf(e, c), end = t(192))
        assertEquals(
            listOf(
                PianoStep(t(0), t(48), listOf(c)),
                PianoStep(t(48), t(96), emptyList()),
                PianoStep(t(96), t(144), listOf(e)),
                PianoStep(t(144), t(192), emptyList()),
            ),
            part.steps,
        )
        assertEquals(t(192), part.end)
    }

    @Test
    fun `a part that starts later starts with a silence`() {
        val part = PianoPart.of(listOf(note(60, 96, 144)))
        assertEquals(listOf(PianoStep(t(0), t(96), emptyList()), PianoStep(t(96), t(144), part.notes)), part.steps)
    }

    @Test
    fun `a held note under a new one starts no silence`() {
        val bass = note(48, 0, 192, LOWER)
        val e = note(64, 48, 96)
        val g = note(67, 144, 192)
        val part = PianoPart.of(listOf(bass, e, g))
        assertEquals(
            listOf(PianoStep(t(0), t(48), listOf(bass)), PianoStep(t(48), t(144), listOf(e)), PianoStep(t(144), t(192), listOf(g))),
            part.steps,
        )
    }

    @Test
    fun `one hand never holds one pitch twice`() {
        val part = PianoPart.of(listOf(note(60, 0, 96), note(60, 48, 144)))
        assertEquals(listOf(note(60, 0, 48), note(60, 48, 144)), part.notes)
        // Of two begun together, the longer stays.
        assertEquals(listOf(note(62, 0, 96)), PianoPart.of(listOf(note(62, 0, 48), note(62, 0, 96))).notes)
        assertEquals(listOf(note(62, 0, 96)), PianoPart.of(listOf(note(62, 0, 96), note(62, 0, 48))).notes)
        // The other hand may hold it.
        assertEquals(2, PianoPart.of(listOf(note(60, 0, 96), note(60, 48, 144, LOWER))).notes.size)
        // One pitch is one key, however it is spelled.
        val dSharp = PianoNote(Pitch(Letter.D, 1, 4), t(48), t(96), UPPER)
        assertEquals(listOf(note(63, 0, 48), dSharp), PianoPart.of(listOf(note(63, 0, 96), dSharp)).notes)
    }

    @Test
    fun `a note off the piano is left out`() {
        val part = PianoPart.of(listOf(note(20, 0, 48), note(21, 0, 48), note(108, 0, 48), note(109, 0, 48)))
        assertEquals(listOf(21, 108).sorted(), part.notes.map { it.pitch.midi }.sorted())
        // So is one with no length, and one before the part's start.
        assertTrue(PianoPart.of(listOf(note(60, 48, 48), PianoNote(Pitch.of(60), t(-12), t(48), UPPER))).isEmpty)
    }

    @Test
    fun `an empty part has no step and a silent one is not empty`() {
        assertTrue(PianoPart.EMPTY.isEmpty)
        assertEquals(emptyList<PianoStep>(), PianoPart.EMPTY.steps)
        assertEquals(PianoPart.EMPTY, PianoPart.of(emptyList()))
        val silent = PianoPart.of(emptyList(), end = t(192))
        assertEquals(false, silent.isEmpty)
        assertEquals(listOf(PianoStep(t(0), t(192), emptyList())), silent.steps)
    }

    @Test
    fun `a part is a value`() {
        val a = PianoPart.of(listOf(note(60, 0, 48), note(48, 0, 96, LOWER)), end = t(192))
        val b = PianoPart.of(listOf(note(48, 0, 96, LOWER), note(60, 0, 48)), end = t(192))
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertTrue(a != PianoPart.of(a.notes, end = t(240)))
    }

    @Test
    fun `a score is empty only when both parts are`() {
        val piano = PianoPart.of(listOf(note(60, 0, 48)))
        assertTrue(Score().isEmpty)
        assertEquals(false, Score(piano = piano).isEmpty)
        assertEquals(false, score(n(72, 4)).isEmpty)
    }
}
