// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.edit

import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling

/**
 * The letter key of the white note [midi] (0 = C to 6 = B), after choosing its octave: since 2026-11-18 the keys are
 * seven letters and four octave pills, and the writer's tests name a key by the note it writes.
 */
internal fun ScoreWriter.key(midi: Int): Int {
    chooseOctave(Math.floorDiv(midi - 60, 12) + 1)
    return NoteSpelling.letterOf(midi)
}
