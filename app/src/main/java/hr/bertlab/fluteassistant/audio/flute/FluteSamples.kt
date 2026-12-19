// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReferenceArray
import kotlin.math.roundToInt

/**
 * The app's flute voice: the Flute of MuseScore General (a soundfont by Frank Wen, Michael Cowgill and S. Christian
 * Collins, MIT: credited in `NOTICE` and in the app's credits, its notice in `LICENSE.txt` beside the files) as
 * FluidSynth plays it, with FluidSynth's reverb. The child chose it by ear on 2026-11-30, against 2.0.2's tone and
 * after two recorded flutes (the University of Iowa's and Ixox Flute). The app has no FluidSynth: `tools/FluteSamples.java`
 * runs it once and writes the app's `assets/flute`: `<midi>.wav` (16-bit mono) for thirteen notes, `<midi>-steady.wav`
 * beside each and `notes.txt`, which gives for each the notes it plays, the pitch FluidSynth played, the gain that
 * makes it as loud as a sine peaking at 1, its loop, its room's gain, its release, its steady note's loop and how loud
 * each of its notes' rooms is.
 *
 * The soundfont's flute is nine recordings, each serving a range of notes; a file is made from the recording
 * FluidSynth plays its notes from, and a note (c1 to c4, MIDI 60 to 96) plays from the file that names it, at the
 * rate that lands it on its own pitch, a semitone up or down at most: never from the nearest file, which may be of
 * another recording. The flute's keys and Play ([SustainedToneSynth]), the tuner's note and the notes game's notes all
 * play from here, so the app has one flute.
 *
 * The flute's own held note wavers, as its flutist played it: its loudness by 3 to 11 dB and its pitch by some 20
 * cents, four times a second. On the keys and in Play that is the flute the child chose. Where a note is listened to
 * for its pitch (the tuner's, the notes game's) it is the file's steady note ([steadyNote], since 2026-12-01, when the
 * user heard the waver at the tuner): the same start, then every overtone at its exact pitch, its level coming and
 * going only gently (the whole note by 1 dB: held quite still, a low note was "a boat siren" on the phone).
 *
 * A file is read the first time it is asked for and kept (thirteen and their steady notes, 5.5 MB); [loadAll] reads them all at once,
 * off the render thread's clock. Thread-safe. Pure Kotlin: [open] opens a file of the folder by its name (the app's
 * assets on a phone, `src/main/assets/flute` in a test) and throws [IOException] when it cannot.
 */
class FluteSamples(private val open: (String) -> InputStream) {

    private class Entry(
        val midi: Int,
        val plays: IntRange,
        val pitchHz: Double,
        val gain: Float,
        val loopStart: Int,
        val loopEnd: Int,
        val tailGain: Float,
        val releaseDbPerSecond: Double,
        val steadyLoopStart: Int,
        val steadyLoopEnd: Int,
        val roomGains: FloatArray,
    )

    private var entries: List<Entry>? = null

    /** For each note, the file it plays from, once read: the render thread looks here, with no lock and nothing allocated. */
    private val notes = AtomicReferenceArray<FluteNote>(HIGHEST - LOWEST + 1)

    /** And its file's steady note, once read. */
    private val steadyNotes = AtomicReferenceArray<FluteNote>(HIGHEST - LOWEST + 1)

    /** The file [frequencyHz] is played from: its nearest note's, c1's for anything lower and c4's for anything higher. */
    fun noteFor(frequencyHz: Double): FluteNote {
        require(frequencyHz > 0.0) { "frequency must be positive" }
        return note(NoteMath.exactMidi(frequencyHz).roundToInt().coerceIn(LOWEST, HIGHEST))
    }

    /** The file [midi] is played from, [LOWEST] to [HIGHEST]: the one that names it. */
    fun note(midi: Int): FluteNote {
        require(midi in LOWEST..HIGHEST) { "no note $midi" }
        return notes.get(midi - LOWEST) ?: readFor(midi)
    }

    @Synchronized
    private fun readFor(midi: Int): FluteNote {
        notes.get(midi - LOWEST)?.let { return it }
        val entry = entries().firstOrNull { midi in it.plays } ?: throw IOException("notes.txt: no file plays $midi")
        val note = read(entry)
        for (played in entry.plays) notes.set(played - LOWEST, note)
        return note
    }

    /** The steady note [frequencyHz] is played from: its nearest note's, as [noteFor]. */
    fun steadyNoteFor(frequencyHz: Double): FluteNote {
        require(frequencyHz > 0.0) { "frequency must be positive" }
        return steadyNote(NoteMath.exactMidi(frequencyHz).roundToInt().coerceIn(LOWEST, HIGHEST))
    }

