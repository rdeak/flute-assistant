// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.data.musicxml.MusicXmlReader
import hr.bertlab.fluteassistant.data.musicxml.MusicXmlWriter
import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.flute.Refusal.NOT_A_TUNE
import hr.bertlab.fluteassistant.domain.flute.Refusal.NOT_WRITTEN_YET
import hr.bertlab.fluteassistant.domain.flute.Refusal.OFF_THE_FLUTE
import hr.bertlab.fluteassistant.domain.flute.Refusal.TOO_LONG
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomKey
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The check an opened file goes through (stage 2, spec "Reading and the check"): refused whole with one reason, or taken. */
class OpenedFileTest {
    private fun read(score: Score, vararg gaps: Gap) = FileReading.Read(score, gaps.toSet())

    private fun reason(reading: FileReading): Refusal? = (OpenedFile.check(reading) as? Opened.Refused)?.reason

    private fun taken(reading: FileReading): Score = (OpenedFile.check(reading) as Opened.Tune).score

    /** One bar of a quarter at [pitch], as a file could write it and [score] cannot (a spelling the app does not use). */
    private fun byHand(pitch: Pitch) = Score(TimeSignature.FOUR_FOUR, 100, listOf(Measure(listOf(Pitched(pitch, NoteValue.QUARTER)))))

    /** [count] quarters, each another pitch than the one before, so each is a step of its own. */
    private fun steps(count: Int): List<LineItem> = List(count) { n(67 + it % 2, 4) }

    @Test
    fun `the reasons, one by one`() {
        assertEquals(NOT_A_TUNE, reason(FileReading.Unreadable))
        assertEquals(NOT_A_TUNE, reason(read(score(s(16)))))
        for (gap in listOf(Gap.VALUE, Gap.BEAT, Gap.KEY, Gap.JUMP)) assertEquals("$gap", NOT_WRITTEN_YET, reason(read(score(n(67, 4)), gap)))
        assertEquals(NOT_WRITTEN_YET, reason(read(score(n(67, 4), key = KeySignature(4)))))
        assertEquals(NOT_WRITTEN_YET, reason(read(score(n(67, 4), key = KeySignature(-3)))))
        assertEquals(NOT_WRITTEN_YET, reason(read(byHand(Pitch(Letter.A, -1, 4)))))
        assertEquals(NOT_WRITTEN_YET, reason(read(byHand(Pitch(Letter.F, 2, 4)))))
        val middleShort = Score(
            TimeSignature.FOUR_FOUR, 100,
            listOf(
                Measure(listOf(Pitched(Pitch.of(67), NoteValue.WHOLE))),
                Measure(listOf(Pitched(Pitch.of(69), NoteValue.HALF), Pitched(Pitch.of(71), NoteValue.QUARTER))),
                Measure(listOf(Pitched(Pitch.of(72), NoteValue.WHOLE))),
            ),
        )
        assertEquals(NOT_WRITTEN_YET, reason(read(middleShort)))
        assertEquals(OFF_THE_FLUTE, reason(read(score(n(59, 4)))))
        assertEquals(OFF_THE_FLUTE, reason(read(score(n(97, 4)))))
        assertEquals(TOO_LONG, reason(read(score(steps(201)))))
        assertEquals(TOO_LONG, reason(read(score(n(67, 4)), Gap.LONG)))
    }

    @Test
    fun `the first reason in the table's order is the one given`() {
        assertEquals(NOT_WRITTEN_YET, reason(read(score(n(59, 4)), Gap.VALUE)))
        assertEquals(OFF_THE_FLUTE, reason(read(score(listOf(n(59, 4)) + steps(200)))))
    }

    /** Every note a gap (a jig all in triplets, M5): what the parent reads is that the app cannot write it yet. */
    @Test
    fun `a file whose every note is a gap cannot be written yet`() =
        assertEquals(Refusal.NOT_WRITTEN_YET, reason(read(Score(TimeSignature.FOUR_FOUR, 100, listOf(Measure(emptyList()))), Gap.VALUE)))

    /** A reader never hands one over ([hr.bertlab.fluteassistant.data.musicxml.MusicXmlFile] drops them); the check does not lean on that. */
    @Test
    fun `a bar with nothing in it at either end cannot be written yet`() {
        val full = Measure(listOf(Pitched(Pitch.of(67), NoteValue.WHOLE)))
        val empty = Measure(emptyList())
        assertEquals(NOT_WRITTEN_YET, reason(read(Score(TimeSignature.FOUR_FOUR, 100, listOf(empty, full)))))
        assertEquals(NOT_WRITTEN_YET, reason(read(Score(TimeSignature.FOUR_FOUR, 100, listOf(full, empty)))))
    }

    /** One rule says which bars the app writes, the engraver's: whatever the check takes is a score it leaves as it is. */
    @Test
    fun `whatever is taken is a score the app writes, however the file's bars were`() {
        val random = Random(43)
        var taken = 0
        repeat(600) {
            val time = TimeSignature.entries[random.nextInt(TimeSignature.entries.size)]
            val s = randomScore(random, time, randomKey(random), randomPickup(random, time))
            if (s.measures.isEmpty()) return@repeat
            val at = random.nextInt(s.measures.size)
            val bars = s.measures.toMutableList()
            when (random.nextInt(4)) {
                0 -> bars[at] = Measure(bars[at].notes.dropLast(1)) // a short bar, or an empty one
                1 -> bars[at] = Measure(bars[at].notes + bars[at].notes.first()) // a bar over full
                2 -> bars.add(at, Measure(emptyList())) // an empty bar, the first one too
                else -> Unit // as the app wrote it
            }
            val opened = OpenedFile.check(read(s.copy(measures = bars)))
            if (opened is Opened.Tune) {
                taken++
                assertSame("$bars", opened.score, Engraver.regular(opened.score))
            }
        }
        assertTrue("some are taken: $taken", taken > 100)
    }

    @Test
    fun `two hundred steps are taken`() = assertEquals(steps(200), taken(read(score(steps(200)))).line.items)

    @Test
    fun `a short last bar and a pickup are taken`() {
        val tune = score(n(62, 4), n(67, 16), n(69, 4), pickup = Duration.QUARTER)
        assertEquals(tune, taken(read(tune)))
    }

    @Test
    fun `the speed is brought onto the ring`() = assertEquals(200, taken(read(score(n(67, 4), tempo = 300))).tempo)

    @Test
    fun `what is taken reads back from its book file as itself`() {
        val tunes = mutableListOf(
            taken(read(score(steps(200)))),
            taken(read(score(n(62, 4), n(67, 16), n(69, 4), pickup = Duration.QUARTER))),
            taken(read(score(n(67, 4), tempo = 300))),
        )
        val random = Random(41)
        while (tunes.size < 203) {
            val time = TimeSignature.entries[random.nextInt(TimeSignature.entries.size)]
            val s = randomScore(random, time, randomKey(random), randomPickup(random, time))
            if (s.line.items.any { it is Sounding }) tunes += taken(read(s))
        }
        for (tune in tunes) assertEquals(tune, MusicXmlReader.read(MusicXmlWriter.write(tune)))
    }
}
