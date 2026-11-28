// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldState

/**
 * Hold as the screen gets it: the [round] ([HoldState], the game's own), and where the microphone stands.
 * [permissionGranted]: what the phone says now. [micBlocked]: the phone will not ask again, so the card shows Settings.
 * [micFailed]: the microphone would not open. [onScreen]: Hold's question is what the tab shows now (the balloon, or the
 * microphone card in its place; the microphone opens only with the permission too). [listening]: the microphone is open.
 */
data class HoldUiState(
    val round: HoldState,
    val permissionGranted: Boolean = false,
    val micBlocked: Boolean = false,
    val micFailed: Boolean = false,
    val onScreen: Boolean = false,
    val listening: Boolean = false,
) {
    /**
     * Whether Hold keeps the phone awake: while it hears a note (the balloon's growing or floating away, or another note
     * heard), as the tuner does, and not the whole time its balloon waits, so a phone left on a stand still sleeps and the
     * microphone closes with it (the final review of 2026-11-28).
     */
    val isBusy: Boolean get() = listening && (round.phase != HoldPhase.WAITING || round.heard != null)
}
