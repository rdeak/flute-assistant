// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.HoldLength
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
 * Where the piano's writing stage stands its steps, its bar lines, the flute's names (spec `2026-12-08-flute-piano-design.md`,
 * "The stage while 🎹 is chosen": "Here the piano's steps set the spacing"), the caret and the lit rectangle (since 2026-12-15,
 * spec `2026-12-15-piano-caret-design.md`, "The stage"; the yellow column before), each in 4/4, 3/4 and 6/8, with and without
 * a pickup.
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

    /**
     * B on the stage (2026-12-17, four more languages): a room a beat wide or more grows to what its names need at their floor,
     * a piano step's and a flute item's; a flute item narrower than a beat keeps its room, its name left out in every language
     * as it was in English.
     */
    @Test
    fun `a room grows to its names`() {
        val q = PianoTime.PER_QUARTER
        val line = List(4) { note(67 + it, HoldLength.QUARTER) } + listOf(n(74, 2), n(76, 2))
        val tune = tune(TimeSignature.FOUR_FOUR, Duration.ZERO, line, listOf(pn(55, 0, q), pn(57, q, 2 * q)))
        val needs = mapOf(NameAt.Piano(0) to 33f, NameAt.Piano(1) to 33f, NameAt.Flute(3) to 31f, NameAt.Flute(4) to 31f)
        val plain = PianoWritingGeometry.of(tune)
        val grown = PianoWritingGeometry.of(tune) { needs[it] ?: 0f }
        // With no needs, today's rooms.
        assertEquals(listOf(29f, 58f), plain.steps.map { it.width })
        assertEquals(listOf(29f, 29f), plain.steps.map { it.nameWidth })
        assertEquals(listOf(29f, 29f, 29f, 29f, 14.5f, 14.5f), plain.flute.map { it.width })
        assertEquals(plain.flute.map { it.width.coerceAtMost(29f) }, plain.flute.map { it.nameWidth })
        // A quarter grows to its need; a half keeps its room, its names theirs.
        assertEquals(33f, grown.steps[0].width, 0.01f)
        assertEquals(33f, grown.steps[0].nameWidth, 0.01f)
        assertEquals(58f, grown.steps[1].width, 0.01f)
        assertEquals(33f, grown.steps[1].nameWidth, 0.01f)
        // The flute over a step starts with it, its share of it wide.
        assertEquals(grown.steps[0].x, grown.flute[0].x, 0.01f)
        assertEquals(33f, grown.flute[0].width, 0.01f)
        assertEquals(grown.steps[1].x, grown.flute[1].x, 0.01f)
        // Past the piano the quarter grows to 31, and the eighth keeps its 14.5: narrower than a beat.
        assertEquals(31f, grown.flute[3].width, 0.01f)
        assertEquals(31f, grown.flute[3].nameWidth, 0.01f)
        assertEquals(14.5f, grown.flute[4].width, 0.01f)
        assertEquals(14.5f, grown.flute[4].nameWidth, 0.01f)
    }

    /**
     * A flute item that needs more room widens a piano step it sounds in (times inside it keep their share, so the
     * flute and the piano at one time stay together) or past the piano's end its own: after a pickup the quarters start inside
     * the piano's halves, and one runs on past its end. Nothing grows smaller, nothing runs back, and the row keeps its items.
     */
    @Test
    fun `a flute item widens a piece it sounds in, and nothing shrinks or runs back`() {
        val q = PianoTime.PER_QUARTER
        for ((time, pickup) in cases) {
            val case = where(time, pickup)
            val items = flute(pickup, 8)
            val tune = tune(time, pickup, items, listOf(pn(48, 0, 2 * q), pn(50, 2 * q, 2 * q)))
            val plain = PianoWritingGeometry.of(tune)
            val grown = PianoWritingGeometry.of(tune) { if (it is NameAt.Flute) 40f else 0f }
            for (i in items.indices) {
                val was = plain.flute[i]
                val now = grown.flute[i]
                assertTrue("$case: item $i grows no narrower (${was.width} to ${now.width})", now.width >= was.width - 0.01f)
                if (was.width >= StaffGeometry.BEAT_WIDTH - 0.01f) {
                    assertTrue("$case: item $i has its 40 (${now.width})", now.width >= 40f - 0.01f)
                    assertEquals("$case: item $i's names", 40f, now.nameWidth, 0.01f)
                }
                if (i > 0) assertTrue("$case: item $i after item ${i - 1}", now.x >= grown.flute[i - 1].let { it.x + it.width } - 0.01f)
            }
            for (s in grown.steps.indices) {
                val step = tune.piano.steps[s]
                assertTrue("$case: step $s grows no narrower", grown.steps[s].width >= plain.steps[s].width - 0.01f)
                // The flute's time inside a step keeps its share: a time halfway through it stands halfway (no bar line inside).
                val middle = (step.start.ticks + step.end.ticks) / 2
                if (bars(tune, step.end.ticks).none { it > step.start.ticks && it < step.end.ticks }) {
                    assertEquals("$case: step $s's middle", grown.steps[s].x + grown.steps[s].width / 2, grown.edge(middle), 0.01f)
                }
            }
            assertEquals("$case: the row keeps its items", plain.cells.size, grown.cells.size)
            grown.cells.zipWithNext().forEach { (a, b) -> assertEquals("$case: the items end to end", a.x + a.width, b.x, 0.01f) }
        }
    }

    /**
     * A flute item widens the piano step it sounds in the most (the final review, 2026-12-18): a quarter struck in a whole note's last
     * sixteenth sounds a sixteenth of it and three of the next one, so the next one widens, by a third of what the first would have
     * (sixteen times what the quarter lacked, a bar stretched for one name).
     */
    @Test
    fun `a flute item widens the piano step it sounds in the most`() {
        val q = PianoTime.PER_QUARTER
        val items = listOf(n(67, 12), n(69, 2), n(71, 1), n(72, 4), n(74, 12))
        val tune = tune(TimeSignature.FOUR_FOUR, Duration.ZERO, items, listOf(pn(48, 0, 4 * q), pn(50, 4 * q, 4 * q)))
        val plain = PianoWritingGeometry.of(tune)
        val need = 60f
        val grown = PianoWritingGeometry.of(tune) { if (it == NameAt.Flute(3)) need else 0f }
        assertTrue("the quarter has its $need (${grown.flute[3].width})", grown.flute[3].width >= need - 0.01f)
        val lack = need - plain.flute[3].width
        val most = lack * 16 / 3
        assertTrue("the row grows by ${grown.width - plain.width}, at most $most (lack $lack over its three sixteenths of the second whole note)",
            grown.width - plain.width <= most + 0.01f)
        assertEquals("the first whole note as it was", plain.steps[0].width, grown.steps[0].width, 0.01f)
    }

    @Test
    fun `each step has a flute step's room of its length, never under 29 dp`() {
        for ((time, pickup) in cases) {
            val lengths = listOf(12, 24, 48, 72, 96, 16, 16, 16, 192, 36)
            val starts = lengths.runningFold(0) { at, length -> at + length }
            val tune = tune(time, pickup, flute(pickup, 4), lengths.indices.map { pn(48, starts[it], lengths[it]) })
            val geometry = PianoWritingGeometry.of(tune)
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
            val geometry = PianoWritingGeometry.of(tune)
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
            // A held note's room is its step's (since 2026-12-15 the row has no column for it): one geometry for both.
            val bar = PianoTime.of(time.bar).ticks
            val length = 2 * bar + PianoTime.PER_QUARTER
            val tune = tune(time, pickup, flute(pickup, 4), listOf(pn(48, 0, length)))
            val geometry = PianoWritingGeometry.of(tune)
            val step = geometry.steps.single()
            val lines = bars(tune, length - 1)
            assertTrue(where(time, pickup), lines.size >= 2)
            assertEquals(where(time, pickup), room(length) + lines.size * StaffGeometry.BAR_SLOT, step.width, 0.01f)
            for ((j, line) in lines.withIndex()) {
                val before = step.x + StaffGeometry.BEAT_WIDTH * line / PianoTime.PER_QUARTER + j * StaffGeometry.BAR_SLOT
                assertEquals("${where(time, pickup)}: bar line $j", before + StaffGeometry.BAR_SLOT / 2, geometry.bars[j], 0.01f)
                assertEquals("${where(time, pickup)}: after bar line $j", before + StaffGeometry.BAR_SLOT, geometry.edge(line), 0.01f)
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
                val geometry = PianoWritingGeometry.of(tune)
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

    /** Where the piano's [score] ends along its row: after its last step's room, 0 with none. */
    private fun PianoWritingGeometry.pianoEnd() = steps.lastOrNull()?.let { it.x + it.width } ?: 0f

    /**
     * The caret (since 2026-12-15, spec `2026-12-15-piano-caret-design.md`, "The stage"): on the boundary between two steps,
     * on a bar line between them that bar line's middle, before the first at its start, and at the end the flute's way, its
     * [StaffGeometry.CARET_END_X] past the last step, or [StaffGeometry.CARET_END_X_AFTER_BAR] past a bar line at the piano's end.
     */
    @Test
    fun `the caret stands on a step's start, on a bar line between two steps, and past the end`() {
        for ((time, pickup) in cases) {
            // Where the first bar line falls: after the pickup, else a bar in.
            val first = if (pickup > Duration.ZERO) PianoTime.of(pickup).ticks else PianoTime.of(time.bar).ticks
            // Eighths up to the first bar line, then two more: one bar line between two steps, none at the end.
            val eighth = PianoTime.of(Duration.EIGHTH).ticks
            val count = first / eighth + 2
            val notes = List(count) { pn(48 + it, it * eighth, eighth) }
            val tune = tune(time, pickup, flute(pickup, 1), notes)
            val geometry = PianoWritingGeometry.of(tune)
            val at = first / eighth
            assertEquals(where(time, pickup), geometry.steps[0].x, geometry.caretX(0), 0.01f)
            assertEquals("${where(time, pickup)}: on the boundary", geometry.steps[at + 1].x, geometry.caretX(at + 1), 0.01f)
            assertEquals("${where(time, pickup)}: on the bar line", geometry.bars[0], geometry.caretX(at), 0.01f)
            assertEquals(where(time, pickup), geometry.steps[at - 1].let { it.x + it.width } + StaffGeometry.BAR_SLOT / 2, geometry.caretX(at), 0.01f)
            assertEquals("${where(time, pickup)}: past the end", geometry.pianoEnd() + StaffGeometry.CARET_END_X, geometry.caretX(count), 0.01f)
            // The piano ending on a bar line, the flute shorter and longer: after that bar line, as the flute's caret stands.
            val full = List(first / eighth) { pn(48 + it, it * eighth, eighth) }
            for (quarters in listOf(1, 12)) {
                val ending = PianoWritingGeometry.of(tune(time, pickup, flute(pickup, quarters), full))
                assertEquals(
                    "${where(time, pickup)}: after the bar line at the end, the flute $quarters quarters",
                    ending.pianoEnd() + StaffGeometry.BAR_SLOT + StaffGeometry.CARET_END_X_AFTER_BAR,
                    ending.caretX(full.size),
                    0.01f,
                )
            }
        }
    }

    /**
     * Whose a bar line's room is ([PianoWritingGeometry.stepBeforeBar], since 2026-12-15): between two steps the bar's, with the
     * step before it, and at the piano's end, after a full last bar, the bar's with its last step (as the flute's last bar line
     * is its last step's); inside a step that step's, and in the flute's time past the piano the stage's (no step before it).
     */
    @Test
    fun `a bar line's room is the bar's between two steps and at the piano's end, and no one's inside a step or in the flute's time past it`() {
        for ((time, pickup) in cases) {
            val first = if (pickup > Duration.ZERO) PianoTime.of(pickup).ticks else PianoTime.of(time.bar).ticks
            val eighth = PianoTime.of(Duration.EIGHTH).ticks
            val count = first / eighth
            // Eighths up to the first bar line and two more: that bar line is between the steps count - 1 and count.
            val between = PianoWritingGeometry.of(tune(time, pickup, flute(pickup, 1), List(count + 2) { pn(48 + it, it * eighth, eighth) }))
            val bars = between.cells.indices.mapNotNull { cell -> between.stepBeforeBar(cell)?.let { step -> cell to step } }
            assertEquals(where(time, pickup), listOf(between.cells.indexOfFirst { it.slot } to count - 1), bars)
            assertTrue(where(time, pickup), between.cells[bars.single().first].let { it.slot && it.step == null })
            // A step held over the bar line: its room is the step's.
            val held = PianoWritingGeometry.of(tune(time, pickup, flute(pickup, 4), listOf(pn(48, 0, first + PianoTime.PER_QUARTER))))
            assertTrue("${where(time, pickup)}: a room inside the step", held.cells.any { it.slot && it.step == 0 })
            assertEquals(where(time, pickup), emptyList<Int>(), held.cells.indices.mapNotNull(held::stepBeforeBar))
            // The piano ending on the bar line, the flute shorter and longer: the room after its last step is the bar's, with that
            // step; the flute's bar lines past the piano (the longer flute has two) are no one's, the stage's.
            for (quarters in listOf(1, 12)) {
                val ending = PianoWritingGeometry.of(tune(time, pickup, flute(pickup, quarters), List(count) { pn(48 + it, it * eighth, eighth) }))
                val rooms = ending.cells.indices.filter { ending.cells[it].slot && ending.cells[it].step == null }
                assertTrue("${where(time, pickup)}, $quarters: a room after the last step", rooms.isNotEmpty())
                if (quarters == 12) assertTrue("${where(time, pickup)}: and bar lines past the piano", rooms.size > 1)
                assertEquals("${where(time, pickup)}, $quarters: the last step's piece stands before the first", count - 1, ending.cells[rooms.first() - 1].step)
                assertEquals(
                    "${where(time, pickup)}, $quarters: only that room is the bar's",
                    listOf(rooms.first() to count - 1),
                    ending.cells.indices.mapNotNull { cell -> ending.stepBeforeBar(cell)?.let { step -> cell to step } },
                )
            }
        }
    }

    @Test
    fun `the caret on an empty piano stands at the row's start, CARET_END_X in`() {
        for ((time, pickup) in cases) {
            val geometry = PianoWritingGeometry.of(tune(time, pickup, flute(pickup, 6), emptyList()))
            assertEquals(where(time, pickup), StaffGeometry.CARET_END_X, geometry.caretX(0), 0.01f)
            // Nothing written at all: the row still has an item, so the caret has a row to stand on.
            val nothing = PianoWritingGeometry.of(score(emptyList(), time = time, pickup = pickup))
            assertEquals(where(time, pickup), StaffGeometry.CARET_END_X, nothing.caretX(0), 0.01f)
            assertTrue("${where(time, pickup)}: a cell", nothing.cells.isNotEmpty())
            assertEquals(where(time, pickup), StaffGeometry.BEAT_WIDTH, nothing.width, 0.01f)
        }
    }

    /**
     * Where the row stands its left edge when it goes to the caret ([PianoWritingGeometry.anchor]): the start before the first
     * step, else the last piece of the step before the caret (never a long step whole), at the end too, also under a flute
     * longer than the piano, whose last cells would leave the caret off the card.
     */
    @Test
    fun `the anchor is the start, or the last piece of the step before the caret`() {
        for ((time, pickup) in cases) {
            val bar = PianoTime.of(time.bar).ticks
            val notes = listOf(pn(48, 0, PianoTime.PER_QUARTER), pn(50, PianoTime.PER_QUARTER, 3 * bar), pn(52, PianoTime.PER_QUARTER + 3 * bar, PianoTime.PER_QUARTER))
            val geometry = PianoWritingGeometry.of(tune(time, pickup, flute(pickup, 40), notes))
            assertEquals(where(time, pickup), 0, geometry.anchor(0))
            fun lastPiece(step: Int) = geometry.cells.indexOfLast { it.step == step && !it.slot }
            assertEquals(where(time, pickup), lastPiece(0), geometry.anchor(1))
            assertTrue("${where(time, pickup)}: the long step in pieces", lastPiece(1) > geometry.cells.indexOfFirst { it.step == 1 })
            assertEquals(where(time, pickup), lastPiece(1), geometry.anchor(2))
            assertEquals("${where(time, pickup)}: at the end", lastPiece(2), geometry.anchor(3))
            assertTrue("${where(time, pickup)}: the flute's cells go on", geometry.cells.lastIndex > lastPiece(2))
        }
    }

    /**
     * Where a held step's head stands ([PianoWritingGeometry.headX]): its last head, [StaffGeometry.HEAD_X] past the last bar
     * line inside it, else past its start, as the drawing's heads ([PianoWritingGeometry.xOf]).
     */
    @Test
    fun `a held step's head is its last, after the last bar line inside it`() {
        for ((time, pickup) in cases) {
            val bar = PianoTime.of(time.bar).ticks
            val notes = listOf(pn(48, 0, PianoTime.PER_QUARTER), pn(50, PianoTime.PER_QUARTER, 3 * bar), pn(52, PianoTime.PER_QUARTER + 3 * bar, PianoTime.PER_QUARTER))
            val tune = tune(time, pickup, flute(pickup, 40), notes)
            val geometry = PianoWritingGeometry.of(tune)
            var crossed = 0
            for ((i, step) in tune.piano.steps.withIndex()) {
                val inside = bars(tune, step.end.ticks - 1).lastOrNull { it > step.start.ticks }
                if (inside != null) crossed++
                val last = inside?.let(::PianoTime) ?: step.start
                assertEquals("${where(time, pickup)}: step $i", geometry.xOf(last), geometry.headX(i), 0.01f)
            }
            assertTrue("${where(time, pickup)}: the long step crosses a bar line", crossed > 0)
        }
    }

    /**
     * Where the row goes while a key grows a step ([PianoWritingGeometry.heldTarget], `WritingMove.ToAnchor` with a key held):
     * to its anchor, the caret just before it ([PianoWritingGeometry.anchor]: the start for the first step, else the last piece
     * of the step before), and on past that item's start only as far as the growing head needs to stand
     * [StaffGeometry.CORNER_BUTTON]'s half from the row's right edge ([StaffGeometry.followScroll]).
     */
    @Test
    fun `a held step's target is the caret before it, and on as far as its head needs`() {
        for ((time, pickup) in cases) {
            val bar = PianoTime.of(time.bar).ticks
            val notes = listOf(pn(48, 0, PianoTime.PER_QUARTER), pn(50, PianoTime.PER_QUARTER, 3 * bar), pn(52, PianoTime.PER_QUARTER + 3 * bar, PianoTime.PER_QUARTER))
            val geometry = PianoWritingGeometry.of(tune(time, pickup, flute(pickup, 40), notes))
            val inset = StaffGeometry.NOTES_START - StaffGeometry.NOTES_CLIP
            for (step in 0..2) {
                val anchor = geometry.anchor(step)
                assertEquals("${where(time, pickup)}: step $step", if (step == 0) 0 else geometry.cells.indexOfLast { it.step == step - 1 && !it.slot }, anchor)
                // A wide row: the head is in view from the anchor, nothing more.
                assertEquals("${where(time, pickup)}: step $step, wide", anchor to 0f, geometry.heldTarget(step, 10_000f))
                // A narrow row: on until the head stands the corner's half in from the right edge.
                val row = 100f
                val (item, by) = geometry.heldTarget(step, row)
                assertEquals("${where(time, pickup)}: step $step, narrow", anchor, item)
                val head = inset + geometry.headX(step) - geometry.cells[item].x - by
                if (by > 0f) assertEquals("${where(time, pickup)}: step $step", row - StaffGeometry.CORNER_BUTTON / 2, head, 0.01f)
                else assertTrue("${where(time, pickup)}: step $step in view", head <= row - StaffGeometry.CORNER_BUTTON / 2 + 0.01f)
            }
            assertTrue("${where(time, pickup)}: the long step needs the row on", geometry.heldTarget(1, 100f).second > 0f)
        }
    }

    /**
     * The lit step's highest head ([PianoWritingGeometry.highestHead]): a chord's highest note, the higher of the two hands'
     * (the upper hand's: the staves stand apart for the notes between them), of the chords that start at the step's time (struck
     * there, or tied in at a bar line there), never one held on from before it.
     */
    @Test
    fun `the highest head is a chord's highest note, of either hand, of what starts at that time`() {
        val box = StaffGeometry.TOTAL_HEIGHT
        val staves = PianoWritingGeometry.blockTop(box) + PianoWritingGeometry.FLUTE_PILL
        fun headOf(lines: PianoGeometry.Lines, note: PianoNote) =
            staves + (if (note.hand == Hand.UPPER) lines.upper else lines.lower) + PianoGeometry.down(PianoGeometry.place(note)) * lines.gap
        fun at(notes: List<PianoNote>, ticks: Int): Pair<PianoGeometry.Lines, Float?> {
            val page = PianoPage.of(tune(TimeSignature.FOUR_FOUR, Duration.ZERO, flute(Duration.ZERO, 8), notes), { it.ticks.toFloat() }, minApart = 0f)
            val lines = PianoWritingGeometry.lines(page)
            return lines to PianoWritingGeometry.highestHead(page, lines, box, PianoTime(ticks))
        }
        // A chord in one hand: its highest note, wherever it stands in the chord.
        val chord = listOf(pn(72, 0, 48), pn(76, 0, 48), pn(67, 0, 48))
        val (chordLines, chordHead) = at(chord, 0)
        assertEquals(headOf(chordLines, chord[1]), chordHead!!, 0.01f)
        assertTrue("the chord's other notes lower", chord.filter { it != chord[1] }.all { headOf(chordLines, it) > chordHead + 0.01f })
        // Two hands: the higher head, the upper hand's on calm staves.
        val hands = listOf(pn(64, 0, 48), pn(48, 0, 48))
        val (handsLines, handsHead) = at(hands, 0)
        assertEquals(headOf(handsLines, hands[0]), handsHead!!, 0.01f)
        assertTrue("the lower hand's lower", headOf(handsLines, hands[1]) > handsHead + 0.01f)
        // Two hands at their farthest toward each other (E3 under the upper staff, A4 over the lower, as drawn): the staves stand
        // apart for them, so the upper hand's is still the higher.
        val near = listOf(pn(52, 0, 48).copy(hand = Hand.UPPER), pn(69, 0, 48).copy(hand = Hand.LOWER))
        val (nearLines, nearHead) = at(near, 0)
        assertEquals(headOf(nearLines, near[0]), nearHead!!, 0.01f)
        assertTrue("the lower hand's lower", headOf(nearLines, near[1]) > nearHead + 0.01f)
        // A note held on from before the time is not its head (G5 held over C3 struck at the second beat)...
        val heldOn = listOf(pn(79, 0, 96), pn(48, 48, 48))
        val (heldLines, heldHead) = at(heldOn, 48)
        assertEquals(headOf(heldLines, heldOn[1]), heldHead!!, 0.01f)
        // ...but one tied in at a bar line there is (G5 from the third beat over the bar line, C3 struck on the bar line).
        val tiedIn = listOf(pn(79, 96, 192), pn(48, 192, 48))
        val (tiedLines, tiedHead) = at(tiedIn, 192)
        assertEquals(headOf(tiedLines, tiedIn[0]), tiedHead!!, 0.01f)
    }

    /**
     * The caret's and the lit rectangle's span (spec "The stage", the user's height 1): from 1.5 line gaps over the upper staff's
     * top line, or [StaffGeometry.LIT_AIR] over a higher head, to [PianoWritingGeometry.COLUMN_AIR] under the piano's pills; never
     * over the flute's names' pills, which are never lit.
     */
    @Test
    fun `the lit span runs from over the upper staff to under the piano's pills, higher over a higher head`() {
        val calm = PianoWritingGeometry.lines(
            PianoPage.of(tune(TimeSignature.FOUR_FOUR, Duration.ZERO, flute(Duration.ZERO, 4), listOf(pn(64, 0, 48), pn(48, 0, 48))), { it.ticks.toFloat() }, minApart = 0f),
        )
        for (box in listOf(StaffGeometry.TOTAL_HEIGHT, PianoWritingGeometry.LEAST_BOX, 300f)) {
            val top = PianoWritingGeometry.blockTop(box)
            val staffTop = top + PianoWritingGeometry.FLUTE_PILL + calm.upper
            val foot = top + PianoWritingGeometry.BLOCK + PianoWritingGeometry.COLUMN_AIR
            assertEquals("box $box", staffTop - 1.5f * calm.gap .. foot, PianoWritingGeometry.litSpan(box, calm, highestHead = null))
            // A head low enough changes nothing.
            assertEquals("box $box", staffTop - 1.5f * calm.gap .. foot, PianoWritingGeometry.litSpan(box, calm, staffTop + calm.gap))
            // Staves with room over the upper one (a file's high notes): a head 2 spaces over its top line raises the top to
            // LIT_AIR over it; one 3.5 spaces over stops at the flute's names' pills' foot.
            val roomy = PianoGeometry.Lines(gap = 10f, upper = 40f, lower = 106f)
            val roomyTop = top + PianoWritingGeometry.FLUTE_PILL + roomy.upper
            assertEquals("box $box", roomyTop - 15f .. foot, PianoWritingGeometry.litSpan(box, roomy, highestHead = null))
            val high = roomyTop - 2 * roomy.gap
            assertEquals("box $box", high - StaffGeometry.LIT_AIR .. foot, PianoWritingGeometry.litSpan(box, roomy, high))
            val pillsFoot = top + PianoWritingGeometry.FLUTE_PILL
            assertEquals("box $box", pillsFoot .. foot, PianoWritingGeometry.litSpan(box, roomy, roomyTop - 3.5f * roomy.gap))
        }
        // Every note the keys write on the upper line, each alone, lit: never over the flute's names' pills' foot. Unclamped,
        // LIT_AIR over the head would reach over it from F5 up (1 dp for F5 and F♯5, 5 to 5.3 for G5 to B5), so the clamp is
        // needed for the keys' own notes, not only a file's.
        val box = StaffGeometry.TOTAL_HEIGHT
        val pillsFoot = PianoWritingGeometry.blockTop(box) + PianoWritingGeometry.FLUTE_PILL
        val over = mutableListOf<Int>()
        for (midi in 60..83) {
            val tune = tune(TimeSignature.FOUR_FOUR, Duration.ZERO, flute(Duration.ZERO, 4), listOf(pn(midi, 0, 48)))
            val page = PianoPage.of(tune, { it.ticks.toFloat() }, minApart = 0f)
            val lines = PianoWritingGeometry.lines(page)
            val head = PianoWritingGeometry.highestHead(page, lines, box, PianoTime.ZERO)
            val expected = pillsFoot + lines.upper + PianoGeometry.down(PianoGeometry.place(tune.piano.notes.single())) * lines.gap
            assertEquals("$midi: its head", expected, head!!, 0.01f)
            if (head - StaffGeometry.LIT_AIR < pillsFoot - 0.01f) over += midi
            assertEquals("$midi: under the flute's names", maxOf(pillsFoot, minOf(pillsFoot + lines.upper - 1.5f * lines.gap, head - StaffGeometry.LIT_AIR)), PianoWritingGeometry.litSpan(box, lines, head).start, 0.01f)
        }
        assertEquals("the keys' notes whose LIT_AIR reaches over the flute's names", (77..83).toList(), over)
        // A silence has no head.
        val silent = tune(TimeSignature.FOUR_FOUR, Duration.ZERO, flute(Duration.ZERO, 4), listOf(pn(64, 48, 48)))
        val page = PianoPage.of(silent, { it.ticks.toFloat() }, minApart = 0f)
        assertEquals(null, PianoWritingGeometry.highestHead(page, PianoWritingGeometry.lines(page), box, PianoTime.ZERO))
    }

    /**
     * The block is centered in its whole box, upright (the writing screen's 257, since 2026-12-10) and on its side (the writing
     * card's inside, since stage 5 of the redesign): the instrument tabs stand over the box in both (the 🪈 | 🎹 toggle stood in
     * it on its side until then, and the block was centered under its shadow). The least box that holds the block with its
     * row's air above and under it (the caret's and the lit rectangle's foot under the piano's pills; the yellow column's
     * reach until 2026-12-15) is [PianoWritingGeometry.LEAST_BOX], 218: the writing card on its side is never less.
     */
    @Test
    fun `the block is centered in its box and its row inside it, upright and on its side`() {
        assertEquals(PianoWritingGeometry.BLOCK + 2 * PianoWritingGeometry.COLUMN_AIR, PianoWritingGeometry.LEAST_BOX, 0f)
        val boxes = listOf(StaffGeometry.TOTAL_HEIGHT) + (218..420).map { it.toFloat() }
        for (box in boxes) {
            val top = PianoWritingGeometry.blockTop(box)
            assertEquals("box $box: centered", top, box - top - PianoWritingGeometry.BLOCK, 0.01f)
            assertTrue("box $box: the row's top inside it", top - PianoWritingGeometry.COLUMN_AIR >= -0.01f)
            assertTrue("box $box: the row's bottom inside it", top + PianoWritingGeometry.BLOCK + PianoWritingGeometry.COLUMN_AIR <= box + 0.01f)
        }
        // Under the least the row would leave the box.
        val under = PianoWritingGeometry.LEAST_BOX - 1f
        assertTrue(PianoWritingGeometry.blockTop(under) - PianoWritingGeometry.COLUMN_AIR < 0f)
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
