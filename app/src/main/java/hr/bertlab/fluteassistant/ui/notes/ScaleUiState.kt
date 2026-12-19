// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.ScaleTurn

/**
 * The scales game as the screen gets it (2026-12-03, spec `2026-12-03-notes-scales-game-design.md`): the [turn] drawn (its
 * thing and scale; a thing since 2026-12-04, a key until then), the [round] ([ScaleState], the game's own), what Pick chose
 * ([choice]), each thing's sticker now ([progress]) and as the round began ([startProgress], where the summary's sticker fills
 * from), and where its microphone stands, as Hold's ([HoldUiState]; what the phone says of the microphone is [MicAccess], kept
 * once for both games).
 *
 * [summaryUp]: the summary is up, a green second ([NotesViewModel.FEEDBACK_MS]) after the last note, so "🎉 That's it!" is
 * seen first. [micFailed]: the microphone would not open. [listening]: the microphone is open. Whether the staff is on
 * screen is the view model's alone to know (it opens and closes the microphone by it): no screen reads it.
 */
data class ScaleUiState(
    val turn: ScaleTurn,
    val round: ScaleState,
    val choice: ScaleChoice,
    val progress: ScaleProgress,
    val startProgress: ScaleProgress,
    val summaryUp: Boolean = false,
    val micFailed: Boolean = false,
    val listening: Boolean = false,
) {
    /**
     * Whether the scales game keeps the phone awake: while it hears a note (the round's [ScaleState.sounding]), as the
     * tuner and Hold do, and not the whole time it waits, so a phone left on a stand still sleeps. A round that is over
     * keeps nothing awake: its `sounding` stays where its last frame left it, as no frame changes it after the end.
     */
    val isBusy: Boolean get() = listening && !round.roundOver && round.sounding != null

    /** After a second miss the wanted note's fingering stands in the name's place, until she plays it. */
    val showsFingering: Boolean get() = round.revealed && round.wanted != null
}
