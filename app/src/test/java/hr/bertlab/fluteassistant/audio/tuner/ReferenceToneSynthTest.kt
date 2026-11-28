// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import hr.bertlab.fluteassistant.audio.flute.appFluteSamples
import hr.bertlab.fluteassistant.audio.flute.assertEveryNoteInTune
import hr.bertlab.fluteassistant.audio.flute.centsHeard
import hr.bertlab.fluteassistant.audio.flute.rms
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/** The tuner's note and the notes game's notes, in the recorded flute's voice since 2026-11-28. */
class ReferenceToneSynthTest {

    private val sampleRate = 48_000

    private fun render(frequencyHz: Double, durationMs: Int, amplitude: Float = 0.5f) =
        ReferenceToneSynth.render(appFluteSamples, frequencyHz, sampleRate, durationMs, amplitude)

    @Test
    fun `length follows the duration`() {
        assertEquals(96_000, render(440.0, durationMs = 2000).size)
        assertEquals(43_200, render(440.0, durationMs = 900).size)
    }

    @Test
    fun `starts and ends in silence and is as loud as a sine of the amplitude`() {
        val samples = render(440.0, durationMs = 2000)
        assertEquals(0f, samples.first(), 1e-3f)
        assertEquals(0f, samples.last(), 1e-3f)
        assertEquals(0.5 / sqrt(2.0), samples.rms(sampleRate / 2, sampleRate * 3 / 2), 0.5 / sqrt(2.0) * 0.15)
    }

    /** The tuner's note is what a child tunes to: the tuner must read it at 0 cents, every note of the flute. */
    @Test
    fun `every note is at its exact pitch, as the tuner hears it`() {
        assertEveryNoteInTune { midi -> centsHeard(render(NoteMath.midiToFrequency(midi), durationMs = 2000), sampleRate, midi, 500, 1800) }
    }

    @Test
    fun `at another output rate it is still at its pitch`() {
        val at44 = ReferenceToneSynth.render(appFluteSamples, NoteMath.midiToFrequency(71), 44_100, 2000, 0.5f)
        assertEquals(0.0, centsHeard(at44, 44_100, 71, 500, 1800).average(), 1.5)
    }

    @Test
    fun `silent when the amplitude is zero`() {
        assertTrue(render(440.0, 200, amplitude = 0f).all { it == 0f })
    }
}
