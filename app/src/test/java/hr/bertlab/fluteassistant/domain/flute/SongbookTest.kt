// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.edit.HoldLength.EIGHTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A book of the shelf as its cover shows it. The stored strings' decoding is `LegacyBooksTest` since 2026-11-26. */
class SongbookTest {

    @Test
    fun `cover notes are the first five notes, rests and breaths skipped`() {
        val book = Book(
            score(
                rest(QUARTER), note(60, QUARTER), Breath, note(62, QUARTER), note(64, QUARTER),
                note(65, QUARTER), note(67, QUARTER), note(69, QUARTER),
            ),
        )
        assertEquals(listOf(60, 62, 64, 65, 67), book.coverNotes.map { it.midi })
        assertEquals(6, book.noteCount)
        assertTrue(Book().isEmpty)
        assertFalse(Book(score(rest(QUARTER))).isEmpty)
    }

    @Test
    fun `a book whose only notes are the piano's is a piano's book`() {
        // Since 2026-12-10 (the user's pick A): its cover shows the piano's picture, and a screen reader says "piano",
        // where it said "0 notes" over an empty solid label.
        val piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER), Hand.LOWER)))
        assertTrue(Book(score().copy(piano = piano)).pianoOnly)
        assertTrue("rests on the flute's line are no notes", Book(score(rest(QUARTER)).copy(piano = piano)).pianoOnly)
        assertFalse("a flute note is the cover's", Book(score(note(60, QUARTER)).copy(piano = piano)).pianoOnly)
        assertFalse(Book().pianoOnly)
        assertFalse(Book(score(note(60, QUARTER))).pianoOnly)
        assertFalse("a piano of silence sounds nothing", Book(score(rest(QUARTER)).copy(piano = PianoPart.of(emptyList(), PianoTime(96)))).pianoOnly)
    }

    @Test
    fun `a tie counts as one note, as the staff draws it`() {
        val book = Book(score(note(60, QUARTER), note(60, EIGHTH, joined = true), note(64, QUARTER, joined = true)))
        assertEquals(2, book.noteCount)
        assertEquals("a tied note is one note on the cover too (2026-11-26)", listOf(60, 64), book.coverNotes.map { it.midi })
    }
}
