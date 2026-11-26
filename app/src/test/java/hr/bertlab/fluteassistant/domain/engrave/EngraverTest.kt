// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.engrave

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.FOUR_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.THREE_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.TWO_FOUR
import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Line
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.NoteValue.EIGHTH
import hr.bertlab.fluteassistant.domain.score.NoteValue.HALF
import hr.bertlab.fluteassistant.domain.score.NoteValue.QUARTER
import hr.bertlab.fluteassistant.domain.score.NoteValue.WHOLE
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.sixteenths
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.random.Random

/** What the staff's lists (`StaffLineTest`) cannot see: the written notes the engraver stores. */
class EngraverTest {

    @Test
    fun `a note over a bar line is two tied notes`() {
        val score = Engraver.write(listOf(n(67, 4), n(69, 4), n(71, 12)), FOUR_FOUR, 100)
        assertEquals(Pitched(Pitch.of(71), HALF, tieStart = true), score.measures[0].notes[2])
        assertEquals(listOf(Pitched(Pitch.of(71), QUARTER, tieStop = true)), score.measures[1].notes)
    }

    @Test
    fun `beams, a slur, a sign and a breath are stored on the notes`() {
        val notes = Engraver.write(listOf(n(66, 2), n(67, 2, slurred = true), Breath, n(66, 4)), FOUR_FOUR, 100).measures[0].notes
        assertEquals(Pitched(Pitch.of(66), EIGHTH, slurStart = true, beams = listOf(BeamValue.BEGIN), accidental = Accidental.SHARP), notes[0])
        assertEquals(Pitched(Pitch.of(67), EIGHTH, slurStop = true, beams = listOf(BeamValue.END), breath = true), notes[1])
        // A black note carries its own sign each time, as the staff has drawn it since 2026-11-16 (`Bars.signFor`).
        assertEquals(Pitched(Pitch.of(66), QUARTER, accidental = Accidental.SHARP), notes[2])
    }

    @Test
    fun `what is written reads back as the line`() {
        val line = listOf(n(67, 6), n(79, 3, slurred = true), s(9), Breath, n(61, 16), n(61, 1))
        for (time in TimeSignature.entries) assertEquals(time.label, line, Engraver.write(line, time, 100).line.items)
    }

    @Test
    fun `any line in order reads back as itself, in every time signature`() {
        // The keys rely on it: the writer's tune is its score's line (ScoreWriter.tune).
        val random = Random(4)
        repeat(3_000) { round ->
            val time = TimeSignature.entries[round % TimeSignature.entries.size]
            val items = Line.order(
                List(random.nextInt(30)) {
                    when (random.nextInt(8)) {
                        0 -> Breath
                        1 -> s(1 + random.nextInt(40))
                        else -> n(FluteRange.midiRange.random(random), 1 + random.nextInt(40), slurred = random.nextBoolean())
                    }
                },
            ).items
            assertEquals("${time.label} $items", items, Engraver.write(items, time, 100).line.items)
        }
    }

    @Test
    fun `every bar but the last is full`() {
        val score = Engraver.write(listOf(n(67, 16), n(69, 16), n(71, 3)), THREE_FOUR, 100)
        assertEquals(listOf(12, 12, 11), score.measures.map { it.duration.sixteenths })
    }

    @Test
    fun `a regular score is itself, and one that is not is written again`() {
        val score = Engraver.write(listOf(n(67, 4), n(69, 12)), TWO_FOUR, 100)
        assertSame(score, Engraver.regular(score))
        val overFull = Score(TWO_FOUR, 100, listOf(Measure(listOf(Pitched(Pitch.of(67), WHOLE)))))
        assertEquals(Engraver.write(listOf(n(67, 16)), TWO_FOUR, 100), Engraver.regular(overFull))
        val tieToNothing = Score(TWO_FOUR, 100, listOf(Measure(listOf(Pitched(Pitch.of(67), HALF, tieStart = true)))))
        assertEquals(Engraver.write(listOf(n(67, 8)), TWO_FOUR, 100), Engraver.regular(tieToNothing))
    }

    @Test
    fun `a breath inside a tie breaks it and is written again`() {
        // The breath closes the note's item, so the tie runs to nothing: two notes and a breath, as the line reads it.
        val torn = Score(
            TWO_FOUR,
            100,
            listOf(Measure(listOf(Pitched(Pitch.of(67), QUARTER, tieStart = true, breath = true), Pitched(Pitch.of(67), QUARTER, tieStop = true)))),
        )
        assertEquals(Engraver.write(listOf(n(67, 4), Breath, n(67, 4)), TWO_FOUR, 100), Engraver.regular(torn))
    }

    @Test
    fun `an empty line is a score with no measure`() =
        assertEquals(emptyList<Measure>(), Engraver.write(emptyList(), FOUR_FOUR, 100).measures)
}
