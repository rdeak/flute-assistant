// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.tuner

import hr.bertlab.fluteassistant.audio.flute.FluteSamples
import hr.bertlab.fluteassistant.audio.flute.SustainedToneSynth

/**
 * Renders one note of a known length in the flute's voice: the flute's own [SustainedToneSynth] over [FluteSamples]
 * (a real flute since 2026-11-28, as the flute tab's keys), held and then faded out over
 * [SustainedToneSynth.RELEASE_MS] so that it ends in silence at the end of the length. Pure Kotlin.
 */
object ReferenceToneSynth {
    /** [durationMs] of mono float PCM at [sampleRate], as loud as a sine peaking at [amplitude] (0..1). */
    fun render(samples: FluteSamples, frequencyHz: Double, sampleRate: Int, durationMs: Int, amplitude: Float): FloatArray {
        require(frequencyHz > 0.0) { "frequency must be positive" }
        require(sampleRate > 0) { "sample rate must be positive" }
        val count = (sampleRate.toLong() * durationMs / 1000).toInt()
        val out = FloatArray(count)
        if (count == 0 || amplitude <= 0f) return out
        val synth = SustainedToneSynth(sampleRate, samples)
        synth.noteOn(frequencyHz, amplitude)
        val release = minOf(count, (sampleRate.toLong() * SustainedToneSynth.RELEASE_MS / 1000).toInt())
        val held = FloatArray(count - release).also(synth::render)
        synth.noteOff()
        val fade = FloatArray(release).also(synth::render)
        held.copyInto(out)
        fade.copyInto(out, destinationOffset = held.size)
        return out
    }
}
