// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.DUET_VOLUME
import hr.bertlab.fluteassistant.audio.toneAmplitude
import kotlin.math.pow

/**
 * How loud the piano is against the flute: a middle C struck, over its first half second, is this much of the flute's
 * held note in a tune with a piano ([DUET_VOLUME]). The piano is softer than the flute. On the phone's own speaker
 * (2026-12-09) the user was between 0.5 and 0.7 and asked for a recommendation: 0.5, because a piano with both hands
 * under the flute stays clean at 0.5 only (`PianoToFileTest`), and a right hand sounds louder on that speaker than the
 * left hand they heard.
 */
const val PIANO_LEVEL = 0.5f

/**
 * The piano's voice ([PianoSamples]) beside the flute's, in the flute's stream: [noteOn] strikes a key, which rings
 * down its file as a held piano key does, until [noteOff] lets it go (it dies away in [RELEASE_MS], as a damper stops a
 * string: there is no pedal). A key struck while it still sounds is struck again: the sounding one is let go, and one
 * [noteOff] ends the new one. [VOICES] keys sound at once; one more fades the oldest out over the hush's time in a
 * spare slot, so nothing is cut where it stands. [allOff] lets every key go; [hush] fades everything to nothing in
 * [SustainedToneSynth.HUSH_MS] (the microphone is about to listen, the tab is left).
 *
 * Every key sounds from the file that plays it, at the rate that moves the file's own key to it: the piano's tuning is
 * FluidSynth's, stretched at its ends as a real piano's. Until the files are read nothing sounds. [addTo] adds the piano
 * to a block the flute has rendered; the stream limits the sum. Pure Kotlin, nothing allocated once built, one thread
 * at a time (the flute's render thread).
 */
class PianoSynth(private val sampleRate: Int, private val samples: PianoSamples, level: Float = PIANO_LEVEL) {

    private val amplitude = toneAmplitude(DUET_VOLUME) * level
    private val voices = Array(SLOTS) { Voice() }
    private var live = 0
    private var born = 0L
    private val hushStep = 1.0 / samplesFor(SustainedToneSynth.HUSH_MS)
    private val releaseFactor = 10.0.pow(RELEASE_DB / 20 / samplesFor(RELEASE_MS))

    init {
        require(sampleRate > 0) { "sample rate must be positive" }
    }

    val isSilent: Boolean get() = live == 0

    /** How many times a voice had to be cut where it stood because no slot was free: never, with two hands. */
    internal var cuts = 0
        private set

    /** Strikes [midi] (A0 to C8); a key that still sounds is struck again. Nothing sounds before the files are read. */
    fun noteOn(midi: Int) {
        val file = samples.fileFor(midi) ?: return
        heldVoice(midi)?.letGo()
        var sounding = 0
        var oldest: Voice? = null
        for (voice in voices) {
            if (!voice.live || voice.fadeStep > 0.0) continue
            sounding++
            if (oldest == null || voice.givesWayBefore(oldest)) oldest = voice
        }
        if (sounding >= VOICES) checkNotNull(oldest).fadeStep = hushStep
        take().start(file, midi)
    }

    /** Lets [midi] go: it dies away in [RELEASE_MS]. Safe when it does not sound. */
    fun noteOff(midi: Int) {
        heldVoice(midi)?.letGo()
    }

    /** Lets every key go. */
    fun allOff() {
        for (voice in voices) if (voice.live) voice.letGo()
    }

    /** Fades everything that sounds to nothing in [SustainedToneSynth.HUSH_MS]; a key struck after it is not touched. */
    fun hush() {
        for (voice in voices) {
            if (!voice.live) continue
            voice.letGo()
            if (voice.fadeStep < hushStep) voice.fadeStep = hushStep
        }
    }

    /** Adds what the piano sounds to [block]. */
    fun addTo(block: FloatArray) {
        if (live == 0) return
        for (voice in voices) {
            for (i in block.indices) {
                if (!voice.live) break
                block[i] += voice.next()
            }
        }
    }

    private fun heldVoice(midi: Int): Voice? {
        for (voice in voices) if (voice.live && voice.held && voice.midi == midi) return voice
        return null
    }

    /** A free slot; if none, the voice with the least left is cut where it stands ([cuts]). */
    private fun take(): Voice {
        var least: Voice? = null
        for (voice in voices) {
            if (!voice.live) return voice
            if (least == null || voice.hasLessLeftThan(least)) least = voice
        }
        cuts++
        return checkNotNull(least).also { it.end() }
    }

    private fun samplesFor(ms: Int): Int = (sampleRate.toLong() * ms / 1000).toInt().coerceAtLeast(1)

    private inner class Voice {
        var live = false
        var held = false
        var midi = 0
        var born = 0L
        private var file: PianoFile? = null
        private var position = 0.0
        private var step = 0.0
        private var release = 1.0
        var fadeStep = 0.0
        private var fade = 1.0

        fun start(file: PianoFile, midi: Int) {
            if (!live) this@PianoSynth.live++
            live = true
            held = true
            this.midi = midi
            this.file = file
            born = ++this@PianoSynth.born
            position = 0.0
            step = 2.0.pow((midi - file.midi) / 12.0) * file.sampleRate / sampleRate
            release = 1.0
            fadeStep = 0.0
            fade = 1.0
        }

        fun letGo() {
            held = false
        }

        fun end() {
            if (live) this@PianoSynth.live--
            live = false
            held = false
        }

        /** The one to fade when a key too many is struck: a key let go before one held, then the oldest. */
        fun givesWayBefore(other: Voice): Boolean = if (held != other.held) !held else born < other.born

        /** For [take]: fading furthest, then dying furthest, then the oldest. */
        fun hasLessLeftThan(other: Voice): Boolean {
            val left = fade * release
            val otherLeft = other.fade * other.release
            return if (left != otherLeft) left < otherLeft else born < other.born
        }

        fun next(): Float {
            val file = file ?: return 0f.also { end() }
            val i = position.toInt()
            if (i >= file.length) {
                end() // the file's end is faded: the string has died away
                return 0f
            }
            val sample = hermite(file.at(i - 1), file.at(i), file.at(i + 1), file.at(i + 2), (position - i).toFloat())
            position += step
            if (!held) {
                release *= releaseFactor
                if (release < SILENT) {
                    end()
                    return 0f
                }
            }
            if (fadeStep > 0.0) {
                fade -= fadeStep
                if (fade <= 0.0) {
                    end()
                    return 0f
                }
            }
            return (sample * amplitude * release * fade).toFloat()
        }
    }

    companion object {
        /** Keys that sound at once; one more fades the oldest. */
        const val VOICES = 24

        /** A key let go dies away in this long. */
        const val RELEASE_MS = 250

        /** Its level falls by this much over [RELEASE_MS], and then it is over. */
        private const val RELEASE_DB = -80.0
        private const val SILENT = 1e-4

        /** Every voice can fade in a slot of its own while as many new ones sound: a hush, then two hands' worth. */
        private const val SLOTS = 2 * VOICES
    }
}
