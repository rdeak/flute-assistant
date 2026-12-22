// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.DUET_VOLUME
import hr.bertlab.fluteassistant.audio.SoftLimiter
import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.toneAmplitude
import hr.bertlab.fluteassistant.domain.perform.Levels
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.perform.PlayAsk
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hairpin
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Loudness
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Play's loudness marks through the flute's voice (spec `2026-12-09-flute-marks-and-dynamics-design.md`, "Play"; plan
 * Task 8): a level is a share of the part's volume, on a struck note and on a glided one, and the loudest marked notes
 * stay clean under the limiter. Files for the ear in `build/reports/flute-voice/` (`marked-*.wav`), `marked-limiter.txt`
 * says how much the limiter touched each.
 */
class MarkedVoiceToFileTest {

    private val rate = 48_000

    @Test
    fun `a tone command carries the ask's level, and an ask with none is as before`() {
        val a = toneAmplitude(TONE_VOLUME)
        val c4 = NoteMath.midiToFrequency(60)
        assertEquals(ToneCommand.On(c4, a), ToneCommand.of(listOf(PlayAsk.FluteOn(60)), a).commands.single())
        assertEquals(ToneCommand.Glide(c4, a), ToneCommand.of(listOf(PlayAsk.FluteGlide(60)), a).commands.single())
        assertEquals(ToneCommand.On(c4, a * 0.4f), ToneCommand.of(listOf(PlayAsk.FluteOn(60, 0.4f)), a).commands.single())
        assertEquals(ToneCommand.Glide(c4, a * 0.4f), ToneCommand.of(listOf(PlayAsk.FluteGlide(60, 0.4f)), a).commands.single())
    }

    @Test
    fun `a tone command carries the ask's swell`() {
        val a = toneAmplitude(TONE_VOLUME)
        val c4 = NoteMath.midiToFrequency(60)
        val swell = PlayAsk.Swell(0.85f, 920)
        assertEquals(ToneCommand.On(c4, a * 0.4f, swellTo = a * 0.85f, swellMs = 920), ToneCommand.of(listOf(PlayAsk.FluteOn(60, 0.4f, swell)), a).commands.single())
        assertEquals(ToneCommand.Glide(c4, a * 0.4f, swellTo = a * 0.85f, swellMs = 920), ToneCommand.of(listOf(PlayAsk.FluteGlide(60, 0.4f, swell)), a).commands.single())
    }

    /**
     * How far along from [from] to [to] the level of [swelled] stands in [window] (ms), against the same note at each:
     * while a note is held its sound is its level times the file's, and what rings beside it (a glide's room) is alike in
     * all three, so the share is the same at every sample.
     */
    private fun shareIn(swelled: FloatArray, from: FloatArray, to: FloatArray, window: IntRange): Double {
        var across = 0.0
        var along = 0.0
        for (i in window.first * (rate / 1000) until window.last * (rate / 1000)) {
            val span = (to[i] - from[i]).toDouble()
            across += (swelled[i] - from[i]) * span
            along += span * span
        }
        return across / along
    }

    @Test
    fun `a swelled note grows from its level to its swell's, evenly over its length`() {
        val a = toneAmplitude(TONE_VOLUME)
        val p = a * Levels.OF.getValue(Loudness.P)
        val f = a * Levels.OF.getValue(Loudness.F)
        val c5 = NoteMath.midiToFrequency(72)
        fun struck(amplitude: Float, swellTo: Float? = null): FloatArray {
            val synth = SustainedToneSynth(rate, appFluteSamples)
            synth.noteOn(c5, amplitude, swellTo = swellTo, swellMs = 2000)
            return FloatArray(rate * 5 / 2).also(synth::render)
        }
        val swelled = struck(p, f)
        val atP = struck(p)
        val atF = struck(f)
        assertEquals("at its start", 0.0, shareIn(swelled, atP, atF, 0..50), 0.03)
        assertEquals("halfway", 0.5, shareIn(swelled, atP, atF, 975..1025), 0.03)
        assertEquals("at its end", 1.0, shareIn(swelled, atP, atF, 1950..2000), 0.03)
        assertEquals("after it", 1.0, shareIn(swelled, atP, atF, 2100..2400), 1e-4)
    }

