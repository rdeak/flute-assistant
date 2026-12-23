// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.FirstTune
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tour of Tunes in the flute's view model: the child's tune is only put aside (spec `2026-12-22-onboarding-tour-design.md`). */
@OptIn(ExperimentalCoroutinesApi::class)
class FluteTourTest : FluteVmTestBase() {

    /** A tune with a beat, a speed, a key and a piano of its own. */
    private val own = score(n(72, 4), n(74, 4), n(76, 4), n(77, 12), time = TimeSignature.THREE_FOUR, tempo = 72)
        .copy(piano = PianoPart.of(listOf(PianoNote(Pitch.of(60), PianoTime.ZERO, PianoTime(48), Hand.LOWER))))

    private fun TestScope.withOwn(): FluteViewModel {
        metronome.update { it.withBpm(72).copy(timeSignature = TimeSignature.THREE_FOUR) }
        return loaded(own).also {
            it.onPartMove(1, 3)
            it.openPiano()
            it.onOctave(3)
        }
    }

    /** Play goes on until it ends by itself. */
    private fun TestScope.playedOut(vm: FluteViewModel) {
        var waited = 0
        while (vm.state.value.isPlaying) {
            after(100)
            check(++waited < 600) { "it never ended" }
        }
    }

    @Test
    fun `the child's tune comes back whole and is never written over`() = runTest(dispatcher) {
        val vm = withOwn()
        val before = vm.state.value
        val stored = store.scores.toList()
        val pulse = metronome.config.value

        vm.beginTour(first = false)
        assertEquals(FirstTune.score, vm.state.value.score)
        assertNull(vm.state.value.chosenPart)
        assertFalse(vm.state.value.pianoOpen)
        vm.playFirstLine()
        playedOut(vm)
        vm.chooseTricky()
        vm.playPart()
        playedOut(vm)
        vm.openWritingOnG()
        vm.onKeyPressed(4)
        after(300)
        vm.onKeyReleased(4)
        assertEquals(stored, store.scores.toList())
        vm.endTour()

        val back = vm.state.value
        assertEquals(before.score, back.score)
        assertEquals(before.chosenPart, back.chosenPart)
        assertEquals(before.pianoOpen, back.pianoOpen)
        assertEquals(before.octave, back.octave)
        assertEquals(before.openBook, back.openBook)
        assertEquals(FluteView.FIRST, back.view)
        assertEquals(pulse, metronome.config.value)
        assertEquals(stored, store.scores.toList())
        vm.endTour()
        assertEquals(back, vm.state.value)
    }

    @Test
    fun `after a tour the tune is saved again as the child changes it`() = runTest(dispatcher) {
        val vm = withOwn()
        vm.beginTour(first = false)
        vm.endTour()
        vm.openWriting(Part.FLUTE)
        vm.onKeyActivated(0)
        after(1000)
        assertEquals(5, store.scores[0].line.items.size)
    }

    @Test
    fun `the first tour writes into the slot, where Twinkle is the child's`() = runTest(dispatcher) {
        metronome.update { it.withBpm(100) }
        val vm = loaded(FirstTune.score)
        vm.beginTour(first = true)
        assertFalse(vm.state.value.tourReady)
        vm.openWritingOnG()
        vm.onKeyPressed(4)
        after(300)
        vm.onKeyReleased(4)
        vm.closeTourWriting()
        vm.endTour()
        assertEquals(43, store.scores[0].line.items.size)
        assertEquals(43, vm.state.value.score.line.items.size)
    }

    @Test
    fun `a first tour begun again puts a changed slot aside`() = runTest(dispatcher) {
        metronome.update { it.withBpm(100) }
        val changed = FirstTune.score.copy(tempo = 100).let { score(*(it.line.items.map { s -> n((s as Sounding).midi, 4) }.toTypedArray())) }
        val vm = loaded(changed)
        val stored = store.scores[0]
        vm.beginTour(first = true)
        assertEquals(FirstTune.score, vm.state.value.score)
        vm.openWritingOnG()
        vm.onKeyActivated(4)
        after(1000)
        assertEquals(stored, store.scores[0])
        vm.endTour()
        assertEquals(stored.line.items, vm.state.value.score.line.items)
    }

