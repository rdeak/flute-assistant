// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.HearingTracker
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.ListenRules
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TestFrames.framesFor
import hr.bertlab.fluteassistant.domain.listen.TestFrames.pitched
import hr.bertlab.fluteassistant.domain.listen.TestFrames.silent
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.TimedHold
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [BeatRun]: Listen to me on the beat (spec `2026-11-27-flute-listen-on-the-beat-design.md`). At 60 a minute a click is
 * 1000 ms and a frame 42.67 ms; [BeatPlay] lays the sound and the clicks on the run's timeline.
 */
class BeatRunTest {

    private val quarters = arrayOf(n(60, 4), n(62, 4), n(64, 4))

    // ---- The run's time, the animal and its end (Task 2) ----

    @Test
    fun `the count-in is a bar and the run stands at the first note`() {
        val play = BeatPlay(n(60, 4))
        val run = play.play(until = -0.1)
        assertTrue(play.steps.size > 90) // most of a bar of frames
        for (step in play.steps) {
            val listening = step.listening
            assertTrue("countIn at ${play.clicksAt(step)}", listening.countIn)
            assertEquals(0, listening.index)
        }
        assertTrue(run.marks.isEmpty())
    }

    @Test
    fun `after the count-in the index is the note whose time it is`() {
        val run = BeatPlay(*quarters).play(until = 1.5)
        assertFalse(run.listening.countIn)
        assertEquals(1, run.listening.index)
        assertEquals(BeatRun.Timing.CLOCK, run.timing)
    }

    // Where the animal stands is not the run's to say (since 2026-11-28): it is the tick's place as it is heard,
    // `Timetable.placeAt` (TimetableTest: a click a place inside a long note, a rest's place, "every click up to the
    // tune's end has a place") set by the view model (FluteViewModelTest).

    @Test
    fun `in a rest the note before it is the index`() {
        val run = BeatPlay(n(60, 4), s(4), n(62, 4)).play(until = 1.5)
        assertEquals(0, run.listening.index)
    }

    @Test
    fun `the run is over when the last note's sound has ended`() {
        val play = BeatPlay(n(60, 4)).sound(60, 0.0, 1.0)
        val run = play.play()
        assertTrue(run.isOver)
        val last = play.steps.last()
        assertTrue(last.done)
        assertFalse(last.silent)
        assertTrue(play.steps.dropLast(1).none { it.done })
        val endsAt = play.clicksAt(last)
        assertTrue("ended at $endsAt clicks", endsAt >= 1.0 && endsAt <= 1.0 + BeatRun.FINISH_FRAMES * BeatPlay.HOP / 1000)
    }

    @Test
    fun `two bars of nothing end it`() {
        val play = BeatPlay(*Array(12) { n(60 + it % 5, 4) })
        val run = play.play()
        assertTrue(run.isOver)
        assertTrue("its screen stands, with no line (since 2026-12-11)", run.listening.ended)
        assertNull(run.listening.often)
        val last = play.steps.last()
        assertTrue(last.done && last.silent)
        assertEquals(8.0, play.clicksAt(last), BeatPlay.HOP / 1000)
    }

    @Test
    fun `a note in the second bar keeps it going`() {
        val run = BeatPlay(*Array(12) { n(60 + it % 5, 4) }).sound(64, 6.0, 7.0).play(until = 8.0)
        assertFalse(run.isOver)
        assertFalse(run.listening.ended)
    }

    @Test
    fun `two bars after the last sound it ends`() {
        val play = BeatPlay(*Array(12) { n(60 + it % 5, 4) }).sound(60, 0.0, 1.0)
        val run = play.play()
        assertTrue(run.isOver)
        val last = play.steps.last()
        assertTrue(last.silent)
        assertEquals(9.0, play.clicksAt(last), 2 * BeatPlay.HOP / 1000)
    }

    @Test
    fun `with no click told the timing is none and it still runs`() {
        val play = BeatPlay(*quarters, measured = false)
        val run = play.play(until = 1.5)
        assertEquals(BeatRun.Timing.NONE, run.timing)
        assertEquals(1, run.listening.index)
        assertTrue(play.steps.first().listening.countIn)
    }

    // ---- Which note was heard, and when (Task 3). On time is within 250 ms at 60 a minute. ----

    /** Quarters c d e played starting [late] clicks after (before, when negative) each note's time, each for a beat. */
    private fun quartersPlayed(late: Double, measured: Boolean = true): Map<Int, StepMark> =
        BeatPlay(*quarters, measured = measured)
            .sound(60, 0 + late, 1 + late).sound(62, 1 + late, 2 + late).sound(64, 2 + late, 3 + late)
            .play().marks

