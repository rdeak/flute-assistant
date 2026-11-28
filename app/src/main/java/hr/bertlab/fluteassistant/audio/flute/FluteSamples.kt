// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * The app's flute voice since 2026-11-28: a real flute, one recording for each note c1 to c4 (MIDI 60 to 96), from
 * the University of Iowa's Musical Instrument Samples (a flute without vibrato, mezzo forte), cut by
 * `tools/FluteSamples.java` into the app's `assets/flute`: `<midi>.wav` (16-bit mono) and `notes.txt`, which gives
 * for each note the pitch the flutist played, the gain that makes it as loud as a sine peaking at 1, and its loop.
 * The flute's keys and Play ([SustainedToneSynth]), the tuner's note and the notes game's notes ([hr.bertlab.fluteassistant.audio.tuner.ReferenceToneSynth])
 * all play from here, so the app has one flute.
 *
 * A note is read the first time it is asked for and kept (37 notes, 2.6 MB); [loadAll] reads them all at once, off
 * the render thread's clock. Thread-safe. Pure Kotlin: [open] opens a file of the folder by its name (the app's
 * assets on a phone, `src/main/assets/flute` in a test) and throws [IOException] when it cannot.
 */
class FluteSamples(private val open: (String) -> InputStream) {

    private class Entry(val pitchHz: Double, val gain: Float, val loopStart: Int, val loopEnd: Int)

    private var entries: Map<Int, Entry>? = null
    private val notes = arrayOfNulls<FluteNote>(HIGHEST - LOWEST + 1)

    /** The recording [frequencyHz] is played from: the nearest note, c1 for anything lower and c4 for anything higher. */
    fun noteFor(frequencyHz: Double): FluteNote {
        require(frequencyHz > 0.0) { "frequency must be positive" }
        return note(NoteMath.exactMidi(frequencyHz).roundToInt().coerceIn(LOWEST, HIGHEST))
    }

    /** The recording of [midi], [LOWEST] to [HIGHEST]. */
    @Synchronized
    fun note(midi: Int): FluteNote {
        require(midi in LOWEST..HIGHEST) { "no recording of $midi" }
        notes[midi - LOWEST]?.let { return it }
        val entry = entries()[midi] ?: throw IOException("notes.txt lists no $midi")
        return read(midi, entry).also { notes[midi - LOWEST] = it }
    }

    /** Reads every note now, so none is read while a key waits for it. */
    fun loadAll() {
        for (midi in LOWEST..HIGHEST) note(midi)
    }

    private fun entries(): Map<Int, Entry> = entries ?: open(LIST).bufferedReader().useLines { lines ->
        lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.associate { line ->
            val f = line.split(Regex("\\s+"))
            if (f.size != 5) throw IOException("notes.txt: \"$line\"")
            f[0].toInt() to Entry(f[1].toDouble(), f[2].toFloat(), f[3].toInt(), f[4].toInt())
        }
    }.also { entries = it }

    private fun read(midi: Int, entry: Entry): FluteNote {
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
                    return FluteNote(midi, sampleRate, entry.pitchHz, entry.gain / 32768f, pcm, entry.loopStart, entry.loopEnd)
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
 * One recorded note: [pcm] at [sampleRate], where the flutist's [pitchHz] sounds; [scale] turns a sample into the
 * loudness of a sine peaking at 1. It plays from its start, where the tool cut it: the note at its level and in its
 * colour behind a 45 ms rise, on the breath the flutist blew before that very note, as a tongued note comes (the
 * flutist's own soft start is left out since 2026-11-28, it made the voice "not crisp"; a 20 ms rise with no breath
 * made a quick tap a struck note, a piano's). From [loopEnd] it goes back to [loopStart] for as long as it is held:
 * the recording's last 50 ms were crossfaded into the 50 ms before [loopStart], so the jump is seamless.
 */
class FluteNote(
    val midi: Int,
    val sampleRate: Int,
    val pitchHz: Double,
    val scale: Float,
    private val pcm: ShortArray,
    val loopStart: Int,
    val loopEnd: Int,
) {
    val loopLength: Int get() = loopEnd - loopStart

    /** The sample at [index] of the note as it is played: before the start is the first, past [loopEnd] goes round the loop. */
    fun at(index: Int): Float = pcm[
        when {
            index < 0 -> 0
            index < loopEnd -> index
            else -> loopStart + (index - loopEnd) % loopLength
        },
    ] * scale
}

/**
 * Reads one [FluteNote] at a pitch, from its start (or, for a note joined to the one before, from its loop) and round
 * its loop for as long as it sounds: [step] recorded samples for each sample out, so that the flutist's pitch lands
 * exactly on the one asked for, at the output's rate, with a four-point Hermite interpolation between samples.
 * One thread at a time.
 */
internal class SampleVoice {
    var note: FluteNote? = null
        private set
    private var position = 0.0
    private var step = 0.0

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
        val t = (position - i).toFloat()
        val y0 = note.at(i - 1)
        val y1 = note.at(i)
        val y2 = note.at(i + 1)
        val y3 = note.at(i + 2)
        val c1 = 0.5f * (y2 - y0)
        val c2 = y0 - 2.5f * y1 + 2f * y2 - 0.5f * y3
        val c3 = 0.5f * (y3 - y0) + 1.5f * (y1 - y2)
        position += step
        if (position >= note.loopEnd) position -= note.loopLength
        return ((c3 * t + c2) * t + c1) * t + y1
    }
}
