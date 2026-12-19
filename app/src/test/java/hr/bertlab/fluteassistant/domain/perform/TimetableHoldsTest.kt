// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.randomPickup
import hr.bertlab.fluteassistant.domain.score.randomScore
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random

/**
 * The timetable with a fermata's holds (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Your turn": the tick
 * waits; plan Task 11): written time stops for each hold, with no click in it, and the clicks keep their places.
 */
class TimetableHoldsTest {

    private val held = Marks(fermata = true)

    private fun Sounding.held() = copy(marks = held)

    private fun Silence.held() = copy(marks = held)

    private val pulse = Pulse(60)

    /** c, d with a fermata, e at 60 a minute: d's hold is a click (1000 ms), two clicks into the tune. */
    private val line = listOf(n(60, 4), n(62, 4).held(), n(64, 8))

    private val table = Timetable.of(line, pulse, holds = Holds.of(line, pulse.timeSignature))

    /** [items] with their fermatas' holds. */
    private fun heldTable(items: List<LineItem>, pulse: Pulse, startAt: Duration) =
        Timetable.of(items, pulse, startAt, Holds.of(items, pulse.timeSignature))

    /** [items] with a fermata on about a quarter of the notes and rests. */
    private fun withFermatas(items: List<LineItem>, random: Random): List<LineItem> = items.map { item ->
        when {
            random.nextDouble() >= 0.25 -> item
            item is Sounding -> item.held()
            item is Silence -> item.held()
            else -> item
        }
    }

    @Test
    fun `a timetable takes the holds it is given, and none unless given`() {
        assertEquals(listOf(TimedHold(2.0, 1000.0)), table.holds)
        assertTrue(Timetable.of(line, pulse).holds.isEmpty())
    }

    @Test
    fun `msAt counts a hold from its place on`() {
        assertEquals(4000.0, table.msAt(0.0), 1e-9)
        assertEquals(5500.0, table.msAt(1.5), 1e-9)
        assertEquals("the hold's place is after it", 7000.0, table.msAt(2.0), 1e-9)
        assertEquals(8500.0, table.msAt(3.5), 1e-9)
    }

    @Test
    fun `clicksAt inside a hold is the hold's place`() {
        assertEquals(-4.0, table.clicksAt(0.0), 1e-9)
        assertEquals(1.5, table.clicksAt(5500.0), 1e-9)
        for (ms in listOf(6000.0, 6400.0, 6999.0)) assertEquals("$ms", 2.0, table.clicksAt(ms), 1e-9)
        assertEquals(2.5, table.clicksAt(7500.0), 1e-9)
        for (clicks in listOf(-3.0, 0.25, 1.9, 2.0, 3.75)) assertEquals(clicks, table.clicksAt(table.msAt(clicks)), 1e-9)
        assertEquals(TimedHold(2.0, 1000.0), table.holdAt(6000.0))
        assertEquals(TimedHold(2.0, 1000.0), table.holdAt(6999.0))
        assertNull(table.holdAt(5999.0))
        assertNull(table.holdAt(7000.0))
    }

    @Test
    fun `the click heard last by a time skips the hold`() {
        // Click n of a run (the count-in's first is 0) comes at msAt(n - countIn): click 6 is the one after the hold.
        assertEquals(5, table.clickBefore(5000.0))
        assertEquals(5, table.clickBefore(5999.0))
        assertEquals("in the hold", 5, table.clickBefore(6500.0))
        assertEquals(6, table.clickBefore(7000.0))
        assertEquals(7, table.clickBefore(8100.0))
        assertEquals(-1, table.clickBefore(-10.0))
    }

    @Test
    fun `placeAt and leadIn are as without holds`() {
        val random = Random(20261210)
        for (time in TimeSignature.entries) repeat(20) {
            val score = randomScore(random, time, pickup = randomPickup(random, time))
            val items = withFermatas(score.line.items, random)
            val pulse = Pulse(40 + random.nextInt(161), time)
            val plain = Timetable.of(items, pulse, score.startAt)
            val heldTable = heldTable(items, pulse, score.startAt)
            assertEquals(plain.slots, heldTable.slots)
            assertEquals(plain.leadIn, heldTable.leadIn)
            assertEquals(plain.startAt, heldTable.startAt)
            assertEquals(plain.leadGapMs, heldTable.leadGapMs, 1e-9)
            val clicks = plain.countIn + (plain.slots.lastOrNull()?.end ?: 0.0).toInt() + 2
            for (click in 0..clicks) assertEquals("$time click $click", plain.placeAt(click), heldTable.placeAt(click))
        }
    }

