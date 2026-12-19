// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.round
import kotlin.random.Random

/**
 * Your turn's tick waits at a fermata (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Your turn", approach 1;
 * plan Task 11): the timetable has the holds, the tick is silent through each, and the run's measures skip it.
 */
class BeatRunHoldsTest {

    private fun Sounding.held() = copy(marks = Marks(fermata = true))

    private fun Silence.held() = copy(marks = Marks(fermata = true))

    /**
     * Where written time [clicks] into the tune is heard, at 60 a minute after a bar's count-in, each of [holds] (its
     * place in clicks to its length in ms) waited through: worked out here, not by the timetable.
     */
    private fun at(clicks: Double, holds: Map<Double, Double>): Double = 4000.0 + clicks * 1000.0 + holds.filterKeys { it <= clicks }.values.sum()

    /** c, d with a fermata (its hold a click, at 2), then ten quarters: long enough that the clocks' eight newest measures all come after the hold. */
    private val tune = listOf(n(60, 4), n(62, 4).held()) + listOf(64, 65, 67, 69, 71, 72, 71, 69, 67, 65).map { n(it, 4) }
    private val hold = mapOf(2.0 to 1000.0)

    /** [tune] played on time, each note 0.9 of its click, the fermata's held through its hold, the clicks told and clocked as the tick waits. */
    private fun heldPlay(): BeatPlay {
        val click = { k: Int -> at(k - 4.0, hold) }
        val play = BeatPlay(*tune.toTypedArray(), holds = true, clockMs = click, toldMs = click)
        play.soundMs(60, at(0.0, hold), at(0.9, hold))
        play.soundMs(62, at(1.0, hold), at(2.0, hold) - 50)
        for (k in 2 until tune.size) play.soundMs((tune[k] as Sounding).midi, at(k.toDouble(), hold), at(k + 0.9, hold))
        return play
    }

    @Test
    fun `a child who holds the pause is on time after it`() {
        val play = heldPlay()
        val run = play.play()
        assertEquals(tune.indices.associateWith { StepMark.FIRST_TRY }, run.marks)
        for (given in play.steps.flatMap { it.given }.filter { it.index >= 2 }) {
            assertTrue("$given", abs(given.offMs!!) <= BeatPlay.HOP)
        }
    }

    @Test
    fun `the timing stays CLOCK through a hold`() {
        val run = heldPlay().play()
        assertEquals(BeatRun.Timing.CLOCK, run.timing)
        assertEquals("the clocks put click 0 where it was, after the hold too", 0.0, run.anchorMs!!, 1e-6)
    }

    @Test
    fun `the tick's lag is measured as without holds`() {
        // A dotted quarter with a fermata near the end: its hold is a click and a half, so a click after it is no whole
        // number of clicks after one without it, and most of the clocks' newest measures come before it.
        val dotted = listOf(60, 62, 64, 65).map { n(it, 4) } + listOf(n(67, 6).held(), n(69, 2)) + listOf(71, 72, 71).map { n(it, 4) }
        val holds = mapOf(5.5 to 1500.0)
        val click = { k: Int -> at(k - 4.0, holds) }
        // The tick found 70 ms after the clocks' time, only after the hold (the count-in heard none): clicks 10 to 12.
        val play = BeatPlay(*dotted.toTypedArray(), holds = true, clockMs = click, toldMs = click, finds = (10..12).map { click(it) + 70.0 })
        var start = 0.0
        for (item in dotted) {
            val length = item.duration.quarters
            play.soundMs((item as Sounding).midi, at(start, holds), at(start + length * 0.9, holds))
            start += length
        }
        val run = play.play()
        assertEquals(70.0, run.heardLagMs!!, 1e-6)
    }

