// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldState

/**
 * Hold as the screen gets it: the [round] ([HoldState], the game's own), and where its microphone stands (what the phone
 * says of the microphone is [MicAccess], kept once for Hold and the scales game).
 * [micFailed]: the microphone would not open. [listening]: the microphone is open. Whether the balloon is on screen is the
 * view model's alone to know (it opens and closes the microphone by it), as the scales staff is: no screen reads it.
 */
data class HoldUiState(
    val round: HoldState,
    val micFailed: Boolean = false,
    val listening: Boolean = false,
) {
    /**
     * Whether Hold keeps the phone awake: while it hears a note (the balloon's growing or floating away, or another note
     * heard), as the tuner does, and not the whole time its balloon waits, so a phone left on a stand still sleeps and the
     * microphone closes with it (the final review of 2026-11-28).
     */
    val isBusy: Boolean get() = listening && (round.phase != HoldPhase.WAITING || round.heard != null)
}
