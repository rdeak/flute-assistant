// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.engrave

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.FOUR_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.THREE_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.TWO_FOUR
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.BeamValue
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Line
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.Note
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.NoteValue.EIGHTH
import hr.bertlab.fluteassistant.domain.score.NoteValue.HALF
import hr.bertlab.fluteassistant.domain.score.NoteValue.QUARTER
import hr.bertlab.fluteassistant.domain.score.NoteValue.WHOLE
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomKey
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.score.sixteenths
import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.domain.tuner.Accidental.FLAT
import hr.bertlab.fluteassistant.domain.tuner.Accidental.NATURAL
import hr.bertlab.fluteassistant.domain.tuner.Accidental.SHARP
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import kotlin.random.Random

/** What the staff's lists (`StaffLineTest`) cannot see: the written notes the engraver stores. */
class EngraverTest {

    /** A silence ends within its bar: one that would not is refused at once (the review of 2026-11-28: writing it never ended). */
    @Test(timeout = 10_000)
    fun `rests that would run past the bar's end are refused`() {
        assertThrows(IllegalArgumentException::class.java) { Engraver.rests(Duration(16), Duration.QUARTER, FOUR_FOUR) }
        assertThrows(IllegalArgumentException::class.java) { Engraver.rests(Duration(14), Duration(6), FOUR_FOUR) }
        assertEquals(listOf(QUARTER), Engraver.rests(Duration(12), Duration.QUARTER, FOUR_FOUR))
    }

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

    // A key signature (stage 2, spec 2026-11-26-musicxml-tunes-in-design.md, "Signs under a key signature").

    /** The sign of every written pitched note, in order. */
    private fun signs(score: Score): List<Accidental?> = score.measures.flatMap { it.notes }.filterIsInstance<Pitched>().map { it.accidental }

    @Test
    fun `one sharp - F sharp has no sign, F a natural every time, and the F sharp after it its sharp`() =
        assertEquals(listOf(null, NATURAL, NATURAL, SHARP), signs(score(n(66, 4), n(65, 4), n(65, 4), n(66, 4), key = KeySignature(1))))

    @Test
    fun `two flats - B flat and E flat have no sign, B a natural, and the B flat after it its flat`() =
        assertEquals(listOf(null, null, NATURAL, FLAT), signs(score(n(70, 4), n(75, 4), n(71, 4), n(70, 4), key = KeySignature(-2))))

    @Test
    fun `a black note the key does not hold is signed every time`() =
        assertEquals(listOf(SHARP, SHARP), signs(score(n(61, 4), n(61, 4), key = KeySignature(1))))

    @Test
    fun `a sign is forgotten at the bar line`() = // F natural in bar 1, F sharp opens bar 2: no sign
        assertEquals(listOf(NATURAL, null), signs(score(n(65, 16), n(66, 4), key = KeySignature(1))))

    @Test
    fun `a regular score keeps its key signature and pickup when it is written again`() {
        val tieToNothing = Score(
            TWO_FOUR, 100,
            listOf(Measure(listOf(Pitched(Pitch.of(62), QUARTER, tieStart = true))), Measure(listOf(Pitched(Pitch.of(65), HALF)))),
            key = KeySignature(1), pickup = Duration.QUARTER,
        )
        val written = Engraver.regular(tieToNothing)
        assertEquals(KeySignature(1) to Duration.QUARTER, written.key to written.pickup)
        assertEquals(score(n(62, 4), n(65, 8), time = TWO_FOUR, key = KeySignature(1), pickup = Duration.QUARTER), written)
    }

    @Test
    fun `a silence is written as the app writes rests`() {
        assertEquals(listOf(NoteValue.DOTTED_HALF), Engraver.rests(Duration.ZERO, Duration(12), THREE_FOUR))
        assertEquals(listOf(QUARTER), Engraver.rests(Duration.QUARTER, Duration.QUARTER, FOUR_FOUR))
        // From the "and" of beat 1, three quarters long: up to the beat, then the longest that fits, as rests are written.
        assertEquals(listOf(EIGHTH, HALF, EIGHTH), Engraver.rests(Duration.EIGHTH, Duration(12), FOUR_FOUR))
    }

    // A pickup (stage 2, "The pickup in the engraver").

    @Test
    fun `a pickup of a quarter is a bar of its own and the bars after it are full`() {
        val s = score(n(62, 4), n(67, 8), n(71, 4), n(69, 4), n(67, 16), pickup = Duration.QUARTER)
        assertEquals(listOf(4, 16, 16), s.measures.map { it.duration.sixteenths })
    }

    @Test
    fun `a pickup counts its beats from the bar's end`() { // three eighths: the first stands alone, the last two share beat 4
        val s = score(n(60, 2), n(62, 2), n(64, 2), n(65, 16), pickup = Duration(6))
        assertEquals(listOf(emptyList(), listOf(BeamValue.BEGIN), listOf(BeamValue.END)), s.measures[0].notes.map { (it as Pitched).beams })
    }

