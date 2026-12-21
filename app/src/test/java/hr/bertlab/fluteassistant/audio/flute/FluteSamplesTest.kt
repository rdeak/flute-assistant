// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.audio.flute

import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.math.abs
import kotlin.math.round

class FluteSamplesTest {

    private val samples = appFluteSamples

    /**
     * The soundfont's flute is nine recordings, each serving a range of notes; a file is made from the recording
     * FluidSynth plays its notes from, and `notes.txt` names them. A note plays from the file that names it, a
     * semitone off at the most, never from the nearest (which may be of another recording).
     */
    @Test
    fun `every note plays from the file that names it`() {
        assertEquals(FluteRange.LOWEST_MIDI, FluteSamples.LOWEST)
        assertEquals(FluteRange.HIGHEST_MIDI, FluteSamples.HIGHEST)
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val note = samples.note(midi)
            assertTrue("$midi plays from ${note.midi}, which plays ${note.plays}", midi in note.plays && abs(note.midi - midi) <= 1)
            assertEquals(48_000, note.sampleRate)
            assertTrue("$midi: loop ${note.loopStart}..${note.loopEnd}", note.loopStart > 0 && note.loopLength > note.sampleRate * 2 / 5)
            assertTrue("$midi: a room of ${note.tailLength} samples", note.tailLength > note.sampleRate / 2)
            assertTrue("$midi: release ${note.releaseDbPerSecond}", note.releaseDbPerSecond in 150.0..350.0)
            // A room answers each note differently: a neighbor's is the file's, louder or quieter by up to 9 dB.
            assertTrue("$midi: room ${note.roomGain(midi)}", note.roomGain(midi) in 0.35f..2.83f)
            if (midi == note.midi) assertEquals(1f, note.roomGain(midi), 0f)
        }
        // The soundfont's ranges: d1 is of the c sharp recording, e flat1 of the e one.
        assertEquals(61, samples.note(62).midi)
        assertEquals(64, samples.note(63).midi)
        assertEquals(70, samples.note(71).midi)
        assertEquals(72, samples.note(73).midi)
        assertEquals(74, samples.note(75).midi)
        assertEquals(95, samples.note(96).midi)
        assertSame(samples.note(60), samples.note(62))
    }

    /** FluidSynth plays each note within a fraction of a semitone of it; the app corrects the rest. */
    @Test
    fun `each file is of its own note`() {
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val note = samples.note(midi)
            val cents = NoteMath.centsBetween(note.pitchHz, note.midi)
            assertTrue("${note.midi} was played $cents cents off", abs(cents) < 40.0)
        }
    }

    @Test
    fun `a frequency plays from its note's file`() {
        assertEquals(70, samples.noteFor(440.0).midi)
        assertEquals(70, samples.noteFor(NoteMath.midiToFrequency(71)).midi)
        assertEquals(61, samples.noteFor(200.0).midi)
        assertEquals(95, samples.noteFor(3000.0).midi)
        assertSame(samples.note(72), samples.noteFor(NoteMath.midiToFrequency(72)))
    }

    @Test
    fun `past its loop a note goes round the loop`() {
        val note = samples.note(71)
        for (k in listOf(0, 1, 100, note.loopLength - 1, note.loopLength, 3 * note.loopLength + 7)) {
            assertEquals(note.at(note.loopStart + k % note.loopLength), note.at(note.loopEnd + k), 0f)
        }
        assertEquals(note.at(0), note.at(-1), 0f)
    }

    /** After the loop a file holds the room alone, from the moment FluidSynth's note was let go. */
    @Test
    fun `the room's tail is read from its start and ends in silence`() {
        val note = samples.note(72)
        assertEquals(0f, note.tailAt(-1), 0f)
        assertEquals(0f, note.tailAt(note.tailLength), 0f)
        assertEquals(0f, note.tailAt(note.tailLength - 1), 1e-3f)
        assertTrue((0 until note.sampleRate / 10).any { abs(note.tailAt(it)) > 0.01f })
        // The room is under the note it follows.
        val room = (0 until note.sampleRate / 10).maxOf { abs(note.tailAt(it)) }
        val held = (note.loopStart until note.loopEnd).maxOf { abs(note.at(it)) }
        assertTrue("room $room against the note's $held", room < held / 2)
    }

    /**
     * Beside each file stands its note made steady, for where a note is listened to for its pitch (the tuner's, the
     * notes game's): of the same file, at its pitch and its loudness, with a loop of its own as long as the file's
     * (one round of its overtones' coming and going), and the file's own room.
     */
    @Test
    fun `every note has its steady note, of the same file`() {
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val note = samples.note(midi)
            val steady = samples.steadyNote(midi)
            assertTrue("$midi: the steady note is another than the flute's", steady !== note)
            assertEquals(note.midi, steady.midi)
            assertEquals(note.plays, steady.plays)
            assertEquals(note.sampleRate, steady.sampleRate)
            assertEquals(note.pitchHz, steady.pitchHz, 0.0)
            assertEquals(note.scale, steady.scale, 0f)
            assertEquals(note.releaseDbPerSecond, steady.releaseDbPerSecond, 0.0)
            assertEquals(note.roomGain(midi), steady.roomGain(midi), 0f)
            val rate = steady.sampleRate
            assertTrue("$midi: steady from ${steady.loopStart}", steady.loopStart in rate * 20 / 100..rate * 27 / 100)
            assertTrue("$midi: a steady loop of ${steady.loopLength}, the file's ${note.loopLength}", abs(steady.loopLength - note.loopLength) <= note.loopLength / 100)
            // The loop is a whole number of the note's periods, so every overtone goes round it with no seam.
            val periods = steady.loopLength * steady.pitchHz / rate
            assertEquals("$midi: $periods periods in its loop", 0.0, periods - round(periods), 0.01)
            assertEquals(note.tailLength, steady.tailLength)
            for (i in listOf(0, 1, 500, note.tailLength / 2, note.tailLength - 1)) assertEquals(note.tailAt(i), steady.tailAt(i), 0f)
            assertEquals(0f, steady.tailAt(steady.tailLength), 0f)
        }
        assertSame(samples.steadyNote(60), samples.steadyNote(62))
        assertSame(samples.steadyNote(72), samples.steadyNoteFor(NoteMath.midiToFrequency(72)))
        assertEquals(61, samples.steadyNoteFor(200.0).midi)
    }

    /** The steady note keeps the flute's own start: until its pitch begins to be brought to the note's, just under 80 ms after the tone begins, it is the file, sample for sample. */
    @Test
    fun `a steady note begins as its file does`() {
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val note = samples.note(midi)
            val steady = samples.steadyNote(midi)
            for (i in 0 until note.sampleRate * 75 / 1000) assertEquals("$midi at $i", note.at(i), steady.at(i), 0f)
        }
    }

    /**
     * A steady note that cannot be read is told when it is asked for; the flute's own notes are read and play without
     * it, so the flute's keys never fall silent over a file only the tuner plays.
     */
    @Test
    fun `a steady note it cannot read is an IOException, and the flute's own notes are read without it`() {
        val noSteady = FluteSamples { name ->
            if (name.endsWith("-steady.wav")) throw FileNotFoundException(name)
            java.io.File("src/main/assets/${FluteSamples.FOLDER}", name).inputStream()
        }
        noSteady.loadAll()
        assertEquals(70, noSteady.note(69).midi)
        assertThrows(IOException::class.java) { noSteady.steadyNote(69) }
        assertThrows(IOException::class.java) { noSteady.loadAll(steady = true) }
    }

    /** A 16-bit mono WAV of [samples] samples at [rate], with a `fmt ` chunk of [fmtSize] bytes and a data chunk that says it holds [dataSize]. */
    private fun wav(rate: Int = 48_000, samples: Int = 400, fmtSize: Int = 16, dataSize: Int = 2 * samples, data: Boolean = true): ByteArray {
        val bytes = java.nio.ByteBuffer.allocate(20 + fmtSize + if (data) 8 + 2 * samples else 0).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        bytes.put("RIFF".toByteArray()).putInt(bytes.capacity() - 8).put("WAVE".toByteArray())
        bytes.put("fmt ".toByteArray()).putInt(fmtSize)
        val fmt = java.nio.ByteBuffer.allocate(16).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        fmt.putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        bytes.put(fmt.array(), 0, fmtSize)
        if (data) {
            bytes.put("data".toByteArray()).putInt(dataSize)
            repeat(samples) { bytes.putShort((it % 100).toShort()) }
        }
        return bytes.array()
    }

    /** The list's one line for a file of 400 samples, with its steady note's loop [steadyLoop]. */
    private fun filesOf(steadyLoop: String = "10 300", open: (String) -> ByteArray) = FluteSamples { name ->
        if (name == "notes.txt") "61 60 62 277.0 1.0 10 100 0.2 200.0 $steadyLoop 1 1 1".byteInputStream() else open(name).inputStream()
    }

    @Test
    fun `a steady note whose loop is outside its file, or at another rate than its file, is an IOException`() {
        val good = filesOf { wav() }
        assertEquals(61, good.note(60).midi)
        assertTrue(good.steadyNote(60).isSteady)
        val loopPastTheEnd = filesOf(steadyLoop = "10 401") { wav() }
        assertEquals(61, loopPastTheEnd.note(60).midi)
        assertTrue(assertThrows(IOException::class.java) { loopPastTheEnd.steadyNote(60) }.message.orEmpty().contains("61-steady.wav"))
        val loopFromNothing = filesOf(steadyLoop = "0 300") { wav() }
        assertThrows(IOException::class.java) { loopFromNothing.steadyNote(60) }
        val noLoop = filesOf(steadyLoop = "300 302") { wav() }
        assertThrows(IOException::class.java) { noLoop.steadyNote(60) }
        val anotherRate = filesOf { name -> if (name.endsWith("-steady.wav")) wav(rate = 44_100) else wav() }
        assertEquals(61, anotherRate.note(60).midi)
        assertTrue(assertThrows(IOException::class.java) { anotherRate.steadyNote(60) }.message.orEmpty().contains("44100"))
    }

    /** A broken file is an IOException, which the player reports as a note it could not load: never another exception, never a huge array. */
    @Test
    fun `a WAV with a short format chunk, or a chunk longer than the file, is an IOException`() {
        val shortFormat = filesOf { wav(fmtSize = 8) }
        assertThrows(IOException::class.java) { shortFormat.note(60) }
        val endsInAShortFormat = filesOf { wav(fmtSize = 8, data = false) }
        assertThrows(IOException::class.java) { endsInAShortFormat.note(60) }
        val pastTheEnd = filesOf { wav(dataSize = 2 * 400 + 2) }
        assertThrows(IOException::class.java) { pastTheEnd.note(60) }
        // A size that, added to where the chunk begins, wraps round to a small number.
        val wraps = filesOf { wav(dataSize = Int.MAX_VALUE) }
        assertThrows(IOException::class.java) { wraps.note(60) }
        val negative = filesOf { wav(dataSize = -2) }
        assertThrows(IOException::class.java) { negative.note(60) }
    }

    @Test
    fun `a note it cannot read is an IOException`() {
        fun list(vararg lines: String) = FluteSamples { name ->
            if (name == "notes.txt") lines.joinToString("\n").byteInputStream() else "not a wav".byteInputStream()
        }
        val missing = FluteSamples { name -> throw FileNotFoundException(name) }
        assertThrows(IOException::class.java) { missing.note(60) }
        val noWav = list("61 60 62 277.0 1.0 10 100 0.2 200.0 10 100 1 1 1")
        assertThrows(IOException::class.java) { noWav.note(61) }
        assertThrows(IOException::class.java) { noWav.note(60) } // plays from 61's
        val empty = list("# nothing")
        assertThrows(IOException::class.java) { empty.note(60) }
    }

    /** A note no file names is not played from a neighbor: the neighbor may be of another recording. */
    @Test
    fun `a note no file names, or two do, is an IOException`() {
        fun list(vararg lines: String) = FluteSamples { name ->
            if (name == "notes.txt") lines.joinToString("\n").byteInputStream() else throw FileNotFoundException(name)
        }
        val gap = list("61 60 61 277.0 1.0 10 100 0.2 200.0 10 100 1 1", "64 63 65 330.0 1.0 10 100 0.2 200.0 10 100 1 1 1")
        assertTrue(assertThrows(IOException::class.java) { gap.note(62) }.message.orEmpty().contains("62"))
        val twice = list("61 60 62 277.0 1.0 10 100 0.2 200.0 10 100 1 1 1", "64 62 65 330.0 1.0 10 100 0.2 200.0 10 100 1 1 1 1")
        assertThrows(IOException::class.java) { twice.note(60) }
        val outside = list("61 59 62 277.0 1.0 10 100 0.2 200.0 10 100 1 1 1 1")
        assertThrows(IOException::class.java) { outside.note(60) }
        val notItsOwn = list("61 62 63 277.0 1.0 10 100 0.2 200.0 10 100 1 1")
        assertThrows(IOException::class.java) { notItsOwn.note(62) }
        val oldList = list("60 260.0 1.0 10 100")
        assertThrows(IOException::class.java) { oldList.note(60) }
        val notANumber = list("61 60 62 277.0 loud 10 100 0.2 200.0 10 100 1 1 1")
        assertThrows(IOException::class.java) { notANumber.note(60) }
        val aRoomShort = list("61 60 62 277.0 1.0 10 100 0.2 200.0 10 100 1 1")
        assertThrows(IOException::class.java) { aRoomShort.note(60) }
        // The list of before 2026-12-01, with no steady loop: its files have no steady notes beside them.
        val noSteadyLoop = list("61 60 62 277.0 1.0 10 100 0.2 200.0 1 1 1")
        assertThrows(IOException::class.java) { noSteadyLoop.note(60) }
        val steadyLoopNotANumber = list("61 60 62 277.0 1.0 10 100 0.2 200.0 10 long 1 1 1")
        assertThrows(IOException::class.java) { steadyLoopNotANumber.note(60) }
    }
}
