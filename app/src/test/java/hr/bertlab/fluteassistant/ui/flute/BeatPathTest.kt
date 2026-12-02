// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.audio.tuner.AudioRecordTunerEngine
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Listen to me on the beat through the real detector (the emulator has no microphone): a synthesised flute laid on the
 * beat, with `ClickSynth`'s click mixed in where the child hears it at four times the flute's level, framed as the
 * engine frames the microphone with the clicks found as it finds them ([ListenPath.framesWithClicks]), and heard by the
 * [BeatRun] the app runs. The same playing without the tick is the measure of what the tick may cost.
 */
class BeatPathTest {
    private val rate = FluteSound.RATE

    /** A note the child plays: [midi] from [from] to [to] clicks into the tune, [joined] on from the note before. */
    private data class Note(val midi: Int, val from: Double, val to: Double, val joined: Boolean = false)

    /**
     * A beat run over [tune] at [bpm] (after a pickup [startAt]), the child playing [played] on the clicks as heard, each
     * heard [latencyMs] after it is due; with [tick], the clicks sound at four times the flute's level. The clocks say
     * right when a click is heard, or [clocksEarlyMs] before it is (a phone's clocks and its microphone, each with a
     * delay of its own).
     */
    private fun run(
        tune: List<LineItem>,
        played: List<Note>,
        bpm: Int = 80,
        startAt: Duration = Duration.ZERO,
        tick: Boolean = true,
        latencyMs: Double = 120.0,
        steps: MutableList<BeatRun.Step>? = null,
        lateMs: Double = 0.0,
        tickLevel: Float = 4f,
        rules: BeatRun.Rules = BeatRun.Rules(),
        clocksEarlyMs: Double = 0.0,
    ): BeatRun {
        val pulse = Pulse(bpm)
        val timetable = Timetable.of(tune, pulse, startAt)
        val totalMs = (timetable.msAt(timetable.slots.last().end + timetable.countIn) + latencyMs).toInt()
        val notes = played.map {
            FluteSound.Played(it.midi, (timetable.msAt(it.from) + latencyMs + lateMs).toInt(), ((it.to - it.from) * pulse.clickMs).toInt(), it.joined)
        }
        val flute = FluteSound.render(FluteSound.timed(notes, totalMs))
        val samples = if (tick) FluteSound.withTicks(flute, pulse, latencyMs, level(flute, notes) * tickLevel / 4) else flute
        val frames = if (tick) ListenPath.framesWithClicks(samples, rate) else ListenPath.frames(samples, rate)
        return ListenPath.runBeat(
            frames, tune, timetable, clockMs = { it * pulse.clickMs + latencyMs - clocksEarlyMs }, rules = rules, tickHeard = tick, steps = steps,
        )
    }

    /** The flute's level: the 99th percentile of |sample| while its notes sound. */
    private fun level(flute: FloatArray, notes: List<FluteSound.Played>): Float =
        notes.flatMap { note -> (note.startMs * rate / 1000 until (note.startMs + note.ms) * rate / 1000).map { abs(flute[it]) } }
            .sorted().let { it[((it.size - 1) * 0.99).toInt()] }

    private val quarters = listOf(n(60, 4), n(62, 4), n(64, 4), n(65, 4))

    /** Eight quarters c to c', each sounding 0.85 of its beat from [lateMs] after its tick, at [bpm]. */
    private val scale = listOf(60, 62, 64, 65, 67, 69, 71, 72).map { n(it, 4) }
    private fun scalePlayed() = scale.mapIndexed { i, note -> Note((note as hr.bertlab.fluteassistant.domain.score.Sounding).midi, i.toDouble(), i + 0.85) }

