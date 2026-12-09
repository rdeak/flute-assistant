// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 🪈 | 🎹 toggle in the view model (spec `2026-12-08-flute-piano-design.md`, "Writing it (stage 2)"): a change ends a held
 * key, lets a chosen step go, silences a tapped note and drops a waiting ♯♭ or ⌒; the choice stays through Play, Listen to
 * me and the books, and is not stored.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FlutePartTest : FluteVmTestBase() {

    private val tune = score(n(60, 4), n(62, 4), n(64, 4))

    @Test
    fun `the flute is chosen first, and a new model starts at the flute`() = runTest(dispatcher) {
        val vm = loaded(tune)
        assertEquals(Part.FLUTE, vm.state.value.writing)
        vm.onPart(Part.PIANO)
        assertEquals(Part.PIANO, vm.state.value.writing)
        assertEquals("piano", logger.events("flute.part").single()["part"])
        assertEquals(Part.FLUTE, loaded(tune).state.value.writing)
    }

    @Test
    fun `choosing the piano ends a held key with its length and lets nothing ring`() = runTest(dispatcher) {
        val vm = loaded(Score())
        vm.onKeyPressed(0)
        after(500)
        assertTrue(tonePlayer.sounding != null)
        vm.onPart(Part.PIANO)
        assertNull(vm.state.value.held)
        assertNull(tonePlayer.sounding)
        assertEquals(Duration.QUARTER, (vm.state.value.score.line.items.single() as Sounding).duration)
        assertEquals(500L, logger.events("flute.note").single()["heldMs"])
        assertEquals(Duration.QUARTER, (store.scores[0].line.items.single() as Sounding).duration)
    }

    @Test
    fun `choosing the piano drops a waiting sign and join`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.onJoin()
        vm.onSign()
        assertTrue(vm.state.value.joinWaiting && vm.state.value.signWaiting)
        vm.onPart(Part.PIANO)
        assertFalse(vm.state.value.joinWaiting)
        assertFalse(vm.state.value.signWaiting)
        assertEquals("part", logger.events("flute.join_cancel").single()["reason"])
        assertEquals("part", logger.events("flute.sign_cancel").single()["reason"])
    }

    @Test
    fun `choosing the piano lets a chosen step go and silences its note`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.onStepTapped(1)
        assertEquals(1, vm.state.value.selected)
        assertTrue(tonePlayer.sounding != null)
        vm.onPart(Part.PIANO)
        assertNull(vm.state.value.selected)
        assertNull(tonePlayer.sounding)
        val select = logger.events("flute.select").last()
        assertNull(select["index"])
        assertEquals("part", select["reason"])
    }

    @Test
    fun `the chosen part stays through Play, Listen to me and another book`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.onPart(Part.PIANO)
        vm.togglePlayback()
        runCurrent()
        vm.stopRun()
        runCurrent()
        assertEquals(Part.PIANO, vm.state.value.writing)
        vm.startListening()
        runCurrent()
        vm.stopRun()
        runCurrent()
        assertEquals(Part.PIANO, vm.state.value.writing)
        vm.openBook(1)
        runCurrent()
        assertEquals(Part.PIANO, vm.state.value.writing)
    }

    @Test
    fun `choosing the piano on a tune with no piano reads the piano's files`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.enterTab()
        assertEquals(0, tonePlayer.preparePianoCount)
        vm.onPart(Part.PIANO)
        assertEquals(1, tonePlayer.preparePianoCount)
    }

    @Test
    fun `the chosen part again does nothing`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.onStepTapped(1)
        vm.onPart(Part.FLUTE)
        assertEquals(1, vm.state.value.selected)
        vm.onPart(Part.PIANO)
        vm.onPart(Part.PIANO)
        assertEquals(1, logger.events("flute.part").size)
    }
}