    @Test
    fun `a pickup of a bar or more is none`() =
        assertEquals(Duration.ZERO, score(n(60, 4), pickup = Duration.WHOLE).pickup)

    /**
     * The pickup is how long the first bar is when it is short (spec, "The key signature and the pickup"), and a file
     * can say no more than that: a tune that ends inside its pickup's bar has as pickup what it holds, an empty one none.
     * So a book reads back from its file as the score that was saved.
     */
    @Test
    fun `a tune that ends inside its pickup's bar has as pickup what it holds`() {
        assertEquals(Duration.EIGHTH, score(n(65, 2), pickup = Duration.QUARTER).pickup)
        assertEquals(Duration.ZERO, score(pickup = Duration.QUARTER).pickup)
        val shortened = Engraver.replace(score(n(65, 2), n(67, 2), n(69, 16), pickup = Duration.QUARTER), listOf(n(65, 2)))
        assertEquals(score(n(65, 2), pickup = Duration.EIGHTH), shortened)
    }

    @Test
    fun `a first bar shorter than its pickup is not regular`() {
        val s = score(n(65, 2), pickup = Duration.EIGHTH)
        assertEquals(s, Engraver.regular(s.copy(pickup = Duration.QUARTER)))
        assertEquals(Score(TWO_FOUR, 100), Engraver.regular(Score(TWO_FOUR, 100, pickup = Duration.QUARTER)))
    }

    @Test
    fun `a short first bar is regular only as the pickup`() {
        val s = score(n(62, 4), n(67, 16), pickup = Duration.QUARTER)
        assertSame(s, Engraver.regular(s))
        assertEquals(listOf(16, 4), Engraver.regular(s.copy(pickup = Duration.ZERO)).measures.map { it.duration.sixteenths })
    }

    // A score from a file made one the app writes (stage 2, `Engraver.adopt`): its bars' notes kept, the rest the app's.

    /** One bar of 4/4 holding [notes], as a file wrote it. */
    private fun bar(vararg notes: Note, key: KeySignature = KeySignature.NONE) = Score(FOUR_FOUR, 100, listOf(Measure(notes.toList())), key = key)

    private fun g(value: NoteValue = QUARTER) = Pitched(Pitch.of(67), value)

    @Test
    fun `the file's split of a long note is kept`() {
        val file = bar(g().copy(tieStart = true), g(EIGHTH).copy(tieStop = true), Rest(EIGHTH), Pitched(Pitch.of(69), HALF))
        val notes = Engraver.adopt(file).measures[0].notes
        assertEquals(listOf(QUARTER, EIGHTH, EIGHTH, HALF), notes.map { it.value })
        assertEquals(listOf(true, false), notes.take(2).map { (it as Pitched).tieStart })
        assertEquals(listOf(false, true), notes.take(2).map { (it as Pitched).tieStop })
    }

    @Test
    fun `signs are the app's`() =
        assertEquals(NATURAL, (Engraver.adopt(bar(Pitched(Pitch.of(65), WHOLE), key = KeySignature(1))).measures[0].notes[0] as Pitched).accidental)

    // ---- the scales game's staff has no bar lines: its signs follow the rule as if the whole round were one bar ----

    private fun p(letter: Letter, alter: Int, octave: Int) = Pitch(letter, alter, octave)

    @Test
    fun `as one bar, the melodic minor coming down gets a natural after its sharp`() {
        val up = listOf(p(Letter.A, 0, 4), p(Letter.B, 0, 4), p(Letter.C, 0, 5), p(Letter.D, 0, 5), p(Letter.E, 0, 5), p(Letter.F, 1, 5), p(Letter.G, 1, 5), p(Letter.A, 0, 5))
        val down = listOf(p(Letter.G, 0, 5), p(Letter.F, 0, 5), p(Letter.E, 0, 5), p(Letter.D, 0, 5), p(Letter.C, 0, 5), p(Letter.B, 0, 4), p(Letter.A, 0, 4))
        assertEquals(
            listOf(null, null, null, null, null, SHARP, SHARP, null, NATURAL, NATURAL, null, null, null, null, null),
            Engraver.signsInOneBar(up + down, KeySignature.NONE),
        )
    }

    /** Over two octaves a place is a place: F sharp5 and F sharp6 are two, and a natural follows only a sign on its own. */
    @Test
    fun `as one bar, a place an octave apart is its own place`() {
        val pitches = listOf(p(Letter.F, 1, 5), p(Letter.F, 0, 6), p(Letter.F, 1, 6), p(Letter.F, 0, 5), p(Letter.F, 0, 6))
        // F5's sharp does not sign the higher F, which has no sign of its own yet; F6's later sharp signs the natural after it.
        assertEquals(listOf(SHARP, null, SHARP, NATURAL, NATURAL), Engraver.signsInOneBar(pitches, KeySignature.NONE))
    }

