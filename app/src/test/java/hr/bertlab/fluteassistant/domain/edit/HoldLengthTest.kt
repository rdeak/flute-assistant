// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.edit.HoldLength.DOTTED_HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.EIGHTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.edit.HoldLength.SIXTEENTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.WHOLE
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.FIVE_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.FOUR_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.NINE_EIGHT
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.SEVEN_EIGHT
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.SIX_EIGHT
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.THREE_EIGHT
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.THREE_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.TWELVE_EIGHT
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.TWO_FOUR
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature.TWO_TWO
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.perform.Pulse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The length a hold makes, at a pulse: `TuneTest`'s timing cases, moved here when the press list went (2026-11-26). */
class HoldLengthTest {

    @Test
    fun `a hold makes the nearest length, split halfway between two`() {
        assertEquals(SIXTEENTH, HoldLength.ofBeats(0.0, WHOLE))
        assertEquals(QUARTER, HoldLength.ofBeats(0.75, WHOLE))
        assertEquals(QUARTER, HoldLength.ofBeats(1.49, WHOLE))
        assertEquals(HALF, HoldLength.ofBeats(1.5, WHOLE))
        assertEquals(DOTTED_HALF, HoldLength.ofBeats(2.5, WHOLE))
        assertEquals(WHOLE, HoldLength.ofBeats(3.5, WHOLE))
    }

    @Test
    fun `a hold under 0_375 beats is a sixteenth`() {
        // 2026-11-25, the teacher's ask, the user's pick A: a quick tap writes a sixteenth, the line halfway to an eighth.
        assertEquals(SIXTEENTH, HoldLength.ofBeats(0.374, WHOLE))
        assertEquals(EIGHTH, HoldLength.ofBeats(0.375, WHOLE))
        assertEquals(EIGHTH, HoldLength.ofBeats(0.749, WHOLE))
        assertEquals(QUARTER, HoldLength.ofBeats(0.75, WHOLE))
    }

    @Test
    fun `lengths follow the tempo`() {
        val pulse = Pulse(120)
        assertEquals(500.0, pulse.quarterMs, 0.001)
        assertEquals(EIGHTH, HoldLength.of(374, pulse, WHOLE))
        assertEquals(QUARTER, HoldLength.of(375, pulse, WHOLE))
        assertEquals(QUARTER, HoldLength.of(749, pulse, WHOLE))
        assertEquals(HALF, HoldLength.of(750, pulse, WHOLE))
        assertEquals(EIGHTH, HoldLength.of(749, Pulse(60), WHOLE)) // the same hold is shorter at a slower tempo
        assertEquals(250L, Playback.durationMs(EIGHTH.duration, pulse))
        assertEquals(2000L, Playback.durationMs(WHOLE.duration, pulse))
        assertEquals(1500L, Playback.durationMs(QUARTER.duration, Pulse(40)))
    }

    @Test
    fun `in eighths time a click is an eighth note, as the metronome counts`() {
        val sixEight = Pulse(120, SIX_EIGHT)
        assertEquals(500.0, sixEight.clickMs, 0.001)
        assertEquals(1000.0, sixEight.quarterMs, 0.001)
        assertEquals(500L, Playback.durationMs(EIGHTH.duration, sixEight)) // one click
        assertEquals(3000L, Playback.durationMs(DOTTED_HALF.duration, sixEight)) // a full bar: six clicks
        assertEquals(EIGHTH, HoldLength.of(500, sixEight, WHOLE)) // held for one click
        assertEquals(QUARTER, HoldLength.of(1000, sixEight, WHOLE)) // two clicks
        assertEquals(listOf(375L, 750L, 1500L, 2500L, 3500L), changes(sixEight, WHOLE).take(5).toList())
        assertEquals(1000L, Playback.durationMs(HALF.duration, Pulse(60, TWO_TWO))) // 2/2 clicks half notes
    }

