// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.FOUR_FOUR
import hr.bertlab.fluteassistant.domain.score.Articulation.ACCENT
import hr.bertlab.fluteassistant.domain.score.Articulation.STACCATO
import hr.bertlab.fluteassistant.domain.score.Articulation.TENUTO
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * How the line carries the marks (plan `2026-12-09-flute-marks-and-dynamics.md`, "Calls made here"): a tied note's
 * articulations are its pieces' union and its fermata any piece's; its loudness and hairpin are its first piece's, and one
 * on a later piece goes to the next item that begins; two items joined keep the first's.
 */
class LineMarksTest {
    private val g = Pitch.of(67)

    private fun bars(vararg bars: List<Note>) = Score(FOUR_FOUR, 100, bars.map { Measure(it) })

    @Test
    fun `a tied note's articulations are its pieces' and its fermata any piece's`() {
        val score = bars(
            listOf(
                Pitched(g, NoteValue.HALF, tieStart = true, marks = Marks(setOf(STACCATO))),
                Pitched(g, NoteValue.HALF, tieStop = true, tieStart = true, marks = Marks(setOf(ACCENT), fermata = true)),
            ),
            listOf(Pitched(g, NoteValue.QUARTER, tieStop = true, marks = Marks(setOf(TENUTO)))),
        )
        assertEquals(listOf(Sounding(g, Duration(20), marks = Marks(setOf(STACCATO, ACCENT, TENUTO), fermata = true))), score.line.items)
    }

    @Test
    fun `a loudness on a tie's later piece goes to the next item`() {
        val score = bars(
            listOf(
                Pitched(g, NoteValue.HALF, tieStart = true, marks = Marks(loudness = Loudness.P)),
                Pitched(g, NoteValue.QUARTER, tieStop = true, marks = Marks(loudness = Loudness.F, hairpin = Hairpin.CRESCENDO)),
                Pitched(Pitch.of(69), NoteValue.QUARTER),
            ),
        )
        assertEquals(
            listOf(
                Sounding(g, Duration(12), marks = Marks(loudness = Loudness.P)),
                Sounding(Pitch.of(69), Duration(4), marks = Marks(loudness = Loudness.F, hairpin = Hairpin.CRESCENDO)),
            ),
            score.line.items,
        )
    }

    @Test
    fun `a loudness on the second rest of a silence goes to the next item, unless it has its own`() {
        val moved = bars(
            listOf(
                Rest(NoteValue.QUARTER),
                Rest(NoteValue.QUARTER, marks = Marks(loudness = Loudness.MF)),
                Pitched(g, NoteValue.HALF),
            ),
        )
        assertEquals(listOf(s(8), Sounding(g, Duration(8), marks = Marks(loudness = Loudness.MF))), moved.line.items)
        val kept = bars(
            listOf(
                Rest(NoteValue.QUARTER),
                Rest(NoteValue.QUARTER, marks = Marks(loudness = Loudness.MF)),
                Pitched(g, NoteValue.HALF, marks = Marks(loudness = Loudness.PP)),
            ),
        )
        assertEquals(listOf(s(8), Sounding(g, Duration(8), marks = Marks(loudness = Loudness.PP))), kept.line.items)
    }

    @Test
    fun `a loudness on the last item's later piece is dropped`() {
        val score = bars(
            listOf(
                Pitched(g, NoteValue.HALF, tieStart = true),
                Pitched(g, NoteValue.HALF, tieStop = true, marks = Marks(loudness = Loudness.FF, hairpin = Hairpin.DIMINUENDO)),
            ),
        )
        assertEquals(listOf(n(67, 16)), score.line.items)
    }

    @Test
    fun `order joins keep the first's marks and take what it lacks from the second`() {
        val first = Marks(setOf(STACCATO), loudness = Loudness.P)
        val second = Marks(setOf(ACCENT), fermata = true, loudness = Loudness.F, hairpin = Hairpin.CRESCENDO)
        val tie = Line.order(listOf(n(67, 4).copy(marks = first), n(67, 4, slurred = true).copy(marks = second))).items
        assertEquals(listOf(n(67, 8).copy(marks = Marks(setOf(STACCATO), fermata = true, loudness = Loudness.P, hairpin = Hairpin.CRESCENDO))), tie)
        val silence = Line.order(listOf(s(4), s(4).copy(marks = Marks(fermata = true, loudness = Loudness.MP)))).items
        assertEquals(listOf(s(8).copy(marks = Marks(fermata = true, loudness = Loudness.MP))), silence)
        assertEquals(Marks(setOf(STACCATO), true, Loudness.P, Hairpin.CRESCENDO), first.joinedWith(second))
    }

    @Test
    fun `a breath carries none`() {
        assertEquals(Marks.NONE, Breath.marks)
        val score = bars(listOf(Pitched(g, NoteValue.WHOLE, breath = true, marks = Marks(fermata = true))))
        assertEquals(listOf(n(67, 16).copy(marks = Marks(fermata = true)), Breath), score.line.items)
    }

    @Test
    fun `a score with no marks reads as before`() {
        val score = bars(listOf(Pitched(g, NoteValue.HALF, tieStart = true), Pitched(g, NoteValue.QUARTER, tieStop = true), Rest(NoteValue.QUARTER)))
        assertEquals(listOf(n(67, 12), s(4)), score.line.items)
        score.line.items.forEach { assertEquals(Marks.NONE, it.marks) }
    }
}
