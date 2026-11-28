// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When Hold keeps the phone awake: while it hears a note, as the tuner does, not the whole time its balloon waits. */
class HoldUiStateTest {

    private val waiting = HoldState(midi = 67, beats = 2, fullMs = 2000.0, stair = 2)

    @Test
    fun `a balloon waiting in silence lets the phone sleep`() {
        assertFalse(HoldUiState(waiting, permissionGranted = true, listening = true).isBusy)
    }

    @Test
    fun `a note sounding keeps it awake`() {
        assertTrue(HoldUiState(waiting.copy(phase = HoldPhase.GROWING), listening = true).isBusy)
        assertTrue(HoldUiState(waiting.copy(phase = HoldPhase.FLOWN), listening = true).isBusy)
        assertTrue(HoldUiState(waiting.copy(heard = 69), listening = true).isBusy)
    }

    @Test
    fun `nothing keeps it awake without the microphone`() {
        assertFalse(HoldUiState(waiting.copy(phase = HoldPhase.GROWING), listening = false).isBusy)
    }
}