    @Test
    fun `the top is the longest length that fits one bar`() {
        val expected = mapOf(
            TWO_FOUR to HALF, THREE_FOUR to DOTTED_HALF, FOUR_FOUR to WHOLE, FIVE_FOUR to WHOLE, THREE_EIGHT to QUARTER,
            SIX_EIGHT to DOTTED_HALF, SEVEN_EIGHT to DOTTED_HALF, NINE_EIGHT to WHOLE, TWELVE_EIGHT to WHOLE, TWO_TWO to WHOLE,
        )
        assertEquals(TimeSignature.entries.toSet(), expected.keys)
        expected.forEach { (time, top) -> assertEquals(time.name, top, HoldLength.top(time)) }
    }

    @Test
    fun `the first round is today's up to the top, which stays two beats`() {
        listOf(
            0.0 to SIXTEENTH, 0.375 to EIGHTH, 0.75 to QUARTER, 1.5 to HALF, 2.5 to DOTTED_HALF, 3.5 to WHOLE, 5.49 to WHOLE,
            5.5 to SIXTEENTH,
        ).forEach { (beats, length) -> assertEquals("$beats", length, HoldLength.ofBeats(beats, WHOLE)) }
    }

    @Test
    fun `later rounds give each length one beat and the top two`() {
        listOf(
            6.49 to SIXTEENTH, 6.5 to EIGHTH, 7.5 to QUARTER, 8.5 to HALF, 9.5 to DOTTED_HALF, 10.5 to WHOLE, 12.49 to WHOLE,
            12.5 to SIXTEENTH, 19.5 to SIXTEENTH,
        ).forEach { (beats, length) -> assertEquals("$beats", length, HoldLength.ofBeats(beats, WHOLE)) }
    }

    @Test
    fun `in three-four the round turns at the dotted half`() {
        listOf(
            2.5 to DOTTED_HALF, 4.49 to DOTTED_HALF, 4.5 to SIXTEENTH, 5.5 to EIGHTH, 6.5 to QUARTER, 7.5 to HALF,
            8.5 to DOTTED_HALF, 10.49 to DOTTED_HALF, 10.5 to SIXTEENTH,
        ).forEach { (beats, length) -> assertEquals("$beats", length, HoldLength.ofBeats(beats, DOTTED_HALF)) }
    }

    @Test
    fun `in three-eight the round turns at the quarter`() {
        listOf(0.75 to QUARTER, 2.74 to QUARTER, 2.75 to SIXTEENTH, 3.75 to EIGHTH, 4.75 to QUARTER, 6.75 to SIXTEENTH)
            .forEach { (beats, length) -> assertEquals("$beats", length, HoldLength.ofBeats(beats, QUARTER)) }
    }

    @Test
    fun `at the writing pace the round's times are the spec's`() {
        assertEquals(
            listOf(174L, 347L, 693L, 1154L, 1616L, 2539L, 3000L, 3462L, 3924L, 4385L, 4847L, 5770L),
            changes(ScoreWriter.WRITING_PULSE, WHOLE).take(12).toList(),
        )
    }

    @Test
    fun `a held note changes exactly when its release would make another length`() {
        for (top in listOf(QUARTER, HALF, DOTTED_HALF, WHOLE)) {
            for (bpm in listOf(40, 70, 97, 120, 130, 133, 200)) {
                for (signature in listOf(FOUR_FOUR, SIX_EIGHT, TWO_TWO)) {
                    val pulse = Pulse(bpm, signature)
                    var before = 0L
                    for (at in changes(pulse, top).takeWhile { it <= 15_000 }) {
                        val what = "$top, $pulse, at $at"
                        assertNotEquals(what, HoldLength.of(at - 1, pulse, top), HoldLength.of(at, pulse, top))
                        assertEquals(what, HoldLength.of(before, pulse, top), HoldLength.of(at - 1, pulse, top))
                        assertEquals(what, HoldLength.of(before, pulse, top), HoldLength.of((before + at) / 2, pulse, top))
                        before = at
                    }
                }
            }
        }
    }

    /** The ms after the press at which a held key's length changes, one after another. */
    private fun changes(pulse: Pulse, top: HoldLength): Sequence<Long> =
        generateSequence(0L) { HoldLength.nextChangeMs(it, pulse, top) }.drop(1)
}
