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
     * The flute was recorded every third semitone (Ixox Flute, since 2026-11-30): a note with no recording of its own
     * plays from the nearest one, never more than [REACH] semitones off (a semitone, but for the three notes over a3).
     */
    @Test
    fun `a recording near every note of the flute`() {
        assertEquals(FluteRange.LOWEST_MIDI, FluteSamples.LOWEST)
        assertEquals(FluteRange.HIGHEST_MIDI, FluteSamples.HIGHEST)
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val note = samples.note(midi)
            assertTrue("$midi plays from ${note.midi}", abs(note.midi - midi) <= REACH)
            assertEquals(44_100, note.sampleRate)
            assertTrue("$midi: loop ${note.loopStart}..${note.loopEnd}", note.loopStart > 0 && note.loopLength > note.sampleRate * 2 / 5)
        }
    }

    @Test
    fun `a note plays from the nearest recording`() {
        assertEquals(60, samples.note(60).midi)
        assertEquals(60, samples.note(61).midi)
        assertEquals(63, samples.note(62).midi)
        assertEquals(69, samples.note(70).midi)
        assertEquals(72, samples.note(71).midi)
        assertEquals(93, samples.note(96).midi)
        assertSame(samples.note(60), samples.note(61))
    }

    /** The flutist played each recorded note within a fraction of a semitone of it; the app corrects the rest. */
    @Test
    fun `each recording is of its own note`() {
        for (midi in FluteSamples.LOWEST..FluteSamples.HIGHEST) {
            val note = samples.note(midi)
            val cents = NoteMath.centsBetween(note.pitchHz, note.midi)
            assertTrue("${note.midi} was played $cents cents off", abs(cents) < 40.0)
        }
    }

    @Test
    fun `a frequency plays from the recording nearest its note`() {
        assertEquals(69, samples.noteFor(440.0).midi)
        assertEquals(72, samples.noteFor(NoteMath.midiToFrequency(71)).midi)
        assertEquals(69, samples.noteFor(475.0).midi) // a third of a semitone over b flat, which plays from a1
        assertEquals(60, samples.noteFor(200.0).midi)
        assertEquals(93, samples.noteFor(3000.0).midi)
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

    @Test
    fun `a note it cannot read is an IOException`() {
        val missing = FluteSamples { name -> throw FileNotFoundException(name) }
        assertThrows(IOException::class.java) { missing.note(60) }
        val noWav = FluteSamples { name ->
            if (name == "notes.txt") "60 260.0 1.0 10 100\n".byteInputStream() else "not a wav".byteInputStream()
        }
        assertThrows(IOException::class.java) { noWav.note(60) }
        assertThrows(IOException::class.java) { noWav.note(61) } // plays from 60's
        val empty = FluteSamples { name -> if (name == "notes.txt") "# nothing\n".byteInputStream() else throw FileNotFoundException(name) }
        assertThrows(IOException::class.java) { empty.note(60) }
    }

    private companion object {
        const val REACH = 3
    }
}
