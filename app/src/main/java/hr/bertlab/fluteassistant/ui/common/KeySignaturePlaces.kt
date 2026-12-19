// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.tuner.Accidental

/**
 * Where a key signature's signs stand on the treble staff, as a book prints them (moved here from the flute's
 * `StaffGeometry` on 2026-12-03, so the notes tab's scales game places its signs the same way: a tab never imports
 * another tab's `ui` package). Places are `Pitch.place`'s: 0 for c¹, 2 for the bottom line. Only where each sign
 * stands: the room it takes and what is drawn are each staff's own.
 */
object KeySignaturePlaces {
    /** One sign of a key signature: a [sign] on the staff's [place]. */
    data class Placed(val place: Int, val sign: Accidental)

    /**
     * [key]'s signs in the order they are written: sharps on F, C, G, D, A, E, B (the top line, the third space, the
     * space over the staff, ...), flats on B, E, A, D, G, C, F (the middle line, the top space, ...), as treble clef
     * books place them. None for no key signature.
     */
    fun of(key: KeySignature): List<Placed> {
        val sharp = key.fifths > 0
        val places = if (sharp) SHARP_PLACES else FLAT_PLACES
        val sign = if (sharp) Accidental.SHARP else Accidental.FLAT
        return key.letters.map { letter -> Placed(places.getValue(letter), sign) }
    }

    /** Where a treble clef book writes each letter's sharp and flat of a key signature (0 = c¹). */
    private val SHARP_PLACES = mapOf(Letter.F to 10, Letter.C to 7, Letter.G to 11, Letter.D to 8, Letter.A to 5, Letter.E to 9, Letter.B to 6)
    private val FLAT_PLACES = mapOf(Letter.B to 6, Letter.E to 9, Letter.A to 5, Letter.D to 8, Letter.G to 4, Letter.C to 7, Letter.F to 3)
}