    @Test
    fun `a long swell reaches its level evenly, with no step at its end`() {
        // A whole note held through a fermata at 40 a minute, f > p, 12 s: its level must be where an even ramp puts it
        // right up to its end, never short of it and then snapped there in one sample.
        val a = toneAmplitude(TONE_VOLUME)
        val p = a * Levels.OF.getValue(Loudness.P)
        val f = a * Levels.OF.getValue(Loudness.F)
        val c5 = NoteMath.midiToFrequency(72)
        fun struck(amplitude: Float, swellTo: Float? = null): FloatArray {
            val synth = SustainedToneSynth(rate, appFluteSamples)
            synth.noteOn(c5, amplitude, swellTo = swellTo, swellMs = 12_000)
            return FloatArray(rate * 25 / 2).also(synth::render)
        }
        val swelled = struck(f, p)
        val atF = struck(f)
        val atP = struck(p)
        assertEquals("just before its end", 1.0 - 10.0 / 12_000, shareIn(swelled, atF, atP, 11_980..12_000), 0.002)
        assertEquals("at three quarters", 0.75, shareIn(swelled, atF, atP, 8_990..9_010), 0.002)
    }

    @Test
    fun `a struck note's swell shorter than a glide's move is never a step`() {
        // A struck note with a swell of 2 ms (no move of the level under way): the level must take a glide's 30 ms to
        // get there, as a swell that waits for a move does, and not stand at mf from its third millisecond.
        val a = toneAmplitude(TONE_VOLUME)
        val p = a * Levels.OF.getValue(Loudness.P)
        val mf = a * Levels.OF.getValue(Loudness.MF)
        fun struck(amplitude: Float, swellTo: Float? = null): FloatArray {
            val synth = SustainedToneSynth(rate, appFluteSamples)
            synth.noteOn(NoteMath.midiToFrequency(72), amplitude, swellTo = swellTo, swellMs = 2)
            return FloatArray(rate / 5).also(synth::render)
        }
        val swelled = struck(p, mf)
        val share = shareIn(swelled, struck(p), struck(mf), 3..14)
        assertTrue("a few ms in it is on its way, not there: $share", share in 0.02..0.6)
        assertEquals("after the move it is there", 1.0, shareIn(swelled, struck(p), struck(mf), 40..150), 1e-4)
    }

    @Test
    fun `a swell too short for a glide's move is never a step`() {
        // A joined sixteenth near 200 a minute: f, then p with a crescendo to mf over 20 ms, less than the glide's 30 ms move
        // to p. Once the move ends, the swell must take time of its own (a glide's) and not jump to mf in one sample.
        val a = toneAmplitude(TONE_VOLUME)
        val p = a * Levels.OF.getValue(Loudness.P)
        val mf = a * Levels.OF.getValue(Loudness.MF)
        val f = a * Levels.OF.getValue(Loudness.F)
        fun glided(amplitude: Float, swellTo: Float? = null): FloatArray {
            val synth = SustainedToneSynth(rate, appFluteSamples)
            synth.noteOn(NoteMath.midiToFrequency(72), f)
            FloatArray(rate / 2).also(synth::render)
            synth.glide(NoteMath.midiToFrequency(74), amplitude, swellTo = swellTo, swellMs = 20)
            return FloatArray(rate / 5).also(synth::render)
        }
        val share = shareIn(glided(p, mf), glided(p), glided(mf), 31..44)
        assertTrue("just after the move it is on its way, not there: $share", share in 0.02..0.6)
    }

    @Test
    fun `a glide re-issued after its crossfade keeps the swell`() {
        // c² at f, then d² (another file) at p with a swell to f, then within 10 ms on to e² (a third file) at p: the
        // second glide waits for the crossfade, and as the move to p ends the swell starts and the waiting glide is
        // re-issued at the level the line heads to, which must leave the swell going.
        val a = toneAmplitude(TONE_VOLUME)
        val p = a * Levels.OF.getValue(Loudness.P)
        val f = a * Levels.OF.getValue(Loudness.F)
        fun played(swellTo: Float?): FloatArray {
            val synth = SustainedToneSynth(rate, appFluteSamples)
            synth.noteOn(NoteMath.midiToFrequency(72), f)
            FloatArray(rate / 2).also(synth::render)
            synth.glide(NoteMath.midiToFrequency(74), p, swellTo = swellTo, swellMs = 2000)
            FloatArray(rate / 100).also(synth::render)
            synth.glide(NoteMath.midiToFrequency(77), p)
            return FloatArray(rate * 2).also(synth::render)
        }
        fun rms(x: FloatArray, from: Int, to: Int) = sqrt((from * (rate / 1000) until to * (rate / 1000)).sumOf { x[it].toDouble() * x[it] })
        val swelled = played(f)
        val plain = played(null)
        assertTrue("at first as without the swell", rms(swelled, 100, 300) / rms(plain, 100, 300) < 1.2)
        assertTrue("then louder by most of p to f", rms(swelled, 1500, 1900) / rms(plain, 1500, 1900) > 1.6)
    }

