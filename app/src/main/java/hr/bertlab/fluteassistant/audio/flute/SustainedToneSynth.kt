// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.audio.SoftLimiter
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The flute's voice ([FluteSamples]: FluidSynth's playing of a soundfont's flute, since 2026-11-30) for a note that
 * does not know its length in advance, played as FluidSynth plays it.
 *
 * [noteOn] plays the note's file from its start and round its loop while it is held (or, given a length, for that
 * long: the tuner's note and the notes game's, which then let themselves go). Asked for a steady note, it plays the
 * file's steady one, whose pitch does not waver as the flute's own does (those two ask). [noteOff] lets it go: the note
 * plays on round its loop down the soundfont's own release (about 200 dB a second: 20 dB down in a tenth of a
 * second), and the room's tail of its file comes in as the note goes (its gain one less the release's, so the room
 * neither doubles nor dips) and rings out by itself, as loud as the note has lately been, so a quick tap leaves a quiet
 * room. Two copies of a note are never crossfaded into one another: where they meet out of step the level drops by
 * up to 9 dB (measured, the design's second revision). A new note starts at once over the rooms that ring, as
 * FluidSynth's does; a [noteOn] while a note is held lets that one go with its first [DIP_DB] taken in [DIP_MS], the
 * short dip that tells a key pressed over a held key from a joined note. [glide] moves a held note to another pitch
 * with no new attack (a joined note in Play, since 2026-11-16): the same file plays on at the new pitch (a tie, a slur
 * between two notes of one file), another file comes in from its loop while the old one goes, over [GLIDE_MS], and
 * the room of the file left rings on. [hush] fades everything that sounds to nothing in [HUSH_MS]: for where the app
 * must be quiet at once (the microphone is about to listen, the tab is left); a note's own end never hushes.
 *
 * A line is one note from its start to the end of its room: the held note has one, and each room that rings. More than
 * [MAX_ROOMS] rooms fade the one that has rung longest out over [STEAL_MS]; there are [LINES] lines, so that a line
 * fading out is never cut where it stands to make room for a key.
 * Every note sounds at its exact pitch, whatever FluidSynth played. [render] fills PCM blocks on demand and writes
 * zeros while [isSilent]; what it writes goes through [SoftLimiter], which a held note at the app's volume stays
 * under. Pure Kotlin, nothing allocated once built, one thread at a time (the player's render thread drives it
 * through a command queue).
 */
class SustainedToneSynth(private val sampleRate: Int, private val samples: FluteSamples) {

    private val lines = Array(LINES) { Line() }

    /** The line whose key is down. */
    private var current: Line? = null
    private var live = 0
    private var born = 0L

    /** A glide asked for while the one before was still crossing over waits here, in Hz, for that to end; 0 for none. */
    private var glideWaiting = 0.0

    private val glideSamples = samplesFor(sampleRate, GLIDE_MS)
    private val hushStep = 1.0 / samplesFor(sampleRate, HUSH_MS)
    private val stealStep = 1.0 / samplesFor(sampleRate, STEAL_MS)
    private val dipSamples = samplesFor(sampleRate, DIP_MS)
    private val dipFactor = 10.0.pow(-DIP_DB / 20 / dipSamples)
    private val followerRate = 1.0 / samplesFor(sampleRate, FOLLOWER_MS)

    init {
        require(sampleRate > 0) { "sample rate must be positive" }
    }

    val isSilent: Boolean get() = live == 0

    /** How many lines sound now: the held note, the rooms that ring and what is fading out. */
    internal val sounding: Int get() = live

    /** How many times a line had to be cut where it stood because none was free ([take]): never, with fingers on keys. */
    internal var cuts = 0
        private set

    /**
     * Starts [frequencyHz] at [amplitude] (the peak of a sine as loud), at once; a held note is let go with a short dip.
     * It sounds until [noteOff], or with [lengthMs] for that long and then lets itself go, as [noteOff] would.
     * [steady] plays the file's steady note ([FluteSamples.steadyNote]) in place of the flute's own, which wavers: for
     * a note that is listened to for its pitch. A note joined to it ([glide]) is steady too. With [swellTo] (Play's
     * one-note hairpin, since 2026-12-10) its level moves evenly from [amplitude] to that over [swellMs].
     */
    fun noteOn(frequencyHz: Double, amplitude: Float, lengthMs: Int = HELD, steady: Boolean = false, swellTo: Float? = null, swellMs: Int = 0) {
        require(frequencyHz > 0.0) { "frequency must be positive" }
        require(lengthMs == HELD || lengthMs > 0) { "a note's length must be positive" }
        glideWaiting = 0.0
        current?.letGo(dip = true)
        val length = if (lengthMs == HELD) UNTIL_LET_GO else (sampleRate.toLong() * lengthMs / 1000).coerceAtLeast(1)
        val note = if (steady) samples.steadyNoteFor(frequencyHz) else samples.noteFor(frequencyHz)
        current = take().also { it.start(note, frequencyHz, amplitude, length) }
        if (swellTo != null) current?.swellTo(swellTo, samplesFor(sampleRate, swellMs))
        keepRooms()
    }

    /**
     * Moves the held note to [frequencyHz] with no new attack: no fade, its level held, or moving to [amplitude] over
     * [GLIDE_MS] when that is another (a loudness mark under a slur, since 2026-12-09; a glide at the level it has
     * changes nothing it did before). On the same file it plays on at the new pitch; on another, that one comes in from
     * its loop over [GLIDE_MS] while the old one goes, so nothing clicks, and the room of the file left rings on. A glide
     * to another file while the one before still crosses over waits for that to end (30 ms at the most), so the file
     * going is never dropped mid-crossfade. With nothing held it is [noteOn] at [amplitude]. With [swellTo] the level
     * then moves on evenly to that, over what is left of [swellMs] (a one-note hairpin under a slur, since 2026-12-10).
     */
    fun glide(frequencyHz: Double, amplitude: Float, swellTo: Float? = null, swellMs: Int = 0) {
        require(frequencyHz > 0.0) { "frequency must be positive" }
        val line = current ?: return noteOn(frequencyHz, amplitude, swellTo = swellTo, swellMs = swellMs)
        line.levelTo(amplitude)
        if (swellTo != null) line.swellTo(swellTo, samplesFor(sampleRate, swellMs))
        glideWaiting = 0.0
        val left = line.voice.note
        val note = if (left?.isSteady == true) samples.steadyNoteFor(frequencyHz) else samples.noteFor(frequencyHz)
        if (note === left || left == null) {
            line.retune(frequencyHz)
            return
        }
        if (line.crossing) {
            glideWaiting = frequencyHz
            return
        }
        take().roomOf(left, line.voice.step, line.roomLevel())
        line.moveTo(note, frequencyHz)
        keepRooms()
    }

    /** Lets the held note go: down its release, with its room after it. */
    fun noteOff() {
        glideWaiting = 0.0
        current?.letGo(dip = false)
        current = null
        keepRooms()
    }

    /** Fades everything that sounds to nothing in [HUSH_MS]; a note started after it is not touched. */
    fun hush() {
        for (line in lines) if (line.live && line.fadeStep < hushStep) line.fadeStep = hushStep
        glideWaiting = 0.0
        current = null
    }

    fun render(out: FloatArray) {
        for (i in out.indices) {
            if (live == 0) {
                out.fill(0f, i)
                return
            }
            var sum = 0f
            for (line in lines) if (line.live) sum += line.next()
            // Under the limiter's knee a note is as its file has it; a note over rooms, or a glide's two notes, never pass full scale.
            out[i] = SoftLimiter.limit(sum)
        }
    }

    /**
     * A line to start in: a free one. There are enough for every key a hand can press while others fade ([LINES]); if
     * ever none is free, the one with the least left is cut where it stands ([cuts]): the one furthest into its fade,
     * or else the room that has rung longest.
     */
    private fun take(): Line {
        var least: Line? = null
        for (line in lines) {
            if (!line.live) return line
            if (line !== current && (least == null || line.hasLessLeftThan(least))) least = line
        }
        cuts++
        return checkNotNull(least).also { it.end() }
    }

    /** No more than [MAX_ROOMS] rooms ring: the one that has rung longest beyond that fades out. */
    private fun keepRooms() {
        while (true) {
            var rooms = 0
            var oldest: Line? = null
            for (line in lines) {
                if (!line.live || line === current || line.fadeStep > 0.0) continue
                rooms++
                if (oldest == null || line.born < oldest.born) oldest = line
            }
            if (rooms <= MAX_ROOMS) return
            checkNotNull(oldest).fadeStep = stealStep
        }
    }


    private fun midiOf(frequencyHz: Double): Int = NoteMath.exactMidi(frequencyHz).roundToInt()

    /** One note from its start to the end of its room. */
    private inner class Line {
        var live = false

        /**
         * When it began, and from when it is let go, when its room began to ring: the order rooms give way in. A note
         * held through a slur is older than the rooms of the files it left, and must not be the first of them to go.
         */
        var born = 0L
        var voice = SampleVoice()
        private var leaving = SampleVoice()
        private var glideLeft = 0
        var gain = 0f

        /**
         * The level [gain] is moving to on a glide or a swell, by [gainStep] a sample for [gainLeft] more samples; [gain]
         * itself when still.
         */
        private var gainTarget = 0f
        private var gainStep = 0f
        private var gainLeft = 0

        /** A swell waiting for the level's move to end ([swellTo]): to [swellTarget] over [swellLeft] samples; 0 for none. */
        private var swellTarget = 0f
        private var swellLeft = 0

        /** The key is down: no release yet. */
        private var held = false

        /** A note of a given length: the samples until it lets itself go; [UNTIL_LET_GO] for one that is held. */
        private var heldLeft = UNTIL_LET_GO

        /** The note's own level once let go, from 1 down its release; under [SILENT] the note is over. */
        private var release = 1.0
        private var releaseFactor = 1.0
        private var dipLeft = 0
        private var noteOver = false

        private val room = RoomVoice()
        private var roomGain = 0f

        /** How loud the room of the note being played is against its file's own ([FluteNote.roomGain]). */
        private var roomOfNote = 1f

        /** A room with no note of its own (the file a glide left): it comes in by this much a sample. */
        private var roomIn = 1.0
        private var roomInStep = 0.0

        /** A hush or a steal: the whole line down to nothing by this much a sample. */
        var fadeStep = 0.0
        private var fade = 1.0

        /** A glide's two files still sound together. */
        val crossing: Boolean get() = glideLeft > 0

        /** For [take]: a line fading out has less left than one that is not, the further gone the less; then the older room. */
        fun hasLessLeftThan(other: Line): Boolean {
            val fading = fadeStep > 0.0
            if (fading != (other.fadeStep > 0.0)) return fading
            return if (fading) fade < other.fade else born < other.born
        }

        /** The mean square of the note over the last [FOLLOWER_MS] or so: what the room has of it. */
        private var followed = 0.0

        /** [note] from its start at [frequencyHz], held; with [length] it lets itself go after that many samples. */
        fun start(note: FluteNote, frequencyHz: Double, amplitude: Float, length: Long) {
            begin()
            voice.start(note, frequencyHz, sampleRate, atLoop = false)
            roomOfNote = note.roomGain(midiOf(frequencyHz))
            gain = amplitude
            gainTarget = amplitude
            gainLeft = 0
            swellLeft = 0
            held = true
            heldLeft = length
            noteOver = false
        }

        /**
         * The held note's level moves to [amplitude] over [GLIDE_MS], and a swell under way or waiting ends; at the level
         * it is heading to already, nothing changes (a swell goes on).
         */
        fun levelTo(amplitude: Float) {
            if (amplitude == gainTarget) return
            swellLeft = 0
            moveGain(amplitude, glideSamples)
        }

        /**
         * The level moves evenly to [amplitude] over [samples] counted from now: at once, or after a move under way, in
         * what is left of them, and never in less than a glide's move (a swell shorter than the move is not a step: a
         * struck note's too, since 2026-12-22, which took its swell's own length, one sample at the least).
         */
        fun swellTo(amplitude: Float, samples: Int) {
            if (gainLeft > 0) {
                swellTarget = amplitude
                swellLeft = (samples - gainLeft).coerceAtLeast(glideSamples)
            } else {
                moveGain(amplitude, samples.coerceAtLeast(glideSamples))
            }
        }

        private fun moveGain(amplitude: Float, samples: Int) {
            gainTarget = amplitude
            gainLeft = samples
            gainStep = (amplitude - gain) / samples
        }

        /** The same file on at [frequencyHz]: a tie, or a slur to a note of the same file. */
        fun retune(frequencyHz: Double) {
            voice.retune(frequencyHz, sampleRate)
            voice.note?.let { roomOfNote = it.roomGain(midiOf(frequencyHz)) }
        }

        /** The level the room of the note sounding now has: the note's own, as loud as it has lately been, by its note's room. */
        fun roomLevel(): Float = gain * reached() * roomOfNote

        /** The room of [note] alone, at [step] and [gain], coming in over [GLIDE_MS]. */
        fun roomOf(note: FluteNote, step: Double, gain: Float) {
            begin()
            noteOver = true
            room.start(note, step)
            roomGain = gain
            roomIn = 0.0
            roomInStep = 1.0 / glideSamples
        }

        private fun begin() {
            if (!live) this@SustainedToneSynth.live++
            live = true
            gainLeft = 0
            born = ++this@SustainedToneSynth.born
            swellLeft = 0
            held = false
            heldLeft = UNTIL_LET_GO
            glideLeft = 0
            release = 1.0
            dipLeft = 0
            room.stop()
            roomIn = 1.0
            roomInStep = 0.0
            fade = 1.0
            fadeStep = 0.0
            followed = 0.0
        }

        fun end() {
            if (live) this@SustainedToneSynth.live--
            live = false
        }

        /**
         * How loud the note has lately been against its held level (1): what its room is scaled by. A room holds what
         * it was given over its last few tenths of a second, so a quick tap leaves a quiet room, and a note let go in
         * its first half second, where a flute's note is louder than it settles to, a fuller one, as FluidSynth's do.
         */
        fun reached(): Float = (sqrt(followed) / SINE_RMS).toFloat().coerceAtMost(MOST_ROOM)

        fun moveTo(note: FluteNote, frequencyHz: Double) {
            val gone = leaving
            leaving = voice
            voice = gone
            voice.start(note, frequencyHz, sampleRate, atLoop = true)
            roomOfNote = note.roomGain(midiOf(frequencyHz))
            glideLeft = glideSamples
        }

        fun letGo(dip: Boolean) {
            if (!held) return
            held = false
            val note = voice.note ?: return end()
            releaseFactor = 10.0.pow(-note.releaseDbPerSecond / 20 / sampleRate)
            dipLeft = if (dip) dipSamples else 0
            room.start(note, voice.step)
            roomGain = roomLevel()
            born = ++this@SustainedToneSynth.born // its room begins now: the newest of the rooms
        }

        /** A note of a given length is over: it lets itself go, and the voice is free as after [noteOff]. */
        private fun ownEnd() {
            letGo(dip = false)
            if (current === this) {
                current = null
                glideWaiting = 0.0
            }
            keepRooms()
        }

        fun next(): Float {
            // Before the sample, as a noteOff between two blocks is: a note of a length ends exactly as a key let go then.
            if (held && heldLeft != UNTIL_LET_GO && heldLeft-- == 0L) ownEnd()
            var out = 0f
            if (gainLeft > 0) {
                // Counted back from the target, so a long swell never drifts off its line and snaps at its end.
                gain = if (--gainLeft == 0) gainTarget else gainTarget - gainStep * gainLeft
                if (gainLeft == 0 && swellLeft > 0) {
                    moveGain(swellTarget, swellLeft)
                    swellLeft = 0
                }
            }
            if (!noteOver) {
                var sample = voice.next()
                if (glideLeft > 0) {
                    // The two notes are different pitches, so their powers add: an equal-power crossfade holds the level.
                    val angle = HALF_PI * glideLeft / glideSamples
                    sample = (sample * sin(HALF_PI - angle) + leaving.next() * sin(angle)).toFloat()
                    glideLeft--
                    // The file left is gone: a glide that waited for it goes now.
                    if (glideLeft == 0 && glideWaiting > 0.0 && current === this) glide(glideWaiting, gainTarget)
                }
                if (held) {
                    followed += (sample * sample - followed) * followerRate
                } else {
                    release *= if (dipLeft > 0) dipFactor else releaseFactor
                    if (dipLeft > 0) dipLeft--
                    if (release < SILENT) noteOver = true
                }
                out = (gain * release * sample).toFloat()
            }
            if (!room.done) {
                val level = if (roomInStep > 0.0) {
                    roomIn = (roomIn + roomInStep).coerceAtMost(1.0)
                    roomIn
                } else {
                    1.0 - release
                }
                out += (roomGain * level * room.next()).toFloat()
            }
            if (fadeStep > 0.0) {
                fade -= fadeStep
                if (fade <= 0.0) {
                    end()
                    return 0f
                }
                out = (out * fade).toFloat()
            }
            if (noteOver && room.done) end()
            return out
        }
    }

    companion object {
        /** [noteOn]'s length for a note that sounds until [noteOff]. */
        const val HELD = -1

        /** How long a hush takes. */
        const val HUSH_MS = 120

        /** How long a joined note takes to come in while the one before goes. */
        const val GLIDE_MS = 30

        /** A key pressed over a held key: the held note's first [DIP_DB] go in [DIP_MS], so the change is not heard as a join. */
        const val DIP_DB = 12.0
        const val DIP_MS = 15

        /** The rooms that ring under the held note at the most; the oldest beyond them fades out over [STEAL_MS]. */
        const val MAX_ROOMS = 4
        const val STEAL_MS = 20

        /**
         * The held note, [MAX_ROOMS] rooms, and eleven more for what is fading out (a room beyond the fourth, a note
         * taken over, everything in a hush): a palm across every key at once, over a hush, still finds a line for each,
         * so none is cut where it stands (with eight lines the fourth key of such a palm cut one; the review of
         * 2026-12-01).
         */
        private const val LINES = MAX_ROOMS + 12

        /** A room fills in some 0.3 s: its level follows the note's power over about half that. */
        private const val FOLLOWER_MS = 150

        /** A room is never scaled further over its file's than this (6 dB). */
        private const val MOST_ROOM = 2f
        private const val SILENT = 1e-4
        private const val UNTIL_LET_GO = -1L
        private val SINE_RMS = sqrt(0.5)
        private const val HALF_PI = PI / 2
    }
}
