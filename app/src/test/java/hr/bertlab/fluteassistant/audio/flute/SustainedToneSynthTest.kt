// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.SoftLimiter
import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.toneAmplitude
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The flute's voice since 2026-11-28: the recorded flute ([appFluteSamples]), held, joined, taken over and let go. */
class SustainedToneSynthTest {

    private val sampleRate = 48_000
    private val c2 = NoteMath.midiToFrequency(72)
    private val g2 = NoteMath.midiToFrequency(79)
    private val h1 = NoteMath.midiToFrequency(71)

    private fun synth() = SustainedToneSynth(sampleRate, appFluteSamples)

    private fun SustainedToneSynth.render(ms: Int) = renderMs(sampleRate, ms)

    private fun samplesOf(ms: Int) = sampleRate * ms / 1000

    @Test
    fun `silent until a note starts`() {
        val synth = synth()
        assertTrue(synth.isSilent)
        assertTrue(synth.render(100).all { it == 0f })
    }

    @Test
    fun `a note speaks from silence and is as loud as a sine of its amplitude`() {
        val synth = synth()
        synth.noteOn(c2, 0.5f)
        val s = synth.render(2000)
        assertTrue(abs(s[0]) < 1e-3f)
        assertTrue("speaks within 150 ms", s.rms(samplesOf(100), samplesOf(150)) > 0.5 / sqrt(2.0) / 2)
        val held = s.rms(samplesOf(500), s.size)
        assertEquals(0.5 / sqrt(2.0), held, 0.5 / sqrt(2.0) * 0.15)
        assertFalse(synth.isSilent)
    }

