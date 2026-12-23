// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.flute.FirstTune
import hr.bertlab.fluteassistant.domain.flute.FirstTuneState
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A new install finds Twinkle in slot 1, once (spec `2026-12-22-onboarding-tour-design.md`, "Stage 1"). */
@OptIn(ExperimentalCoroutinesApi::class)
class FluteFirstTuneTest : FluteVmTestBase() {

    private val file = score(n(72, 4), n(74, 4), n(76, 4), time = TimeSignature.THREE_FOUR, tempo = 88)

    @Before
    fun newInstall() {
        settings.empty = true
        settings.firstTune = FirstTuneState.UNKNOWN
        settings.tourSeen = false
    }

    @Test
    fun `a new install opens on Twinkle, saved, at its own speed`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        assertEquals(FirstTune.score, vm.state.value.score)
        assertEquals(FirstTune.score, vm.state.value.shelf[0].score)
        assertEquals(FirstTune.score, store.scores[0])
        assertEquals(100, metronome.config.value.bpm)
        assertEquals(TimeSignature.FOUR_FOUR, metronome.config.value.timeSignature)
        assertEquals(FirstTuneState.SETTLED, settings.firstTune)
        assertTrue(vm.state.value.tourReady)
        assertFalse("seen only at the tour's end", settings.tourSeen)
        assertEquals(1, logger.events("flute.first_tune").size)
    }

    @Test
    fun `an update gets no tune and no tour`() = runTest(dispatcher) {
        neverUpdated = false
        val vm = viewModel()
        runCurrent()
        assertTrue(vm.state.value.score.isEmpty)
        assertEquals(FirstTuneState.SETTLED, settings.firstTune)
        assertTrue(settings.tourSeen)
        assertFalse(vm.state.value.tourReady)
    }

    @Test
    fun `a restored phone keeps its tune and gets no tour`() = runTest(dispatcher) {
        settings.empty = false
        store.scores[2] = file
        val vm = viewModel()
        runCurrent()
        assertEquals(Score(), store.scores[0])
        assertTrue(settings.tourSeen)
        assertFalse(vm.state.value.tourReady)
    }

    @Test
    fun `a failed save shows the tune and asks again`() = runTest(dispatcher) {
        store.failsNow = true
        assertEquals(FirstTune.score, viewModel().also { runCurrent() }.state.value.score)
        assertEquals(FirstTuneState.DUE, settings.firstTune)
        settings.empty = false // the metronome's speed is stored by now
        store.failsNow = false
        val vm = viewModel()
        runCurrent()
        assertEquals(FirstTune.score, vm.state.value.score)
        assertEquals(FirstTune.score, store.scores[0])
        assertEquals(FirstTuneState.SETTLED, settings.firstTune)
    }

    @Test
    fun `an erased Twinkle stays erased, and a tour not seen yet still starts`() = runTest(dispatcher) {
        settings.empty = false
        settings.firstTune = FirstTuneState.SETTLED
        val vm = viewModel()
        runCurrent()
        assertTrue(vm.state.value.score.isEmpty)
        assertTrue(vm.state.value.tourReady)
    }

    @Test
    fun `a file that starts the app takes the slot, and no tour starts`() = runTest(dispatcher) {
        inbox.expect()
        val vm = viewModel()
        runCurrent()
        assertTrue("the slot waits for the file", vm.state.value.score.isEmpty)
        fileComes(Opened.Tune(file))
        assertEquals(file, vm.state.value.score)
        assertEquals(file, store.scores[0])
        assertEquals(FirstTuneState.SETTLED, settings.firstTune)
        assertTrue(settings.tourSeen)
        assertFalse(vm.state.value.tourReady)
    }

    @Test
    fun `a file read before the books takes the slot too`() = runTest(dispatcher) {
        inbox.offer(Opened.Tune(file))
        val vm = viewModel()
        runCurrent()
        assertEquals(file, vm.state.value.score)
        assertEquals(file, store.scores[0])
        assertTrue(settings.tourSeen)
        assertFalse(vm.state.value.tourReady)
    }

    @Test
    fun `a refused file leaves Twinkle under its words, the tour for next time`() = runTest(dispatcher) {
        inbox.expect()
        val vm = viewModel()
        vm.enterTab()
        runCurrent()
        fileComes(Opened.Refused(Refusal.NOT_A_TUNE))
        assertEquals(Refusal.NOT_A_TUNE, vm.state.value.refused)
        assertEquals("its piano is read ahead", 1, tonePlayer.preparePianoCount)
        assertEquals(FirstTune.score, vm.state.value.score)
        assertEquals(FirstTune.score, store.scores[0])
        assertFalse(vm.state.value.tourReady)
        assertFalse(settings.tourSeen)
    }

    @Test
    fun `a file that never comes leaves Twinkle`() = runTest(dispatcher) {
        inbox.expect()
        val vm = viewModel()
        runCurrent()
        inbox.clear()
        runCurrent()
        assertEquals(FirstTune.score, vm.state.value.score)
        assertFalse(settings.tourSeen)
    }

    @Test
    fun `a tune written while a slow file is read is not written over`() = runTest(dispatcher) {
        inbox.expect()
        val vm = viewModel()
        runCurrent()
        vm.onKeyActivated(4)
        runCurrent()
        inbox.clear()
        runCurrent()
        assertEquals(1, vm.state.value.score.line.items.size)
    }
}
