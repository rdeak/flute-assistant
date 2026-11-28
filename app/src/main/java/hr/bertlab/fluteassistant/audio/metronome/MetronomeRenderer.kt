// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.metronome

import hr.bertlab.fluteassistant.domain.metronome.BeatStrength
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import kotlin.math.abs

/**
 * Turns a [MetronomeConfig] into a continuous stream of PCM blocks.
 *
 * Owns the [ClickScheduler] (timeline), the two synthesised click samples, and the set of
 * clicks currently sounding ("voices"), which it mixes into each block. Clicks that overlap
 * block boundaries carry across calls. The output is scaled by [OUTPUT_GAIN] and passed through
 * [SoftLimiter] so overlapping clicks can never hard-clip.
 *
 * Pure Kotlin: the Android-specific [AudioTrackMetronomePlayer] only moves blocks into an
 * AudioTrack and turns the returned [ClickEvent]s into UI events.
 */
class MetronomeRenderer(sampleRate: Int, private val audible: Boolean = true, private val sounding: Int = Int.MAX_VALUE) {

    private class Voice(val samples: FloatArray, val gain: Float, val startFrame: Long) {
        var cursor = 0
        val finished: Boolean get() = cursor >= samples.size
    }

    private val scheduler = ClickScheduler(sampleRate)

    // Synthesised here, when the renderer is built, so the first beat finds them ready.
    private val accent = ClickSynth.render(ClickVariant.ACCENT, sampleRate)
    private val beat = ClickSynth.render(ClickVariant.BEAT, sampleRate)
    private val voices = ArrayList<Voice>(8)
    private var framePosition = 0L
    private var lastConfig: MetronomeConfig? = null

    /** The clicks materialised so far: only the first [sounding] of a session get a voice. */
    private var clicks = 0

    /**
     * Fills all of [out] with the next block of audio. The audio thread calls this for every block and
     * a click starts in very few of them, so a block with no click allocates nothing.
     * @return the clicks that start inside this block, in order.
     */
    fun render(out: FloatArray, config: MetronomeConfig): List<ClickEvent> {
        out.fill(0f)
        val blockStart = framePosition
        val blockEnd = blockStart + out.size
        var started: ArrayList<ClickEvent>? = null

        // A pure tempo change moves the upcoming click instead of waiting the old interval out.
        val previous = lastConfig
        if (previous != null && config.bpm != previous.bpm && config.timeSignature == previous.timeSignature) {
            scheduler.retime(config, notBefore = blockStart)
        }
        lastConfig = config

        // Queue every click that begins inside this block. Clicks are only materialised when
        // their block is rendered, so a meter change applies to the very next click too.
        while (scheduler.nextFrame < blockEnd) {
            val click = scheduler.next(config)
            if (click.frame >= blockStart) {
                // Told how many clicks sound (Play's count-in, since 2026-11-28), the later ones are scheduled and
                // reported as always and get no voice: a click already sounding rings out whole, and no stop from
                // outside has to fall between two clicks.
                if (clicks++ < sounding) voices += Voice(samplesFor(click.strength), gainFor(click.strength), click.frame)
                started = (started ?: ArrayList(2)).also { it += click }
            }
        }

        // Mix the active voices.
        var v = 0
        while (v < voices.size) {
            val voice = voices[v]
            var outIndex = if (voice.cursor == 0) (voice.startFrame - blockStart).toInt() else 0
            while (outIndex < out.size && !voice.finished) {
                out[outIndex++] += voice.samples[voice.cursor++] * voice.gain
            }
            if (voice.finished) voices.removeAt(v) else v++
        }

        // A silent session (Listen to me's tick switched off) keeps its clicks' times and sounds none of them.
        if (audible) for (i in out.indices) out[i] = SoftLimiter.limit(out[i] * OUTPUT_GAIN) else out.fill(0f)

        framePosition = blockEnd
        return started ?: emptyList()
    }

    private fun samplesFor(strength: BeatStrength): FloatArray = when (strength) {
        BeatStrength.STRONG -> accent
        BeatStrength.MEDIUM, BeatStrength.WEAK -> beat
    }

    private fun gainFor(strength: BeatStrength): Float = when (strength) {
        BeatStrength.STRONG -> 1.0f
        BeatStrength.MEDIUM -> 0.85f
        BeatStrength.WEAK -> 0.7f
    }

    private companion object {
        /** How loud the clicks are, in 0..1. Fixed: the app has no volume control, the phone's buttons do that. */
        const val OUTPUT_GAIN = 0.8f
    }
}

/**
 * Transparent below [KNEE]; above it the excess is compressed so the output approaches but
 * never reaches 1.0. Single clicks (peak 0.9) pass untouched; stacked clicks are tamed
 * smoothly instead of being flat-topped.
 */
object SoftLimiter {
    const val KNEE = 0.9f
    private const val SLOPE = 10f

    fun limit(sample: Float): Float {
        val magnitude = abs(sample)
        if (magnitude <= KNEE) return sample
        val excess = magnitude - KNEE
        val limited = KNEE + excess / (1f + excess * SLOPE)
        return if (sample < 0f) -limited else limited
    }
}
