// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.score.Duration

/**
 * A listening state as the app shows it: the animal's place is the tick's alone (`FluteUiState.beatPlace`, since
 * 2026-11-28), and the view model gives it one from the run's start. A screen test that builds a listening state with
 * no place of the tick's gets it here at the head of the step whose time it is, where the tick is when the child keeps
 * the beat; a state with a place of its own, or not listening, is shown as it is.
 */
internal fun FluteUiState.ticked(): FluteUiState =
    if (beatPlace != null) this else copy(beatPlace = listening?.index?.let { Place(it, Duration.ZERO) })
