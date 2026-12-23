// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.metronome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import hr.bertlab.fluteassistant.domain.metronome.TempoBand
import hr.bertlab.fluteassistant.domain.metronome.tempoBand
import hr.bertlab.fluteassistant.domain.tour.TourStop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** How long the speed stands still before the ring's stop is over: a finger that rests goes on. */
private const val SETTLED_MS = 700L

/** Play at the tour's stop (since 2026-12-23): it starts and never stops, and a start the phone refuses ends the stop ([done]). */
internal fun MetronomeViewModel.playForTour(done: (TourStop) -> Unit) {
    if (!state.value.isPlaying && !start()) done(TourStop.BEAT)
}

/** A [stop]'s thing done for a screen reader's press: the next animal's speed, or Play. */
internal fun MetronomeViewModel.actForTour(stop: TourStop, done: (TourStop) -> Unit) {
    when (stop) {
        TourStop.SPEED -> {
            val bands = TempoBand.entries
            setBpm(bands[(tempoBand(state.value.config.bpm).ordinal + 1) % bands.size].fromBpm)
        }
        TourStop.BEAT -> playForTour(done)
        else -> Unit
    }
}

/** Tells the tour a [stop] is done: the speed moved and stands, or one whole bar was heard (or the phone cut it short). */
@Composable
internal fun MetronomeTourSteps(stop: TourStop, viewModel: MetronomeViewModel, onDone: (TourStop) -> Unit) {
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(stop, viewModel) {
        when (stop) {
            TourStop.SPEED -> viewModel.state.map { it.config.bpm }.distinctUntilChanged().drop(1).collectLatest {
                delay(SETTLED_MS)
                done(stop)
            }
            TourStop.BEAT -> {
                val before = viewModel.state.first { it.isPlaying }.beatPulse
                viewModel.state.first { !it.isPlaying || it.beatPulse - before > it.config.timeSignature.beatsPerBar }
                done(stop)
            }
            else -> Unit
        }
    }
}
