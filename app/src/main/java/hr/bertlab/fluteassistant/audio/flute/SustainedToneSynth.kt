// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.SoftLimiter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The flute's voice ([FluteSamples], a real flute since 2026-11-28) for a note that does not know its length in
 * advance: [noteOn] plays the note's recording from its start (the flutist's own breath and tongue, where the tool
 * cut it) and round its loop while it is held;
 * [noteOff] fades it out over [RELEASE_MS]; a [noteOn] while a note sounds fades the old note down over
 * [RETRIGGER_MS] before the new one starts, so nothing clicks; [glide] moves a sounding note to another pitch with no
 * fade and no new attack (a joined note in Play, since 2026-11-16): the same recording plays on at the new pitch (a
 * tie, and since 2026-11-30, when a recording began to serve its neighbours too, a slur between two notes of one
 * recording), another one comes in from its loop while the old one goes, over [GLIDE_MS]. Every note sounds at its exact
 * pitch, whatever the flutist played. [render] fills PCM blocks on demand and writes zeros while [isSilent]; what it
 * writes goes through [SoftLimiter] (since the review of 2026-11-30: a glide's two notes may peak together), which a
 * held note at the app's volume stays under. Pure
 * Kotlin, one thread at a time (the player's render thread drives it through a command queue).
 */
class SustainedToneSynth(private val sampleRate: Int, private val samples: FluteSamples) {

    private enum class Stage { IDLE, SUSTAIN, RELEASE, RETRIGGER }

    private var stage = Stage.IDLE

    /** The envelope, 0..1, moved linearly per sample toward the stage's target. */
    private var level = 0.0
    private var gain = 0f
    private var voice = SampleVoice()

    /** The note a glide leaves, fading out under [voice] for [glideLeft] more samples. */
    private var leaving = SampleVoice()
    private var glideLeft = 0
    private var pendingFrequencyHz = 0.0
    private var pendingAmplitude = 0f

    private val releaseStep = 1.0 / samplesFor(RELEASE_MS)
    private val retriggerStep = 1.0 / samplesFor(RETRIGGER_MS)
    private val glideSamples = samplesFor(GLIDE_MS)

    init {
        require(sampleRate > 0) { "sample rate must be positive" }
    }

    val isSilent: Boolean get() = stage == Stage.IDLE

    /** Starts [frequencyHz] at [amplitude] (the peak of a sine as loud); while a note sounds, it takes over after a short fade. */
    fun noteOn(frequencyHz: Double, amplitude: Float) {
        require(frequencyHz > 0.0) { "frequency must be positive" }
        if (stage == Stage.IDLE || (stage == Stage.RELEASE && level < RESTART_LEVEL)) {
            start(frequencyHz, amplitude)
        } else {
            pendingFrequencyHz = frequencyHz
            pendingAmplitude = amplitude
            stage = Stage.RETRIGGER
        }
    }

    /**
     * Moves the sounding note to [frequencyHz] with its level held: no fade, no new attack. On the same recording it
     * plays on at the new pitch; on another, that one comes in from its loop over [GLIDE_MS] while the old one goes,
     * so nothing clicks. A note waiting behind a retrigger fade takes the new pitch; with nothing sounding, or a note
     * releasing, it is [noteOn] at [amplitude].
     */
    fun glide(frequencyHz: Double, amplitude: Float) {
        require(frequencyHz > 0.0) { "frequency must be positive" }
        when (stage) {
            Stage.SUSTAIN -> moveTo(frequencyHz)
            Stage.RETRIGGER -> pendingFrequencyHz = frequencyHz
            Stage.IDLE, Stage.RELEASE -> noteOn(frequencyHz, amplitude)
        }
    }

    /** Fades the sounding note out; a note waiting behind a retrigger fade is dropped. */
    fun noteOff() {
        if (stage != Stage.IDLE) stage = Stage.RELEASE
    }

    fun render(out: FloatArray) {
        for (i in out.indices) {
            if (stage == Stage.IDLE) {
                out.fill(0f, i)
                return
            }
            advanceEnvelope()
            var sample = voice.next()
            if (glideLeft > 0) {
                // The two notes are different pitches, so their powers add: an equal-power crossfade holds the level.
                val angle = HALF_PI * glideLeft / glideSamples
                sample = (sample * sin(HALF_PI - angle) + leaving.next() * sin(angle)).toFloat()
                glideLeft--
            }
            // Under the limiter's knee a note is as recorded; a glide's two notes, whose peaks may meet, never pass full scale.
            out[i] = SoftLimiter.limit((level * gain * sample).toFloat())
        }
    }

    private fun start(frequencyHz: Double, amplitude: Float) {
        voice.start(samples.noteFor(frequencyHz), frequencyHz, sampleRate, atLoop = false)
        glideLeft = 0
        gain = amplitude
        level = 1.0 // the recording brings its own rise, from silence
        stage = Stage.SUSTAIN
    }

    private fun moveTo(frequencyHz: Double) {
        val note = samples.noteFor(frequencyHz)
        if (note === voice.note) {
            voice.retune(frequencyHz, sampleRate)
            return
        }
        val gone = leaving
        leaving = voice
        voice = gone
        voice.start(note, frequencyHz, sampleRate, atLoop = true)
        glideLeft = glideSamples
    }

    private fun advanceEnvelope() {
        when (stage) {
            Stage.RELEASE -> {
                level -= releaseStep
                if (level <= 0.0) {
                    level = 0.0
                    glideLeft = 0
                    stage = Stage.IDLE
                }
            }
            Stage.RETRIGGER -> {
                level -= retriggerStep
                if (level <= 0.0) {
                    level = 0.0
                    start(pendingFrequencyHz, pendingAmplitude)
                }
            }
            Stage.SUSTAIN, Stage.IDLE -> Unit
        }
    }

    private fun samplesFor(ms: Int): Int = (sampleRate.toLong() * ms / 1000).toInt().coerceAtLeast(1)

    companion object {
        /** How long a note fades out when it ends: the tuner's and the notes game's notes too. */
        const val RELEASE_MS = 120
        const val RETRIGGER_MS = 10

        /** How long a joined note takes to come in while the one before goes. */
        const val GLIDE_MS = 30

        /** Below this a releasing note is quiet enough to restart in place of a retrigger fade. */
        private const val RESTART_LEVEL = 0.01
        private const val HALF_PI = PI / 2
    }
}