    /**
     * The steady note [midi] is played from, [LOWEST] to [HIGHEST]: that of the file that names it (`<midi>-steady.wav`),
     * for a note that is listened to for its pitch.
     */
    fun steadyNote(midi: Int): FluteNote {
        require(midi in LOWEST..HIGHEST) { "no note $midi" }
        return steadyNotes.get(midi - LOWEST) ?: readSteadyFor(midi)
    }

    @Synchronized
    private fun readSteadyFor(midi: Int): FluteNote {
        steadyNotes.get(midi - LOWEST)?.let { return it }
        val entry = entries().firstOrNull { midi in it.plays } ?: throw IOException("notes.txt: no file plays $midi")
        val name = "${entry.midi}-steady.wav"
        val (sampleRate, pcm) = readWav(name)
        val note = note(midi)
        if (sampleRate != note.sampleRate) throw IOException("$name: at $sampleRate Hz, its file at ${note.sampleRate}")
        if (entry.steadyLoopStart < 1 || entry.steadyLoopEnd > pcm.size || entry.steadyLoopEnd - entry.steadyLoopStart < 4) {
            throw IOException("$name: loop ${entry.steadyLoopStart}..${entry.steadyLoopEnd} outside ${pcm.size} samples")
        }
        val steady = note.steady(pcm, entry.steadyLoopStart, entry.steadyLoopEnd)
        for (played in entry.plays) steadyNotes.set(played - LOWEST, steady)
        return steady
    }

    /**
     * Reads every file now, so none is read while a key waits for it; with [steady] every steady note too, for a
     * player that plays those (the tuner's). The flute's keys never ask for them: a steady note that cannot be read
     * must not silence the keys.
     */
    fun loadAll(steady: Boolean = false) {
        for (midi in LOWEST..HIGHEST) {
            note(midi)
            if (steady) steadyNote(midi)
        }
    }

    private fun entries(): List<Entry> = entries ?: mutableListOf<Entry>().also { read ->
        readSamplesList(LIST, open, LOWEST, HIGHEST) { line ->
            val f = line.fields
            val bad = line.bad
            val midi = line.midi
            val plays = line.plays
            if (f.size != FIELDS + plays.count()) throw bad
            read.firstOrNull { it.plays.first <= plays.last && plays.first <= it.plays.last }?.let {
                throw IOException("notes.txt: ${it.midi}.wav and $midi.wav both play a note")
            }
            read += Entry(
                midi, plays, f[3].toDoubleOrNull() ?: throw bad, f[4].toFloatOrNull() ?: throw bad,
                f[5].toIntOrNull() ?: throw bad, f[6].toIntOrNull() ?: throw bad, f[7].toFloatOrNull() ?: throw bad,
                f[8].toDoubleOrNull() ?: throw bad, f[9].toIntOrNull() ?: throw bad, f[10].toIntOrNull() ?: throw bad,
                FloatArray(plays.count()) { f[FIELDS + it].toFloatOrNull() ?: throw bad },
            )
        }
    }.also { entries = it }

    private fun read(entry: Entry): FluteNote {
        val midi = entry.midi
        val (sampleRate, pcm) = readWav("$midi.wav")
        if (entry.loopStart < 1 || entry.loopEnd > pcm.size || entry.loopEnd - entry.loopStart < 4) {
            throw IOException("$midi.wav: loop ${entry.loopStart}..${entry.loopEnd} outside ${pcm.size} samples")
        }
        return FluteNote(
            midi, entry.plays, sampleRate, entry.pitchHz, entry.gain / 32768f, pcm, entry.loopStart, entry.loopEnd,
            entry.tailGain / 32768f, entry.releaseDbPerSecond, entry.roomGains,
        )
    }

    private fun readWav(name: String): Pair<Int, ShortArray> = readMonoWav(name, open)

    companion object {
        /** c1 / C4 and c4 / C7, the flute's range ([hr.bertlab.fluteassistant.domain.tuner.FluteRange]). */
        const val LOWEST = 60
        const val HIGHEST = 96

        /** The folder in the app's assets. */
        const val FOLDER = "flute"
        private const val LIST = "notes.txt"

        /** The fields of a line of the list before its notes' rooms. */
        private const val FIELDS = 11
    }
}