    @Test
    fun `the animal waits on the fermata through the hold`() {
        val play = heldPlay()
        play.play()
        val inHold = play.steps.filter { play.msAt(it) in 6050.0..6950.0 }
        assertTrue(inHold.size >= 20)
        for (step in inHold) {
            assertEquals("the note whose time it is", 1, step.listening.index)
            assertEquals("the session's slot", 1, step.row.slot)
        }
        assertEquals("the click before the hold stands on the fermata", Place(1, Duration.ZERO), play.timetable.placeAt(5))
        assertEquals("the next comes after it, on the next note", Place(2, Duration.ZERO), play.timetable.placeAt(6))

        // A rest's hold: the note before it is the one whose time it is, the slot the rest's.
        val rest = listOf(n(60, 4), s(4).held()) + listOf(64, 65, 67).map { n(it, 4) }
        val restHold = mapOf(2.0 to 1000.0)
        val restClick = { k: Int -> at(k - 4.0, restHold) }
        val restPlay = BeatPlay(*rest.toTypedArray(), holds = true, clockMs = restClick, toldMs = restClick)
        restPlay.soundMs(60, at(0.0, restHold), at(0.9, restHold))
        for (k in 2 until rest.size) restPlay.soundMs((rest[k] as Sounding).midi, at(k.toDouble(), restHold), at(k + 0.9, restHold))
        restPlay.play()
        for (step in restPlay.steps.filter { restPlay.msAt(it) in 6050.0..6950.0 }) {
            assertEquals(0, step.listening.index)
            assertEquals(1, step.row.slot)
        }

        // c1 with a fermata, slurred to c2: one slot, its hold inside it at the end of c1.
        val octave = listOf(n(60, 4).held(), n(72, 4, slurred = true)) + listOf(64, 65, 67).map { n(it, 4) }
        val octaveHold = mapOf(1.0 to 1000.0)
        val octaveClick = { k: Int -> at(k - 4.0, octaveHold) }
        val octavePlay = BeatPlay(*octave.toTypedArray(), holds = true, clockMs = octaveClick, toldMs = octaveClick)
        octavePlay.soundMs(60, at(0.0, octaveHold), at(1.0, octaveHold) - 20)
        octavePlay.soundMs(72, at(1.0, octaveHold), at(1.9, octaveHold))
        for (k in 2 until octave.size) octavePlay.soundMs((octave[k] as Sounding).midi, at(k.toDouble(), octaveHold), at(k + 0.9, octaveHold))
        val octaveRun = octavePlay.play()
        for (step in octavePlay.steps.filter { octavePlay.msAt(it) in 5050.0..5950.0 }) {
            assertEquals(0, step.listening.index)
            assertEquals(0, step.row.slot)
        }
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY, 3 to StepMark.FIRST_TRY, 4 to StepMark.FIRST_TRY), octaveRun.marks)
    }

    @Test
    fun `a hold on the last note is the tune's time`() {
        // A half note with a fermata at the end: its hold is two clicks, longer than the frames a run finishes in.
        val last = listOf(n(60, 4), n(62, 4), n(64, 8).held())
        val holds = mapOf(4.0 to 2000.0)
        val click = { k: Int -> at(k - 4.0, holds) }
        val play = BeatPlay(*last.toTypedArray(), holds = true, clockMs = click, toldMs = click)
        play.soundMs(60, at(0.0, holds), at(0.9, holds))
        play.soundMs(62, at(1.0, holds), at(1.9, holds))
        play.soundMs(64, at(2.0, holds), at(4.0, holds) - 50) // held to the hold's end
        val run = play.play()
        assertTrue(play.steps.filter { play.msAt(it) < 9900.0 }.none { it.listening.finishing || it.done })
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY), run.marks)
    }

    @Test
    fun `a hold is not the child's silence`() {
        // A whole note with a fermata, a bar's hold, not played: two bars with no note, a bar of them the hold.
        val skipped = listOf(n(60, 4), n(62, 16).held(), n(64, 4), n(65, 4))
        val holds = mapOf(5.0 to 4000.0)
        val click = { k: Int -> at(k - 4.0, holds) }
        val play = BeatPlay(*skipped.toTypedArray(), holds = true, clockMs = click, toldMs = click)
        play.soundMs(60, at(0.0, holds), at(0.9, holds))
        play.soundMs(64, at(5.0, holds), at(5.9, holds))
        play.soundMs(65, at(6.0, holds), at(6.9, holds))
        val run = play.play()
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.NOTHING, 2 to StepMark.FIRST_TRY, 3 to StepMark.FIRST_TRY), run.marks)
    }

    @Test
    fun `a hold never makes a note too short`() {
        // d, a half note with a fermata (its hold two clicks), begun a click late and sounded 900 ms, under the 1250 a half
        // note needs at 60 but ending within the slack of its written end: late, as unmarked, never too short for its hold.
        val plain = BeatPlay(n(60, 4), n(62, 8), n(64, 4), n(65, 4))
        plain.soundMs(60, 4000.0, 4900.0).soundMs(62, 6000.0, 6900.0).soundMs(64, 7000.0, 7900.0).soundMs(65, 8000.0, 8900.0)
        assertEquals(StepMark.LATE, plain.play().marks[1])
        val holds = mapOf(3.0 to 2000.0)
        val click = { k: Int -> at(k - 4.0, holds) }
        val held = BeatPlay(n(60, 4), n(62, 8).held(), n(64, 4), n(65, 4), holds = true, clockMs = click, toldMs = click)
        held.soundMs(60, 4000.0, 4900.0).soundMs(62, 6000.0, 6900.0).soundMs(64, 9000.0, 9900.0).soundMs(65, 10000.0, 10900.0)
        assertEquals(StepMark.LATE, held.play().marks[1])
    }

    @Test
    fun `a note begun in the hold is early for the next, and on time near its end`() {
        val click = { k: Int -> at(k - 4.0, hold) }
        fun next(fromMs: Double): StepMark? {
            val play = BeatPlay(n(60, 4), n(62, 4).held(), n(64, 4), n(65, 4), holds = true, clockMs = click, toldMs = click)
            play.soundMs(60, 4000.0, 4900.0).soundMs(62, 5000.0, minOf(fromMs - 100, 6950.0)).soundMs(64, fromMs, 7900.0).soundMs(65, 8000.0, 8900.0)
            return play.play().marks[2]
        }
        assertEquals("the tick comes back at 7000", StepMark.EARLY, next(6300.0))
        assertEquals(StepMark.FIRST_TRY, next(6850.0))
        assertEquals(StepMark.FIRST_TRY, next(7000.0))
    }

    @Test
    fun `a breath in the hold and the held note again are the held note's`() {
        // d held, a breath 0.6 of a click before the tick comes back, d again, then e on its time: e earns its star, as
        // the d after the breath is in d's time and not another note for e.
        val click = { k: Int -> at(k - 4.0, hold) }
        val play = BeatPlay(n(60, 4), n(62, 4).held(), n(64, 4), n(65, 4), holds = true, clockMs = click, toldMs = click)
        play.soundMs(60, 4000.0, 4900.0).soundMs(62, 5000.0, 6200.0).soundMs(62, 6400.0, 6950.0).soundMs(64, 7000.0, 7900.0).soundMs(65, 8000.0, 8900.0)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY, 3 to StepMark.FIRST_TRY), play.play().marks)
    }

    @Test
    fun `a repeat held a quarter beat into its time is the faint star before its hold`() {
        // c, then c again a sixteenth with a fermata (its hold a click): the first c sounded on a little past the second's
        // written time and stopped in its hold, never tongued, and d came a little late: as unmarked, the second c earns the
        // faint star (rule 6), as a quarter beat into a note's time is reached before its hold, not after it.
        val plain = BeatPlay(n(60, 4), n(60, 1), n(62, 4), n(64, 4))
        plain.sound(60, 0.0, 1.4).sound(62, 1.45, 2.2).sound(64, 2.25, 3.15)
        assertEquals(StepMark.RETRY, plain.play().marks[1])
        val holds = mapOf(1.25 to 1000.0)
        val click = { k: Int -> at(k - 4.0, holds) }
        val held = BeatPlay(n(60, 4), n(60, 1).held(), n(62, 4), n(64, 4), holds = true, clockMs = click, toldMs = click)
        held.soundMs(60, at(0.0, holds), at(1.4, holds) - 1000.0).soundMs(62, at(1.45, holds), at(2.2, holds))
            .soundMs(64, at(2.25, holds), at(3.15, holds))
        assertEquals(StepMark.RETRY, held.play().marks[1])
    }

    // The final review of Task 11 (2026-12-10): a child who plays straight on through a pause, as if it were not there, is
    // a hold early on every note after it. Each of those notes is found on the child's own time and is ⬅️ on the tick's,
    // and the ended line says to wait for the tick: never another note, nothing heard or ➡️ for notes that were played.
    private fun straightThrough(tune: List<LineItem>): BeatPlay {
        val play = BeatPlay(*tune.toTypedArray(), holds = true)
        val written = Timetable.of(tune, play.timetable.pulse)
        for (slot in written.slots) {
            val item = slot.item as? Sounding ?: continue
            play.soundMs(item.midi, written.msAt(slot.start), written.msAt(slot.start) + (slot.end - slot.start) * 900.0)
        }
        return play
    }

    @Test
    fun `a child who plays straight through a pause is early on every note after it`() {
        val pitches = listOf(60, 62, 64, 65, 67, 69, 71, 71, 72, 71, 69, 67)
        val quarterHeld = pitches.mapIndexed { i, midi -> if (i == 1) n(midi, 4).held() else n(midi, 4) }
        val halfHeld = pitches.mapIndexed { i, midi -> if (i == 1) n(midi, 8).held() else n(midi, 4) }
        val restHeld = listOf(n(60, 4), n(62, 4), s(4).held()) + pitches.drop(2).map { n(it, 4) }
        for ((name, tune) in listOf("a quarter's pause" to quarterHeld, "a half note's" to halfHeld, "a rest's" to restHeld)) {
            val run = straightThrough(tune).play()
            val notes = tune.indices.filter { tune[it] is Sounding }
            val afterHold = notes.filter { it > tune.indexOfFirst { item -> item.marks.fermata } }
            assertEquals(name, notes.associateWith { if (it in afterHold) StepMark.EARLY else StepMark.FIRST_TRY }, run.marks)
            assertEquals(name, Often.EARLY, run.listening.often)
        }
    }

    @Test
    fun `a child who comes in early after a pause and then follows the tick is early only there`() {
        // At 60: a quarter's pause (d's, 1000 ms) cut short by 600 ms, then a repeat played on the tick; and a half note's
        // pause (2000 ms) not waited at all, then every note on the tick. Each later note is the child's on the tick.
        val quarter = BeatPlay(n(60, 4), n(62, 4).held(), n(64, 4), n(65, 4), n(65, 4), n(67, 4), holds = true)
        quarter.soundMs(60, 4000.0, 4900.0).soundMs(62, 5000.0, 6300.0).soundMs(64, 6400.0, 7300.0)
            .soundMs(65, 8000.0, 8900.0).soundMs(65, 9000.0, 9900.0).soundMs(67, 10000.0, 10900.0)
        val half = BeatPlay(n(60, 4), n(62, 8).held(), n(64, 4), n(65, 4), n(67, 4), n(69, 4), holds = true)
        half.soundMs(60, 4000.0, 4900.0).soundMs(62, 5000.0, 6900.0).soundMs(64, 7000.0, 7900.0)
            .soundMs(65, 10000.0, 10900.0).soundMs(67, 11000.0, 11900.0).soundMs(69, 12000.0, 12900.0)
        for ((name, play) in listOf("a quarter's pause" to quarter, "a half note's" to half)) {
            val early = mapOf(2 to StepMark.EARLY)
            assertEquals(name, (0..5).associateWith { early[it] ?: StepMark.FIRST_TRY }, play.play().marks)
        }
    }

    @Test
    fun `a start early in a long hold is in the held note's time, never the note's before`() {
        // c skipped, d (a sixteenth, its hold a click) on time, then a wrong note early in d's hold: unmarked, c is nothing
        // heard; the wrong note is in d's time (d already heard), never another note under c.
        val holds = mapOf(1.25 to 1000.0)
        val click = { k: Int -> at(k - 4.0, holds) }
        val held = BeatPlay(n(60, 4), n(62, 1).held(), n(64, 4), n(65, 4), holds = true, clockMs = click, toldMs = click)
        held.soundMs(62, 5000.0, 5240.0).soundMs(67, 5400.0, 5700.0).soundMs(64, 6250.0, 7150.0).soundMs(65, 7250.0, 8150.0)
        assertEquals(mapOf(0 to StepMark.NOTHING, 1 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY, 3 to StepMark.FIRST_TRY), held.play().marks)
    }

    @Test
    fun `a hold inside a repeat's quarter beat is that beat's time`() {
        // In 2/2 a click is a half note: c a quarter, c again a sixteenth with a fermata (its hold a click, 1000 ms at 60),
        // ending an eighth before the quarter beat of rule 6 does. The first c sounded on 300 ms into the second's time,
        // into its hold, never tongued: as unmarked, the faint star.
        val time = TimeSignature.TWO_TWO
        val plain = BeatPlay(n(60, 4), n(60, 1), n(62, 4), n(64, 4), time = time)
        plain.sound(60, 0.0, 0.8).sound(62, 0.85, 1.1).sound(64, 1.15, 1.6)
        assertEquals(StepMark.RETRY, plain.play().marks[1])
        val held = BeatPlay(n(60, 4), n(60, 1).held(), n(62, 4), n(64, 4), time = time, holds = true)
        val at = held.timetable::msAt // a two-click count-in, and the hold counted from 0.625 on
        held.soundMs(60, at(0.0), at(0.5) + 300.0).soundMs(62, at(0.625) + 225.0, at(0.625) + 475.0)
            .soundMs(64, at(1.125) + 25.0, at(1.125) + 475.0)
        assertEquals(StepMark.RETRY, held.play().marks[1])
    }

    @Test
    fun `an unmarked run is as before`() {
        assertEquals(UNMARKED, digest(marked = false))
        assertEquals("a marked tune with no holds is the test build's run", MARKED, digest(marked = true))
    }

    /**
     * Every step of random runs, to the bit: the marks given, where and how long each note sounded, where the beat stood,
     * and the note and slot of every frame. Random tunes, with marks when [marked], and random playing, at random speeds.
     * Only the cents are rounded, to a millionth: they come from `pow` and `log2`, whose last bit differs by processor.
     */
    private fun digest(marked: Boolean): String {
        val random = Random(if (marked) 20261210 else 20261127)
        val pitches = listOf(60, 62, 64, 65, 67, 69, 71, 72)
        val text = StringBuilder()
        repeat(40) {
            val tune: List<LineItem> = List(random.nextInt(3, 9)) {
                val item: LineItem = if (random.nextDouble() < 0.15) {
                    s(listOf(2, 4, 8).random(random))
                } else {
                    n(pitches.random(random), listOf(1, 2, 4, 6, 8, 12).random(random), slurred = random.nextDouble() < 0.2)
                }
                if (!marked) item else when (item) {
                    is Sounding -> item.copy(
                        marks = Marks(Articulation.entries.filter { random.nextDouble() < 0.3 }.toSet(), fermata = random.nextDouble() < 0.3),
                    )
                    is Silence -> item.copy(marks = Marks(fermata = random.nextDouble() < 0.3))
                    else -> item
                }
            }
            val play = BeatPlay(*tune.toTypedArray(), bpm = 50 + random.nextInt(130), found = if (random.nextBoolean()) 60.0 + random.nextInt(30) else null)
            var free = -0.6
            for (slot in play.timetable.slots) {
                if (slot.item !is Sounding || random.nextDouble() < 0.1) continue
                val from = maxOf(slot.start + random.nextDouble(-0.5, 0.9), free + 0.05)
                val to = from + (slot.end - slot.start) * random.nextDouble(0.2, 2.0)
                play.sound((slot.item as Sounding).midi + if (random.nextDouble() < 0.1) 1 else 0, from, to, cents = random.nextDouble(-40.0, 40.0))
                free = to
            }
            val run = play.play()
            text.append(tune).append('|').append(run.marks).append('|').append(run.anchorMs).append(run.timing).append(run.heardLagMs).append('\n')
            for (step in play.steps) {
                text.append(step.listening.index).append(',').append(step.row.slot).append(',').append(step.listening.finishing)
                for (given in step.given) text.append(';').append(given.copy(cents = given.cents?.let { round(it * 1e6) / 1e6 }))
                text.append('\n')
            }
        }
        return MessageDigest.getInstance("SHA-256").digest(text.toString().toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private companion object {
        /** [digest] of unmarked runs, taken from the run of the test build (2026-12-10), before the tick waited. */
        const val UNMARKED = "0c42a30ffc5674644419675884adce3250bf72b69e12ae2de28a8805c68db4a1"

        /** The same of marked runs with no holds in their timetable. */
        const val MARKED = "80ed6252515a7b44834098359ff1aa7a6cdb7704600157104e5192cd011ac159"
    }
}
