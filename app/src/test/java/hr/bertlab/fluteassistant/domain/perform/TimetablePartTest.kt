// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * [Timetable.ofPart] (spec `2026-12-15-flute-play-a-part-design.md`, "Play with a part", the count-in; plan Task 2): the
 * slots of a part of the tune, timed from the start of the bar its first step starts in, so [Timetable.leadIn] and
 * [Timetable.leadGapMs] follow the rule for a pickup. 4/4 at 120 unless said: a click is a quarter, 500 ms.
 */
class TimetablePartTest {

    private val pulse = Pulse(120)

    private val tune: List<LineItem> = List(12) { n(60 + it, 4) } // three bars of quarters

    @Test
    fun `a part on a bar's first beat counts in one bar`() {
        // Step 4 is the first beat of the second bar.
        val table = Timetable.ofPart(tune, 4..5, pulse, Duration.ZERO)
        assertEquals(4, table.countIn)
        assertEquals(4, table.leadIn)
        assertEquals(500.0, table.leadGapMs, 1e-9)
        assertEquals(Duration.ZERO, table.startAt)
        assertEquals(listOf(0.0 to 1.0, 1.0 to 2.0), table.slots.map { it.start to it.end })
        // The whole's own: the same slots, a bar earlier.
        val whole = Timetable.of(tune, pulse, Duration.ZERO)
        assertEquals(whole.slots.subList(4, 6).map { it.start - 4.0 to it.end - 4.0 }, table.slots.map { it.start to it.end })
        // And the tune's first bar, whole: a part from step 0 is the whole tune's own start.
        val start = Timetable.ofPart(tune, 0..3, pulse, Duration.ZERO)
        assertEquals(4, start.leadIn)
        assertEquals(500.0, start.leadGapMs, 1e-9)
    }

    @Test
    fun `a part starting on beat three counts in a bar and two clicks`() {
        // Step 6 is the third beat of the second bar.
        val table = Timetable.ofPart(tune, 6..7, pulse, Duration.ZERO)
        assertEquals(6, table.leadIn)
        assertEquals(500.0, table.leadGapMs, 1e-9)
        assertEquals(listOf(2.0 to 3.0, 3.0 to 4.0), table.slots.map { it.start to it.end })
        // The count-in's clicks, a stone each, then the part's first step a click after the last.
        assertEquals(Place(6, Duration.ZERO, stone = 5), table.placeAt(5))
        assertEquals(Place(6, Duration.ZERO), table.placeAt(6))
        assertEquals(Place(7, Duration.ZERO), table.placeAt(7))
    }

    @Test
    fun `a part starting off the beat counts the pickup way`() {
        // A part starting an eighth after beat three: 2.5 quarters into its bar.
        val after = listOf(n(60, 4), n(62, 4), n(64, 2), n(65, 2), n(67, 4))
        val late = Timetable.ofPart(after, 3..4, pulse, Duration.ZERO) // starts 2.5 quarters into its bar
        assertEquals(2.5, late.slots.first().start, 0.0)
        assertEquals(7, late.leadIn)
        assertEquals(250.0, late.leadGapMs, 1e-9) // half a click
        // An eighth before beat three: 1.5 quarters into its bar.
        val before = listOf(n(60, 4), n(62, 2), n(64, 2), n(65, 4))
        val early = Timetable.ofPart(before, 2..3, pulse, Duration.ZERO)
        assertEquals(1.5, early.slots.first().start, 0.0)
        assertEquals(6, early.leadIn)
        assertEquals(250.0, early.leadGapMs, 1e-9)
        // The same arithmetic as a tune with that pickup: leadIn is the count-in and the clicks up to the first step.
        val pickup = Timetable.of(listOf(n(65, 2)), pulse, startAt = Duration(6))
        assertEquals(early.leadIn, pickup.leadIn)
        assertEquals(early.leadGapMs, pickup.leadGapMs, 1e-9)
    }

