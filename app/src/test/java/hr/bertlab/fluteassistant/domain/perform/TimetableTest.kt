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
    fun `placeAt - the count-in stands at the first note, then a click a place`() {
        val table = Timetable.of(listOf(n(60, 4), n(62, 4), n(64, 8)), Pulse(60))
        for (click in 0..3) assertEquals(Place(0, Duration.ZERO, rest = false, countIn = true), table.placeAt(click))
        assertEquals(Place(0, Duration.ZERO, rest = false, countIn = false), table.placeAt(4))
        assertEquals(1, table.placeAt(5)?.index)
        assertEquals(Place(2, Duration.ZERO, rest = false, countIn = false), table.placeAt(6))
        assertEquals(Place(2, Duration.QUARTER, rest = false, countIn = false), table.placeAt(7))
        assertNull(table.placeAt(8))
    }

    @Test
    fun `placeAt - a rest is a rest, a pickup waits at the first note`() {
        val rests = Timetable.of(listOf(n(60, 4), s(8), n(62, 4)), Pulse(60))
        assertEquals(Place(1, Duration.ZERO, rest = true, countIn = false), rests.placeAt(5))
        assertEquals(Place(1, Duration.QUARTER, rest = true, countIn = false), rests.placeAt(6))
        val pickup = Timetable.of(listOf(n(60, 4), n(62, 16)), Pulse(60), startAt = Duration(12))
        // A bar's count-in, then three more clicks up to the pickup: the animal hops on the spot at the first note.
        for (click in 0..6) assertEquals(Place(0, Duration.ZERO, rest = false, countIn = true), pickup.placeAt(click))
        assertEquals(Place(0, Duration.ZERO, rest = false, countIn = false), pickup.placeAt(7))
        assertEquals(Place(1, Duration.ZERO, rest = false, countIn = false), pickup.placeAt(8))
    }

    @Test
    fun `placeAt - a tune that opens with a rest is counted in on the rest`() {
        // Play walks an opening rest from the start: the animal never hops back to it after the count-in.
        val table = Timetable.of(listOf(s(4), n(60, 4)), Pulse(60))
        for (click in 0..3) assertEquals(Place(0, Duration.ZERO, rest = true, countIn = true), table.placeAt(click))
        assertEquals(Place(0, Duration.ZERO, rest = true, countIn = false), table.placeAt(4))
        assertEquals(Place(1, Duration.ZERO, rest = false, countIn = false), table.placeAt(5))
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
        assertEquals(Place(1, Duration.EIGHTH, rest = false, countIn = false), table.placeAt(table.countIn + 1))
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
