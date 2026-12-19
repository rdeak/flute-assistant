// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.domain.notes

/**
 * What a Hold round tells whoever keeps it (since 2026-11-28), a [RoundRecorder] under a name of its own, which is what the
 * build binds: the round is its notes, and what was before it the note on screen, which its first balloon is not.
 */
interface HoldRecorder : RoundRecorder<Set<Int>, Int, HoldRules, HoldState> {
    /** Keeps nothing: the release build's recorder. */
    object None : NoRounds<Set<Int>, Int, HoldRules, HoldState>(), HoldRecorder
}
