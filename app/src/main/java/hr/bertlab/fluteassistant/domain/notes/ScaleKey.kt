// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.score.Letter
import hr.bertlab.fluteassistant.domain.score.Pitch

/**
 * A key the scales game can ask, with the tonic its scale starts on: each at its lowest on the flute (C4 to B4, MIDI 60
 * to 71), written as a book writes the key (B♭, E♭, A♭ and F♯, never A♯ or G♭). Only C major moves with [Span]
 * ([tonicFor]). The entries are stored by name (`scale_keys`, `scale_progress`) and shown in this order, majors then
 * minors: never rename one, never reorder, append at the end only.
 */
enum class ScaleKey(val tonic: Pitch, val minor: Boolean) {
    C_MAJOR(Pitch(Letter.C, 0, 4), false),
    G_MAJOR(Pitch(Letter.G, 0, 4), false),
    D_MAJOR(Pitch(Letter.D, 0, 4), false),
    A_MAJOR(Pitch(Letter.A, 0, 4), false),
    E_MAJOR(Pitch(Letter.E, 0, 4), false),
    F_MAJOR(Pitch(Letter.F, 0, 4), false),
    B_FLAT_MAJOR(Pitch(Letter.B, -1, 4), false),
    E_FLAT_MAJOR(Pitch(Letter.E, -1, 4), false),
    A_FLAT_MAJOR(Pitch(Letter.A, -1, 4), false),
    A_MINOR(Pitch(Letter.A, 0, 4), true),
    E_MINOR(Pitch(Letter.E, 0, 4), true),
    B_MINOR(Pitch(Letter.B, 0, 4), true),
    F_SHARP_MINOR(Pitch(Letter.F, 1, 4), true),
    D_MINOR(Pitch(Letter.D, 0, 4), true),
    G_MINOR(Pitch(Letter.G, 0, 4), true),
    C_MINOR(Pitch(Letter.C, 0, 4), true),
    F_MINOR(Pitch(Letter.F, 0, 4), true);

    /**
     * The tonic a scale of this key starts on over [span]: [tonic], but C major over one octave starts on C5 (low C is
     * hard for a beginner, and the site's scale files start there); over a twelfth or two octaves it starts on C4.
     */
    fun tonicFor(span: Span): Pitch =
        if (this == C_MAJOR && span == Span.OCTAVE) tonic.copy(octave = tonic.octave + 1) else tonic

    companion object {
        /** The nine major keys, in the picker's order. */
        val MAJORS: List<ScaleKey> = entries.filter { !it.minor }

        /** The eight minor keys, in the picker's order. */
        val MINORS: List<ScaleKey> = entries.filter { it.minor }
    }
}
