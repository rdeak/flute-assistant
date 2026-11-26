// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.NoteValue.HALF
import hr.bertlab.fluteassistant.domain.score.NoteValue.QUARTER
import org.junit.Assert.assertEquals
import org.junit.Test

/** Scores built by hand, read into their line. */
class LineTest {
    private val g = Pitch.of(67)
    private val a = Pitch.of(69)

    @Test
    fun `a note tied over a bar line is one sounding note`() {
        val score = Score(
            measures = listOf(
                Measure(listOf(Pitched(g, QUARTER), Pitched(g, QUARTER), Pitched(a, HALF, tieStart = true))),
                Measure(listOf(Pitched(a, QUARTER, tieStop = true))),
            ),
        )
        assertEquals(listOf(n(67, 4), n(67, 4), n(69, 12)), score.line.items)
        assertEquals(listOf(0, 0, 0), score.line.startMeasure)
        assertEquals(listOf(0, null), score.line.cuts)
    }

    @Test
    fun `rests side by side are one silence, over a bar line too`() {
        val score = Score(
            time = TimeSignature.TWO_FOUR,
            measures = listOf(
                Measure(listOf(Pitched(g, QUARTER), Rest(QUARTER))),
                Measure(listOf(Rest(QUARTER), Pitched(g, QUARTER))),
            ),
        )
        assertEquals(listOf(n(67, 4), s(8), n(67, 4)), score.line.items)
        assertEquals(listOf(0, null), score.line.cuts)
    }

    @Test
    fun `a slur's notes are slurred but for its first, and a breath follows its note`() {
        val score = Score(
            measures = listOf(
                Measure(
                    listOf(
                        Pitched(g, QUARTER, slurStart = true),
                        Pitched(a, QUARTER),
                        Pitched(g, QUARTER, slurStop = true, breath = true),
                        Pitched(a, QUARTER),
                    ),
                ),
            ),
        )
        assertEquals(listOf(n(67, 4), n(69, 4, slurred = true), n(67, 4, slurred = true), Breath, n(69, 4)), score.line.items)
        assertEquals(listOf(0, 0, 0, 0, 0), score.line.startMeasure)
    }

    @Test
    fun `a slur between two notes of one pitch is a tie`() {
        val score = Score(measures = listOf(Measure(listOf(Pitched(g, QUARTER, slurStart = true), Pitched(g, QUARTER, slurStop = true)))))
        assertEquals(listOf(n(67, 8)), score.line.items)
    }

    @Test
    fun `order merges ties and silences and says where each item went`() {
        val ordered = Line.order(listOf(Breath, n(67, 4), n(67, 2, slurred = true), s(4), s(2), Breath, Breath, n(69, 4, slurred = true)))
        assertEquals(listOf(n(67, 6), s(6), Breath, n(69, 4)), ordered.items)
        assertEquals(listOf(-1, 0, 0, 1, 1, 2, -1, 3), ordered.at)
    }

    @Test
    fun `a line in order is left as it is`() {
        val line = listOf(n(67, 4), n(79, 4, slurred = true), s(4), Breath, n(67, 4)) // an octave slur stays two notes
        assertEquals(line, Line.order(line).items)
    }
}