/**
 * One file of the voice, the note [midi] as FluidSynth played it, which plays the notes [plays]: [pcm] at
 * [sampleRate], where [pitchHz] sounds; [scale] turns a sample into the loudness of a sine peaking at 1. It plays
 * from its start, where the tool cut it (a note that swells for long starts later in its swell, so the key speaks).
 * From [loopEnd] it goes back to [loopStart] for as long as it is held: the last 50 ms before [loopEnd] were
 * crossfaded into the 50 ms before [loopStart], so the jump is seamless. After [loopEnd] the file holds the room's
 * tail ([tailAt], [tailLength] samples, [tailScale] its scale beside the note's): the reverb alone, from the moment
 * FluidSynth's note was let go. The note itself ends down the soundfont's release, [releaseDbPerSecond].
 *
 * A file's steady note ([steady], [isSteady]) is another of these with samples of its own, which end with its loop (a
 * whole number of the note's periods, with no crossfade in it but the breath's) and hold no room: its room is its
 * file's, read from the file's samples (`tail` from `tailFrom`; a note's own are its samples from [loopEnd]).
 */
class FluteNote(
    val midi: Int,
    val plays: IntRange,
    val sampleRate: Int,
    val pitchHz: Double,
    val scale: Float,
    private val pcm: ShortArray,
    val loopStart: Int,
    val loopEnd: Int,
    val tailScale: Float,
    val releaseDbPerSecond: Double,
    private val roomGains: FloatArray,
    private val tail: ShortArray = pcm,
    private val tailFrom: Int = loopEnd,

    /** The file's note made steady ([steady]), not the flute's own. */
    val isSteady: Boolean = false,
) {
    /**
     * This file's note made steady, for where a note is listened to for its pitch (the tuner's note, the notes game's):
     * [pcm] is the file's own start and then, from [loopStart], a held part in which every overtone is at its exact
     * pitch and its level moves only gently, [loopEnd] its end (`tools/FluteSamples.java` makes it: the flute's own
     * held note wavers, as its flutist played it). At this note's pitch and loudness, and it rings this file's room.
     */
    fun steady(pcm: ShortArray, loopStart: Int, loopEnd: Int): FluteNote = FluteNote(
        midi, plays, sampleRate, pitchHz, scale, pcm, loopStart, loopEnd, tailScale, releaseDbPerSecond, roomGains, tail, tailFrom, isSteady = true,
    )

    /**
     * How loud the room of [midi], one of [plays], is against this file's own: a room answers each note differently
     * (FluidSynth's rings 8 dB louder after e2 than after f2), and a neighbour's room is this file's, a semitone off.
     */
    fun roomGain(midi: Int): Float = roomGains[midi.coerceIn(plays) - plays.first]

    val loopLength: Int get() = loopEnd - loopStart
    val tailLength: Int get() = tail.size - tailFrom

    /** The sample at [index] of the note as it is played: before the start is the first, past [loopEnd] goes round the loop. */
    fun at(index: Int): Float = pcm[
        when {
            index < 0 -> 0
            index < loopEnd -> index
            else -> loopStart + (index - loopEnd) % loopLength
        },
    ] * scale

    /** The sample at [index] of the room's tail, from the moment the note is let go: nothing before it or past its end. */
    fun tailAt(index: Int): Float = if (index < 0 || index >= tailLength) 0f else tail[tailFrom + index] * tailScale
}

/**
 * Reads one [FluteNote] at a pitch, from its start (or, for a note joined to the one before, from its loop) and round
 * its loop for as long as it sounds: [step] file samples for each sample out, so that FluidSynth's pitch lands
 * exactly on the one asked for, at the output's rate, with a four-point Hermite interpolation between samples.
 * One thread at a time.
 */
internal class SampleVoice {
    var note: FluteNote? = null
        private set
    private var position = 0.0

    /** File samples for each sample out. */
    var step = 0.0
        private set

    fun start(note: FluteNote, frequencyHz: Double, outputRate: Int, atLoop: Boolean) {
        this.note = note
        position = if (atLoop) note.loopStart.toDouble() else 0.0
        retune(frequencyHz, outputRate)
    }

    /** Plays on at [frequencyHz] from where it is: no new attack, no jump. */
    fun retune(frequencyHz: Double, outputRate: Int) {
        val note = note ?: return
        step = frequencyHz / note.pitchHz * note.sampleRate / outputRate
    }

    fun next(): Float {
        val note = note ?: return 0f
        val i = position.toInt()
        val sample = hermite(note.at(i - 1), note.at(i), note.at(i + 1), note.at(i + 2), (position - i).toFloat())
        position += step
        if (position >= note.loopEnd) position -= note.loopLength
        return sample
    }
}

/**
 * Reads the room's tail of one [FluteNote] once, from the moment its note is let go, at the rate its note played at
 * (so the room is on the note's own pitch); [done] once it has played out. One thread at a time.
 */
