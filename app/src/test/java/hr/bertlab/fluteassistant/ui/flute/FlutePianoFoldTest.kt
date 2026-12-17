// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The piano folded on the first screen (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "The piano
 * folded"): folded every time the screen opens, opened by the strip and folded by ▴, kept through Play, writing, the speed
 * panel and a new beat, never stored.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FlutePianoFoldTest : FluteVmTestBase() {

    private fun key(midi: Int, start: Int, end: Int, hand: Hand = Hand.UPPER) =
        PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(end - start), hand)

    /** A c2 quarter on the flute, and under it a c below middle c held for a whole bar. */
    private val duet = score(n(72, 4)).copy(piano = PianoPart.of(listOf(key(48, 0, 192, Hand.LOWER))))

    private val fluteOnly = score(n(72, 4))

    /** Taps Play and waits out its count-in. */
    private fun TestScope.play(vm: FluteViewModel) {
        vm.togglePlayback()
        runCurrent()
        var waited = 0
        while (vm.state.value.playing?.stone != null) {
            advanceTimeBy(1)
            runCurrent()
            check(++waited < 60_000) { "Play's count-in never ended" }
        }
    }

    private fun TestScope.fileComes(opened: Opened) {
        inbox.offer(opened)
        runCurrent()
    }

    @Test
    fun `the piano is folded when the tab opens`() = runTest(dispatcher) {
        assertFalse(loaded(duet).state.value.pianoOpen)
    }

    @Test
    fun `the strip opens the piano and the chip folds it, each logged with who`() = runTest(dispatcher) {
        val vm = loaded(duet)
        vm.openPiano()
        assertTrue(vm.state.value.pianoOpen)
        assertEquals("tap", logger.events("flute.piano_open").single()["by"])
        vm.foldPiano(reader = true)
        assertFalse(vm.state.value.pianoOpen)
        assertEquals("reader", logger.events("flute.piano_fold").single()["by"])
    }

    @Test
    fun `nothing opens with no piano, while a tune runs, or in writing`() = runTest(dispatcher) {
        loaded(fluteOnly).apply {
            openPiano()
            assertFalse(state.value.pianoOpen)
        }
        loaded(duet).apply {
            play(this)
            openPiano()
            assertFalse(state.value.pianoOpen)
            stopRun()
        }
        loaded(duet).apply {
            openWriting(Part.FLUTE)
            openPiano()
            assertFalse(state.value.pianoOpen)
        }
        assertTrue(logger.events("flute.piano_open").isEmpty())
    }

    @Test
    fun `nothing folds while a tune runs`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { openPiano() }
        play(vm)
        vm.foldPiano()
        assertTrue(vm.state.value.pianoOpen)
        assertTrue(logger.events("flute.piano_fold").isEmpty())
    }

    @Test
    fun `the piano folds again, silently, with another slot, a file and another tab`() = runTest(dispatcher) {
        store.scores[1] = duet
        val vm = loaded(duet)
        vm.openPiano()
        vm.chooseSlot(1)
        assertFalse("another slot", vm.state.value.pianoOpen)
        vm.openPiano()
        fileComes(Opened.Tune(duet))
        assertFalse("a file", vm.state.value.pianoOpen)
        vm.openPiano()
        vm.leftTab()
        assertFalse("another tab", vm.state.value.pianoOpen)
        assertTrue(logger.events("flute.piano_fold").isEmpty())
    }

    @Test
    fun `the fold is kept through Play, writing, the speed panel and a new beat`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { openPiano() }
        play(vm)
        vm.stopRun()
        assertTrue("Play and Stop", vm.state.value.pianoOpen)
        vm.openWriting(Part.FLUTE)
        vm.closeWriting(WriteDone.OK)
        assertTrue("writing and OK", vm.state.value.pianoOpen)
        vm.openSpeed()
        vm.closeSpeed()
        assertTrue("the speed panel", vm.state.value.pianoOpen)
        vm.setTimeSignature(TimeSignature.THREE_FOUR)
        runCurrent()
        assertTrue("a new beat", vm.state.value.pianoOpen)
    }

    @Test
    fun `a piano erased whole in writing folds, so the next piano written from the dashed strip comes back folded`() = runTest(dispatcher) {
        // The final review of stage 1: the fold outlived the piano, and a first piano written again came back open (the plan's
        // call P4: "a first piano written from the dashed 🎹 ＋ comes back folded").
        val vm = loaded(duet).apply { openPiano() }
        vm.openWriting(Part.PIANO)
        vm.eraseLast(Part.PIANO)
        assertFalse("the piano erased", vm.state.value.hasPiano)
        vm.closeWriting(WriteDone.OK)
        assertFalse("folded with it", vm.state.value.pianoOpen)
        vm.openWriting(Part.PIANO)
        vm.onKeyPressed(0)
        advanceTimeBy(500)
        vm.onKeyReleased(0)
        advanceTimeBy(ScoreWriter.HOLD_REJOIN_MS + 1)
        runCurrent()
        vm.closeWriting(WriteDone.OK)
        assertTrue("a piano again", vm.state.value.hasPiano)
        assertFalse("and it comes back folded", vm.state.value.pianoOpen)
    }

    @Test
    fun `a refused file keeps the fold`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { openPiano() }
        fileComes(Opened.Refused(Refusal.NOT_A_TUNE))
        assertTrue(vm.state.value.pianoOpen)
    }
}
