// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import hr.bertlab.fluteassistant.domain.edit.Part

/**
 * The screen a screen test's flute is on ([FluteUiState.view], since 2026-12-10), held beside the test's own state as the
 * view model holds it: the actions that change the screen set [view] as the view model does (the knob and OK on the speed
 * panel, a tap on the lines and OK on writing), and a test that puts a new state in keeps the screen it was on.
 */
internal class ShownView(initial: FluteView) {
    var view by mutableStateOf(initial)

    /** The part writing was opened with ([FluteUiState.writing]), as the view model sets it; none: the state's own. */
    var part by mutableStateOf<Part?>(null)

    /** A tap on the first screen's lines, the strip or the hint: writing opens with [part], as `openWriting` does. */
    fun openWriting(part: Part) {
        this.part = part
        view = FluteView.WRITING
    }

    /** [state] on the screen shown: what the flute's content is handed. */
    fun of(state: FluteUiState): FluteUiState = state.copy(view = view, writing = part ?: state.writing)
}

/**
 * This state on the writing screen: for the tests of writing (the toggle, the piano's keys and stage, a tablet's keys),
 * which until 2026-12-10 found the keys on the tab at rest, where the first screen stands now.
 */
internal fun FluteUiState.onWritingScreen(): FluteUiState = copy(view = FluteView.WRITING)