    @Test
    fun `on the tick the detector's own lag is not the child's`() {
        // The final review of 2026-11-27: the detector places a start 6 to 44 ms late (25 on average), which was read as the child's.
        for (bpm in listOf(80, 132, 160)) for ((tick, level) in listOf(false to 4f, true to 1f, true to 4f)) {
            val steps = mutableListOf<BeatRun.Step>()
            run(scale, scalePlayed(), bpm = bpm, tick = tick, tickLevel = level, steps = steps)
            val offs = steps.flatMap { it.given }.map { it.offMs!! }
            assertTrue("$bpm a minute, tick $tick at ${level}x: $offs", offs.all { abs(it) < PitchFrame.DEFAULT_HOP_MS })
            assertTrue("$bpm a minute, tick $tick at ${level}x: the mean ${offs.average()}", abs(offs.average()) < PitchFrame.DEFAULT_HOP_MS / 2)
        }
    }

    // The phone the app is tested on hears its own tick 70 ms after its clocks say it sounds (2026-12-01, and again on
    // 2026-12-02 through the app's own click finder: 69 to 71 ms). A child on the tick was read 70 ms late; the count-in
    // now measures the tick's place from the tick itself, through the real finder.
    @Test
    fun `on a phone whose clocks say the tick 70 ms early, a child on the tick is on the beat`() {
        for (bpm in listOf(80, 132)) for (level in listOf(1f, 4f)) {
            val steps = mutableListOf<BeatRun.Step>()
            val run = run(scale, scalePlayed(), bpm = bpm, tickLevel = level, steps = steps, clocksEarlyMs = 70.0)
            assertEquals("$bpm a minute, the tick at ${level}x", 70.0, run.tickLagMs ?: Double.NaN, 2.0)
            val offs = steps.flatMap { it.given }.map { it.offMs!! }
            assertTrue("$bpm a minute, the tick at ${level}x: $offs", offs.all { abs(it) < PitchFrame.DEFAULT_HOP_MS })
            assertEquals((0..7).associateWith { StepMark.FIRST_TRY }, run.marks)
        }
        // With the bell off there is no tick to measure: the clocks alone, as before, and the same playing reads 70 ms late.
        val steps = mutableListOf<BeatRun.Step>()
        val unheard = run(scale, scalePlayed(), tick = false, steps = steps, clocksEarlyMs = 70.0)
        assertEquals(null, unheard.tickLagMs)
        assertEquals(70.0, steps.flatMap { it.given }.map { it.offMs!! }.average(), PitchFrame.DEFAULT_HOP_MS / 2)
    }

    @Test
    fun `a child 100 ms behind at 132 earns stars, 200 ms behind is late`() {
        for ((tick, level) in listOf(false to 4f, true to 1f)) {
            val behind = run(scale, scalePlayed(), bpm = 132, tick = tick, tickLevel = level, lateMs = 100.0)
            assertEquals("100 ms behind, tick $tick", (0..7).associateWith { StepMark.FIRST_TRY }, behind.marks)
            val late = run(scale, scalePlayed(), bpm = 132, tick = tick, tickLevel = level, lateMs = 200.0)
            assertEquals("200 ms behind, tick $tick", (0..7).associateWith { StepMark.LATE }, late.marks)
        }
    }

    /** The final review's case (2026-11-27): four c's, each stopped by the tongue for 50 ms before the next, at 80. */
    private val cccc = listOf(n(60, 4), n(60, 4), n(60, 4), n(60, 4))

    @Test
    fun `a repeat tongued just after the tick earns a star each`() {
        val gap = 50.0 / Pulse(80).clickMs
        for (late in listOf(0.0, 40.0, 80.0)) for (level in listOf(1f, 4f)) {
            val played = (0 until 4).map { Note(60, it.toDouble(), it + 1.0 - gap) }
            val run = run(cccc, played, lateMs = late, tickLevel = level)
            assertEquals("$late ms after the tick, the tick at ${level}x", (0..3).associateWith { StepMark.FIRST_TRY }, run.marks)
        }
    }

    @Test
    fun `a tune on the beat under a loud tick earns its stars`() {
        val steps = mutableListOf<BeatRun.Step>()
        val played = quarters.mapIndexed { i, note -> Note((note as hr.bertlab.fluteassistant.domain.score.Sounding).midi, i.toDouble(), i + 0.85) }
        val run = run(quarters, played, steps = steps)
        assertEquals("the clocks outrank the sound", BeatRun.Timing.CLOCK, run.timing)
        assertEquals((0..3).associateWith { StepMark.FIRST_TRY }, run.marks)
        // Not merely within the window: on the tick, within a frame.
        for (given in steps.flatMap { it.given }) assertTrue("$given", abs(given.offMs!!) < PitchFrame.DEFAULT_HOP_MS)
    }

