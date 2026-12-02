// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration

/**
 * A listening state as the app shows it: the animal's place is the tick's alone (`FluteUiState.beatPlace`, since
 * 2026-11-28), and the view model gives it one from the run's start. A screen test that builds a listening state with
 * no place of the tick's gets it here at the head of the step whose time it is, where the tick is when the child keeps
 * the beat, or, through the count-in (since 2026-11-28), on the first stone of a bar's lead-in before the tune's first
 * note or rest, as a run begins; a state with a place of its own, or not listening, is shown as it is.
 */
internal fun FluteUiState.ticked(): FluteUiState = when {
    beatPlace != null -> this
    listening?.countIn == true -> copy(
        beatPlace = Place(tune.indexOfFirst { it != Breath }.coerceAtLeast(0), Duration.ZERO, stone = 0),
        beatLead = score.time.beatsPerBar,
    )
    else -> copy(beatPlace = listening?.index?.let { Place(it, Duration.ZERO) })
}
