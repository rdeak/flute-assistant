// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.fakes.FakeListenRecorder
import hr.bertlab.fluteassistant.fakes.FakeMetronomePlayer
import hr.bertlab.fluteassistant.fakes.FakeOutputRoute
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The flute tab's screens in the view model (plan `2026-12-10-flute-tab-redesign.md`, Task 2, call 1): the first screen,
 * writing and the speed panel are [FluteUiState.view], so OK, a file's arrival and a tab switch can each close a screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FluteViewsTest : FluteVmTestBase() {

    private val tune = score(n(60, 4), n(62, 4), n(64, 4))

    @Test
    fun `the tab opens on the first screen`() = runTest(dispatcher) {
        assertEquals(FluteView.FIRST, loaded(tune).state.value.view)
    }

    @Test
    fun `a tap on the lines opens writing with the part it names`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openWriting(Part.PIANO)
        assertEquals(FluteView.WRITING, vm.state.value.view)
        assertEquals(Part.PIANO, vm.state.value.writing)
        assertEquals("piano", logger.events("flute.write_open").single()["part"])
        vm.closeWriting(WriteDone.OK)
        vm.openWriting(Part.FLUTE)
        assertEquals(Part.FLUTE, vm.state.value.writing)
        assertEquals("flute", logger.events("flute.write_open").last()["part"])
    }

    @Test
    fun `OK ends a held key with the length it made, drops a waiting sign and join, closes the sticker face, lets the chosen step go and hushes a tapped note`() = runTest(dispatcher) {
        // A held key: its note keeps the length it reached.
        val vm = loaded(Score())
        vm.openWriting(Part.FLUTE)
        vm.onKeyPressed(0)
        after(500)
        vm.closeWriting(WriteDone.OK)
        assertNull(vm.state.value.held)
        assertNull(tonePlayer.sounding)
        assertEquals(Duration.QUARTER, (vm.state.value.score.line.items.single() as Sounding).duration)
        assertEquals(500L, logger.events("flute.note").single()["heldMs"])
        assertEquals(FluteView.FIRST, vm.state.value.view)

        // A waiting sign and join.
        vm.openWriting(Part.FLUTE)
        vm.onJoin()
        vm.onSign()
        assertTrue(vm.state.value.joinWaiting && vm.state.value.signWaiting)
        vm.closeWriting(WriteDone.OK)
        assertFalse(vm.state.value.joinWaiting)
        assertFalse(vm.state.value.signWaiting)
        assertEquals("ok", logger.events("flute.join_cancel").single()["reason"])
        assertEquals("ok", logger.events("flute.sign_cancel").single()["reason"])

        // The sticker face: it closes and writes nothing.
        vm.openWriting(Part.FLUTE)
        vm.onStickers()
        assertTrue(vm.state.value.stickersOpen)
        val before = vm.state.value.score
        vm.closeWriting(WriteDone.OK)
        assertFalse(vm.state.value.stickersOpen)
        assertEquals(before, vm.state.value.score)
        val closed = logger.events("flute.stickers").last()
        assertEquals(false, closed["open"])
        assertEquals("ok", closed["reason"])

        // A chosen step, its note sounding.
        vm.openWriting(Part.FLUTE)
        vm.onStepTapped(0)
        assertEquals(0, vm.state.value.selected)
        assertTrue(tonePlayer.sounding != null)
        vm.closeWriting(WriteDone.OK)
        assertNull(vm.state.value.selected)
        assertNull(tonePlayer.sounding)
        assertEquals("ok", logger.events("flute.select").last()["reason"])

        assertEquals(List(4) { "ok" }, logger.events("flute.write_ok").map { it["how"] })
        assertEquals(FluteView.FIRST, vm.state.value.view)
    }

    @Test
    fun `Back from writing is logged as back`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openWriting(Part.FLUTE)
        vm.onSign()
        vm.closeWriting(WriteDone.BACK)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        assertEquals("back", logger.events("flute.write_ok").single()["how"])
        assertEquals("back", logger.events("flute.sign_cancel").single()["reason"])
    }

    @Test
    fun `nothing opens writing while the tune runs`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.togglePlayback()
        assertTrue(vm.state.value.isPlaying)
        vm.openWriting(Part.PIANO)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        assertEquals(Part.FLUTE, vm.state.value.writing)
        assertTrue(logger.events("flute.write_open").isEmpty())
    }

    @Test
    fun `nothing opens writing before the books are read`() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val waiting = object : BookStore {
            override suspend fun loadScores(): List<Score> {
                gate.await()
                return List(Songbook.SIZE) { Score() }
            }
            override fun save(index: Int, score: Score) = Unit
        }
        val vm = FluteViewModel(
            settings, waiting, metronome, tonePlayer, engine, clock, logger, FakeListenRecorder(), inbox,
            FakeMetronomePlayer(), FakeOutputRoute(), dispatcher.scheduler.timeSource,
        )
        vm.openWriting(Part.FLUTE)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        assertTrue(logger.events("flute.write_open").isEmpty())
        gate.complete(Unit)
        runCurrent()
    }

    @Test
    fun `the knob opens the speed panel and OK closes it`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openSpeed()
        assertEquals(FluteView.SPEED, vm.state.value.view)
        vm.closeSpeed()
        assertEquals(FluteView.FIRST, vm.state.value.view)
    }

    @Test
    fun `Play and Listen to me start on the first screen`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openWriting(Part.FLUTE)
        vm.togglePlayback()
        assertTrue(vm.state.value.isPlaying)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        vm.togglePlayback()
        vm.openWriting(Part.FLUTE)
        vm.startListening()
        assertTrue(vm.state.value.isListening)
        assertEquals(FluteView.FIRST, vm.state.value.view)
        vm.stopRun()
    }

    @Test
    fun `leaving the tab shows the first screen on the way back, and going to the background keeps it`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openWriting(Part.FLUTE)
        vm.leaveTab() // the app went to the background, or the tab's lifecycle stopped
        vm.enterTab()
        assertEquals(FluteView.WRITING, vm.state.value.view)
        vm.leftTab() // another tab chosen on the bar or the rail
        vm.leaveTab()
        vm.enterTab()
        assertEquals(FluteView.FIRST, vm.state.value.view)
    }

    @Test
    fun `a file that comes in shows the first screen, so no panel comes back after it`() = runTest(dispatcher) {
        val vm = loaded(tune)
        vm.openSpeed()
        inbox.offer(Opened.Tune(score(n(67, 4))))
        runCurrent()
        assertEquals(FluteView.FIRST, vm.state.value.view)
        vm.placeIncoming(0)
        vm.openWriting(Part.FLUTE)
        assertEquals(FluteView.WRITING, vm.state.value.view)
        inbox.offer(Opened.Tune(score(n(69, 4))))
        runCurrent()
        assertEquals(FluteView.FIRST, vm.state.value.view)
    }
}