    /**
     * A key must sound when it is pressed, and a quick tap is a sixteenth (125 ms at 120 a minute): every note is
     * within 3 dB of its held level in [SPEAKS_MS]. The notes start as the flutist tongued them (Ixox Flute, since
     * 2026-11-30), which in the first octave takes some 60 ms; a recording that swells for longer starts later in
     * its swell (`tools/FluteSamples.java`). The Iowa flute's own starts, 100 ms and more, were "not crisp".
     */
    @Test
    fun `every note speaks at once`() {
        val slow = mutableListOf<String>()
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val synth = synth()
            synth.noteOn(NoteMath.midiToFrequency(midi), 0.5f)
            val s = synth.render(1800)
            val held = s.rms(samplesOf(1000), s.size)
            val window = samplesOf(10)
            val speaks = (0 until s.size - window step samplesOf(1)).first { s.rms(it, it + window) >= held / sqrt(2.0) } + window
            if (speaks > samplesOf(SPEAKS_MS)) slow += "$midi: ${speaks * 1000 / sampleRate} ms"
        }
        assertTrue(slow.joinToString(), slow.isEmpty())
    }

    /**
     * But not all at once: a note at its level in 20 ms with nothing under it is a struck note, and the user heard
     * quick taps of such a cut (the Iowa flute's, 2026-11-28) as a piano. A tongued note comes over some tens of ms:
     * over its first 15 ms every note is more than [SOFT_DB] under its held level.
     */
    @Test
    fun `no note starts like a struck one`() {
        val struck = mutableListOf<String>()
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val synth = synth()
            synth.noteOn(NoteMath.midiToFrequency(midi), 0.5f)
            val s = synth.render(1800)
            val under = 20 * log10(s.rms(samplesOf(1000), s.size) / s.rms(0, samplesOf(15)))
            if (under < SOFT_DB) struck += "$midi: %.1f dB under".format(Locale.ROOT, under)
        }
        assertTrue(struck.joinToString("; "), struck.isEmpty())
    }

    /**
     * A tongued note begins on a burst of breath: in a flutist's short note the noise between the partials stands 21
     * to 23 dB under the tone for its first 30 ms and some 30 dB under after, and a note with none is a key's. The
     * recordings keep the flutist's own: over the first 30 ms the noise stands nearer the tone than in the held
     * note, by [BREATH_DB] or more for the middle one of the 37 notes. Not every note by itself: how breathy a held
     * note is moves one note's figure by 10 dB.
     */
    @Test
    fun `the notes start on a breath`() {
        val nearer = (FluteSamples.LOWEST..FluteSamples.HIGHEST).map { midi ->
            val frequency = NoteMath.midiToFrequency(midi)
            val synth = synth()
            synth.noteOn(frequency, 0.5f)
            val s = synth.render(1800)
            s.noiseUnderToneDb(listOf(0), frequency) - s.noiseUnderToneDb((1000..1600 step 200).map(::samplesOf), frequency)
        }
        val middle = nearer.sorted()[nearer.size / 2]
        assertTrue(
            "the middle note's breath: %.1f dB; each note's: %s".format(Locale.ROOT, middle, nearer.joinToString { "%.1f".format(Locale.ROOT, it) }),
            middle >= BREATH_DB,
        )
    }

    /**
     * The noise against the tone, in dB, over the 30 ms windows that start at [starts]: the Hann-windowed stretch's
     * power from 150 Hz to 8 kHz, read every half bin, between the partials of [frequencyHz] (further than 2.5 bins
     * from each) against that within them, the noise counted as if it filled the partials' room too.
     */
    private fun FloatArray.noiseUnderToneDb(starts: List<Int>, frequencyHz: Double): Double {
        val n = samplesOf(30)
        val binHz = sampleRate.toDouble() / n
        val windowed = DoubleArray(n)
        var tone = 0.0
        var noise = 0.0
        var between = 0
        var all = 0
        for (start in starts) {
            for (i in 0 until n) windowed[i] = this[start + i] * (0.5 - 0.5 * cos(2 * PI * i / (n - 1)))
            var hz = 150.0
            while (hz < 8000.0) {
                val power = windowed.powerAt(2 * PI * hz / sampleRate)
                val partial = (hz / frequencyHz).roundToInt().coerceAtLeast(1) * frequencyHz
                all++
                if (abs(hz - partial) <= 2.5 * binHz) {
                    tone += power
                } else {
                    noise += power
                    between++
                }
                hz += binHz / 2
            }
        }
        return 10 * log10(noise * all / between / tone)
    }

    /** The power of a stretch at [omega] radians a sample: the stretch against a turning pointer, turned a step a sample. */
    private fun DoubleArray.powerAt(omega: Double): Double {
        val stepRe = cos(omega)
        val stepIm = sin(omega)
        var pointerRe = 1.0
        var pointerIm = 0.0
        var re = 0.0
        var im = 0.0
        for (x in this) {
            re += x * pointerRe
            im += x * pointerIm
            val turned = pointerRe * stepRe - pointerIm * stepIm
            pointerIm = pointerRe * stepIm + pointerIm * stepRe
            pointerRe = turned
        }
        return re * re + im * im
    }

    /** The recordings last about a second; a key is held for as long as the child likes, round the note's loop. */
    @Test
    fun `a held note sounds on at its level for as long as it is held`() {
        for (midi in listOf(60, 66, 71, 77, 84, 91, 96)) {
            val synth = synth()
            synth.noteOn(NoteMath.midiToFrequency(midi), 0.5f)
            val s = synth.render(6000)
            val mean = s.rms(samplesOf(500), s.size)
            for (start in samplesOf(500) until s.size - samplesOf(50) step samplesOf(50)) {
                val window = s.rms(start, start + samplesOf(50))
                assertTrue("$midi at ${start * 1000 / sampleRate} ms: $window against $mean", window > mean / 2 && window < mean * 2)
            }
        }
    }

    /** What a child hears and what the tuner shows must agree: every note at its exact pitch, the flutist's put right. */
    @Test
    fun `every note sounds at its exact pitch, as the tuner hears it`() {
        assertEveryNoteInTune { midi ->
            val synth = synth()
            synth.noteOn(NoteMath.midiToFrequency(midi), 0.5f)
            centsHeard(synth.render(3000), sampleRate, midi, fromMs = 600, untilMs = 3000)
        }
    }

    /** The loop's jump back is crossfaded in the recording: it is never a step the note does not make by itself. */
    @Test
    fun `no click where a note goes round its loop`() {
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val note = appFluteSamples.note(midi)
            val voice = SampleVoice()
            voice.start(note, NoteMath.midiToFrequency(midi), sampleRate, atLoop = false)
            val step = NoteMath.midiToFrequency(midi) / note.pitchHz * note.sampleRate / sampleRate
            val out = FloatArray(((note.loopEnd + 3 * note.loopLength) / step).toInt()) { voice.next() }
            val jumps = (0..3).map { ((note.loopEnd + it * note.loopLength) / step).toInt() }.filter { it + 3 < out.size }
            val atJumps = jumps.maxOf { out.largestStep(it - 3, it + 3) }
            val inside = out.largestStep((note.loopStart / step).toInt(), jumps.first() - 3)
            assertTrue("$midi: $atJumps at the loop, $inside inside it", atJumps <= inside)
        }
    }

    @Test
    fun `fades out after note off and reports silence`() {
        val synth = synth()
        synth.noteOn(c2, 0.5f)
        synth.render(500)
        synth.noteOff()
        val t = synth.render(SustainedToneSynth.RELEASE_MS + 10)
        assertTrue(abs(t.last()) < 1e-3f)
        assertTrue(synth.isSilent)
        assertTrue(synth.render(50).all { it == 0f })
    }

    @Test
    fun `a new note takes over at its own pitch`() {
        val synth = synth()
        synth.noteOn(c2, 0.5f)
        synth.render(300)
        synth.noteOn(g2, 0.5f)
        val u = synth.render(1500)
        val cents = centsHeard(u, sampleRate, 79, fromMs = 600, untilMs = 1500)
        assertEquals(0.0, cents.average(), 1.5)
    }

    /** Every playback note starts this way: 80 ms into the previous note's 120 ms release. */
    @Test
    fun `no step when a new note starts during the release`() {
        val synth = synth()
        synth.noteOn(h1, 0.5f)
        val a = synth.render(LOOPED_MS)
        synth.noteOff()
        val b = synth.render(80)
        synth.noteOn(g2, 0.5f)
        val c = synth.render(LOOPED_MS)
        val x = a + b + c
        val own = maxOf(a.largestStep(), c.largestStep())
        assertTrue("largest step ${x.largestStep(a.size - 10, a.size + b.size + 10)} over $own", x.largestStep(a.size - 10, a.size + b.size + 10) <= own)
    }

    @Test
    fun `no step at note on, note off or a new note while sounding`() {
        val synth = synth()
        synth.noteOn(h1, 0.5f)
        val a = synth.render(LOOPED_MS)
        synth.noteOn(g2, 0.5f)
        val b = synth.render(LOOPED_MS)
        synth.noteOff()
        val c = synth.render(300)
        val x = a + b + c
        // Steeper than both notes' own steepest would be a click: the old note fades for 10 ms, the new one speaks from silence.
        val own = maxOf(a.largestStep(1, a.size), b.largestStep(samplesOf(50), b.size))
        assertTrue("first sample ${x[0]}", abs(x[0]) < 1e-3f)
        assertTrue("at the takeover ${x.largestStep(a.size - 10, a.size + samplesOf(50))} over $own", x.largestStep(a.size - 10, a.size + samplesOf(50)) <= own)
        assertTrue("at note off ${c.largestStep()} over $own", c.largestStep() <= own)
        assertTrue(abs(c.last()) < 1e-3f)
    }

    // ---- The glide (2026-11-16): a joined note in Play changes pitch with no new attack ----

    @Test
    fun `a glide moves the pitch with the level held`() {
        val synth = synth()
        synth.noteOn(c2, 0.5f)
        val before = synth.render(800)
        synth.glide(g2, 0.5f)
        val after = synth.render(1000)
        val level = before.rms(samplesOf(500), before.size)
        // No new attack: every 5 ms from the glide on is within 3 dB of the note before (a retrigger fades to nothing first).
        for (start in 0 until samplesOf(200) step samplesOf(5)) {
            val window = after.rms(start, start + samplesOf(5))
            assertTrue("level held at ${start * 1000 / sampleRate} ms: $window against $level", window > level / sqrt(2.0) && window < level * sqrt(2.0))
        }
        val joined = before + after
        val own = maxOf(before.largestStep(samplesOf(500), before.size), after.largestStep(samplesOf(100), after.size))
        assertTrue("no jump at the glide", joined.largestStep(before.size - 10, before.size + samplesOf(GLIDE_CHECK_MS)) <= own)
        assertEquals(0.0, centsHeard(after, sampleRate, 79, fromMs = 100, untilMs = 1000).average(), 1.5)
        assertFalse(synth.isSilent)
    }

    /** A tie: one sound, the same recording playing on. */
    @Test
    fun `a glide to the same note changes nothing`() {
        val held = synth().apply { noteOn(h1, 0.5f) }.render(1000)
        val tied = synth().apply { noteOn(h1, 0.5f) }
        val first = tied.render(500)
        tied.glide(h1, 0.5f)
        assertArrayEquals(held, first + tied.render(500), 0f)
    }

    /**
     * Two notes sound together in a glide and their peaks may meet (the review of 2026-11-30: D4 to E4 reached 1.04 at
     * the app's own volume, which the output cuts flat): the voice never passes full scale. Every pair of notes up to
     * an octave apart, joined at six moments each.
     */
    @Test
    fun `a glide never passes full scale`() {
        val amplitude = toneAmplitude(TONE_VOLUME)
        val random = java.util.Random(1)
        var loudest = 0f
        var loudestPair = ""
        for (from in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            for (to in maxOf(FluteSamples.LOWEST, from - 12)..minOf(FluteSamples.HIGHEST, from + 12)) {
                if (to == from) continue
                repeat(6) {
                    val synth = synth()
                    synth.noteOn(NoteMath.midiToFrequency(from), amplitude)
                    synth.render(FloatArray(sampleRate / 2 + random.nextInt(4000)))
                    synth.glide(NoteMath.midiToFrequency(to), amplitude)
                    val glide = FloatArray(samplesOf(GLIDE_CHECK_MS)).also(synth::render)
                    val peak = glide.maxOf { abs(it) }
                    if (peak > loudest) {
                        loudest = peak
                        loudestPair = "$from to $to"
                    }
                }
            }
        }
        assertTrue("the loudest glide, $loudestPair, peaks at $loudest", loudest < 1f)
    }

    /** At the app's own volume a held note is under the limiter's knee: it sounds exactly as its recording does. */
    @Test
    fun `a held note at the app's volume is not touched by the limiter`() {
        val amplitude = toneAmplitude(TONE_VOLUME)
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val held = synth().apply { noteOn(NoteMath.midiToFrequency(midi), amplitude) }.render(LOOPED_MS)
            assertTrue("$midi peaks at ${held.maxOf { abs(it) }}", held.maxOf { abs(it) } <= SoftLimiter.KNEE)
        }
    }

    @Test
    fun `a glide with nothing sounding starts the note`() {
        val synth = synth()
        synth.glide(c2, 0.5f)
        assertFalse(synth.isSilent)
        assertTrue(synth.render(200).any { abs(it) > 0.1f })
    }

    private companion object {
        const val GLIDE_CHECK_MS = SustainedToneSynth.GLIDE_MS + 20

        /** Past the end of every note's loop (at most 1.53 s into a recording, and a semitone under it 1.62 s): a note's own steepest step is in what it played. */
        const val LOOPED_MS = 1800

        /** The slowest notes, the first octave's, are within 3 dB of their level some 60 ms in. */
        const val SPEAKS_MS = 70

        /** How far under its held level a note's first 15 ms are at the least: a 20 ms rise's are 5 to 9 dB under. */
        const val SOFT_DB = 12.0

        /** How much nearer the tone the noise stands in the first 30 ms than while a note is held, for the middle note of them all. */
        const val BREATH_DB = 6.0
    }
}