    @Test
    fun `a fermata slot ends after its hold and the next starts there`() {
        val slots = table.slots
        assertEquals("a click and its hold", 2000.0, table.msAt(slots[1].end) - table.msAt(slots[1].start), 1e-9)
        assertEquals(table.msAt(slots[1].end), table.msAt(slots[2].start), 0.0)
        assertEquals(1000.0, table.msAt(slots[0].end) - table.msAt(slots[0].start), 1e-9)

        val rest = listOf(n(60, 4), s(4).held(), n(64, 4))
        val restTable = heldTable(rest, pulse, Duration.ZERO)
        assertEquals("a rest's hold", 2000.0, restTable.msAt(restTable.slots[1].end) - restTable.msAt(restTable.slots[1].start), 1e-9)

        // c1 with a fermata, slurred to c2: one slot heard as one, the hold at the end of c1, inside it.
        val octave = listOf(n(60, 4).held(), n(72, 4, slurred = true), n(64, 4))
        val octaveTable = heldTable(octave, pulse, Duration.ZERO)
        assertEquals(listOf(TimedHold(1.0, 1000.0)), octaveTable.holds)
        assertEquals(3000.0, octaveTable.msAt(octaveTable.slots[0].end) - octaveTable.msAt(octaveTable.slots[0].start), 1e-9)
        assertEquals("the count-in, the two clicks and the hold", 7000.0, octaveTable.msAt(octaveTable.slots[1].start), 1e-9)
    }

    @Test
    fun `its times are Play's`() {
        val random = Random(20261211)
        for (time in TimeSignature.entries) repeat(20) {
            val score = randomScore(random, time, pickup = randomPickup(random, time))
            val items = withFermatas(score.line.items, random)
            val pulse = Pulse(40 + random.nextInt(161), time)
            val table = heldTable(items, pulse, score.startAt)
            val steps = Playback.steps(items, pulse, score.startAt, Holds.of(items, time))
            // Play's times are the running sum of its steps, each length and each hold rounded to the ms.
            var playMs = 0L
            var roundings = 0
            val first = table.slots.firstOrNull() ?: return@repeat
            for (step in steps) {
                table.slots.firstOrNull { it.index == step.index }?.let { slot ->
                    val slotMs = table.msAt(slot.start) - table.msAt(first.start)
                    assertTrue("$time slot ${slot.index}: $slotMs against Play's $playMs", abs(slotMs - playMs) <= 0.5 * roundings + 1e-6)
                }
                playMs += step.durationMs + step.holdMs
                roundings += if (step.holdMs > 0) 2 else 1
            }
            val last = table.slots.last()
            assertTrue("$time: the tune's end", abs(table.msAt(last.end) - table.msAt(first.start) - playMs) <= 0.5 * roundings + 1e-6)
        }
    }

    @Test
    fun `with no hold the times are as before, to the bit`() {
        val random = Random(20261212)
        for (time in TimeSignature.entries) repeat(20) {
            val score = randomScore(random, time, pickup = randomPickup(random, time))
            val pulse = Pulse(40 + random.nextInt(161), time)
            val table = Timetable.of(score.line.items, pulse, score.startAt)
            repeat(20) {
                val clicks = random.nextDouble(-8.0, 40.0)
                assertEquals((table.countIn + clicks) * pulse.clickMs, table.msAt(clicks), 0.0)
                val ms = random.nextDouble(-500.0, 60_000.0)
                assertEquals(ms / pulse.clickMs - table.countIn, table.clicksAt(ms), 0.0)
                assertEquals(floor(ms / pulse.clickMs).toInt(), table.clickBefore(ms))
                val click = random.nextInt(0, 60)
                assertEquals(click * pulse.clickMs, table.msAt((click - table.countIn).toDouble()), 0.0)
            }
        }
    }
}
