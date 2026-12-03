// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.tuner.NoteMath

/**
 * Whether a note begun as [midi] (the tracker's nearest semitone; null for none), locked at [lockHz], is [target]: itself
 * in its own octave (an octave off is another note), or the semitone above locked within [highCents] of it, the right
 * fingering blown high (`TuneCheck.HIGH_CENTS`, Listen to me's band). The one rule of Hold's balloon and the scales game's
 * wanted note.
 */
internal fun isOwnNote(midi: Int?, lockHz: Double?, target: Int, highCents: Double): Boolean = midi == target ||
    (midi == target + 1 && lockHz != null && NoteMath.centsBetween(lockHz, target) in 0.0..highCents)
