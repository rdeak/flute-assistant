// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.engrave

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.FOUR_FOUR
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Line
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Measure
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
import hr.bertlab.fluteassistant.domain.score.sixteenths
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.random.Random

/** A change to the line rewrites the score only from the bar it reaches back to (spec, "How a change reaches the page"). */
class EngraverReplaceTest {
    private val tune = listOf(n(67, 4), n(69, 4), n(71, 12), n(72, 2), n(74, 2), n(76, 8), n(60, 16)) // 4/4: three bars

    @Test
    fun `a note added at the end leaves the bars before it as they were`() {
        val score = Engraver.write(tune, FOUR_FOUR, 100)
        val longer = Engraver.replace(score, tune + n(62, 4))
        assertSame(score.measures[0], longer.measures[0])
        assertSame(score.measures[1], longer.measures[1])
        assertEquals(Engraver.write(tune + n(62, 4), FOUR_FOUR, 100), longer)
    }

    @Test
    fun `a change behind a tied note goes back to the bar the tie began in`() {
        val score = Engraver.write(tune, FOUR_FOUR, 100) // n(71, 12) runs from bar 1 into bar 2
        val changed = Engraver.replace(score, tune.toMutableList().also { it[3] = n(72, 4) })
        assertNotSame(score.measures[0], changed.measures[0])
        assertEquals(Engraver.write(changed.line.items, FOUR_FOUR, 100), changed)
    }

    @Test
    fun `the same line is the same score`() = Engraver.write(tune, FOUR_FOUR, 100).let { assertSame(it, Engraver.replace(it, tune)) }

    @Test
    fun `a slur added to the last note marks the note before it`() {
        val score = Engraver.write(listOf(n(67, 16), n(69, 16)), FOUR_FOUR, 100)
        val slurred = Engraver.replace(score, listOf(n(67, 16), n(69, 16), n(71, 4, slurred = true)))
        assertSame(score.measures[0], slurred.measures[0])
        assertEquals(Engraver.write(slurred.line.items, FOUR_FOUR, 100), slurred)
    }

    @Test
    fun `any change gives what writing the whole line gives`() {
        val random = Random(1)
        val facts = Random(11) // the key and the pickup, drawn apart so the lines are the ones drawn before stage 2
        repeat(5_000) { round ->
            val time = TimeSignature.entries[round % TimeSignature.entries.size]
            val key = randomKey(facts)
            val pickup = randomPickup(facts, time)
            val before = Line.order(List(random.nextInt(25)) { item(random) }).items
            val after = Line.order(change(before, random)).items
            val written = Engraver.write(before, time, 100, key, pickup) // its pickup is what its line holds of the one drawn
            assertEquals(
                "${time.label} $key $pickup: $before -> $after",
                Engraver.write(after, time, 100, key, written.pickup),
                Engraver.replace(written, after),
            )
        }
    }

    @Test
    fun `with a key signature and a pickup a note added at the end leaves the bars before it as they were`() {
        // Bars of 4, 16, 16 and 12; the last note begins in the third, so the two before it stay.
        val score = Engraver.write(tune, FOUR_FOUR, 100, KeySignature(-2), Duration.QUARTER)
        assertEquals(listOf(4, 16, 16, 12), score.measures.map { it.duration / Duration.SIXTEENTH })
        val longer = Engraver.replace(score, tune + n(62, 4))
        for (m in 0..1) assertSame(score.measures[m], longer.measures[m])
        assertEquals(Engraver.write(tune + n(62, 4), FOUR_FOUR, 100, KeySignature(-2), Duration.QUARTER), longer)
        assertEquals(KeySignature(-2) to Duration.QUARTER, longer.key to longer.pickup)
    }

    @Test
    fun `a change in the pickup's bar writes it again from the pickup`() {
        val score = Engraver.write(tune, FOUR_FOUR, 100, KeySignature(1), Duration.QUARTER)
        val changed = Engraver.replace(score, listOf(n(66, 4)) + tune.drop(1))
        assertEquals(Engraver.write(listOf(n(66, 4)) + tune.drop(1), FOUR_FOUR, 100, KeySignature(1), Duration.QUARTER), changed)
        assertEquals(4, changed.measures[0].duration.sixteenths)
    }

    /**
     * A score from elsewhere may leave a slur open over a rest (a regular score: its bars and its ties are right, the final
     * review of 2026-11-26): the slur ends there, as the app writes slurs, so a note added after the rest is neither
     * slurred to the note before it nor merged with a note of its pitch, and the line is the one the keys gave.
     */
    @Test
    fun `a slur left open over a rest ends at the rest`() {
        val foreign = Score(
            FOUR_FOUR, 100,
            listOf(
                Measure(listOf(Pitched(Pitch.of(67), NoteValue.QUARTER, slurStart = true), Rest(NoteValue.QUARTER), Rest(NoteValue.HALF))),
                Measure(listOf(Pitched(Pitch.of(69), NoteValue.QUARTER))),
            ),
        )
        assertSame("a regular score", foreign, Engraver.regular(foreign))
        assertEquals(listOf(n(67, 4), s(12), n(69, 4)), foreign.line.items)
        val after = foreign.line.items + n(69, 1)
        assertEquals(after, Engraver.replace(foreign, after).line.items)
    }

    /** Any change to a regular score from elsewhere, with slur marks anywhere: the line written is the line given. */
    @Test
    fun `a change to a score from elsewhere gives the line it was given`() {
        val random = Random(2)
        val facts = Random(12)
        repeat(5_000) { round ->
            val time = TimeSignature.entries[round % TimeSignature.entries.size]
            val written = Engraver.write(List(random.nextInt(25)) { item(random) }, time, 100, randomKey(facts), randomPickup(facts, time))
            val foreign = written.copy(
                measures = written.measures.map { bar ->
                    Measure(bar.notes.map { if (it is Pitched) it.copy(slurStart = random.nextInt(4) == 0, slurStop = random.nextInt(4) == 0) else it })
                },
            )
            val before = foreign.line.items
            val after = Line.order(change(before, random)).items
            assertEquals("${time.label}: $before -> $after", after, Engraver.replace(foreign, after).line.items)
        }
    }

    private fun item(random: Random): LineItem = when (random.nextInt(8)) {
        0 -> Breath
        1 -> s(1 + random.nextInt(20))
        else -> n(FluteRange.midiRange.random(random), 1 + random.nextInt(20), slurred = random.nextBoolean())
    }

    /** One random change: an item removed, replaced or lengthened, or a breath or an item added anywhere. */
    private fun change(items: List<LineItem>, random: Random): List<LineItem> {
        val changed = items.toMutableList()
        val at = random.nextInt(items.size + 1)
        when (if (items.isEmpty()) 3 else random.nextInt(5)) {
            0 -> changed.removeAt(at.coerceAtMost(items.lastIndex))
            1 -> changed[at.coerceAtMost(items.lastIndex)] = item(random)
            2 -> changed[at.coerceAtMost(items.lastIndex)] = when (val it = changed[at.coerceAtMost(items.lastIndex)]) {
                is Sounding -> it.copy(duration = it.duration + Duration(1 + random.nextInt(8)))
                is Silence -> Silence(it.duration + Duration(1 + random.nextInt(8)))
                Breath -> Breath
            }
            3 -> changed.add(at, item(random))
            else -> changed.add(at, Breath)
        }
        return changed
    }
}
