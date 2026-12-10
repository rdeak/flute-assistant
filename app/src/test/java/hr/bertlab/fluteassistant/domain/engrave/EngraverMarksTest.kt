// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.engrave

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.FOUR_FOUR
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Articulation.ACCENT
import hr.bertlab.fluteassistant.domain.score.Articulation.STACCATO
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.Line
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Measure
import hr.bertlab.fluteassistant.domain.score.Note
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Pitched
import hr.bertlab.fluteassistant.domain.score.Rest
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomKey
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

/**
 * Where the engraver puts the marks (plan `2026-12-09-flute-marks-and-dynamics.md`, "Calls made here"): an item's
 * articulations, loudness and hairpin on its first written piece, its fermata on its last, and no other piece any; a file's
 * marks moved to the pieces the app writes; and a line with none written as before.
 */
class EngraverMarksTest {
    private val all = Marks(setOf(STACCATO, ACCENT), fermata = true, loudness = Loudness.F, hairpin = Hairpin.CRESCENDO)

    private fun notes(score: Score): List<Note> = score.measures.flatMap { it.notes }

    @Test
    fun `measures put articulations loudness and hairpin on the first piece and the fermata on the last`() {
        // Over a bar line: twelve sixteenths from beat 4 are a quarter tied to a half.
        val overBar = notes(Engraver.write(listOf(n(60, 12), n(62, 12).copy(marks = all)), FOUR_FOUR, 100))
        assertEquals(listOf(NoteValue.DOTTED_HALF, NoteValue.QUARTER, NoteValue.HALF), overBar.map { it.value })
        assertEquals(Marks(setOf(STACCATO, ACCENT), loudness = Loudness.F, hairpin = Hairpin.CRESCENDO), overBar[1].marks)
        assertEquals(Marks(fermata = true), overBar[2].marks)
        // Over the beat's split (R2): from beat 2, ten sixteenths are a quarter tied to a dotted quarter.
        val split = notes(Engraver.write(listOf(n(60, 4), n(62, 10).copy(marks = all)), FOUR_FOUR, 100))
        assertEquals(listOf(NoteValue.QUARTER, NoteValue.QUARTER, NoteValue.DOTTED_QUARTER), split.map { it.value })
        assertEquals(Marks(setOf(STACCATO, ACCENT), loudness = Loudness.F, hairpin = Hairpin.CRESCENDO), split[1].marks)
        assertEquals(Marks(fermata = true), split[2].marks)
        // One piece has them all.
        assertEquals(all, notes(Engraver.write(listOf(n(62, 4).copy(marks = all)), FOUR_FOUR, 100))[0].marks)
    }

    @Test
    fun `a silence's loudness is on its first rest`() {
        val marks = Marks(fermata = true, loudness = Loudness.P, hairpin = Hairpin.DIMINUENDO)
        val rests = notes(Engraver.write(listOf(s(20).copy(marks = marks), n(60, 4)), FOUR_FOUR, 100))
        assertEquals(listOf(NoteValue.WHOLE, NoteValue.QUARTER), rests.take(2).map { it.value })
        assertEquals(Marks(loudness = Loudness.P, hairpin = Hairpin.DIMINUENDO), rests[0].marks)
        assertEquals(Marks(fermata = true), rests[1].marks)
        assertEquals(Marks.NONE, rests[2].marks)
    }

    @Test
    fun `the line read back from a written score has the marks it was written with`() {
        val random = Random(5)
        repeat(500) { round ->
            val time = TimeSignature.entries[round % TimeSignature.entries.size]
            val line = Line.order(List(random.nextInt(25)) { markedItem(random) }).items
            val written = Engraver.write(line, time, 100, randomKey(random), randomPickup(random, time))
            assertEquals("${time.label}: $line", line, written.line.items)
        }
    }

    @Test
    fun `adopt moves a file's marks to the app's pieces`() {
        val g = Pitch.of(67)
        // A file's tied G with its staccato on the second piece and its fermata on the first, then a rest whose loudness
        // stands on its second piece.
        val file = Score(
            FOUR_FOUR, 100,
            listOf(
                Measure(
                    listOf(
                        Pitched(g, NoteValue.HALF, tieStart = true, marks = Marks(fermata = true, loudness = Loudness.MP)),
                        Pitched(g, NoteValue.QUARTER, tieStop = true, marks = Marks(setOf(STACCATO))),
                        Rest(NoteValue.EIGHTH),
                        Rest(NoteValue.EIGHTH, marks = Marks(loudness = Loudness.F)),
                    ),
                ),
                Measure(listOf(Pitched(Pitch.of(69), NoteValue.WHOLE))),
            ),
        )
        val adopted = Engraver.adopt(file)
        val written = notes(adopted)
        assertEquals(Marks(setOf(STACCATO), loudness = Loudness.MP), written[0].marks)
        assertEquals(Marks(fermata = true), written[1].marks)
        assertEquals(listOf(Marks.NONE, Marks.NONE), written.subList(2, 4).map { it.marks })
        assertEquals(Marks(loudness = Loudness.F), written[4].marks)
        assertEquals(file.line.items, adopted.line.items)
        // What adopt wrote is where it puts them: adopted again, it is the same.
        assertEquals(adopted, Engraver.adopt(adopted))
    }

