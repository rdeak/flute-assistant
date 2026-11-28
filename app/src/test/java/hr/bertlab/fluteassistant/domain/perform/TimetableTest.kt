// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** [Timetable]: the tune laid on the beat for Listen to me, each note's time in clicks, and where the animal stands on a click. */
class TimetableTest {

    @Test
    fun `quarters in four four - a click each, a bar's count-in`() {
        val table = Timetable.of(listOf(n(60, 4), n(62, 4), n(64, 8)), Pulse(60))
        assertEquals(4, table.countIn)
        assertEquals(listOf(0.0 to 1.0, 1.0 to 2.0, 2.0 to 4.0), table.slots.map { it.start to it.end })
        assertEquals(listOf(0, 1, 2), table.slots.map { it.index })
    }

    @Test
    fun `six eight - a click is an eighth, the count-in six`() {
        val table = Timetable.of(listOf(n(60, 6)), Pulse(120, TimeSignature.SIX_EIGHT))
        assertEquals(6, table.countIn)
        assertEquals(3.0, table.slots.single().end, 0.0)
    }

    @Test
    fun `a rest has a slot and a breath has none`() {
        val table = Timetable.of(listOf(n(60, 4), Breath, s(4), n(62, 4)), Pulse(60))
        assertEquals(listOf(0, 2, 3), table.slots.map { it.index })
        assertEquals(listOf(0.0, 1.0, 2.0), table.slots.map { it.start })
    }

    @Test
    fun `a pickup of a quarter starts three clicks in`() {
        val table = Timetable.of(listOf(n(60, 4), n(62, 16)), Pulse(60), startAt = Duration(12))
        assertEquals(3.0, table.slots[0].start, 0.0)
        assertEquals(4.0, table.slots[1].start, 0.0)
        assertEquals("one bar, as without a pickup", 4, table.countIn)
    }

    @Test
    fun `notes heard as one are one slot`() {
        // c1 slurred to c2: an octave slur, heard as one note (HeardAsOne).
        val table = Timetable.of(listOf(n(60, 8), n(72, 8, slurred = true), n(64, 4)), Pulse(60))
        assertEquals(listOf(0, 2), table.slots.map { it.index })
        assertEquals(4.0, table.slots[0].end, 0.0)
        assertEquals(5.0, table.slots[1].end, 0.0)
    }

    @Test
    fun `msAt counts the count-in`() {
        val table = Timetable.of(listOf(n(60, 4)), Pulse(60))
        assertEquals(4000.0, table.msAt(0.0), 1e-9)
        assertEquals(5500.0, table.msAt(1.5), 1e-9)
    }

    @Test
    fun `slotAt - a slot's end is the next one's`() {
        val table = Timetable.of(listOf(n(60, 4), n(62, 4), n(64, 8)), Pulse(60))
        assertEquals(1, table.slotAt(1.0)?.index)
        assertEquals(0, table.slotAt(0.0)?.index)
        assertEquals(2, table.slotAt(3.99)?.index)
        assertNull(table.slotAt(-0.1))
        assertNull(table.slotAt(4.0))
    }

    @Test
    fun `placeAt - a stone a click through the lead-in, then a click a place`() {
        val table = Timetable.of(listOf(n(60, 4), n(62, 4), n(64, 8)), Pulse(60))
        assertEquals(4, table.leadIn)
        for (click in 0..3) assertEquals(Place(0, Duration.ZERO, stone = click), table.placeAt(click))
        assertEquals(Place(0, Duration.ZERO), table.placeAt(4))
        assertEquals(1, table.placeAt(5)?.index)
        assertEquals(Place(2, Duration.ZERO), table.placeAt(6))
        assertEquals(Place(2, Duration.QUARTER), table.placeAt(7))
        assertNull(table.placeAt(8))
    }

    @Test
    fun `leadIn - a bar's clicks in every time signature`() {
        assertEquals(3, Timetable.of(listOf(n(60, 4)), Pulse(60, TimeSignature.THREE_FOUR)).leadIn)
        assertEquals(2, Timetable.of(listOf(n(60, 4)), Pulse(60, TimeSignature.TWO_FOUR)).leadIn)
        val sixEight = Timetable.of(listOf(n(60, 6), n(62, 6)), Pulse(60, TimeSignature.SIX_EIGHT))
        assertEquals(6, sixEight.leadIn)
        assertEquals(Place(0, Duration.ZERO, stone = 5), sixEight.placeAt(5))
        assertEquals(Place(0, Duration.ZERO), sixEight.placeAt(6))
    }

    @Test
    fun `leadIn - a pickup adds the clicks up to it, on the beat and off it`() {
        // A bar's count-in, then three more clicks up to the pickup: a stone each.
        val onBeat = Timetable.of(listOf(n(60, 4), n(62, 16)), Pulse(60), startAt = Duration(12))
        assertEquals(7, onBeat.leadIn)
        for (click in 0..6) assertEquals(Place(0, Duration.ZERO, stone = click), onBeat.placeAt(click))
        assertEquals(Place(0, Duration.ZERO), onBeat.placeAt(7))
        assertEquals(Place(1, Duration.ZERO), onBeat.placeAt(8))
        // An eighth's pickup begins between two clicks: the last stone, then the note on the next bar's one.
        val offBeat = Timetable.of(listOf(n(60, 2), n(62, 16)), Pulse(60), startAt = Duration(14))
        assertEquals(8, offBeat.leadIn)
        assertEquals(Place(0, Duration.ZERO, stone = 7), offBeat.placeAt(7))
        assertEquals(Place(1, Duration.ZERO), offBeat.placeAt(8))
    }