    @Test
    fun `a glided note moves to its level, then swells`() {
        val a = toneAmplitude(TONE_VOLUME)
        val p = a * Levels.OF.getValue(Loudness.P)
        val f = a * Levels.OF.getValue(Loudness.F)
        // From c² at f, slurred to d² marked p with a crescendo over it: down to p as a glide is, then the swell to f.
        fun glided(amplitude: Float, swellTo: Float? = null): FloatArray {
            val synth = SustainedToneSynth(rate, appFluteSamples)
            synth.noteOn(NoteMath.midiToFrequency(72), f)
            FloatArray(rate / 2).also(synth::render)
            synth.glide(NoteMath.midiToFrequency(74), amplitude, swellTo = swellTo, swellMs = 2000)
            return FloatArray(rate * 5 / 2).also(synth::render)
        }
        val swelled = glided(p, f)
        val atP = glided(p)
        val atF = glided(f)
        assertEquals("after the glide's move", 0.0, shareIn(swelled, atP, atF, 40..90), 0.04)
        assertEquals("halfway", 0.5, shareIn(swelled, atP, atF, 990..1040), 0.03)
        assertEquals("after it", 1.0, shareIn(swelled, atP, atF, 2100..2400), 1e-4)
        // With nothing held, a glide is a struck note, and swells as one.
        val alone = SustainedToneSynth(rate, appFluteSamples).apply { glide(NoteMath.midiToFrequency(74), p, swellTo = f, swellMs = 2000) }
        val struckAtP = SustainedToneSynth(rate, appFluteSamples).apply { noteOn(NoteMath.midiToFrequency(74), p) }
        val struckAtF = SustainedToneSynth(rate, appFluteSamples).apply { noteOn(NoteMath.midiToFrequency(74), f) }
        val (s, sp, sf) = listOf(alone, struckAtP, struckAtF).map { synth -> FloatArray(rate * 5 / 2).also(synth::render) }
        assertEquals("a glide with nothing held", 1.0, shareIn(s, sp, sf, 2100..2400), 1e-4)
    }

    @Test
    fun `another level ends a swell, a glide at the level it heads to does not`() {
        val a = toneAmplitude(TONE_VOLUME)
        val p = a * Levels.OF.getValue(Loudness.P)
        val f = a * Levels.OF.getValue(Loudness.F)
        val mp = a * Levels.OF.getValue(Loudness.MP)
        val c5 = NoteMath.midiToFrequency(72)
        fun played(then: (SustainedToneSynth) -> Unit): FloatArray {
            val synth = SustainedToneSynth(rate, appFluteSamples)
            synth.noteOn(c5, p, swellTo = f, swellMs = 2000)
            val out = FloatArray(rate * 3)
            FloatArray(rate / 2).also(synth::render).copyInto(out)
            then(synth)
            FloatArray(rate * 5 / 2).also(synth::render).copyInto(out, rate / 2)
            return out
        }
        fun held(amplitude: Float) = SustainedToneSynth(rate, appFluteSamples).run {
            noteOn(c5, amplitude)
            FloatArray(rate * 3).also(::render)
        }
        // Retuned to the same file at mp half a second in: it moves to mp and stays there.
        val ended = played { it.glide(c5, mp) }
        assertEquals("another level ends it", 0.0, shareIn(ended, held(mp), held(f), 1000..2500), 1e-4)
        // A glide at f, where the swell heads: it swells on, halfway at a second, to f by its end.
        val goesOn = played { it.glide(c5, f) }
        assertEquals("a glide at its target leaves it", 0.5, shareIn(goesOn, held(p), held(f), 975..1025), 0.03)
        assertEquals("to its end", 1.0, shareIn(goesOn, held(p), held(f), 2100..2900), 1e-4)
        // A swell still waiting behind a glide's move ends at another level too, and the re-issue of a waiting glide (its
        // own level again) leaves it waiting.
        fun afterF(then: (SustainedToneSynth) -> Unit): FloatArray = SustainedToneSynth(rate, appFluteSamples).run {
            noteOn(c5, f)
            FloatArray(rate / 2).also(::render)
            then(this)
            FloatArray(rate * 5 / 2).also(::render)
        }
        val atMp = afterF { it.glide(c5, mp) }
        val atF = afterF { it.glide(c5, f) }
        val waitingEnded = afterF { it.glide(c5, p, swellTo = f, swellMs = 2000); it.glide(c5, mp) }
        assertEquals("a waiting swell ends", 0.0, shareIn(waitingEnded, atMp, atF, 500..2400), 1e-4)
        val atP = afterF { it.glide(c5, p) }
        val reissued = afterF { it.glide(c5, p, swellTo = f, swellMs = 2000); it.glide(c5, p) }
        assertEquals("a re-issue keeps it", 0.5, shareIn(reissued, atP, atF, 990..1040), 0.03)
    }

