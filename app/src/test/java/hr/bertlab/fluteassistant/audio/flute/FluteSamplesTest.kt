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
            // A room answers each note differently: a neighbour's is the file's, louder or quieter by up to 9 dB.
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

    @Test
    fun `a note it cannot read is an IOException`() {
        fun list(vararg lines: String) = FluteSamples { name ->
            if (name == "notes.txt") lines.joinToString("\n").byteInputStream() else "not a wav".byteInputStream()
        }
        val missing = FluteSamples { name -> throw FileNotFoundException(name) }
        assertThrows(IOException::class.java) { missing.note(60) }
        val noWav = list("61 60 62 277.0 1.0 10 100 0.2 200.0 1 1 1")
        assertThrows(IOException::class.java) { noWav.note(61) }
        assertThrows(IOException::class.java) { noWav.note(60) } // plays from 61's
        val empty = list("# nothing")
        assertThrows(IOException::class.java) { empty.note(60) }
    }

    /** A note no file names is not played from a neighbour: the neighbour may be of another recording. */
    @Test
    fun `a note no file names, or two do, is an IOException`() {
        fun list(vararg lines: String) = FluteSamples { name ->
            if (name == "notes.txt") lines.joinToString("\n").byteInputStream() else throw FileNotFoundException(name)
        }
        val gap = list("61 60 61 277.0 1.0 10 100 0.2 200.0 1 1", "64 63 65 330.0 1.0 10 100 0.2 200.0 1 1 1")
        assertTrue(assertThrows(IOException::class.java) { gap.note(62) }.message.orEmpty().contains("62"))
        val twice = list("61 60 62 277.0 1.0 10 100 0.2 200.0 1 1 1", "64 62 65 330.0 1.0 10 100 0.2 200.0 1 1 1 1")
        assertThrows(IOException::class.java) { twice.note(60) }
        val outside = list("61 59 62 277.0 1.0 10 100 0.2 200.0 1 1 1 1")
        assertThrows(IOException::class.java) { outside.note(60) }
        val notItsOwn = list("61 62 63 277.0 1.0 10 100 0.2 200.0 1 1")
        assertThrows(IOException::class.java) { notItsOwn.note(62) }
        val oldList = list("60 260.0 1.0 10 100")
        assertThrows(IOException::class.java) { oldList.note(60) }
        val notANumber = list("61 60 62 277.0 loud 10 100 0.2 200.0 1 1 1")
        assertThrows(IOException::class.java) { notANumber.note(60) }
        val aRoomShort = list("61 60 62 277.0 1.0 10 100 0.2 200.0 1 1")
        assertThrows(IOException::class.java) { aRoomShort.note(60) }
    }
}
