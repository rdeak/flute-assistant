// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import hr.bertlab.fluteassistant.domain.flute.FirstTune
import hr.bertlab.fluteassistant.domain.tour.TourStop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** The key the tour lights, G in the letters' row. */
internal const val TOUR_KEY = 4

/** How long the new note is looked at before writing closes. */
private const val NOTE_SEEN_MS = 1000L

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
        else -> Unit
    }
}

/**
 * Tells the tour a [stop] is done, from what the flute does. Read from the view model and not from the screen's state: that one is
 * a moment behind when the app comes back, and a tune that stopped would count as playing.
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
            else -> return@LaunchedEffect
        }
        done(stop)
    }
}
