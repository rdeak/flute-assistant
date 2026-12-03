// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.ScaleTurn

/**
 * The scales game as the screen gets it (2026-12-03, spec `2026-12-03-notes-scales-game-design.md`): the [turn] drawn (its
 * key and scale), the [round] ([ScaleState], the game's own), what Pick chose ([choice]), each key's sticker now
 * ([progress]) and as the round began ([startProgress], where the summary's sticker fills from), and where the microphone
 * stands, as Hold's ([HoldUiState]).
 *
 * [summaryUp]: the summary is up, a green second ([NotesViewModel.FEEDBACK_MS]) after the last note, so "🎉 That's it!" is
 * seen first. [permissionGranted]: what the phone says now (one word for Hold and this game). [micBlocked]: the phone will
 * not ask again, so the card shows Settings. [micFailed]: the microphone would not open. [onScreen]: the game's staff is
 * what the tab shows now (not the picker, the summary or the grid). [listening]: the microphone is open.
 */
data class ScaleUiState(
    val turn: ScaleTurn,
    val round: ScaleState,
    val choice: ScaleChoice,
    val progress: ScaleProgress,
    val startProgress: ScaleProgress,
    val summaryUp: Boolean = false,
    val permissionGranted: Boolean = false,
    val micBlocked: Boolean = false,
    val micFailed: Boolean = false,
    val onScreen: Boolean = false,
    val listening: Boolean = false,
) {
    /**
     * Whether the scales game keeps the phone awake: while it hears a note (the round's [ScaleState.sounding]), as the
     * tuner and Hold do, and not the whole time it waits, so a phone left on a stand still sleeps. A round that is over
     * keeps nothing awake: its `sounding` stays where its last frame left it, as no frame changes it after the end.
     */
    val isBusy: Boolean get() = listening && !round.roundOver && round.sounding != null
}
