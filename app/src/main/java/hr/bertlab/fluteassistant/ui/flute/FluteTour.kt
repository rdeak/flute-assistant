// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.FirstTune
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.tour.TourKind
import hr.bertlab.fluteassistant.domain.tour.TourStop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** The key the tour lights, G in the letters' row. */
internal const val TOUR_KEY = 4

/** How long the new note is looked at before writing closes. */
private const val NOTE_SEEN_MS = 1000L

/** What the robot helps with now: the view that is open (since 2026-12-23), or with none the tab's own tour. */
internal fun FluteUiState.helpKind(): TourKind = when {
    drawer == FluteDrawer.SLOTS -> TourKind.SLOTS
    drawer == FluteDrawer.LOAD -> TourKind.LOAD
    drawer != null -> TourKind.TUNES // a clear drawer has no help of its own
    isPlaying -> TourKind.PLAY
    isListening -> TourKind.LISTEN
    view == FluteView.WRITING -> TourKind.WRITING
    view == FluteView.SPEED -> TourKind.SPEED
    else -> TourKind.TUNES
}

/**
 * The stops of [kind] with nothing to point at now: in Play a part's switch where it plays nothing; in writing the letter keys under
 * the sticker face, and the note to mend where the chosen part has none; in Listen to me the stars and arrows before one stands.
 */
internal fun FluteUiState.helpWithout(kind: TourKind): Set<TourStop> = buildSet {
    when (kind) {
        TourKind.PLAY -> {
            if (!hasPiano) {
                add(TourStop.PIANO_NAP)
                add(TourStop.PIANO_WAKE)
            }
            if (!hasPiano || !hasNote) add(TourStop.FLUTE_NAP)
        }
        TourKind.WRITING -> {
            if (stickersOpen) add(TourStop.HOLD_KEY)
            if (chosenSteps == 0) add(TourStop.FIX_NOTE)
        }
        TourKind.LISTEN -> if (marks.values.all { it == StepMark.OTHER || it == StepMark.NOTHING }) add(TourStop.MARKS)
        else -> Unit
    }
}

/**
 * What the flute tab does at a [stop] of the tour (since 2026-12-23): that stop's one thing, every other key and button nothing.
 * Play starts and never stops, so a second quick tap on it changes nothing. [done]: the stop's thing was done with no state to
 * tell it by ([FluteTourSteps] tells the others).
 */
internal fun FluteViewModel.tourActions(stop: TourStop, done: (TourStop) -> Unit): FluteActions = when (stop) {
    TourStop.HEAR -> FluteActions(onTogglePlayback = ::playFirstLine)
    TourStop.HEAR_PART -> FluteActions(onTogglePlayback = ::playPart)
    TourStop.CHOOSE -> FluteActions(
        onPartMove = ::onPartMove,
        onPartSettled = { how ->
            onPartSettled(how)
            if (state.value.chosenPart != null) done(stop)
        },
    )
    TourStop.ADD_NOTE -> FluteActions(
        onKeyPressed = { if (it == TOUR_KEY) onKeyPressed(it) },
        onKeyReleased = { if (it == TOUR_KEY) onKeyReleased(it) },
        onKeyActivated = { if (it == TOUR_KEY) onKeyActivated(it) },
    )
    TourStop.PIANO_NAP, TourStop.PIANO_WAKE -> FluteActions(onNap = { if (it == Part.PIANO) onNap(it) })
    TourStop.FLUTE_NAP -> FluteActions(onNap = { if (it == Part.FLUTE) onNap(it) })
    else -> FluteActions()
}

/** A [stop]'s thing done for the child: a screen reader's press, the tour's own tap on the lines, the robot choosing. */
internal fun FluteViewModel.actForTour(stop: TourStop, done: (TourStop) -> Unit) {
    when (stop) {
        TourStop.HEAR -> playFirstLine()
        TourStop.CHOOSE -> {
            chooseTricky()
            done(stop)
        }
        TourStop.HEAR_PART -> playPart()
        TourStop.CHANGE -> openWritingOnG()
        TourStop.ADD_NOTE -> onKeyActivated(TOUR_KEY)
        TourStop.PIANO_NAP, TourStop.PIANO_WAKE -> onNap(Part.PIANO)
        TourStop.FLUTE_NAP -> onNap(Part.FLUTE)
        else -> Unit
    }
}

/**
 * Tells the tour a [stop] is done, from what the flute does. Read from the view model and not from the screen's state: that one is
 * a moment behind when the app comes back, and a tune that stopped would count as playing. Play's help has nothing to show once
 * nothing plays, so each of its stops is done then.
 */
@Composable
internal fun FluteTourSteps(stop: TourStop, viewModel: FluteViewModel, onDone: (TourStop) -> Unit) {
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(stop, viewModel) {
        when (stop) {
            TourStop.HEAR, TourStop.HEAR_PART -> viewModel.state.first { it.isPlaying }
            TourStop.LISTEN, TourStop.PART -> viewModel.state.first { !it.isPlaying }
            TourStop.CHANGE -> viewModel.state.first { it.view == FluteView.WRITING }
            TourStop.ADD_NOTE -> {
                viewModel.state.first { it.held == null && it.score.line.items.size > FirstTune.score.line.items.size }
                delay(NOTE_SEEN_MS)
                viewModel.closeTourWriting()
            }
            TourStop.FOLLOW -> viewModel.state.first { !it.isPlaying }
            TourStop.PIANO_NAP -> viewModel.state.first { it.pianoAsleep || !it.isPlaying }
            TourStop.PIANO_WAKE -> viewModel.state.first { !it.pianoAsleep }
            TourStop.FLUTE_NAP -> viewModel.state.first { it.fluteAsleep || !it.isPlaying }
            else -> return@LaunchedEffect
        }
        done(stop)
    }
}
