// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.HoldLength.DOTTED_HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.EIGHTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.edit.HoldLength.SIXTEENTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.WHOLE
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.ListenRun
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.Pace
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.TestTunes.q
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import hr.bertlab.fluteassistant.domain.flute.Verdict
import hr.bertlab.fluteassistant.domain.flute.Walk
import hr.bertlab.fluteassistant.domain.flute.WrongNote
import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.HearingTracker
import hr.bertlab.fluteassistant.domain.listen.ListenRules
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TestFrames.framesFor
import hr.bertlab.fluteassistant.domain.listen.TestFrames.pitched
import hr.bertlab.fluteassistant.domain.listen.TestFrames.silent
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.KeySignature
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.score.sixteenths
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling
import hr.bertlab.fluteassistant.fakes.FakeBookStore
import hr.bertlab.fluteassistant.fakes.FakeClock
import hr.bertlab.fluteassistant.fakes.FakeFluteTonePlayer
import hr.bertlab.fluteassistant.fakes.FakeListenRecorder
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.fakes.FakeSettingsStore
import hr.bertlab.fluteassistant.fakes.FakeTunerEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class FluteViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val settings = FakeSettingsStore()
    private val store = FakeBookStore()
    private val tonePlayer = FakeFluteTonePlayer()
    private val clock = FakeClock(now = 10_000L)
    private val logger = FakeLogger()
    private val engine = FakeTunerEngine()
    private val recorder = FakeListenRecorder()
    private val inbox = TuneInbox()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** The one owner of the metronome's tempo and beat, as the app has it: made over the store when first asked for. */
    private val metronome by lazy { MetronomeSettings(settings) }

    private fun viewModel() = FluteViewModel(settings, store, metronome, tonePlayer, engine, clock, logger, recorder, inbox)

    /** Stores [items] as the open book's tune, in the metronome's beat at its speed, as the app saves a book. */
    private fun storeTune(items: List<LineItem>) {
        store.scores[settings.openBook ?: 0] = score(items, time = settings.config.timeSignature, tempo = settings.config.bpm)
    }

    /** The open book's tune as stored. */
    private fun storedTune(): List<LineItem> = store.scores[settings.openBook ?: 0].line.items

    private fun freq(midi: Int) = NoteMath.midiToFrequency(midi)

    private fun on(midi: Int) = FakeFluteTonePlayer.NoteOn(freq(midi), TONE_VOLUME)

    private val FluteViewModel.current: FluteUiState get() = state.value

    /** The hold's length a step has, when it is one of the six. */
    private val LineItem.length: HoldLength? get() = HoldLength.entries.firstOrNull { it.duration == duration }

    /**
     * The letter key of the white note [midi] (0 = C to 6 = B), after tapping its octave's pill: since 2026-11-18 the
     * keys are seven letters and four octave pills, and these tests name a key by the note it writes.
     */
    private fun FluteViewModel.key(midi: Int): Int {
        onOctave(Math.floorDiv(midi - 60, 12) + 1)
        return NoteSpelling.letterOf(midi)
    }

    /**
     * How long a key is held to write [length] at the writing pace: the length's own time, halfway between the points
     * where it grows, so these tests follow [ScoreWriter.WRITING_PULSE] (`ScoreWriterTest` pins its numbers).
     */
    private fun hold(length: HoldLength): Long = Playback.durationMs(length.duration, ScoreWriter.WRITING_PULSE)

    private val eighth = hold(EIGHTH)
    private val quarter = hold(QUARTER)
    private val half = hold(HALF)

    /** When a key held grows at the writing pace, counted from its press: to an eighth, a quarter, a half, a dotted half, a whole. */
    private val growAt = HoldLength.growAtMs(ScoreWriter.WRITING_PULSE)

    /** Presses the key of [midi], holds it for [heldMs] of fake time and lets go. */
    private fun FluteViewModel.tap(midi: Int, heldMs: Long) {
        val letter = key(midi)
        onKeyPressed(letter)
        clock.now += heldMs
        onKeyReleased(letter)
    }

    /** A two-note tune (c1 a quarter, g1 a half note, written at the writing pace) with playback just started at the default 120 bpm. */
    private fun playingViewModel(): FluteViewModel = viewModel().apply {
        tap(60, quarter)
        tap(67, half)
        togglePlayback()
    }

    @Test
    fun `starts empty and silent`() {
        val vm = viewModel()
        assertEquals(FluteUiState(), vm.current)
        assertTrue(tonePlayer.notesOn.isEmpty())
    }

    @Test
    fun `a stored tune is restored`() {
        // Notes off the flute are dropped where old press lists are read, by the one-time conversion (LegacyBooksTest).
        storeTune(listOf(note(60, HALF), note(84, WHOLE)))
        val vm = viewModel()
        assertEquals(listOf(note(60, HALF), note(84, WHOLE)), vm.current.tune)
    }

    @Test
    fun `a tune written is kept in the open book with the metronome's speed and beat`() {
        settings.openBook = 2
        settings.config = MetronomeConfig(bpm = 100, timeSignature = TimeSignature.THREE_FOUR)
        val vm = viewModel()
        vm.tap(60, quarter)
        assertEquals(score(listOf(note(60, QUARTER)), time = TimeSignature.THREE_FOUR, tempo = 100), store.scores[2])
        assertTrue(store.scores[0].isEmpty)
    }

    @Test
    fun `creation opens the stored open book`() {
        store.scores[4] = score(listOf(note(67, HALF)), tempo = 120)
        settings.openBook = 4
        assertEquals(listOf(note(67, HALF)), viewModel().current.tune)
    }

    @Test
    fun `entering the tab opens the player and leaving closes it`() {
        val vm = viewModel()
        vm.enterTab()
        assertEquals(1, tonePlayer.openCount)
        vm.leaveTab()
        assertEquals(1, tonePlayer.closeCount)
    }

    @Test
    fun `a press sounds the note at once, shows it and adds it as a sixteenth`() {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        assertEquals(on(67), tonePlayer.sounding)
        assertEquals(67, vm.current.held?.midi)
        assertEquals(0, vm.current.heldIndex)
        assertEquals(listOf(note(67, SIXTEENTH)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
    }

    @Test
    fun `a release stops the sound and records the length the hold made`() {
        val vm = viewModel()
        val heldMs = (0.9 * ScoreWriter.WRITING_PULSE.quarterMs).toLong() // 0.9 of a beat at the writing pace
        vm.tap(67, heldMs)
        assertEquals(1, tonePlayer.offCount)
        assertNull(tonePlayer.sounding)
        assertNull(vm.current.held?.midi)
        assertNull(vm.current.heldIndex)
        assertEquals(listOf(note(67, QUARTER)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        val event = logger.events("flute.note").single()
        assertEquals(67, event["midi"])
        assertEquals(heldMs, event["heldMs"])
        assertEquals(QUARTER, event["length"])
        assertEquals(true, event["added"])
    }

    @Test
    fun `a quick tap is a sixteenth and a long hold stays a whole note`() {
        val vm = viewModel()
        vm.tap(67, 30)
        vm.tap(69, 4200)
        assertEquals(listOf(note(67, SIXTEENTH), note(69, WHOLE)), vm.current.tune)
    }

    @Test
    fun `a held note grows beat by beat and keeps its length when let go`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        assertEquals(174L, growAt[0]) // a sixteenth until then (2026-11-25)
        advanceTimeBy(growAt[0] - 1)
        assertEquals(SIXTEENTH, vm.current.tune[0].length)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(EIGHTH, vm.current.tune[0].length)
        advanceTimeBy(growAt[1] - growAt[0])
        runCurrent()
        assertEquals(QUARTER, vm.current.tune[0].length)
        advanceTimeBy(growAt[2] - growAt[1])
        runCurrent()
        assertEquals(HALF, vm.current.tune[0].length)
        advanceTimeBy(growAt[3] - growAt[2])
        runCurrent()
        assertEquals(DOTTED_HALF, vm.current.tune[0].length)
        advanceTimeBy(growAt[4] - growAt[3])
        runCurrent()
        assertEquals(WHOLE, vm.current.tune[0].length)
        clock.now += growAt[4] + 50
        vm.onKeyReleased(4)
        assertEquals(listOf(note(67, WHOLE)), vm.current.tune)
        assertNull(vm.current.held)
        advanceTimeBy(5000)
        assertEquals(listOf(note(67, WHOLE)), vm.current.tune)
    }

    @Test
    fun `the metronome's speed and beat do not change how a held key grows`() {
        // 2026-11-17, the user: a held key is counted at its own pace (130 a minute since 2026-11-23), whatever the knob says.
        val vm = viewModel()
        vm.setBpm(60)
        vm.setTimeSignature(TimeSignature.SIX_EIGHT)
        vm.tap(60, half) // a half note at the writing pace; at 60 in six eight it would be an eighth
        assertEquals(listOf(note(60, HALF)), vm.current.tune)
        assertEquals(MetronomeConfig(bpm = 60, timeSignature = TimeSignature.SIX_EIGHT), metronome.config.value)
    }

    @Test
    fun `releasing a key that is not sounding is ignored`() {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        vm.onKeyReleased(5)
        assertEquals(0, tonePlayer.offCount)
        assertEquals(67, vm.current.held?.midi)
    }

    @Test
    fun `the newest press wins`() {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        clock.now += quarter
        vm.onKeyPressed(vm.key(69))
        assertEquals(on(69), tonePlayer.sounding)
        assertEquals(listOf(note(67, QUARTER), note(69, SIXTEENTH)), vm.current.tune)
        assertEquals(1, vm.current.heldIndex)
        clock.now += quarter
        vm.onKeyReleased(4)
        assertEquals(0, tonePlayer.offCount)
        assertEquals(69, vm.current.held?.midi)
        vm.onKeyReleased(5)
        assertEquals(1, tonePlayer.offCount)
        assertEquals(QUARTER, vm.current.tune[1].length)
    }

    @Test
    fun `a press outside the keys is ignored`() {
        val vm = viewModel()
        vm.onKeyPressed(7) // past B: the keys are the seven letters, 0 = C to 6 = B (since 2026-11-18)
        vm.onKeyPressed(-1)
        assertTrue(tonePlayer.notesOn.isEmpty())
        assertTrue(vm.current.tune.isEmpty())
    }

    @Test
    fun `at the cap a press still sounds but is not added`() {
        storeTune(List(200) { note(60, QUARTER) })
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        assertEquals(on(67), tonePlayer.sounding)
        assertEquals(67, vm.current.held?.midi)
        assertNull(vm.current.heldIndex)
        assertNull(vm.current.litIndex)
        assertEquals(200, vm.current.tune.size)
        clock.now += 240
        vm.onKeyReleased(4)
        assertEquals(1, tonePlayer.offCount)
        assertEquals(200, vm.current.tune.size)
        assertEquals(note(60, QUARTER), vm.current.tune.last())
        assertEquals(false, logger.events("flute.note").single()["added"])
    }

    @Test
    fun `erase removes the last note and is ignored while a key is held or the tune is empty`() {
        val vm = viewModel()
        vm.eraseLast()
        assertTrue(logger.events("flute.erase").isEmpty())
        vm.tap(67, 180)
        vm.tap(69, 180)
        vm.eraseLast()
        assertEquals(listOf(note(67, EIGHTH)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        assertEquals(1, logger.events("flute.erase").size)
        vm.onKeyPressed(vm.key(72))
        vm.eraseLast()
        assertEquals(2, vm.current.tune.size)
    }

    @Test
    fun `play sounds each note for its length at the tempo with a gap, lighting it as it goes`() = runTest(dispatcher) {
        val vm = playingViewModel()
        assertTrue(vm.current.isPlaying)
        assertEquals(0, vm.current.playing?.index)
        assertEquals(on(60), tonePlayer.sounding)
        assertEquals("C's key", 0, vm.current.litLetter)
        advanceTimeBy(421) // a beat is 500 ms, the last 80 of them silent
        assertEquals(3, tonePlayer.offCount)
        assertEquals(0, vm.current.playing?.index)
        advanceTimeBy(80)
        assertEquals(1, vm.current.playing?.index)
        assertEquals(on(67), tonePlayer.sounding)
        advanceTimeBy(920) // two beats
        assertEquals(4, tonePlayer.offCount)
        advanceTimeBy(80)
        assertNull(vm.current.playing?.index)
        assertFalse(vm.current.isPlaying)
        val play = logger.events("flute.play").single()
        assertEquals(2, play["notes"])
        assertEquals(120, play["bpm"])
        assertEquals(1, logger.events("flute.play_done").size)
    }

    @Test
    fun `playback follows the metronome's tempo when it changes`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.tap(60, quarter)
        metronome.update { MetronomeConfig(bpm = 60) }
        vm.togglePlayback()
        advanceTimeBy(919)
        assertEquals(on(60), tonePlayer.sounding)
        advanceTimeBy(2)
        assertNull(tonePlayer.sounding)
        assertEquals(QUARTER, vm.current.tune[0].length)
    }

    @Test
    fun `stop ends playback at once`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100)
        vm.togglePlayback()
        assertFalse(vm.current.isPlaying)
        assertNull(tonePlayer.sounding)
        assertEquals(1, logger.events("flute.stop").size)
        val notesOn = tonePlayer.notesOn.size
        advanceTimeBy(5000)
        assertEquals(notesOn, tonePlayer.notesOn.size)
    }

    @Test
    fun `a press during playback stops it and plays the key`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100)
        vm.onKeyPressed(2) // E, in the octave already chosen: the key itself stops the playback, not a pill before it
        assertFalse(vm.current.isPlaying)
        assertEquals(on(64), tonePlayer.sounding)
        assertEquals(3, vm.current.tune.size)
        assertEquals(2, vm.current.heldIndex)
    }

    @Test
    fun `erase during playback stops it first`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100)
        vm.eraseLast()
        assertFalse(vm.current.isPlaying)
        assertEquals(1, vm.current.tune.size)
    }

    @Test
    fun `play with a key held releases it first`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(60))
        clock.now += quarter
        vm.togglePlayback()
        assertEquals(QUARTER, vm.current.tune[0].length)
        assertNull(vm.current.held?.midi)
        assertEquals(0, vm.current.playing?.index)
    }

    @Test
    fun `play does nothing while the tune is empty`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.togglePlayback()
        assertFalse(vm.current.isPlaying)
        assertTrue(tonePlayer.notesOn.isEmpty())
    }

    @Test
    fun `leaving the tab silences the flute but keeps the tune`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(60))
        clock.now += 210
        vm.leaveTab()
        assertEquals(1, tonePlayer.offCount)
        assertNull(vm.current.held?.midi)
        assertEquals(listOf(note(60, EIGHTH)), vm.current.tune)
        assertEquals(1, tonePlayer.closeCount)
        assertEquals(vm.current.tune, storedTune())
        vm.enterTab()
        vm.togglePlayback()
        advanceTimeBy(100)
        vm.leaveTab()
        assertFalse(vm.current.isPlaying)
        assertNull(tonePlayer.sounding)
        assertEquals(2, tonePlayer.closeCount)
        assertEquals(1, vm.current.tune.size)
    }

    @Test
    fun `stop says why`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100)
        vm.togglePlayback()
        assertEquals("pill", logger.events("flute.stop").single()["reason"])
        vm.togglePlayback()
        advanceTimeBy(100)
        vm.onKeyPressed(2) // E, in the octave already chosen
        assertEquals("key", logger.events("flute.stop")[1]["reason"])
        vm.onKeyReleased(2)
        vm.togglePlayback()
        advanceTimeBy(100)
        vm.eraseLast()
        assertEquals("erase", logger.events("flute.stop")[2]["reason"])
    }

    @Test
    fun `leaving the tab mid-playback logs why it stopped`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100)
        vm.leaveTab()
        assertEquals("leave", logger.events("flute.stop").single()["reason"])
        assertTrue(logger.events("flute.play_done").isEmpty())
    }

    @Test
    fun `a release after leaving the tab is ignored`() {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(60))
        clock.now += 210
        vm.leaveTab()
        vm.onKeyReleased(0)
        assertEquals(1, tonePlayer.offCount)
        assertEquals(listOf(note(60, EIGHTH)), vm.current.tune)
        assertEquals(1, logger.events("flute.note").size)
    }

    @Test
    fun `a real press on an activated key is not released by the activation`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyActivated(vm.key(67))
        advanceTimeBy(100)
        vm.onKeyPressed(vm.key(67)) // a finger lands on the same key before the activation's beat is up
        advanceTimeBy(501)
        assertEquals(67, vm.current.held?.midi)
        assertEquals(0, tonePlayer.offCount)
        assertEquals(2, vm.current.tune.size)
    }

    @Test
    fun `activating a key sounds it for one beat and adds a quarter note`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyActivated(vm.key(67))
        assertEquals(on(67), tonePlayer.sounding)
        advanceTimeBy(ScoreWriter.TAP_MS - 1) // one beat of the writing pace
        assertEquals(0, tonePlayer.offCount)
        advanceTimeBy(2)
        assertEquals(1, tonePlayer.offCount)
        assertEquals(listOf(note(67, QUARTER)), vm.current.tune)
    }

    /** Holds the rest key for [heldMs] of fake time and lets go. */
    private fun FluteViewModel.rest(heldMs: Long) {
        onRestPressed()
        clock.now += heldMs
        onRestReleased()
    }

    @Test
    fun `the rest key adds a silent rest that grows like a note`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onRestPressed()
        assertEquals(listOf(rest(SIXTEENTH)), vm.current.tune)
        assertTrue(vm.current.held?.isRest == true)
        assertTrue(vm.current.restLit)
        assertEquals(0, vm.current.heldIndex)
        assertTrue(tonePlayer.notesOn.isEmpty())
        advanceTimeBy(growAt[2] + 1)
        runCurrent()
        assertEquals(listOf(rest(HALF)), vm.current.tune)
        clock.now += half
        vm.onRestReleased()
        assertEquals(listOf(rest(HALF)), vm.current.tune)
        assertFalse(vm.current.held?.isRest == true)
        assertEquals(vm.current.tune, storedTune())
        assertEquals(0, tonePlayer.offCount)
        val event = logger.events("flute.rest").single()
        assertEquals(half, event["heldMs"])
        assertEquals(HALF, event["length"])
        assertEquals(true, event["added"])
        assertTrue(logger.events("flute.note").isEmpty())
    }

    @Test
    fun `a rest takes over a held note and silences it`() {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        clock.now += quarter
        vm.onRestPressed()
        assertNull(tonePlayer.sounding)
        assertNull(vm.current.held?.midi)
        assertEquals(listOf(note(67, QUARTER), rest(SIXTEENTH)), vm.current.tune)
        vm.onKeyReleased(4) // the finger on the note lifts after the rest took over
        assertTrue(vm.current.held?.isRest == true)
        assertEquals(1, tonePlayer.offCount)
    }

    @Test
    fun `a note takes over a held rest`() {
        val vm = viewModel()
        vm.onRestPressed()
        clock.now += quarter
        vm.onKeyPressed(vm.key(60))
        assertEquals(on(60), tonePlayer.sounding)
        assertFalse(vm.current.held?.isRest == true)
        assertEquals(listOf(rest(QUARTER), note(60, SIXTEENTH)), vm.current.tune)
        vm.onRestReleased()
        assertEquals(60, vm.current.held?.midi)
        assertEquals(1, logger.events("flute.rest").size)
    }

    @Test
    fun `a breath is a mark with no sound, never twice in a row`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onBreath()
        assertEquals(listOf(note(60, QUARTER), Breath), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        vm.onBreath()
        assertEquals(2, vm.current.tune.size)
        assertEquals(listOf(true, false), logger.events("flute.breath").map { it["added"] })
        assertEquals(1, tonePlayer.notesOn.size)
    }

    @Test
    fun `a breath ends a held note`() {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(60))
        clock.now += quarter
        vm.onBreath()
        assertNull(tonePlayer.sounding)
        assertNull(vm.current.held?.midi)
        assertEquals(listOf(note(60, QUARTER), Breath), vm.current.tune)
    }

    @Test
    fun `play is silent through a rest and goes straight past a breath`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.rest(half)
        vm.onBreath()
        vm.tap(67, quarter)
        vm.togglePlayback()
        assertEquals(0, vm.current.playing?.index)
        advanceTimeBy(501)
        assertEquals(1, vm.current.playing?.index)
        assertNull(tonePlayer.sounding)
        assertTrue(vm.current.restLit)
        assertNull(vm.current.litLetter)
        assertEquals(1, vm.current.litIndex)
        advanceTimeBy(998) // a half rest: two whole beats of silence, no gap to take out
        assertEquals(1, vm.current.playing?.index)
        assertEquals(3, tonePlayer.notesOn.size) // the two taps, then c1 played back: nothing for the rest
        advanceTimeBy(2)
        assertEquals(3, vm.current.playing?.index) // the breath took no time
        assertEquals(on(67), tonePlayer.sounding)
        assertFalse(vm.current.restLit)
        advanceTimeBy(500)
        assertFalse(vm.current.isPlaying)
        val play = logger.events("flute.play").single()
        assertEquals(2, play["notes"])
        assertEquals(1, play["rests"])
    }

    @Test
    fun `erase removes rests and breaths and waits while the rest key is held`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.rest(quarter)
        vm.onBreath()
        vm.eraseLast()
        assertEquals(listOf(note(60, QUARTER), rest(QUARTER)), vm.current.tune)
        vm.onRestPressed() // after an erase: the silence is made longer, one silence (2026-11-26)
        vm.eraseLast()
        assertEquals("refused while the rest key is held", 2, vm.current.tune.size)
        clock.now += 60
        vm.onRestReleased()
        vm.eraseLast() // the silence goes whole
        assertEquals(listOf(note(60, QUARTER)), vm.current.tune)
    }

    @Test
    fun `activating the rest key adds a quarter rest`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onRestActivated()
        assertTrue(vm.current.held?.isRest == true)
        advanceTimeBy(ScoreWriter.TAP_MS + 1)
        assertFalse(vm.current.held?.isRest == true)
        assertEquals(listOf(rest(QUARTER)), vm.current.tune)
        assertTrue(tonePlayer.notesOn.isEmpty())
    }

    @Test
    fun `at the cap a rest or a breath is not added`() {
        storeTune(List(200) { note(60, QUARTER) })
        val vm = viewModel()
        vm.onRestPressed()
        assertTrue(vm.current.held?.isRest == true)
        assertNull(vm.current.heldIndex)
        vm.onRestReleased()
        vm.onBreath()
        assertEquals(200, vm.current.tune.size)
        assertEquals(note(60, QUARTER), vm.current.tune.last())
        assertEquals(false, logger.events("flute.rest").single()["added"])
        assertEquals(false, logger.events("flute.breath").single()["added"])
    }

    @Test
    fun `leaving the tab or pressing play ends a held rest`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onRestPressed()
        clock.now += quarter
        vm.leaveTab()
        assertFalse(vm.current.held?.isRest == true)
        assertEquals(listOf(rest(QUARTER)), vm.current.tune)
        assertEquals(0, tonePlayer.offCount)
        vm.enterTab()
        vm.onRestPressed()
        clock.now += quarter
        vm.togglePlayback()
        assertFalse(vm.current.held?.isRest == true)
        assertEquals("the rest key after leaving the tab makes the silence longer (2026-11-26)", listOf(rest(HALF)), vm.current.tune)
        assertTrue(vm.current.isPlaying)
    }

    @Test
    fun `in six eight an eighth note plays for one click, like the metronome`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 120, timeSignature = TimeSignature.SIX_EIGHT)
        val vm = viewModel()
        vm.tap(60, eighth) // an eighth at the writing pace
        vm.tap(62, quarter) // a quarter
        assertEquals(listOf(note(60, EIGHTH), note(62, QUARTER)), vm.current.tune)
        vm.togglePlayback()
        advanceTimeBy(501)
        assertEquals(1, vm.current.playing?.index) // the eighth lasted one click
        advanceTimeBy(1000)
        assertFalse(vm.current.isPlaying) // and the quarter two
        val play = logger.events("flute.play").single()
        assertEquals(120, play["bpm"])
        assertEquals("6/8", play["time"])
    }

    @Test
    fun `a screen reader's quarter note is held one beat of the writing pace in six eight too`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 120, timeSignature = TimeSignature.SIX_EIGHT)
        val vm = viewModel()
        vm.onKeyActivated(vm.key(67))
        advanceTimeBy(ScoreWriter.TAP_MS - 1)
        assertEquals(67, vm.current.held?.midi)
        advanceTimeBy(2)
        assertEquals(listOf(note(67, QUARTER)), vm.current.tune)
    }

    @Test
    fun `the knob hops on every beat of the playing tune and stops with it`() = runTest(dispatcher) {
        val vm = playingViewModel()
        assertEquals(1L, vm.current.beatPulse) // the first beat, with the first note
        advanceTimeBy(499)
        assertEquals(1L, vm.current.beatPulse)
        advanceTimeBy(1)
        runCurrent() // advanceTimeBy stops short of the tasks due at its end
        assertEquals(2L, vm.current.beatPulse) // 500 ms: a beat at 120
        advanceTimeBy(500)
        runCurrent()
        assertEquals(3L, vm.current.beatPulse)
        advanceTimeBy(5000) // the tune is 1500 ms long
        assertFalse(vm.current.isPlaying)
        val afterEnd = vm.current.beatPulse
        advanceTimeBy(5000)
        assertEquals(afterEnd, vm.current.beatPulse)
    }

    @Test
    fun `stop ends the hops too`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100)
        vm.togglePlayback()
        val stopped = vm.current.beatPulse
        advanceTimeBy(5000)
        assertEquals(stopped, vm.current.beatPulse)
    }

    @Test
    fun `in six eight the knob hops on every click`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 120, timeSignature = TimeSignature.SIX_EIGHT)
        val vm = viewModel()
        vm.tap(60, half) // a half note: four clicks
        vm.togglePlayback()
        assertEquals(1L, vm.current.beatPulse)
        advanceTimeBy(500) // one click is an eighth, 500 ms
        runCurrent()
        assertEquals(2L, vm.current.beatPulse)
        advanceTimeBy(500)
        runCurrent()
        assertEquals(3L, vm.current.beatPulse)
    }

    @Test
    fun `on a long note the animal goes on a beat with each click, from the note's head`() = runTest(dispatcher) {
        val vm = playingViewModel() // c1 a quarter, g1 a half note, 500 ms a click
        assertEquals(0, vm.current.playing?.index)
        assertEquals(0, vm.current.playing?.at?.sixteenths)
        advanceTimeBy(500)
        runCurrent()
        assertEquals(1, vm.current.playing?.index) // the half note begins on a click, over its head
        assertEquals(0, vm.current.playing?.at?.sixteenths)
        assertEquals(2L, vm.current.beatPulse)
        advanceTimeBy(500)
        runCurrent()
        assertEquals(1, vm.current.playing?.index) // its second beat: a hop to the next place, not the same one
        assertEquals(4, vm.current.playing?.at?.sixteenths)
        assertEquals(3L, vm.current.beatPulse)
        // The note still sounds past its last click and ends a short gap (80 ms) before the step does.
        assertEquals(on(67), tonePlayer.sounding)
        advanceTimeBy(419)
        runCurrent()
        assertEquals(on(67), tonePlayer.sounding)
        advanceTimeBy(1)
        runCurrent()
        assertNull(tonePlayer.sounding)
    }

    @Test
    fun `in six eight a quarter note is two clicks, two places`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 120, timeSignature = TimeSignature.SIX_EIGHT)
        val vm = viewModel()
        vm.tap(60, half) // a half note: four clicks of an eighth
        vm.togglePlayback()
        val places = mutableListOf(vm.current.playing?.at?.sixteenths)
        repeat(3) {
            advanceTimeBy(500)
            runCurrent()
            places += vm.current.playing?.at?.sixteenths
        }
        assertEquals(listOf(0, 2, 4, 6), places)
    }

    @Test
    fun `an eighth off the click moves the animal on without a hop`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.tap(60, eighth) // two eighths and a quarter at 120 bpm
        vm.tap(62, eighth)
        vm.tap(64, quarter)
        vm.togglePlayback()
        assertEquals(1L, vm.current.beatPulse)
        advanceTimeBy(250)
        runCurrent()
        assertEquals(1, vm.current.playing?.index)
        assertEquals(0, vm.current.playing?.at?.sixteenths)
        assertEquals(1L, vm.current.beatPulse) // half way through the beat: no click
        advanceTimeBy(250)
        runCurrent()
        assertEquals(2, vm.current.playing?.index)
        assertEquals(2L, vm.current.beatPulse)
    }

    @Test
    fun `Play's first hop waits for the first beat`() = runTest(dispatcher) {
        store.scores[0] = score(n(60, 2), n(62, 4), n(64, 4), pickup = Duration.EIGHTH) // at 100: an eighth is 300 ms
        val vm = viewModel()
        runCurrent()
        vm.togglePlayback()
        assertEquals(0, vm.current.playing?.index)
        assertEquals("the pickup's eighth stands off the beat: no hop", 0L, vm.current.beatPulse)
        advanceTimeBy(300)
        runCurrent()
        assertEquals(1, vm.current.playing?.index)
        assertEquals("the bar's first beat", 1L, vm.current.beatPulse)
    }

    @Test
    fun `opening the speed panel stops playback and says why`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100)
        vm.openSpeed()
        assertFalse(vm.current.isPlaying)
        assertNull(tonePlayer.sounding)
        assertEquals("speed", logger.events("flute.stop").single()["reason"])
        val open = logger.events("flute.speed_open").single()
        assertEquals(120, open["bpm"])
        assertEquals(TimeSignature.FOUR_FOUR.label, open["time"])
    }

    @Test
    fun `opening the speed panel ends a held key`() {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        clock.now += half
        vm.openSpeed()
        assertNull(vm.current.held?.midi)
        assertNull(tonePlayer.sounding)
        assertEquals(HALF, vm.current.tune.single().length)
    }

    @Test
    fun `the speed panel sets the metronome's tempo and beat, and the next note is still counted at the writing pace`() {
        val vm = viewModel()
        vm.setBpm(60)
        vm.setTimeSignature(TimeSignature.THREE_FOUR)
        assertEquals(MetronomeConfig(bpm = 60, timeSignature = TimeSignature.THREE_FOUR), metronome.config.value)
        assertEquals(metronome.config.value, settings.config)
        vm.tap(67, quarter) // a quarter at the writing pace; at 60 it would be an eighth
        assertEquals(QUARTER, vm.current.tune[0].length)
    }

    @Test
    fun `closing the speed panel logs the speed and beat chosen there`() {
        val vm = viewModel()
        vm.setBpm(90) // what the panel's ring and beat buttons do
        vm.setTimeSignature(TimeSignature.THREE_FOUR)
        vm.closeSpeed()
        val done = logger.events("flute.speed_done").single()
        assertEquals(90, done["bpm"])
        assertEquals("3/4", done["time"])
    }

    @Test
    fun `a key let go of and pressed again at once goes on with the same note`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        clock.now += 180
        advanceTimeBy(180)
        vm.onKeyReleased(4) // the touch screen reported the hold as over: a cancel or a bounce
        assertEquals(listOf(note(67, EIGHTH)), vm.current.tune)
        clock.now += 20
        advanceTimeBy(20)
        vm.onKeyPressed(vm.key(67)) // and the same finger as down again
        assertEquals(on(67), tonePlayer.sounding)
        assertEquals(67, vm.current.held?.midi)
        assertEquals(0, vm.current.heldIndex)
        assertEquals(listOf(note(67, EIGHTH)), vm.current.tune) // still the one note
        advanceTimeBy(growAt[1] - 200) // ¾ of a beat after the first press: the hold grows from where it was
        runCurrent()
        assertEquals(QUARTER, vm.current.tune[0].length)
        clock.now += half - 200 // a half note's hold all told
        advanceTimeBy(half - growAt[1])
        vm.onKeyReleased(4)
        assertEquals(listOf(note(67, HALF)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        assertEquals(2, tonePlayer.offCount)
        val rejoin = logger.events("flute.rejoin").single()
        assertEquals(67, rejoin["midi"])
        assertEquals(20L, rejoin["gapMs"])
        assertEquals(listOf(180L, half), logger.events("flute.note").map { it["heldMs"] })
    }

    @Test
    fun `a note gone on with shows the length its whole hold has made`() {
        val vm = viewModel()
        vm.tap(67, growAt[1] - 3) // a hair short of ¾ of a beat: an eighth
        clock.now += 10 // it passed ¾ of a beat during the gap
        vm.onKeyPressed(vm.key(67))
        assertEquals(listOf(note(67, QUARTER)), vm.current.tune)
    }

    @Test
    fun `pressed again after a pause, the same key is a new note`() {
        val vm = viewModel()
        vm.tap(67, 180)
        clock.now += ScoreWriter.HOLD_REJOIN_MS + 1
        vm.tap(67, 180)
        assertEquals(listOf(note(67, EIGHTH), note(67, EIGHTH)), vm.current.tune)
        assertTrue(logger.events("flute.rejoin").isEmpty())
    }

    @Test
    fun `a key let go of is not gone on with after another key, an erase or the rest`() {
        val vm = viewModel()
        vm.tap(67, 180)
        clock.now += 10
        vm.tap(69, 6)
        clock.now += 10
        vm.tap(67, 180) // a new g1 (an eighth), not the first one gone on with (a quarter by now)
        assertEquals(listOf(note(67, EIGHTH), note(69, SIXTEENTH), note(67, EIGHTH)), vm.current.tune)
        vm.eraseLast()
        clock.now += 10
        vm.tap(67, 180)
        assertEquals(listOf(note(67, EIGHTH), note(69, SIXTEENTH), note(67, EIGHTH)), vm.current.tune)
        clock.now += 10
        vm.onRestPressed() // the rest is not the note let go of
        assertEquals(4, vm.current.tune.size)
        assertTrue(logger.events("flute.rejoin").isEmpty())
    }

    @Test
    fun `the rest key let go of and pressed again at once goes on with the same rest`() {
        val vm = viewModel()
        vm.rest(180)
        clock.now += 10
        vm.onRestPressed()
        assertTrue(vm.current.held?.isRest == true)
        assertEquals(0, vm.current.heldIndex)
        assertEquals(listOf(rest(EIGHTH)), vm.current.tune)
        clock.now += half - 190 // a half rest's hold all told
        vm.onRestReleased()
        assertEquals(listOf(rest(HALF)), vm.current.tune)
        assertNull(logger.events("flute.rejoin").single()["midi"])
        assertTrue(tonePlayer.notesOn.isEmpty())
    }

    @Test
    fun `the rest key pressed again after a pause goes on with its rest from the length it has`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.rest(180) // an eighth rest, which goes on from an eighth's time, half a beat
        clock.now += 500 // far past HOLD_REJOIN_MS: a pause the child did not ask silence for
        advanceTimeBy(500)
        vm.onRestPressed()
        assertTrue(vm.current.held?.isRest == true)
        assertEquals(0, vm.current.heldIndex)
        assertEquals(listOf(rest(EIGHTH)), vm.current.tune) // still the one rest
        advanceTimeBy(growAt[1] - eighth + 1) // half a beat into the rest, it grows at ¾ of a beat
        runCurrent()
        assertEquals(listOf(rest(QUARTER)), vm.current.tune)
        clock.now += quarter - eighth // a quarter of rest all told
        advanceTimeBy(quarter - growAt[1] - 1)
        vm.onRestReleased()
        assertEquals(listOf(rest(QUARTER)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        val rejoin = logger.events("flute.rejoin").single()
        assertNull(rejoin["midi"])
        assertEquals(500L, rejoin["gapMs"])
        assertEquals(listOf(180L, quarter), logger.events("flute.rest").map { it["heldMs"] })
    }

    @Test
    fun `a whole rest pressed again stays one whole rest`() {
        val vm = viewModel()
        vm.rest(hold(WHOLE)) // four beats: as long as a rest gets
        clock.now += quarter
        vm.rest(quarter)
        assertEquals(listOf(rest(WHOLE)), vm.current.tune) // a second rest takes a note or a breath before it
        assertEquals(1, logger.events("flute.rejoin").size)
        vm.onBreath()
        clock.now += 60
        vm.rest(180)
        assertEquals(listOf(rest(WHOLE), Breath, rest(EIGHTH)), vm.current.tune)
    }

    @Test
    fun `a rest let go of is not gone on with after a note, a breath or an erase`() {
        val vm = viewModel()
        vm.rest(180)
        clock.now += 60
        vm.tap(60, 180)
        clock.now += 60
        vm.rest(180)
        assertEquals(listOf(rest(EIGHTH), note(60, EIGHTH), rest(EIGHTH)), vm.current.tune)
        clock.now += 60
        vm.onBreath()
        clock.now += 60
        vm.rest(180)
        val withBreath = listOf(rest(EIGHTH), note(60, EIGHTH), rest(EIGHTH), Breath, rest(EIGHTH))
        assertEquals(withBreath, vm.current.tune)
        vm.eraseLast()
        clock.now += 60
        vm.rest(180)
        assertEquals(withBreath, vm.current.tune)
        assertTrue(logger.events("flute.rejoin").isEmpty())
    }

    @Test
    fun `at the cap a note gone on with is still not added`() {
        storeTune(List(200) { note(60, QUARTER) })
        val vm = viewModel()
        vm.tap(67, 180)
        clock.now += 10
        vm.onKeyPressed(vm.key(67))
        assertEquals(on(67), tonePlayer.sounding)
        assertEquals(67, vm.current.held?.midi)
        assertNull(vm.current.heldIndex)
        clock.now += 414
        vm.onKeyReleased(4)
        assertEquals(200, vm.current.tune.size)
        assertEquals(listOf(false, false), logger.events("flute.note").map { it["added"] })
        assertEquals(1, logger.events("flute.rejoin").size)
    }

    // ---- Your turn: the flute listens ----

    // A quarter (`q`): at the default 120 a minute it lasts 500 ms and is long enough after 125, the three frames that lock it.

    /** A frame of a note at a real flute's level at the phone (the recorded sessions: 0.67 and over), clear of the tracker's floor. */


    /** Frames a quarter must sound at 120 a minute to be long enough: 125 ms. */
    private val quarterFrames = framesFor(125.0)

    private fun TestScope.emit(frame: PitchFrame) {
        engine.frames.tryEmit(frame)
        runCurrent()
    }

    /** The child sounds a note long enough for a quarter at 120 a minute (128 ms), and holds it still. */
    private fun TestScope.sound(midi: Int) {
        repeat(quarterFrames) { emit(pitched(midi)) }
    }

    /** One note the child plays: long enough for a quarter, then the gap that ends it. */
    private fun TestScope.play(midi: Int) {
        sound(midi)
        repeat(NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) }
    }

    /** A view model with [items] as its tune (c1 d1 e1 by default), listening. */
    private fun TestScope.listeningViewModel(vararg items: LineItem = arrayOf(q(60), q(62), q(64))): FluteViewModel {
        storeTune(items.toList())
        return viewModel().apply {
            startListening()
            runCurrent()
        }
    }

    @Test
    fun `your turn waits on the first note, walking a leading rest, and opens the microphone`() = runTest(dispatcher) {
        val vm = listeningViewModel(rest(QUARTER), q(60), q(62))
        assertTrue(vm.current.isListening)
        assertTrue(vm.current.isRunning)
        assertEquals(1, vm.current.listening?.index)
        assertEquals("the opening rest is ringed while the animal walks it, as in Play", 0, vm.current.litIndex)
        assertEquals(0, vm.current.animalIndex)
        assertTrue(vm.current.marks.isEmpty())
        assertEquals(1, engine.subscriptions)
        assertEquals(2, logger.events("flute.listen").single()["notes"])
        assertEquals(1L, vm.current.beatPulse)
    }

    @Test
    fun `the right note earns a star and the animal moves on, the octave too`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        val pulse = vm.current.beatPulse
        play(72)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), vm.current.marks)
        assertEquals(1, vm.current.listening?.index)
        assertEquals("no hop on the spot as the note began", pulse, vm.current.beatPulse)
        // The quarter's written 500 ms are over: the animal goes to the next note.
        repeat(framesFor(500.0) - quarterFrames - NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) }
        assertEquals(pulse + 1, vm.current.beatPulse)
        assertEquals(1, vm.current.animalIndex)
        val heard = logger.events("flute.heard").single()
        assertEquals(0, heard["index"])
        assertEquals(60, heard["expected"])
        assertEquals(72, heard["heard"])
        assertEquals("right", heard["verdict"])
        assertEquals("an octave over the written c", 1200.0, heard["cents"] as Double, 0.01)
        assertTrue("the stop's depth is logged, none after a gap", heard.fields.containsKey("stopDrop"))
    }

    @Test
    fun `a wrong note shows the note heard until the right note, which then earns a faint star`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        play(65)
        assertEquals(WrongNote(index = 0, midi = 65), vm.current.listening?.wrong)
        assertEquals(0, vm.current.listening?.index)
        assertTrue(vm.current.marks.isEmpty())
        assertEquals("wrong", logger.events("flute.heard").single()["verdict"])
        advanceTimeBy(10_000) // no timer takes it away: the child reads it at their own pace
        assertEquals(WrongNote(index = 0, midi = 65), vm.current.listening?.wrong)
        play(60)
        assertNull(vm.current.listening?.wrong)
        assertEquals(mapOf(0 to StepMark.RETRY), vm.current.marks)
        assertEquals(1, vm.current.listening?.index)
        assertEquals("retry", logger.events("flute.heard").last()["verdict"])
    }

    @Test
    fun `another wrong note replaces the note heard, the previous note heard again leaves it`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        play(60)
        play(65)
        assertEquals(WrongNote(index = 1, midi = 65), vm.current.listening?.wrong)
        play(67)
        assertEquals(WrongNote(index = 1, midi = 67), vm.current.listening?.wrong)
        play(60) // the step just judged, ignored
        assertEquals("ignored", logger.events("flute.heard").last()["verdict"])
        assertEquals(WrongNote(index = 1, midi = 67), vm.current.listening?.wrong)
        play(62)
        assertNull(vm.current.listening?.wrong)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.RETRY), vm.current.marks)
    }

    @Test
    fun `the previous note heard again is ignored, a written repeat counts only once started again`() = runTest(dispatcher) {
        val vm = listeningViewModel(q(60), q(60), q(62))
        sound(60)
        assertEquals(1, vm.current.listening?.index)
        // The note just counted pops up an octave without a gap: a step inside one note, not the repeat.
        repeat(ListenRules.LOCK_FRAMES) { emit(pitched(72)) }
        assertEquals(1, vm.current.listening?.index)
        assertEquals("ignored", logger.events("flute.heard").last()["verdict"])
        // Let go of and started again: the repeat, played.
        repeat(NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) }
        play(60)
        assertEquals(2, vm.current.listening?.index)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.FIRST_TRY), vm.current.marks)
    }

    @Test
    fun `a repeat the phone could not hear is forgiven when the next note comes, and said so`() = runTest(dispatcher) {
        val vm = listeningViewModel(q(60), q(60), q(62))
        play(60)
        play(62)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY, 1 to StepMark.RETRY, 2 to StepMark.FIRST_TRY), vm.current.marks)
        assertEquals(1, logger.events("flute.repeat_forgiven").single()["index"])
        assertEquals("right", logger.events("flute.heard").last()["verdict"])
    }

    @Test
    fun `the note heard now shows under the waited step and goes with the sound`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        assertNull(vm.current.listening?.heardNow)
        repeat(ListenRules.LOCK_FRAMES) { emit(pitched(65)) } // a wrong note, still sounding
        assertEquals(65, vm.current.listening?.heardNow)
        assertEquals(WrongNote(index = 0, midi = 65), vm.current.listening?.wrong)
        repeat(NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) }
        assertNull("silence: nothing is heard now", vm.current.listening?.heardNow)
        assertEquals("the wrong note stays to be read", WrongNote(index = 0, midi = 65), vm.current.listening?.wrong)
        sound(60) // the right note, counted, still sounding
        assertEquals(1, vm.current.listening?.index)
        assertNull("the tail of the note just counted is not what the next step hears", vm.current.listening?.heardNow)
    }

    @Test
    fun `the note heard now stays shown when it is the written repeat waited on`() = runTest(dispatcher) {
        val vm = listeningViewModel(q(60), q(60))
        sound(60)
        assertEquals(1, vm.current.listening?.index)
        assertEquals(60, vm.current.listening?.heardNow)
    }

    @Test
    fun `holding the note on instead of starting it again asks to stop and play it again`() = runTest(dispatcher) {
        val vm = listeningViewModel(q(60), q(60))
        sound(60)
        assertEquals(TunerAdvice.NONE, vm.current.advice)
        // Counted from the end of the first note's written length. By then the note held on is too long (since 2026-11-16),
        // which its line says until the repeat's line, which stands before it, and again once the child stops.
        while (vm.current.listening?.walk != null) emit(pitched(60))
        repeat(ListenRun.REPEAT_ADVICE_FRAMES - 1) { emit(pitched(60)) }
        assertEquals(TunerAdvice.TOO_LONG, vm.current.advice)
        emit(pitched(60))
        assertEquals(TunerAdvice.PLAY_AGAIN, vm.current.advice)
        assertEquals(1, vm.current.listening?.index)
        repeat(NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) }
        assertEquals(TunerAdvice.TOO_LONG, vm.current.advice)
        play(60) // started again: the repeat
        assertFalse(vm.current.isListening)
    }

    @Test
    fun `the last note ends listening once its sound ends, and keeps the stars`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        play(60)
        play(62)
        sound(64) // the last note, counted, still sounding
        assertEquals(3, vm.current.marks.size)
        assertTrue("the run goes on while the last note sounds", vm.current.isListening)
        assertTrue(vm.current.listening?.finishing == true)
        assertEquals("the animal stays over the last note", 2, vm.current.animalIndex)
        assertNull("but nothing is waited on", vm.current.litIndex)
        val done = logger.events("flute.listen_done").single()
        assertEquals(3, done["stars"])
        assertEquals(0, done["retries"])
        assertEquals(0, done["tongued"])
        repeat(NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) }
        assertFalse(vm.current.isListening)
        assertFalse(vm.current.isRunning)
        assertFalse(vm.current.listening?.finishing == true)
        assertNull(vm.current.listening?.index)
        assertEquals(3, vm.current.marks.size)
        assertTrue(logger.events("flute.listen_stop").isEmpty())
        val after = vm.current
        play(60) // the microphone is closed: nothing changes
        assertEquals(after, vm.current)
    }

    @Test
    fun `a rest that ends the tune keeps listening until it is walked, then the run ends`() = runTest(dispatcher) {
        // At 120 a minute the last quarter's written time ends at 500 ms and the quarter rest at 1000.
        val vm = listeningViewModel(q(60), rest(QUARTER))
        play(60) // earned at once, then its sound ends: without the rest the run would end here
        assertTrue(vm.current.isListening)
        repeat(framesFor(900.0) - quarterFrames - NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) }
        assertTrue("the rest is still walked", vm.current.isListening)
        assertEquals(1, vm.current.litIndex)
        repeat(framesFor(1100.0) - framesFor(900.0)) { emit(silent) }
        assertFalse(vm.current.isListening)
        assertEquals(1, logger.events("flute.listen_done").size)
        assertTrue(logger.events("flute.listen_stop").isEmpty())
    }

    @Test
    fun `the last note ends listening by itself when the child plays on`() = runTest(dispatcher) {
        val vm = listeningViewModel(q(60))
        sound(60)
        assertTrue(vm.current.listening?.finishing == true)
        repeat(ListenRun.FINISH_FRAMES - 1) { emit(pitched(60)) }
        assertTrue(vm.current.isListening)
        emit(pitched(60))
        assertFalse(vm.current.isListening)
        assertFalse(vm.current.listening?.finishing == true)
    }

    @Test
    fun `stop while the last note sounds ends the run at once`() = runTest(dispatcher) {
        val vm = listeningViewModel(q(60))
        sound(60)
        assertTrue(vm.current.listening?.finishing == true)
        vm.stopRun()
        assertFalse(vm.current.isListening)
        assertFalse(vm.current.listening?.finishing == true)
        assertEquals("pill", logger.events("flute.listen_stop").single()["reason"])
    }

    @Test
    fun `stop, erase, the speed knob and leaving the tab end listening and say why`() = runTest(dispatcher) {
        fun ended(by: FluteViewModel.() -> Unit): Pair<FluteUiState, Any?> {
            logger.events.clear()
            val vm = listeningViewModel()
            play(60)
            vm.by()
            runCurrent()
            return vm.current to logger.events("flute.listen_stop").single()["reason"]
        }
        val (stopped, pill) = ended { stopRun() }
        assertEquals("pill", pill)
        assertFalse(stopped.isListening)
        assertNull(stopped.listening)
        assertNull(stopped.listening?.wrong)
        assertEquals(1, stopped.marks.size)
        val (erased, erase) = ended { eraseLast() }
        assertEquals("erase", erase)
        assertEquals(2, erased.tune.size)
        assertTrue(erased.marks.isEmpty())
        val (speed, knob) = ended { openSpeed() }
        assertEquals("speed", knob)
        assertFalse(speed.isListening)
        val (left, leave) = ended { leaveTab() }
        assertEquals("leave", leave)
        assertFalse(left.isListening)
        assertEquals(1, left.marks.size)
    }

    @Test
    fun `any write to the tune clears the marks`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        play(60)
        vm.stopRun()
        assertEquals(1, vm.current.marks.size)
        vm.onKeyPressed(vm.key(67))
        assertTrue(vm.current.marks.isEmpty())
        vm.onKeyReleased(4)
        val finished = listeningViewModel()
        play(60)
        play(62)
        play(64)
        assertEquals(3, finished.current.marks.size)
        finished.eraseLast()
        assertTrue(finished.current.marks.isEmpty())
    }

    @Test
    fun `play is refused while listening and your turn is refused while playing or without a note`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        vm.togglePlayback()
        assertFalse(vm.current.isPlaying)
        assertTrue(vm.current.isListening)
        vm.stopRun()
        val playing = playingViewModel()
        playing.startListening()
        runCurrent()
        assertFalse(playing.current.isListening)
        playing.togglePlayback()
        storeTune(listOf(rest(QUARTER)))
        val subscriptions = engine.subscriptions
        val rests = viewModel()
        rests.startListening()
        runCurrent()
        assertFalse(rests.current.isListening)
        assertEquals(subscriptions, engine.subscriptions)
    }

    @Test
    fun `unclear sound is reported and cleared`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        repeat(HearingTracker.UNCLEAR_FRAMES) { emit(PitchFrame(null, 0.0, level = 0.3f)) }
        assertEquals(Hearing.QUIET_UNCLEAR, vm.current.listening?.hearing)
        assertEquals(Hearing.QUIET_UNCLEAR, logger.events("flute.hearing").last()["hearing"])
        repeat(HearingTracker.UNCLEAR_FRAMES) { emit(PitchFrame(null, 0.0, level = 0.6f)) }
        assertEquals(Hearing.LOUD_UNCLEAR, vm.current.listening?.hearing)
        vm.stopRun()
        assertNull(vm.current.listening)
    }

    @Test
    fun `a microphone failure ends listening cleanly`() = runTest(dispatcher) {
        engine.flowOverride = flow { throw IllegalStateException("Microphone is busy") }
        storeTune(listOf(q(60)))
        val vm = viewModel()
        vm.startListening()
        runCurrent()
        assertFalse(vm.current.isListening)
        assertFalse(vm.current.isRunning)
        assertEquals("Microphone is busy", logger.events("flute.listen_error").single()["message"])
    }

    @Test
    fun `a summary line is logged every SUMMARY_FRAMES frames`() = runTest(dispatcher) {
        listeningViewModel()
        repeat(ListenRules.SUMMARY_FRAMES) { emit(silent) }
        val summary = logger.events("flute.listen_summary").single()
        assertEquals(ListenRules.SUMMARY_FRAMES, summary["silent"])
        assertEquals(60, summary["expected"])
        assertEquals(ListenRules.MIN_PROBABILITY, summary["gate"])
    }

    @Test
    fun `the microphone result starts listening or marks the denial`() = runTest(dispatcher) {
        storeTune(listOf(q(60)))
        val vm = viewModel()
        vm.onMicResult(false)
        assertTrue(vm.current.micDenied)
        assertEquals(false, logger.events("flute.mic").single()["granted"])
        vm.dismissMic()
        assertFalse(vm.current.micDenied)
        vm.onMicResult(true)
        runCurrent()
        assertTrue(vm.current.isListening)
        assertFalse(vm.current.micDenied)
    }

    @Test
    fun `settings are offered only when the phone will not ask again`() = runTest(dispatcher) {
        storeTune(listOf(q(60)))
        val vm = viewModel()
        vm.onMicResult(granted = false, canAskAgain = true)
        assertTrue(vm.current.micDenied)
        assertFalse("the phone will ask again, so Yes is enough", vm.current.micBlocked)
        vm.onMicResult(granted = false, canAskAgain = false)
        assertTrue("the phone will not ask again: only Settings is left", vm.current.micBlocked)
        vm.onMicResult(granted = true, canAskAgain = true)
        runCurrent()
        assertFalse(vm.current.micBlocked)
    }

    // ---- The songbook: opening the shelf and switching books ----

    @Test
    fun `creation fills the open book and the books of the state from the shelf`() {
        store.scores[2] = score(listOf(note(64, HALF)), time = TimeSignature.TWO_FOUR, tempo = 90)
        settings.openBook = 2
        val vm = viewModel()
        assertEquals(2, vm.current.openBook)
        // The open book was written again in the metronome's 4/4 and saved: the shelf shows it so.
        assertEquals(store.scores.map { it.time to it.line.items }, vm.current.shelf.map { it.score.time to it.score.line.items })
    }

    @Test
    fun `opening another book shows its tune and gives the metronome its speed and beat`() {
        store.scores[1] = score(listOf(note(62, HALF)), time = TimeSignature.THREE_FOUR, tempo = 70)
        val vm = viewModel()
        vm.openBook(1)
        assertEquals(MetronomeConfig(bpm = 70, timeSignature = TimeSignature.THREE_FOUR), metronome.config.value)
        assertEquals("stored too, for the next start", metronome.config.value, settings.config)
        assertEquals(listOf(note(62, HALF)), vm.current.tune)
        assertEquals(1, vm.current.openBook)
        assertEquals(1, settings.openBook)
    }

    @Test
    fun `the book left keeps the metronome's speed and beat as they are now`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        metronome.update { MetronomeConfig(bpm = 150, timeSignature = TimeSignature.TWO_FOUR) } // changed on the metronome tab
        vm.openBook(3)
        assertEquals(score(listOf(note(60, QUARTER)), time = TimeSignature.TWO_FOUR, tempo = 150), store.scores[0])
        assertEquals(Book(store.scores[0]), vm.current.books[0])
    }

    @Test
    fun `opening an empty book leaves the metronome alone and shows an empty staff`() {
        settings.config = MetronomeConfig(timeSignature = TimeSignature.SIX_EIGHT)
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.openBook(5)
        assertTrue(vm.current.isEmpty)
        assertEquals(5, vm.current.openBook)
        assertEquals(5, settings.openBook)
        assertEquals(MetronomeConfig(timeSignature = TimeSignature.SIX_EIGHT), metronome.config.value)
        assertEquals(MetronomeConfig(timeSignature = TimeSignature.SIX_EIGHT), settings.config)
    }

    @Test
    fun `opening a book brings its bpm onto the ring`() {
        store.scores[1] = score(listOf(note(60, QUARTER)), tempo = 30)
        viewModel().openBook(1)
        assertEquals(40, metronome.config.value.bpm)
        store.scores[2] = score(listOf(note(60, QUARTER)), tempo = 260)
        viewModel().openBook(2)
        assertEquals(200, metronome.config.value.bpm)
    }

    @Test
    fun `tapping the open book changes nothing and says so`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        val before = vm.current
        vm.openBook(0)
        assertEquals(before, vm.current)
        assertEquals(MetronomeConfig(), metronome.config.value)
        assertEquals(listOf(note(60, QUARTER)), vm.current.tune)
        assertEquals(0, logger.events("flute.shelf_close").single()["book"])
        assertTrue(logger.events("flute.book_open").isEmpty())
    }

    @Test
    fun `an index off the shelf changes nothing`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        val before = vm.current
        vm.openBook(-1)
        vm.openBook(6)
        assertEquals(before, vm.current)
        assertEquals(MetronomeConfig(), metronome.config.value)
        assertEquals(0, settings.openBook)
        assertTrue(logger.events("flute.book_open").isEmpty())
        assertTrue(logger.events("flute.shelf_close").isEmpty())
    }

    @Test
    fun `a book opened shows its tune`() {
        store.scores[1] = score(listOf(note(60, HALF), note(84, WHOLE)), tempo = 120)
        val vm = viewModel()
        vm.openBook(1)
        assertEquals(listOf(note(60, HALF), note(84, WHOLE)), vm.current.tune)
    }

    @Test
    fun `a switch logs where from, where to and what the metronome was set to`() {
        store.scores[1] = score(listOf(note(62, HALF), rest(QUARTER), note(64, QUARTER)), time = TimeSignature.THREE_FOUR, tempo = 70)
        val vm = viewModel()
        vm.openBook(1)
        val opened = logger.events("flute.book_open").single()
        assertEquals(0, opened["from"])
        assertEquals(1, opened["to"])
        assertEquals(3, opened["notes"])
        assertEquals(70, opened["bpm"])
        assertEquals("3/4", opened["time"])
        vm.openBook(5)
        val empty = logger.events("flute.book_open").last()
        assertEquals(1, empty["from"])
        assertEquals(5, empty["to"])
        assertEquals(0, empty["notes"])
        assertNull(empty["bpm"])
        assertNull(empty["time"])
    }

    @Test
    fun `switching back restores the first tune`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.openBook(1)
        vm.tap(67, half)
        vm.openBook(0)
        assertEquals(listOf(note(60, QUARTER)), vm.current.tune)
        assertEquals(0, vm.current.openBook)
        assertEquals(listOf(note(67, HALF)), store.scores[1].line.items)
        assertEquals(listOf(note(67, HALF)), vm.current.books[1].score.line.items)
    }

    @Test
    fun `opening the shelf stops playback and listening and says why`() = runTest(dispatcher) {
        val playing = playingViewModel()
        advanceTimeBy(100)
        playing.openShelf()
        assertFalse(playing.current.isPlaying)
        assertNull(tonePlayer.sounding)
        assertEquals("book", logger.events("flute.stop").single()["reason"])
        assertEquals(0, logger.events("flute.shelf_open").single()["book"])
        logger.events.clear()
        val listening = listeningViewModel()
        play(60)
        listening.openShelf()
        runCurrent()
        assertFalse(listening.current.isListening)
        assertEquals("book", logger.events("flute.listen_stop").single()["reason"])
        assertEquals(0, logger.events("flute.shelf_open").single()["book"])
    }

    @Test
    fun `opening the shelf ends a held key and keeps its note in the book left`() {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(60))
        clock.now += quarter
        vm.openShelf()
        assertNull(vm.current.held)
        assertNull(tonePlayer.sounding)
        vm.openBook(1)
        assertEquals(listOf(note(60, QUARTER)), store.scores[0].line.items)
        assertTrue(vm.current.isEmpty)
    }

    @Test
    fun `a switch clears the marks of the last Your turn`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        play(60)
        vm.stopRun()
        assertEquals(1, vm.current.marks.size)
        vm.openBook(1)
        assertTrue(vm.current.marks.isEmpty())
        assertNull(vm.current.listening?.wrong)
    }

    @Test
    fun `a switch while listening ends it with the reason book`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        play(60)
        vm.openBook(1)
        runCurrent()
        assertFalse(vm.current.isListening)
        assertTrue(vm.current.marks.isEmpty())
        assertEquals("book", logger.events("flute.listen_stop").single()["reason"])
    }

    @Test
    fun `wiping a tune to nothing leaves its book empty and open`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.eraseLast()
        assertTrue(store.scores[0].isEmpty)
        assertEquals(0, vm.current.openBook)
        assertTrue(vm.current.isEmpty)
    }

    // ---- Sessions: what a debug build records of a run (ui/flute/CLAUDE.md) ----

    @Test
    fun `listening starts the recorder with the tune, the pulse and the floor before the microphone and the log line`() = runTest(dispatcher) {
        var subscriptionsAtStart = -1
        var listenLinesAtStart = -1
        recorder.onStart = {
            subscriptionsAtStart = engine.subscriptions
            listenLinesAtStart = logger.events("flute.listen").size
        }
        val vm = listeningViewModel(q(60), rest(QUARTER), q(62))
        val start = recorder.started.single()
        assertEquals(listOf(q(60), rest(QUARTER), q(62)), start.tune)
        val config = settings.loadMetronomeConfig()
        assertEquals(Pulse(config.bpm, config.timeSignature), start.pulse)
        assertNull("the room has not been heard yet", start.floor)
        assertEquals("the first hop must be in the audio", 0, subscriptionsAtStart)
        assertEquals("the flute.listen line must be in the session", 0, listenLinesAtStart)
        play(60)
        emit(silent) // silence with nothing sounding teaches the tracker the room's floor
        vm.stopRun()
        vm.startListening()
        runCurrent()
        assertEquals("the next run starts with the floor the last one left", 0f, recorder.started[1].floor)
    }

    @Test
    fun `Your turn runs under the tune's place in its bar`() = runTest(dispatcher) {
        store.scores[0] = score(n(60, 2), n(62, 4), n(64, 4), pickup = Duration.EIGHTH)
        val vm = viewModel()
        vm.startListening()
        runCurrent()
        assertEquals(Duration(14), recorder.started.single().startAt)
    }

    @Test
    fun `every processed frame reaches the recorder with what the phone did`() = runTest(dispatcher) {
        metronome.update { MetronomeConfig(bpm = 60) } // a quarter is long enough at 250 ms, after its onset
        listeningViewModel(q(71), rest(QUARTER), q(72))
        repeat(ListenRules.LOCK_FRAMES) { emit(pitched(71)) }
        assertEquals(listOf(FrameDecision.UNSTEADY, FrameDecision.UNSTEADY, FrameDecision.SHOWN), recorder.frames.map { it.decision })
        val locked = recorder.frames.last()
        assertEquals(pitched(71), locked.frame)
        assertEquals(71, locked.sounding)
        assertEquals(NoteOnsetTracker.Onset(71, fresh = true), locked.onset)
        assertEquals(Verdict.RIGHT, locked.verdict)
        assertEquals("the index waited on before the judgement", 0, locked.waited)
        assertEquals(71, locked.expected)
        assertFalse(locked.finishing)
        assertEquals(Hearing.CLEAR, locked.hearing)
        assertNull(locked.floor)
        assertEquals("heard, and walking: not yet long enough", Walk(0, Duration(0), Walk.Phase.SOUNDING), locked.walk)
        repeat(framesFor(250.0) - ListenRules.LOCK_FRAMES) { emit(pitched(71)) } // long enough: earned
        assertEquals(Walk(0, Duration(0), Walk.Phase.DONE), recorder.frames.last().walk)
        emit(pitched(71))
        val tail = recorder.frames.last()
        assertEquals("the rest is skipped", 2, tail.waited)
        assertEquals(72, tail.expected)
        assertNull(tail.verdict)
        assertNull(tail.onset)
        assertNull("the counted note's tail is not shown while another is waited on", tail.heardNow)
        assertEquals(TunerAdvice.NONE, tail.advice)
        assertFalse(tail.repeatHeld)
    }

    @Test
    fun `the recorder ends with the marks when the run is done or stopped, after the last frame`() = runTest(dispatcher) {
        val done = listeningViewModel(q(60))
        play(60)
        assertFalse(done.current.isListening)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), recorder.ended.single())
        assertEquals("the frame that ended the run is in", quarterFrames + NoteOnsetTracker.ONSET_GAP_FRAMES, recorder.frames.size)
        val stopped = listeningViewModel(q(60), q(62))
        play(60)
        stopped.stopRun()
        assertEquals(listOf(mapOf(0 to StepMark.FIRST_TRY), mapOf(0 to StepMark.FIRST_TRY)), recorder.ended)
    }

    @Test
    fun `the stop reason and the last summary are logged before the run ends, so the session has them`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        play(60)
        var stopLinesAtEnd = -1
        var summaryLinesAtEnd = -1
        recorder.onEnd = {
            stopLinesAtEnd = logger.events("flute.listen_stop").size
            summaryLinesAtEnd = logger.events("flute.listen_summary").size
        }
        vm.stopRun()
        assertEquals(1, stopLinesAtEnd)
        assertEquals(1, summaryLinesAtEnd)
    }

    // ---- Each note held for its length (2026-11-11) ----

    @Test
    fun `your turn walks a note on the clicks and earns it when long enough`() = runTest(dispatcher) {
        // At the default 120 a minute a half note lasts 1000 ms, its second beat clicks at 500 and it is earned at 625.
        val vm = listeningViewModel(note(60, HALF), q(62))
        val start = vm.current.beatPulse
        repeat(ListenRules.LOCK_FRAMES) { emit(pitched(60)) } // three frames, 128 ms: the phone is sure on the third
        assertEquals("no hop on the spot as the note began", start, vm.current.beatPulse)
        assertEquals(0, vm.current.animalAt.sixteenths)
        repeat(framesFor(500.0) - 1 - ListenRules.LOCK_FRAMES) { emit(pitched(60)) } // just under 500 ms
        assertEquals(start, vm.current.beatPulse)
        emit(pitched(60)) // past 500 ms: the click of its second beat
        assertEquals(start + 1, vm.current.beatPulse)
        assertEquals(4, vm.current.animalAt.sixteenths)
        assertTrue(vm.current.marks.isEmpty())
        repeat(framesFor(625.0) - 1 - framesFor(500.0)) { emit(pitched(60)) } // just under 625 ms
        assertTrue(vm.current.marks.isEmpty())
        emit(pitched(60)) // past 625 ms: long enough
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), vm.current.marks)
        val held = logger.events("flute.held").single()
        assertEquals(0, held["index"])
        assertTrue("$held", (held["heldMs"] as Long) >= 625)
        assertEquals(start + 1, vm.current.beatPulse)
        assertTrue(logger.events("flute.short").isEmpty())
    }

    @Test
    fun `a note let go too early logs flute short, shows its hourglass and the run goes on`() = runTest(dispatcher) {
        val vm = listeningViewModel(note(60, HALF), q(62))
        play(60)
        val short = logger.events("flute.short").single()
        assertEquals(0, short["index"])
        assertEquals(625L, short["needMs"])
        assertEquals(false, short["faded"])
        assertTrue("$short", (short["heldMs"] as Long) < 625)
        assertEquals(mapOf(0 to StepMark.SHORT), vm.current.marks)
        assertEquals("the run is on the next note", 1, vm.current.listening?.index)
        assertEquals(TunerAdvice.HOLD_LONGER, vm.current.advice)
        assertEquals("the animal stands where it got to", 0, vm.current.animalIndex)
        assertNull(vm.current.fingeringMidi)
    }

    @Test
    fun `the run hears the tempo the knob had when it started`() = runTest(dispatcher) {
        metronome.update { MetronomeConfig(bpm = 60) } // a half note lasts 2000 ms and is long enough at 1250
        val vm = listeningViewModel(note(60, HALF), q(62))
        repeat(framesFor(625.0)) { emit(pitched(60)) } // enough at 120 a minute, not at 60
        assertTrue(vm.current.marks.isEmpty())
        repeat(framesFor(1250.0) - framesFor(625.0)) { emit(pitched(60)) } // enough at 60
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), vm.current.marks)
    }

    // ---- Feedback, not stars (2026-11-14) ----

    @Test
    fun `a note blown high earns the down arrow and its reading is logged`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        repeat(quarterFrames) { emit(pitched(60, cents = 60.0)) }
        assertEquals(mapOf(0 to StepMark.HIGH), vm.current.marks)
        val held = logger.events("flute.held").single()
        assertEquals("high", held["mark"])
        assertEquals(60.0, held["cents"] as Double, 1.0)
    }

    @Test
    fun `a note let go too early logs its hourglass`() = runTest(dispatcher) {
        listeningViewModel(note(60, HALF), q(62))
        play(60)
        assertEquals("short", logger.events("flute.short").single()["mark"])
    }

    @Test
    fun `a finished run at another animal's speed keeps its screen until the pill`() = runTest(dispatcher) {
        val vm = listeningViewModel(*Array<LineItem>(8) { q(if (it % 2 == 0) 60 else 62) })
        repeat(8) { n ->
            play(if (n % 2 == 0) 60 else 62)
            repeat(22 - quarterFrames - NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) } // a note every 22 frames: 64 a minute
        }
        assertTrue("the screen stays", vm.current.isListening)
        assertEquals(Pace(bpm = 64, pairs = 7, knobBpm = 120, speaks = true), vm.current.pace)
        assertNull(vm.current.litIndex)
        val done = logger.events("flute.listen_done").single()
        assertEquals(64, done["bpm"])
        assertEquals(7, done["pairs"])
        assertEquals(120, done["knob"])
        assertEquals(true, done["speed"])
        assertEquals(8, done["stars"])
        assertEquals("the run itself is over: the recorder ended once", 1, recorder.ended.size)
        assertEquals("the microphone is closed", 0, engine.frames.subscriptionCount.value)
        val held = vm.current
        play(60) // nothing reaches a run: nothing changes
        assertEquals(held, vm.current)
        vm.stopRun()
        assertFalse(vm.current.isListening)
        assertEquals(8, vm.current.marks.size)
        assertEquals(true, logger.events("flute.listen_stop").single()["over"])
        assertEquals("closing the screen ends nothing twice", 1, recorder.ended.size)
        vm.startListening()
        runCurrent()
        assertTrue(vm.current.isListening)
        assertTrue(vm.current.marks.isEmpty())
        assertNull(vm.current.pace)
        assertEquals(2, engine.subscriptions)
    }

    @Test
    fun `a finished run at the knob's own speed closes by itself as before`() = runTest(dispatcher) {
        val vm = listeningViewModel(*Array<LineItem>(8) { q(if (it % 2 == 0) 60 else 62) })
        repeat(8) { n ->
            play(if (n % 2 == 0) 60 else 62)
            repeat(12 - quarterFrames - NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) } // 12 frames a note: 117 a minute, the rabbit
        }
        assertFalse(vm.current.isListening)
        assertEquals(false, logger.events("flute.listen_done").single()["speed"])
    }

    @Test
    fun `leaving the tab closes an ended run's screen`() = runTest(dispatcher) {
        val vm = listeningViewModel(*Array<LineItem>(8) { q(if (it % 2 == 0) 60 else 62) })
        repeat(8) { n ->
            play(if (n % 2 == 0) 60 else 62)
            repeat(22 - quarterFrames - NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) }
        }
        assertTrue(vm.current.isListening)
        vm.leaveTab()
        assertFalse(vm.current.isListening)
        val stop = logger.events("flute.listen_stop").single()
        assertEquals("leave", stop["reason"])
        assertEquals(true, stop["over"])
        assertEquals(1, recorder.ended.size)
    }

    // A note held too long (2026-11-16): its mark changes while its sound goes on.

    @Test
    fun `a mark that changes reaches the screen and the log`() = runTest(dispatcher) {
        val vm = listeningViewModel(q(60), q(62))
        repeat(framesFor(1200.0)) { emit(pitched(60)) } // a quarter at 120 lasts 500 ms, and the room past it is 375
        assertEquals(StepMark.LONG, vm.current.marks[0])
        val changed = logger.events("flute.changed").single()
        assertEquals(0, changed["index"])
        assertEquals("long", changed["mark"])
        repeat(NoteOnsetTracker.ONSET_GAP_FRAMES) { emit(silent) }
        play(62)
        assertEquals(1, logger.events("flute.listen_done").single()["long"])
    }

    // ---- The join key (2026-11-16): ⌒ joins the next note to the last one ----

    @Test
    fun `the join key joins the next note and is logged`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onJoin()
        assertTrue(vm.current.joinWaiting)
        assertEquals(true, logger.events("flute.join").single()["waiting"])
        vm.tap(62, quarter)
        assertTrue((vm.current.tune[1] as Sounding).slurred)
        assertTrue("saved joined", (storedTune()[1] as Sounding).slurred)
        assertFalse(vm.current.joinWaiting)
        assertEquals(listOf(false, true), logger.events("flute.note").map { it["joined"] })
    }

    @Test
    fun `a second tap of the join key cancels it, and with nothing to join from it does nothing`() {
        val vm = viewModel()
        vm.onJoin()
        assertFalse(vm.current.canJoin)
        assertFalse(vm.current.joinWaiting)
        vm.tap(60, quarter)
        assertTrue(vm.current.canJoin)
        vm.onJoin()
        vm.onJoin()
        assertFalse(vm.current.joinWaiting)
        assertEquals(listOf(false, true, false), logger.events("flute.join").map { it["waiting"] })
    }

    @Test
    fun `the rest key and the breath cancel a waiting join`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onJoin()
        vm.onRestPressed()
        clock.now += quarter
        vm.onRestReleased()
        assertFalse(vm.current.joinWaiting)
        vm.tap(62, quarter)
        vm.onJoin()
        vm.onBreath()
        assertFalse(vm.current.joinWaiting)
        assertEquals(listOf("rest", "breath"), logger.events("flute.join_cancel").map { it["reason"] })
    }

    @Test
    fun `erase while a join waits only cancels it`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onJoin()
        vm.eraseLast()
        assertEquals(1, vm.current.tune.size)
        assertFalse(vm.current.joinWaiting)
        assertEquals("erase", logger.events("flute.join_cancel").single()["reason"])
        assertTrue(logger.events("flute.erase").isEmpty())
        vm.eraseLast()
        assertTrue(vm.current.tune.isEmpty())
    }

    @Test
    fun `a waiting join is cancelled by play, listening, a book, the speed panel and leaving the tab`() = runTest(dispatcher) {
        val vm = viewModel()
        val actions = listOf<Pair<String, FluteViewModel.() -> Unit>>(
            "play" to { togglePlayback() },
            "listen" to { startListening() },
            "book" to { openShelf() },
            "speed" to { openSpeed() },
            "leave" to { leaveTab() },
        )
        for ((reason, act) in actions) {
            vm.tap(60, quarter)
            vm.onJoin()
            assertTrue(reason, vm.current.joinWaiting)
            vm.act()
            assertFalse(reason, vm.current.joinWaiting)
            assertEquals(reason, logger.events("flute.join_cancel").last()["reason"])
            vm.closeSpeed()
            vm.enterTab()
        }
        assertTrue("no join was ever saved", storedTune().none { it is Sounding && it.slurred })
    }

    @Test
    fun `a join tapped while a key is held keeps the held note sounding`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(60))
        vm.onJoin()
        assertEquals(0, tonePlayer.offCount)
        advanceTimeBy(half) // the held note grows to a half note
        clock.now += half
        assertEquals(HALF, vm.current.tune[0].length)
        vm.onKeyPressed(vm.key(62))
        assertEquals(HALF, vm.current.tune[0].length)
        assertTrue((vm.current.tune[1] as Sounding).slurred)
    }

    @Test
    fun `play glides into a joined note and holds a tie`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onJoin()
        vm.tap(62, quarter)
        vm.onJoin()
        vm.tap(62, quarter)
        tonePlayer.notesOn.clear()
        val offs = tonePlayer.offCount
        vm.togglePlayback()
        advanceTimeBy(1400) // three quarters of 500 ms; the last one ends 80 ms before 1500
        assertEquals(listOf(on(60)), tonePlayer.notesOn)
        assertEquals(listOf(on(62)), tonePlayer.glides)
        assertEquals("no gap before a joined note", offs, tonePlayer.offCount)
        advanceTimeBy(100)
        assertEquals(offs + 1, tonePlayer.offCount)
    }

    @Test
    fun `a microphone refused cancels a waiting join, as listening would`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onJoin()
        vm.onMicResult(granted = false)
        assertFalse(vm.current.joinWaiting)
        assertEquals("listen", logger.events("flute.join_cancel").single()["reason"])
    }

    // ---- The ♯♭ key (2026-11-17): the next note its letter's sharp or flat, one tap per note ----

    @Test
    fun `the sign key writes the next note signed and is logged`() {
        val vm = viewModel()
        vm.onSign()
        assertTrue(vm.current.signWaiting)
        assertEquals(true, logger.events("flute.sign").single()["waiting"])
        vm.tap(64, quarter)
        assertEquals(on(63), tonePlayer.notesOn.single())
        assertEquals(listOf(note(63, QUARTER)), vm.current.tune)
        assertEquals(listOf(note(63, QUARTER)), storedTune())
        assertFalse("spent by the note", vm.current.signWaiting)
        assertEquals(63, logger.events("flute.note").single()["midi"])
    }

    @Test
    fun `a second tap of the sign key drops it`() {
        val vm = viewModel()
        vm.onSign()
        vm.onSign()
        assertFalse(vm.current.signWaiting)
        assertEquals(listOf(true, false), logger.events("flute.sign").map { it["waiting"] })
        vm.tap(64, quarter)
        assertEquals(listOf(note(64, QUARTER)), vm.current.tune)
    }

    @Test
    fun `a press on D or A while the sign waits does nothing`() {
        val vm = viewModel()
        vm.onSign()
        for (key in listOf(62, 69, 74, 81)) vm.tap(key, quarter) // C6 takes its sharp since the range runs to C7
        assertTrue(tonePlayer.notesOn.isEmpty())
        assertTrue(vm.current.tune.isEmpty())
        assertTrue(vm.current.signWaiting)
        assertTrue(logger.events("flute.note").isEmpty())
    }

    @Test
    fun `a signed note held past its growth points is one E flat of the held length`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onSign()
        vm.onKeyPressed(vm.key(64))
        assertFalse(vm.current.signWaiting)
        assertEquals("E's key", 2, vm.current.held?.key)
        clock.now += hold(DOTTED_HALF)
        advanceTimeBy(hold(DOTTED_HALF))
        runCurrent()
        assertEquals(listOf(note(63, DOTTED_HALF)), vm.current.tune)
        assertEquals(0, tonePlayer.offCount)
        vm.onKeyReleased(2)
        assertEquals(listOf(note(63, DOTTED_HALF)), vm.current.tune)
        assertEquals(1, tonePlayer.offCount)
        assertNull(vm.current.held)
    }

    @Test
    fun `a key held when the sign is tapped keeps sounding and keeps its length`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(62))
        vm.onSign()
        clock.now += half
        advanceTimeBy(half)
        runCurrent()
        assertEquals(0, tonePlayer.offCount)
        assertEquals(on(62), tonePlayer.sounding)
        vm.onKeyReleased(1)
        assertEquals(listOf(note(62, HALF)), vm.current.tune)
        assertEquals(1, tonePlayer.offCount)
        assertTrue("the sign waits for the next press", vm.current.signWaiting)
    }

    @Test
    fun `a bounce on a signed key sounds the note it goes on with`() {
        val vm = viewModel()
        vm.onSign()
        vm.tap(64, 180)
        clock.now += 20
        vm.onKeyPressed(vm.key(64)) // the same hold going on, the key white again
        assertEquals(on(63), tonePlayer.sounding)
        assertEquals(listOf(note(63, EIGHTH)), vm.current.tune)
        assertEquals(63, logger.events("flute.rejoin").single()["midi"])
    }

    @Test
    fun `activating a key while the sign waits writes its signed quarter`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onSign()
        vm.onKeyActivated(vm.key(71))
        assertEquals(on(70), tonePlayer.sounding)
        advanceTimeBy(ScoreWriter.TAP_MS + 1)
        assertEquals(1, tonePlayer.offCount)
        assertEquals(listOf(note(70, QUARTER)), vm.current.tune)
    }

    @Test
    fun `erase with a sign and a join waiting drops both, logs both and erases nothing`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onJoin()
        vm.onSign()
        vm.eraseLast()
        assertEquals(listOf(note(60, QUARTER)), vm.current.tune)
        assertFalse(vm.current.joinWaiting)
        assertFalse(vm.current.signWaiting)
        assertEquals("erase", logger.events("flute.join_cancel").single()["reason"])
        assertEquals("erase", logger.events("flute.sign_cancel").single()["reason"])
        assertTrue(logger.events("flute.erase").isEmpty())
        vm.eraseLast()
        assertTrue(vm.current.tune.isEmpty())
    }

    @Test
    fun `a waiting sign is dropped by play, listening, a book, the speed panel and leaving the tab`() = runTest(dispatcher) {
        val vm = viewModel()
        val actions = listOf<Pair<String, FluteViewModel.() -> Unit>>(
            "play" to { togglePlayback() },
            "listen" to { startListening() },
            "book" to { openShelf() },
            "speed" to { openSpeed() },
            "leave" to { leaveTab() },
        )
        vm.tap(60, quarter)
        for ((reason, act) in actions) {
            vm.onSign()
            assertTrue(reason, vm.current.signWaiting)
            vm.act()
            assertFalse(reason, vm.current.signWaiting)
            assertEquals(reason, logger.events("flute.sign_cancel").last()["reason"])
            vm.stopRun()
            vm.closeSpeed()
            vm.enterTab()
        }
    }

    @Test
    fun `a microphone refused drops a waiting sign, as listening would`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onSign()
        vm.onMicResult(granted = false)
        assertFalse(vm.current.signWaiting)
        assertEquals("listen", logger.events("flute.sign_cancel").single()["reason"])
    }

    @Test
    fun `the rest key and the breath leave the sign waiting`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onSign()
        vm.rest(quarter)
        assertTrue(vm.current.signWaiting)
        vm.onBreath()
        assertTrue(vm.current.signWaiting)
        assertTrue(logger.events("flute.sign_cancel").isEmpty())
        vm.tap(65, quarter)
        assertEquals(note(66, QUARTER), vm.current.tune.last())
    }

    @Test
    fun `a split hold on D after the sign was tapped goes on with D`() {
        // The final review of 2026-11-17: the touch screen reports one hold as two (HOLD_REJOIN_MS); D writes nothing
        // while the sign waits, but a hold going on is not a new press.
        val vm = viewModel()
        vm.onKeyPressed(vm.key(62))
        vm.onSign()
        clock.now += quarter
        vm.onKeyReleased(1)
        clock.now += 20
        vm.onKeyPressed(vm.key(62))
        assertEquals(on(62), tonePlayer.sounding)
        assertEquals(62, vm.current.held?.midi)
        assertEquals(62, logger.events("flute.rejoin").single()["midi"])
        clock.now += quarter
        vm.onKeyReleased(1)
        assertEquals(listOf(note(62, HALF)), vm.current.tune)
        assertTrue(vm.current.signWaiting)
    }

    // ---- The octave pills (2026-11-18): the letter keys write in the chosen octave ----

    @Test
    fun `a pill chooses the octave the keys write in and is logged`() {
        val vm = viewModel()
        vm.onOctave(3)
        assertEquals(3, vm.current.octave)
        vm.onKeyPressed(1)
        clock.now += quarter
        vm.onKeyReleased(1)
        assertEquals(listOf(note(86, QUARTER)), vm.current.tune)
        assertEquals(on(86), tonePlayer.notesOn.single())
        assertEquals(listOf<Any?>(3), logger.events("flute.octave").map { it["octave"] })
    }

    @Test
    fun `the chosen pill again is not logged`() {
        val vm = viewModel()
        vm.onOctave(1)
        assertEquals(1, vm.current.octave)
        assertTrue(logger.events("flute.octave").isEmpty())
    }

    @Test
    fun `a pill tapped while a key is held leaves its note sounding`() {
        val vm = viewModel()
        vm.onKeyPressed(0)
        vm.onOctave(2)
        assertEquals(0, tonePlayer.offCount)
        assertEquals(on(60), tonePlayer.sounding)
        assertEquals(0, vm.current.litLetter)
        clock.now += quarter
        vm.onKeyReleased(0)
        assertEquals(1, tonePlayer.offCount)
        assertEquals(listOf(note(60, QUARTER)), vm.current.tune)
        assertEquals(2, vm.current.octave)
    }

    @Test
    fun `in octave four the c key writes c7 and the others nothing`() {
        val vm = viewModel()
        vm.onOctave(4)
        vm.onKeyPressed(0)
        clock.now += quarter
        vm.onKeyReleased(0)
        vm.onKeyPressed(1)
        assertEquals(listOf(note(96, QUARTER)), vm.current.tune)
        assertEquals(on(96), tonePlayer.notesOn.single())
        assertEquals(vm.current.tune, storedTune())
    }

    // A step chosen on the staff for the keys to change (since 2026-11-24, spec 2026-11-24-flute-edit-a-note-design.md).

    @Test
    fun `a tapped step is changed by the next key and saved, and the key ends the choice`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onStepTapped(1)
        assertEquals(1, vm.current.selected)
        assertEquals(mapOf("index" to 1, "reason" to "tap"), logger.events("flute.select").single().fields)
        vm.tap(67, half)
        assertEquals(listOf(note(60, QUARTER), note(67, HALF), note(64, QUARTER)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        assertEquals(true, logger.events("flute.note").last()["replaced"])
        assertNull(vm.current.selected)
        assertEquals(mapOf("index" to null, "reason" to "key"), logger.events("flute.select").last().fields)
        vm.onStepTapped(2)
        vm.onBreath()
        assertNull("the breath key ends it too", vm.current.selected)
        assertEquals(mapOf("index" to null, "reason" to "breath"), logger.events("flute.select").last().fields)
    }

    @Test
    fun `erase with a selection removes that step and logs it`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onStepTapped(0)
        vm.eraseLast()
        assertEquals(listOf(note(62, QUARTER), note(64, QUARTER)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        assertNull(vm.current.selected)
        assertEquals(true, logger.events("flute.erase").single()["selected"])
    }

    @Test
    fun `play, the book, the speed panel and leaving the tab clear the selection`() {
        for (reason in listOf("play", "book", "speed", "leave")) {
            val vm = viewModel()
            vm.tap(60, quarter)
            vm.tap(62, quarter)
            vm.onStepTapped(0)
            when (reason) {
                "play" -> vm.togglePlayback()
                "book" -> vm.openShelf()
                "speed" -> vm.openSpeed()
                "leave" -> vm.leaveTab()
            }
            assertNull(reason, vm.current.selected)
            assertEquals(reason, reason, logger.events("flute.select").last()["reason"])
            if (reason == "play") vm.togglePlayback() // stop it again before the next view model
        }
    }

    @Test
    fun `starting listen to me clears the selection and nothing else changes for the run`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.onStepTapped(1)
        vm.onMicResult(granted = true)
        assertNull(vm.current.selected)
        assertEquals("listen", logger.events("flute.select").last()["reason"])
        assertEquals(listOf(note(60, QUARTER), note(62, QUARTER)), vm.current.tune)
        vm.stopRun()
    }

    @Test
    fun `a tap on the staff while the tune plays selects nothing`() {
        val vm = playingViewModel()
        vm.onStepTapped(0)
        assertNull(vm.current.selected)
        assertTrue(logger.events("flute.select").isEmpty())
    }

    @Test
    fun `a tap on the stage beside the notes lets the chosen step go`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.onStepTapped(1)
        vm.onStageTapped()
        assertNull(vm.current.selected)
        assertEquals(mapOf("index" to null, "reason" to "tap"), logger.events("flute.select").last().fields)
        val lines = logger.events("flute.select").size
        vm.onStageTapped()
        assertEquals("nothing chosen: nothing happens", lines, logger.events("flute.select").size)
    }

    // A tapped note sounds (since 2026-11-24, the user: "when user tap on note it should play that note also").

    @Test
    fun `a tap on a note sounds it for its length at the knob's speed, and a tap on a rest is silent`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 120)
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.rest(quarter)
        val notes = tonePlayer.notesOn.size
        val offs = tonePlayer.offCount
        vm.onStepTapped(0)
        assertEquals(notes + 1, tonePlayer.notesOn.size)
        assertEquals(on(60), tonePlayer.sounding)
        val length = Playback.durationMs(QUARTER.duration, Pulse(120))
        advanceTimeBy(length - 1)
        runCurrent()
        assertEquals(on(60), tonePlayer.sounding)
        advanceTimeBy(1)
        runCurrent()
        assertNull(tonePlayer.sounding)
        assertEquals(offs + 1, tonePlayer.offCount)
        vm.onStepTapped(0) // the same note again lets the choice go, and sounds too
        assertEquals(notes + 2, tonePlayer.notesOn.size)
        vm.onStepTapped(1) // the rest: silence
        assertNull(tonePlayer.sounding)
        assertEquals(notes + 2, tonePlayer.notesOn.size)
    }

    @Test
    fun `a tapped tie sounds for its whole length and is chosen whole`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 120)
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onJoin()
        vm.tap(60, eighth)
        assertEquals("one note since 2026-11-26", listOf(n(60, 6)), vm.current.tune)
        vm.onStepTapped(0)
        assertEquals(0, vm.current.selected)
        assertEquals(mapOf("index" to 0, "reason" to "tap"), logger.events("flute.select").last().fields)
        assertEquals(on(60), tonePlayer.sounding)
        val length = Playback.durationMs(Duration(6), Pulse(120)) // a dotted quarter: the quarter and the eighth, one sound
        advanceTimeBy(length - 1)
        runCurrent()
        assertEquals(on(60), tonePlayer.sounding)
        advanceTimeBy(1)
        runCurrent()
        assertNull(tonePlayer.sounding)
    }

    @Test
    fun `a key pressed while a tapped note sounds takes the voice, and the tapped note's end does not cut it`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onStepTapped(0)
        val offs = tonePlayer.offCount
        vm.onKeyPressed(vm.key(67))
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals("the held key still sounds", on(67), tonePlayer.sounding)
        assertEquals(offs, tonePlayer.offCount)
    }

    @Test
    fun `play takes over from a tapped note, whose end does not cut Play's`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 120)
        val vm = viewModel()
        vm.tap(60, hold(WHOLE))
        vm.tap(67, half)
        vm.onStepTapped(1) // g, a half: 1 s at 120
        vm.togglePlayback()
        runCurrent()
        advanceTimeBy(1_001)
        runCurrent()
        assertEquals("Play's whole note c goes on", on(60), tonePlayer.sounding)
        vm.togglePlayback()
    }

    @Test
    fun `listen to me silences a tapped note first`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onStepTapped(0)
        vm.onMicResult(granted = true)
        assertNull("the microphone must not hear it", tonePlayer.sounding)
        vm.stopRun()
    }

    @Test
    fun `a tap on a note while a key is held sounds nothing`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onKeyPressed(vm.key(67))
        vm.onStepTapped(0)
        assertEquals(on(67), tonePlayer.sounding)
    }

    // The review of 2026-11-24.

    @Test
    fun `a tap on the stage while a key is held on the chosen step changes nothing`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.onStepTapped(1)
        val letter = vm.key(67)
        vm.onKeyPressed(letter)
        val lines = logger.events("flute.select").size
        vm.onStageTapped() // a second finger
        assertEquals("nothing while a key is held", 1, vm.current.selected)
        assertEquals(lines, logger.events("flute.select").size)
        clock.now += quarter
        vm.onKeyReleased(letter)
        assertNull(vm.current.selected)
        assertEquals(mapOf("index" to null, "reason" to "key"), logger.events("flute.select").last().fields)
    }

    @Test
    fun `the join key is faded and does nothing while a key is held on the chosen step`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.rest(quarter)
        vm.onStepTapped(1)
        val letter = vm.key(64)
        vm.onKeyPressed(letter)
        assertFalse("the next note is written at the end, not after the held one", vm.current.canJoin)
        vm.onJoin()
        assertFalse(vm.current.joinWaiting)
        assertEquals(false, logger.events("flute.join").single()["waiting"])
        clock.now += quarter
        vm.onKeyReleased(letter)
        vm.tap(65, quarter)
        assertEquals("not joined over the rest", note(65, QUARTER), vm.current.tune.last())
    }

    @Test
    fun `a split hold on the chosen step logs the step chosen again`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.onStepTapped(1)
        val letter = vm.key(67)
        vm.onKeyPressed(letter)
        clock.now += quarter
        vm.onKeyReleased(letter)
        clock.now += 20 // the touch screen reports one hold as two (HOLD_REJOIN_MS)
        vm.onKeyPressed(letter)
        assertEquals(1, vm.current.selected)
        clock.now += quarter
        vm.onKeyReleased(letter)
        // Chosen by the tap, let go by the key, chosen again as its hold goes on, let go for good.
        assertEquals(
            listOf<Pair<Any?, Any?>>("tap" to 1, "key" to null, "key" to 1, "key" to null),
            logger.events("flute.select").map { it["reason"] to it["index"] },
        )
        assertEquals(listOf(note(60, QUARTER), note(67, HALF)), vm.current.tune)
    }

    @Test
    fun `the sponge and the breath key silence a tapped note`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.tap(60, hold(WHOLE))
        vm.tap(62, hold(WHOLE))
        vm.onStepTapped(0)
        assertEquals(on(60), tonePlayer.sounding)
        vm.eraseLast()
        assertNull("a note taken out of the tune does not sound on", tonePlayer.sounding)
        assertEquals(listOf(note(62, WHOLE)), vm.current.tune)
        vm.onStepTapped(0)
        assertEquals(on(62), tonePlayer.sounding)
        vm.onBreath()
        assertNull("nor one a breath took the place of", tonePlayer.sounding)
        // Its time running out later cuts nothing that sounds then.
        vm.onKeyPressed(vm.key(67))
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(on(67), tonePlayer.sounding)
    }

    // ---- The score (2026-11-26, the MusicXML stage): the books load off the main thread; the beat is the metronome's ----

    /** A shelf whose load waits on [gate], and that keeps every save asked. */
    private class GatedBooks(private val gate: CompletableDeferred<Unit>, private val loaded: List<Score>) : BookStore {
        val saved = mutableListOf<Pair<Int, Score>>()
        override suspend fun loadScores(): List<Score> {
            gate.await()
            return loaded
        }
        override fun save(index: Int, score: Score) {
            saved += index to score
        }
    }

    @Test
    fun `nothing is written or saved before the shelf has loaded`() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val gated = GatedBooks(gate, List(Songbook.SIZE) { if (it == 0) score(n(67, 4)) else Score() })
        val vm = FluteViewModel(settings, gated, metronome, tonePlayer, engine, clock, logger, recorder, inbox)
        vm.onKeyPressed(0)
        vm.onKeyReleased(0)
        vm.onRestPressed()
        vm.onRestReleased()
        vm.onBreath()
        vm.eraseLast()
        vm.onStepTapped(0)
        vm.openBook(2)
        vm.togglePlayback()
        assertEquals(emptyList<Pair<Int, Score>>(), gated.saved)
        assertEquals(Score(), vm.current.score)
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(n(67, 4)), vm.current.tune)
        assertEquals(0, vm.current.openBook)
        assertEquals("loading saves nothing", emptyList<Pair<Int, Score>>(), gated.saved)
    }

    @Test
    fun `before the shelf has loaded the empty staff shows the metronome's beat`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(timeSignature = TimeSignature.THREE_FOUR)
        val vm = FluteViewModel(settings, GatedBooks(CompletableDeferred(), emptyList()), metronome, tonePlayer, engine, clock, logger, recorder, inbox)
        assertEquals(TimeSignature.THREE_FOUR, vm.current.score.time)
    }

    @Test
    fun `the metronome's new beat rewrites the open book and keeps the marks and the choice`() = runTest(dispatcher) {
        store.scores[0] = score(n(67, 4), n(69, 4), n(71, 4))
        val vm = viewModel()
        vm.startListening()
        runCurrent()
        play(67) // a finished note of a Your turn: a mark on step 0
        vm.stopRun()
        vm.onStepTapped(1)
        vm.setTimeSignature(TimeSignature.TWO_FOUR)
        runCurrent()
        assertEquals(TimeSignature.TWO_FOUR, vm.current.score.time)
        assertEquals(listOf(8, 4), vm.current.score.measures.map { it.duration.sixteenths })
        assertEquals(listOf(n(67, 4), n(69, 4), n(71, 4)), vm.current.tune)
        assertEquals(1, vm.current.selected)
        assertEquals(setOf(0), vm.current.marks.keys)
        assertEquals(TimeSignature.TWO_FOUR, store.scores[0].time)
    }

    @Test
    fun `a stored book in another beat than the metronome's is rewritten on load`() = runTest(dispatcher) {
        store.scores[0] = score(n(67, 4), n(69, 4), n(71, 4), time = TimeSignature.THREE_FOUR)
        val vm = viewModel() // the metronome is in 4/4
        assertEquals(TimeSignature.FOUR_FOUR, vm.current.score.time)
        assertEquals(listOf(n(67, 4), n(69, 4), n(71, 4)), vm.current.tune)
        assertEquals(TimeSignature.FOUR_FOUR, store.scores[0].time)
    }

    @Test
    fun `a book is saved with the metronome's speed`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 88)
        val vm = viewModel()
        vm.tap(67, quarter)
        assertEquals(88, store.scores[0].tempo)
    }

    @Test
    fun `a new beat while a key is held ends the hold and rewrites the book`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        vm.setTimeSignature(TimeSignature.THREE_FOUR)
        runCurrent()
        assertNull(vm.current.held)
        assertEquals(TimeSignature.THREE_FOUR, vm.current.score.time)
        assertEquals(TimeSignature.THREE_FOUR, store.scores[0].time)
    }

    @Test
    fun `an empty book opened takes the metronome's beat`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(timeSignature = TimeSignature.THREE_FOUR)
        store.scores[0] = score(n(67, 4), time = TimeSignature.THREE_FOUR)
        val vm = viewModel()
        vm.openBook(1)
        assertEquals(TimeSignature.THREE_FOUR, vm.current.score.time)
        vm.tap(69, half)
        assertEquals("written and saved in 3/4", TimeSignature.THREE_FOUR, store.scores[1].time)
    }

    // ---- A tune from a file (stage 2, spec "The shelf"): it waits on the shelf for the book a tap gives it ----

    /** A file's tune: 3/4 at 88, one sharp, a quarter's pickup. */
    private val fileTune = score(n(67, 4), n(69, 4), n(71, 8), time = TimeSignature.THREE_FOUR, tempo = 88, key = KeySignature(1), pickup = Duration.QUARTER)

    /** A view model with the shelf loaded and [opened] waiting. */
    private fun TestScope.waiting(opened: Opened = Opened.Tune(fileTune)): FluteViewModel = viewModel().also {
        runCurrent()
        inbox.offer(opened)
        runCurrent()
    }

    @Test
    fun `a tune that came in shows on the shelf and stops what runs`() = runTest(dispatcher) {
        val vm = playingViewModel()
        inbox.offer(Opened.Tune(fileTune))
        runCurrent()
        assertNull(vm.current.playing)
        assertEquals(Opened.Tune(fileTune), vm.current.incoming)
        assertEquals("file", logger.events("flute.stop").single()["reason"])
    }

    @Test
    fun `a tap puts it in an empty book and opens it`() = runTest(dispatcher) {
        val vm = waiting()
        vm.placeIncoming(3)
        assertEquals(fileTune, store.scores[3])
        assertEquals(3, vm.current.openBook)
        assertEquals(3, settings.openBook)
        assertNull(vm.current.incoming)
        assertNull(inbox.opened.value)
        val placed = logger.events("flute.file_placed").single()
        assertEquals(listOf(3, false, 3, 1, 4), listOf(placed["book"], placed["replaced"], placed["notes"], placed["key"], placed["pickup"]))
    }

    @Test
    fun `a full book is overwritten`() = runTest(dispatcher) {
        store.scores[1] = score(n(60, 4))
        val vm = waiting()
        vm.placeIncoming(1)
        assertEquals(fileTune, store.scores[1])
        assertEquals(true, logger.events("flute.file_placed").single()["replaced"])
    }

    @Test
    fun `the open book is overwritten in place`() = runTest(dispatcher) {
        val books = GatedBooks(CompletableDeferred(Unit), List(Songbook.SIZE) { if (it == 0) score(n(60, 4)) else Score() })
        val vm = FluteViewModel(settings, books, metronome, tonePlayer, engine, clock, logger, recorder, inbox)
        runCurrent()
        inbox.offer(Opened.Tune(fileTune))
        runCurrent()
        vm.placeIncoming(0)
        assertEquals(fileTune, vm.current.score)
        assertEquals(listOf(0 to fileTune), books.saved)
    }

    /** What the child typed into the open book counts as a tune replaced (M7: the stored shelf lagged behind it). */
    @Test
    fun `a tune just typed in the open book is a tune replaced`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.tap(60, quarter)
        inbox.offer(Opened.Tune(fileTune))
        runCurrent()
        vm.placeIncoming(0)
        assertEquals(true, logger.events("flute.file_placed").single()["replaced"])
    }

    @Test
    fun `the book left is saved as it stood`() = runTest(dispatcher) {
        val vm = viewModel()
        runCurrent()
        vm.tap(60, quarter)
        inbox.offer(Opened.Tune(fileTune))
        runCurrent()
        vm.placeIncoming(2)
        assertEquals(listOf(note(60, QUARTER)), store.scores[0].line.items)
        assertEquals(fileTune, store.scores[2])
    }

    @Test
    fun `the metronome takes the tune's speed and beat`() = runTest(dispatcher) {
        waiting().placeIncoming(2)
        assertEquals(MetronomeConfig(88, TimeSignature.THREE_FOUR), metronome.config.value)
    }

    @Test
    fun `its key signature and pickup are on the staff`() = runTest(dispatcher) {
        val vm = waiting()
        vm.placeIncoming(2)
        assertEquals(KeySignature(1) to Duration.QUARTER, vm.current.score.key to vm.current.score.pickup)
    }

    @Test
    fun `given up, nothing changed`() = runTest(dispatcher) {
        store.scores[1] = score(n(60, 4))
        val before = store.scores.toList()
        val vm = waiting()
        vm.dropIncoming()
        assertEquals(before, store.scores)
        assertNull(vm.current.incoming)
        assertNull(inbox.opened.value)
        assertEquals(1, logger.events("flute.file_dropped").size)
    }

    @Test
    fun `leaving the tab gives it up`() = runTest(dispatcher) {
        val before = store.scores.toList()
        val vm = waiting()
        vm.leaveTab()
        assertEquals(before, store.scores)
        assertNull(vm.current.incoming)
        assertEquals(1, logger.events("flute.file_dropped").size)
    }

    @Test
    fun `a refusal changes nothing and is let go`() = runTest(dispatcher) {
        val before = store.scores.toList()
        val vm = waiting(Opened.Refused(Refusal.OFF_THE_FLUTE))
        assertEquals(Opened.Refused(Refusal.OFF_THE_FLUTE), vm.current.incoming)
        vm.dropIncoming()
        assertNull(vm.current.incoming)
        assertEquals(before, store.scores)
        assertTrue(logger.events("flute.file_dropped").isEmpty())
    }

    /** With a refusal on the shelf a tap on a book only opens it, as a tap on the shelf always does, and the refusal goes. */
    @Test
    fun `after a refusal a tap on a book opens it and the refusal goes`() = runTest(dispatcher) {
        val before = store.scores.toList()
        val vm = waiting(Opened.Refused(Refusal.OFF_THE_FLUTE))
        vm.placeIncoming(2)
        assertEquals(2, vm.current.openBook)
        assertNull(vm.current.incoming)
        assertEquals("nothing is put in the book", before[2], store.scores[2])
        assertEquals(listOf(0 to 2), logger.events("flute.book_open").map { it["from"] to it["to"] })
        assertTrue(logger.events("flute.file_placed").isEmpty())
        assertTrue(logger.events("flute.file_dropped").isEmpty())
    }

    @Test
    fun `a second file takes the first one's place`() = runTest(dispatcher) {
        val other = score(n(72, 16))
        val vm = waiting()
        inbox.offer(Opened.Tune(other))
        runCurrent()
        assertEquals(Opened.Tune(other), vm.current.incoming)
        vm.placeIncoming(4)
        assertEquals(other, store.scores[4])
    }

    @Test
    fun `a file that starts the app waits for the books`() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val books = GatedBooks(gate, List(Songbook.SIZE) { Score() })
        inbox.offer(Opened.Tune(fileTune))
        val vm = FluteViewModel(settings, books, metronome, tonePlayer, engine, clock, logger, recorder, inbox)
        runCurrent()
        assertNull(vm.current.incoming)
        assertTrue(books.saved.isEmpty())
        gate.complete(Unit)
        runCurrent()
        assertEquals(Opened.Tune(fileTune), vm.current.incoming)
        vm.placeIncoming(0)
        assertEquals(listOf(0 to fileTune), books.saved)
    }

    /**
     * The phone's yes to the microphone can come after a file's tune reached the shelf (a slow file read while the
     * question was up, the review of 2026-11-27): nothing listens under the shelf.
     */
    @Test
    fun `listen to me does not start under a tune that waits on the shelf`() = runTest(dispatcher) {
        store.scores[0] = score(n(60, 4), n(62, 4))
        val vm = waiting()
        vm.onMicResult(granted = true)
        runCurrent()
        assertFalse(vm.current.isListening)
        assertEquals("the microphone stays closed", 0, engine.subscriptions)
        assertTrue(logger.events("flute.listen").isEmpty())
        vm.dropIncoming()
        vm.startListening()
        runCurrent()
        assertTrue("with the shelf's line gone it listens as ever", vm.current.isListening)
        vm.stopRun()
    }

    /** The credits' Tune library: the line says whether a browser took the page, so it never claims an opening that was none. */
    @Test
    fun `the tune library button is logged with whether a browser opened`() {
        val vm = viewModel()
        vm.logLibraryOpen(opened = true)
        vm.logLibraryOpen(opened = false)
        assertEquals(listOf(true, false), logger.events("flute.library_open").map { it["opened"] })
    }

    @Test
    fun `nothing reappears once it was placed or given up`() = runTest(dispatcher) {
        waiting().placeIncoming(1)
        assertNull(viewModel().also { runCurrent() }.current.incoming)
        waiting().dropIncoming()
        assertNull(viewModel().also { runCurrent() }.current.incoming)
    }
}
