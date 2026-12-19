// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.tuner.Accidental
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling

/** A letter a note is written on, MusicXML's `step`: C to B, in the staff's order. */
enum class Letter { C, D, E, F, G, A, B }

/**
 * A written pitch, MusicXML's `pitch`: the [letter] it is written on (`step`), what it [alter]s it by in semitones
 * (`alter`: 1 a sharp, −1 a flat) and its [octave] (`octave`, scientific: octave 4 holds middle C, MIDI 60). The one home
 * of what is true of F♯5 alone: its MIDI number, its staff place and its sign are worked out from it. A MIDI number
 * becomes a pitch by the app's one spelling ([of], `NoteSpelling`: C♯ E♭ F♯ G♯ B♭).
 */
data class Pitch(val letter: Letter, val alter: Int, val octave: Int) {
    /** The MIDI number it sounds: 60 for C4. */
    val midi: Int get() = SEMITONES_PER_OCTAVE * (octave + 1) + NoteSpelling.whiteOf(letter.ordinal) + alter

    /** Where it is written on the treble staff, one place a line or a space: 0 for c¹ (C4), 2 for the bottom line. */
    val place: Int get() = letter.ordinal + Letter.entries.size * (octave - MIDDLE_C_OCTAVE)

    /** The sign its alter is written with: a sharp for 1, a flat for −1, none for 0. */
    val sign: Accidental?
        get() = when (alter) {
            1 -> Accidental.SHARP
            -1 -> Accidental.FLAT
            else -> null
        }

    companion object {
        private const val SEMITONES_PER_OCTAVE = 12
        private const val MIDDLE_C_OCTAVE = 4

        /** [midi] spelled the app's one way ([NoteSpelling]): a black note on its letter with a sharp or a flat. */
        fun of(midi: Int): Pitch {
            val natural = NoteSpelling.naturalOf(midi)
            return Pitch(Letter.entries[NoteSpelling.letterOf(midi)], midi - natural, natural.floorDiv(SEMITONES_PER_OCTAVE) - 1)
        }

        /**
         * A [heard] sound named as the [written] note is spelled when it is that note in any octave (since 2026-12-02: a
         * written D♯ played right is "D♯", never "E♭" under its "D♯" name); any other sound, or none written, the app's
         * one way ([of]).
         */
        fun spelledLike(heard: Int, written: Pitch?): Pitch {
            if (written == null || (heard - written.midi).mod(SEMITONES_PER_OCTAVE) != 0) return of(heard)
            return written.copy(octave = written.octave + (heard - written.midi) / SEMITONES_PER_OCTAVE)
        }
    }
}