    @Test
    fun `a tune half a beat behind under a loud tick is late`() {
        val played = quarters.mapIndexed { i, note -> Note((note as hr.bertlab.fluteassistant.domain.score.Sounding).midi, i + 0.5, i + 1.35) }
        assertEquals((0..3).associateWith { StepMark.LATE }, run(quarters, played).marks)
    }

    @Test
    fun `a held repeat, a tie, a joined pair, a rest and a pickup under a loud tick`() {
        val cases = mapOf(
            "a held repeat" to Triple(
                listOf(n(60, 4), n(60, 4), n(62, 4)), listOf(Note(60, 0.0, 1.9), Note(62, 2.0, 2.85)), Duration.ZERO,
            ),
            "a tie" to Triple(listOf(n(60, 8), n(62, 4)), listOf(Note(60, 0.0, 1.9), Note(62, 2.0, 2.85)), Duration.ZERO),
            "a joined pair" to Triple(
                listOf(n(60, 4), n(62, 4, slurred = true), n(64, 4)),
                listOf(Note(60, 0.0, 1.0), Note(62, 1.0, 1.9, joined = true), Note(64, 2.0, 2.85)), Duration.ZERO,
            ),
            "a rest" to Triple(listOf(n(60, 4), s(4), n(64, 4)), listOf(Note(60, 0.0, 0.85), Note(64, 2.0, 2.85)), Duration.ZERO),
            "a pickup" to Triple(
                listOf(n(60, 4), n(62, 4), n(64, 8)), listOf(Note(60, 3.0, 3.85), Note(62, 4.0, 4.85), Note(64, 5.0, 6.8)), Duration(12),
            ),
        )
        for ((name, case) in cases) {
            val (tune, played, startAt) = case
            val without = run(tune, played, startAt = startAt, tick = false).marks
            val with = run(tune, played, startAt = startAt, tick = true).marks
            assertTrue("$name: $without", without.values.all { it == StepMark.FIRST_TRY || it == StepMark.RETRY })
            assertEquals(name, without, with)
        }
    }

    @Test
    fun `noodling in the count-in`() {
        val played = quarters.mapIndexed { i, note -> Note((note as hr.bertlab.fluteassistant.domain.score.Sounding).midi, i.toDouble(), i + 0.85) }
        val noodle = listOf(Note(79, -3.6, -0.4)) + played
        val run = run(quarters, noodle)
        assertTrue("${run.timing}", run.timing == BeatRun.Timing.SOUND || run.timing == BeatRun.Timing.CLOCK)
        assertEquals(run(quarters, played).marks, run.marks)
    }

    // ---- On real sound, what the old run's tests pinned and the beat run holds too (moved here in Task 12, 2026-11-27) ----
    // The cases a phone test with a real flute found or would find (2026-11-04: a child's "h1 h1 long h1" lost its tongued
    // repeat), the same sound as before, laid on the beat with no tick.

    /** What a run on the beat made of a sound: its [marks], how many notes the tracker began ([onsets]). */
    private class Heard(val marks: Map<Int, StepMark>, val onsets: Int) {
        override fun toString() = "marks $marks, $onsets onsets"
    }

    /**
     * [samples] heard by a beat run over [tune] at [bpm] with no tick, the tracker under [tracker]: the sound's first note,
     * after [FluteSound]'s [leadMs] of the room, falls on the tune's first click (the clocks put the count-in's first click
     * that much before it, before the recording began, as when the microphone opens late).
     */
    private fun onTheBeat(
        samples: DoubleArray, tune: List<LineItem>, bpm: Int, tracker: NoteOnsetTracker.Rules = NoteOnsetTracker.Rules(), leadMs: Int = 500,
    ): Heard {
        val timetable = Timetable.of(tune, Pulse(bpm))
        val anchorMs = leadMs - timetable.msAt(0.0)
        val steps = mutableListOf<BeatRun.Step>()
        val run = ListenPath.runBeat(
            ListenPath.frames(FluteSound.render(samples), rate), tune, timetable,
            clockMs = { it * timetable.pulse.clickMs + anchorMs }, tickHeard = false, steps = steps, tracker = tracker,
        )
        return Heard(run.marks, steps.count { it.row.onset != null })
    }

