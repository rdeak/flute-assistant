// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

/** The piano's voice: the app's own files (`src/main/assets/piano`) played as the flute's stream plays them. */
class PianoSynthTest {

    private val rate = 48_000

    @Test
    fun `the files are at most 5 MB`() {
        val files = File("src/main/assets/${PianoSamples.FOLDER}").walk().filter { it.isFile }.toList()
        assertTrue("no piano files", files.any { it.name.endsWith(".wav") })
        assertTrue(files.sumOf { it.length() } <= 5_000_000)
    }

    /** A real piano's tuning is stretched: its lowest and highest notes stand further from the tempered pitch. */
    @Test
    fun `every note is in tune`() {
        for (midi in PianoSamples.LOWEST..PianoSamples.HIGHEST) {
            val synth = PianoSynth(rate, appPianoSamples)
            synth.noteOn(midi)
            val played = synth.renderMs(rate, 700)
            val cents = centsOff(played, midi)
            val allowed = if (midi in 36..96) 20.0 else 50.0
            assertTrue("$midi is ${"%.1f".format(cents)} cents off", abs(cents) <= allowed)
        }
    }

    @Test
    fun `24 notes sound at once and a 25th fades the oldest`() {
        val notes = (40 until 40 + PianoSynth.VOICES + 1).toList()
        val all = PianoSynth(rate, appPianoSamples)
        val allButFirst = PianoSynth(rate, appPianoSamples)
        val first = PianoSynth(rate, appPianoSamples)
        notes.dropLast(1).forEach(all::noteOn)
        notes.drop(1).dropLast(1).forEach(allButFirst::noteOn)
        first.noteOn(notes.first())
        // 24 at once: none has given way, so the first is still all there.
        val before = all.renderMs(rate, 200)
        val othersBefore = allButFirst.renderMs(rate, 200)
        val firstBefore = first.renderMs(rate, 200)
        for (i in before.indices) assertEquals(othersBefore[i] + firstBefore[i], before[i], 1e-5f)

        all.noteOn(notes.last())
        allButFirst.noteOn(notes.last())
        val window = SustainedToneSynth.HUSH_MS + 50
        val after = all.renderMs(rate, window)
        val othersAfter = allButFirst.renderMs(rate, window)
        val firstAlone = first.renderMs(rate, window)
        val fading = FloatArray(after.size) { after[it] - othersAfter[it] }
        // It fades: no step of what is left of it larger than its own, and then it is gone.
        val ownStep = maxStep(firstAlone) + firstAlone.maxOf { abs(it) } / (rate * SustainedToneSynth.HUSH_MS / 1000)
        assertTrue("the oldest was cut", maxStep(fading) <= ownStep + 1e-5f)
        assertTrue("the oldest did not fade", fading.take(rate / 100).any { abs(it) > 1e-3f })
        val gone = rate * (SustainedToneSynth.HUSH_MS + 10) / 1000
        for (i in gone until after.size) assertEquals("at $i", 0f, fading[i], 1e-5f)
    }

    @Test
    fun `a note let go is silent within 300 ms, and not before 150`() {
        val synth = PianoSynth(rate, appPianoSamples)
        synth.noteOn(60)
        synth.renderMs(rate, 500)
        synth.noteOff(60)
        val after = synth.renderMs(rate, 400)
        val ms = rate / 1000
        assertTrue("silent before 150 ms", after.copyOfRange(140 * ms, 150 * ms).any { abs(it) > 1e-6f })
        assertTrue("still sounding at 300 ms", after.copyOfRange(300 * ms, after.size).all { it == 0f })
        assertTrue(synth.isSilent)
    }

    @Test
    fun `allOff and hush leave it silent`() {
        val chord = listOf(48, 52, 55, 60, 64)
        val ms = rate / 1000

        val letGo = PianoSynth(rate, appPianoSamples)
        chord.forEach(letGo::noteOn)
        letGo.renderMs(rate, 300)
        letGo.allOff()
        val afterAllOff = letGo.renderMs(rate, 400)
        assertTrue(afterAllOff.copyOfRange(300 * ms, afterAllOff.size).all { it == 0f })
        assertTrue(letGo.isSilent)

        val hushed = PianoSynth(rate, appPianoSamples)
        chord.forEach(hushed::noteOn)
        hushed.renderMs(rate, 300)
        hushed.hush()
        val afterHush = hushed.renderMs(rate, SustainedToneSynth.HUSH_MS + 50)
        assertTrue(afterHush.copyOfRange((SustainedToneSynth.HUSH_MS + 10) * ms, afterHush.size).all { it == 0f })
        assertTrue(hushed.isSilent)
    }

    @Test
    fun `a note struck again sounds once more and one noteOff ends it`() {
        val synth = PianoSynth(rate, appPianoSamples)
        synth.noteOn(60)
        val first = synth.renderMs(rate, 1000)
        synth.noteOn(60)
        val again = synth.renderMs(rate, 100)
        val ms = rate / 1000
        assertTrue("no new strike", rms(again, 0, 50 * ms) > 1.5 * rms(first, 950 * ms, 1000 * ms))
        synth.noteOff(60)
        val after = synth.renderMs(rate, 400)
        assertTrue(after.copyOfRange(300 * ms, after.size).all { it == 0f })
        assertTrue(synth.isSilent)
    }

    /**
     * How far from [midi] [played] sounds, in cents, from 100 to 600 ms: where the partial is strongest near the note's
     * own (its second for the lowest notes, whose first is faint), to a tenth of a cent. It looks a semitone and a half
     * either side: a key played from the wrong file shows its whole error.
     */
    private fun centsOff(played: FloatArray, midi: Int): Double {
        val from = rate / 10
        val length = rate / 2
        val partial = if (midi < 36) 2 else 1
        val hz = 440.0 * 2.0.pow((midi - 69) / 12.0) * partial
        fun power(cents: Double): Double {
            val omega = 2 * PI * hz * 2.0.pow(cents / 1200) / rate
            val coefficient = 2 * cos(omega)
            var s1 = 0.0
            var s2 = 0.0
            for (n in 0 until length) {
                val window = 0.5 - 0.5 * cos(2 * PI * n / length)
                val s0 = played[from + n] * window + coefficient * s1 - s2
                s2 = s1
                s1 = s0
            }
            return s1 * s1 + s2 * s2 - coefficient * s1 * s2
        }
        var best = (-150..150 step 5).maxBy { power(it.toDouble()) }.toDouble()
        best = (-50..50).map { best + it / 10.0 }.maxBy { power(it) }
        return best
    }

    private fun maxStep(x: FloatArray): Float = (1 until x.size).maxOf { abs(x[it] - x[it - 1]) }

    private fun rms(x: FloatArray, from: Int, to: Int): Double = sqrt((from until to).sumOf { x[it].toDouble() * x[it] } / (to - from))
}
