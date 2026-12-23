// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.tour.TourKind
import hr.bertlab.fluteassistant.domain.tour.TourStop
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The robot's help with an open view of Tunes, in the flute's view model (spec `2026-12-23-robot-help-per-view-design.md`). */
@OptIn(ExperimentalCoroutinesApi::class)
class FluteHelpTest : FluteVmTestBase() {

    /** Four quarters and a piano note under each. */
    private val duet = score(n(72, 4), n(74, 4), n(76, 4), n(77, 4))
        .copy(piano = PianoPart.of((0..3).map { PianoNote(Pitch.of(48 + it), PianoTime(48 * it), PianoTime(48), Hand.LOWER) }))

    /** Play goes on until its count-in is on again (a second round), or it is over. */
    private fun TestScope.nextRound(vm: FluteViewModel) {
        var waited = 0
        while (vm.state.value.playing.let { it != null && it.stone == null }) {
            after(10)
            check(++waited < 6000) { "it never ended" }
        }
    }

    /** Every state [move] passes through. */
    private fun TestScope.statesOf(vm: FluteViewModel, move: () -> Unit): List<FluteUiState> {
        val seen = mutableListOf<FluteUiState>()
        val watch = launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { seen += it } }
        move()
        watch.cancel()
        return seen
    }

    @Test
    fun `Play's help wakes both and the tune goes on`() = runTest(dispatcher) {
        val vm = loaded(duet)
        play(vm)
        vm.onNap(Part.PIANO)
        vm.onNap(Part.FLUTE)
        val at = vm.state.value.playing
        vm.beginHelp(TourKind.PLAY)
        assertEquals(at, vm.state.value.playing)
        assertEquals(emptySet<Part>(), vm.state.value.asleep)
    }

    @Test
    fun `under its help a tune at its end starts again, never stopped between, what sleeps asleep`() = runTest(dispatcher) {
        val vm = loaded(duet)
        play(vm)
        vm.beginHelp(TourKind.PLAY)
        vm.onNap(Part.PIANO)
        val seen = statesOf(vm) { nextRound(vm) }
        assertTrue("it counts in", vm.state.value.playing?.stone != null)
        assertTrue(seen.all { it.isPlaying && it.pianoAsleep })
        tonePlayer.pianoAsked.clear()
        after(200)
        while (vm.state.value.playing?.stone != null) after(10)
        after(1000)
        assertEquals("the piano sleeps through the second round", 0, tonePlayer.pianoAsked.size)
        assertEquals(2, logger.lines.count { it.startsWith("flute.play ") })
        assertEquals(1, logger.lines.count { it == "flute.play_done" })
    }

    @Test
    fun `a piano put to sleep at the tune's last moment sleeps on`() = runTest(dispatcher) {
        val vm = loaded(duet)
        play(vm)
        vm.beginHelp(TourKind.PLAY)
        while (vm.state.value.playing?.index != 3) after(1)
        vm.onNap(Part.PIANO)
        nextRound(vm)
        assertTrue(vm.state.value.isPlaying && vm.state.value.pianoAsleep)
    }

    @Test
    fun `a chosen part plays again as the part`() = runTest(dispatcher) {
        val vm = loaded(duet)
        vm.onPartMove(1, 2)
        play(vm)
        vm.beginHelp(TourKind.PLAY)
        nextRound(vm)
        while (vm.state.value.playing?.stone != null) after(1)
        assertEquals(1, vm.state.value.playing?.index)
        assertEquals(2, logger.lines.count { it.startsWith("flute.play ") && it.endsWith("from=1 to=2") })
    }

    @Test
    fun `after the help Play ends as always, both awake`() = runTest(dispatcher) {
        val vm = loaded(duet)
        play(vm)
        vm.beginHelp(TourKind.PLAY)
        vm.onNap(Part.FLUTE)
        vm.endHelp(again = true)
        assertTrue("as the child left it", vm.state.value.isPlaying && vm.state.value.fluteAsleep)
        nextRound(vm)
        assertFalse(vm.state.value.isPlaying)
        assertEquals(emptySet<Part>(), vm.state.value.asleep)
        after(5000)
        assertFalse(vm.state.value.isPlaying)
    }

    @Test
    fun `the tab left under the help stops the tune for good`() = runTest(dispatcher) {
        val vm = loaded(duet)
        play(vm)
        vm.beginHelp(TourKind.PLAY)
        vm.leaveTab()
        after(10_000)
        assertFalse(vm.state.value.isPlaying)
        vm.enterTab()
        play(vm)
        nextRound(vm)
        assertFalse("no help is left over", vm.state.value.isPlaying)
    }

    @Test
    fun `the help changes nothing of the child's`() = runTest(dispatcher) {
        val vm = loaded(duet)
        vm.onPartMove(1, 3)
        play(vm)
        val before = vm.state.value
        val stored = store.scores.toList()
        vm.beginHelp(TourKind.PLAY)
        vm.endHelp(again = true)
        assertEquals(before, vm.state.value)
        assertEquals(stored, store.scores.toList())
    }

    @Test
    fun `the view that is open says which help it is`() {
        val rest = FluteUiState(score = duet)
        val listening = rest.copy(listening = Listening(index = 0))
        val writing = rest.copy(view = FluteView.WRITING)
        val asked = listOf(
            rest to TourKind.TUNES,
            rest.copy(playing = Playing(0)) to TourKind.PLAY,
            listening to TourKind.LISTEN,
            writing to TourKind.WRITING,
            rest.copy(view = FluteView.SPEED) to TourKind.SPEED,
            writing.copy(drawer = FluteDrawer.SLOTS) to TourKind.SLOTS,
            rest.copy(drawer = FluteDrawer.LOAD) to TourKind.LOAD,
            rest.copy(drawer = FluteDrawer.CLEAR_ALL) to TourKind.TUNES,
            rest.copy(drawer = FluteDrawer.CLEAR_PIANO) to TourKind.TUNES,
        )
        for ((state, kind) in asked) assertEquals("$kind", kind, state.helpKind())
    }

    @Test
    fun `stars and arrows are told of only where one stands`() {
        val marks = setOf(TourStop.MARKS)
        for (mark in StepMark.entries) {
            val left = FluteUiState(score = duet, listening = Listening(index = 0), marks = mapOf(0 to mark)).helpWithout(TourKind.LISTEN)
            assertEquals("$mark", if (mark == StepMark.OTHER || mark == StepMark.NOTHING) marks else emptySet<TourStop>(), left)
        }
        assertEquals(marks, FluteUiState(score = duet, listening = Listening(index = 0)).helpWithout(TourKind.LISTEN))
    }

    @Test
    fun `writing leaves out what has nothing to point at`() {
        val writing = FluteUiState(score = duet, view = FluteView.WRITING)
        assertEquals(emptySet<TourStop>(), writing.helpWithout(TourKind.WRITING))
        assertEquals(setOf(TourStop.HOLD_KEY), writing.copy(stickersOpen = true).helpWithout(TourKind.WRITING))
        assertEquals(setOf(TourStop.FIX_NOTE), writing.copy(score = Score()).helpWithout(TourKind.WRITING))
        val solo = score(n(72, 4))
        assertEquals("the piano's own steps count", setOf(TourStop.FIX_NOTE), writing.copy(score = solo, writing = Part.PIANO).helpWithout(TourKind.WRITING))
    }

    @Test
    fun `a held key ends as the robot comes, saved with its length, and grows no more`() = runTest(dispatcher) {
        val vm = loaded(duet)
        vm.openWriting(Part.FLUTE)
        vm.onKeyPressed(0)
        after(600)
        vm.beginHelp(TourKind.WRITING)
        assertNull(vm.state.value.held)
        val then = vm.state.value
        after(60_000)
        assertEquals(then, vm.state.value)
        assertEquals(5, store.scores[0].line.items.size)
        assertEquals(then.score.line.items.last(), store.scores[0].line.items.last())
    }

    @Test
    fun `what waits in writing still waits after the help`() = runTest(dispatcher) {
        val ways = listOf<FluteViewModel.() -> Unit>(
            { onStepTapped(1); onStepTapped(1) }, { onStepTapped(1) }, { onJoin() }, { onSign() }, { onStickers() }, { onOctave(2) },
            { onPart(Part.PIANO); onPianoStepTapped(1); onPianoStepTapped(1) },
        )
        for ((i, way) in ways.withIndex()) {
            val vm = loaded(duet)
            vm.openWriting(Part.FLUTE)
            vm.way()
            after(2000)
            val before = vm.state.value
            vm.beginHelp(TourKind.WRITING)
            vm.endHelp(again = true)
            after(1000)
            assertEquals("way $i", before, vm.state.value)
        }
    }

    @Test
    fun `the next round counts in with no piano step lit`() = runTest(dispatcher) {
        val vm = loaded(duet)
        play(vm)
        vm.beginHelp(TourKind.PLAY)
        assertTrue(vm.state.value.pianoStep != null)
        nextRound(vm)
        assertTrue(vm.state.value.playing?.stone != null)
        assertNull(vm.state.value.pianoStep)
    }
}
