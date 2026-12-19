// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.scales.Scale

/**
 * What a scales round tells whoever keeps it (since 2026-12-03), a [RoundRecorder] under a name of its own, as
 * [HoldRecorder] is: the round is its scale, and what was before it the scale played before, which it is not when there
 * is a choice.
 */
interface ScaleRecorder : RoundRecorder<Scale, Scale, ScaleRules, ScaleState> {
    /** Keeps nothing: the release build's recorder. */
    object None : NoRounds<Scale, Scale, ScaleRules, ScaleState>(), ScaleRecorder
}
