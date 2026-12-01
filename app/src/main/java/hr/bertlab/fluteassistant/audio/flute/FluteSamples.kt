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
 * runs it once and writes the app's `assets/flute`: `<midi>.wav` (16-bit mono) for thirteen notes and `notes.txt`,
 * which gives for each the notes it plays, the pitch FluidSynth played, the gain that makes it as loud as a sine
 * peaking at 1, its loop, its room's gain, its release and how loud each of its notes' rooms is.
 *
 * The soundfont's flute is nine recordings, each serving a range of notes; a file is made from the recording
 * FluidSynth plays its notes from, and a note (c1 to c4, MIDI 60 to 96) plays from the file that names it, at the
 * rate that lands it on its own pitch, a semitone up or down at most: never from the nearest file, which may be of
 * another recording. The flute's keys and Play ([SustainedToneSynth]), the tuner's note and the notes game's notes all
 * play from here, so the app has one flute.
 *
 * A file is read the first time it is asked for and kept (thirteen, 4.2 MB); [loadAll] reads them all at once,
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
        val roomGains: FloatArray,
    )

    private var entries: List<Entry>? = null

    /** For each note, the file it plays from, once read: the render thread looks here, with no lock and nothing allocated. */
    private val notes = AtomicReferenceArray<FluteNote>(HIGHEST - LOWEST + 1)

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

    /** Reads every file now, so none is read while a key waits for it. */
    fun loadAll() {
        for (midi in LOWEST..HIGHEST) note(midi)
    }

    private fun entries(): List<Entry> = entries ?: open(LIST).bufferedReader().useLines { lines ->
        val read = mutableListOf<Entry>()
        for (line in lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }) {
            val f = line.split(Regex("\\s+"))
            val bad = IOException("notes.txt: \"$line\"")
            if (f.size < 9) throw bad
            val midi = f[0].toIntOrNull() ?: throw bad
            val plays = (f[1].toIntOrNull() ?: throw bad)..(f[2].toIntOrNull() ?: throw bad)
            if (plays.first < LOWEST || plays.last > HIGHEST || midi !in plays || f.size != 9 + plays.count()) throw bad
            read.firstOrNull { it.plays.first <= plays.last && plays.first <= it.plays.last }?.let {
                throw IOException("notes.txt: ${it.midi}.wav and $midi.wav both play a note")
            }
            read += Entry(
                midi, plays, f[3].toDoubleOrNull() ?: throw bad, f[4].toFloatOrNull() ?: throw bad,
                f[5].toIntOrNull() ?: throw bad, f[6].toIntOrNull() ?: throw bad, f[7].toFloatOrNull() ?: throw bad,
                f[8].toDoubleOrNull() ?: throw bad, FloatArray(plays.count()) { f[9 + it].toFloatOrNull() ?: throw bad },
            )
        }
        read
    }.also { entries = it }

    private fun read(entry: Entry): FluteNote {
        val midi = entry.midi
        val bytes = open("$midi.wav").use { it.readBytes() }
        val wav = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes.size < 12 || tag(wav, 0) != "RIFF" || tag(wav, 8) != "WAVE") throw IOException("$midi.wav is not a WAV file")
        var sampleRate = 0
        var at = 12
        while (at + 8 <= bytes.size) {
            val id = tag(wav, at)
            val size = wav.getInt(at + 4)
            val body = at + 8
            if (size < 0 || body + size > bytes.size) throw IOException("$midi.wav: chunk $id runs past the end")
            when (id) {
                "fmt " -> {
                    val format = wav.getShort(body).toInt()
                    val channels = wav.getShort(body + 2).toInt()
                    val bits = wav.getShort(body + 14).toInt()
                    if (format != 1 || channels != 1 || bits != 16) throw IOException("$midi.wav: not 16-bit mono PCM")
                    sampleRate = wav.getInt(body + 4)
                }
                "data" -> {
                    if (sampleRate <= 0) throw IOException("$midi.wav: data before fmt")
                    val pcm = ShortArray(size / 2) { wav.getShort(body + 2 * it) }
                    if (entry.loopStart < 1 || entry.loopEnd > pcm.size || entry.loopEnd - entry.loopStart < 4) {
                        throw IOException("$midi.wav: loop ${entry.loopStart}..${entry.loopEnd} outside ${pcm.size} samples")
                    }
                    return FluteNote(
                        midi, entry.plays, sampleRate, entry.pitchHz, entry.gain / 32768f, pcm, entry.loopStart, entry.loopEnd,
                        entry.tailGain / 32768f, entry.releaseDbPerSecond, entry.roomGains,
                    )
                }
            }
            at = body + size + (size and 1)
        }
        throw IOException("$midi.wav has no data")
    }

    private fun tag(buffer: ByteBuffer, at: Int): String = String(ByteArray(4) { buffer.get(at + it) }, Charsets.US_ASCII)

    companion object {
        /** c1 / C4 and c4 / C7, the flute's range ([hr.bertlab.fluteassistant.domain.tuner.FluteRange]). */
        const val LOWEST = 60
        const val HIGHEST = 96

        /** The folder in the app's assets. */
        const val FOLDER = "flute"
        private const val LIST = "notes.txt"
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
) {
    /**
     * How loud the room of [midi], one of [plays], is against this file's own: a room answers each note differently
     * (FluidSynth's rings 8 dB louder after e2 than after f2), and a neighbour's room is this file's, a semitone off.
     */
    fun roomGain(midi: Int): Float = roomGains[midi.coerceIn(plays) - plays.first]

    val loopLength: Int get() = loopEnd - loopStart
    val tailLength: Int get() = pcm.size - loopEnd

    /** The sample at [index] of the note as it is played: before the start is the first, past [loopEnd] goes round the loop. */
    fun at(index: Int): Float = pcm[
        when {
            index < 0 -> 0
            index < loopEnd -> index
            else -> loopStart + (index - loopEnd) % loopLength
        },
    ] * scale

    /** The sample at [index] of the room's tail, from the moment the note is let go: nothing before it or past its end. */
    fun tailAt(index: Int): Float = if (index < 0 || index >= tailLength) 0f else pcm[loopEnd + index] * tailScale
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
private fun hermite(y0: Float, y1: Float, y2: Float, y3: Float, t: Float): Float {
    val c1 = 0.5f * (y2 - y0)
    val c2 = y0 - 2.5f * y1 + 2f * y2 - 0.5f * y3
    val c3 = 0.5f * (y3 - y0) + 1.5f * (y1 - y2)
    return ((c3 * t + c2) * t + c1) * t + y1
}