internal class RoomVoice {
    private var note: FluteNote? = null
    private var position = 0.0
    private var step = 0.0

    val done: Boolean get() = note == null

    fun start(note: FluteNote, step: Double) {
        this.note = note
        this.step = step
        position = 0.0
    }

    fun stop() {
        note = null
    }

    fun next(): Float {
        val note = note ?: return 0f
        val i = position.toInt()
        val sample = hermite(note.tailAt(i - 1), note.tailAt(i), note.tailAt(i + 1), note.tailAt(i + 2), (position - i).toFloat())
        position += step
        if (position >= note.tailLength) this.note = null
        return sample
    }
}

/** The curve through [y1] and [y2], [t] of the way along, that the four points make (Hermite). */
internal fun hermite(y0: Float, y1: Float, y2: Float, y3: Float, t: Float): Float {
    val c1 = 0.5f * (y2 - y0)
    val c2 = y0 - 2.5f * y1 + 2f * y2 - 0.5f * y3
    val c3 = 0.5f * (y3 - y0) + 1.5f * (y1 - y2)
    return ((c3 * t + c2) * t + c1) * t + y1
}

/**
 * One line of a voice's samples' list: the file [midi].wav, the keys it [plays], and all the line's [fields], those three
 * first. A field that cannot be read throws [bad], which names the line.
 */
internal class SamplesLine(val midi: Int, val plays: IntRange, val fields: List<String>, val bad: IOException)

/**
 * The samples' list [name] opened by [open], a line a file, each handed to [read] in turn: empty lines and `#` comments are
 * left out, a line's fields split at spaces, its file and the keys it plays read and checked (within [lowest] to [highest],
 * the file's own key among them). The flute's list and the piano's are read by this; each reads its own fields after.
 */
internal fun readSamplesList(name: String, open: (String) -> InputStream, lowest: Int, highest: Int, read: (SamplesLine) -> Unit) {
    open(name).bufferedReader().useLines { lines ->
        for (line in lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }) {
            val fields = line.split(Regex("\\s+"))
            val bad = IOException("$name: \"$line\"")
            if (fields.size < 3) throw bad
            val midi = fields[0].toIntOrNull() ?: throw bad
            val plays = (fields[1].toIntOrNull() ?: throw bad)..(fields[2].toIntOrNull() ?: throw bad)
            if (plays.first < lowest || plays.last > highest || midi !in plays) throw bad
            read(SamplesLine(midi, plays, fields, bad))
        }
    }
}

/** How many samples [ms] last at [sampleRate], one at least: the flute's voice and the piano's count a time the same way. */
internal fun samplesFor(sampleRate: Int, ms: Int): Int = (sampleRate.toLong() * ms / 1000).toInt().coerceAtLeast(1)

/** The file [name], opened by [open], a 16-bit mono WAV: its sample rate and its samples. The flute's files and the piano's. */
internal fun readMonoWav(name: String, open: (String) -> InputStream): Pair<Int, ShortArray> {
    val bytes = open(name).use { it.readBytes() }
    val wav = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    if (bytes.size < 12 || tag(wav, 0) != "RIFF" || tag(wav, 8) != "WAVE") throw IOException("$name is not a WAV file")
    var sampleRate = 0
    var at = 12
    while (at + 8 <= bytes.size) {
        val id = tag(wav, at)
        val size = wav.getInt(at + 4)
        val body = at + 8
        // Against what is left, not as a sum: a size near the largest Int would wrap round past the check.
        if (size < 0 || size > bytes.size - body) throw IOException("$name: chunk $id runs past the end")
        when (id) {
            "fmt " -> {
                if (size < WAV_FORMAT_BYTES) throw IOException("$name: a format chunk of $size bytes")
                val format = wav.getShort(body).toInt()
                val channels = wav.getShort(body + 2).toInt()
                val bits = wav.getShort(body + 14).toInt()
                if (format != 1 || channels != 1 || bits != 16) throw IOException("$name: not 16-bit mono PCM")
                sampleRate = wav.getInt(body + 4)
            }
            "data" -> {
                if (sampleRate <= 0) throw IOException("$name: data before fmt")
                return sampleRate to ShortArray(size / 2) { wav.getShort(body + 2 * it) }
            }
        }
        at = body + size + (size and 1)
    }
    throw IOException("$name has no data")
}

private fun tag(buffer: ByteBuffer, at: Int): String = String(ByteArray(4) { buffer.get(at + it) }, Charsets.US_ASCII)

/** A WAV's format chunk for PCM: the format, the channels, the rate, the byte rate, the block and the bits. */
private const val WAV_FORMAT_BYTES = 16
