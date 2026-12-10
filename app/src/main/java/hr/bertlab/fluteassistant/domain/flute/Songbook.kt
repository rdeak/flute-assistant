// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.Pitch as WrittenPitch

/**
 * One saved tune of the flute tab, a "book" on the child's shelf: its [score], with the speed and beat it was written at
 * (since 2026-11-26 a MusicXML file, `BookStore`). While a book is open its speed and beat are the metronome's, so the
 * speed knob and the metronome's stage change the open book; a book that is closed keeps its own.
 */
data class Book(val score: Score = Score()) {
    /**
     * True when the book has no step at all, neither the flute's nor the piano's (since 2026-12-08); a book holding only a
     * rest is not empty (a breath never stands alone).
     */
    val isEmpty: Boolean get() = score.line.items.isEmpty() && score.piano.isEmpty

    /**
     * True when the piano holds notes and the flute's line none (rests are none): the cover shows the piano's picture and
     * a screen reader says "piano" (since 2026-12-10, the user's pick A of the review; "0 notes" over an empty solid label
     * before). A child gets one by writing a piano and sponging the flute, whose 🧽 never wipes the piano.
     */
    val pianoOnly: Boolean get() = noteCount == 0 && score.piano.notes.isNotEmpty()

    /** How many notes the staff draws: a sounding note of the line each (a tie is one note); rests and breaths are not counted. */
    val noteCount: Int get() = score.line.items.count { it is Sounding }

    /** The first [Songbook.COVER_NOTES] notes as written (D♯ a file's D♯, since 2026-12-02), which the shelf draws on the book's cover. */
    val coverNotes: List<WrittenPitch>
        get() = score.line.items.filterIsInstance<Sounding>().take(Songbook.COVER_NOTES).map { it.pitch }
}

/** The shelf of [SIZE] books the flute tab keeps, each with its own picture. */
object Songbook {
    /** Books on the shelf: six fixed places, each with its own picture. */
    const val SIZE = 6

    /** Notes of a book drawn on its cover. */
    const val COVER_NOTES = 5
}
