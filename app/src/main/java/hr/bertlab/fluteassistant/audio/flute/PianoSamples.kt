// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import java.io.IOException
import java.io.InputStream

/**
 * The app's piano voice: the Grand Piano of MuseScore General, the soundfont of the app's flute (by Frank Wen, Michael
 * Cowgill and S. Christian Collins, MIT: credited in `NOTICE` and in the app's credits, its notice in `LICENSE.txt`
 * beside the files), as FluidSynth plays it. The app has no FluidSynth: `tools/PianoSamples.java` runs it once and writes
 * the app's `assets/piano`: eighteen files, every fifth key, each the key struck and left to ring, and `notes.txt`, which
 * gives for each the keys it plays (two either side of its own) and the gain that makes middle C's first half second
 * as loud as a sine peaking at 1, one gain for all, so the piano is as even as FluidSynth plays it.
 *
 * [load] reads every file at once (4.75 MB), off the render thread: the flute's stream asks for it when a tune with a
 * piano is on the stage. Until then, and when the files cannot be read, there is no piano ([fileFor] is null) and the
 * flute plays on alone. Thread-safe. Pure Kotlin: [open] opens a file of the folder by its name (the app's assets on a
 * phone, `src/main/assets/piano` in a test) and throws [IOException] when it cannot.
 */
class PianoSamples(private val open: (String) -> InputStream) {

    /** Every key's file, A0 first, once all are read: the render thread looks here, with no lock and nothing allocated. */
    @Volatile
    private var files: Array<PianoFile>? = null

    val isLoaded: Boolean get() = files != null

    /** Reads every file now; once read, a second call does nothing. Throws [IOException] when one cannot be read. */
    @Synchronized
    fun load() {
        if (files != null) return
        val byKey = arrayOfNulls<PianoFile>(HIGHEST - LOWEST + 1)
        val lines = open(LIST).bufferedReader().useLines { all -> all.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toList() }
        for (line in lines) {
            val f = line.split(Regex("\\s+"))
            val bad = IOException("notes.txt: \"$line\"")
            if (f.size != FIELDS) throw bad
            val midi = f[0].toIntOrNull() ?: throw bad
            val plays = (f[1].toIntOrNull() ?: throw bad)..(f[2].toIntOrNull() ?: throw bad)
            val gain = f[3].toFloatOrNull() ?: throw bad
            if (plays.first < LOWEST || plays.last > HIGHEST || midi !in plays || gain <= 0f) throw bad
            val (sampleRate, pcm) = readMonoWav("$midi.wav", open)
            if (sampleRate <= 0 || pcm.isEmpty()) throw IOException("$midi.wav is empty")
            val file = PianoFile(midi, sampleRate, gain / 32768f, pcm)
            for (key in plays) {
                if (byKey[key - LOWEST] != null) throw IOException("notes.txt: two files play $key")
                byKey[key - LOWEST] = file
            }
        }
        files = Array(byKey.size) { byKey[it] ?: throw IOException("notes.txt: no file plays ${it + LOWEST}") }
    }

    /** The file [midi] plays from, once [load] has read them; null before, and off the piano. */
    internal fun fileFor(midi: Int): PianoFile? = files?.getOrNull(midi - LOWEST)

    companion object {
        /** A0 and C8, a piano's lowest and highest keys. */
        const val LOWEST = 21
        const val HIGHEST = 108

        /** The folder in the app's assets. */
        const val FOLDER = "piano"
        private const val LIST = "notes.txt"
        private const val FIELDS = 4
    }
}

/** One file of the piano: the key [midi] struck, [scale] turning a sample into the loudness of a sine peaking at 1. */
internal class PianoFile(val midi: Int, val sampleRate: Int, private val scale: Float, private val pcm: ShortArray) {
    val length: Int get() = pcm.size

    /** The sample at [index]: nothing before the strike or after the end. */
    fun at(index: Int): Float = if (index < 0 || index >= pcm.size) 0f else pcm[index] * scale
}