    @Test
    fun `a glided note takes its level`() {
        val a = toneAmplitude(TONE_VOLUME)
        fun glidedTo(amplitude: Float): Double {
            val synth = SustainedToneSynth(rate, appFluteSamples)
            synth.noteOn(NoteMath.midiToFrequency(72), a)
            FloatArray(rate).also(synth::render)
            synth.glide(NoteMath.midiToFrequency(74), amplitude)
            FloatArray(rate / 2).also(synth::render)
            val held = FloatArray(rate / 2).also(synth::render)
            return sqrt(held.sumOf { it.toDouble() * it } / held.size)
        }
        val ff = glidedTo(a)
        val pp = glidedTo(a * Levels.OF.getValue(Loudness.PP))
        val ratio = pp / ff
        assertTrue("pp against ff on a glide: $ratio", ratio in 0.2..0.4)
    }

    @Test
    fun `the loudest marked tunes stay clean under the limiter`() {
        val folder = File("build/reports/flute-voice").apply { mkdirs() }
        val report = StringBuilder()
        // Accented notes at ff, each glided to from the one before, from c¹ (D4 to E4 is where a glide's two notes met at
        // 1.04, the review of 2026-11-30) to e³; then a crescendo from p into ff, struck.
        val ff = listOf(60, 62, 64, 65, 67, 69, 71, 72, 74, 76, 77, 79, 81, 83, 84, 86, 88).mapIndexed { i, midi ->
            n(midi, 4, slurred = i > 0).copy(marks = Marks(setOf(Articulation.ACCENT), loudness = if (i == 0) Loudness.FF else null))
        }
        val crescendo = listOf(60, 62, 64, 65, 67, 69, 71, 72).mapIndexed { i, midi ->
            n(midi, 4).copy(marks = Marks(loudness = if (i == 0) Loudness.P else null, hairpin = if (i == 0) Hairpin.CRESCENDO else null))
        } + n(74, 8).copy(marks = Marks(loudness = Loudness.FF))
        for ((name, tune) in listOf("ff-glides" to ff, "crescendo" to crescendo)) {
            for ((volumeName, volume) in listOf("solo" to TONE_VOLUME, "duet" to DUET_VOLUME)) {
                val (played, cleanDb) = play(tune, volume, "$name-$volumeName", report)
                assertTrue("$name at $volumeName: the limiter bends the sound, only ${"%.1f".format(cleanDb)} dB under it", cleanDb >= CLEAN_DB)
                assertTrue("$name is silent", played.any { abs(it) > 0.05f })
                writeWav(File(folder, "marked-$name-$volumeName.wav"), played, rate)
            }
        }
        File(folder, "marked-limiter.txt").writeText(report.toString())
    }

