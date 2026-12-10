// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.PianoHeld
import hr.bertlab.fluteassistant.domain.engrave.PianoPage
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.ui.common.SidewaysGeometry
import hr.bertlab.fluteassistant.domain.score.bar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Where the piano's writing stage stands its steps, its bar lines, the flute's names and the yellow column (spec
 * `2026-12-08-flute-piano-design.md`, "The stage while 🎹 is chosen": "Here the piano's steps set the spacing"), each in
 * 4/4, 3/4 and 6/8, with and without a pickup.
 */
class PianoWritingGeometryTest {

    private val cases: List<Pair<TimeSignature, Duration>> = listOf(TimeSignature.FOUR_FOUR, TimeSignature.THREE_FOUR, TimeSignature.SIX_EIGHT)
        .flatMap { time -> listOf(Duration.ZERO, Duration.EIGHTH, Duration.QUARTER).map { time to it } }

    private fun pn(midi: Int, start: Int, length: Int) =
        PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(length), if (midi >= 60) Hand.UPPER else Hand.LOWER)

    /** A flute line of [items] in [time] after [pickup], with a piano of [notes] ending at [end]. */
    private fun tune(time: TimeSignature, pickup: Duration, items: List<LineItem>, notes: List<PianoNote>, end: Int = 0): Score =
        score(items, time = time, pickup = pickup).copy(piano = PianoPart.of(notes, PianoTime(end)))

    /** A flute line that fills [pickup] and then [quarters] quarters. */
    private fun flute(pickup: Duration, quarters: Int): List<LineItem> =
        listOfNotNull(pickup.takeIf { it > Duration.ZERO }?.let { n(67, it / Duration.SIXTEENTH) }) + List(quarters) { note(69, HoldLength.QUARTER) }

    /** Where the bar lines fall, in ticks, up to [until]. */
    private fun bars(score: Score, until: Int): List<Int> {
        val bar = PianoTime.of(score.time.bar).ticks
        return generateSequence(bar - PianoTime.of(score.startAt).ticks) { it + bar }.takeWhile { it <= until }.toList()
    }

    private fun room(ticks: Int) = maxOf(StaffGeometry.BEAT_WIDTH, StaffGeometry.BEAT_WIDTH * ticks / PianoTime.PER_QUARTER)

    private fun barRoom(score: Score) = StaffGeometry.BEAT_WIDTH * PianoTime.of(score.time.bar).ticks / PianoTime.PER_QUARTER

    /** The left of [time]'s room: after a bar line there. */
    private fun PianoWritingGeometry.edge(time: Int) = xOf(PianoTime(time)) - StaffGeometry.HEAD_X

    private fun where(time: TimeSignature, pickup: Duration) = "$time after $pickup"

    @Test
    fun `each step has a flute step's room of its length, never under 29 dp`() {
        for ((time, pickup) in cases) {
            val lengths = listOf(12, 24, 48, 72, 96, 16, 16, 16, 192, 36)
            val starts = lengths.runningFold(0) { at, length -> at + length }
            val tune = tune(time, pickup, flute(pickup, 4), lengths.indices.map { pn(48, starts[it], lengths[it]) })
            val geometry = PianoWritingGeometry.of(tune, held = null)
            assertEquals(where(time, pickup), tune.piano.steps.size, geometry.steps.size)
            val lines = bars(tune, starts.last())
            for ((i, step) in geometry.steps.withIndex()) {
                val inside = lines.count { it > starts[i] && it < starts[i + 1] }
                assertEquals("${where(time, pickup)}: step $i", room(lengths[i]) + inside * StaffGeometry.BAR_SLOT, step.width, 0.01f)
                assertTrue("${where(time, pickup)}: step $i at least a beat", step.width >= StaffGeometry.BEAT_WIDTH)
            }
        }
    }

    @Test
    fun `the row runs to the flute's end when the flute is longer, in items no wider than a bar`() {
        for ((time, pickup) in cases) {
            val tune = tune(time, pickup, flute(pickup, 13), listOf(pn(48, 0, 48)))
            val geometry = PianoWritingGeometry.of(tune, held = null)
            val fluteEnd = geometry.flute.last().let { it.x + it.width }
            assertTrue("${where(time, pickup)}: the row holds the flute's names", geometry.width >= fluteEnd - 0.01f)
            assertTrue("${where(time, pickup)}: and ends there", geometry.width <= fluteEnd + StaffGeometry.BAR_SLOT + 0.01f)
            // The row's items lie end to end from 0 to its width, none wider than a bar.
            var x = 0f
            for (cell in geometry.cells) {
                assertEquals(where(time, pickup), x, cell.x, 0.01f)
                assertTrue("${where(time, pickup)}: ${cell.width} no wider than a bar", cell.width <= barRoom(tune) + 0.01f)
                x += cell.width
            }
            assertEquals(where(time, pickup), geometry.width, x, 0.01f)
        }
    }

    @Test
    fun `a bar line takes its room where it falls, inside a held step too`() {
        for ((time, pickup) in cases) {
            for (held in listOf(null, PianoHeld(48, PianoTime.ZERO, key = 0))) {
                val bar = PianoTime.of(time.bar).ticks
                val length = 2 * bar + PianoTime.PER_QUARTER
                val tune = tune(time, pickup, flute(pickup, 4), listOf(pn(48, 0, length)))
                val geometry = PianoWritingGeometry.of(tune, held)
                val step = geometry.steps.single()
                val lines = bars(tune, length - 1)
                assertTrue(where(time, pickup), lines.size >= 2)
                assertEquals(where(time, pickup), room(length) + lines.size * StaffGeometry.BAR_SLOT, step.width, 0.01f)
                for ((j, line) in lines.withIndex()) {
                    val before = step.x + StaffGeometry.BEAT_WIDTH * line / PianoTime.PER_QUARTER + j * StaffGeometry.BAR_SLOT
                    assertEquals("${where(time, pickup)}: bar line $j", before + StaffGeometry.BAR_SLOT / 2, geometry.bars[j], 0.01f)
                    assertEquals("${where(time, pickup)}: after bar line $j", before + StaffGeometry.BAR_SLOT, geometry.edge(line), 0.01f)
                }
                if (held != null) assertEquals(where(time, pickup), step, geometry.next)
            }
        }
    }

    @Test
    fun `x only grows, and the flute's items stretch from their start's x to their end's`() {
        val random = Random(2026_12_09)
        for ((time, pickup) in cases) {
            repeat(40) {
                val items = flute(pickup, 0) + List(random.nextInt(1, 14)) {
                    when (random.nextInt(6)) {
                        0 -> Breath
                        1 -> s(1 + random.nextInt(20))
                        else -> n(60 + random.nextInt(25), 1 + random.nextInt(24))
                    }
                }
                val notes = mutableListOf<PianoNote>()
                var at = 0
                repeat(random.nextInt(0, 20)) {
                    val length = listOf(12, 16, 24, 32, 48, 72, 96, 144).random(random)
                    if (random.nextInt(5) > 0) {
                        repeat(random.nextInt(1, 4)) { notes += pn(36 + random.nextInt(48), at, length) }
                    }
                    at += length
                }
                val tune = tune(time, pickup, items, notes, end = at)
                val geometry = PianoWritingGeometry.of(tune, held = null)
                val line = tune.line.items
                val ends = line.runningFold(0) { sum, item -> sum + PianoTime.of(item.duration).ticks }
                val lines = bars(tune, maxOf(ends.last(), tune.piano.end.ticks) + PianoTime.PER_QUARTER).toSet()
                for (t in 0 until maxOf(ends.last(), tune.piano.end.ticks)) {
                    assertTrue("${where(time, pickup)}: x grows at $t", geometry.xOf(PianoTime(t + 1)) > geometry.xOf(PianoTime(t)))
                }
                for ((i, item) in line.withIndex()) {
                    if (item is Breath) continue
                    val pill = geometry.flute[i]
                    assertEquals("${where(time, pickup)}: item $i starts", geometry.edge(ends[i]), pill.x, 0.01f)
                    val end = geometry.edge(ends[i + 1]) - if (ends[i + 1] in lines) StaffGeometry.BAR_SLOT else 0f
                    assertEquals("${where(time, pickup)}: item $i ends", end, pill.x + pill.width, 0.01f)
                }
            }
        }
    }

    @Test
    fun `the column stands at the piano's end, a beat wide, and is the held note's room while it grows`() {
        for ((time, pickup) in cases) {
            fun assertColumnAtEnd(tune: Score, held: PianoHeld?) {
                val geometry = PianoWritingGeometry.of(tune, held)
                val end = tune.piano.end.ticks
                val inside = bars(tune, end + PianoTime.PER_QUARTER).count { it > end && it < end + PianoTime.PER_QUARTER }
                assertEquals("${where(time, pickup)}: at the end ($held)", geometry.edge(end), geometry.next.x, 0.01f)
                assertEquals(
                    "${where(time, pickup)}: a beat wide ($held)",
                    StaffGeometry.BEAT_WIDTH + inside * StaffGeometry.BAR_SLOT,
                    geometry.next.width,
                    0.01f,
                )
            }
            val empty = tune(time, pickup, flute(pickup, 6), emptyList())
            assertColumnAtEnd(empty, held = null)
            val three = tune(time, pickup, flute(pickup, 6), listOf(pn(48, 0, 48), pn(52, 48, 48), pn(55, 96, 48)))
            assertColumnAtEnd(three, held = null)
            // At the cap a key adds nothing, and a key on a chosen step writes in its place: the column stays at the end.
            assertColumnAtEnd(three, held = PianoHeld(57, start = null, key = 5))
            assertColumnAtEnd(three, held = PianoHeld(57, PianoTime(48), key = 5, replaces = true))
            // A note or a silence growing at the end: the column is its room.
            val growing = PianoWritingGeometry.of(three, PianoHeld(55, PianoTime(96), key = 4))
            assertEquals(where(time, pickup), growing.steps.last(), growing.next)
            val silence = tune(time, pickup, flute(pickup, 6), listOf(pn(48, 0, 48)), end = 120)
            val resting = PianoWritingGeometry.of(silence, PianoHeld(null, PianoTime(48), key = null))
            assertEquals(where(time, pickup), resting.steps.last(), resting.next)
        }
    }

    @Test
    fun `upright the toggle stands over the box and the block is centred in all of it`() {
        // Since 2026-12-10 the toggle stands on the writing screen's top row, over the 257 dp box (the review of stage 1:
        // the block had kept a band for it, about 35 dp empty at the box's top).
        val box = StaffGeometry.TOTAL_HEIGHT
        val top = PianoWritingGeometry.blockTop(box, toggle = false)
        assertEquals("centred", top, box - top - PianoWritingGeometry.BLOCK, 0.01f)
        assertTrue("the column's top inside the box", top - PianoWritingGeometry.COLUMN_AIR >= 0f)
        assertTrue("the column's bottom inside the box", top + PianoWritingGeometry.BLOCK + PianoWritingGeometry.COLUMN_AIR <= box + 0.01f)
    }

    @Test
    fun `on its side the block is centred under the toggle and inside the box`() {
        // Upright the boxes of 257 to 320 with the toggle in them went on 2026-12-10 (the redesign's call 6, and the test above).
        val sideways = (340..480).map { SidewaysGeometry.innerHeight(it.toFloat()) }
        for (box in sideways) {
            val top = PianoWritingGeometry.blockTop(box)
            val column = top - PianoWritingGeometry.COLUMN_AIR
            assertTrue("box $box: the column's top $column under the toggle", column >= StaffGeometry.TOGGLE_SHADOW_END - 0.01f)
            val bottom = top + PianoWritingGeometry.BLOCK + PianoWritingGeometry.COLUMN_AIR
            assertTrue("box $box: the column's bottom $bottom inside it", bottom <= box + 0.01f)
            assertEquals("box $box: centred", top - StaffGeometry.TOGGLE_SHADOW_END, box - top - PianoWritingGeometry.BLOCK, 0.01f)
        }
    }

    @Test
    fun `what is drawn stays between the two rows of pills, the lines 10 apart where they can be and never under 7_5`() {
        fun page(vararg notes: PianoNote) = PianoPage.of(
            tune(TimeSignature.FOUR_FOUR, Duration.ZERO, flute(Duration.ZERO, 4), notes.toList()),
            { it.ticks.toFloat() },
            minApart = 0f,
        )
        // Notes on the staves: the lines 10 apart, the upper staff's top line 15 under the flute's names and the lower's 26
        // under the upper's bottom line, as the drawing.
        val calm = PianoWritingGeometry.lines(page(pn(64, 0, 48), pn(71, 48, 48), pn(48, 0, 96), pn(55, 96, 48)))
        assertEquals(10f, calm.gap, 0.001f)
        assertEquals(15f, calm.upper, 0.01f)
        assertEquals(81f, calm.lower, 0.01f)
        // Every note the keys write (C2 to B5) and the farthest of a file's that are drawn (three ledger lines off a staff:
        // F6 and E3 on the upper, A4 and G1 on the lower), each alone and in chords: inside.
        val typed = (36..83).map { arrayOf(pn(it, 0, 24)) }
        val far = listOf(
            arrayOf(pn(89, 0, 48), pn(52, 48, 48).copy(hand = Hand.UPPER)),
            arrayOf(pn(31, 0, 192), pn(69, 0, 192).copy(hand = Hand.LOWER)),
            arrayOf(pn(89, 0, 12), pn(31, 0, 12), pn(52, 0, 12).copy(hand = Hand.UPPER), pn(69, 0, 12).copy(hand = Hand.LOWER)),
            arrayOf(pn(36, 0, 48), pn(83, 0, 48), pn(60, 48, 24), pn(59, 48, 24)),
        )
        for (notes in typed + far) {
            val drawn = page(*notes)
            val lines = PianoWritingGeometry.lines(drawn)
            assertTrue("${notes.toList()}: gap ${lines.gap}", lines.gap in 7.5f..10f)
            for (chord in drawn.chords) {
                val (top, bottom) = PianoGeometry.reach(chord)
                val staff = if (chord.hand == Hand.UPPER) lines.upper else lines.lower
                if (chord.hand == Hand.UPPER) assertTrue("${chord.notes}: over the flute's names", staff + top * lines.gap >= -0.01f)
                if (chord.hand == Hand.LOWER) {
                    assertTrue("${chord.notes}: over the piano's names", staff + bottom * lines.gap <= PianoWritingGeometry.STAVES + 0.01f)
                }
            }
        }
        // A page with no far notes is spaced as one with them only where it has them.
        assertEquals(PianoGeometry.fit(page(pn(64, 0, 48))), PianoGeometry.fit(page(pn(64, 0, 48)), PianoGeometry.CARD))
    }

}
