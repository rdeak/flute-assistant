// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.score

import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.tuner.FluteRange
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling
import org.junit.Assert.assertEquals
import org.junit.Test

class PitchTest {

    @Test
    fun `a midi number is spelled the app's way`() {
        assertEquals(Pitch(Letter.C, 0, 4), Pitch.of(60))
        assertEquals(Pitch(Letter.C, 1, 4), Pitch.of(61))
        assertEquals(Pitch(Letter.E, -1, 4), Pitch.of(63))
        assertEquals(Pitch(Letter.B, -1, 4), Pitch.of(70))
        assertEquals(Pitch(Letter.C, 0, 7), Pitch.of(96))
    }

    @Test
    fun `a black note sits on its letter's place`() {
        assertEquals(StaffNotes.positionOf(65), Pitch.of(66).place) // F♯ on F
        assertEquals(StaffNotes.positionOf(71), Pitch.of(70).place) // B♭ on B
        assertEquals(StaffNotes.positionOf(64), Pitch.of(63).place) // E♭ on E
        assertEquals(0, Pitch.of(61).place)                         // C♯4 on c1
        assertEquals(StaffNotes.positionOf(84), Pitch.of(84).place)
        assertEquals(21, Pitch.of(96).place) // c4 (C7), five ledger lines over the staff
    }

    @Test
    fun `every note of the flute comes back as its number, on its place, with its sign`() {
        for (midi in FluteRange.midiRange) {
            assertEquals(midi, Pitch.of(midi).midi)
            assertEquals(NoteSpelling.placeOf(midi), Pitch.of(midi).place)
            assertEquals(NoteSpelling.signOf(midi), Pitch.of(midi).sign)
        }
    }
}