    private val stars = mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY)

    @Test
    fun `each note on its click earns a star`() {
        assertEquals(stars, quartersPlayed(late = 0.0))
    }

    @Test
    fun `a fifth of a beat late is on time`() {
        assertEquals(stars, quartersPlayed(late = 0.2))
    }

    @Test
    fun `three tenths late is late, early is early`() {
        val late = BeatPlay(*quarters).sound(60, 0.0, 1.0).sound(62, 1.3, 2.0).sound(64, 2.0, 3.0).play().marks
        assertEquals(StepMark.LATE, late[1])
        assertEquals(StepMark.FIRST_TRY, late[0])
        val early = BeatPlay(*quarters).sound(60, 0.0, 0.7).sound(62, 0.7, 2.0).sound(64, 2.0, 3.0).play().marks
        assertEquals(StepMark.EARLY, early[1])
        assertEquals(StepMark.FIRST_TRY, early[0])
    }

    @Test
    fun `a whole note behind is late on every note, never another note`() {
        val marks = quartersPlayed(late = 1.0)
        assertEquals(mapOf(0 to StepMark.LATE, 1 to StepMark.LATE, 2 to StepMark.LATE), marks)
    }

    @Test
    fun `another note in a note's time`() {
        val run = BeatPlay(*quarters).sound(60, 0.0, 1.0).sound(65, 1.0, 2.0).sound(64, 2.0, 3.0).play()
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.OTHER, 2 to StepMark.FIRST_TRY), run.marks)
        assertEquals(mapOf(1 to 65), run.heardInstead)
    }

    @Test
    fun `nothing in a note's time`() {
        val play = BeatPlay(*quarters).sound(60, 0.0, 1.0).sound(64, 2.0, 3.0)
        val run = play.play()
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.NOTHING, 2 to StepMark.FIRST_TRY), run.marks)
        assertTrue(run.heardInstead.isEmpty())
        // Given one beat after its time ends (and the frames the detector needs to name a note).
        val given = play.steps.first { step -> step.given.any { it.index == 1 } }
        assertEquals(3.0, play.clicksAt(given), 0.2)
    }

    @Test
    fun `another note and then the right one is the faint star`() {
        val marks = BeatPlay(*quarters)
            .sound(60, 0.0, 1.0).sound(65, 1.0, 1.4).sound(62, 1.4, 2.0).sound(64, 2.0, 3.0)
            .play().marks
        assertEquals(StepMark.RETRY, marks[1])
    }

    @Test
    fun `a repeat held through earns the faint star`() {
        val play = BeatPlay(n(60, 4), n(60, 4)).sound(60, 0.0, 2.0)
        val run = play.play()
        assertEquals(1, play.steps.count { it.row.onset != null })
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.RETRY), run.marks)
    }

    @Test
    fun `a repeat tongued earns a star each`() {
        val marks = BeatPlay(n(60, 4), n(60, 4)).sound(60, 0.0, 0.9).sound(60, 1.0, 2.0).play().marks
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY), marks)
    }

    @Test
    fun `the tune's own note blown high is that note`() {
        val run = BeatPlay(*quarters).sound(60, 0.0, 1.0).sound(62, 1.0, 2.0, cents = 70.0).sound(64, 2.0, 3.0).play()
        // Its own note, so a star or (Task 4) the arrow for its pitch; never another note or nothing.
        assertTrue("d blown 70 cents high: ${run.marks[1]}", run.marks[1] in setOf(StepMark.FIRST_TRY, StepMark.HIGH))
        assertTrue(run.heardInstead.isEmpty())
    }

    @Test
    fun `a note from the count-in earns nothing`() {
        val play = BeatPlay(*quarters).sound(67, -2.0, -0.5).sound(60, 0.0, 1.0).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0)
        val run = play.play()
        assertEquals(stars, run.marks)
        for (step in play.steps.filter { it.given.isNotEmpty() }) assertTrue(play.clicksAt(step) >= 0.0)
    }

    @Test
    fun `the first note begun half a beat into the count-in's end is early`() {
        val marks = BeatPlay(*quarters).sound(60, -0.5, 1.0).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0).play().marks
        assertEquals(StepMark.EARLY, marks[0])
    }

    @Test
    fun `a note held from deep in the count-in is not the first note`() {
        val marks = BeatPlay(*quarters).sound(60, -2.0, 0.5).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0).play().marks
        assertEquals(StepMark.NOTHING, marks[0])
    }

    @Test
    fun `unmeasured clicks give no early and no late`() {
        assertEquals(stars, quartersPlayed(late = 0.4, measured = false))
    }

    /** Eight eighths up the scale at 200 a minute (150 ms each, the shortest notes the tracker names), each [lateMs] late, slurred. */
    private fun eighthsAt200(lateMs: Double): Map<Int, StepMark> {
        val scale = listOf(60, 62, 64, 65, 67, 69, 71, 72)
        val play = BeatPlay(*scale.map { n(it, 2) }.toTypedArray(), bpm = 200)
        val late = lateMs / 300.0
        scale.forEachIndexed { i, midi -> play.sound(midi, i * 0.5 + late, (i + 1) * 0.5 + late, tongued = false) }
        return play.play().marks
    }

    @Test
    fun `eighths at two hundred, eighty ms behind, earn their stars`() {
        assertEquals((0..7).associateWith { StepMark.FIRST_TRY }, eighthsAt200(lateMs = 80.0))
    }

    @Test
    fun `eighths at two hundred, a fifth of a second behind, are late and never another note`() {
        assertEquals((0..7).associateWith { StepMark.LATE }, eighthsAt200(lateMs = 200.0))
    }

    // ---- Length, pitch, the tongue and the lines (Task 4). Halves c d unless a test says otherwise. ----

    private val halves = arrayOf(n(60, 8), n(62, 8))

    /** The halves, c sounded from [from] to [to] (with [cents] and [fade]) and d played right. */
    private fun halvesWithC(from: Double, to: Double, cents: Double = 0.0, fade: Boolean = false): BeatPlay =
        BeatPlay(*halves).sound(60, from, to, cents = cents, fade = fade).sound(62, 2.0, 4.0)

    @Test
    fun `a half let go after a beat is too short`() {
        assertEquals(StepMark.SHORT, halvesWithC(0.0, 1.0).play().marks[0])
    }

    @Test
    fun `a half let go a quarter early is long enough`() {
        assertEquals(StepMark.FIRST_TRY, halvesWithC(0.0, 1.5).play().marks[0])
    }

    @Test
    fun `a half that came late and was held to its end is late, not short`() {
        assertEquals(StepMark.LATE, halvesWithC(0.5, 2.0).play().marks[0])
    }

    @Test
    fun `late and let go early is short`() {
        assertEquals(StepMark.SHORT, halvesWithC(0.5, 1.0).play().marks[0])
    }

    @Test
    fun `a note a beat early held its full length is early, not short`() {
        assertEquals(StepMark.EARLY, halvesWithC(-0.8, 1.0).play().marks[0])
    }

    @Test
    fun `its own note started again with no gap is the note going on`() {
        // A frame's stop and the same note again: the tracker hears a restart, the run hears one note.
        val play = BeatPlay(*halves).sound(60, 0.0, 1.0).sound(60, 1.0, 2.0).sound(62, 2.0, 4.0)
        val run = play.play()
        assertEquals(StepMark.FIRST_TRY, run.marks[0])
        assertTrue(play.steps.count { it.row.onset?.midi == 60 } >= 2)
        val given = play.steps.flatMap { it.given }.single { it.index == 0 }
        assertTrue("sounded ${given.soundedMs}", given.soundedMs!! > 1800.0)
    }

    @Test
    fun `an octave slur is one note with one time`() {
        val marks = BeatPlay(n(60, 8), n(72, 8, slurred = true)).sound(60, 0.0, 2.0).sound(72, 2.0, 4.0, tongued = false).play().marks
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), marks)
    }

    @Test
    fun `a short note that faded says so`() {
        val run = halvesWithC(0.0, 1.0, fade = true).play(until = 1.3)
        assertEquals(StepMark.SHORT, run.marks[0])
        assertTrue(run.listening.faded)
        assertEquals(TunerAdvice.OUT_OF_AIR, run.listening.advice)
        val held = halvesWithC(0.0, 1.0).play(until = 1.3)
        assertEquals(TunerAdvice.HOLD_LONGER, held.listening.advice)
    }

    @Test
    fun `a whole note at forty need not sound more than three seconds`() {
        assertEquals(StepMark.FIRST_TRY, BeatPlay(n(60, 16), bpm = 40).sound(60, 0.0, 2.1).play().marks[0])
    }

    @Test
    fun `held three quarters of a beat past its time it becomes too long`() {
        val play = BeatPlay(*halves).sound(60, 0.0, 2.9) // d not played: c sounds on through its time
        val run = play.play()
        assertEquals(StepMark.LONG, run.marks[0])
        val given = play.steps.filter { step -> step.given.any { it.index == 0 } }
        assertEquals(listOf(StepMark.LONG), given.flatMap { step -> step.given.filter { it.index == 0 }.map { it.mark } })
        assertEquals(2.75, play.clicksAt(given.single()), 0.1)
    }

    @Test
    fun `a mark given changes to too long`() {
        // A quarter c before a sixteenth d: c's time is over (its deadline) before it is too long.
        val play = BeatPlay(n(60, 4), n(62, 1), n(64, 4)).sound(60, 0.0, 1.9)
        val run = play.play()
        val given = play.steps.flatMap { step -> step.given.filter { it.index == 0 }.map { it.mark to play.clicksAt(step) } }
        assertEquals(listOf(StepMark.FIRST_TRY, StepMark.LONG), given.map { it.first })
        assertEquals(1.75, given.last().second, 0.1)
        assertEquals(StepMark.LONG, run.marks[0])
    }

    @Test
    fun `the tune's last note is never too long`() {
        assertEquals(StepMark.FIRST_TRY, BeatPlay(n(60, 8)).sound(60, 0.0, 4.0).play().marks[0])
    }

    @Test
    fun `thirty cents sharp earns the arrow`() {
        assertEquals(StepMark.HIGH, halvesWithC(0.0, 2.0, cents = 30.0).play().marks[0])
        assertEquals(StepMark.LOW, halvesWithC(0.0, 2.0, cents = -30.0).play().marks[0])
        assertEquals(StepMark.FIRST_TRY, halvesWithC(0.0, 2.0, cents = 20.0).play().marks[0])
    }

    @Test
    fun `while it sounds sharp the arrow shows live`() {
        assertEquals(Pitch.HIGH, halvesWithC(0.0, 2.0, cents = 30.0).play(until = 1.0).listening.pitch)
    }

    @Test
    fun `a slurred note tongued earns the scissors`() {
        val slurred = arrayOf(n(60, 8), n(62, 8, slurred = true))
        assertEquals(StepMark.TONGUED, BeatPlay(*slurred).sound(60, 0.0, 2.0).sound(62, 2.0, 4.0, tongued = true).play().marks[1])
        assertEquals(StepMark.FIRST_TRY, BeatPlay(*slurred).sound(60, 0.0, 2.0).sound(62, 2.0, 4.0, tongued = false).play().marks[1])
    }

    /**
     * No scissors after nothing, also where the notes before are heard as one (the review of 2026-11-28): an octave
     * slur's mark stands at its first note, and the rule looked at the step before, which never has one.
     */
    @Test
    fun `no scissors after an octave slur that was not heard`() {
        val tune = arrayOf(n(60, 8), n(72, 8, slurred = true), n(74, 8, slurred = true))
        assertEquals(mapOf(0 to StepMark.NOTHING, 2 to StepMark.FIRST_TRY), BeatPlay(*tune).sound(74, 4.0, 6.0).play().marks)
        val heard = BeatPlay(*tune).sound(60, 0.0, 2.0).sound(72, 2.0, 4.0, tongued = false).sound(74, 4.0, 6.0).play().marks
        assertEquals("after the slur heard, a tongued note is still told", mapOf(0 to StepMark.FIRST_TRY, 2 to StepMark.TONGUED), heard)
    }

    @Test
    fun `short beats late beats the arrow`() {
        assertEquals(StepMark.LATE, halvesWithC(0.5, 2.0, cents = 30.0).play().marks[0])
        assertEquals(StepMark.SHORT, halvesWithC(0.5, 1.0).play().marks[0])
    }

    /** Quarters up from c, [count] of them, each played on its click for a beat but those in [late], 0.3 late. */
    private fun quartersUp(count: Int, late: Set<Int> = emptySet(), skip: Set<Int> = emptySet()): BeatPlay {
        val scale = listOf(60, 62, 64, 65, 67, 69, 71, 72, 74)
        val play = BeatPlay(*(0 until count).map { n(scale[it], 4) }.toTypedArray())
        for (i in 0 until count) if (i !in skip) play.sound(scale[i], i + if (i in late) 0.3 else 0.0, i + 0.8)
        return play
    }

    @Test
    fun `the line stays through stars until the next remark`() {
        val run = quartersUp(4, late = setOf(1)).play(until = 3.4)
        assertEquals(StepMark.FIRST_TRY, run.marks[2])
        assertEquals(StepMark.LATE, run.listening.remark)
        assertEquals(TunerAdvice.SOONER, run.listening.advice)
    }

    @Test
    fun `and goes after four beats`() {
        val play = quartersUp(8, late = setOf(1))
        assertEquals(StepMark.LATE, play.play(until = 5.5).listening.remark)
        assertEquals(null, play.play(until = 6.0).listening.remark)
    }

    @Test
    fun `another note sets the wrong note for the fingering`() {
        val play = BeatPlay(*(0 until 8).map { n(listOf(60, 62, 64, 65, 67, 69, 71, 72)[it], 4) }.toTypedArray())
            .sound(60, 0.0, 0.8).sound(65, 1.0, 1.8).sound(64, 2.0, 2.8).sound(65, 3.0, 3.8).sound(67, 4.0, 4.8)
            .sound(69, 5.0, 5.8).sound(71, 6.0, 6.8).sound(72, 7.0, 7.8)
        val during = play.play(until = 3.5).listening
        assertEquals(WrongNote(1, 65), during.wrong)
        assertEquals(TunerAdvice.CHECK_FINGERS, during.advice)
        assertEquals(null, play.play(until = 7.5).listening.wrong)
    }

    @Test
    fun `a third of the notes late and at least three speaks`() {
        assertEquals(Often.LATE, quartersUp(9, late = setOf(1, 4, 7)).play().listening.often)
        assertEquals(null, quartersUp(9, late = setOf(1, 4)).play().listening.often)
    }

    @Test
    fun `missed comes before late`() {
        val run = quartersUp(9, late = setOf(0, 3, 6), skip = setOf(1, 4, 7)).play()
        assertEquals(3, run.marks.values.count { it == StepMark.NOTHING })
        assertEquals(Often.MISSED, run.listening.often)
        assertTrue(run.listening.ended)
    }

    @Test
    fun `a run that ended in silence or was stopped has no line`() {
        // Three notes late, then nothing for two bars long before the tune's end.
        val silentPlay = BeatPlay(*Array(16) { n(60 + it % 5, 4) })
        for (i in 0..2) silentPlay.sound(60 + i, i + 0.3, i + 0.8)
        val silent = silentPlay.play()
        assertTrue(silent.isOver && silentPlay.steps.last().silent)
        assertEquals(null, silent.listening.often)
        val stopped = quartersUp(9, late = setOf(0, 1, 2, 3)).play(until = 5.0)
        assertFalse(stopped.isOver)
        assertEquals(null, stopped.listening.often)
    }

    // ---- The click in the microphone, and the run that expects it (Task 5) ----

    @Test
    fun `the count-in's clicks set the time by their sound`() {
        // No clock; the clicks are heard 180 ms after they are due, and the child plays on what they hear.
        val late = 0.18
        val onTheTick = BeatPlay(*quarters, measured = false, found = 180.0)
            .sound(60, late, 1 + late).sound(62, 1 + late, 2 + late).sound(64, 2 + late, 3 + late).play()
        assertEquals(BeatRun.Timing.SOUND, onTheTick.timing)
        assertEquals(stars, onTheTick.marks)
        // The time marks are on: a note 0.3 of a beat after its heard click is late.
        val behind = BeatPlay(*quarters, measured = false, found = 180.0)
            .sound(60, late, 1 + late).sound(62, 1.3 + late, 2 + late).sound(64, 2 + late, 3 + late).play()
        assertEquals(StepMark.LATE, behind.marks[1])
    }

    @Test
    fun `the clocks outrank the sound`() {
        // The final review of 2026-11-27 and that day's phone runs: the room's sounds a click apart set the beat 40 to 250 ms
        // off while the clocks agreed within 20 ms. Here the clocks say the clicks are heard when due; sounds are found 400
        // ms later: the clocks set the beat.
        val run = BeatPlay(*quarters, found = 400.0).sound(60, 0.0, 1.0).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0).play()
        assertEquals(BeatRun.Timing.CLOCK, run.timing)
        assertEquals(0.0, run.anchorMs!!, 1e-6)
        assertEquals(stars, run.marks)
    }

    // ---- Where the tick is heard, with the clocks (2026-12-02) ----

    // The clocks say when a click sounds; the microphone hears it a steady time after that, the phone's own (the phone the
    // app is tested on: 68 to 71 ms, a click to a millisecond, over days). A child playing on the tick was that late.
    // The count-in measures it: here the clicks are heard 100 ms after the clocks' time and the child plays on them.
    @Test
    fun `the tick heard a steady time after the clocks' is where the beat is`() {
        val late = 0.1
        val onTheTick = BeatPlay(*quarters, found = 100.0)
            .sound(60, late, 1 + late).sound(62, 1 + late, 2 + late).sound(64, 2 + late, 3 + late).play()
        assertEquals("the clocks still give the beat", BeatRun.Timing.CLOCK, onTheTick.timing)
        assertEquals(100.0, onTheTick.tickLagMs!!, 1e-6)
        assertEquals(100.0, onTheTick.anchorMs!!, 1e-6)
        assertEquals(stars, onTheTick.marks)
        // A note is early or late by where the tick is heard: 0.2 of a beat after it is on time, 0.3 by the clocks alone.
        val behind = { play: BeatPlay -> play.sound(60, late, 1 + late).sound(62, 1.2 + late, 2 + late).sound(64, 2 + late, 3 + late).play() }
        assertEquals(stars, behind(BeatPlay(*quarters, found = 100.0)).marks)
        assertEquals("the same playing with nothing heard of the tick", StepMark.LATE, behind(BeatPlay(*quarters)).marks[1])
    }

    @Test
    fun `two clicks heard alike are not yet a measure`() {
        val run = BeatPlay(*quarters, finds = listOf(100.0, 1100.0)).play(until = 1.0)
        assertNull(run.tickLagMs)
        assertEquals(0.0, run.anchorMs!!, 1e-6)
    }

    @Test
    fun `sharp sounds at no steady time after the clicks measure nothing`() {
        val run = BeatPlay(*quarters, finds = listOf(30.0, 1100.0, 2060.0, 3140.0)).play(until = 1.0)
        assertNull(run.tickLagMs)
        assertEquals(0.0, run.anchorMs!!, 1e-6)
    }

    @Test
    fun `strays among the clicks do not spoil the measure`() {
        val run = BeatPlay(*quarters, finds = listOf(100.0, 640.0, 1101.0, 1500.0, 2099.0, 2777.0, 3100.0)).play(until = 1.0)
        assertEquals(100.0, run.tickLagMs!!, 1.0)
    }

    @Test
    fun `a click found twice counts once`() {
        // Two clicks, one of them found again a few ms on: still two clicks, not three.
        assertNull(BeatPlay(*quarters, finds = listOf(100.0, 1100.0, 1103.0)).play(until = 1.0).tickLagMs)
    }

    @Test
    fun `sounds further after the clicks than a phone is late are not the tick`() {
        assertNull(BeatPlay(*quarters, found = 400.0).play(until = 1.0).tickLagMs)
    }

    @Test
    fun `with the bell off nothing found is the tick`() {
        val run = BeatPlay(*quarters, found = 100.0).play(until = 1.0) { it.copy(tickHeard = false) }
        assertNull(run.tickLagMs)
        assertEquals(0.0, run.anchorMs!!, 1e-6)
    }

    @Test
    fun `the measure can be turned off, a rule like the others`() {
        val run = BeatPlay(*quarters, found = 100.0).play(until = 1.0) { it.copy(run = it.run.with("tickLagClicks", 0.0)) }
        assertNull(run.tickLagMs)
        assertEquals(0.0, run.anchorMs!!, 1e-6)
    }

    // The count-in's first click sounds while the microphone opens and is never in its sound (every recorded run): a
    // count-in of four has three clicks to measure by, one of three has two, and one sharp sound of the room can hide a
    // click (of the 14 recorded runs with the tick on, the count-in alone measured in four). So a run starts from what an
    // earlier run on this phone measured, and measures by every click it hears, for the next.
    @Test
    fun `a run takes what an earlier run measured once its count-in hears the tick there`() {
        // Two of the count-in's clicks, found where the earlier run heard them: not a measure of their own (that takes
        // three), but the tick is heard, and there.
        val late = 0.1
        val run = BeatPlay(*quarters, finds = listOf(1099.0, 2101.0))
            .sound(60, late, 1 + late).sound(62, 1 + late, 2 + late).sound(64, 2 + late, 3 + late).play { it.copy(tickLagMs = 100.0) }
        assertEquals(100.0, run.tickLagMs!!, 1.5)
        assertEquals(100.0, run.anchorMs!!, 1.5)
        assertEquals(stars, run.marks)
    }

    // Two recorded runs had the tick on and none of it in their sound (the phone's volume at nothing, or headphones): the
    // player went by the screen, on the clocks' beat, and an earlier run's measure would have made half their stars early.
    @Test
    fun `what an earlier run measured is not the beat where this run's count-in does not hear the tick there`() {
        val unheard = BeatPlay(*quarters, finds = emptyList()).sound(60, 0.0, 1.0).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0)
            .play { it.copy(tickLagMs = 100.0) }
        assertNull(unheard.tickLagMs)
        assertEquals(0.0, unheard.anchorMs!!, 1e-6)
        assertEquals(stars, unheard.marks)
        assertNull("one click there may be the room's", BeatPlay(*quarters, finds = listOf(1100.0)).play(until = 1.0) { it.copy(tickLagMs = 100.0) }.tickLagMs)
        assertNull("two clicks elsewhere are not the tick", BeatPlay(*quarters, finds = listOf(1130.0, 2130.0)).play(until = 1.0) { it.copy(tickLagMs = 100.0) }.tickLagMs)
    }

    @Test
    fun `the count-in's own measure outranks an earlier run's`() {
        val run = BeatPlay(*quarters, found = 100.0).play(until = 1.0) { it.copy(tickLagMs = 60.0) }
        assertEquals(100.0, run.tickLagMs!!, 1e-6)
    }

    @Test
    fun `with the bell off an earlier run's measure is not the beat`() {
        val run = BeatPlay(*quarters).play(until = 1.0) { it.copy(tickLagMs = 100.0, tickHeard = false) }
        assertNull(run.tickLagMs)
        assertEquals(0.0, run.anchorMs!!, 1e-6)
    }

    @Test
    fun `a run measures by every click it hears, for the next run`() {
        // A bar of three counts in; its first click is not in the sound, so the count-in hears two: no measure for this
        // run. Two more are heard in the tune's first bar: four clicks alike, a measure for the next.
        val bars = arrayOf(n(60, 4), n(62, 4), n(64, 4), n(60, 4), n(62, 4), n(64, 4))
        val run = BeatPlay(*bars, time = TimeSignature.THREE_FOUR, finds = listOf(1100.0, 2100.0, 3100.0, 4100.0)).play()
        assertNull("the count-in heard two clicks", run.tickLagMs)
        assertEquals(0.0, run.anchorMs!!, 1e-6)
        assertEquals(100.0, run.heardLagMs!!, 1e-6)
    }

    @Test
    fun `sharp sounds all through a run are no measure for the next`() {
        val strays = listOf(140.0, 1020.0, 1630.0, 2075.0, 2410.0, 3111.0, 3980.0, 4460.0, 5033.0, 5790.0, 6151.0)
        assertNull(BeatPlay(*Array(8) { n(60 + it % 5, 4) }, finds = strays).sound(60, 0.0, 7.5).play().heardLagMs)
    }

    @Test
    fun `with the measure turned off a run measures nothing for the next either`() {
        val run = BeatPlay(*quarters, found = 100.0).play { it.copy(run = it.run.with("tickLagClicks", 0.0)) }
        assertNull(run.heardLagMs)
    }

    // ---- Short notes: the finer frames (2026-12-02) ----

    // A note is named after three frames in a row agree, and a frame reads 43 ms on its own: a sixteenth at 120 a minute,
    // 125 ms, holds two whole ones. Of all tunes' notes under 175 ms two in three went unheard (2026-12-01). The engine
    // reads each hop a second time, four frames to it, and a second listening runs on those beside the first: it speaks
    // only for a note the first would mark "nothing heard".

    /** Four sixteenths at 60 a minute (each 250 ms of the beat), each played for 80 ms from its time: two frames at the most. */
    private val sixteenths = arrayOf(n(60, 1), n(62, 1), n(64, 1), n(65, 1))
    private fun shortPlayed(play: BeatPlay) = play.sound(60, 0.0, 0.08).sound(62, 0.25, 0.33).sound(64, 0.5, 0.58).sound(65, 0.75, 0.83)

    @Test
    fun `notes too short for three frames are heard by the finer frames`() {
        val fourStars = (0..3).associateWith { StepMark.FIRST_TRY }
        assertEquals(fourStars, shortPlayed(BeatPlay(*sixteenths, finer = true)).play().marks)
        // Without them, as before: none is heard.
        assertEquals((0..3).associateWith { StepMark.NOTHING }, shortPlayed(BeatPlay(*sixteenths)).play().marks)
    }

    @Test
    fun `the finer frames give no star to a short note nobody played, nor to a wrong one`() {
        val run = BeatPlay(*sixteenths, finer = true).sound(60, 0.0, 0.08).sound(63, 0.25, 0.33).sound(65, 0.75, 0.83).play()
        assertEquals(StepMark.FIRST_TRY, run.marks[0])
        assertEquals("a wrong note there: not credited, and no other note is made of it", StepMark.NOTHING, run.marks[1])
        assertEquals("nobody played it", StepMark.NOTHING, run.marks[2])
        assertEquals(StepMark.FIRST_TRY, run.marks[3])
        assertTrue(run.heardInstead.isEmpty())
    }

    @Test
    fun `a note the first listening hears keeps its mark, whatever the finer frames make of it`() {
        // Quarters, the second a tone off: another note by the first listening, and it stays so.
        val run = BeatPlay(*quarters, finer = true).sound(60, 0.0, 0.9).sound(64, 1.0, 1.9).sound(64, 2.0, 2.9).play()
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.OTHER, 2 to StepMark.FIRST_TRY), run.marks)
        // And the same playing gets the same marks with the finer frames as without them.
        val late = { play: BeatPlay -> play.sound(60, 0.0, 0.9).sound(62, 1.3, 1.9).sound(64, 2.0, 2.9).play().marks }
        assertEquals(late(BeatPlay(*quarters)), late(BeatPlay(*quarters, finer = true)))
    }

    // The knock-on (Bolero, Mehki snežek): a short note between two of one pitch. The first listening never hears the
    // short one, takes the note after it for the first going on, and marks the first too long and the other two nothing
    // heard. The finer frames hear all three; the first is then not too long either.
    @Test
    fun `a short note between two of one pitch is heard, and the notes round it keep their stars`() {
        val tune = arrayOf(n(60, 4), n(62, 1), n(60, 4))
        // Slurred: no tongue's silence either side of the short note, the sound goes on through it.
        val played = { play: BeatPlay ->
            play.sound(60, 0.0, 1.0).sound(62, 1.0, 1.08, tongued = false).sound(60, 1.08, 2.2, tongued = false).play().marks
        }
        assertEquals(mapOf(0 to StepMark.LONG, 1 to StepMark.NOTHING, 2 to StepMark.NOTHING), played(BeatPlay(*tune)))
        assertEquals((0..2).associateWith { StepMark.FIRST_TRY }, played(BeatPlay(*tune, finer = true)))
    }

    @Test
    fun `a note really held too long is too long with the finer frames too`() {
        val run = BeatPlay(*quarters, finer = true).sound(60, 0.0, 1.9).sound(64, 2.0, 2.9).play()
        assertEquals(StepMark.LONG, run.marks[0])
    }

    @Test
    fun `the finer listening can be turned off, a rule like the others`() {
        val run = shortPlayed(BeatPlay(*sixteenths, finer = true)).play { it.copy(run = it.run.with("fineLock", 0.0)) }
        assertEquals((0..3).associateWith { StepMark.NOTHING }, run.marks)
    }

    @Test
    fun `one stray find sets nothing`() {
        assertEquals(BeatRun.Timing.CLOCK, BeatPlay(*quarters, finds = listOf(1234.0)).play(until = 1.0).timing)
        assertEquals(BeatRun.Timing.NONE, BeatPlay(*quarters, measured = false, finds = listOf(1234.0)).play(until = 1.0).timing)
    }

    @Test
    fun `a click found twice is one click`() {
        // One click's burst and the attack after it, found 20 ms apart in two frames in a row (one ends at 213.3 ms): one
        // click, which sets nothing on its own.
        assertEquals(BeatRun.Timing.NONE, BeatPlay(*quarters, measured = false, finds = listOf(205.0, 225.0)).play(until = 1.0).timing)
    }

    @Test
    fun `a note played into the count-in does not hide its clicks from the clocks`() {
        assertEquals(BeatRun.Timing.CLOCK, BeatPlay(*quarters).sound(79, -3.5, -0.5).play(until = 0.5).timing)
    }

    @Test
    fun `an output delay past half a click is numbered by the clicks it follows`() {
        // 200 a minute, a click 300 ms; no clock, the clicks heard 250 ms after they are due, the child on them.
        val scale = listOf(60, 62, 64, 65)
        val play = BeatPlay(*scale.map { n(it, 4) }.toTypedArray(), bpm = 200, measured = false, found = 250.0)
        val late = 250.0 / 300
        scale.forEachIndexed { i, midi -> play.sound(midi, i + late, i + 0.8 + late) }
        val run = play.play()
        assertEquals(BeatRun.Timing.SOUND, run.timing)
        assertEquals((0..3).associateWith { StepMark.FIRST_TRY }, run.marks)
    }

    @Test
    fun `a step says where a note heard on it began`() {
        val play = BeatPlay(*quarters).sound(60, 0.0, 0.8).sound(62, 1.0, 1.8).sound(64, 2.3, 2.8)
        play.play()
        val began = play.steps.mapNotNull { it.began }
        assertEquals(3, began.size)
        for ((ms, at) in began.zip(listOf(0.0, 1.0, 2.3))) assertEquals(play.timetable.msAt(at), ms, BeatPlay.HOP / 2)
    }

    @Test
    fun `a rest is never marked and takes no note`() {
        val run = BeatPlay(n(60, 4), s(4), n(64, 4)).sound(60, 0.0, 1.0).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0).play()
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY), run.marks)
        assertTrue(run.heardInstead.isEmpty())
    }


    // ---- The final review of 2026-11-27: where the phone, not the playing, decided ----

    @Test
    fun `with the tick off two sharp sounds a click apart are not the beat`() {
        val play = BeatPlay(*quarters, finds = listOf(1300.0, 2300.0)).sound(60, 0.0, 1.0).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0)
        val run = play.play { it.copy(tickHeard = false) }
        assertEquals(BeatRun.Timing.CLOCK, run.timing)
        assertEquals(stars, run.marks)
    }

    @Test
    fun `sounds a click apart far off the clocks' beat are not the beat`() {
        // The tick on and not heard by the phone (the volume at nothing): two sharp sounds of the room a click apart.
        val play = BeatPlay(*quarters, finds = listOf(1300.0, 2300.0)).sound(60, 0.0, 1.0).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0)
        val run = play.play { it.copy(tickHeard = true) }
        assertEquals(BeatRun.Timing.CLOCK, run.timing)
        assertEquals(stars, run.marks)
    }

    @Test
    fun `with clocks the clicks found and the strays change nothing`() {
        val play = BeatPlay(*quarters, finds = listOf(300.0, 1300.0, 2000.0, 3000.0), clockMs = { it * 1000.0 })
            .sound(60, 0.0, 1.0).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0)
        val run = play.play { it.copy(tickHeard = true) }
        assertEquals(BeatRun.Timing.CLOCK, run.timing)
        assertEquals(0.0, run.anchorMs!!, 1.0)
        assertEquals(stars, run.marks)
    }

    @Test
    fun `with no clocks a click found is the one told before it`() {
        // The microphone opened 81 ms after click 0 was heard: click k is heard at k s - 81 ms, told 120 ms before that.
        val play = BeatPlay(*quarters, measured = false, finds = listOf(919.0, 1919.0, 2919.0, 3919.0), toldMs = { it * 1000.0 - 201 })
            .sound(60, -0.081, 0.919).sound(62, 0.919, 1.919).sound(64, 1.919, 2.919)
        val run = play.play()
        assertEquals(BeatRun.Timing.SOUND, run.timing)
        assertEquals(-81.0, run.anchorMs!!, 1.0)
        assertEquals(stars, run.marks)
    }

    @Test
    fun `a written rest of two bars does not end the run`() {
        val play = BeatPlay(n(60, 4), n(62, 4), n(64, 4), n(65, 4), s(32), n(67, 4), n(69, 4))
            .sound(60, 0.0, 0.9).sound(62, 1.0, 1.9).sound(64, 2.0, 2.9).sound(65, 3.0, 3.9).sound(67, 12.0, 12.9).sound(69, 13.0, 13.9)
        val run = play.play()
        assertEquals(listOf(0, 1, 2, 3, 5, 6).associateWith { StepMark.FIRST_TRY }, run.marks)
        assertFalse("not ended by silence", play.steps.any { it.silent })
    }

    @Test
    fun `a tune that opens with two bars of rest waits for its first note`() {
        val play = BeatPlay(s(32), n(60, 4), n(62, 4)).sound(60, 8.0, 8.9).sound(62, 9.0, 9.9)
        val run = play.play()
        assertEquals(mapOf(1 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY), run.marks)
    }

    @Test
    fun `two bars of nothing in the notes' time still end the run`() {
        val play = BeatPlay(*Array(12) { n(60, 4) })
        play.play()
        assertTrue(play.steps.single { it.done }.silent)
    }

    @Test
    fun `the first note tooted in the count-in is not the first note`() {
        for (at in listOf(-0.9, -0.6, -0.3)) {
            val play = BeatPlay(*quarters).sound(60, at, at + 0.25).sound(60, 0.0, 1.0).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0)
            val run = play.play()
            assertEquals("tooted at $at", stars, run.marks)
            assertTrue("tooted at $at: no mark in the count-in", play.steps.filter { play.clicksAt(it) < 0.0 }.all { it.given.isEmpty() })
        }
    }

    @Test
    fun `the first note begun early and held is early`() {
        val run = BeatPlay(*quarters).sound(60, -0.5, 0.9).sound(62, 1.0, 1.9).sound(64, 2.0, 2.9).play()
        assertEquals(StepMark.EARLY, run.marks[0])
    }

    @Test
    fun `a note matched early waits for its own time, and the right note on time wins`() {
        // The user's word on the final review: "Wait for its own time".
        for (late in listOf(0.0, 0.05, 0.1)) {
            val run = BeatPlay(*quarters).sound(60, 0.0, 0.9).sound(64, 1.0 + late, 1.9).sound(64, 2.0 + late, 2.9).play()
            assertEquals("$late of a beat late", mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.OTHER, 2 to StepMark.FIRST_TRY), run.marks)
            assertEquals("$late of a beat late", mapOf(1 to 64), run.heardInstead)
        }
    }

    @Test
    fun `a note played early with no better one in its time stays early`() {
        val run = BeatPlay(*quarters).sound(60, 0.0, 0.9).sound(62, 0.5, 1.4).sound(64, 2.0, 2.9).play()
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.EARLY, 2 to StepMark.FIRST_TRY), run.marks)
    }

    @Test
    fun `the ended screen shows no note heard`() {
        // Three of nine late, then the last note held four beats past the tune's end: the line about lateness stands alone.
        val scale = listOf(60, 62, 64, 65, 67, 69, 71, 72, 74)
        val play = BeatPlay(*scale.map { n(it, 4) }.toTypedArray())
        for (i in 0 until 8) play.sound(scale[i], i + (if (i in setOf(1, 4, 7)) 0.3 else 0.0), i + 0.8)
        play.sound(74, 8.0, 13.0)
        val run = play.play()
        assertEquals(Often.LATE, run.listening.often)
        assertNull(run.listening.heardNow)
        assertNull(run.listening.pitch)
    }

    @Test
    fun `one wild clock measure moves nothing`() {
        val run = BeatPlay(*quarters, clockMs = { if (it == 5) it * 1000.0 + 400 else it * 1000.0 })
            .sound(60, 0.0, 1.0).sound(62, 1.0, 2.0).sound(64, 2.0, 3.0).play()
        assertEquals(stars, run.marks)
    }

    // ---- What the old run's tests pinned and the beat run holds too (moved here in Task 12, 2026-11-27) ----

    @Test
    fun `sound that never becomes a note asks to come closer, reported once with its mean level`() {
        val tune = listOf(n(60, 4))
        val run = BeatRun(BeatRun.Setup(tune, Timetable.of(tune, Pulse(60))))
        val noise = PitchFrame(null, 0.0, level = 0.3f)
        val steps = List(HearingTracker.UNCLEAR_FRAMES) { run.onFrame(noise) }
        assertTrue(steps.dropLast(1).all { it.hearingMean == null })
        assertEquals(0.3, steps.last().hearingMean!!, 1e-6)
        assertEquals(Hearing.QUIET_UNCLEAR, run.listening.hearing)
        assertEquals(TunerAdvice.COME_CLOSER, run.listening.advice)
        assertNull("unchanged: not reported again", run.onFrame(noise).hearingMean)
    }

    @Test
    fun `the room's floor carries from one run to the next`() {
        val tune = listOf(n(60, 4))
        val timetable = Timetable.of(tune, Pulse(60))
        val first = BeatRun(BeatRun.Setup(tune, timetable))
        first.onFrame(PitchFrame(null, 0.0, level = 0.2f))
        assertEquals(0.2f, first.floor)
        assertEquals(0.2f, BeatRun(BeatRun.Setup(tune, timetable, floor = first.floor)).floor)
    }

    /**
     * A clear note far too faint to be the flute at the phone (the child across the room, or the room itself) is not heard,
     * so it can be no other note, and the screen does not stay silent about it: no note heard, and after about a second
     * "Come closer to the phone". The phone of before 2026-11-10, with no floor, judged it.
     */
    @Test
    fun `a clear note too faint for the phone is not judged and asks to come closer`() {
        val faint = BeatPlay(*quarters).sound(64, 0.0, 2.0, level = 0.36f)
        val during = faint.play(until = 1.5).listening
        assertEquals(TunerAdvice.COME_CLOSER, during.advice)
        assertNull(during.wrong)
        assertNull(during.heardNow)
        val run = faint.play(until = 2.5)
        assertEquals(mapOf(0 to StepMark.NOTHING), run.marks)
        assertTrue(run.heardInstead.isEmpty())
        val before = BeatPlay(*quarters).sound(64, 0.0, 2.0, level = 0.36f).play(until = 2.5) { it.copy(rules = NoteOnsetTracker.Rules(minLevel = 0f)) }
        assertEquals("without the floor it is heard, another note", mapOf(0 to 64), before.heardInstead)
    }

    @Test
    fun `a note that fades under the phone's floor is not held on`() {
        val run = BeatPlay(*halves).sound(60, 0.0, 0.5).sound(60, 0.5, 2.0, level = 0.4f, tongued = false).sound(62, 2.0, 4.0).play()
        assertEquals(StepMark.SHORT, run.marks[0])
    }

    @Test
    fun `a note a semitone above the written one but far from it is another note`() {
        val run = BeatPlay(*quarters).sound(60, 0.0, 1.0).sound(63, 1.0, 2.0).sound(64, 2.0, 3.0).play()
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.OTHER, 2 to StepMark.FIRST_TRY), run.marks)
        assertEquals(mapOf(1 to 63), run.heardInstead)
    }

    @Test
    fun `a note just under the written one is another note, never too low`() {
        // d 55 cents flat: the tracker's nearest semitone is c sharp, and a note under the written one has no band.
        val run = BeatPlay(*quarters).sound(60, 0.0, 1.0).sound(62, 1.0, 2.0, cents = -55.0).sound(64, 2.0, 3.0).play()
        assertEquals(StepMark.OTHER, run.marks[1])
        assertEquals(mapOf(1 to 61), run.heardInstead)
    }

    @Test
    fun `a note blown high in another octave is the written note, with the down arrow`() {
        // c³ 45 cents flat is b² 55 cents high: the letter counts in any octave, and so does the band above it.
        val run = BeatPlay(n(71, 8), n(67, 8)).sound(84, 0.0, 2.0, cents = -45.0).sound(67, 2.0, 4.0).play()
        assertEquals(StepMark.HIGH, run.marks[0])
        assertTrue(run.heardInstead.isEmpty())
    }

    @Test
    fun `a note blown sixty cents high shows the written note and earns the down arrow`() {
        // The tracker's nearest semitone is c², a semitone over the b written: the bubble is the b's, the line the tuner's.
        val play = BeatPlay(n(71, 8), n(69, 8)).sound(71, 0.0, 2.0, cents = 60.0).sound(69, 2.0, 4.0)
        val during = play.play(until = 1.0).listening
        assertEquals(71, during.heardNow)
        assertEquals(Pitch.HIGH, during.pitch)
        assertEquals(TunerAdvice.TOO_HIGH, during.advice)
        assertEquals(StepMark.HIGH, play.play().marks[0])
    }

    @Test
    fun `a note blown high after a note of the letter it sounds as is its own note`() {
        // c, then b blown 60 cents high, which the tracker names c: the b's own note, its bubble the b.
        val play = BeatPlay(n(72, 4), n(71, 8)).sound(72, 0.0, 1.0).sound(71, 1.0, 3.0, cents = 60.0)
        assertEquals(71, play.play(until = 2.0).listening.heardNow)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.HIGH), play.play().marks)
    }

    @Test
    fun `a note blown high before the note written a semitone up does not swallow it`() {
        // The band's one exception: c² 27 cents flat is b¹ 73 cents high, and the c written next is what was played.
        val run = BeatPlay(n(71, 4), n(72, 4)).sound(71, 0.0, 1.0).sound(72, 1.0, 2.0, cents = -27.0, tongued = false).play()
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.LOW), run.marks)
        assertTrue(run.heardInstead.isEmpty())
    }

    @Test
    fun `an octave pop or a restart in a note blown high is that note going on, before the note a semitone up too`() {
        val pop = BeatPlay(n(71, 8), n(72, 4))
            .sound(71, 0.0, 1.0, cents = 60.0).sound(83, 1.0, 1.3, cents = 60.0, tongued = false).sound(71, 1.3, 2.0, cents = 60.0, tongued = false)
            .sound(72, 2.0, 3.0)
        val popped = pop.play()
        assertTrue("the pop was heard as a note", pop.steps.any { it.row.onset?.midi == 84 })
        assertEquals(mapOf(0 to StepMark.HIGH, 1 to StepMark.FIRST_TRY), popped.marks)
        val restart = BeatPlay(n(71, 8), n(72, 4)).sound(71, 0.0, 1.0, cents = 60.0).sound(71, 1.0, 2.0, cents = 60.0).sound(72, 2.0, 3.0)
        val restarted = restart.play()
        assertTrue("the stop started the note again", restart.steps.count { it.row.onset != null } >= 3)
        assertEquals(mapOf(0 to StepMark.HIGH, 1 to StepMark.FIRST_TRY), restarted.marks)
    }

    @Test
    fun `the tail of a note off its pitch, started again, is not the note written a semitone away`() {
        // b blown high held into the time of the c over it, and c a little flat into the time of the b under it, each with
        // a stop: the note going on, which never takes the next note; a real c after a gap is the c.
        val high = BeatPlay(n(71, 4), n(72, 4), n(69, 4))
            .sound(71, 0.0, 1.2, cents = 60.0).sound(71, 1.2, 1.5, cents = 60.0).sound(72, 1.7, 2.0).sound(69, 2.0, 3.0).play()
        assertEquals(mapOf(0 to StepMark.HIGH, 1 to StepMark.LATE, 2 to StepMark.FIRST_TRY), high.marks)
        val flat = BeatPlay(n(72, 4), n(71, 4), n(69, 4))
            .sound(72, 0.0, 1.2, cents = -35.0).sound(72, 1.2, 1.5, cents = -35.0).sound(69, 2.0, 3.0).play()
        assertEquals(mapOf(0 to StepMark.LOW, 1 to StepMark.NOTHING, 2 to StepMark.FIRST_TRY), flat.marks)
    }

    @Test
    fun `an octave pop inside a note is that note going on`() {
        val play = BeatPlay(*halves).sound(60, 0.0, 1.0).sound(72, 1.0, 1.3, tongued = false).sound(60, 1.3, 2.0, tongued = false).sound(62, 2.0, 4.0)
        val run = play.play()
        assertTrue("the pop was heard as a note", play.steps.any { it.row.onset?.midi == 72 })
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY), run.marks)
        assertTrue(run.heardInstead.isEmpty())
    }

    @Test
    fun `a long note sagging into the next letter is still that note`() {
        // The tracker's drift: past halfway to c sharp for SWITCH_FRAMES moves the sounding note with no onset.
        val play = BeatPlay(n(60, 16), n(62, 4)).sound(60, 0.0, 0.3).sound(60, 0.3, 3.9, cents = 60.0, tongued = false).sound(62, 4.0, 5.0)
        val run = play.play()
        assertTrue("the drift happened", play.steps.any { it.row.sounding == 61 })
        assertEquals(mapOf(0 to StepMark.HIGH, 1 to StepMark.FIRST_TRY), run.marks)
    }

    @Test
    fun `held too long, the hand says more than the arrow`() {
        assertEquals(StepMark.LONG, BeatPlay(*halves).sound(60, 0.0, 2.9, cents = 40.0).play().marks[0])
    }

    // Black notes (2026-11-16): the rules judge by semitone.

    @Test
    fun `a written f sharp is right when f sharp is heard, and f played for it is another note`() {
        assertEquals(StepMark.FIRST_TRY, BeatPlay(n(66, 8)).sound(66, 0.0, 2.0).play().marks[0])
        for (cents in listOf(0.0, 40.0)) {
            val play = BeatPlay(n(66, 8), n(64, 8)).sound(65, 0.0, 2.0, cents = cents).sound(64, 2.0, 4.0)
            val during = play.play(until = 3.5).listening
            assertEquals("F at $cents cents", WrongNote(0, 65), during.wrong)
            assertEquals("F at $cents cents", TunerAdvice.CHECK_FINGERS, during.advice)
            val run = play.play()
            assertEquals("F at $cents cents", StepMark.OTHER, run.marks[0])
            assertEquals("F at $cents cents", 65, run.heardInstead[0])
        }
    }

    @Test
    fun `a known limit, a forgotten sharp on a flute sixty cents sharp reads as f sharp played low`() {
        // Spec section 6 of 2026-11-16: pitch alone cannot tell an F blown 60 cents sharp from an F sharp blown 40 flat.
        assertEquals(StepMark.LOW, BeatPlay(n(66, 8)).sound(65, 0.0, 2.0, cents = 60.0).play().marks[0])
    }

    @Test
    fun `an f a little sharp is an f with the down arrow, and a full f sharp for it is another note`() {
        assertEquals(StepMark.HIGH, BeatPlay(n(65, 8)).sound(65, 0.0, 2.0, cents = 40.0).play().marks[0])
        val run = BeatPlay(n(65, 8), n(64, 8)).sound(66, 0.0, 2.0).sound(64, 2.0, 4.0).play()
        assertEquals(StepMark.OTHER, run.marks[0])
        assertEquals(66, run.heardInstead[0])
    }

    // A slurred semitone on a flute off its pitch (2026-11-16): heard, and each note marked for how it sounded.

    @Test
    fun `a slurred semitone on a flute off its pitch earns both marks`() {
        for ((pair, cents, mark) in listOf(
            Triple(67 to 66, 40.0, StepMark.HIGH), // g to f sharp, forty cents sharp
            Triple(65 to 66, -35.0, StepMark.LOW), // f to f sharp, thirty-five cents flat
            Triple(72 to 71, 40.0, StepMark.HIGH), // c to b, forty cents sharp
        )) {
            val (from, to) = pair
            val run = BeatPlay(n(from, 8), n(to, 8, slurred = true))
                .sound(from, 0.0, 2.0, cents = cents).sound(to, 2.0, 4.0, cents = cents, tongued = false).play()
            assertEquals("$from to $to at $cents cents", mapOf(0 to mark, 1 to mark), run.marks)
        }
    }

    // Frames BeatPlay cannot make (a pitch the gate lets through only in part, loud sound with no pitch), fed by hand.

    /**
     * A run over [tune] at 60 a minute fed by hand, with no click told (no early or late): the count-in in silence, then
     * [frames] from about the tune's first click, then silence until it is over.
     */
    private fun byHand(vararg tune: LineItem, frames: List<PitchFrame>): BeatRun {
        val items = tune.toList()
        val run = BeatRun(BeatRun.Setup(items, Timetable.of(items, Pulse(60)), run = BeatRun.Rules(onsetLagMs = 0.0)))
        repeat(framesFor(4000.0)) { run.onFrame(silent) }
        for (frame in frames) if (!run.isOver) run.onFrame(frame)
        repeat(framesFor(12_000.0)) { if (!run.isOver) run.onFrame(silent) }
        return run
    }

    @Test
    fun `frames the tracker only holds do not move the arrow`() {
        val items = listOf(n(71, 8))
        val run = BeatRun(BeatRun.Setup(items, Timetable.of(items, Pulse(60))))
        repeat(framesFor(4000.0)) { run.onFrame(silent) }
        repeat(ListenRules.LOCK_FRAMES) { run.onFrame(pitched(71, cents = 40.0)) }
        assertEquals(Pitch.HIGH, run.listening.pitch)
        repeat(6) { run.onFrame(pitched(71, probability = 0.5)) } // under the gate: held, not shown
        assertEquals(Pitch.HIGH, run.listening.pitch)
    }

    @Test
    fun `the gate blinking inside a held note does not cut it`() {
        val c = List(10) { pitched(60) } + List(2) { pitched(60, probability = 0.5) } + List(framesFor(2000.0) - 12) { pitched(60) }
        val run = byHand(n(60, 8), n(62, 8), frames = c + List(framesFor(2000.0)) { pitched(62) })
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY), run.marks)
    }

    @Test
    fun `loud sound with no pitch after a note began is not the note's time`() {
        // Three frames of c, then air noise as loud as a note: the tracker holds the note through it, but only the frames
        // it showed are the note's, so the half is let go too early.
        val noise = PitchFrame(null, 0.0, level = 0.6f)
        val run = byHand(n(60, 8), n(62, 8), frames = List(ListenRules.LOCK_FRAMES) { pitched(60) } + List(ListenRules.HOLD_FRAMES) { noise })
        assertEquals(StepMark.SHORT, run.marks[0])
    }

    // ---- A part of the tune (stage 2 of 2026-12-15's part, plan Task 9): the run over the part's own timetable ----

    /** c d e f g a b c', two bars of quarters. */
    private val eight = arrayOf(n(60, 4), n(62, 4), n(64, 4), n(65, 4), n(67, 4), n(69, 4), n(71, 4), n(72, 4))

    @Test
    fun `a run over a part marks only its steps and ends after its last note`() {
        // e f g, from beat three: a bar and two clicks of count-in, each sound in clicks from the part's bar. The child plays
        // the tune on from the part's start: e f g, then a and b after the part.
        val play = BeatPlay(*eight, part = 2..4)
            .sound(64, 2.0, 2.85).sound(65, 3.0, 3.85).sound(67, 4.0, 4.85).sound(69, 5.0, 5.85).sound(71, 6.0, 6.85)
        assertEquals(6, play.timetable.leadIn)
        val run = play.play()
        assertEquals(mapOf(2 to StepMark.FIRST_TRY, 3 to StepMark.FIRST_TRY, 4 to StepMark.FIRST_TRY), run.marks)
        // Through the count-in it stands at the part's first note, never the tune's.
        val countIn = play.steps.filter { it.listening.countIn }
        assertTrue("most of a bar and two clicks", countIn.size > 130)
        assertTrue(countIn.all { it.listening.index == 2 })
        // It ends after g's sound, before anything of a is judged.
        assertTrue(run.isOver)
        val last = play.steps.last()
        assertTrue(last.done)
        assertFalse(last.silent)
        assertTrue(run.listening.ended)
        val endsAt = play.clicksAt(last)
        assertTrue("ended at $endsAt clicks", endsAt >= 5.0 && endsAt <= 5.0 + BeatRun.FINISH_FRAMES * BeatPlay.HOP / 1000)
        assertTrue("no frame's row names a step outside the part", play.steps.mapNotNull { it.row.slot }.all { it in 2..4 })
    }

    @Test
    fun `a run over a part counts its ended line from the part's notes`() {
        // c d e f g a b c' d' e' f' g', the part d to e' (nine notes, from beat two): three missed are a third of the part
        // (and a quarter of the tune), so the run that ends after e' says "Try a slower speed".
        val twelve = listOf(60, 62, 64, 65, 67, 69, 71, 72, 74, 76, 77, 79).map { n(it, 4) }.toTypedArray()
        val play = BeatPlay(*twelve, part = 1..9)
        for (k in listOf(1, 3, 5, 7, 8, 9)) play.sound(twelve[k].midi, k.toDouble(), k + 0.85)
        val run = play.play()
        assertEquals((1..9).associateWith { if (it in setOf(2, 4, 6)) StepMark.NOTHING else StepMark.FIRST_TRY }, run.marks)
        assertTrue(run.listening.ended)
        assertEquals(Often.MISSED, run.listening.often)
    }

    @Test
    fun `a run over a part ends after two silent bars inside the part's time`() {
        // The stage 2 gate (M2): the spec's other end of a run over a part, "or two silent bars, as today". c to g' at 60 a
        // minute, the part d to f'' (steps 1 to 10, from beat two of its bar); the child plays d and stops. Silence is counted
        // from the later of the part's first slot and the last note shown, d's end near 1.85 clicks, so two bars (8 clicks)
        // end the run near 9.85: before the part's last slot (step 10, from 10.0 to 11.0) begins, and before the frames that
        // finish a run after its last slot would.
        val twelve = listOf(60, 62, 64, 65, 67, 69, 71, 72, 74, 76, 77, 79).map { n(it, 4) }.toTypedArray()
        val play = BeatPlay(*twelve, part = 1..10).sound(62, 1.0, 1.85)
        assertEquals(1.0, play.timetable.slots.first().start, 0.0)
        assertEquals(11.0, play.timetable.slots.last().end, 0.0)
        val run = play.play()
        assertTrue(run.isOver)
        val last = play.steps.last()
        assertTrue("ended by silence", last.silent)
        assertTrue(run.listening.ended)
        val endsAt = play.clicksAt(last)
        assertTrue("ended at $endsAt clicks, two bars after d's end", endsAt > 9.8 && endsAt < 10.0)
        // A silent end has no line, and only the part's begun steps are marked: d a star, e to e'' nothing heard, f'' (step
        // 10, not begun) nothing at all, nor any step outside the part.
        assertNull(run.listening.often)
        assertEquals(mapOf(1 to StepMark.FIRST_TRY) + (2..9).associateWith { StepMark.NOTHING }, run.marks)
    }

    @Test
    fun `a run over a part with a fermata waits through its hold`() {
        // A fermata over d, before the part, and over f, inside it: the part e f g a, from beat three, waits at f's alone.
        val held = eight.mapIndexed { i, item -> if (i == 1 || i == 3) item.copy(marks = Marks(fermata = true)) else item }.toTypedArray()
        val play = BeatPlay(*held, holds = true, part = 2..5)
        assertEquals("f's hold, where f ends, a quarter", listOf(TimedHold(4.0, 1000.0)), play.timetable.holds)
        // e on its beat, f held through its hold, g when the tick comes back, a on its beat: each in its time.
        play.sound(64, 2.0, 2.85).sound(65, 3.0, 4.0).sound(67, 4.0, 4.85).sound(69, 5.0, 5.85)
        val run = play.play()
        assertEquals((2..5).associateWith { StepMark.FIRST_TRY }, run.marks)
        assertTrue(run.listening.ended)
        // g's time is the hold's end: a second later than written.
        assertEquals(play.timetable.msAt(4.0), Timetable.ofPart(held.toList(), 2..5, Pulse(60), Duration.ZERO).msAt(4.0) + 1000.0, 1e-9)
    }

    @Test
    fun `a part's first note, joined to the step before it, is struck and never tongued`() {
        // c d e, f slurred to e, g: the part f g starts on a joined note, which Play strikes (`Performance.window`), so the
        // child who starts it fresh earns a star. In the whole tune the same f, tongued after e, is ✂️.
        val joined = arrayOf(n(60, 4), n(62, 4), n(64, 4), n(65, 4, slurred = true), n(67, 4))
        val part = BeatPlay(*joined, part = 3..4).sound(65, 3.0, 3.85).sound(67, 4.0, 4.85).play()
        assertEquals(mapOf(3 to StepMark.FIRST_TRY, 4 to StepMark.FIRST_TRY), part.marks)
        val whole = BeatPlay(*joined).sound(60, 0.0, 0.85).sound(62, 1.0, 1.85).sound(64, 2.0, 2.85).sound(65, 3.0, 3.85).sound(67, 4.0, 4.85).play()
        assertEquals(StepMark.TONGUED, whole.marks[3])
    }

    @Test
    fun `a run over a part of rests alone walks them and ends after them`() {
        // c, a half rest, d: the part is the rest (a hold on a rest chooses it). A domain pin only: the screen never starts such
        // a run, as Listen to me is off for a part with no note (`FluteUiState.canListen`, the review of Task 9), while Play
        // counts in to it and plays its silence (ruled 2026-12-16). Run anyway, no note is named through the count-in, nothing
        // is marked, and it ends after the rest, with no line.
        val play = BeatPlay(n(60, 4), s(8), n(62, 4), part = 1..1)
        val run = play.play()
        assertTrue(play.steps.filter { it.listening.countIn }.all { it.listening.index == null })
        assertTrue(run.marks.isEmpty())
        assertTrue(run.isOver)
        assertTrue(run.listening.ended)
        assertNull(run.listening.often)
        val endsAt = play.clicksAt(play.steps.last())
        assertTrue("ended at $endsAt clicks, after the rest's end at 3", endsAt >= 3.0 && endsAt < 3.5)
    }

    @Test
    fun `a part's last note is judged by its own marks, never a note joined on after the part`() {
        // A half d, then d' slurred to it with a staccato (heard as one with d in the whole tune), e: the part is d alone,
        // which the child plays far too short. The staccato is d''s, outside the part, so d is ⏳ there; in the whole tune
        // the two are one slot and its staccato forgives it.
        val line = arrayOf(n(62, 8), n(74, 4, slurred = true).copy(marks = Marks(setOf(Articulation.STACCATO))), n(64, 4))
        val part = BeatPlay(*line, part = 0..0).sound(62, 0.0, 0.3).play()
        assertEquals(mapOf(0 to StepMark.SHORT), part.marks)
        val whole = BeatPlay(*line).sound(62, 0.0, 0.3).sound(64, 3.0, 3.85).play()
        assertEquals(StepMark.FIRST_TRY, whole.marks[0])
    }

    @Test
    fun `a wrong note tongued again for each written note is another note each time`() {
        // Task 12's finding: c c c written, b played for each with the tongue; every c shows the b, none "not heard".
        val run = BeatPlay(n(60, 4), n(60, 4), n(60, 4)).sound(59, 0.0, 0.9).sound(59, 1.0, 1.9).sound(59, 2.0, 2.9).play()
        assertEquals((0..2).associateWith { StepMark.OTHER }, run.marks)
        assertEquals((0..2).associateWith { 59 }, run.heardInstead)
    }
}