    @Test
    fun `a part in a tune with a pickup counts from the pickup's bar`() {
        // A quarter's pickup in 4/4: it starts three clicks into its bar.
        val pickup = Duration(12)
        val items = listOf(n(60, 4), n(62, 16), n(64, 16), n(65, 4))
        val withPickup = Timetable.ofPart(items, 0..1, pulse, pickup)
        assertEquals(7, withPickup.leadIn)
        assertEquals(500.0, withPickup.leadGapMs, 1e-9)
        assertEquals(listOf(3.0 to 4.0, 4.0 to 8.0), withPickup.slots.map { it.start to it.end })
        assertEquals(pickup, withPickup.startAt)
        // The whole's own, for the same first step.
        assertEquals(Timetable.of(items, pulse, pickup).leadIn, withPickup.leadIn)
        // A part from the first full bar starts on a bar's first beat: one bar's count-in.
        val bar = Timetable.ofPart(items, 1..2, pulse, pickup)
        assertEquals(4, bar.leadIn)
        assertEquals(listOf(0.0 to 4.0, 4.0 to 8.0), bar.slots.map { it.start to it.end })
        assertEquals(listOf(1, 2), bar.slots.map { it.index })
        // A part from the last note, which starts on the first beat of the fourth bar (two whole notes after the first bar).
        val last = Timetable.ofPart(items, 3..3, pulse, pickup)
        assertEquals(4, last.leadIn)
        assertEquals(0.0, last.slots.single().start, 0.0)
    }

    @Test
    fun `a part in six eight counts its place in the bar in eighths`() {
        // A click is an eighth (500 ms, the knob counts clicks), a bar six of them; step 3 starts a dotted quarter, three clicks, into the bar.
        val six = Pulse(120, TimeSignature.SIX_EIGHT)
        val items = List(6) { n(60 + it, 2) } // six eighths: one bar
        val table = Timetable.ofPart(items, 3..4, six, Duration.ZERO)
        assertEquals(6, table.countIn)
        assertEquals(9, table.leadIn)
        assertEquals(500.0, table.leadGapMs, 1e-9)
        assertEquals(listOf(3.0 to 4.0, 4.0 to 5.0), table.slots.map { it.start to it.end })
    }

    @Test
    fun `a part's slots keep the line's indexes and stop at its last step`() {
        // 0 c, 1 breath, 2 d, 3 d' slurred to it (an octave slur: heard as one note), 4 rest, 5 e, 6 f.
        val line = listOf(n(60, 4), Breath, n(62, 8), n(74, 8, slurred = true), s(4), n(64, 4), n(65, 4))
        val whole = Timetable.of(line, pulse, Duration.ZERO)
        assertEquals(listOf(0, 2, 4, 5, 6), whole.slots.map { it.index })
        assertEquals(listOf(2, 4, 5), Timetable.ofPart(line, 2..5, pulse, Duration.ZERO).slots.map { it.index })
        // A heard-as-one run stops at the part's last step: the part ends on its first note.
        val cut = Timetable.ofPart(line, 2..2, pulse, Duration.ZERO)
        assertEquals(listOf(2), cut.slots.map { it.index })
        assertEquals(2.0, cut.slots.single().end - cut.slots.single().start, 0.0)
        assertEquals(line[2], cut.slots.single().item)
        // A part that starts in the middle of it takes that note as its own first: no join with a note outside.
        val inside = Timetable.ofPart(line, 3..5, pulse, Duration.ZERO)
        assertEquals(listOf(3, 4, 5), inside.slots.map { it.index })
        assertEquals(line[3], inside.slots.first().item)
        // From the second bar: step 4 (the rest) starts a click into it (step 0 a quarter, steps 2 and 3 two quarters each), and
        // the part's times are the whole's less the bar before it.
        val second = Timetable.ofPart(line, 4..6, pulse, Duration.ZERO)
        assertEquals(listOf(4, 5, 6), second.slots.map { it.index })
        assertEquals(whole.slots.filter { it.index >= 4 }.map { it.start - 4.0 to it.end - 4.0 }, second.slots.map { it.start to it.end })
        assertEquals(5, second.leadIn)
        // Only its steps: one past the line's end is none, and a part the line has none of has no slot.
        assertEquals(listOf(6), Timetable.ofPart(line, 6..9, pulse, Duration.ZERO).slots.map { it.index })
        assertNull(Timetable.ofPart(line, 8..9, pulse, Duration.ZERO).slots.firstOrNull())
        // A range that is no step of the line has no slot, as `Performance.window` has no moment for it.
        assertNull(Timetable.ofPart(line, -3..-1, pulse, Duration.ZERO).slots.firstOrNull())
        assertNull(Timetable.ofPart(line, 4..2, pulse, Duration.ZERO).slots.firstOrNull())
        assertEquals(listOf(0, 2), Timetable.ofPart(line, -2..2, pulse, Duration.ZERO).slots.map { it.index })
    }
}