    /** [FluteSound.sound]'s three b's (400, 400 and 1500 ms), a quarter, a quarter and a half. */
    private fun bbb(midi: Int = 71) = listOf(n(midi, 4), n(midi, 4), n(midi, 8))

    /**
     * [samples], [FluteSound.sound]'s with gaps of [gapsMs], on the beat over [tune] ([bbb] by default): at the tempo whose
     * beat is a 400 ms note and its gap.
     */
    private fun threeBs(
        gapsMs: Int, samples: DoubleArray, tune: List<LineItem> = bbb(), tracker: NoteOnsetTracker.Rules = NoteOnsetTracker.Rules(),
    ): Heard = onTheBeat(samples, tune, (60_000.0 / (400 + gapsMs)).roundToInt(), tracker)

    private val threeStars = (0..2).associateWith { StepMark.FIRST_TRY }

    @Test
    fun `three repeated notes with tongued gaps of 50 ms are all counted`() {
        // "ta ta taaa": the tongue stops the air for about 50 ms between notes of the same pitch.
        val heard = threeBs(50, FluteSound.sound(gapsMs = 50, roomDb = -10.0, floorDb = -50.0))
        assertEquals("$heard", threeStars, heard.marks)
        assertEquals("$heard", 3, heard.onsets)
    }

    @Test
    fun `three b notes two octaves up are heard and marked as the same notes`() {
        // Since 2026-11-18 the flute writes up to c4 (C7): the detector listens to C7 and above (FluteRange, plus one).
        val heard = threeBs(50, FluteSound.sound(gapsMs = 50, cents = 2400.0), tune = bbb(95)) // B6
        assertEquals("$heard", threeStars, heard.marks)
        assertEquals("$heard", 3, heard.onsets)
    }

    @Test
    fun `the quickest tongue, 40 ms, is still heard in a lively room`() {
        val heard = threeBs(40, FluteSound.sound(gapsMs = 40, roomDb = -6.0, rt60 = 0.6, floorDb = -42.0))
        assertEquals("$heard", threeStars, heard.marks)
        assertEquals("$heard", 3, heard.onsets)
    }

    @Test
    fun `a repeat played softer than the note before it is still counted`() {
        // Eight decibels softer, at a real flute's level at the phone.
        val heard = threeBs(50, FluteSound.sound(gapsMs = 50, toneDb = -14.0, secondDb = -22.0))
        assertEquals("$heard", threeStars, heard.marks)
        assertEquals("$heard", 3, heard.onsets)
    }

    @Test
    fun `a tone wobbling two decibels, or fading away as the breath runs out, is not heard as notes started again`() {
        val wobbling = threeBs(400, FluteSound.sound(gapsMs = 400, wobbleDb = 2.0))
        assertEquals("wobbling: $wobbling", 3, wobbling.onsets)
        val fading = threeBs(400, FluteSound.sound(gapsMs = 400, fadeDb = -14.0))
        assertEquals("fading: $fading", 3, fading.onsets)
    }

    @Test
    fun `three repeated notes with breath-sized pauses are all counted in a lively room`() {
        val heard = threeBs(400, FluteSound.sound(gapsMs = 400, roomDb = -6.0, rt60 = 0.6, floorDb = -46.0))
        assertEquals("$heard", threeStars, heard.marks)
        assertEquals("$heard", 3, heard.onsets)
    }

    @Test
    fun `notes not far over the room's floor are all counted after a short pause back at the floor`() {
        // A note at -22 dBFS over a room at -38: half the note's level (-41 dBFS) lies under the floor, so a pause of 400 ms
        // (too short for the hold count) is a gap only by the floor.
        val heard = threeBs(400, FluteSound.sound(gapsMs = 400, toneDb = -22.0, floorDb = -38.0))
        assertEquals("$heard", threeStars, heard.marks)
        assertEquals("$heard", 3, heard.onsets)
    }

