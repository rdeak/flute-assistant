// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.perform

import hr.bertlab.fluteassistant.domain.edit.HoldLength.EIGHTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.edit.HoldLength.SIXTEENTH
import hr.bertlab.fluteassistant.domain.engrave.Engraver
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.PlayStep.Moment
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Line
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** [Playback.steps]: when each step sounds and where the metronome's clicks fall in it (was `PlayStepsTest`). */
class PlaybackTest {

    @Test
    fun `a note sounds for its length less the gap, a rest is silent and a breath takes no time`() {
        val tune = listOf(note(60, QUARTER), Breath, rest(QUARTER), note(67, EIGHTH))
        val steps = Playback.steps(tune, Pulse(120))
        assertEquals(listOf(0, 2, 3), steps.map { it.index })
        assertEquals(listOf(60, null, 67), steps.map { it.midi })
        assertEquals(listOf(500L, 500L, 250L), steps.map { it.durationMs })
        assertEquals(listOf(Moment(420, null)), steps[0].inside)
        assertEquals("a rest has no end to sound", emptyList<Moment>(), steps[1].inside)
        assertEquals("the gap is at most a quarter of the note", listOf(Moment(188, null)), steps[2].inside)
    }

    @Test
    fun `in four four a click falls on every quarter, counted from the start of the tune`() {
        val steps = Playback.steps(listOf(note(60, EIGHTH), note(62, EIGHTH), note(64, HALF)), Pulse(120))
        assertEquals("the second eighth starts off the click", listOf(true, false, true), steps.map { it.clickAtStart })
        assertEquals(
            "the half note's second beat, then its end",
            listOf(Moment(500, at = Duration(4)), Moment(920, null)),
            steps[2].inside,
        )
    }

    @Test
    fun `in six eight a click is an eighth note, so a quarter holds two`() {
        val step = Playback.steps(listOf(note(60, QUARTER)), Pulse(120, TimeSignature.SIX_EIGHT)).single()
        assertEquals(1000L, step.durationMs)
        assertEquals(true, step.clickAtStart)
        assertEquals(listOf(Moment(500, at = Duration(2)), Moment(920, null)), step.inside)
    }

    // ---- Joined notes (2026-11-16): no gap before a joined note, and a tie is one sound ----

    @Test
    fun `a note joined to the one before has no gap before it`() {
        val steps = Playback.steps(listOf(note(60, QUARTER), note(62, QUARTER, joined = true)), Pulse(60))
        assertTrue(steps[0].inside.none { it.at == null })
        assertFalse(steps[0].joined)
        assertTrue(steps[1].joined) // another note: it glides
        assertEquals(1000L - Playback.gapMs(1000L), steps[1].inside.single { it.at == null }.atMs)
    }

    @Test
    fun `a tie is one sound`() {
        // q(60) ⌒ q(60), one note since 2026-11-26: one step, its end a gap before the next.
        val step = Playback.steps(Line.order(listOf(note(60, QUARTER), note(60, QUARTER, joined = true))).items, Pulse(60)).single()
        assertEquals(2000L, step.durationMs)
        assertEquals(1, step.inside.count { it.at == null })
    }

    @Test
    fun `the gap is short and never more than a quarter of the note`() {
        assertEquals(80L, Playback.gapMs(500))
        assertEquals(37L, Playback.gapMs(150))
    }

    @Test
    fun `a bar lasts as long as the metronome's bar in every time signature`() {
        for (signature in TimeSignature.entries) {
            val pulse = Pulse(100, signature)
            assertEquals(signature.name, signature.beatsPerBar * pulse.clickMs, pulse.ms(Engraver.bar(signature)), 0.001)
        }
    }

    @Test
    fun `a note before a rest or a note not joined keeps its gap`() {
        val steps = Playback.steps(listOf(note(60, QUARTER), note(62, QUARTER), note(64, QUARTER, joined = true)), Pulse(60))
        assertEquals(1, steps[0].inside.count { it.at == null })
        assertTrue(steps[1].inside.none { it.at == null })
    }

    @Test
    fun `a sixteenth lasts a quarter of a beat with a quarter of it as the gap`() {
        val steps = Playback.steps(List(4) { note(60, SIXTEENTH) }, Pulse(60))
        assertEquals(listOf(250L, 250L, 250L, 250L), steps.map { it.durationMs })
        assertEquals(listOf(true, false, false, false), steps.map { it.clickAtStart })
        assertEquals(Moment(250 - 62, null), steps[0].inside.single())
        // At the cheetah's speed a sixteenth is 115 ms, its gap 28.
        val fast = Playback.steps(listOf(note(60, SIXTEENTH)), Pulse(130)).single()
        assertEquals(115L, fast.durationMs)
        assertEquals(Moment(115 - 28, null), fast.inside.single())
    }

    // ---- A tie is one note (2026-11-26, MusicXML): its gap is a whole note's ----

    @Test
    fun `a tied note in one piece ends by its whole length`() {
        val pulse = Pulse(120) // a quarter is 500 ms
        val step = Playback.steps(listOf(n(60, 6)), pulse).single() // quarter ⌒ eighth, merged
        assertEquals(750L, step.durationMs)
        assertEquals(Moment(670, null), step.inside.last()) // 80 ms before its end; the last press alone gave 62
    }

    // A pickup (stage 2): the clicks fall on the bar's beats, counted from the bar the tune starts in.

    @Test
    fun `a pickup of an eighth - the first click comes an eighth in`() {
        val steps = Playback.steps(listOf(n(60, 2), n(62, 4), n(64, 4)), Pulse(60), startAt = Duration(14))
        assertEquals(listOf(false, true, true), steps.map { it.clickAtStart })
    }

    @Test
    fun `a pickup of a quarter - the clicks are those of no pickup`() {
        val tune = listOf(n(62, 4), n(67, 8), n(71, 4))
        assertEquals(Playback.steps(tune, Pulse(60)), Playback.steps(tune, Pulse(60), startAt = Duration(12)))
    }
}
