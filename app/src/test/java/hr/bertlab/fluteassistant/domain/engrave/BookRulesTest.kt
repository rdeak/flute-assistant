// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.engrave

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.FIVE_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.FOUR_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.SIX_EIGHT
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.THREE_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.TWO_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.TWO_TWO
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.NoteValue
import hr.bertlab.fluteassistant.domain.score.NoteValue.DOTTED_HALF
import hr.bertlab.fluteassistant.domain.score.NoteValue.DOTTED_QUARTER
import hr.bertlab.fluteassistant.domain.score.NoteValue.EIGHTH
import hr.bertlab.fluteassistant.domain.score.NoteValue.HALF
import hr.bertlab.fluteassistant.domain.score.NoteValue.QUARTER
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The three rules that write three bars of the child's book as printed (spec 2026-11-26, "The book's rules"), for notes
 * in x/4 only: R1a a quarter off the beat, R1b a dotted quarter off the beat in 3/4, R2 beat 3 shows in 4/4.
 */
class BookRulesTest {
    /** The parts of the last item's step when [items] are written in [time]'s bars. */
    private fun parts(time: TimeSignature, vararg items: LineItem): List<StepPart> =
        StaffLine.of(Engraver.write(items.toList(), time, 100)).marks.filterIsInstance<LineMark.Step>().last().parts

    /** A note's pieces: a [NoteValue] as its length, a [LineMark.BarLine] as itself. */
    private fun lengths(vararg pieces: Any): List<StepPart> = pieces.map { if (it is NoteValue) StepPart.Length(it) else it as StepPart }

    @Test
    fun `Liza Jane, a quarter off the beat is one quarter`() = assertEquals(lengths(QUARTER), parts(TWO_FOUR, n(74, 2), n(72, 4)))

    @Test
    fun `Cockles, a dotted quarter off the beat in three four is one note`() =
        assertEquals(lengths(DOTTED_QUARTER), parts(THREE_FOUR, n(67, 2), n(71, 6)))

    @Test
    fun `I've Got Rhythm, beat three shows and the E stays tied`() {
        assertEquals(lengths(QUARTER, EIGHTH), parts(FOUR_FOUR, s(4), n(62, 6)))
        assertEquals(lengths(EIGHTH, QUARTER), parts(FOUR_FOUR, s(4), n(62, 6), n(64, 6)))
    }

    @Test
    fun `what is left of a note on beat two is split at the middle`() =
        assertEquals(lengths(EIGHTH, QUARTER, EIGHTH), parts(FOUR_FOUR, n(60, 2), n(62, 8)))

    @Test
    fun `a half and a dotted half that begin on beat two stay whole`() {
        assertEquals(lengths(HALF), parts(FOUR_FOUR, n(60, 4), n(62, 8)))
        assertEquals(lengths(DOTTED_HALF), parts(FOUR_FOUR, n(60, 4), n(62, 12)))
        assertEquals(lengths(QUARTER, DOTTED_QUARTER), parts(FOUR_FOUR, n(60, 4), n(62, 10)))
    }

    @Test
    fun `a quarter off the beat does not run past the middle of four four`() {
        assertEquals(lengths(EIGHTH, EIGHTH), parts(FOUR_FOUR, n(60, 6), n(62, 4)))
        assertEquals(lengths(QUARTER), parts(FOUR_FOUR, n(60, 10), n(62, 4)))
    }

    @Test
    fun `the dotted quarter off the beat is three four's only`() {
        assertEquals(lengths(EIGHTH, QUARTER), parts(FOUR_FOUR, n(60, 10), n(62, 6)))
        assertEquals(lengths(EIGHTH, QUARTER), parts(TWO_FOUR, n(60, 2), n(62, 6)))
        assertEquals(lengths(EIGHTH, QUARTER, LineMark.BarLine, EIGHTH), parts(FOUR_FOUR, n(60, 10), n(62, 8))) // yesterday's row
    }

    @Test
    fun `five four takes the quarter off the beat`() = assertEquals(lengths(QUARTER), parts(FIVE_FOUR, n(60, 2), n(62, 4)))

    @Test
    fun `a silence is written as before`() {
        assertEquals(lengths(EIGHTH, EIGHTH), parts(TWO_FOUR, n(60, 2), s(4)))
        assertEquals(lengths(DOTTED_QUARTER), parts(FOUR_FOUR, n(60, 4), s(6)))
    }

    @Test
    fun `two two and six eight are as before`() {
        assertEquals(lengths(QUARTER), parts(TWO_TWO, n(60, 2), n(62, 4)))
        assertEquals(lengths(QUARTER, QUARTER), parts(TWO_TWO, n(60, 4), n(62, 8)))
        assertEquals(lengths(QUARTER), parts(SIX_EIGHT, n(60, 2), n(62, 4)))
    }
}