    @Test
    fun `the long-note exercise swells and stays clean, written for the ear`() {
        // c² p < (a whole note), then c² f > (a whole note), then c² p: each hairpin over one note, so each swells within it.
        val folder = File("build/reports/flute-voice").apply { mkdirs() }
        val report = StringBuilder()
        val tune = listOf(
            n(72, 16).copy(marks = Marks(loudness = Loudness.P, hairpin = Hairpin.CRESCENDO)),
            n(72, 16).copy(marks = Marks(loudness = Loudness.F, hairpin = Hairpin.DIMINUENDO)),
            n(72, 4).copy(marks = Marks(loudness = Loudness.P)),
        )
        for ((volumeName, volume) in listOf("solo" to TONE_VOLUME, "duet" to DUET_VOLUME)) {
            val (played, cleanDb) = play(tune, volume, "swell-$volumeName", report)
            assertTrue("the swell at $volumeName: only ${"%.1f".format(cleanDb)} dB under the limiter", cleanDb >= CLEAN_DB)
            // At 120 a whole note is 2 s: against the same tune with no hairpin (p, f, p, steps), the first grows from p to
            // near f and the second fades from f to near p (the final review of the swell: the files once held only the
            // steps, as this helper dropped the swell). Each against the steps, as the flute's own note fades as it goes.
            val (stepped, _) = play(tune.map { it.copy(marks = it.marks.copy(hairpin = null)) }, volume, "steps-$volumeName", StringBuilder())
            fun db(x: FloatArray, fromMs: Int, toMs: Int): Double {
                val window = x.copyOfRange(fromMs * (rate / 1000), toMs * (rate / 1000))
                return 20 * log10(sqrt(window.sumOf { it.toDouble() * it } / window.size))
            }
            fun over(fromMs: Int, toMs: Int) = db(played, fromMs, toMs) - db(stepped, fromMs, toMs)
            assertEquals("the crescendo's start at $volumeName", 0.0, over(50, 250), 1.0)
            assertTrue("the crescendo at $volumeName: ${"%.1f".format(over(1600, 1800))} dB over p", over(1600, 1800) >= 4.0)
            assertEquals("the diminuendo's start at $volumeName", 0.0, over(2050, 2250), 1.0)
            assertTrue("the diminuendo at $volumeName: ${"%.1f".format(-over(3600, 3800))} dB under f", over(3600, 3800) <= -4.0)
            writeWav(File(folder, "marked-swell-$volumeName.wav"), played, rate)
        }
        File(folder, "marked-swell-limiter.txt").writeText(report.toString())
    }

    /** [tune] as Play sounds it at [volume], through the app's own moments and commands; and how clean the limiter left it. */
    private fun play(tune: List<LineItem>, volume: Float, name: String, report: StringBuilder): Pair<FloatArray, Double> {
        val synth = SustainedToneSynth(rate, appFluteSamples)
        val performance = Performance.of(tune, PianoPart.EMPTY, Pulse(120), Duration.ZERO)
        val out = FloatArray(((performance.lengthMs + ROOM_MS) * (rate / 1000)).toInt())
        var at = 0
        fun renderTo(ms: Long) {
            val until = (ms * (rate / 1000)).toInt().coerceAtMost(out.size)
            if (until <= at) return
            val block = FloatArray(until - at).also(synth::render)
            block.copyInto(out, at)
            at = until
        }
        for (moment in performance.moments) {
            renderTo(moment.atMs)
            for (command in ToneCommand.of(moment.asks, toneAmplitude(volume)).commands) {
                when (command) {
                    is ToneCommand.On -> synth.noteOn(command.frequencyHz, command.amplitude, swellTo = command.swellTo, swellMs = command.swellMs)
                    is ToneCommand.Glide -> synth.glide(command.frequencyHz, command.amplitude, command.swellTo, command.swellMs)
                    ToneCommand.Off -> synth.noteOff()
                    else -> error("no piano here: $command")
                }
            }
        }
        renderTo(performance.lengthMs + ROOM_MS)
        // The synth limits what it writes: the sum before it is the limiter's curve undone, sample by sample.
        var signal = 0.0
        var changed = 0.0
        var over = 0
        for (v in out) {
            val before = unlimited(v)
            if (abs(before) > SoftLimiter.KNEE) over++
            signal += before.toDouble() * before
            changed += (v - before).toDouble() * (v - before)
        }
        val cleanDb = if (changed == 0.0) Double.POSITIVE_INFINITY else 10 * log10(signal / changed)
        report.append(String.format(Locale.ROOT, "%s: %.3f%% of samples over the knee, what it changed %.1f dB under the sound%n", name, 100.0 * over / out.size, cleanDb))
        return out to cleanDb
    }

    /** The sample that [SoftLimiter.limit] made [limited]: the same under its knee, above it found by halving. */
    private fun unlimited(limited: Float): Float {
        val magnitude = abs(limited)
        if (magnitude <= SoftLimiter.KNEE) return limited
        var low = SoftLimiter.KNEE
        var high = 100f
        repeat(60) {
            val mid = (low + high) / 2
            if (SoftLimiter.limit(mid) < magnitude) low = mid else high = mid
        }
        return if (limited < 0f) -low else low
    }

    private companion object {
        /** What the limiter changes stays this far under the sound, as `PianoToFileTest`'s `CLEAN_DB`: under it a bent attack can crackle. */
        const val CLEAN_DB = 40.0

        /** After the last note its room rings out. */
        const val ROOM_MS = 2500L
    }
}
