// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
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
     * A key must sound when it is pressed, and a quick tap is a sixteenth (125 ms at 120 a minute): every note comes
     * within 6 dB of its held level in [SPEAKS_MS] (the low notes' slow swell was cut at 12 dB down, 2026-11-28).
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
            val speaks = (0 until s.size - window step samplesOf(1)).first { s.rms(it, it + window) >= held / 2 } + window
            if (speaks > samplesOf(SPEAKS_MS)) slow += "$midi: ${speaks * 1000 / sampleRate} ms"
        }
        assertTrue(slow.joinToString(), slow.isEmpty())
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

    @Test
    fun `a glide with nothing sounding starts the note`() {
        val synth = synth()
        synth.glide(c2, 0.5f)
        assertFalse(synth.isSilent)
        assertTrue(synth.render(200).any { abs(it) > 0.1f })
    }

    private companion object {
        const val GLIDE_CHECK_MS = SustainedToneSynth.GLIDE_MS + 20

        /** Past the end of every note's loop (at most 1.43 s into a recording): a note's own steepest step is in what it played. */
        const val LOOPED_MS = 1800

        /** The slowest note, d1, speaks in about 72 ms. */
        const val SPEAKS_MS = 80
    }
}
