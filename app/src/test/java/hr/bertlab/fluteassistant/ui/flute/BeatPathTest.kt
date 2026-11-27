// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.audio.metronome.ClickSynth
import hr.bertlab.fluteassistant.audio.metronome.ClickVariant
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.StepMark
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
     * right when a click is heard.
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
    ): BeatRun {
        val pulse = Pulse(bpm)
        val timetable = Timetable.of(tune, pulse, startAt)
        val totalMs = (timetable.msAt(timetable.slots.last().end + timetable.countIn) + latencyMs).toInt()
        val notes = played.map {
            FluteSound.Played(it.midi, (timetable.msAt(it.from) + latencyMs + lateMs).toInt(), ((it.to - it.from) * pulse.clickMs).toInt(), it.joined)
        }
        val flute = FluteSound.render(FluteSound.timed(notes, totalMs))
        val samples = if (tick) withTicks(flute, pulse, latencyMs, level(flute, notes) * tickLevel / 4) else flute
        val frames = if (tick) ListenPath.framesWithClicks(samples, rate) else ListenPath.frames(samples, rate)
        return ListenPath.runBeat(frames, tune, timetable, clockMs = { it * pulse.clickMs + latencyMs }, rules = rules, tickHeard = tick, steps = steps)
    }

    /** The flute's level: the 99th percentile of |sample| while its notes sound. */
    private fun level(flute: FloatArray, notes: List<FluteSound.Played>): Float =
        notes.flatMap { note -> (note.startMs * rate / 1000 until (note.startMs + note.ms) * rate / 1000).map { abs(flute[it]) } }
            .sorted().let { it[((it.size - 1) * 0.99).toInt()] }

    /** [flute] with the metronome's click every beat, heard [latencyMs] after it is due, at four times [level]; the bar's first the higher. */
    private fun withTicks(flute: FloatArray, pulse: Pulse, latencyMs: Double, level: Float): FloatArray {
        val out = flute.copyOf()
        val clicks = ClickVariant.entries.associateWith { ClickSynth.render(it, rate) }
        var k = 0
        while (true) {
            val at = ((k * pulse.clickMs + latencyMs) * rate / 1000).toInt()
            if (at >= out.size) break
            val click = clicks.getValue(if (k % pulse.timeSignature.beatsPerBar == 0) ClickVariant.ACCENT else ClickVariant.BEAT)
            for (i in click.indices) if (at + i < out.size) out[at + i] += click[i] * 4 * level / 0.9f
            k++
        }
        return out
    }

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
}
