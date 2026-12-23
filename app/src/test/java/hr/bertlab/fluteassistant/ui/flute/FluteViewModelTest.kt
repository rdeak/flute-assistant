// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.metronome.BeatEvent
import hr.bertlab.fluteassistant.audio.metronome.ClickEvent
import hr.bertlab.fluteassistant.audio.metronome.ClickHold
import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.HoldLength.DOTTED_HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.EIGHTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.HALF
import hr.bertlab.fluteassistant.domain.edit.HoldLength.QUARTER
import hr.bertlab.fluteassistant.domain.edit.HoldLength.SIXTEENTH
import hr.bertlab.fluteassistant.domain.edit.HoldLength.WHOLE
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.flute.BeatRun
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.BookStore
import hr.bertlab.fluteassistant.domain.flute.MarkChange
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.TestTunes.q
import hr.bertlab.fluteassistant.domain.flute.TuneInbox
import hr.bertlab.fluteassistant.domain.listen.FrameDecision
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.HearingTracker
import hr.bertlab.fluteassistant.domain.listen.ListenRules
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.listen.TestFrames.pitched
import hr.bertlab.fluteassistant.domain.listen.TestFrames.silent
import hr.bertlab.fluteassistant.domain.metronome.BeatStrength
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.LineItem
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.score.sixteenths
import hr.bertlab.fluteassistant.domain.settings.MetronomeSettings
import hr.bertlab.fluteassistant.domain.tour.TourKind
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import hr.bertlab.fluteassistant.domain.tuner.NoteSpelling
import hr.bertlab.fluteassistant.fakes.FakeBookStore
import hr.bertlab.fluteassistant.fakes.FakeClock
import hr.bertlab.fluteassistant.fakes.FakeFluteTonePlayer
import hr.bertlab.fluteassistant.fakes.FakeListenRecorder
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.fakes.FakeMetronomePlayer
import hr.bertlab.fluteassistant.fakes.FakeOutputRoute
import hr.bertlab.fluteassistant.fakes.FakeSettingsStore
import hr.bertlab.fluteassistant.fakes.FakeTunerEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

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
    private val player = FakeMetronomePlayer()
    private val route = FakeOutputRoute()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** The one owner of the metronome's tempo and beat, as the app has it: made over the store when first asked for. */
    private val metronome by lazy { MetronomeSettings(settings) }

    private fun viewModel() = FluteViewModel(settings, store, metronome, tonePlayer, engine, clock, logger, recorder, inbox, player, route, dispatcher.scheduler.timeSource, { true })
        .also { made += it }

    /** Every model this test made, for [runTest] to stop. */
    private val made = mutableListOf<FluteViewModel>()

    /** The test's `runTest`, which stops every model it made when the body ends: [runTestStoppingModels]. */
    private fun runTest(context: CoroutineContext, body: suspend TestScope.() -> Unit): TestResult =
        runTestStoppingModels(made, context, body)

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

    /**
     * When a key held changes at the writing pace in 4/4, counted from its press: to an eighth, a quarter, a half, a dotted
     * half, a whole, then round (since 2026-12-12) to a sixteenth and on, two rounds.
     */
    private val growAt = generateSequence(0L) { HoldLength.nextChangeMs(it, ScoreWriter.WRITING_PULSE, WHOLE) }.drop(1).take(12).toList()

    /** Presses the key of [midi], holds it for [heldMs] of fake time and lets go. */
    private fun FluteViewModel.tap(midi: Int, heldMs: Long) {
        val letter = key(midi)
        onKeyPressed(letter)
        clock.now += heldMs
        onKeyReleased(letter)
    }

    /**
     * A two-note tune (c1 a quarter, g1 a half note, written at the writing pace) playing at the default 120 bpm: past its
     * count-in, the first note just asked for.
     */
    private fun TestScope.playingViewModel(): FluteViewModel = viewModel().apply {
        tap(60, quarter)
        tap(67, half)
    }.also { play(it) }

    /**
     * Taps Play and takes it through its count-in (since 2026-11-28 Play counts in first), with the bell as it stands:
     * on, each of the count-in's ticks is queued at once; off, the stones go by the clock. Then the wait to the first
     * note. When it returns the tune has just begun, where Play used to begin at once.
     */
    private fun TestScope.play(vm: FluteViewModel) {
        val before = vm.current.beatPulse
        vm.togglePlayback()
        runCurrent()
        val beats = metronome.config.value.timeSignature.beatsPerBar
        var queued = 0
        var waited = 0
        while (vm.current.playing?.stone != null) {
            countedIn = vm.current.beatPulse - before
            if (vm.current.tick && queued < vm.current.stones) {
                tick(queued++, beats = beats)
            } else {
                advanceTimeBy(1.milliseconds)
                runCurrent()
                check(++waited < 60_000) { "Play's count-in never ended" }
            }
        }
    }

    /** The hops the count-in of the last [play] made, a stone each: what a test of the tune's own hops counts from. */
    private var countedIn = 0L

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
    fun `a quick tap is a sixteenth and a hold of two seconds a whole note`() {
        // Past a full bar the length comes round (2026-12-12): a whole note is held from 1616 to 2538 ms.
        val vm = viewModel()
        vm.tap(67, 30)
        vm.tap(69, 2000)
        assertEquals(listOf(note(67, SIXTEENTH), note(69, WHOLE)), vm.current.tune)
    }

    @Test
    fun `a held note grows beat by beat and keeps its length when let go`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        assertEquals(174L, growAt[0]) // a sixteenth until then (2026-11-25)
        advanceTimeBy((growAt[0] - 1).milliseconds)
        assertEquals(SIXTEENTH, vm.current.tune[0].length)
        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertEquals(EIGHTH, vm.current.tune[0].length)
        advanceTimeBy((growAt[1] - growAt[0]).milliseconds)
        runCurrent()
        assertEquals(QUARTER, vm.current.tune[0].length)
        advanceTimeBy((growAt[2] - growAt[1]).milliseconds)
        runCurrent()
        assertEquals(HALF, vm.current.tune[0].length)
        advanceTimeBy((growAt[3] - growAt[2]).milliseconds)
        runCurrent()
        assertEquals(DOTTED_HALF, vm.current.tune[0].length)
        advanceTimeBy((growAt[4] - growAt[3]).milliseconds)
        runCurrent()
        assertEquals(WHOLE, vm.current.tune[0].length)
        // Past the full bar it goes round (2026-12-12): a sixteenth again, then each length one beat, the whole two.
        val rounds = listOf(SIXTEENTH, EIGHTH, QUARTER, HALF, DOTTED_HALF, WHOLE, SIXTEENTH)
        for ((i, length) in rounds.withIndex()) {
            advanceTimeBy((growAt[5 + i] - growAt[4 + i] - 1).milliseconds)
            runCurrent()
            assertEquals("just before change ${5 + i}", rounds.getOrElse(i - 1) { WHOLE }, vm.current.tune[0].length)
            advanceTimeBy(1.milliseconds)
            runCurrent()
            assertEquals("change ${5 + i}", length, vm.current.tune[0].length)
        }
        clock.now += growAt[11] + 50
        vm.onKeyReleased(4)
        assertEquals(listOf(note(67, SIXTEENTH)), vm.current.tune)
        assertNull(vm.current.held)
        advanceTimeBy(5.seconds)
        assertEquals(listOf(note(67, SIXTEENTH)), vm.current.tune)
    }

    @Test
    fun `a held note's changes follow the clock, so a late wait never adds up`() = runTest(dispatcher) {
        // On a phone each wait ends a little late; with the length going round for as long as a key is held, the next
        // change is counted from the time the clock says it has been held, not from the sum of the waits.
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        runCurrent() // the timer starts with the press
        clock.now += 400 // the first wait, 174 ms, ends 226 ms late: the key has been held 400 ms by then
        advanceTimeBy(growAt[0].milliseconds)
        runCurrent()
        assertEquals("the length 400 ms makes", QUARTER, vm.current.tune[0].length)
        clock.now += growAt[2] - 400 - 1 // from here the clocks go together: the half is due 693 ms from the press
        advanceTimeBy((growAt[2] - 400 - 1).milliseconds)
        runCurrent()
        assertEquals(QUARTER, vm.current.tune[0].length)
        clock.now += 1
        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertEquals("at 693 ms by the clock, not 226 ms later", HALF, vm.current.tune[0].length)
    }

    @Test
    fun `a held piano key's note comes round too`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onPart(Part.PIANO)
        vm.onKeyPressed(0)
        advanceTimeBy(2600.milliseconds) // past the full bar of 4/4 at 2539 ms
        runCurrent()
        assertEquals(PianoTime.of(SIXTEENTH.duration), vm.current.score.piano.notes.single().length)
    }

    @Test
    fun `the round's top follows the tune's time`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.setTimeSignature(TimeSignature.THREE_FOUR)
        runCurrent()
        assertEquals(TimeSignature.THREE_FOUR, vm.current.score.time)
        vm.onKeyPressed(vm.key(67))
        advanceTimeBy(2100.milliseconds) // 4.55 beats: past the dotted half's two beats; in 4/4 it would still be a whole note
        runCurrent()
        assertEquals(SIXTEENTH, vm.current.tune[0].length)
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
        advanceTimeBy(421.milliseconds) // a beat is 500 ms, the last 80 of them silent
        assertEquals(3, tonePlayer.offCount)
        assertEquals(0, vm.current.playing?.index)
        advanceTimeBy(80.milliseconds)
        assertEquals(1, vm.current.playing?.index)
        assertEquals(on(67), tonePlayer.sounding)
        advanceTimeBy(920.milliseconds) // two beats
        assertEquals(4, tonePlayer.offCount)
        advanceTimeBy(80.milliseconds)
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
        play(vm)
        advanceTimeBy(919.milliseconds)
        assertEquals(on(60), tonePlayer.sounding)
        advanceTimeBy(2.milliseconds)
        assertNull(tonePlayer.sounding)
        assertEquals(QUARTER, vm.current.tune[0].length)
    }

    // ---- Play counts in as a run does (2026-11-28): the stones, and a tick for them with the bell on ----

    /** A stored tune and a view model that has just been asked to play it: on the count-in's first stone. */
    private fun TestScope.countingViewModel(vararg items: LineItem = arrayOf(q(60), q(62)), bell: Boolean = true): FluteViewModel {
        storeTune(items.toList())
        return viewModel().apply {
            runCurrent()
            if (!bell) setTick(false)
            togglePlayback()
            runCurrent()
        }
    }

    @Test
    fun `Play ticks its count-in, a stone a click, and then plays`() = runTest(dispatcher) {
        val vm = countingViewModel()
        assertEquals(
            listOf(
                FakeMetronomePlayer.Started(MetronomeConfig(120, TimeSignature.FOUR_FOUR), MetronomePlayer.Owner.RUN, audible = true, sounding = 4),
            ),
            player.started,
        )
        assertEquals("on the first stone from the tap", Playing(0, stone = 0), vm.current.playing)
        assertEquals(4, vm.current.stones)
        assertNull("no ring before beat one", vm.current.litIndex)
        var pulse = vm.current.beatPulse
        for (click in 0..3) {
            tick(click)
            assertEquals(Playing(0, stone = click), vm.current.playing)
            assertEquals("a hop a click, as its event arrives", ++pulse, vm.current.beatPulse)
            assertTrue("nothing sounds on a stone", tonePlayer.notesOn.isEmpty())
        }
        after(499)
        assertTrue("the first note comes a click after the last tick, not before", tonePlayer.notesOn.isEmpty())
        after(1)
        assertEquals(listOf(on(60)), tonePlayer.notesOn)
        assertEquals(Playing(0), vm.current.playing)
        assertEquals(0, vm.current.litIndex)
        val line = logger.events("flute.play").single()
        assertEquals("the stones, as `flute.listen`'s countIn is the bar's clicks alone", 4, line["leadIn"])
        assertEquals(true, line["tick"])
    }

    @Test
    fun `the tick is stopped when its last tick has rung out, and Play goes on`() = runTest(dispatcher) {
        val vm = countingViewModel()
        repeat(3) { tick(it) }
        tick(3, inMs = 40) // heard 40 ms on: the stop comes 300 ms after that
        after(330)
        assertEquals("the last tick still rings", 0, player.stopCount)
        after(15)
        assertEquals(1, player.stopCount)
        assertTrue("Play's own stop of its tick is not the tick dying", vm.current.isPlaying)
        assertEquals(Playing(0, stone = 3), vm.current.playing)
        after(155)
        assertEquals(listOf(on(60)), tonePlayer.notesOn)
        assertTrue(logger.events("flute.stop").isEmpty())
    }

    /** The count-in with no tick: a stone a click by the clock from the tap, then the tune, at 120 a click every 500 ms. */
    private fun TestScope.assertSilentCountIn(vm: FluteViewModel) {
        assertEquals(Playing(0, stone = 0), vm.current.playing)
        val pulse = vm.current.beatPulse
        for (stone in 1..3) {
            after(500)
            assertEquals(Playing(0, stone = stone), vm.current.playing)
        }
        assertEquals("a hop a stone: the first at the tap, three since", pulse + 3, vm.current.beatPulse)
        after(499)
        assertTrue(tonePlayer.notesOn.isEmpty())
        after(1)
        assertEquals(listOf(on(60)), tonePlayer.notesOn)
        assertEquals(Playing(0), vm.current.playing)
    }

    @Test
    fun `with the bell off the count-in is silent, by the clock`() = runTest(dispatcher) {
        val vm = countingViewModel(bell = false)
        assertEquals("no session is asked for", 0, player.attempts)
        assertSilentCountIn(vm)
        assertEquals(false, logger.events("flute.play").single()["tick"])
    }

    @Test
    fun `a tick the phone refuses gives a silent count-in and no word`() = runTest(dispatcher) {
        player.refuseStart = true
        val vm = countingViewModel()
        assertEquals(1, player.attempts)
        assertFalse("Play did what was asked: nothing to say", vm.current.soundBusy)
        assertSilentCountIn(vm)
    }

    @Test
    fun `a tick that dies in the count-in leaves the rest silent, and the tune plays`() = runTest(dispatcher) {
        val vm = countingViewModel()
        tick(0)
        tick(1)
        player.simulateEngineStop() // a call takes the sound
        runCurrent()
        assertTrue("Play never stops because of its tick", vm.current.isPlaying)
        assertEquals(Playing(0, stone = 1), vm.current.playing)
        after(500)
        assertEquals(Playing(0, stone = 2), vm.current.playing)
        after(500)
        assertEquals(Playing(0, stone = 3), vm.current.playing)
        after(500)
        assertEquals(listOf(on(60)), tonePlayer.notesOn)
        assertTrue(logger.events("flute.stop").isEmpty())
    }

    @Test
    fun `a click that never comes is not waited for`() = runTest(dispatcher) {
        val vm = countingViewModel()
        tick(0)
        tick(1)
        after(749)
        assertEquals("a click and a half is given to it", Playing(0, stone = 1), vm.current.playing)
        after(1)
        assertEquals(Playing(0, stone = 2), vm.current.playing)
        after(500)
        assertEquals("from there by the clock", Playing(0, stone = 3), vm.current.playing)
        after(500)
        assertEquals(listOf(on(60)), tonePlayer.notesOn)
    }

    @Test
    fun `an eighth's pickup begins half a click after the last tick`() = runTest(dispatcher) {
        store.scores[0] = score(n(67, 2), n(60, 4), n(62, 4), pickup = Duration.EIGHTH)
        val vm = viewModel()
        runCurrent()
        vm.togglePlayback()
        runCurrent()
        assertEquals("a bar and the four clicks up to the pickup", 8, player.started.single().sounding)
        assertEquals(8, vm.current.stones)
        repeat(8) { tick(it) }
        assertEquals(Playing(0, stone = 7), vm.current.playing)
        after(249)
        assertTrue(tonePlayer.notesOn.isEmpty())
        after(1)
        assertEquals(listOf(on(67)), tonePlayer.notesOn)
    }

    @Test
    fun `Stop in the count-in silences the tick at once, and Play again starts afresh`() = runTest(dispatcher) {
        val vm = countingViewModel()
        tick(0)
        tick(1)
        val old = player.lastSession
        vm.stopRun()
        runCurrent()
        assertEquals(1, player.stopCount)
        assertFalse(vm.current.isPlaying)
        assertEquals(0, vm.current.stones)
        assertNull(vm.current.animalStone)
        assertEquals("pill", logger.events("flute.stop").single()["reason"])
        val pulse = vm.current.beatPulse
        tick(2, session = old) // a click of the ended count-in, still in flight
        after(2_000)
        assertEquals("it moves nothing", pulse, vm.current.beatPulse)
        assertNull(vm.current.playing)
        assertTrue(tonePlayer.notesOn.isEmpty())
        vm.togglePlayback()
        runCurrent()
        assertEquals(2, player.started.size)
        assertEquals(Playing(0, stone = 0), vm.current.playing)
        tick(1)
        assertEquals("the new count-in has its own tick", Playing(0, stone = 1), vm.current.playing)
    }

    @Test
    fun `a tune of one short note still stops its tick, and a stale stop stops no later session`() = runTest(dispatcher) {
        val vm = countingViewModel(n(60, 1))
        repeat(3) { tick(it) }
        tick(3, inMs = 900) // heard late: its stop is due after the tune is over
        after(700)
        assertFalse("a sixteenth at 120 is long over", vm.current.isPlaying)
        assertEquals(0, player.stopCount)
        player.start(MetronomeConfig(), MetronomePlayer.Owner.METRONOME) // the metronome's tab, started meanwhile
        assertEquals("that start ended Play's session", 1, player.stopCount)
        after(2_000)
        assertEquals("the stale stop stops nothing", 1, player.stopCount)
        assertTrue(player.playing)
    }

    @Test
    fun `a short tune's tick is stopped in its own time`() = runTest(dispatcher) {
        val vm = countingViewModel(n(60, 1))
        repeat(4) { tick(it) }
        after(2_000)
        assertFalse(vm.current.isPlaying)
        assertEquals(1, player.stopCount)
        assertNull(player.playback.value)
    }

    @Test
    fun `with the bell on Play ends a metronome ticking on its tab, with it off it ticks on`() = runTest(dispatcher) {
        storeTune(listOf(q(60), q(62)))
        val vm = viewModel()
        runCurrent()
        player.start(MetronomeConfig(), MetronomePlayer.Owner.METRONOME)
        vm.togglePlayback()
        runCurrent()
        assertEquals(MetronomePlayer.Owner.RUN, player.playback.value?.owner)
        vm.stopRun()
        runCurrent()
        vm.setTick(false)
        player.start(MetronomeConfig(), MetronomePlayer.Owner.METRONOME)
        val attempts = player.attempts
        vm.togglePlayback()
        runCurrent()
        assertEquals("no session of Play's", attempts, player.attempts)
        assertEquals(MetronomePlayer.Owner.METRONOME, player.playback.value?.owner)
    }

    @Test
    fun `a tune of rests counts in too, and plays its silence`() = runTest(dispatcher) {
        val vm = countingViewModel(rest(QUARTER))
        assertEquals(Playing(0, stone = 0), vm.current.playing)
        repeat(4) { tick(it) }
        after(500)
        assertEquals("the rest's own time", Playing(0), vm.current.playing)
        assertTrue(tonePlayer.notesOn.isEmpty())
        after(500)
        assertFalse(vm.current.isPlaying)
        assertEquals(1, logger.events("flute.play_done").size)
    }

    // ---- The final review of Play's count-in (2026-11-28) ----

    /** What `ViewModelStore.clear()` does to it. */
    private fun FluteViewModel.cleared() {
        androidx.lifecycle.ViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(this)
    }

    @Test
    fun `a view model cleared while Play's last tick still rings stops the tick`() = runTest(dispatcher) {
        val vm = countingViewModel(n(60, 1))
        repeat(3) { tick(it) }
        tick(3, inMs = 900) // its stop is due after the short tune is over
        after(700)
        assertFalse(vm.current.isPlaying)
        assertEquals(0, player.stopCount)
        vm.cleared()
        assertEquals("no silent session is left holding the sound", 1, player.stopCount)
        assertNull(player.playback.value)
    }

    @Test
    fun `a view model cleared in Play's count-in stops the tick`() = runTest(dispatcher) {
        val vm = countingViewModel()
        tick(0)
        vm.cleared()
        assertEquals(1, player.stopCount)
        after(5_000)
        assertTrue(tonePlayer.notesOn.isEmpty())
    }

    @Test
    fun `Stop before the first click hops nothing, on a phone's main dispatcher too`() = runTest(dispatcher) {
        // A phone's main dispatcher resumes a waiting coroutine at once; the tests' standard one queues it, and hid this.
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        storeTune(listOf(q(60), q(62)))
        val vm = viewModel()
        vm.togglePlayback()
        assertEquals(Playing(0, stone = 0), vm.current.playing)
        val pulse = vm.current.beatPulse
        vm.stopRun()
        assertNull(vm.current.playing)
        assertEquals("Stop is no click: no hop", pulse, vm.current.beatPulse)
        assertEquals(1, player.stopCount)
    }

    @Test
    fun `a tick that dies between two stones keeps the stone's own time`() = runTest(dispatcher) {
        val vm = countingViewModel()
        tick(0)
        tick(1)
        after(450)
        player.simulateEngineStop()
        runCurrent()
        after(49)
        assertEquals(Playing(0, stone = 1), vm.current.playing)
        after(1)
        assertEquals("a click after the stone before, not after the tick died", Playing(0, stone = 2), vm.current.playing)
        after(500)
        assertEquals(Playing(0, stone = 3), vm.current.playing)
        after(500)
        assertEquals(listOf(on(60)), tonePlayer.notesOn)
    }

    @Test
    fun `whatever ends Play in its count-in stops its tick at once, and once`() = runTest(dispatcher) {
        val ways: List<Pair<String, FluteViewModel.() -> Unit>> = listOf(
            "the pill" to { togglePlayback() },
            "Stop" to { stopRun() },
            "a key" to { onKeyPressed(2); onKeyReleased(2) },
            "the sponge" to { eraseLast() },
            "the shelf" to { openSlots() },
            "the speed panel" to { openSpeed() },
            "leaving the tab" to { leaveTab() },
        )
        for ((name, way) in ways) {
            val vm = countingViewModel()
            tick(0)
            val stops = player.stopCount
            vm.way()
            runCurrent()
            assertFalse(name, vm.current.isPlaying)
            assertEquals("$name stops the tick", stops + 1, player.stopCount)
            assertNull(name, player.playback.value)
            after(3_000)
            assertEquals("$name: and nothing stops it again", stops + 1, player.stopCount)
        }
    }

    @Test
    fun `in six eight the count-in is six ticks, a stone each`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 120, timeSignature = TimeSignature.SIX_EIGHT)
        store.scores[0] = score(n(60, 6), n(62, 6), time = TimeSignature.SIX_EIGHT, tempo = 120)
        val vm = viewModel()
        runCurrent()
        vm.togglePlayback()
        runCurrent()
        assertEquals(6, player.started.single().sounding)
        assertEquals(6, vm.current.stones)
        for (click in 0..5) {
            tick(click, beats = 6)
            assertEquals(Playing(0, stone = click), vm.current.playing)
        }
        after(499)
        assertTrue(tonePlayer.notesOn.isEmpty())
        after(1)
        assertEquals(listOf(on(60)), tonePlayer.notesOn)
    }

    @Test
    fun `Listen to me tapped right after a short Play keeps its own tick`() = runTest(dispatcher) {
        val vm = countingViewModel(n(60, 1))
        repeat(3) { tick(it) }
        tick(3, inMs = 900) // Play's tick is due to be stopped after the tune is over
        after(700)
        assertFalse(vm.current.isPlaying)
        vm.startListening()
        runCurrent()
        assertTrue(vm.current.isListening)
        val run = player.lastSession
        assertEquals("the run's start ended Play's session", 1, player.stopCount)
        after(1_000) // Play's stop comes due
        assertTrue("the run goes on", vm.current.isListening)
        assertEquals("Play's late stop stops no run", 1, player.stopCount)
        assertEquals(run, player.playback.value?.sessionId)
        vm.stopRun()
    }

    @Test
    fun `the speed panel stops Play's count-in and its tick`() = runTest(dispatcher) {
        val vm = countingViewModel()
        tick(0)
        tick(1)
        vm.openSpeed()
        runCurrent()
        assertFalse(vm.current.isPlaying)
        assertEquals(1, player.stopCount)
        assertEquals("speed", logger.events("flute.stop").single()["reason"])
    }

    @Test
    fun `stop ends playback at once`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100.milliseconds)
        vm.togglePlayback()
        assertFalse(vm.current.isPlaying)
        assertNull(tonePlayer.sounding)
        assertEquals(1, logger.events("flute.stop").size)
        val notesOn = tonePlayer.notesOn.size
        advanceTimeBy(5.seconds)
        assertEquals(notesOn, tonePlayer.notesOn.size)
    }

    @Test
    fun `a press during playback stops it and plays the key`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100.milliseconds)
        vm.onKeyPressed(2) // E, in the octave already chosen: the key itself stops the playback, not a pill before it
        assertFalse(vm.current.isPlaying)
        assertEquals(on(64), tonePlayer.sounding)
        assertEquals(3, vm.current.tune.size)
        assertEquals(2, vm.current.heldIndex)
    }

    @Test
    fun `erase during playback stops it first`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100.milliseconds)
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
        play(vm)
        advanceTimeBy(100.milliseconds)
        vm.leaveTab()
        assertFalse(vm.current.isPlaying)
        assertNull(tonePlayer.sounding)
        assertEquals(2, tonePlayer.closeCount)
        assertEquals(1, vm.current.tune.size)
    }

    @Test
    fun `stop says why`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100.milliseconds)
        vm.togglePlayback()
        assertEquals("pill", logger.events("flute.stop").single()["reason"])
        vm.togglePlayback()
        advanceTimeBy(100.milliseconds)
        vm.onKeyPressed(2) // E, in the octave already chosen
        assertEquals("key", logger.events("flute.stop")[1]["reason"])
        vm.onKeyReleased(2)
        vm.togglePlayback()
        advanceTimeBy(100.milliseconds)
        vm.eraseLast()
        assertEquals("erase", logger.events("flute.stop")[2]["reason"])
    }

    @Test
    fun `leaving the tab mid-playback logs why it stopped`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100.milliseconds)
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
        advanceTimeBy(100.milliseconds)
        vm.onKeyPressed(vm.key(67)) // a finger lands on the same key before the activation's beat is up
        advanceTimeBy(501.milliseconds)
        assertEquals(67, vm.current.held?.midi)
        assertEquals(0, tonePlayer.offCount)
        assertEquals(2, vm.current.tune.size)
    }

    @Test
    fun `activating a key sounds it for one beat and adds a quarter note`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onKeyActivated(vm.key(67))
        assertEquals(on(67), tonePlayer.sounding)
        advanceTimeBy((ScoreWriter.TAP_MS - 1).milliseconds) // one beat of the writing pace
        assertEquals(0, tonePlayer.offCount)
        advanceTimeBy(2.milliseconds)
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
        advanceTimeBy((growAt[2] + 1).milliseconds)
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
        play(vm)
        assertEquals(0, vm.current.playing?.index)
        advanceTimeBy(501.milliseconds)
        assertEquals(1, vm.current.playing?.index)
        assertNull(tonePlayer.sounding)
        assertTrue(vm.current.restLit)
        assertNull(vm.current.litLetter)
        assertEquals(1, vm.current.litIndex)
        advanceTimeBy(998.milliseconds) // a half rest: two whole beats of silence, no gap to take out
        assertEquals(1, vm.current.playing?.index)
        assertEquals(3, tonePlayer.notesOn.size) // the two taps, then c1 played back: nothing for the rest
        advanceTimeBy(2.milliseconds)
        assertEquals(3, vm.current.playing?.index) // the breath took no time
        assertEquals(on(67), tonePlayer.sounding)
        assertFalse(vm.current.restLit)
        advanceTimeBy(500.milliseconds)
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
        advanceTimeBy((ScoreWriter.TAP_MS + 1).milliseconds)
        assertFalse(vm.current.held?.isRest == true)
        assertEquals(listOf(rest(QUARTER)), vm.current.tune)
        assertTrue(tonePlayer.notesOn.isEmpty())
    }

    @Test
    fun `activating the rest key again adds another quarter to the silence`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onRestActivated()
        clock.now += ScoreWriter.TAP_MS
        advanceTimeBy((ScoreWriter.TAP_MS + 1).milliseconds)
        clock.now += 1_000 // a screen reader's second double tap, far past the window: a hold of its own (2026-12-13)
        vm.onRestActivated()
        clock.now += ScoreWriter.TAP_MS
        advanceTimeBy((ScoreWriter.TAP_MS + 1).milliseconds)
        assertFalse(vm.current.held?.isRest == true)
        assertEquals(listOf(rest(HALF)), vm.current.tune)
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
        play(vm)
        advanceTimeBy(501.milliseconds)
        assertEquals(1, vm.current.playing?.index) // the eighth lasted one click
        advanceTimeBy(1.seconds)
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
        advanceTimeBy((ScoreWriter.TAP_MS - 1).milliseconds)
        assertEquals(67, vm.current.held?.midi)
        advanceTimeBy(2.milliseconds)
        assertEquals(listOf(note(67, QUARTER)), vm.current.tune)
    }

    @Test
    fun `the knob hops on every beat of the playing tune and stops with it`() = runTest(dispatcher) {
        val vm = playingViewModel()
        assertEquals(countedIn + 1L, vm.current.beatPulse) // the first beat, with the first note
        advanceTimeBy(499.milliseconds)
        assertEquals(countedIn + 1L, vm.current.beatPulse)
        advanceTimeBy(1.milliseconds)
        runCurrent() // advanceTimeBy stops short of the tasks due at its end
        assertEquals(countedIn + 2L, vm.current.beatPulse) // 500 ms: a beat at 120
        advanceTimeBy(500.milliseconds)
        runCurrent()
        assertEquals(countedIn + 3L, vm.current.beatPulse)
        advanceTimeBy(5.seconds) // the tune is 1500 ms long
        assertFalse(vm.current.isPlaying)
        val afterEnd = vm.current.beatPulse
        advanceTimeBy(5.seconds)
        assertEquals(afterEnd, vm.current.beatPulse)
    }

    @Test
    fun `stop ends the hops too`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100.milliseconds)
        vm.togglePlayback()
        val stopped = vm.current.beatPulse
        advanceTimeBy(5.seconds)
        assertEquals(stopped, vm.current.beatPulse)
    }

    @Test
    fun `in six eight the knob hops on every click`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 120, timeSignature = TimeSignature.SIX_EIGHT)
        val vm = viewModel()
        vm.tap(60, half) // a half note: four clicks
        play(vm)
        assertEquals(countedIn + 1L, vm.current.beatPulse)
        advanceTimeBy(500.milliseconds) // one click is an eighth, 500 ms
        runCurrent()
        assertEquals(countedIn + 2L, vm.current.beatPulse)
        advanceTimeBy(500.milliseconds)
        runCurrent()
        assertEquals(countedIn + 3L, vm.current.beatPulse)
    }

    @Test
    fun `on a long note the animal goes on a beat with each click, from the note's head`() = runTest(dispatcher) {
        val vm = playingViewModel() // c1 a quarter, g1 a half note, 500 ms a click
        assertEquals(0, vm.current.playing?.index)
        assertEquals(0, vm.current.playing?.at?.sixteenths)
        advanceTimeBy(500.milliseconds)
        runCurrent()
        assertEquals(1, vm.current.playing?.index) // the half note begins on a click, over its head
        assertEquals(0, vm.current.playing?.at?.sixteenths)
        assertEquals(countedIn + 2L, vm.current.beatPulse)
        advanceTimeBy(500.milliseconds)
        runCurrent()
        assertEquals(1, vm.current.playing?.index) // its second beat: a hop to the next place, not the same one
        assertEquals(4, vm.current.playing?.at?.sixteenths)
        assertEquals(countedIn + 3L, vm.current.beatPulse)
        // The note still sounds past its last click and ends a short gap (80 ms) before the step does.
        assertEquals(on(67), tonePlayer.sounding)
        advanceTimeBy(419.milliseconds)
        runCurrent()
        assertEquals(on(67), tonePlayer.sounding)
        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertNull(tonePlayer.sounding)
    }

    @Test
    fun `in six eight a quarter note is two clicks, two places`() = runTest(dispatcher) {
        settings.config = MetronomeConfig(bpm = 120, timeSignature = TimeSignature.SIX_EIGHT)
        val vm = viewModel()
        vm.tap(60, half) // a half note: four clicks of an eighth
        play(vm)
        val places = mutableListOf(vm.current.playing?.at?.sixteenths)
        repeat(3) {
            advanceTimeBy(500.milliseconds)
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
        play(vm)
        assertEquals(countedIn + 1L, vm.current.beatPulse)
        advanceTimeBy(250.milliseconds)
        runCurrent()
        assertEquals(1, vm.current.playing?.index)
        assertEquals(0, vm.current.playing?.at?.sixteenths)
        assertEquals(countedIn + 1L, vm.current.beatPulse) // half way through the beat: no click
        advanceTimeBy(250.milliseconds)
        runCurrent()
        assertEquals(2, vm.current.playing?.index)
        assertEquals(countedIn + 2L, vm.current.beatPulse)
    }

    @Test
    fun `Play's first hop waits for the first beat`() = runTest(dispatcher) {
        store.scores[0] = score(n(60, 2), n(62, 4), n(64, 4), pickup = Duration.EIGHTH) // at 100: an eighth is 300 ms
        val vm = viewModel()
        runCurrent()
        play(vm)
        assertEquals(0, vm.current.playing?.index)
        assertEquals("the pickup's eighth stands off the beat: no hop", countedIn, vm.current.beatPulse)
        advanceTimeBy(300.milliseconds)
        runCurrent()
        assertEquals(1, vm.current.playing?.index)
        assertEquals("the bar's first beat", countedIn + 1L, vm.current.beatPulse)
    }

    @Test
    fun `opening the speed panel stops playback and says why`() = runTest(dispatcher) {
        val vm = playingViewModel()
        advanceTimeBy(100.milliseconds)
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
        advanceTimeBy(180.milliseconds)
        vm.onKeyReleased(4) // the touch screen reported the hold as over: a cancel or a bounce
        assertEquals(listOf(note(67, EIGHTH)), vm.current.tune)
        clock.now += 20
        advanceTimeBy(20.milliseconds)
        vm.onKeyPressed(vm.key(67)) // and the same finger as down again
        assertEquals(on(67), tonePlayer.sounding)
        assertEquals(67, vm.current.held?.midi)
        assertEquals(0, vm.current.heldIndex)
        assertEquals(listOf(note(67, EIGHTH)), vm.current.tune) // still the one note
        advanceTimeBy((growAt[1] - 200).milliseconds) // ¾ of a beat after the first press: the hold grows from where it was
        runCurrent()
        assertEquals(QUARTER, vm.current.tune[0].length)
        clock.now += half - 200 // a half note's hold all told
        advanceTimeBy((half - growAt[1]).milliseconds)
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
    fun `the rest key pressed again after a pause adds a hold of its own to its rest`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.rest(180) // an eighth rest
        clock.now += 500 // far past HOLD_REJOIN_MS: a hold of its own (since 2026-12-13), added to the silence
        advanceTimeBy(500.milliseconds)
        vm.onRestPressed()
        assertTrue(vm.current.held?.isRest == true)
        assertEquals(0, vm.current.heldIndex)
        assertEquals("still the one silence, a sixteenth longer", listOf(s(2 + 1)), vm.current.tune)
        advanceTimeBy((growAt[1] + 1).milliseconds) // the new hold grows from a sixteenth: a quarter at ¾ of a beat
        runCurrent()
        assertEquals(listOf(s(2 + 4)), vm.current.tune)
        clock.now += quarter
        vm.onRestReleased()
        assertEquals(listOf(s(2 + 4)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        assertTrue(logger.events("flute.rejoin").isEmpty())
        assertEquals(listOf(180L, quarter), logger.events("flute.rest").map { it["heldMs"] })
    }

    @Test
    fun `a whole rest pressed again after a pause comes out longer`() {
        val vm = viewModel()
        vm.rest(hold(WHOLE))
        clock.now += quarter
        vm.rest(quarter)
        assertEquals("never shorter: a hold of its own, added", listOf(s(16 + 4)), vm.current.tune)
        assertTrue(logger.events("flute.rejoin").isEmpty())
        vm.onBreath()
        clock.now += 60
        vm.rest(180)
        assertEquals(listOf(s(16 + 4), Breath, rest(EIGHTH)), vm.current.tune)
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

    // ---- Your turn on the beat (since 2026-11-27): the run's own tick, the animal on it ----

    // At the default 120 a minute in 4/4 a click is 500 ms and the count-in a bar of four clicks, 2000 ms. With no click
    // measured (no clicks told, or frames with no time of their own) the run takes the count-in's first click to be heard
    // as it starts: its timeline is the frames' hops added up from 0, and a note played on its beat is on its time.

    /** The frames emitted to the view model listening now, in ms on its run's timeline ([listeningViewModel] starts it at 0). */
    private var heardMs = 0.0

    private fun TestScope.emit(frame: PitchFrame) {
        engine.frames.tryEmit(frame)
        heardMs += frame.hopMs
        runCurrent()
    }

    /** Frames sounding [midi] (null: silence), each a hop, while the next one's middle lies before [ms] on the run's timeline. */
    private fun TestScope.until(ms: Double, midi: Int?) {
        while (heardMs + PitchFrame.DEFAULT_HOP_MS / 2 < ms) emit(midi?.let(::pitched) ?: silent)
    }

    /** Where click [click] of the run falls on its timeline, in ms: click 0 is the count-in's first, click 4 the tune's first beat. */
    private fun at(click: Double) = click * 500.0

    /**
     * The child plays quarters [midis] on their beats from the tune's first (null: nothing in that beat), each sounded to
     * 60 ms before the next beat, after the count-in's silence; then [after] clicks of silence.
     */
    private fun TestScope.onBeat(vararg midis: Int?, after: Double = 1.0) {
        until(at(4.0), null)
        midis.forEachIndexed { i, midi ->
            until(at(4.0 + i) + 440, midi)
            until(at(5.0 + i), null)
        }
        until(at(4.0 + midis.size + after), null)
    }

    /** A view model with [items] as its tune (c1 d1 e1 by default), listening. */
    private fun TestScope.listeningViewModel(vararg items: LineItem = arrayOf(q(60), q(62), q(64))): FluteViewModel {
        storeTune(items.toList())
        heardMs = 0.0
        return viewModel().apply {
            startListening()
            runCurrent()
        }
    }

    /** Click [n] of [session] (the newest by default) at 120 in a bar of [beats] (4/4 unless said), heard [inMs] from now by the phone's clock. */
    private fun click(n: Int, inMs: Long = 0, session: Long = player.lastSession, beats: Int = 4) = BeatEvent(
        ClickEvent(
            frame = n * 24_000L, strength = if (n % beats == 0) BeatStrength.STRONG else BeatStrength.WEAK,
            beatIndex = n % beats, barIndex = (n / beats).toLong(),
        ),
        audibleAtNanos = System.nanoTime() + inMs * 1_000_000,
        sessionId = session,
    )

    /** The tick's click [n] is queued, to be heard [inMs] on. */
    private fun TestScope.tick(n: Int, inMs: Long = 0, session: Long = player.lastSession, beats: Int = 4) {
        player.events.tryEmit(click(n, inMs, session, beats))
        runCurrent()
    }

    /** A frame of silence the microphone took at [nanos] by the phone's clock. */
    private fun capturedAt(nanos: Long) = silent.copy(capturedAtNanos = nanos)

    // Since 2026-12-10 (plan Task 11): the run's tick waits through each fermata's hold, a place the timetable gives,
    // counted from the session's first click, the count-in's too. Play's count-in tick has none: Play holds by itself.
    @Test
    fun `Your turn's tick waits through each fermata's hold, and Play's count-in has none`() = runTest(dispatcher) {
        storeTune(listOf(q(60), q(62).copy(marks = Marks(fermata = true)), q(64)))
        val vm = viewModel()
        vm.setBpm(90)
        vm.startListening()
        runCurrent()
        // d's hold is a click, two clicks into the tune, after the count-in's four.
        assertEquals(listOf(ClickHold(6.0, 60_000.0 / 90)), player.started.single().holds)
        vm.stopRun()
        runCurrent()
        vm.togglePlayback()
        runCurrent()
        assertEquals(MetronomePlayer.Owner.RUN, player.started.last().owner)
        assertEquals(2, player.started.size)
        assertEquals(emptyList<ClickHold>(), player.started.last().holds)
    }

    @Test
    fun `Listen to me starts the tick for the run, from beat one`() = runTest(dispatcher) {
        storeTune(listOf(q(60), q(62), q(64)))
        val vm = viewModel()
        vm.setBpm(90)
        vm.startListening()
        runCurrent()
        assertEquals(
            FakeMetronomePlayer.Started(MetronomeConfig(90, TimeSignature.FOUR_FOUR), MetronomePlayer.Owner.RUN, audible = true),
            player.started.single(),
        )
        assertTrue(vm.current.isListening)
        assertTrue(vm.current.isRunning)
        assertEquals("the microphone is open", 1, engine.subscriptions)
        assertTrue(vm.current.marks.isEmpty())
        val listen = logger.events("flute.listen").single()
        assertEquals(3, listen["notes"])
        assertEquals(4, listen["countIn"])
        assertEquals("beat", listen["run"])
        assertEquals(true, listen["tick"])
        assertEquals(Timetable.of(listOf(q(60), q(62), q(64)), Pulse(90)), recorder.beatStarted.single().timetable)
    }

    /** The voice rings its room for a second and more after a note: the microphone must not take it for the child. */
    @Test
    fun `Your turn starts on a hushed voice`() = runTest(dispatcher) {
        storeTune(listOf(q(60), q(62)))
        val vm = viewModel()
        vm.tap(67, 100) // a key let go: its room rings
        assertEquals(0, tonePlayer.hushCount)
        vm.startListening()
        runCurrent()
        assertTrue(vm.current.isListening)
        assertEquals(1, tonePlayer.hushCount)
    }

    /** A key still down when the run starts is let go first and hushed after: a hush before the note off would leave the note's room to ring. */
    @Test
    fun `a key held when Your turn starts is let go and then hushed`() = runTest(dispatcher) {
        storeTune(listOf(q(60), q(62)))
        val vm = viewModel()
        vm.onKeyPressed(vm.key(67))
        vm.startListening()
        runCurrent()
        assertTrue(vm.current.isListening)
        assertEquals(listOf("on", "off", "hush"), tonePlayer.asked)
    }

    /** The run's tick opens the session the microphone's frames go into: the voice is quiet before it is even asked for. */
    @Test
    fun `the voice is hushed before the run's tick is asked for`() = runTest(dispatcher) {
        storeTune(listOf(q(60)))
        val vm = viewModel()
        var ticksAskedAtHush = -1
        tonePlayer.onHush = { ticksAskedAtHush = player.attempts }
        vm.startListening()
        runCurrent()
        assertTrue(vm.current.isListening)
        assertEquals("no tick had been asked for when the voice was hushed", 0, ticksAskedAtHush)
        assertEquals(1, player.attempts)
    }

    /** Play's notes, a key let go and a tapped note all end as a flute's do, their rooms ringing on: only silence that is wanted is a hush. */
    @Test
    fun `a note's own end never hushes`() = runTest(dispatcher) {
        val vm = playingViewModel() // two keys let go, and Play
        after(5_000) // the tune, a quarter and a half note at 120, is over
        assertFalse(vm.current.isPlaying)
        val offs = tonePlayer.offCount
        assertTrue(offs > 0)
        vm.onStepTapped(1) // a tapped note sounds for its written length
        after(5_000)
        assertEquals("the tapped note was let go at its end", offs + 1, tonePlayer.offCount)
        assertEquals(0, tonePlayer.hushCount)
    }

    @Test
    fun `a metronome ticking is taken over`() = runTest(dispatcher) {
        storeTune(listOf(q(60), q(62)))
        val vm = viewModel()
        player.start(MetronomeConfig(), MetronomePlayer.Owner.METRONOME)
        vm.startListening()
        runCurrent()
        assertEquals(listOf(MetronomePlayer.Owner.METRONOME, MetronomePlayer.Owner.RUN), player.started.map { it.owner })
        assertEquals("the tab's session was ended first", 1, player.stopCount)
        assertEquals(MetronomePlayer.Owner.RUN, player.playback.value?.owner)
        assertTrue("the tab's session ending is not the run's", vm.current.isListening)
        assertTrue(logger.events("flute.listen_stop").isEmpty())
    }

    @Test
    fun `no tick, no run`() = runTest(dispatcher) {
        storeTune(listOf(q(60)))
        player.refuseStart = true
        val vm = viewModel()
        vm.startListening()
        runCurrent()
        assertFalse(vm.current.isListening)
        assertEquals("the microphone stays closed", 0, engine.subscriptions)
        val refused = logger.events("flute.listen_refused").single()
        assertEquals("tick", refused["reason"])
        assertEquals('w', refused.level)
        assertEquals("the session saw the refusal, and closed with no marks", 1, recorder.beatStarted.size)
        assertEquals(listOf(emptyMap<Int, StepMark>()), recorder.ended)
        assertTrue(logger.events("flute.listen").isEmpty())
        // Gate 4 (the user, 2026-11-27): the metronome tab's own line, "the sound is busy", once.
        assertTrue("the screen is told the sound is busy", vm.current.soundBusy)
        vm.dismissSoundBusy()
        assertFalse(vm.current.soundBusy)
    }

    @Test
    fun `a click reaches the run and the session with the clocks' time`() = runTest(dispatcher) {
        listeningViewModel()
        val captured = System.nanoTime()
        emit(capturedAt(captured))
        player.events.tryEmit(click(0).copy(audibleAtNanos = captured + 20_000_000))
        runCurrent()
        val (n, clockMs) = recorder.clicks.single()
        assertEquals(0, n)
        assertEquals("the frame's end on the timeline and 20 ms on", PitchFrame.DEFAULT_HOP_MS + 20.0, clockMs!!, 1e-9)
    }

    @Test
    fun `a click is numbered by its bar and its beat`() = runTest(dispatcher) {
        listeningViewModel()
        tick(5)
        assertEquals(5, recorder.clicks.single().first)
    }

    @Test
    fun `a frame with no time gives a click none`() = runTest(dispatcher) {
        listeningViewModel()
        emit(silent)
        tick(0)
        assertEquals(listOf<Pair<Int, Double?>>(0 to null), recorder.clicks)
    }

    @Test
    fun `a click before the first frame gives none`() = runTest(dispatcher) {
        listeningViewModel()
        tick(0)
        assertEquals(listOf<Pair<Int, Double?>>(0 to null), recorder.clicks)
    }

    @Test
    fun `Bluetooth gives a click none`() = runTest(dispatcher) {
        route.bluetooth = true
        listeningViewModel()
        emit(capturedAt(System.nanoTime()))
        tick(0)
        assertEquals(listOf<Pair<Int, Double?>>(0 to null), recorder.clicks)
    }

    @Test
    fun `the switch is kept and logged`() = runTest(dispatcher) {
        val vm = viewModel()
        assertTrue("on unless switched off", vm.current.tick)
        vm.setTick(false)
        assertFalse(settings.listenTick)
        assertFalse(vm.current.tick)
        val line = logger.events("flute.tick").single()
        assertEquals(false, line["on"])
        assertEquals('d', line.level)
        assertFalse("a new screen reads it", viewModel().current.tick)
    }

    @Test
    fun `switched off the run's session is silent and the animal still hops`() = runTest(dispatcher) {
        storeTune(listOf(q(60), q(62)))
        val vm = viewModel()
        vm.setTick(false)
        vm.startListening()
        runCurrent()
        assertFalse(player.started.single().audible)
        assertEquals(false, logger.events("flute.listen").single()["tick"])
        assertFalse("no tick under the run's frames", recorder.beatStarted.single().tickHeard)
        assertEquals("the microphone is open", 1, engine.subscriptions)
        val pulse = vm.current.beatPulse
        tick(0)
        tick(1)
        assertEquals(pulse + 2, vm.current.beatPulse)
    }

    @Test
    fun `switched off the clocks time the clicks even on Bluetooth`() = runTest(dispatcher) {
        route.bluetooth = true
        storeTune(listOf(q(60)))
        heardMs = 0.0
        val vm = viewModel()
        vm.setTick(false)
        vm.startListening()
        runCurrent()
        emit(capturedAt(System.nanoTime()))
        tick(0)
        assertNotNull(recorder.clicks.single().second)
    }

    @Test
    fun `the animal hops when a click is heard, not when it is queued`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        val pulse = vm.current.beatPulse
        tick(0, inMs = 30)
        assertEquals(pulse, vm.current.beatPulse)
        assertEquals("the run is told at once", 1, recorder.clicks.size)
        advanceTimeBy(20.milliseconds)
        runCurrent()
        assertEquals(pulse, vm.current.beatPulse)
        advanceTimeBy(15.milliseconds)
        runCurrent()
        assertEquals(pulse + 1, vm.current.beatPulse)
    }

    @Test
    fun `through the count-in it steps a stone a click, and beat one lands on the first note`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        val pulse = vm.current.beatPulse
        assertEquals(4, vm.current.stones)
        for (click in 0..3) {
            tick(click)
            assertEquals(Place(0, Duration.ZERO, stone = click), vm.current.beatPlace)
            assertNull("no ring before beat one", vm.current.litIndex)
        }
        assertEquals(pulse + 4, vm.current.beatPulse)
        assertEquals(0, vm.current.animalIndex)
        tick(4)
        assertEquals(Place(0, Duration.ZERO), vm.current.beatPlace)
        assertEquals(0, vm.current.litIndex)
    }

    @Test
    fun `then it stands where the tick is`() = runTest(dispatcher) {
        val vm = listeningViewModel(n(60, 8), q(62))
        repeat(6) { tick(it) }
        assertEquals("the half note's second beat", 0, vm.current.animalIndex)
        assertEquals(Duration(4), vm.current.animalAt)
        tick(6)
        assertEquals(1, vm.current.animalIndex)
        assertEquals(Duration.ZERO, vm.current.animalAt)
    }

    @Test
    fun `a frame does not move the animal`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        repeat(5) { tick(it) }
        val pulse = vm.current.beatPulse
        val place = vm.current.beatPlace
        until(at(6.0), 60) // frames over the time of two more clicks, none told
        assertEquals(pulse, vm.current.beatPulse)
        assertEquals(place, vm.current.beatPlace)
        assertEquals(0, vm.current.animalIndex)
    }

    @Test
    fun `before a click is heard the animal waits on the first stone, whatever the frames`() = runTest(dispatcher) {
        // Since 2026-11-28 the animal's place is the tick's alone. A click heard more than a bar after the run began (a
        // Bluetooth speaker at a quick two in a bar) once let the frames walk the animal on, and the click then hopped it back.
        val vm = listeningViewModel()
        assertEquals("from the run's start, the first stone", Place(0, Duration.ZERO, stone = 0), vm.current.beatPlace)
        until(at(5.5), null) // frames into the second note's time, and no click told
        assertEquals(Place(0, Duration.ZERO, stone = 0), vm.current.beatPlace)
        assertEquals(0, vm.current.animalIndex)
        assertNull("on a stone nothing is ringed", vm.current.litIndex)
    }

    @Test
    fun `a click of a session that has ended moves nothing`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        tick(0, inMs = 30)
        vm.stopRun()
        val pulse = vm.current.beatPulse
        advanceTimeBy(40.milliseconds)
        runCurrent()
        assertEquals("heard after the run stopped: no hop", pulse, vm.current.beatPulse)
        val ended = player.lastSession
        vm.startListening()
        runCurrent()
        tick(1, session = ended)
        assertEquals(pulse, vm.current.beatPulse)
        assertEquals("only the first run's click", 1, recorder.clicks.size)
    }

    @Test
    fun `a mark given goes to the state, the log and the session`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        onBeat(65, 62, after = 2.0) // f where c is written, then d; e not yet due
        assertTrue(vm.current.isListening)
        assertEquals(mapOf(0 to StepMark.OTHER, 1 to StepMark.FIRST_TRY), vm.current.marks)
        assertEquals(mapOf(0 to 65), vm.current.heardInstead)
        // A note heard is marked when its sound ends, one with nothing heard for it when its time is over: d before c.
        val given = logger.events("flute.given").associateBy { it["index"] }
        assertEquals(setOf(0, 1), given.keys)
        assertEquals("other", given.getValue(0)["mark"])
        assertEquals(65, given.getValue(0)["heard"])
        assertEquals("first_try", given.getValue(1)["mark"])
        assertEquals(62, given.getValue(1)["heard"])
        assertNull("not measured: no clicks were timed", given.getValue(1)["offMs"])
        assertEquals(
            setOf(MarkChange(0, StepMark.OTHER), MarkChange(1, StepMark.FIRST_TRY)),
            recorder.beatFrames.flatMap { it.given }.toSet(),
        )
    }

    @Test
    fun `the timing is told once, after the count-in`() = runTest(dispatcher) {
        listeningViewModel()
        until(at(3.5), null)
        assertTrue("not in the count-in", recorder.timings.isEmpty())
        until(at(6.0), null)
        assertEquals(listOf(BeatRun.Timing.NONE), recorder.timings)
        val none = logger.events("flute.timing").single()
        assertEquals("none", none["source"])
        assertNull(none["anchorMs"])
        assertTrue("the line says what the count-in measured of the tick, here nothing", "lagMs" in none.fields && none["lagMs"] == null)
        assertEquals(listOf<Double?>(null), recorder.lags)
        listeningViewModel()
        val captured = System.nanoTime()
        emit(capturedAt(captured))
        player.events.tryEmit(click(0).copy(audibleAtNanos = captured + 20_000_000))
        runCurrent()
        until(at(6.0), null)
        assertEquals(listOf(BeatRun.Timing.NONE, BeatRun.Timing.CLOCK), recorder.timings)
        val clock = logger.events("flute.timing").last()
        assertEquals("clock", clock["source"])
        assertEquals(PitchFrame.DEFAULT_HOP_MS + 20.0, clock["anchorMs"] as Double, 1e-9)
    }

    @Test
    fun `Listen to me asks the microphone for the finer frames its short notes are heard by`() = runTest(dispatcher) {
        listeningViewModel()
        assertEquals(listOf(true), engine.finerAsked)
    }

    // How late this phone hears its own tick (2026-12-02): a run starts from what earlier runs measured, and what it
    // hears of its own tick is kept for the next, across the app's starts.
    @Test
    fun `a run starts from what this phone's earlier runs measured of its tick`() = runTest(dispatcher) {
        settings.tickLag = 69.0
        listeningViewModel()
        assertEquals(69.0, recorder.beatStarted.single().tickLagMs)
        settings.tickLag = null
        listeningViewModel()
        assertNull(recorder.beatStarted.last().tickLagMs)
    }

    @Test
    fun `what a run hears of its own tick is kept for the next run`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        val began = System.nanoTime()
        // Every frame says when it was taken, so the clocks place each click; each click is found 70 ms after that.
        fun frameTo(ms: Double, clickAt: Double?) = silent.copy(capturedAtNanos = began + (ms * 1e6).toLong(), clickAtMs = clickAt)
        for (n in 1..6) {
            val clockMs = n * 500.0 // where the clocks put click n on the run's timeline
            while (heardMs + PitchFrame.DEFAULT_HOP_MS <= clockMs) emit(frameTo(heardMs + PitchFrame.DEFAULT_HOP_MS, null))
            player.events.tryEmit(click(n).copy(audibleAtNanos = began + (clockMs * 1e6).toLong()))
            runCurrent()
            val foundMs = clockMs + 70
            while (heardMs + PitchFrame.DEFAULT_HOP_MS <= foundMs) emit(frameTo(heardMs + PitchFrame.DEFAULT_HOP_MS, null))
            emit(frameTo(heardMs + PitchFrame.DEFAULT_HOP_MS, foundMs - heardMs))
        }
        assertNull("nothing is kept while the run goes on", settings.tickLag)
        vm.stopRun()
        runCurrent()
        assertEquals(70.0, settings.tickLag!!, 0.5)
    }

    @Test
    fun `a run that heard no tick keeps what was measured before`() = runTest(dispatcher) {
        settings.tickLag = 69.0
        val vm = listeningViewModel()
        until(at(6.0), null)
        vm.stopRun()
        runCurrent()
        assertEquals(69.0, settings.tickLag)
    }

    @Test
    fun `the timing is told again when the clocks come after the count-in`() = runTest(dispatcher) {
        listeningViewModel()
        until(at(4.0) + 100, null) // frames with no time of their own: no clock through the count-in
        assertEquals(listOf(BeatRun.Timing.NONE), recorder.timings)
        val captured = System.nanoTime()
        emit(capturedAt(captured))
        player.events.tryEmit(click(5).copy(audibleAtNanos = captured + 20_000_000))
        runCurrent()
        emit(silent)
        assertEquals(listOf(BeatRun.Timing.NONE, BeatRun.Timing.CLOCK), recorder.timings)
        assertEquals(listOf("none", "clock"), logger.events("flute.timing").map { it["source"] })
    }

    @Test
    fun `the tick dying ends the run`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        onBeat(60, after = 2.0)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), vm.current.marks)
        player.simulateEngineStop()
        runCurrent()
        assertFalse(vm.current.isListening)
        assertEquals("tick", logger.events("flute.listen_stop").single()["reason"])
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), recorder.ended.single())
        assertTrue("the marks go with the run (since 2026-12-11)", vm.current.marks.isEmpty())
        assertEquals("the session was gone: nothing to stop", 0, player.stopCount)
        assertEquals("the microphone is closed", 0, engine.frames.subscriptionCount.value)
    }

    /** A run ended by [ending] ends its tick, and the tick's end is not taken for its dying: one stop line, saying [reason]. */
    private fun TestScope.stopsTheTick(reason: String, ending: FluteViewModel.() -> Unit) {
        val vm = listeningViewModel()
        vm.ending()
        runCurrent()
        assertFalse(vm.current.isListening)
        assertEquals("the writing staff has no lead-in", 0, vm.current.stones)
        assertEquals(1, player.stopCount)
        assertNull(player.playback.value)
        assertEquals(listOf(reason), logger.events("flute.listen_stop").map { it["reason"] })
    }

    // Back while a run is on is the screen's Stop (`FluteActions.onStop`), the same call.
    @Test
    fun `Stop, and Back with it, stops the tick`() = runTest(dispatcher) { stopsTheTick("pill") { stopRun() } }

    @Test
    fun `the speed panel stops the tick`() = runTest(dispatcher) { stopsTheTick("speed") { openSpeed() } }

    @Test
    fun `a book stops the tick`() = runTest(dispatcher) { stopsTheTick("book") { openSlots() } }

    @Test
    fun `leaving the tab stops the tick`() = runTest(dispatcher) { stopsTheTick("leave") { leaveTab() } }

    @Test
    fun `the last note stops the tick`() = runTest(dispatcher) {
        val vm = listeningViewModel(q(60))
        onBeat(60)
        assertTrue("its screen stands, with no line too (since 2026-12-11)", vm.current.listening?.ended == true)
        assertNull(vm.current.often)
        assertEquals(1, player.stopCount)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), vm.current.marks)
        val done = logger.events("flute.listen_done").single()
        assertEquals(1, done["stars"])
        for (mark in listOf("retries", "high", "low", "short", "long", "tongued", "early", "late", "other", "nothing")) {
            assertEquals(mark, 0, done[mark])
        }
        assertNull(done["often"])
        assertTrue("Your turn on the beat has no speed line", listOf("bpm", "pairs", "knob", "speed").none { it in done.fields })
        assertTrue(logger.events("flute.listen_stop").isEmpty())
    }

    @Test
    fun `two silent bars stop the tick`() = runTest(dispatcher) {
        val vm = listeningViewModel(*Array<LineItem>(12) { q(60) })
        until(at(4.0 + 8.0) + 200, null)
        assertTrue("its screen stands (since 2026-12-11)", vm.current.listening?.ended == true)
        assertNull(vm.current.often)
        assertEquals("silent", logger.events("flute.listen_stop").single()["reason"])
        assertEquals(1, player.stopCount)
        assertTrue(logger.events("flute.listen_done").isEmpty())
    }

    @Test
    fun `the ended screen stands until Stop, with its line or none, and Stop takes its marks`() = runTest(dispatcher) {
        val vm = listeningViewModel() // c d e, and nothing is played
        until(at(4.0 + 3.0) + 1600, null) // the tune's time and the frames it waits after it
        assertEquals(Often.MISSED, vm.current.often)
        assertTrue("the line stands", vm.current.isListening)
        assertEquals("its tick is stopped", 1, player.stopCount)
        runCurrent()
        assertTrue("the end of its own tick does not close it", vm.current.isListening)
        assertTrue(logger.events("flute.listen_stop").isEmpty())
        assertEquals("its marks stand with it", 3, vm.current.marks.size)
        vm.stopRun()
        assertNull(vm.current.listening)
        assertEquals(true, logger.events("flute.listen_stop").single()["over"])
        assertTrue("Stop takes the marks: the first screen and Play show none", vm.current.marks.isEmpty())
        val played = listeningViewModel(q(60))
        onBeat(60)
        assertTrue("no line: the screen stands too", played.current.listening?.ended == true)
        assertNull(played.current.often)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), played.current.marks)
        played.stopRun()
        assertNull(played.current.listening)
        assertTrue(played.current.marks.isEmpty())
    }

    @Test
    fun `leaving the tab closes an ended run's screen`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        until(at(4.0 + 3.0) + 1600, null)
        assertTrue(vm.current.isListening)
        vm.leaveTab()
        assertFalse(vm.current.isListening)
        val stop = logger.events("flute.listen_stop").single()
        assertEquals("leave", stop["reason"])
        assertEquals(true, stop["over"])
        assertEquals(1, recorder.ended.size)
    }

    @Test
    fun `the room's floor is kept for the next run`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        until(300.0, 60)
        until(600.0, null) // silence with nothing sounding teaches the tracker the room's floor
        vm.stopRun()
        assertNull("the room had not been heard yet", recorder.beatStarted[0].floor)
        vm.startListening()
        runCurrent()
        assertEquals("the next run starts with the floor the last one left", 0f, recorder.beatStarted[1].floor)
    }

    @Test
    fun `stop, erase, the speed knob and leaving the tab end listening and say why`() = runTest(dispatcher) {
        fun ended(by: FluteViewModel.() -> Unit): Pair<FluteUiState, Any?> {
            logger.events.clear()
            val vm = listeningViewModel()
            onBeat(60, after = 2.0) // c marked when its time is over; the run goes on
            vm.by()
            runCurrent()
            return vm.current to logger.events("flute.listen_stop").single()["reason"]
        }
        val (stopped, pill) = ended { stopRun() }
        assertEquals("pill", pill)
        assertFalse(stopped.isListening)
        assertNull(stopped.listening)
        assertTrue("Stop takes the marks so far", stopped.marks.isEmpty())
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
        assertTrue(left.marks.isEmpty())
    }

    @Test
    fun `the piano is not chosen on an ended run's screen, and after Stop it writes with no marks left`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        onBeat(60, 62, 64) // the run ends by itself: its screen and its marks stand
        assertEquals(3, vm.current.marks.size)
        vm.onPart(Part.PIANO)
        assertEquals("refused while the run's screen stands", Part.FLUTE, vm.current.writing)
        vm.stopRun()
        assertTrue("Stop takes the marks (since 2026-12-11)", vm.current.marks.isEmpty())
        vm.onPart(Part.PIANO)
        vm.onKeyPressed(0)
        vm.onKeyReleased(0)
        assertEquals(1, vm.current.score.piano.notes.size)
        assertEquals(3, vm.current.tune.size)
    }

    @Test
    fun `Stop takes the heard notes' bubbles with the marks`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        onBeat(65, 62, after = 2.0) // f where c is written, then d
        assertEquals(mapOf(0 to 65), vm.current.heardInstead)
        vm.stopRun()
        assertTrue(vm.current.marks.isEmpty())
        assertTrue(vm.current.heardInstead.isEmpty())
    }

    @Test
    fun `any write to the tune ends the run and clears its marks`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        onBeat(60, after = 2.0)
        assertEquals(1, vm.current.marks.size)
        vm.onKeyPressed(vm.key(67)) // a key ends the run and writes
        assertTrue(vm.current.marks.isEmpty())
        vm.onKeyReleased(4)
        val finished = listeningViewModel()
        onBeat(65, 62, 64)
        assertEquals(3, finished.current.marks.size)
        assertEquals(mapOf(0 to 65), finished.current.heardInstead)
        finished.eraseLast()
        assertTrue(finished.current.marks.isEmpty())
        assertTrue(finished.current.heardInstead.isEmpty())
    }

    @Test
    fun `the sticker key closes an ended run's screen and takes its marks`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        onBeat(65, 62, 64) // the run ends by itself: its screen, its marks and the heard f's bubble stand
        assertEquals(3, vm.current.marks.size)
        assertEquals(mapOf(0 to 65), vm.current.heardInstead)
        vm.onStickers()
        assertTrue(vm.current.stickersOpen)
        assertNull(vm.current.listening)
        assertTrue(vm.current.marks.isEmpty())
        assertTrue(vm.current.heardInstead.isEmpty())
        assertEquals("key", logger.events("flute.listen_stop").single()["reason"])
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
        val starts = player.started.size
        val rests = viewModel()
        rests.startListening()
        runCurrent()
        assertFalse(rests.current.isListening)
        assertEquals(subscriptions, engine.subscriptions)
        assertEquals("no tick either", starts, player.started.size)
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
        assertEquals("the tick stops with it", 1, player.stopCount)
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
        vm.askingMic() // Listen to me asks first, always (`FluteScreen`); a no to no ask shows no card (`FluteViewsTest`)
        vm.onMicResult(false)
        assertTrue(vm.current.micDenied)
        assertEquals(false, logger.events("flute.mic").single()["granted"])
        vm.dismissMic()
        assertFalse(vm.current.micDenied)
        vm.askingMic() // the card's Yes asks again
        vm.onMicResult(true)
        runCurrent()
        assertTrue(vm.current.isListening)
        assertFalse(vm.current.micDenied)
    }

    @Test
    fun `settings are offered only when the phone will not ask again`() = runTest(dispatcher) {
        storeTune(listOf(q(60)))
        val vm = viewModel()
        vm.askingMic() // each answer follows an ask (`FluteScreen`)
        vm.onMicResult(granted = false, canAskAgain = true)
        assertTrue(vm.current.micDenied)
        assertFalse("the phone will ask again, so Yes is enough", vm.current.micBlocked)
        vm.askingMic()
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
        advanceTimeBy(100.milliseconds)
        playing.openSlots()
        assertFalse(playing.current.isPlaying)
        assertNull(tonePlayer.sounding)
        assertEquals("book", logger.events("flute.stop").single()["reason"])
        assertEquals(0, logger.events("flute.shelf_open").single()["book"])
        logger.events.clear()
        val listening = listeningViewModel()
        onBeat(60, after = 2.0) // c marked when its time is over; the run goes on
        listening.openSlots()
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
        vm.openSlots()
        assertNull(vm.current.held)
        assertNull(tonePlayer.sounding)
        vm.openBook(1)
        assertEquals(listOf(note(60, QUARTER)), store.scores[0].line.items)
        assertTrue(vm.current.isEmpty)
    }

    @Test
    fun `a switch closes an ended run's screen and takes its marks`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        onBeat(60, 62, 64) // the run ends by itself: its screen and its marks stand
        assertEquals(3, vm.current.marks.size)
        vm.openBook(1)
        assertNull(vm.current.listening)
        assertTrue(vm.current.marks.isEmpty())
        val stop = logger.events("flute.listen_stop").single()
        assertEquals("book", stop["reason"])
        assertEquals(true, stop["over"])
    }

    @Test
    fun `a switch while listening ends it with the reason book`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        onBeat(60, after = 2.0) // c marked when its time is over; the run goes on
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
    fun `listening starts the recorder with the tune and its timetable before the microphone and the log line`() = runTest(dispatcher) {
        var subscriptionsAtStart = -1
        var listenLinesAtStart = -1
        var ticksAtStart = -1
        recorder.onStart = {
            subscriptionsAtStart = engine.subscriptions
            listenLinesAtStart = logger.events("flute.listen").size
            ticksAtStart = player.started.size
        }
        listeningViewModel(q(60), rest(QUARTER), q(62))
        val start = recorder.beatStarted.single()
        assertEquals(listOf(q(60), rest(QUARTER), q(62)), start.tune)
        val config = settings.loadMetronomeConfig()
        assertEquals(Timetable.of(start.tune, Pulse(config.bpm, config.timeSignature)), start.timetable)
        assertNull("the room has not been heard yet", start.floor)
        assertTrue("the tick is on unless switched off", start.tickHeard)
        assertEquals("the first hop must be in the audio", 0, subscriptionsAtStart)
        assertEquals("the flute.listen line must be in the session", 0, listenLinesAtStart)
        assertEquals("the tick's metronome.start line must be in the session (the final review)", 0, ticksAtStart)
    }

    @Test
    fun `Your turn runs under the tune's place in its bar`() = runTest(dispatcher) {
        store.scores[0] = score(n(60, 2), n(62, 4), n(64, 4), pickup = Duration.EIGHTH)
        val vm = viewModel()
        vm.startListening()
        runCurrent()
        val setup = recorder.beatStarted.single()
        assertEquals(Timetable.of(setup.tune, Pulse(120), startAt = Duration(14)), setup.timetable)
    }

    @Test
    fun `every processed frame reaches the recorder with what the phone did`() = runTest(dispatcher) {
        listeningViewModel(q(71), rest(QUARTER), q(72))
        until(at(4.0), null)
        val countIn = recorder.beatFrames.size
        repeat(ListenRules.LOCK_FRAMES) { emit(pitched(71)) }
        val rows = recorder.beatFrames.drop(countIn)
        assertEquals(listOf(FrameDecision.UNSTEADY, FrameDecision.UNSTEADY, FrameDecision.SHOWN), rows.map { it.decision })
        val locked = rows.last()
        assertEquals(pitched(71), locked.frame)
        assertEquals(71, locked.sounding)
        assertEquals(NoteOnsetTracker.Onset(71, fresh = true), locked.onset)
        assertEquals("the slot its time is in", 0, locked.slot)
        assertEquals(71, locked.heardNow)
        assertEquals(Hearing.CLEAR, locked.hearing)
        assertTrue(locked.given.isEmpty())
        assertEquals("every frame", countIn + ListenRules.LOCK_FRAMES, recorder.beatFrames.size)
    }

    @Test
    fun `the recorder ends with the marks when the run is done or stopped, after the last frame`() = runTest(dispatcher) {
        val done = listeningViewModel(q(60))
        var frames = 0
        while (done.current.listening?.ended != true) { // c on its beat, then silence, a frame at a time until the run ends
            emit(if (heardMs >= at(4.0) && heardMs < at(4.0) + 440) pitched(60) else silent)
            frames++
        }
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), recorder.ended.single())
        assertEquals("every frame, the one that ended the run too", frames, recorder.beatFrames.size)
        val stopped = listeningViewModel(q(60), q(62))
        onBeat(60, after = 2.0)
        stopped.stopRun()
        assertEquals(listOf(mapOf(0 to StepMark.FIRST_TRY), mapOf(0 to StepMark.FIRST_TRY)), recorder.ended)
    }

    /** A model cleared in a run closes its session (the review of 2026-11-28): left open, another tab's sound went into it. */
    @Test
    fun `a view model cleared in a run ends the recorder with the marks so far`() = runTest(dispatcher) {
        val vm = listeningViewModel(q(60), q(62))
        onBeat(60, after = 2.0)
        vm.cleared()
        assertEquals(listOf(mapOf(0 to StepMark.FIRST_TRY)), recorder.ended)
    }

    @Test
    fun `the stop reason and the last summary are logged before the run ends, so the session has them`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        repeat(3) { emit(silent) }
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
    fun `a waiting join is canceled by play, listening, a book, the speed panel and leaving the tab`() = runTest(dispatcher) {
        val vm = viewModel()
        val actions = listOf<Pair<String, FluteViewModel.() -> Unit>>(
            "play" to { togglePlayback() },
            "listen" to { startListening() },
            "book" to { openSlots() },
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
        advanceTimeBy(half.milliseconds) // the held note grows to a half note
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
        play(vm)
        advanceTimeBy(1400.milliseconds) // three quarters of 500 ms; the last one ends 80 ms before 1500
        assertEquals(listOf(on(60)), tonePlayer.notesOn)
        assertEquals(listOf(on(62)), tonePlayer.glides)
        assertEquals("no gap before a joined note", offs, tonePlayer.offCount)
        advanceTimeBy(100.milliseconds)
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
        advanceTimeBy(hold(DOTTED_HALF).milliseconds)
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
        advanceTimeBy(half.milliseconds)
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
        advanceTimeBy((ScoreWriter.TAP_MS + 1).milliseconds)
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
            "book" to { openSlots() },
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
        vm.choose(1)
        assertEquals(1, vm.current.selected)
        assertEquals(mapOf("index" to 1, "reason" to "tap"), logger.events("flute.select").single().fields)
        vm.tap(67, half)
        assertEquals(listOf(note(60, QUARTER), note(67, HALF), note(64, QUARTER)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        assertEquals(true, logger.events("flute.note").last()["replaced"])
        assertNull(vm.current.selected)
        assertEquals(mapOf("index" to null, "reason" to "key"), logger.events("flute.select").last().fields)
        vm.choose(2)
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
        vm.choose(0)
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
            vm.choose(0)
            when (reason) {
                "play" -> vm.togglePlayback()
                "book" -> vm.openSlots()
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
        vm.askingMic() // Listen to me asked the phone (plan call 13): only a yes to an ask listens
        vm.onMicResult(granted = true)
        assertNull(vm.current.selected)
        assertEquals("listen", logger.events("flute.select").last()["reason"])
        assertEquals(listOf(note(60, QUARTER), note(62, QUARTER)), vm.current.tune)
        vm.stopRun()
    }

    @Test
    fun `a tap on the staff while the tune plays selects nothing`() = runTest(dispatcher) {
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

    // The caret (since 2026-12-12, the user's pick C, spec 2026-12-12-flute-writing-caret-and-length-round-design.md).

    @Test
    fun `a tap on a step puts the caret after it and logs it`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        assertNull("at the end", vm.current.caret)
        vm.onStepTapped(0)
        assertEquals(1, vm.current.caret)
        assertNull(vm.current.selected)
        assertEquals(mapOf("at" to 1, "reason" to "tap"), logger.events("flute.caret").single().fields)
        assertTrue("nothing chosen", logger.events("flute.select").isEmpty())
    }

    @Test
    fun `a second tap chooses the step and logs flute select, a third lets it go`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onStepTapped(0)
        vm.onStepTapped(0)
        assertEquals(0, vm.current.selected)
        assertEquals(mapOf("index" to 0, "reason" to "tap"), logger.events("flute.select").single().fields)
        vm.onStepTapped(0)
        assertNull(vm.current.selected)
        assertEquals(1, vm.current.caret)
        assertEquals(mapOf("index" to null, "reason" to "tap"), logger.events("flute.select").last().fields)
        assertEquals("the caret moved once", 1, logger.events("flute.caret").size)
    }

    @Test
    fun `a key with the caret in the middle adds there and logs inserted`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onStepTapped(0)
        vm.tap(67, quarter)
        assertEquals(listOf(note(60, QUARTER), note(67, QUARTER), note(62, QUARTER), note(64, QUARTER)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        assertEquals(2, vm.current.caret)
        assertEquals(true, logger.events("flute.note").last()["inserted"])
        assertEquals(false, logger.events("flute.note").first()["inserted"])
        assertEquals("a key's own move is told by its note", 1, logger.events("flute.caret").size)
    }

    @Test
    fun `a rest and a breath at the caret log inserted`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.onStepTapped(0)
        vm.rest(quarter)
        assertEquals(true, logger.events("flute.rest").single()["inserted"])
        vm.onBreath()
        assertEquals(listOf(note(60, QUARTER), rest(QUARTER), Breath, note(62, QUARTER)), vm.current.tune)
        assertEquals(true, logger.events("flute.breath").single()["inserted"])
    }

    @Test
    fun `opening writing puts the caret at the end`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.onStepTapped(0)
        vm.closeWriting(WriteDone.OK)
        vm.openWriting(Part.FLUTE)
        assertNull(vm.current.caret)
        assertEquals(mapOf("at" to "end", "reason" to "open"), logger.events("flute.caret").last().fields)
        val lines = logger.events("flute.caret").size
        vm.closeWriting(WriteDone.OK)
        vm.openWriting(Part.FLUTE)
        assertEquals("only when it moved", lines, logger.events("flute.caret").size)
    }

    @Test
    fun `the clef, a bar line and the card move the caret`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onClefTapped()
        assertEquals(0, vm.current.caret)
        assertEquals(mapOf("at" to 0, "reason" to "clef"), logger.events("flute.caret").last().fields)
        vm.onBarTapped(1)
        assertEquals(2, vm.current.caret)
        assertEquals(mapOf("at" to 2, "reason" to "bar"), logger.events("flute.caret").last().fields)
        vm.onStepTapped(1)
        assertEquals(1, vm.current.selected)
        vm.onStageTapped()
        assertNull(vm.current.caret)
        assertNull(vm.current.selected)
        assertEquals(mapOf("index" to null, "reason" to "tap"), logger.events("flute.select").last().fields)
        assertEquals(mapOf("at" to "end", "reason" to "stage"), logger.events("flute.caret").last().fields)
        val lines = logger.events("flute.caret").size
        vm.onStageTapped()
        assertEquals("at the end already: nothing", lines, logger.events("flute.caret").size)
    }

    // A tap on a bar line is the tap on the step before it, as far as the caret and the choice go (since 2026-12-15): the first
    // puts the caret after that step, a second chooses it, as a step's own taps do.

    @Test
    fun `a second tap on a bar line chooses the step before it, a third lets it go`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onBarTapped(1)
        assertEquals(2, vm.current.caret)
        assertNull("the first puts the caret there and chooses nothing", vm.current.selected)
        assertEquals(mapOf("at" to 2, "reason" to "bar"), logger.events("flute.caret").single().fields)
        assertTrue(logger.events("flute.select").isEmpty())
        vm.onBarTapped(1)
        assertEquals("the step before the bar line", 1, vm.current.selected)
        assertEquals(mapOf("index" to 1, "reason" to "tap"), logger.events("flute.select").single().fields)
        assertEquals("the caret stayed: no line", 1, logger.events("flute.caret").size)
        assertEquals(2, vm.current.caret)
        vm.onBarTapped(1)
        assertNull("a third lets it go", vm.current.selected)
        assertEquals(mapOf("index" to null, "reason" to "tap"), logger.events("flute.select").last().fields)
        assertEquals(2, vm.current.caret)
        assertEquals("the caret has not moved since the first", 1, logger.events("flute.caret").size)
    }

    @Test
    fun `a bar tap with a step chosen lets it go and puts the caret after the step before the bar line`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onStepTapped(2) // the caret is at the end, after it: chosen at once
        assertEquals(2, vm.current.selected)
        vm.onBarTapped(0)
        assertNull(vm.current.selected)
        assertEquals(1, vm.current.caret)
        assertEquals(mapOf("index" to null, "reason" to "tap"), logger.events("flute.select").last().fields)
        assertEquals(mapOf("at" to 1, "reason" to "bar"), logger.events("flute.caret").last().fields)
        vm.onBarTapped(0)
        assertEquals("the caret stands there now: it chooses", 0, vm.current.selected)
    }

    @Test
    fun `a bar tap with another step chosen lets it go and chooses nothing`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onStepTapped(2) // the caret is at the end, after it: chosen at once
        assertEquals(2, vm.current.selected)
        vm.onBarTapped(1)
        assertNull(vm.current.selected)
        assertEquals(2, vm.current.caret)
    }

    @Test
    fun `a bar line at the end of the tune chooses the last step when the caret already stands after it`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        assertNull("at the end", vm.current.caret)
        vm.onBarTapped(1)
        assertEquals(1, vm.current.selected)
        assertEquals(mapOf("index" to 1, "reason" to "tap"), logger.events("flute.select").single().fields)
        assertTrue("the caret was there: no line", logger.events("flute.caret").isEmpty())
    }

    @Test
    fun `a bar tap is silent, drops a waiting join and closes the sticker face as a step's tap does, and stores nothing`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        val stored = storedTune()
        val notes = tonePlayer.notesOn.size
        vm.onJoin()
        vm.onBarTapped(1)
        assertFalse(vm.current.joinWaiting)
        assertEquals("select", logger.events("flute.join_cancel").single()["reason"])
        vm.onStickers()
        assertTrue(vm.current.stickersOpen)
        vm.onBarTapped(1) // the caret stands after it: chosen, and the face closes
        assertEquals(1, vm.current.selected)
        assertFalse(vm.current.stickersOpen)
        assertEquals(notes, tonePlayer.notesOn.size)
        assertEquals(stored, storedTune())
    }

    @Test
    fun `a bar tap logs as a step's tap does, the closed sticker face first, then the choice`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onStepTapped(1) // the caret after it
        vm.onStickers()
        val seen = logger.events.size
        vm.onBarTapped(1) // the caret stands there: the step is chosen, and the face closes
        assertEquals(listOf("flute.stickers", "flute.select"), logger.events.drop(seen).map { it.event })
        assertEquals(mapOf("open" to false, "group" to "note", "reason" to "select"), logger.events.drop(seen).first().fields)
        assertEquals(mapOf("index" to 1, "reason" to "tap"), logger.events.last().fields)
    }

    @Test
    fun `a bar tap with a key held changes nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.onBarTapped(0)
        val letter = vm.key(64)
        vm.onKeyPressed(letter)
        vm.onBarTapped(0)
        assertNull(vm.current.selected)
        assertEquals(1, logger.events("flute.caret").count { it["reason"] == "bar" })
        vm.onKeyReleased(letter)
    }

    @Test
    fun `the sponge backspaces from the caret and is off at the start`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onStepTapped(1)
        assertTrue(vm.eraseLast())
        assertEquals(listOf(note(60, QUARTER), note(64, QUARTER)), vm.current.tune)
        assertEquals(vm.current.tune, storedTune())
        assertEquals(1, vm.current.caret)
        assertEquals(mapOf("at" to 1, "reason" to "erase"), logger.events("flute.caret").last().fields)
        vm.eraseLast()
        assertEquals(listOf(note(64, QUARTER)), vm.current.tune)
        assertEquals(0, vm.current.caret)
        assertFalse("nothing before the caret", vm.current.eraseEnabled)
        assertFalse("nothing erased: a hold goes no further", vm.eraseLast())
        assertEquals(listOf(note(64, QUARTER)), vm.current.tune)
        assertEquals(2, logger.events("flute.erase").size)
    }

    @Test
    fun `another book and a file put the caret at the end`() = runTest(dispatcher) {
        store.scores[1] = score(listOf(note(67, QUARTER), note(69, QUARTER)))
        val vm = viewModel()
        runCurrent()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onClefTapped()
        assertEquals(0, vm.current.caret)
        vm.openBook(1)
        assertNull("another book: the end", vm.current.caret)
        vm.onClefTapped()
        assertEquals(0, vm.current.caret)
        inbox.offer(Opened.Tune(score(listOf(note(71, QUARTER), note(72, QUARTER), note(74, QUARTER)))))
        runCurrent()
        assertEquals("the file came", 3, vm.current.tune.size)
        assertNull("a file: the end", vm.current.caret)
    }

    @Test
    fun `the sponge at the end moves no caret line`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.eraseLast()
        assertEquals(listOf(note(60, QUARTER)), vm.current.tune)
        assertTrue(logger.events("flute.caret").isEmpty())
    }

    @Test
    fun `with the piano chosen the flute's names are not tapped, and the flute's caret survives the switch`() {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.tap(62, quarter)
        vm.tap(64, quarter)
        vm.onStepTapped(0)
        vm.onPart(Part.PIANO)
        vm.onStepTapped(2)
        vm.onClefTapped() // the clef and a bar line go to the piano's caret (an empty piano here), never the flute's
        vm.onBarTapped(1)
        assertEquals(1, vm.current.caret)
        vm.onPart(Part.FLUTE)
        assertEquals(1, vm.current.caret)
        assertEquals(1, logger.events("flute.caret").size)
    }

    @Test
    fun `a tap on the clef while the tune plays changes nothing`() = runTest(dispatcher) {
        val vm = playingViewModel()
        vm.onClefTapped()
        vm.onBarTapped(0)
        assertNull(vm.current.caret)
        assertTrue(logger.events("flute.caret").isEmpty())
        vm.togglePlayback()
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
        advanceTimeBy((length - 1).milliseconds)
        runCurrent()
        assertEquals(on(60), tonePlayer.sounding)
        advanceTimeBy(1.milliseconds)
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
        advanceTimeBy((length - 1).milliseconds)
        runCurrent()
        assertEquals(on(60), tonePlayer.sounding)
        advanceTimeBy(1.milliseconds)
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
        advanceTimeBy(10.seconds)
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
        play(vm)
        runCurrent()
        advanceTimeBy(1_001.milliseconds)
        runCurrent()
        assertEquals("Play's whole note c goes on", on(60), tonePlayer.sounding)
        vm.togglePlayback()
    }

    @Test
    fun `listen to me silences a tapped note first`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.tap(60, quarter)
        vm.onStepTapped(0)
        vm.askingMic()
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
        vm.choose(1)
        val letter = vm.key(64)
        vm.onKeyPressed(letter)
        assertFalse("the step before the chosen one is not what the next note follows", vm.current.canJoin)
        vm.onJoin()
        assertFalse(vm.current.joinWaiting)
        assertEquals(false, logger.events("flute.join").single()["waiting"])
        clock.now += quarter
        vm.onKeyReleased(letter)
        vm.tap(65, quarter)
        // Since the user's C (2026-12-12) the next note goes right after the changed step, at the caret, not joined to
        // it; it was written at the end, after the rest, until then.
        assertEquals(listOf(note(60, QUARTER), note(64, QUARTER), note(65, QUARTER), rest(QUARTER)), vm.current.tune)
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
        advanceTimeBy(10.seconds)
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
        override suspend fun saveNow(index: Int, score: Score): Boolean = true.also { save(index, score) }
    }

    @Test
    fun `nothing is written or saved before the shelf has loaded`() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val gated = GatedBooks(gate, List(Songbook.SIZE) { if (it == 0) score(n(67, 4)) else Score() })
        val vm = FluteViewModel(settings, gated, metronome, tonePlayer, engine, clock, logger, recorder, inbox, player, route, dispatcher.scheduler.timeSource, { true })
            .also { made += it }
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
        val vm = FluteViewModel(settings, GatedBooks(CompletableDeferred(), emptyList()), metronome, tonePlayer, engine, clock, logger, recorder, inbox, player, route, dispatcher.scheduler.timeSource, { true })
            .also { made += it }
        assertEquals(TimeSignature.THREE_FOUR, vm.current.score.time)
    }

    @Test
    fun `the metronome's new beat rewrites the open book, keeps the choice and closes an ended run's screen`() = runTest(dispatcher) {
        store.scores[0] = score(n(67, 4), n(69, 4), n(71, 4))
        heardMs = 0.0
        val vm = viewModel()
        vm.startListening()
        runCurrent()
        onBeat(67, 69, 71) // the run ends by itself: its screen and its marks stand (shown there alone since 2026-12-11)
        vm.setTimeSignature(TimeSignature.TWO_FOUR)
        runCurrent()
        assertEquals(TimeSignature.TWO_FOUR, vm.current.score.time)
        assertEquals(listOf(8, 4), vm.current.score.measures.map { it.duration.sixteenths })
        assertEquals(listOf(n(67, 4), n(69, 4), n(71, 4)), vm.current.tune)
        assertNull("a tune runs at one beat: its screen goes", vm.current.listening)
        assertTrue("and its marks with it", vm.current.marks.isEmpty())
        assertEquals(TimeSignature.TWO_FOUR, store.scores[0].time)
        vm.choose(1)
        vm.setTimeSignature(TimeSignature.FOUR_FOUR)
        runCurrent()
        assertEquals(listOf(12), vm.current.score.measures.map { it.duration.sixteenths })
        assertEquals(1, vm.current.selected)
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

    // ---- A tune from a file: its tests moved to FluteViewsTest with the slot drawer (stage 2 of 2026-12-10) ----

    /** The Load drawer's 🌍 (the credits' Tune library until 2026-12-11): the line says whether a browser took the page, so it never claims an opening that was none. */
    @Test
    fun `the tune library button is logged with whether a browser opened`() {
        val vm = viewModel()
        vm.logLibraryOpen(opened = true)
        vm.logLibraryOpen(opened = false)
        assertEquals(listOf(true, false), logger.events("flute.library_open").map { it["opened"] })
    }

    // ---- The robot's help over Listen to me (since 2026-12-23, spec `2026-12-23-robot-help-per-view-design.md`) ----

    /** A run with its first note marked, stopped for the robot. */
    private fun TestScope.waitingRun(): FluteViewModel = listeningViewModel().also {
        onBeat(60, after = 2.0)
        it.beginHelp(TourKind.LISTEN)
        runCurrent()
    }

    @Test
    fun `the robot's help stops the run and its screen stands`() = runTest(dispatcher) {
        val vm = waitingRun()
        assertTrue(vm.current.isListening)
        assertEquals(mapOf(0 to StepMark.FIRST_TRY), vm.current.marks)
        assertEquals(1, player.stopCount)
        assertEquals("the recording is closed", 1, recorder.ended.size)
        val stop = logger.events("flute.listen_stop").single()
        assertEquals("help" to false, stop["reason"] to stop["over"])
        val then = vm.current
        until(at(20.0), 62)
        assertEquals("nothing is heard any more", then, vm.current)
    }

    @Test
    fun `the help over, one run starts from its count-in with no marks, and once`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        onBeat(60, after = 2.0)
        vm.stopRun()
        vm.onPartMove(1, 2)
        vm.startListening()
        runCurrent()
        vm.beginHelp(TourKind.LISTEN)
        val seen = mutableListOf<FluteUiState>()
        val watch = launch { vm.state.collect { seen += it } }
        runCurrent()
        vm.endHelp(again = true)
        runCurrent()
        watch.cancel()
        assertTrue("the first screen never shows between", seen.all { it.isListening })
        assertTrue(vm.current.isListening && vm.current.marks.isEmpty())
        assertEquals(3, recorder.beatStarted.size)
        assertEquals(1..2, recorder.beatStarted.last().part)
        vm.endHelp(again = true)
        runCurrent()
        assertEquals(3, recorder.beatStarted.size)
    }

    @Test
    fun `a waiting run is let go by a file, the app put away or the tab left`() = runTest(dispatcher) {
        for (ends in listOf<FluteViewModel.() -> Unit>({ endHelp(again = false) }, { leaveTab(); endHelp(again = true); enterTab() }, { endHelp(again = false); leaveTab(); enterTab() })) {
            val before = recorder.beatStarted.size
            val vm = waitingRun()
            vm.ends()
            runCurrent()
            assertNull(vm.current.listening)
            assertTrue(vm.current.marks.isEmpty())
            assertEquals(before + 1, recorder.beatStarted.size)
        }
    }

    @Test
    fun `a run that had ended by itself keeps its screen and is not started again`() = runTest(dispatcher) {
        val vm = listeningViewModel(q(60))
        onBeat(60)
        assertTrue(vm.current.listening?.ended == true)
        val then = vm.current
        vm.beginHelp(TourKind.LISTEN)
        vm.endHelp(again = true)
        runCurrent()
        assertEquals(then, vm.current)
        assertEquals(1, recorder.beatStarted.size)
    }

    @Test
    fun `the new run's tick refused, the first screen says the sound is busy`() = runTest(dispatcher) {
        val vm = waitingRun()
        player.refuseStart = true
        vm.endHelp(again = true)
        runCurrent()
        assertNull(vm.current.listening)
        assertTrue(vm.current.soundBusy)
        assertTrue(vm.current.marks.isEmpty())
    }

    @Test
    fun `a note heard as the robot comes is heard no more, and the phone may sleep`() = runTest(dispatcher) {
        val vm = listeningViewModel()
        until(at(0.6), 60)
        assertEquals(60, vm.current.listening?.heardNow)
        vm.beginHelp(TourKind.LISTEN)
        assertNull(vm.current.listening?.heardNow)
        assertNull(vm.current.listening?.pitch)
        assertFalse(vm.current.isBusy)
    }
}