    @Test
    fun `as one bar, the melodic minor over two octaves gets its naturals coming down in both octaves`() {
        val notes = ScaleNotes.of(Scale(p(Letter.A, 0, 4), Mode.MELODIC_MINOR, Span.TWO_OCTAVES, Shape.SCALE))
        assertEquals(29, notes.size)
        val up = listOf(null, null, null, null, null, SHARP, SHARP, null, null, null, null, null, SHARP, SHARP, null)
        // Down from A6: G6 and F6 after the second octave's sharps, then A5 to C... untouched, G5 and F5 after the first octave's.
        val down = listOf(NATURAL, NATURAL, null, null, null, null, null, NATURAL, NATURAL, null, null, null, null, null)
        assertEquals(up + down, Engraver.signsInOneBar(notes, KeySignature.NONE))
    }

    @Test
    fun `as one bar, D major's F sharp and C sharp take no sign`() {
        val up = listOf(p(Letter.D, 0, 4), p(Letter.E, 0, 4), p(Letter.F, 1, 4), p(Letter.G, 0, 4), p(Letter.A, 0, 4), p(Letter.B, 0, 4), p(Letter.C, 1, 5), p(Letter.D, 0, 5))
        val down = listOf(p(Letter.C, 1, 5), p(Letter.B, 0, 4), p(Letter.A, 0, 4), p(Letter.G, 0, 4), p(Letter.F, 1, 4), p(Letter.E, 0, 4), p(Letter.D, 0, 4))
        assertEquals(List(15) { null }, Engraver.signsInOneBar(up + down, KeySignature(2)))
    }

    @Test
    fun `as one bar, E minor's harmonic D sharp is signed every time`() {
        val up = listOf(p(Letter.E, 0, 4), p(Letter.F, 1, 4), p(Letter.G, 0, 4), p(Letter.A, 0, 4), p(Letter.B, 0, 4), p(Letter.C, 0, 5), p(Letter.D, 1, 5), p(Letter.E, 0, 5))
        val down = listOf(p(Letter.D, 1, 5), p(Letter.C, 0, 5), p(Letter.B, 0, 4), p(Letter.A, 0, 4), p(Letter.G, 0, 4), p(Letter.F, 1, 4), p(Letter.E, 0, 4))
        assertEquals(
            listOf(null, null, null, null, null, null, SHARP, null, SHARP, null, null, null, null, null, null),
            Engraver.signsInOneBar(up + down, KeySignature(1)),
        )
    }

    @Test
    fun `beams are the app's`() {
        val eighths = List(4) { Pitched(Pitch.of(67 + it), EIGHTH) }.toTypedArray()
        val notes = Engraver.adopt(bar(*eighths, Pitched(Pitch.of(72), HALF))).measures[0].notes
        assertEquals(listOf(BeamValue.BEGIN, BeamValue.END, BeamValue.BEGIN, BeamValue.END), notes.take(4).map { (it as Pitched).beams.single() })
    }

    @Test
    fun `a tie to another pitch goes`() {
        val notes = Engraver.adopt(bar(g().copy(tieStart = true), Pitched(Pitch.of(69), QUARTER, tieStop = true), Pitched(Pitch.of(71), HALF))).measures[0].notes
        assertEquals(listOf(false, false), notes.take(2).map { (it as Pitched).tieStart || it.tieStop })
    }

    @Test
    fun `a slur over a repeated note is split there`() {
        val file = bar(g().copy(slurStart = true), Pitched(Pitch.of(69), QUARTER), Pitched(Pitch.of(69), QUARTER), Pitched(Pitch.of(71), QUARTER, slurStop = true))
        val line = Engraver.adopt(file).line.items
        assertEquals(4, line.size)
        assertEquals(listOf(false, true, false, true), line.map { (it as Sounding).slurred })
    }

    @Test
    fun `a slur left open over a rest ends`() {
        val adopted = Engraver.adopt(bar(g().copy(slurStart = true), Rest(QUARTER), Pitched(Pitch.of(69), HALF)))
        assertEquals(listOf(n(67, 4), s(4), n(69, 8)), adopted.line.items)
        assertEquals(false, (adopted.measures[0].notes[0] as Pitched).slurStart)
    }

    @Test
    fun `what the app wrote is adopted as it is`() {
        val random = Random(51)
        repeat(200) { round ->
            val time = TimeSignature.entries[round % TimeSignature.entries.size]
            val s = randomScore(random, time, randomKey(random), randomPickup(random, time))
            assertEquals("$s", s, Engraver.adopt(s))
        }
    }
}
