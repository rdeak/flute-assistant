// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A fermata's hold in Play (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Play"; plan Task 8). */
class HoldsTest {

    private val fermata = Marks(fermata = true)

    @Test
    fun `a fermata holds its item's length`() {
        val line = listOf(n(60, 4), Breath, n(62, 8).copy(marks = fermata), n(64, 4))
        assertEquals(listOf(FermataHold(2, Duration(12), Duration(8))), Holds.of(line, TimeSignature.FOUR_FOUR))
    }

    @Test
    fun `at least a click and at most a bar`() {
        val sixteenth = listOf(n(60, 1).copy(marks = fermata))
        assertEquals(Duration(4), Holds.of(sixteenth, TimeSignature.FOUR_FOUR).single().length)
        assertEquals(Duration(2), Holds.of(sixteenth, TimeSignature.SIX_EIGHT).single().length)
        val long = listOf(n(60, 24).copy(marks = fermata))
        assertEquals(Duration(16), Holds.of(long, TimeSignature.FOUR_FOUR).single().length)
        assertEquals(Duration(12), Holds.of(long, TimeSignature.THREE_FOUR).single().length)
    }

    @Test
    fun `a fermata on a rest holds`() {
        val line = listOf(n(60, 4), s(8).copy(marks = fermata))
        assertEquals(listOf(FermataHold(1, Duration(12), Duration(8))), Holds.of(line, TimeSignature.FOUR_FOUR))
    }

    @Test
    fun `none without a fermata`() {
        assertTrue(Holds.of(listOf(n(60, 4), s(4), Breath, n(62, 16)), TimeSignature.FOUR_FOUR).isEmpty())
    }
}