    @Test
    fun `the first line alone plays, at a hundred, with no band`() = runTest(dispatcher) {
        metronome.update { it.withBpm(40) }
        val vm = loaded(own)
        vm.beginTour(first = false)
        val began = dispatcher.scheduler.currentTime
        vm.playFirstLine()
        assertTrue(vm.state.value.isPlaying)
        vm.playFirstLine() // the second of two quick taps
        assertTrue(vm.state.value.isPlaying)
        var steps = 0
        while (vm.state.value.isPlaying) {
            assertNull(vm.state.value.chosenPart)
            steps = maxOf(steps, vm.state.value.playing?.index ?: 0)
            after(100)
        }
        assertEquals(6, steps)
        // A bar's count-in and the two bars of the line, at 600 ms a beat.
        assertEquals(12 * 600f, (dispatcher.scheduler.currentTime - began).toFloat(), 350f)
        assertEquals(40, metronome.config.value.bpm)
    }

    @Test
    fun `the tricky bit is the third to the fifth note, and is cleared`() = runTest(dispatcher) {
        val vm = loaded(own)
        vm.beginTour(first = false)
        vm.chooseTricky()
        assertEquals(ChosenPart(2, 4), vm.state.value.chosenPart)
        vm.playPart()
        assertTrue(vm.state.value.isPlaying)
        playedOut(vm)
        vm.clearTourPart()
        assertNull(vm.state.value.chosenPart)
    }

    @Test
    fun `a run and a held key end before the tune goes aside`() = runTest(dispatcher) {
        val vm = loaded(own)
        vm.startListening()
        runCurrent()
        assertTrue(vm.state.value.isListening)
        vm.beginTour(first = false)
        runCurrent()
        assertFalse(vm.state.value.isListening)
        vm.endTour()
        vm.openWriting(Part.FLUTE)
        vm.onKeyPressed(0)
        after(300)
        vm.beginTour(first = false)
        assertEquals("the held note is the child's, and saved", 5, store.scores[0].line.items.size)
        vm.endTour()
        assertEquals(5, vm.state.value.score.line.items.size)
        assertNull(vm.state.value.held)
    }

    @Test
    fun `a file ends the tour and takes the slot`() = runTest(dispatcher) {
        val vm = withOwn()
        vm.beginTour(first = false)
        val file = score(n(67, 4), n(69, 4), tempo = 90)
        fileComes(Opened.Tune(file))
        assertEquals(file, vm.state.value.score)
        assertEquals(file, store.scores[0])
        vm.endTour()
        assertEquals(file, vm.state.value.score)
        assertEquals(90, metronome.config.value.bpm)
    }

    @Test
    fun `the key writes G4 at the end`() = runTest(dispatcher) {
        val vm = withOwn()
        vm.beginTour(first = false)
        vm.openWritingOnG()
        assertEquals(FluteView.WRITING, vm.state.value.view)
        assertEquals(1, vm.state.value.octave)
        vm.onKeyPressed(4)
        after(300)
        vm.onKeyReleased(4)
        assertEquals(67, (vm.state.value.score.line.items.last() as Sounding).midi)
        vm.closeTourWriting()
        assertEquals(FluteView.FIRST, vm.state.value.view)
    }

    @Test
    fun `an empty slot has the tour too`() = runTest(dispatcher) {
        val vm = loaded(Score())
        vm.beginTour(first = false)
        assertEquals(FirstTune.score, vm.state.value.score)
        vm.endTour()
        assertTrue(vm.state.value.score.isEmpty)
        assertEquals(Score(), store.scores[0])
    }

    @Test
    fun `Twinkle's piano is read ahead over a tune with none`() = runTest(dispatcher) {
        val vm = loaded(score(n(72, 4)))
        vm.enterTab()
        assertEquals(0, tonePlayer.preparePianoCount)
        vm.beginTour(first = false)
        assertEquals(1, tonePlayer.preparePianoCount)
    }
}