    @Test
    fun `a score with no marks is written as before`() {
        val random = Random(6)
        repeat(500) { round ->
            val time = TimeSignature.entries[round % TimeSignature.entries.size]
            val marked = List(random.nextInt(25)) { markedItem(random) }
            val plain = marked.map(::plain)
            val withMarks = Engraver.write(marked, time, 100)
            val without = Engraver.write(plain, time, 100)
            assertEquals(without, withMarks.copy(measures = withMarks.measures.map { bar -> Measure(bar.notes.map(::plain)) }))
            assertEquals(true, notes(without).all { it.marks == Marks.NONE })
        }
    }

    @Test
    fun `replace with marks equals writing the whole line`() {
        val random = Random(7)
        repeat(3_000) { round ->
            val time = TimeSignature.entries[round % TimeSignature.entries.size]
            val key = randomKey(random)
            val pickup = randomPickup(random, time)
            val before = Line.order(List(random.nextInt(25)) { markedItem(random) }).items
            val after = Line.order(change(before, random)).items
            val written = Engraver.write(before, time, 100, key, pickup)
            assertEquals(
                "${time.label} $key $pickup: $before -> $after",
                Engraver.write(after, time, 100, key, written.pickup),
                Engraver.replace(written, after),
            )
        }
    }

    private fun plain(item: LineItem): LineItem = when (item) {
        is Sounding -> item.copy(marks = Marks.NONE)
        is Silence -> item.copy(marks = Marks.NONE)
        Breath -> Breath
    }

    private fun plain(note: Note): Note = when (note) {
        is Pitched -> note.copy(marks = Marks.NONE)
        is Rest -> note.copy(marks = Marks.NONE)
    }

    private fun markedItem(random: Random): LineItem = when (random.nextInt(8)) {
        0 -> Breath
        1 -> s(1 + random.nextInt(20)).copy(marks = randomMarks(random, rest = true))
        else -> n(FluteRange.midiRange.random(random), 1 + random.nextInt(20), slurred = random.nextBoolean())
            .copy(marks = randomMarks(random, rest = false))
    }

    /** One random change: an item removed, replaced, lengthened or its marks changed, or a breath or an item added anywhere. */
    private fun change(items: List<LineItem>, random: Random): List<LineItem> {
        val changed = items.toMutableList()
        val at = random.nextInt(items.size + 1)
        val last = at.coerceAtMost(items.lastIndex)
        when (if (items.isEmpty()) 3 else random.nextInt(6)) {
            0 -> changed.removeAt(last)
            1 -> changed[last] = markedItem(random)
            2 -> changed[last] = when (val it = changed[last]) {
                is Sounding -> it.copy(duration = it.duration + Duration(1 + random.nextInt(8)))
                is Silence -> it.copy(duration = it.duration + Duration(1 + random.nextInt(8)))
                Breath -> Breath
            }
            3 -> changed.add(at, markedItem(random))
            4 -> changed[last] = when (val it = changed[last]) {
                is Sounding -> it.copy(marks = randomMarks(random, rest = false))
                is Silence -> it.copy(marks = randomMarks(random, rest = true))
                Breath -> Breath
            }
            else -> changed.add(at, Breath)
        }
        return changed
    }

    companion object {
        /** Random marks, none half the time; a rest's never have articulations. */
        fun randomMarks(random: Random, rest: Boolean): Marks = if (random.nextBoolean()) {
            Marks.NONE
        } else {
            Marks(
                articulations = if (rest) emptySet() else Articulation.entries.filter { random.nextInt(3) == 0 }.toSet(),
                fermata = random.nextInt(4) == 0,
                loudness = Loudness.entries.random(random).takeIf { random.nextInt(3) == 0 },
                hairpin = Hairpin.entries.random(random).takeIf { random.nextInt(4) == 0 },
            )
        }
    }
}
