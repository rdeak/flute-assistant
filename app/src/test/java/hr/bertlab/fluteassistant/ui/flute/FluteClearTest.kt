// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.
package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

/**
 * The first screen's two clears (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`, "Clearing"; the user:
 * "I want to clear everything - clear on flute lines", "I want to remove piano - clear on piano"): each 🗑️ asks in a drawer
 * first (the user's pick G1), Erase clears and Keep, or the drawer dismissed, changes nothing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FluteClearTest : FluteVmTestBase() {

    /** A piano key struck at the start, held [ticks]. */
    private fun key(midi: Int, ticks: Int, hand: Hand = Hand.UPPER) = PianoNote(Pitch.of(midi), PianoTime.ZERO, PianoTime(ticks), hand)

    /** Two flute quarters, and under them a c below middle c held for a whole bar and an e over it for half of one. */
    private val duet = score(n(72, 4), n(74, 4))
        .copy(piano = PianoPart.of(listOf(key(48, 192, Hand.LOWER), key(64, 96))))

    private val fileTune = score(n(67, 4), n(69, 8))

    @Test
    fun `the flute's bin asks before it erases`() = runTest(dispatcher) {
        val vm = loaded(duet)
        vm.askClear(ClearWhat.ALL)
        assertEquals(FluteDrawer.CLEAR_ALL, vm.state.value.drawer)
        assertEquals(duet, store.scores[0])
        assertEquals(duet, vm.state.value.score)
        assertEquals("all", logger.events("flute.clear_ask").single()["what"])
    }

    @Test
    fun `erasing everything empties the slot and keeps the beat and the speed`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { openPiano(); askClear(ClearWhat.ALL); clear() }
        val s = vm.state.value
        assertTrue(s.isEmpty)
        assertFalse(s.hasPiano)
        assertFalse(s.pianoOpen)
        assertNull(s.drawer)
        assertNull(s.caret)
        assertNull(s.selected)
        assertEquals(metronome.config.value.timeSignature, s.score.time)
        assertEquals(metronome.config.value.bpm, store.scores[0].tempo)
        assertTrue(store.scores[0].isEmpty)
        val e = logger.events("flute.clear").single()
        assertEquals("all", e["what"])
        assertEquals(duet.line.items.size, e["flute"])
        assertEquals(duet.piano.notes.size, e["piano"])
    }

    /**
     * No part is chosen under a drawer (the review of 2026-12-22): one chosen under the clear drawer, as a screen reader's
     * action on the page under it could, stood over an empty line once Erase had run.
     */
    @Test
    fun `no part is chosen under the clear drawer, so Erase leaves none over an empty line`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { askClear(ClearWhat.ALL) }
        vm.onPartMove(0, 1)
        assertNull("a part was chosen under the drawer", vm.state.value.chosenPart)
        vm.onPartFrom(0)
        assertNull("a screen reader chose a part under the drawer", vm.state.value.chosenPart)
        vm.clear()
        assertNull(vm.state.value.chosenPart)
        assertTrue(logger.events("flute.part_choose").isEmpty())
    }

    @Test
    fun `erasing the piano keeps the flute and folds`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { openPiano(); askClear(ClearWhat.PIANO); clear() }
        assertEquals(duet.line.items, vm.state.value.score.line.items)
        assertFalse(vm.state.value.hasPiano)
        assertFalse(vm.state.value.pianoOpen)
        assertTrue(store.scores[0].piano.isEmpty)
        assertEquals(duet.line.items, store.scores[0].line.items)
        val e = logger.events("flute.clear").single()
        assertEquals("piano", e["what"])
        assertEquals(duet.piano.notes.size, e["piano"])
    }

    @Test
    fun `keep and dismiss close the drawer and change nothing`() = runTest(dispatcher) {
        val vm = loaded(duet)
        vm.askClear(ClearWhat.ALL)
        vm.keepTune()
        vm.openPiano(reader = false)
        vm.askClear(ClearWhat.PIANO)
        vm.dismissDrawer()
        assertNull(vm.state.value.drawer)
        assertEquals(duet, vm.state.value.score)
        assertEquals(duet, store.scores[0])
        assertEquals(listOf("keep", "dismiss"), logger.events("flute.clear_keep").map { it["how"] })
        assertEquals(listOf("all", "piano"), logger.events("flute.clear_keep").map { it["what"] })
        assertTrue("the slot drawer's close is not logged for it", logger.events("flute.shelf_close").isEmpty())
    }

    @Test
    fun `nothing asks while a part is chosen, a tune runs, in writing, on an empty slot or over another drawer`() = runTest(dispatcher) {
        loaded(duet).apply { onPartFrom(0); askClear(ClearWhat.ALL); assertNull(state.value.drawer) }
        loaded(duet).apply { play(this); askClear(ClearWhat.ALL); assertNull(state.value.drawer); stopRun() }
        loaded(duet).apply { openWriting(Part.FLUTE); askClear(ClearWhat.ALL); assertNull(state.value.drawer) }
        loaded(Score()).apply { askClear(ClearWhat.ALL); assertNull(state.value.drawer) }
        loaded(duet).apply { openSlots(); askClear(ClearWhat.ALL); assertEquals(FluteDrawer.SLOTS, state.value.drawer) }
        assertTrue(logger.events("flute.clear_ask").isEmpty())
    }

    @Test
    fun `a tune of only a piano has the flute's bin, which erases it`() = runTest(dispatcher) {
        val vm = loaded(Score(piano = duet.piano)).apply { askClear(ClearWhat.ALL) }
        assertEquals(FluteDrawer.CLEAR_ALL, vm.state.value.drawer)
        vm.clear()
        assertTrue(vm.state.value.isEmpty)
    }

    @Test
    fun `the piano's bin asks only while the piano is open`() = runTest(dispatcher) {
        val vm = loaded(duet)
        vm.askClear(ClearWhat.PIANO)
        assertNull(vm.state.value.drawer)
        vm.openPiano()
        vm.askClear(ClearWhat.PIANO)
        assertEquals(FluteDrawer.CLEAR_PIANO, vm.state.value.drawer)
    }

    /** Review Focus 3. */
    @Test
    fun `a file that comes while the bin asks closes it, and a late erase does nothing`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { askClear(ClearWhat.ALL) }
        fileComes(Opened.Tune(fileTune))
        vm.clear()
        assertNull(vm.state.value.drawer)
        assertFalse(vm.state.value.isEmpty)
        assertEquals(fileTune.line.items, vm.state.value.score.line.items)
        assertTrue(logger.events("flute.clear").isEmpty())
    }

    /**
     * Review Focus 5, on the whole tune's drawer: the writer would erase an empty slot again, so only the closed drawer keeps
     * the second Erase from storing and logging once more (the final review: on the piano's, a second [hr.bertlab.fluteassistant.domain.edit.ScoreWriter.removePiano]
     * refused by itself).
     */
    @Test
    fun `a second erase in the same frame does nothing`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { askClear(ClearWhat.ALL); clear(); clear() }
        assertEquals(1, logger.events("flute.clear").size)
        assertTrue(vm.state.value.isEmpty)
    }

    /**
     * The final review of stage 2: Erase puts the writer's own caret at the end, as the state says, so nothing that reads the
     * writer after it (a new beat) brings back a caret writing left in the middle.
     */
    @Test
    fun `erasing the piano leaves the flute's caret at the end`() = runTest(dispatcher) {
        val vm = loaded(duet)
        vm.openWriting(Part.FLUTE)
        vm.onStepTapped(0)
        vm.closeWriting(WriteDone.OK)
        vm.openPiano()
        vm.askClear(ClearWhat.PIANO)
        vm.clear()
        metronome.update { it.copy(timeSignature = TimeSignature.THREE_FOUR) }
        runCurrent()
        assertEquals(TimeSignature.THREE_FOUR, vm.state.value.score.time)
        assertNull("the caret at the end", vm.state.value.caret)
    }

    /**
     * The final review of stage 2: Erase never closes the drawer and leaves the tune as it was with nothing logged. A key held
     * (no screen holds one under the drawer) is ended first, as a new beat ends it, and the tune is erased.
     */
    @Test
    fun `erase ends a held key and erases all the same`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { askClear(ClearWhat.ALL); onKeyPressed(0) }
        runCurrent()
        vm.clear()
        assertTrue(vm.state.value.isEmpty)
        assertNull(vm.state.value.held)
        assertEquals(1, logger.events("flute.clear").size)
    }

    @Test
    fun `leaving the tab closes the drawer, and a late erase does nothing`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { askClear(ClearWhat.ALL); leftTab(); clear() }
        assertNull(vm.state.value.drawer)
        assertEquals(duet, vm.state.value.score)
        assertTrue(logger.events("flute.clear").isEmpty())
    }

    @Test
    fun `a piano written again after its bin starts at the start`() = runTest(dispatcher) {
        val vm = loaded(duet).apply { openPiano(); askClear(ClearWhat.PIANO); clear() }
        vm.openWriting(Part.PIANO)
        vm.onKeyPressed(0)
        advanceTimeBy(500.milliseconds)
        vm.onKeyReleased(0)
        runCurrent()
        assertEquals("the new piano starts at the start", PianoTime.ZERO, vm.state.value.score.piano.notes.single().start)
    }
}
