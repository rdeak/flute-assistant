// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

import hr.bertlab.fluteassistant.domain.scales.Scale

/**
 * What a scales round tells whoever keeps it (since 2026-12-03), a [RoundRecorder] under a name of its own, as
 * [HoldRecorder] is: the round is its scale. Since 2026-12-22 nothing draws it (a sticker's tap says the scale), so it has
 * no seed and nothing before it.
 */
interface ScaleRecorder : RoundRecorder<Scale, Scale, ScaleRules, ScaleState> {
    /** Keeps nothing: the release build's recorder. */
    object None : NoRounds<Scale, Scale, ScaleRules, ScaleState>(), ScaleRecorder
}