    @Test
    fun `notes parted by long noisy breaths are all counted once the hold count runs out`() {
        // The child inhales loudly between notes: the pauses stay over half the note's level and over the floor the quiet
        // lead-in taught, so only their length ends the note. A note and its breath are a half at 63 a minute.
        val tune = listOf(n(71, 2), s(6), n(71, 2), s(6), n(71, 8))
        val heard = onTheBeat(FluteSound.sound(gapsMs = 1500, toneDb = -22.0, floorDb = -46.0, pauseDb = -38.0), tune, bpm = 63)
        assertEquals("$heard", listOf(0, 2, 4).associateWith { StepMark.FIRST_TRY }, heard.marks)
        assertEquals("$heard", 3, heard.onsets)
    }

    @Test
    fun `one long note sagging flat as the breath runs out is one note`() {
        val heard = threeBs(400, FluteSound.sound(gapsMs = 400, sagCents = -60.0, floorDb = -50.0))
        assertEquals("$heard", 3, heard.onsets)
    }

    @Test
    fun `a held note the gate blinks on is one note`() {
        // Breath noise over the tone for two frames: the pitch is lost but the loudness stays.
        val heard = threeBs(400, FluteSound.sound(gapsMs = 400, blinkDb = -24.0, floorDb = -50.0))
        assertEquals("$heard", 3, heard.onsets)
        assertEquals("$heard", StepMark.FIRST_TRY, heard.marks[0])
    }

    /**
     * Before the child plays the room is not silent: a voice across it or a television has a clear pitch too, far under a
     * flute at the phone (the user's phone, 2026-11-10: twenty seconds of that earned a star and five wrong marks before
     * the first note). The three b's sound twice, 26 dB apart: the faint ones, in the first three notes' time, are the
     * room's and nothing is heard of them; the loud ones are the child's and earn the last three stars. With the floor
     * switched off the phone of that day is back: the room's notes are heard and marked.
     */
    @Test
    fun `sound far too faint to be the flute at the phone is not judged before the child plays`() {
        // At 75 a minute the room's notes fall on beats 0, 1 and 2 (its last a half), the child's on beats 5, 6 and 7.
        val tune = listOf(n(71, 4), n(71, 4), n(71, 8), s(4), n(71, 4), n(71, 4), n(71, 8))
        val sound = FluteSound.sound(gapsMs = 400, toneDb = -40.0, floorDb = -60.0) + FluteSound.sound(gapsMs = 400, toneDb = -14.0, floorDb = -60.0)
        val heard = onTheBeat(sound, tune, bpm = 75)
        assertEquals("$heard", listOf(0, 1, 2).associateWith { StepMark.NOTHING } + listOf(4, 5, 6).associateWith { StepMark.FIRST_TRY }, heard.marks)
        assertEquals("only the child's notes are heard: $heard", 3, heard.onsets)
        val before = onTheBeat(sound, tune, bpm = 75, tracker = NoteOnsetTracker.Rules(minLevel = 0f))
        assertTrue("without the floor the room's notes are heard: $before", listOf(0, 1, 2).all { before.marks[it] != StepMark.NOTHING })
    }

    @Test
    fun `three b notes blown 60 cents high each earn the down arrow`() {
        val heard = threeBs(50, FluteSound.sound(gapsMs = 50, cents = 60.0))
        assertEquals("$heard", (0..2).associateWith { StepMark.HIGH }, heard.marks)
    }

    @Test
    fun `a note 60 cents under the written one is never that note`() {
        // b¹ 40 cents sharp for c²: 60 cents under the c, nearer the b; tongued again for each c, another note each time.
        val heard = threeBs(50, FluteSound.sound(gapsMs = 50, cents = 40.0), tune = bbb(72))
        assertEquals("$heard", (0..2).associateWith { StepMark.OTHER }, heard.marks)
    }

