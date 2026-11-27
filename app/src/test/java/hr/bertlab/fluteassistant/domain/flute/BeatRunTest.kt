// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.score.Duration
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
            assertEquals(Walk(0, Duration.ZERO, Walk.Phase.DONE), listening.walk)
            assertEquals(0, listening.index)
        }
        assertTrue(run.marks.isEmpty())
    }

    @Test
    fun `after the count-in the animal is on the note whose time it is`() {
        val run = BeatPlay(*quarters).play(until = 1.5)
        assertFalse(run.listening.countIn)
        assertEquals(1, run.listening.index)
        assertEquals(1, run.listening.walk?.index)
        assertEquals(BeatRun.Timing.CLOCK, run.timing)
    }

    @Test
    fun `inside a long note its place moves a click at a time`() {
        val play = BeatPlay(n(60, 16))
        for ((clicks, at) in listOf(0.5 to 0, 1.5 to 1, 2.5 to 2, 3.5 to 3)) {
            val walk = play.play(until = clicks).listening.walk
            assertEquals("at $clicks", Walk(0, Duration.QUARTER * at, Walk.Phase.DONE), walk)
        }
    }

    @Test
    fun `a rest is walked and the note before it is the index`() {
        val run = BeatPlay(n(60, 4), s(4), n(62, 4)).play(until = 1.5)
        assertEquals(Walk(1, Duration.ZERO, Walk.Phase.REST), run.listening.walk)
        assertEquals(0, run.listening.index)
    }

    @Test
    fun `the animal never waits`() {
        for (tune in listOf(arrayOf(n(60, 4)), quarters, arrayOf(n(60, 16)), arrayOf(n(60, 4), s(4), n(62, 4)))) {
            val play = BeatPlay(*tune).sound(60, 0.0, 1.0)
            play.play()
            for (step in play.steps) {
                assertTrue(step.listening.onBeat)
                assertFalse("waiting at ${play.clicksAt(step)}", step.listening.waiting)
            }
        }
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
        val last = play.steps.last()
        assertTrue(last.done && last.silent)
        assertEquals(8.0, play.clicksAt(last), BeatPlay.HOP / 1000)
    }

    @Test
    fun `a note in the second bar keeps it going`() {
        val run = BeatPlay(*Array(12) { n(60 + it % 5, 4) }).sound(64, 6.0, 7.0).play(until = 8.0)
        assertFalse(run.isOver)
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
        assertEquals(0.0, run.anchor!!, 1e-6)
        assertEquals(stars, run.marks)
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
        assertEquals(0.0, run.anchor!!, 1.0)
        assertEquals(stars, run.marks)
    }

    @Test
    fun `with no clocks a click found is the one told before it`() {
        // The microphone opened 81 ms after click 0 was heard: click k is heard at k s - 81 ms, told 120 ms before that.
        val play = BeatPlay(*quarters, measured = false, finds = listOf(919.0, 1919.0, 2919.0, 3919.0), toldMs = { it * 1000.0 - 201 })
            .sound(60, -0.081, 0.919).sound(62, 0.919, 1.919).sound(64, 1.919, 2.919)
        val run = play.play()
        assertEquals(BeatRun.Timing.SOUND, run.timing)
        assertEquals(-81.0, run.anchor!!, 1.0)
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
}
