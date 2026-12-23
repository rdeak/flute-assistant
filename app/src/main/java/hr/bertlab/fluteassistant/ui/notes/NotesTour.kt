// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.listen.MicAccess
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.tour.TourKind

/**
 * What the robot shows on the notes tab as it stands (since 2026-12-23): the grid's tour on the grid and for a round that is over,
 * else the open game's line, the scales game's pictures or stickers, or a listening game's microphone card.
 */
internal fun notesTourKind(state: NotesRound, hold: HoldUiState, scales: ScaleUiState, microphone: MicAccess): TourKind {
    if (!state.gameOpen) return TourKind.GAMES
    val over = when (state.game) {
        NotesGame.FIND, NotesGame.HEAR -> state.roundOver
        NotesGame.HOLD -> hold.round.roundOver
        NotesGame.SCALES -> scales.summaryUp
    }
    return when {
        state.game == NotesGame.SCALES && !scales.playing -> TourKind.SCALE_PAGE
        state.game.listens && !microphone.granted -> TourKind.MIC_CARD
        over -> TourKind.GAMES
        else -> TourKind.GAME
    }
}

/** The tour to begin, with the tab made ready for it: a finished round goes to the grid, any other stays where it was. */
internal fun NotesViewModel.readyForTour(): TourKind {
    val kind = notesTourKind(state.value, hold.value, scales.value, mic.value)
    if (kind == TourKind.GAMES) closeGame("robot")
    return kind
}
