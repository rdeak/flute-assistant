// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Pulse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A written length, MusicXML's duration at four divisions to the quarter (2026-11-26: one type for every length). */
class DurationTest {

    @Test
    fun `lengths add, compare and divide`() {
        assertEquals(Duration(6), Duration.QUARTER + Duration.EIGHTH)
        assertEquals(Duration.EIGHTH, Duration(10) % Duration.QUARTER)
        assertEquals(2, Duration(10) / Duration.QUARTER)
        assertTrue(Duration.HALF > Duration.QUARTER)
        assertEquals(Duration(12), listOf(Duration.HALF, Duration.QUARTER).sum())
        assertEquals(1.5, Duration(6).quarters, 0.0)
        assertEquals(3.0, Duration(6).halfBeats, 0.0)
    }

    @Test
    fun `a pulse turns a length into milliseconds`() {
        assertEquals(500.0, Pulse(120).ms(Duration.QUARTER), 0.0) // 4/4: a click is a quarter
        assertEquals(500.0, Pulse(120, TimeSignature.SIX_EIGHT).ms(Duration.EIGHTH), 0.0) // 6/8: a click is an eighth
        assertEquals(Duration.EIGHTH, TimeSignature.SIX_EIGHT.click)
        assertEquals(Duration.HALF, TimeSignature.TWO_TWO.click)
    }

    /**
     * A length's divisions are the file's number: read only by [Duration] itself and by `data/musicxml` (the score's
     * `CLAUDE.md`); anything else asks in a named unit (`length / Duration.SIXTEENTH`, `.quarters`, `.halfBeats`).
     * Gradle runs a unit test in the module's folder.
     */
    @Test
    fun `the divisions are read only by the file's code`() {
        val sources = File("src/main/java/hr/bertlab/fluteassistant")
        val readers = sources.walkTopDown()
            .filter { it.extension == "kt" && ".divisions" in it.readText() }
            .map { it.relativeTo(sources).invariantSeparatorsPath }
            .filterNot { it == "domain/score/Duration.kt" || it.startsWith("data/musicxml/") }
            .toList()
        assertTrue("the app's sources are read", File(sources, "domain/score/Duration.kt").isFile)
        assertEquals(emptyList<String>(), readers)
    }
}