    @Test
    fun `a note held two beats over its length earns the hand`() {
        // The third b sounds 1500 ms for a quarter of 451: past its time, and three quarters of a beat more.
        val heard = threeBs(50, FluteSound.sound(gapsMs = 50), tune = listOf(n(71, 4), n(71, 4), n(71, 4), n(69, 4)))
        assertEquals("$heard", mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY, 2 to StepMark.LONG), heard.marks.filterKeys { it < 3 })
    }

    @Test
    fun `frames are the engine's hops, detected once, and the tracker's rules reach the run`() {
        val samples = FluteSound.render(FluteSound.sound(gapsMs = 50))
        val frames = ListenPath.frames(samples, rate)
        assertEquals(samples.size / AudioRecordTunerEngine.HOP_SIZE, frames.frames.size)
        assertEquals(rate, frames.rate)
        assertTrue(frames.frames.all { it.hopMs == PitchFrame.hopMsAt(rate) })
        val heard = threeBs(50, FluteSound.sound(gapsMs = 50)).onsets
        val deaf = threeBs(50, FluteSound.sound(gapsMs = 50), tracker = NoteOnsetTracker.Rules(stopDrop = 0.5f)).onsets
        assertTrue("stopDrop 0.5 hears no tongued stop: $deaf of $heard", deaf < heard)
    }

    // Legato on sound (2026-11-16): b ⌒ c ⌒ d at 100 a minute, a quarter 600 ms.

    private val slurred = listOf(n(71, 4), n(72, 4, slurred = true), n(74, 8, slurred = true))
    private val bcd = listOf(71 to 600, 72 to 600, 74 to 1200)

    @Test
    fun `a slur played joined earns its stars`() {
        val heard = onTheBeat(FluteSound.line(bcd), slurred, bpm = 100)
        assertEquals("$heard", threeStars, heard.marks)
    }

    @Test
    fun `a slur tongued in a dry room earns the scissors`() {
        val heard = onTheBeat(FluteSound.line(bcd, changeStopMs = 50, roomDb = -20.0), slurred, bpm = 100)
        assertEquals("$heard", mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.TONGUED, 2 to StepMark.TONGUED), heard.marks)
    }

    @Test
    fun `a breath-sized dip at a slurred change is no tongue`() {
        val heard = onTheBeat(FluteSound.line(bcd, changeDipDb = 10.0), slurred, bpm = 100)
        assertEquals("$heard", threeStars, heard.marks)
    }

    @Test
    fun `a softer joined note after a breath-sized dip is no tongue`() {
        // The final review of 2026-11-16: c and d 9 dB under b, a 10 dB dip 30 ms after each change, a dry room.
        val line = FluteSound.line(bcd, changeDipDb = 10.0, roomDb = -20.0, notesDb = listOf(-12.0, -21.0, -21.0), dipAfterMs = 30)
        val heard = onTheBeat(line, slurred, bpm = 100)
        assertEquals("$heard", threeStars, heard.marks)
    }

    @Test
    fun `a tie with a breath dip in it is one note with its star`() {
        val tie = listOf(n(71, 4), n(71, 4, slurred = true), n(72, 8))
        val heard = onTheBeat(FluteSound.line(listOf(71 to 600, 71 to 600, 72 to 1200), changeDipDb = 10.0), tie, bpm = 100)
        assertEquals("$heard", mapOf(0 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY), heard.marks)
    }

    @Test
    fun `an octave slur played joined is one note with its star and no hand`() {
        val octave = listOf(n(71, 4), n(83, 4, slurred = true), n(72, 8))
        val heard = onTheBeat(FluteSound.line(listOf(71 to 600, 83 to 600, 72 to 1200)), octave, bpm = 100)
        assertEquals("$heard", mapOf(0 to StepMark.FIRST_TRY, 2 to StepMark.FIRST_TRY), heard.marks)
    }

    @Test
    fun `a slurred semitone forty cents sharp is heard on sound`() {
        val tune = listOf(n(67, 4), n(66, 4, slurred = true))
        val heard = onTheBeat(FluteSound.line(listOf(67 to 600, 66 to 600), cents = 40.0), tune, bpm = 100)
        assertEquals("$heard", mapOf(0 to StepMark.HIGH, 1 to StepMark.HIGH), heard.marks)
    }
}
