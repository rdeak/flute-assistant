// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.flute

import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.score.note

/** Short hands for the notes a test writes its tune with (line items since 2026-11-26), as `TestFrames` has the frames a test feeds it. */
object TestTunes {
    /** A quarter note. */
    fun q(midi: Int) = note(midi, QUARTER)

    /** A half note. */
    fun h(midi: Int) = note(midi, HALF)

    /** A quarter note joined to the note before it: a slur, or a tie when that is the same note. */
    fun j(midi: Int) = note(midi, QUARTER, joined = true)
}