    @Test
    fun `leadGapMs - a click after the last one, or what an off-beat pickup leaves of it`() {
        // Play's count-in (since 2026-11-28): how long after its last tick the tune's first note is asked for.
        assertEquals(500.0, Timetable.of(listOf(n(60, 4)), Pulse(120)).leadGapMs, 1e-9)
        assertEquals(500.0, Timetable.of(listOf(n(60, 4), n(62, 16)), Pulse(120), startAt = Duration(12)).leadGapMs, 1e-9)
        assertEquals("an eighth before the bar", 250.0, Timetable.of(listOf(n(60, 2), n(62, 16)), Pulse(120), startAt = Duration(14)).leadGapMs, 1e-9)
        assertEquals("six eight, a click an eighth", 500.0, Timetable.of(listOf(n(60, 6)), Pulse(120, TimeSignature.SIX_EIGHT)).leadGapMs, 1e-9)
        assertEquals(500.0, Timetable(emptyList(), countIn = 4, pulse = Pulse(120)).leadGapMs, 1e-9)
    }

    @Test
    fun `placeAt - a rest has its place`() {
        val rests = Timetable.of(listOf(n(60, 4), s(8), n(62, 4)), Pulse(60))
        assertEquals(Place(1, Duration.ZERO), rests.placeAt(5))
        assertEquals(Place(1, Duration.QUARTER), rests.placeAt(6))
    }

    /**
     * The animal never waits: every click of a run, from the count-in's first to the tune's last, has a place to hop to.
     * (Until 2026-11-28 the beat run's own walk promised it, frame by frame; the animal's place is the tick's alone now.)
     */
    @Test
    fun `placeAt - every click up to the tune's end has a place`() {
        val quarters = listOf(n(60, 4), n(62, 4), n(64, 4), n(65, 4))
        for (tune in listOf(listOf(n(60, 4)), quarters, listOf(n(60, 16)), listOf(n(60, 4), s(4), n(62, 4)))) {
            val table = Timetable.of(tune, Pulse(60))
            val clicks = table.countIn + table.slots.last().end.toInt()
            for (click in 0 until clicks) assertNotNull("click $click of $tune", table.placeAt(click))
            assertNull("past the end of $tune", table.placeAt(clicks))
        }
    }

    @Test
    fun `placeAt - a tune that opens with a rest is counted in on the rest`() {
        // Play walks an opening rest from the start: the animal never hops back to it after the count-in.
        val table = Timetable.of(listOf(s(4), n(60, 4)), Pulse(60))
        for (click in 0..3) assertEquals("the stones lead to the rest", Place(0, Duration.ZERO, stone = click), table.placeAt(click))
        assertEquals(Place(0, Duration.ZERO), table.placeAt(4))
        assertEquals(Place(1, Duration.ZERO), table.placeAt(5))
    }

    @Test
    fun `placeAt - a click inside a note that began off the beat stands where Play puts it`() {
        // An eighth, a dotted quarter, a dotted quarter, an eighth: the clicks fall inside the dotted notes an eighth in.
        val tune = listOf(n(60, 2), n(62, 6), n(64, 6), n(65, 2))
        val pulse = Pulse(90)
        val table = Timetable.of(tune, pulse)
        val play = Playback.steps(tune, pulse)
        for (click in table.countIn until table.countIn + 4) {
            val place = checkNotNull(table.placeAt(click)) { "click $click" }
            val step = play.single { it.index == place.index }
            val playsAt = listOfNotNull(Duration.ZERO.takeIf { step.clickAtStart }) + step.inside.mapNotNull { it.at }
            assertTrue("click $click stands at ${place.at} in step ${place.index}; Play has $playsAt", place.at in playsAt)
        }
        assertEquals(Place(1, Duration.EIGHTH), table.placeAt(table.countIn + 1))
    }

    @Test
    fun `its times are Play's`() {
        val random = Random(20261127)
        for (time in TimeSignature.entries) repeat(20) {
            val pickup = randomPickup(random, time)
            val score = randomScore(random, time, pickup = pickup)
            val pulse = Pulse(40 + random.nextInt(161), time)
            val items = score.line.items
            val table = Timetable.of(items, pulse, score.startAt)
            val play = Playback.steps(items, pulse, score.startAt).associateBy { it.index }
            for (slot in table.slots) {
                val next = table.slots.getOrNull(table.slots.indexOf(slot) + 1)?.index ?: items.size
                val own = (slot.index until next).mapNotNull { play[it] }
                val playMs = own.sumOf { it.durationMs }
                val slotMs = (slot.end - slot.start) * pulse.clickMs
                // Play rounds each of its steps to the ms; a slot of two notes heard as one may differ by both roundings.
                assertTrue("$time slot ${slot.index}: $slotMs against Play's $playMs", abs(slotMs - playMs) <= 0.5 * own.size + 1e-6)
                assertEquals("$time slot ${slot.index} starts where Play's step does", pulse.ms(score.startAt) + table.slots.takeWhile { it !== slot }.sumOf { (it.end - it.start) * pulse.clickMs }, (slot.start * pulse.clickMs), 1e-6)
            }
        }
    }
}
