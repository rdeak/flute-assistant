// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.data.musicxml.MusicXmlReader
import hr.bertlab.fluteassistant.data.musicxml.MusicXmlWriter
import hr.bertlab.fluteassistant.domain.flute.FirstTuneState.DUE
import hr.bertlab.fluteassistant.domain.flute.FirstTuneState.SETTLED
import hr.bertlab.fluteassistant.domain.flute.FirstTuneState.UNKNOWN
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.sum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The tune a new install finds in slot 1 and when it is due (spec `2026-12-22-onboarding-tour-design.md`, "Stage 1"). */
class FirstTuneTest {

    @Test
    fun `Twinkle is the website library's tune at a hundred`() {
        val file = MusicXmlReader.read(File("../site/public/musicxml/Twinkle, Twinkle.musicxml").readText())
        assertEquals(file.line.items, FirstTune.score.line.items)
        assertEquals(file.key, FirstTune.score.key)
        assertEquals(TimeSignature.FOUR_FOUR, FirstTune.score.time)
        assertEquals(100, FirstTune.score.tempo)
        assertEquals(42, FirstTune.score.line.items.size)
    }

    @Test
    fun `the first line is seven notes over two bars, and the tricky bit is inside it`() {
        val line = FirstTune.score.line.items.slice(FirstTune.FIRST_LINE)
        assertEquals(listOf(67, 67, 74, 74, 76, 76, 74), line.map { (it as Sounding).midi })
        assertEquals(Duration.WHOLE * 2, line.map { it.duration }.sum())
        assertEquals(2..4, FirstTune.TRICKY)
    }

    @Test
    fun `its piano is as long as the tune, under the flute, and thin`() {
        val piano = FirstTune.score.piano
        assertEquals(PianoTime(48 * PianoTime.PER_QUARTER), piano.end)
        val lowest = FirstTune.score.line.items.minOf { (it as Sounding).midi }
        assertTrue(piano.notes.all { it.pitch.midi < lowest })
        for ((at, struck) in piano.notes.groupBy { it.start }) {
            assertTrue("$at", struck.count { it.hand == Hand.UPPER } <= 2 && struck.count { it.hand == Hand.LOWER } <= 1)
        }
        assertEquals(Hand.entries.toSet(), piano.notes.map { it.hand }.toSet())
    }

    @Test
    fun `a book keeps it whole`() {
        assertEquals(FirstTune.score.piano, MusicXmlReader.read(MusicXmlWriter.write(FirstTune.score)).piano)
    }

    @Test
    fun `due on an untouched new install alone`() {
        assertTrue(FirstTune.due(UNKNOWN, neverUpdated = true, settingsEmpty = true, slotsEmpty = true))
        assertFalse("an update that kept nothing", FirstTune.due(UNKNOWN, neverUpdated = false, settingsEmpty = true, slotsEmpty = true))
        assertFalse("a restored phone, no tunes", FirstTune.due(UNKNOWN, neverUpdated = true, settingsEmpty = false, slotsEmpty = true))
        assertFalse("a restored phone, tunes", FirstTune.due(UNKNOWN, neverUpdated = true, settingsEmpty = true, slotsEmpty = false))
    }

    @Test
    fun `a save that failed is tried again, an erased tune is not`() {
        assertTrue(FirstTune.due(DUE, neverUpdated = true, settingsEmpty = false, slotsEmpty = true))
        assertFalse(FirstTune.due(DUE, neverUpdated = true, settingsEmpty = false, slotsEmpty = false))
        assertFalse(FirstTune.due(SETTLED, neverUpdated = true, settingsEmpty = false, slotsEmpty = true))
    }
}
