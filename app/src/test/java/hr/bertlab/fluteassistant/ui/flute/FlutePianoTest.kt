// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.audio.DUET_VOLUME
import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.PlayAsk
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import hr.bertlab.fluteassistant.fakes.FakeBookStore
import hr.bertlab.fluteassistant.fakes.FakeClock
import hr.bertlab.fluteassistant.fakes.FakeFluteTonePlayer
import hr.bertlab.fluteassistant.fakes.FakeListenRecorder
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.fakes.FakeMetronomePlayer
import hr.bertlab.fluteassistant.fakes.FakeOutputRoute
import hr.bertlab.fluteassistant.fakes.FakeSettingsStore
import hr.bertlab.fluteassistant.fakes.FakeTunerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.coroutines.CoroutineContext
import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit

/**
 * Play with a piano (spec `2026-12-08-flute-piano-design.md`, "Hearing it"): the view model's one loop over Play's
 * moments, the pictures' naps, and what ends a piano note. Tunes at 120 a minute in 4/4: a quarter is 500 ms.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FlutePianoTest {

    private val dispatcher = StandardTestDispatcher()
    private val settings = FakeSettingsStore().apply { listenTick = false } // the count-in by the clock
    private val store = FakeBookStore()
    private val tonePlayer = FakeFluteTonePlayer()
    private val logger = FakeLogger()
    private val engine = FakeTunerEngine()
    private val inbox = TuneInbox()
    private val metronome by lazy { MetronomeSettings(settings) }

    /** Play's clock: the test's own time, and as much again as the main thread lost ([lost]). */
    private inner class Clock : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
        var lost = 0L

        override fun read(): Long = dispatcher.scheduler.currentTime + lost
    }

    private val playClock = Clock()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = FluteViewModel(
        settings, store, metronome, tonePlayer, engine, FakeClock(10_000L), logger, FakeListenRecorder(), inbox,
        FakeMetronomePlayer(), FakeOutputRoute(), playClock,
    ).also { made += it }

    /** Every model this test made, for [runTest] to stop. */
    private val made = mutableListOf<FluteViewModel>()

    /** The test's `runTest`, which stops every model it made when the body ends: [runTestStoppingModels]. */
    private fun runTest(context: CoroutineContext, body: suspend TestScope.() -> Unit): TestResult =
        runTestStoppingModels(made, context, body)

    private fun key(midi: Int, start: Int, end: Int, hand: Hand = Hand.UPPER) =
        PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(end - start), hand)

    /** A c2 quarter on the flute, and under it a c below middle c held for a whole bar. */
    private val duet = score(n(72, 4)).copy(piano = PianoPart.of(listOf(key(48, 0, 192, Hand.LOWER))))

    /** Taps Play and waits out its count-in: when it returns the tune's first moment has just been played. */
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

    private fun TestScope.after(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    private fun TestScope.loaded(tune: Score = duet): FluteViewModel {
        store.scores[0] = tune
        return viewModel().also { runCurrent() }
    }

    @Test
    fun `Play asks for both, and ends when both have`() = runTest(dispatcher) {
        val vm = loaded()
        play(vm)
        assertEquals(listOf(PlayAsk.FluteOn(72), PlayAsk.PianoOn(48)), tonePlayer.moments.first())
        assertEquals(FakeFluteTonePlayer.NoteOn(NoteMath.midiToFrequency(72), DUET_VOLUME), tonePlayer.notesOn.last())
        // While it plays, the flute's line rests to the piano's end; the book is not changed.
        assertEquals(listOf(n(72, 4), Silence(Duration.QUARTER * 3)), vm.state.value.tune)
        assertEquals(listOf(n(72, 4)), vm.state.value.score.line.items)
        assertTrue(vm.state.value.isDuet)
        after(1999)
        assertTrue(vm.state.value.isPlaying)
        after(1)
        assertEquals(listOf(PlayAsk.PianoOff(48)), tonePlayer.moments.last())
        assertFalse(vm.state.value.isPlaying)
        assertNull(vm.state.value.playScore)
        assertNull(vm.state.value.pianoStep)
        assertEquals(listOf(n(72, 4)), vm.state.value.tune)
        assertEquals(1, logger.events("flute.play").single()["piano"])
    }

    @Test
    fun `a tune without a piano plays as before`() = runTest(dispatcher) {
        val vm = loaded(score(n(72, 4)))
        play(vm)
        assertEquals(FakeFluteTonePlayer.NoteOn(NoteMath.midiToFrequency(72), TONE_VOLUME), tonePlayer.notesOn.last())
        assertNull(vm.state.value.playScore)
        assertFalse(vm.state.value.isDuet)
        assertFalse("piano" in logger.events("flute.play").single().fields)
        after(500)
        assertFalse(vm.state.value.isPlaying)
        assertTrue(tonePlayer.pianoAsked.isEmpty())
    }

    @Test
    fun `a book's file is the same after Play, Stop and a new beat`() = runTest(dispatcher) {
        val vm = loaded()
        play(vm)
        after(3000)
        assertEquals(duet, store.scores[0])
        play(vm)
        after(100)
        vm.togglePlayback()
        assertEquals(duet.line.items, store.scores[0].line.items)
        vm.setTimeSignature(TimeSignature.THREE_FOUR)
        runCurrent()
        assertEquals(duet.line.items, store.scores[0].line.items)
        assertEquals(duet.piano, store.scores[0].piano)
    }

    @Test
    fun `Stop, a key, the book and leaving the tab let every piano note go`() = runTest(dispatcher) {
        val vm = loaded()
        val ends = listOf<Pair<String, () -> Unit>>(
            "stop" to { vm.togglePlayback() },
            "key" to { vm.onKeyPressed(0) },
            "book" to { vm.openBook(1) },
            "leave" to { vm.leaveTab() },
        )
        for ((what, end) in ends) {
            if (vm.state.value.openBook != 0) vm.openBook(0)
            vm.state.value.held?.let { vm.onKeyReleased(0) }
            val before = tonePlayer.pianoOffCount
            play(vm)
            after(100)
            end()
            assertFalse(what, vm.state.value.isPlaying)
            assertEquals(what, before + 1, tonePlayer.pianoOffCount)
            assertNull(what, vm.state.value.playScore)
        }
    }

    @Test
    fun `a picture asleep is silent from that moment, and wakes`() = runTest(dispatcher) {
        val tune = score(n(72, 4), n(74, 4), n(76, 4), n(77, 4)).copy(
            piano = PianoPart.of(listOf(key(48, 0, 48), key(52, 48, 96), key(55, 96, 144), key(60, 144, 192))),
        )
        val vm = loaded(tune)
        play(vm)
        after(100)
        vm.onFluteNap() // under the flute's held note
        assertTrue(vm.state.value.fluteAsleep)
        assertEquals(listOf(PlayAsk.FluteOff), tonePlayer.moments.last())
        after(400)
        assertEquals(listOf(PlayAsk.PianoOff(48), PlayAsk.PianoOn(52)), tonePlayer.moments.last())
        vm.onPianoNap()
        assertTrue(vm.state.value.pianoAsleep)
        assertEquals(1, tonePlayer.pianoOffCount)
        val sent = tonePlayer.moments.size
        after(500) // both asleep: the moment at 1000 ms asks for nothing
        assertEquals(sent, tonePlayer.moments.size)
        vm.onFluteNap()
        vm.onPianoNap()
        assertFalse(vm.state.value.fluteAsleep)
        assertFalse(vm.state.value.pianoAsleep)
        after(500)
        assertEquals(listOf(PlayAsk.PianoOff(55), PlayAsk.FluteOn(77), PlayAsk.PianoOn(60)), tonePlayer.moments.last())
        assertEquals(listOf("flute" to true, "piano" to true, "flute" to false, "piano" to false), logger.events("flute.nap").map { it["part"] to it["asleep"] })
    }

    @Test
    fun `a nap ends with its Play, at Stop or at the tune's end, and a tap at rest naps nothing`() = runTest(dispatcher) {
        // 2026-12-12, the user's ok: a nap ends at Stop, so the first screen, which shows both parts awake, tells the truth
        // about the next Play (it stayed through Stop until then, and ended with another book or a placed file).
        val vm = loaded()
        vm.onFluteNap()
        vm.onPianoNap()
        assertFalse("no nap at rest", vm.state.value.fluteAsleep || vm.state.value.pianoAsleep)
        play(vm)
        vm.onFluteNap()
        vm.onPianoNap()
        assertTrue(vm.state.value.fluteAsleep && vm.state.value.pianoAsleep)
        vm.togglePlayback()
        assertFalse("Stop wakes both", vm.state.value.fluteAsleep || vm.state.value.pianoAsleep)
        play(vm)
        assertEquals("the next Play asks for both", listOf(PlayAsk.FluteOn(72), PlayAsk.PianoOn(48)), tonePlayer.moments.last())
        vm.onPianoNap()
        after(5000)
        assertNull("the tune ended", vm.state.value.playing)
        assertFalse("its end wakes the piano", vm.state.value.pianoAsleep)
        assertEquals(listOf("flute" to true, "piano" to true, "piano" to true), logger.events("flute.nap").map { it["part"] to it["asleep"] })
    }

    @Test
    fun `a tune with only a piano plays, and Listen to me stays off`() = runTest(dispatcher) {
        val vm = loaded(Score(piano = PianoPart.of(listOf(key(60, 0, 48), key(64, 48, 96)))))
        assertTrue(vm.state.value.canPlay)
        assertFalse(vm.state.value.canListen)
        assertTrue(vm.state.value.isEmpty) // the flute's 🧽 has nothing to wipe
        play(vm)
        assertEquals(listOf(PlayAsk.PianoOn(60)), tonePlayer.moments.first())
        vm.startListening()
        assertFalse(vm.state.value.isListening)
        after(1000)
        assertFalse(vm.state.value.isPlaying)
        assertEquals(listOf(listOf(PlayAsk.PianoOn(60)), listOf(PlayAsk.PianoOff(60), PlayAsk.PianoOn(64)), listOf(PlayAsk.PianoOff(64))), tonePlayer.pianoAsked)
    }

    @Test
    fun `a late main thread catches up`() = runTest(dispatcher) {
        val tune = score(n(72, 16)).copy(piano = PianoPart.of(listOf(key(48, 0, 48), key(52, 48, 96), key(55, 96, 144), key(60, 144, 192))))
        val vm = loaded(tune)
        play(vm)
        after(100)
        playClock.lost = 400 // the main thread is held up: it wakes 400 ms late for the moment due at 500 ms
        after(400)
        assertEquals(listOf(PlayAsk.PianoOff(48), PlayAsk.PianoOn(52)), tonePlayer.moments.last())
        after(99) // the next, due at 1000 ms, comes at its own time: 100 ms on, not 500
        assertEquals(listOf(PlayAsk.PianoOff(48), PlayAsk.PianoOn(52)), tonePlayer.moments.last())
        after(1)
        assertEquals(listOf(PlayAsk.PianoOff(52), PlayAsk.PianoOn(55)), tonePlayer.moments.last())
    }

    @Test
    fun `Listen to me never asks for a piano note`() = runTest(dispatcher) {
        val vm = loaded()
        vm.startListening()
        runCurrent()
        assertTrue(vm.state.value.isListening)
        after(3000)
        assertTrue(tonePlayer.moments.isEmpty())
        assertTrue(tonePlayer.pianoAsked.isEmpty())
    }

    @Test
    fun `the piano's files are read when a tune with a piano is on the stage of a shown tab`() = runTest(dispatcher) {
        store.scores[1] = duet
        val vm = loaded(score(n(72, 4)))
        vm.enterTab()
        assertEquals("no piano on the stage", 0, tonePlayer.preparePianoCount)
        vm.openBook(1)
        assertEquals(1, tonePlayer.preparePianoCount)
        assertNotNull(vm.state.value.score.piano.notes.firstOrNull())
        vm.leaveTab()
        vm.openBook(0)
        vm.openBook(1)
        assertEquals("the tab is not shown", 1, tonePlayer.preparePianoCount)
        vm.enterTab()
        assertEquals(2, tonePlayer.preparePianoCount)
    }
}
