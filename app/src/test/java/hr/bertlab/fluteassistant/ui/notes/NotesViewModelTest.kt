// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.notes

import hr.bertlab.fluteassistant.audio.TONE_VOLUME
import hr.bertlab.fluteassistant.audio.metronome.BeatEvent
import hr.bertlab.fluteassistant.audio.metronome.ClickEvent
import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.core.log.LogLine
import hr.bertlab.fluteassistant.core.log.LogTags
import hr.bertlab.fluteassistant.domain.listen.NoteOnsetTracker
import hr.bertlab.fluteassistant.domain.listen.PitchFrame
import hr.bertlab.fluteassistant.domain.metronome.BeatStrength
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.notes.ChromaticScale
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.quiet
import hr.bertlab.fluteassistant.domain.notes.HoldFrames.tone
import hr.bertlab.fluteassistant.domain.notes.HoldPhase
import hr.bertlab.fluteassistant.domain.notes.HoldRules
import hr.bertlab.fluteassistant.domain.notes.HoldState
import hr.bertlab.fluteassistant.domain.notes.KeyArpeggio
import hr.bertlab.fluteassistant.domain.notes.KeyScale
import hr.bertlab.fluteassistant.domain.notes.NoteProgress
import hr.bertlab.fluteassistant.domain.notes.NotesGame
import hr.bertlab.fluteassistant.domain.notes.NotesRound
import hr.bertlab.fluteassistant.domain.notes.Phrases
import hr.bertlab.fluteassistant.domain.notes.PlayedNote
import hr.bertlab.fluteassistant.domain.notes.ScaleChoice
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.G4
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.G_MAJOR
import hr.bertlab.fluteassistant.domain.notes.ScaleFrames.tongued
import hr.bertlab.fluteassistant.domain.notes.ScaleGame
import hr.bertlab.fluteassistant.domain.notes.ScaleItem
import hr.bertlab.fluteassistant.domain.notes.ScaleKey
import hr.bertlab.fluteassistant.domain.notes.ScaleKind
import hr.bertlab.fluteassistant.domain.notes.ScaleMark
import hr.bertlab.fluteassistant.domain.notes.ScaleProgress
import hr.bertlab.fluteassistant.domain.notes.ScaleRules
import hr.bertlab.fluteassistant.domain.notes.ScaleState
import hr.bertlab.fluteassistant.domain.notes.SeventhChord
import hr.bertlab.fluteassistant.domain.notes.StaffNotes
import hr.bertlab.fluteassistant.domain.scales.Mode
import hr.bertlab.fluteassistant.domain.scales.Scale
import hr.bertlab.fluteassistant.domain.scales.ScaleNotes
import hr.bertlab.fluteassistant.domain.scales.Shape
import hr.bertlab.fluteassistant.domain.scales.Span
import hr.bertlab.fluteassistant.domain.tuner.NoteMath
import hr.bertlab.fluteassistant.fakes.FakeClock
import hr.bertlab.fluteassistant.fakes.FakeHoldRecorder
import hr.bertlab.fluteassistant.fakes.FakeLogger
import hr.bertlab.fluteassistant.fakes.FakeMetronomePlayer
import hr.bertlab.fluteassistant.fakes.FakeReferenceTonePlayer
import hr.bertlab.fluteassistant.fakes.FakeScaleRecorder
import hr.bertlab.fluteassistant.fakes.FakeSettingsStore
import hr.bertlab.fluteassistant.fakes.FakeTunerEngine
import hr.bertlab.fluteassistant.ui.flute.FluteSound
import hr.bertlab.fluteassistant.ui.flute.ListenPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val settings = FakeSettingsStore()
    private val tonePlayer = FakeReferenceTonePlayer()
    private val clock = FakeClock(now = 10_000L)
    private val logger = FakeLogger()
    private val engine = FakeTunerEngine()
    private val player = FakeMetronomePlayer()
    private val recorder = FakeHoldRecorder()
    private val scaleRecorder = FakeScaleRecorder()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(seed: Int = 1) =
        NotesViewModel(settings, tonePlayer, clock, logger, engine, player, recorder, scaleRecorder, Random(seed))

    /** A view model on the Hear game, its first phrase on the staff. */
    private fun hearing(seed: Int = 1) = viewModel(seed).also { it.openGame(NotesGame.HEAR) }

    private val NotesViewModel.current: Int get() = state.value.currentMidi

    /** A note other than the one asked, from the whole staff. */
    private fun NotesViewModel.otherNote(): Int = StaffNotes.ALL.first { it != current }

    /** Taps the right place and lets the green second pass. */
    private fun TestScope.answerRight(vm: NotesViewModel) {
        vm.onNoteTapped(vm.current)
        advanceTimeBy((NotesViewModel.FEEDBACK_MS + 1L).milliseconds)
    }

    /** Places every note of the phrase right, then lets the whole phrase play back and the next one appear. */
    private fun TestScope.answerPhrase(vm: NotesViewModel) {
        repeat(Phrases.MAX_LENGTH) { if (!vm.state.value.solved) vm.onNoteTapped(vm.current) }
        check(vm.state.value.solved) { "the phrase was not finished" }
        advanceTimeBy((vm.state.value.phrase.size * (NotesViewModel.NOTE_MS + NotesViewModel.GAP_MS) + 1L).milliseconds)
    }

    /** Places the phrase with one wrong tap on the way, then lets the playback pass. */
    private fun TestScope.answerPhraseWithAMiss(vm: NotesViewModel) {
        vm.onNoteTapped(vm.otherNote())
        answerPhrase(vm)
    }

    @Test
    fun `first note comes from the practice set`() {
        assertTrue(viewModel().current in StaffNotes.DEFAULT_PRACTICE)
    }

    @Test
    fun `stored practice notes are restored and sanitized`() {
        settings.practiceNotes = setOf(69, 61, 96)
        val vm = viewModel()
        assertEquals(setOf(69), vm.state.value.practiceNotes)
        assertEquals(69, vm.current)
    }

    @Test
    fun `the right tap turns green, sounds the note and moves on`() = runTest(dispatcher) {
        val vm = viewModel()
        val asked = vm.current
        vm.onNoteTapped(asked)
        assertTrue(vm.state.value.solved)
        assertEquals(listOf(true), vm.state.value.results)
        assertEquals(1, vm.state.value.streak)
        assertEquals(
            FakeReferenceTonePlayer.Played(
                NoteMath.midiToFrequency(asked),
                NotesViewModel.FEEDBACK_MS,
                TONE_VOLUME,
            ),
            tonePlayer.played.single(),
        )

        advanceTimeBy((NotesViewModel.FEEDBACK_MS + 1L).milliseconds)
        assertFalse(vm.state.value.solved)
        assertTrue(vm.state.value.wrongTaps.isEmpty())
        assertEquals("the note lets itself go and its room rings on: nothing is stopped", 0, tonePlayer.stopCount)
        assertNotEquals(asked, vm.current)
        assertTrue(vm.current in StaffNotes.DEFAULT_PRACTICE)
    }

    @Test
    fun `a wrong tap is marked, resets the streak and the note stays`() = runTest(dispatcher) {
        val vm = viewModel()
        answerRight(vm)
        assertEquals(1, vm.state.value.streak)

        val asked = vm.current
        val wrong = vm.otherNote()
        vm.onNoteTapped(wrong)
        assertEquals(setOf(wrong), vm.state.value.wrongTaps)
        assertEquals(wrong, vm.state.value.lastWrongTap)
        assertEquals(0, vm.state.value.streak)
        assertEquals(asked, vm.current)
        assertFalse(vm.state.value.solved)
        assertEquals(1, tonePlayer.played.size) // nothing new sounded

        vm.onNoteTapped(asked)
        assertEquals(listOf(true, false), vm.state.value.results)
        assertTrue(vm.state.value.solved)
        assertEquals(0, vm.state.value.streak)

        // The next note starts without crosses or an arrow.
        advanceTimeBy((NotesViewModel.FEEDBACK_MS.toLong() + 1).milliseconds)
        assertTrue(vm.state.value.wrongTaps.isEmpty())
        assertNull(vm.state.value.lastWrongTap)
    }

    @Test
    fun `taps while the note sounds are ignored`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onNoteTapped(vm.current)
        vm.onNoteTapped(vm.current)
        vm.onNoteTapped(vm.otherNote())
        assertEquals(1, vm.state.value.results.size)
        assertTrue(vm.state.value.wrongTaps.isEmpty())
    }

    @Test
    fun `ten notes end the round and play again starts fresh`() = runTest(dispatcher) {
        val vm = viewModel()
        repeat(NotesRound.ROUND_LENGTH) { answerRight(vm) }
        assertTrue(vm.state.value.roundOver)
        assertEquals(NotesRound.ROUND_LENGTH, vm.state.value.answered)
        assertFalse(vm.state.value.solved)

        val before = vm.state.value
        vm.onNoteTapped(vm.current)
        vm.onNoteTapped(vm.otherNote())
        assertEquals(before, vm.state.value)

        vm.resetRound()
        val fresh = vm.state.value
        assertFalse(fresh.roundOver)
        assertTrue(fresh.results.isEmpty())
        assertEquals(0, fresh.streak)
        assertEquals(0, fresh.bestStreak)
        assertTrue(fresh.currentMidi in fresh.practiceNotes)
    }

    @Test
    fun `best streak survives a miss`() = runTest(dispatcher) {
        val vm = viewModel()
        repeat(3) { answerRight(vm) }
        vm.onNoteTapped(vm.otherNote())
        assertEquals(0, vm.state.value.streak)
        assertEquals(3, vm.state.value.bestStreak)
    }

    @Test
    fun `a single practice note repeats`() = runTest(dispatcher) {
        val vm = viewModel()
        (StaffNotes.DEFAULT_PRACTICE - 60).forEach(vm::togglePracticeNote)
        assertEquals(setOf(60), vm.state.value.practiceNotes)
        repeat(3) {
            assertEquals(60, vm.current)
            answerRight(vm)
        }
        assertEquals(60, vm.current)
    }

    @Test
    fun `switching off the current note draws another`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onNoteTapped(vm.otherNote()) // a wrong tap on it so far
        val asked = vm.current
        vm.togglePracticeNote(asked)
        assertFalse(asked in vm.state.value.practiceNotes)
        assertTrue(vm.current in vm.state.value.practiceNotes)
        assertEquals(vm.state.value.practiceNotes, settings.practiceNotes)
        assertTrue(vm.state.value.wrongTaps.isEmpty())
    }

    @Test
    fun `the last note cannot be switched off and nothing resets`() = runTest(dispatcher) {
        val vm = viewModel()
        (StaffNotes.DEFAULT_PRACTICE - 60).forEach(vm::togglePracticeNote)
        answerRight(vm)
        val before = vm.state.value
        vm.togglePracticeNote(60)
        assertEquals(before, vm.state.value)
        assertEquals(setOf(60), settings.practiceNotes)
    }

    @Test
    fun `switching on a note is saved`() {
        val vm = viewModel()
        vm.togglePracticeNote(84)
        assertTrue(84 in vm.state.value.practiceNotes)
        assertTrue(84 in settings.practiceNotes)
        val before = vm.state.value
        vm.togglePracticeNote(61) // not a note the staff offers
        assertEquals(before, vm.state.value)
    }

    @Test
    fun `the next note is never the one just asked`() = runTest(dispatcher) {
        val vm = viewModel()
        (StaffNotes.DEFAULT_PRACTICE - setOf(60, 62)).forEach(vm::togglePracticeNote)
        repeat(20) {
            val asked = vm.current
            answerRight(vm)
            if (vm.state.value.roundOver) vm.resetRound() else assertNotEquals(asked, vm.current)
        }
    }

    @Test
    fun `stopSound silences the tone and hands the player over`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onNoteTapped(vm.current)
        vm.stopSound()
        assertEquals(1, tonePlayer.stopCount)

        // The tuner may be sounding its own note by now on the shared player: the pending
        // feedback must still move the game on, but must not stop a tone it no longer owns.
        advanceTimeBy((NotesViewModel.FEEDBACK_MS + 1L).milliseconds)
        assertEquals(1, tonePlayer.stopCount)
        assertFalse(vm.state.value.solved)
        assertEquals(1, vm.state.value.answered)
    }

    @Test
    fun `play again mid-feedback drops the old feedback`() = runTest(dispatcher) {
        val vm = viewModel()
        repeat(NotesRound.ROUND_LENGTH - 1) { answerRight(vm) }
        vm.onNoteTapped(vm.current) // the tenth, still sounding
        val stopsBefore = tonePlayer.stopCount
        vm.resetRound()
        val first = vm.current
        assertEquals(stopsBefore + 1, tonePlayer.stopCount)

        advanceTimeBy((NotesViewModel.FEEDBACK_MS + 1L).milliseconds)
        assertEquals(first, vm.current) // the old job did not skip the new round's first note
        assertEquals(0, vm.state.value.answered)
        assertEquals(stopsBefore + 1, tonePlayer.stopCount)
    }

    @Test
    fun `changing the chosen notes resets the round`() = runTest(dispatcher) {
        val vm = viewModel()
        answerRight(vm)
        answerRight(vm)
        vm.onNoteTapped(vm.otherNote()) // a wrong tap pending on the third note

        vm.togglePracticeNote(84)
        val fresh = vm.state.value
        assertTrue(84 in fresh.practiceNotes)
        assertTrue(fresh.results.isEmpty())
        assertEquals(0, fresh.streak)
        assertEquals(0, fresh.bestStreak)
        assertTrue(fresh.wrongTaps.isEmpty())
        assertFalse(fresh.roundOver)
        assertTrue(fresh.currentMidi in fresh.practiceNotes)
    }

    @Test
    fun `changing the chosen notes mid-feedback resets at once`() = runTest(dispatcher) {
        val vm = viewModel()
        val asked = vm.current
        vm.onNoteTapped(asked) // sounding
        val stopsBefore = tonePlayer.stopCount

        vm.togglePracticeNote(asked)
        assertFalse(vm.state.value.solved)
        assertFalse(asked in vm.state.value.practiceNotes)
        assertTrue(vm.current in vm.state.value.practiceNotes)
        assertEquals(stopsBefore + 1, tonePlayer.stopCount)

        advanceTimeBy((NotesViewModel.FEEDBACK_MS + 1L).milliseconds) // the old feedback job must be gone
        assertEquals(0, vm.state.value.answered)
        assertEquals(stopsBefore + 1, tonePlayer.stopCount)
    }

    @Test
    fun `the note sound can be switched off and is remembered`() = runTest(dispatcher) {
        val vm = viewModel()
        assertTrue(vm.state.value.soundOn)
        vm.toggleSound()
        assertFalse(vm.state.value.soundOn)
        assertFalse(settings.noteSound)

        vm.onNoteTapped(vm.current) // right, but silent
        assertTrue(vm.state.value.solved)
        assertTrue(tonePlayer.played.isEmpty())
        advanceTimeBy((NotesViewModel.FEEDBACK_MS + 1L).milliseconds)
        assertEquals(1, vm.state.value.answered) // the game still moves on
        assertEquals(0, tonePlayer.stopCount) // nothing was sounding, nothing to stop

        vm.toggleSound()
        assertTrue(vm.state.value.soundOn)
        assertTrue(settings.noteSound)
        vm.onNoteTapped(vm.current)
        assertEquals(1, tonePlayer.played.size)
    }

    @Test
    fun `stored sound setting is restored`() {
        settings.noteSound = false
        assertFalse(viewModel().state.value.soundOn)
    }

    @Test
    fun `the round's time runs from the first tap to the last note found`() = runTest(dispatcher) {
        val vm = viewModel()
        assertNull(vm.state.value.roundMillis)
        clock.now = 20_000L
        vm.onNoteTapped(vm.otherNote()) // a wrong first tap starts the clock too
        clock.now += 3_000L
        answerRight(vm) // note 1 found 3 s in; the feedback delay is dispatcher time, not clock time
        repeat(NotesRound.ROUND_LENGTH - 2) {
            clock.now += 3_000L
            answerRight(vm)
        }
        assertNull(vm.state.value.roundMillis) // nine answered
        clock.now += 3_000L
        vm.onNoteTapped(vm.current) // the tenth, found 30 s after the first tap
        assertEquals(30_000L, vm.state.value.roundMillis)
        advanceTimeBy((NotesViewModel.FEEDBACK_MS + 1L).milliseconds)
        assertTrue(vm.state.value.roundOver)
        assertEquals(30_000L, vm.state.value.roundMillis)

        vm.resetRound()
        assertNull(vm.state.value.roundMillis)
        clock.now = 100_000L
        answerRight(vm)
        clock.now += 5_000L
        repeat(NotesRound.ROUND_LENGTH - 1) { answerRight(vm) }
        assertEquals(5_000L, vm.state.value.roundMillis) // the new round timed from its own first tap
    }

    @Test
    fun `play again never opens with the note just answered`() = runTest(dispatcher) {
        val vm = viewModel()
        (StaffNotes.DEFAULT_PRACTICE - setOf(60, 62)).forEach(vm::togglePracticeNote)
        vm.openGame(NotesGame.FIND) // Again is the summary's, in an open game
        repeat(10) {
            repeat(NotesRound.ROUND_LENGTH) { answerRight(vm) }
            assertTrue(vm.state.value.roundOver)
            val last = vm.current
            vm.resetRound()
            assertNotEquals(last, vm.current)
        }
    }

    @Test
    fun `a tile opens its game and another tile resets the round`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.HEAR)
        assertTrue(vm.state.value.gameOpen)
        assertTrue(vm.state.value.hearing)
        assertEquals(2, vm.state.value.phrase.size)
        assertEquals(1, vm.state.value.placed)

        answerPhrase(vm)
        assertEquals(1, vm.state.value.results.size)

        vm.openGame(NotesGame.FIND)
        assertTrue(vm.state.value.gameOpen)
        assertFalse(vm.state.value.hearing)
        assertTrue(vm.state.value.phrase.isEmpty())
        assertTrue(vm.state.value.results.isEmpty())
        assertTrue(vm.current in vm.state.value.practiceNotes)
    }

    @Test
    fun `a hear round opens with two notes, the first given`() {
        val vm = hearing()
        val state = vm.state.value
        assertEquals(NotesGame.HEAR, state.game)
        assertTrue(state.gameOpen)
        assertEquals(2, state.phrase.size)
        assertEquals(1, state.placed)
        assertEquals(state.phrase[1], vm.current)
        assertTrue(state.phrase.first() in StaffNotes.DEFAULT_PRACTICE)
        assertEquals(Phrases.MIN_LENGTH, state.phraseLength)
        assertTrue(state.phraseClean)
        assertFalse(state.solved)
        assertFalse(state.phrasePlaying)
        assertTrue(tonePlayer.played.isEmpty()) // opening a round plays nothing by itself
    }

    @Test
    fun `placing the next note moves the column on at once`() = runTest(dispatcher) {
        val vm = hearing()
        answerPhrase(vm) // clean, so the next phrase has three notes
        assertEquals(3, vm.state.value.phrase.size)

        val phrase = vm.state.value.phrase
        vm.onNoteTapped(phrase[1])
        val state = vm.state.value
        assertEquals(2, state.placed)
        assertEquals(phrase[2], vm.current)
        assertFalse(state.solved)
        assertEquals(listOf(true, true), state.results)
        assertEquals(2, state.streak)
    }

    @Test
    fun `a wrong tap in hear is marked, spoils the phrase and the note stays`() = runTest(dispatcher) {
        val vm = hearing()
        answerPhrase(vm)
        val phrase = vm.state.value.phrase

        val wrong = vm.otherNote()
        vm.onNoteTapped(wrong)
        var state = vm.state.value
        assertEquals(setOf(wrong), state.wrongTaps)
        assertEquals(wrong, state.lastWrongTap)
        assertEquals(0, state.streak)
        assertFalse(state.phraseClean)
        assertEquals(1, state.placed)
        assertEquals(phrase[1], vm.current)

        vm.onNoteTapped(phrase[1]) // found at last, not on the first try
        state = vm.state.value
        assertEquals(2, state.placed)
        assertTrue(state.wrongTaps.isEmpty())
        assertNull(state.lastWrongTap)
        assertEquals(listOf(true, false), state.results)
        assertFalse(state.phraseClean) // the phrase stays spoiled to its end
    }

    @Test
    fun `the last note of a clean phrase lengthens the next one`() = runTest(dispatcher) {
        val vm = hearing()
        answerPhrase(vm)
        assertEquals(3, vm.state.value.phrase.size)
        answerPhrase(vm)
        assertEquals(4, vm.state.value.phrase.size)
        answerPhrase(vm)
        assertEquals(4, vm.state.value.phrase.size)
    }

    @Test
    fun `a miss shortens the next phrase, never under two`() = runTest(dispatcher) {
        val vm = hearing()
        answerPhraseWithAMiss(vm) // a miss in the shortest phrase
        assertEquals(2, vm.state.value.phrase.size)

        answerPhrase(vm)
        answerPhrase(vm)
        assertEquals(4, vm.state.value.phrase.size)
        answerPhraseWithAMiss(vm)
        assertEquals(3, vm.state.value.phrase.size)
        answerPhraseWithAMiss(vm)
        assertEquals(2, vm.state.value.phrase.size)
        assertTrue(vm.state.value.phrase.size >= Phrases.MIN_LENGTH)
    }

    @Test
    fun `the last phrase is cut to what is left`() = runTest(dispatcher) {
        val vm = hearing()
        repeat(3) { answerPhrase(vm) } // 1 + 2 + 3 answered, the staircase at four
        assertEquals(6, vm.state.value.answered)
        assertEquals(4, vm.state.value.phrase.size)

        answerPhrase(vm) // three more: nine in all
        assertEquals(9, vm.state.value.answered)
        assertEquals(Phrases.lengthFor(4, NotesRound.ROUND_LENGTH - 9), vm.state.value.phrase.size)
        assertEquals(2, vm.state.value.phrase.size)
        assertFalse(vm.state.value.roundOver)

        answerPhrase(vm)
        assertTrue(vm.state.value.roundOver)
    }

    @Test
    fun `ten answered notes end the round in hear too`() = runTest(dispatcher) {
        val vm = hearing()
        var phrases = 0
        while (!vm.state.value.roundOver && phrases++ < NotesRound.ROUND_LENGTH) answerPhrase(vm)
        val state = vm.state.value
        assertTrue(state.roundOver)
        assertEquals(NotesRound.ROUND_LENGTH, state.results.size)
        assertFalse(state.solved)
        assertFalse(state.phrasePlaying)
        assertNotNull(state.roundMillis)

        val round = logger.events("notes.round").single()
        assertEquals("HEAR", round["game"])
        assertEquals(StaffNotes.DEFAULT_PRACTICE.size, round["notes"])
        assertEquals(10, round["score"])
        assertEquals(10, round["bestStreak"])
        assertEquals(state.roundMillis, round["millis"])
    }

    @Test
    fun `a find round is logged when it ends too`() = runTest(dispatcher) {
        val vm = viewModel()
        repeat(NotesRound.ROUND_LENGTH) { answerRight(vm) }
        val round = logger.events("notes.round").single()
        assertEquals("FIND", round["game"])
        assertEquals(10, round["score"])
    }

    @Test
    fun `each phrase is logged with its notes`() = runTest(dispatcher) {
        val vm = hearing()
        val first = logger.events("notes.phrase").first()
        assertEquals(2, first["length"])
        assertEquals(vm.state.value.phrase.joinToString(" "), first["notes"])
        assertEquals(vm.state.value.phraseId, first["phraseId"])

        answerPhrase(vm)
        val second = logger.events("notes.phrase")[1]
        assertEquals(3, second["length"])
        assertEquals(vm.state.value.phrase.joinToString(" "), second["notes"])
        assertEquals(vm.state.value.phraseId, second["phraseId"])
        assertEquals(setOf("FA.Notes"), logger.events("notes.phrase").map { it.tag }.toSet())
    }

    /** A phrase drawn and never shown (the picker's toggle, the tab left) is told apart in the log by its id. */
    @Test
    fun `a phrase drawn by a reset is logged with its own id`() = runTest(dispatcher) {
        val vm = hearing()
        val shown = vm.state.value.phraseId
        vm.resetRound()
        val ids = logger.events("notes.phrase").map { it["phraseId"] }
        assertEquals(listOf(shown, shown + 1), ids.takeLast(2))
        assertEquals(vm.state.value.phraseId, ids.last())
    }

    @Test
    fun `taps are ignored while the phrase plays, then the next phrase follows`() = runTest(dispatcher) {
        val vm = hearing()
        val first = vm.state.value
        vm.onNoteTapped(vm.current) // the last note of the phrase
        advanceTimeBy(1.milliseconds)
        assertTrue(vm.state.value.solved)
        assertTrue(vm.state.value.phrasePlaying)

        val playing = vm.state.value
        vm.onNoteTapped(vm.current)
        vm.onNoteTapped(vm.otherNote())
        assertEquals(playing, vm.state.value)

        advanceTimeBy((first.phrase.size * (NotesViewModel.NOTE_MS + NotesViewModel.GAP_MS) + 1L).milliseconds)
        val next = vm.state.value
        assertFalse(next.phrasePlaying)
        assertFalse(next.solved)
        assertEquals(first.phraseId + 1, next.phraseId)
        assertEquals(1, next.placed)
        assertEquals(next.phrase[1], vm.current)
    }

    @Test
    fun `a phrase never opens with the note the last one opened with`() = runTest(dispatcher) {
        val vm = viewModel()
        (StaffNotes.DEFAULT_PRACTICE - setOf(60, 62, 64)).forEach(vm::togglePracticeNote) // three notes left, C D E: a repeat would show
        vm.openGame(NotesGame.HEAR)
        repeat(12) {
            val opened = vm.state.value.phrase.first()
            answerPhrase(vm)
            if (vm.state.value.roundOver) vm.resetRound() // a new round does not open with it either
            assertNotEquals(opened, vm.state.value.phrase.first())
        }
    }

    @Test
    fun `a fresh hear round starts at two notes again and keeps the game`() = runTest(dispatcher) {
        val vm = hearing()
        repeat(3) { answerPhrase(vm) }
        assertEquals(4, vm.state.value.phrase.size)
        val phraseId = vm.state.value.phraseId

        vm.resetRound() // Again, on the summary
        var state = vm.state.value
        assertTrue(state.hearing)
        assertTrue(state.gameOpen)
        assertEquals(2, state.phrase.size)
        assertEquals(Phrases.MIN_LENGTH, state.phraseLength)
        assertTrue(state.phraseClean)
        assertTrue(state.results.isEmpty())
        assertEquals(phraseId + 1, state.phraseId)

        answerPhrase(vm)
        vm.resetRound()
        state = vm.state.value
        assertTrue(state.hearing)
        assertEquals(2, state.phrase.size)

        vm.togglePracticeNote(84) // a change of notes starts over in the same game
        state = vm.state.value
        assertTrue(state.hearing)
        assertEquals(2, state.phrase.size)
        assertTrue(state.phrase.all { it in state.practiceNotes })
    }

    @Test
    fun `changing the game mid-playback drops the old playback`() = runTest(dispatcher) {
        val vm = hearing()
        vm.onNoteTapped(vm.current)
        advanceTimeBy(1.milliseconds)
        assertTrue(vm.state.value.phrasePlaying)

        vm.openGame(NotesGame.FIND)
        assertFalse(vm.state.value.phrasePlaying)
        assertFalse(vm.state.value.solved)
        val fresh = vm.state.value

        advanceTimeBy((10 * (NotesViewModel.NOTE_MS + NotesViewModel.GAP_MS) + 1L).milliseconds)
        assertEquals(fresh, vm.state.value) // the old playback did not move the new round on
    }

    @Test
    fun `a tile opens its game with a fresh round`() = runTest(dispatcher) {
        val find = viewModel()
        find.openGame(NotesGame.FIND)
        answerRight(find)
        assertEquals(1, find.state.value.results.size)
        find.openGame(NotesGame.FIND)
        assertTrue(find.state.value.gameOpen)
        assertTrue(find.state.value.results.isEmpty())
        assertEquals(0, find.state.value.streak)

        val hear = hearing()
        answerPhrase(hear)
        assertEquals(1, hear.state.value.results.size)
        val heard = hear.state.value.phraseId
        hear.openGame(NotesGame.HEAR)
        assertTrue(hear.state.value.hearing)
        assertTrue(hear.state.value.results.isEmpty())
        assertEquals(2, hear.state.value.phrase.size)
        assertTrue("a new phrase", hear.state.value.phraseId > heard)
    }

    @Test
    fun `the phrase counter goes on across a change of game`() = runTest(dispatcher) {
        val vm = hearing()
        val hear = vm.state.value.phraseId
        vm.openGame(NotesGame.FIND)
        assertEquals(hear, vm.state.value.phraseId)
        vm.openGame(NotesGame.HEAR)
        assertEquals(hear + 1, vm.state.value.phraseId)
    }

    // ---- The grid of games (2026-12-03): a tile opens a game, the way back closes it ----

    @Test
    fun `the tab starts on the grid`() {
        val vm = viewModel()
        assertFalse(vm.state.value.gameOpen)
        assertEquals("the closed tab holds Find's notes", NotesGame.FIND, vm.state.value.game)
        assertTrue(vm.current in vm.state.value.practiceNotes)
        assertFalse("Hold is unallowed until the phone says otherwise", vm.mic.value.granted)
    }

    @Test
    fun `a tile logs the game it opens`() {
        val vm = viewModel()
        vm.openGame(NotesGame.FIND)
        vm.openGame(NotesGame.HEAR)
        vm.openGame(NotesGame.HOLD)
        assertEquals(listOf("find", "hear", "hold"), logger.events("notes.game").map { it["game"] })
        assertEquals(setOf('i'), logger.events("notes.game").map { it.level }.toSet())
        assertEquals(setOf(LogTags.NOTES), logger.events("notes.game").map { it.tag }.toSet())
    }

    @Test
    fun `closing goes back to the grid and logs notes_grid with its via`() = runTest(dispatcher) {
        for (via in listOf("back_key", "back_button")) {
            val vm = hearing()
            answerPhrase(vm)
            assertEquals(1, vm.state.value.results.size)
            vm.closeGame(via)
            val after = vm.state.value
            assertFalse(via, after.gameOpen)
            assertTrue("the round is thrown away", after.results.isEmpty())
            assertFalse(after.roundOver)
            assertEquals("the closed tab holds Find's notes again", NotesGame.FIND, after.game)
            assertTrue(after.phrase.isEmpty())
            assertEquals(via, logger.events("notes.grid").last()["via"])
        }
        assertEquals(listOf("back_key", "back_button"), logger.events("notes.grid").map { it["via"] })
        assertEquals(setOf('i'), logger.events("notes.grid").map { it.level }.toSet())
        assertEquals(setOf(LogTags.NOTES), logger.events("notes.grid").map { it.tag }.toSet())
    }

    @Test
    fun `closing the grid again says nothing`() {
        val vm = viewModel()
        vm.closeGame("back_key")
        assertTrue(logger.events("notes.grid").isEmpty())
        vm.openGame(NotesGame.FIND)
        vm.closeGame("back_key")
        vm.closeGame("back_button")
        assertEquals(listOf("back_key"), logger.events("notes.grid").map { it["via"] })
    }

    @Test
    fun `the sticker book and the notes chosen survive the way back`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.FIND)
        vm.togglePracticeNote(72)
        answerRight(vm)
        val book = vm.state.value.progress
        val notes = vm.state.value.practiceNotes
        vm.closeGame("back_key")
        assertEquals(book, vm.state.value.progress)
        assertEquals(notes, vm.state.value.practiceNotes)
        assertTrue(vm.current in notes)
    }

    @Test
    fun `leaving the tab closes the game`() = runTest(dispatcher) {
        val vm = hearing()
        answerPhrase(vm)
        vm.leaveTab()
        val after = vm.state.value
        assertFalse(after.gameOpen)
        assertTrue(after.results.isEmpty())
        assertEquals(NotesGame.FIND, after.game)
        assertTrue("leaving is not the grid coming back: nothing logged", logger.events("notes.grid").isEmpty())
    }

    @Test
    fun `leaving the tab cuts what plays`() = runTest(dispatcher) {
        val vm = soundingFirstNote()
        vm.leaveTab()
        assertNull(vm.state.value.sounding)
        assertFalse(vm.state.value.phrasePlaying)
        advanceTimeBy(5.seconds)
        assertNull(vm.state.value.sounding)
    }

    @Test
    fun `again and a note switched in the picker keep the game open`() = runTest(dispatcher) {
        val vm = hearing()
        repeat(NotesRound.ROUND_LENGTH) { if (!vm.state.value.roundOver) answerPhrase(vm) }
        assertTrue(vm.state.value.roundOver)
        vm.resetRound() // Again, on the summary
        assertTrue(vm.state.value.gameOpen)
        assertTrue(vm.state.value.hearing)
        assertFalse(vm.state.value.roundOver)

        vm.togglePracticeNote(84)
        assertTrue(vm.state.value.gameOpen)
        assertTrue(vm.state.value.hearing)
        assertTrue(logger.events("notes.grid").isEmpty())
    }

    @Test
    fun `the grid plays no phrase`() = runTest(dispatcher) {
        val vm = hearing()
        vm.closeGame("back_key")
        vm.onPhraseShown() // the screen asks for a phrase as the game comes on screen: none, the tab shows the grid
        advanceUntilIdle()
        assertTrue(tonePlayer.played.isEmpty())
        assertFalse(vm.state.value.phrasePlaying)
    }

    @Test
    fun `the grid closes Hold's microphone with reason grid`() = runTest(dispatcher) {
        val vm = holding()
        vm.onHoldOnScreen(true)
        assertTrue(vm.hold.value.listening)
        vm.closeGame("back_key")
        runCurrent()
        assertFalse(vm.hold.value.listening)
        val close = logger.events("notes.hold").last()
        assertEquals("close", close["action"])
        assertEquals("grid", close["reason"])

        vm.onHoldOnScreen(false) // the balloon leaves the screen after it: nothing closes twice, nothing says picker
        vm.stopSound()
        runCurrent()
        assertEquals(listOf("open", "close"), logger.events("notes.hold").map { it["action"] })
        assertEquals("grid", logger.events("notes.hold").last()["reason"])

        vm.startHolding() // and the grid never opens it again
        runCurrent()
        assertEquals(1, engine.subscriptions)
    }

    @Test
    fun `leaving the tab closes Hold's microphone as left`() = runTest(dispatcher) {
        val vm = holding()
        vm.leaveTab()
        runCurrent()
        assertFalse(vm.hold.value.listening)
        assertEquals("left", logger.events("notes.hold").last()["reason"])
    }

    // ---- The next game never repeats what the child last saw (the grid's final review, 2026-12-03) ----

    /** The ways the grid replaces a game: the way back, the tab left, and the tab left again over the grid (a switch to a tab and on). */
    private val ways = listOf<Pair<String, (NotesViewModel) -> Unit>>(
        "the way back" to { it.closeGame("back_key") },
        "the tab left" to { it.leaveTab() },
        "the way back, then the tab left" to { it.closeGame("back_key"); it.leaveTab() },
    )

    /**
     * A view model asking only [notes], so a note that comes round again shows at once. The notes are stored before it starts: the
     * settings are the test's one, so a loop that made its view models by toggling would find the last one's set.
     */
    private fun askingOnly(vararg notes: Int, seed: Int = 1): NotesViewModel {
        settings.practiceNotes = notes.toSet()
        return viewModel(seed)
    }

    /** The note on screen in the open game: Hold's balloon, or the note Find asks. */
    private val NotesViewModel.shown: Int get() = if (state.value.game == NotesGame.HOLD) hold.value.round.midi else current

    @Test
    fun `a game opened from the grid never starts on the note just left`() = runTest(dispatcher) {
        val games = listOf(NotesGame.FIND, NotesGame.HOLD)
        for (from in games) for (to in games) for ((how, leave) in ways) {
            val vm = askingOnly(60, 62) // two notes: the grid's own hidden round must not be what the next game avoids
            repeat(4) {
                vm.openGame(from)
                val seen = vm.shown
                leave(vm)
                vm.openGame(to)
                assertNotEquals("$from, $how, $to: the note $seen is on screen again", seen, vm.shown)
            }
        }
    }

    /**
     * Three notes and a sweep of seeds, so the round the grid holds (a hidden Find round, or Hold's tab round, whose own note is
     * not the balloon on screen) would show if the next game avoided that and not what the child saw: Hold's balloon X, then
     * Find never asks X first; and the other way, Find's X, then Hold's first balloon is not X.
     */
    @Test
    fun `a game opened from the grid never starts on the balloon or the note the last game showed`() = runTest(dispatcher) {
        val games = listOf(NotesGame.FIND, NotesGame.HOLD)
        for (from in games) for (to in games) for ((how, leave) in ways) for (seed in 1..20) {
            val vm = askingOnly(60, 62, 64, seed = seed)
            vm.openGame(from)
            val seen = vm.shown
            leave(vm)
            vm.openGame(to)
            assertNotEquals("$from, $how, $to, seed $seed: the note $seen is on screen again", seen, vm.shown)
        }
    }

    @Test
    fun `hear opened from the grid never starts on the note the last phrase started on`() = runTest(dispatcher) {
        for ((how, leave) in ways) for (seed in 1..20) {
            val vm = askingOnly(60, 62, 64, seed = seed) // a repeat is likely enough to show over the seeds
            vm.openGame(NotesGame.HEAR)
            val opened = vm.state.value.phrase.first()
            leave(vm)
            vm.openGame(NotesGame.HEAR)
            assertNotEquals("$how, seed $seed: the phrase opens on $opened again", opened, vm.state.value.phrase.first())
        }
    }

    @Test
    fun `the recording of a balloon after the grid names the balloon that was left`() = runTest(dispatcher) {
        val vm = askingOnly(60, 62)
        vm.openGame(NotesGame.HOLD)
        vm.onHoldPermission(true)
        vm.onHoldOnScreen(true)
        runCurrent()
        val left = vm.balloon.midi
        vm.closeGame("back_key")
        vm.onHoldOnScreen(false) // the game leaves the screen with the grid
        vm.openGame(NotesGame.HOLD)
        vm.onHoldOnScreen(true)
        runCurrent()
        assertEquals(2, recorder.started.size)
        assertEquals("the note the child saw before, not the hidden Find note", left, recorder.started.last().previous)
        assertNotEquals(left, vm.balloon.midi)
    }

    @Test
    fun `the sound and the book the grid holds are the ones the next game opens with`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.FIND)
        answerRight(vm)
        vm.toggleSound()
        val book = vm.state.value.progress
        vm.closeGame("back_key")
        vm.openGame(NotesGame.HEAR)
        assertEquals(book, vm.state.value.progress)
        assertFalse("the sound stayed off", vm.state.value.soundOn)
    }

    @Test
    fun `a tile logs the game before the phrase it draws`() {
        val vm = viewModel()
        vm.openGame(NotesGame.HEAR)
        val order = logger.events.map { it.event }.filter { it == "notes.game" || it == "notes.phrase" }
        assertEquals(listOf("notes.game", "notes.phrase"), order)
    }

    /** How long the phrase on screen takes to play when it starts at once (hear again, or after the last note), in milliseconds. */
    private val NotesViewModel.playbackMillis: Long
        get() = state.value.phrase.size * (NotesViewModel.NOTE_MS + NotesViewModel.GAP_MS).toLong()

    /** How long a phrase that has just come on screen (`onPhraseShown`) takes: the breath, then the playback. */
    private val NotesViewModel.shownMillis: Long
        get() = NotesViewModel.LEAD_MS + playbackMillis

    /** The tones the player is asked for when [phrase] is heard. */
    private fun tonesOf(phrase: List<Int>) = phrase.map {
        FakeReferenceTonePlayer.Played(
            NoteMath.midiToFrequency(it),
            NotesViewModel.NOTE_MS,
            TONE_VOLUME,
        )
    }

    @Test
    fun `a fresh phrase waits to be shown before it plays`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        val length = vm.shownMillis
        advanceTimeBy(length.milliseconds) // time alone sounds nothing
        assertTrue(tonePlayer.played.isEmpty())
        assertFalse(vm.state.value.phrasePlaying)

        vm.onPhraseShown()
        assertTrue(vm.state.value.phrasePlaying)
        advanceTimeBy((length - 1).milliseconds)
        assertTrue(vm.state.value.phrasePlaying)
        advanceTimeBy(2.milliseconds)
        assertFalse(vm.state.value.phrasePlaying)
        assertEquals(tonesOf(phrase), tonePlayer.played)
        assertEquals("the last note's room rings on", 0, tonePlayer.stopCount)
    }

    @Test
    fun `showing the same phrase twice plays it once`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        vm.onPhraseShown()
        vm.onPhraseShown() // the same instant
        advanceTimeBy((vm.shownMillis + 1).milliseconds)
        vm.onPhraseShown() // the screen came back to the same phrase
        advanceTimeBy((vm.playbackMillis + 1).milliseconds)
        assertEquals(tonesOf(phrase), tonePlayer.played)
        assertFalse(vm.state.value.phrasePlaying)
    }

    @Test
    fun `hear again plays the phrase once more`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        vm.onPhraseShown()
        advanceTimeBy((vm.shownMillis + 1).milliseconds)
        assertEquals(phrase.size, tonePlayer.played.size)

        vm.hearAgain()
        assertTrue(vm.state.value.phrasePlaying)
        advanceTimeBy((vm.playbackMillis + 1).milliseconds)
        assertEquals(tonesOf(phrase + phrase), tonePlayer.played)
        assertFalse(vm.state.value.phrasePlaying)
        assertEquals(0, tonePlayer.stopCount)
    }

    @Test
    fun `hear again in the middle of the phrase starts it over`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        vm.onPhraseShown()
        advanceTimeBy((NotesViewModel.LEAD_MS + NotesViewModel.NOTE_MS + NotesViewModel.GAP_MS + 1L).milliseconds) // the second tone has sounded
        assertEquals(2, tonePlayer.played.size)

        vm.hearAgain()
        advanceTimeBy((vm.playbackMillis + 1).milliseconds)
        assertEquals(tonesOf(phrase.take(2) + phrase), tonePlayer.played) // the old one stopped where it was
        assertFalse(vm.state.value.phrasePlaying)
    }

    @Test
    fun `hear again does nothing in find`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.hearAgain()
        vm.onPhraseShown()
        advanceTimeBy(2.seconds)
        assertTrue(tonePlayer.played.isEmpty())
        assertFalse(vm.state.value.phrasePlaying)
    }

    @Test
    fun `the phrase sounds with the sound switch off, the placed note does not`() = runTest(dispatcher) {
        settings.noteSound = false
        val vm = hearing()
        val first = vm.state.value.phrase
        vm.onPhraseShown()
        advanceTimeBy((vm.shownMillis + 1).milliseconds)
        assertEquals(tonesOf(first), tonePlayer.played)

        answerPhrase(vm) // the phrase just answered sounds again
        val heard = tonePlayer.played.size
        val phrase = vm.state.value.phrase
        vm.onNoteTapped(phrase[1]) // right, not the last of three
        assertEquals(2, vm.state.value.placed)
        assertEquals(heard, tonePlayer.played.size)
    }

    @Test
    fun `a right tap while the phrase plays is ignored`() = runTest(dispatcher) {
        val vm = hearing()
        fun assertTapsAreIgnored() {
            val playing = vm.state.value
            vm.onNoteTapped(vm.current)
            vm.onNoteTapped(vm.otherNote())
            assertTrue(vm.state.value.results.isEmpty())
            assertEquals(playing, vm.state.value)
        }
        vm.onPhraseShown()
        advanceTimeBy(1.milliseconds)
        assertTrue(vm.state.value.phrasePlaying)
        assertNull(vm.state.value.sounding) // the breath: the phrase plays, no note yet
        assertTapsAreIgnored()

        advanceTimeBy((NotesViewModel.LEAD_MS + 1L).milliseconds)
        assertEquals(0, vm.state.value.sounding) // a note is sounding now
        assertTrue(vm.state.value.phrasePlaying)
        assertTapsAreIgnored()
    }

    @Test
    fun `the finished phrase plays back and then the next phrase comes`() = runTest(dispatcher) {
        val vm = hearing()
        val first = vm.state.value
        vm.onNoteTapped(vm.current) // the last note of a phrase of two
        assertTrue(vm.state.value.solved)
        assertTrue(vm.state.value.phrasePlaying)

        advanceTimeBy((vm.playbackMillis - 1).milliseconds)
        assertEquals(first.phraseId, vm.state.value.phraseId)
        assertTrue(vm.state.value.phrasePlaying)
        assertEquals(tonesOf(first.phrase), tonePlayer.played) // the placed notes were not sounded on top of it

        advanceTimeBy(2.milliseconds)
        assertEquals(first.phraseId + 1, vm.state.value.phraseId)
        assertFalse(vm.state.value.phrasePlaying)
        assertFalse(vm.state.value.solved)
        assertEquals(0, tonePlayer.stopCount)
    }

    @Test
    fun `hear again while the answer plays restarts it and the next phrase still comes once`() = runTest(dispatcher) {
        val vm = hearing()
        val first = vm.state.value
        vm.onNoteTapped(vm.current)
        advanceTimeBy((vm.playbackMillis - 100).milliseconds)

        vm.hearAgain()
        advanceTimeBy(200.milliseconds) // where the first playback would have ended
        assertEquals(first.phraseId, vm.state.value.phraseId)
        assertTrue(vm.state.value.phrasePlaying)

        advanceTimeBy(vm.playbackMillis.milliseconds)
        assertEquals(first.phraseId + 1, vm.state.value.phraseId)
        assertFalse(vm.state.value.phrasePlaying)

        advanceTimeBy(5.seconds)
        assertEquals(first.phraseId + 1, vm.state.value.phraseId) // the restarted one was the only one to move on
    }

    @Test
    fun `leaving the tab stops the phrase`() = runTest(dispatcher) {
        val vm = hearing()
        vm.onPhraseShown()
        advanceTimeBy((NotesViewModel.LEAD_MS + 1L).milliseconds) // the breath is over, the first tone sounds
        val heard = tonePlayer.played.size
        assertEquals(1, heard)
        val stops = tonePlayer.stopCount

        vm.resetRound()
        assertEquals(stops + 1, tonePlayer.stopCount)
        assertFalse(vm.state.value.phrasePlaying)

        advanceTimeBy(2.seconds)
        assertEquals(heard, tonePlayer.played.size)
        assertEquals(stops + 1, tonePlayer.stopCount)
    }

    @Test
    fun `changing the notes mid-playback stops it and draws a new phrase`() = runTest(dispatcher) {
        val vm = hearing()
        vm.onPhraseShown()
        advanceTimeBy((NotesViewModel.LEAD_MS + 1L).milliseconds) // the breath is over, the first tone sounds
        val heard = tonePlayer.played.size
        assertEquals(1, heard)
        val stops = tonePlayer.stopCount

        vm.togglePracticeNote(69)
        assertEquals(stops + 1, tonePlayer.stopCount)
        val state = vm.state.value
        assertFalse(state.phrasePlaying)
        assertEquals(2, state.phrase.size)
        assertTrue(state.phrase.all { it in state.practiceNotes })
        assertTrue(69 in state.practiceNotes)
        assertTrue(state.results.isEmpty())

        advanceTimeBy(2.seconds)
        assertEquals(heard, tonePlayer.played.size) // no tone of the old phrase
        assertEquals(state, vm.state.value)
    }

    @Test
    fun `the screen's stop sound ends the playback`() = runTest(dispatcher) {
        val vm = hearing()
        vm.onPhraseShown()
        advanceTimeBy((NotesViewModel.LEAD_MS + 1L).milliseconds) // the breath is over, the first tone sounds
        val heard = tonePlayer.played.size
        assertTrue(vm.state.value.phrasePlaying)
        assertEquals(1, heard)
        val stops = tonePlayer.stopCount

        vm.stopSound()
        assertEquals(stops + 1, tonePlayer.stopCount)
        assertFalse(vm.state.value.phrasePlaying)

        advanceTimeBy(2.seconds)
        assertEquals(heard, tonePlayer.played.size)
        assertEquals(stops + 1, tonePlayer.stopCount)
    }

    @Test
    fun `the screen going away mid-answer moves the round on rather than strand it`() = runTest(dispatcher) {
        val vm = hearing()
        val first = vm.state.value
        vm.onNoteTapped(vm.current)
        advanceTimeBy(1.milliseconds)
        assertTrue(vm.state.value.solved)

        vm.stopSound()
        val state = vm.state.value
        assertFalse(state.solved)
        assertFalse(state.phrasePlaying)
        assertEquals(first.phraseId + 1, state.phraseId)

        advanceTimeBy(2.seconds)
        assertEquals(state, vm.state.value) // the cut playback did not move it on a second time
        assertEquals(1, tonePlayer.played.size)
    }

    @Test
    fun `a placed note sounds its length and rings on, and the staff is never locked`() = runTest(dispatcher) {
        val vm = hearing()
        answerPhrase(vm) // the next phrase has three notes
        val phrase = vm.state.value.phrase
        val heard = tonePlayer.played.size
        val stops = tonePlayer.stopCount

        vm.onNoteTapped(phrase[1])
        assertEquals(
            FakeReferenceTonePlayer.Played(
                NoteMath.midiToFrequency(phrase[1]),
                NotesViewModel.NOTE_MS,
                TONE_VOLUME,
            ),
            tonePlayer.played.last(),
        )
        assertEquals(heard + 1, tonePlayer.played.size)
        assertFalse(vm.state.value.solved) // the next column is live at once
        assertFalse(vm.state.value.phrasePlaying)
        assertEquals(stops, tonePlayer.stopCount)

        advanceTimeBy((NotesViewModel.NOTE_MS + 1L).milliseconds) // the note has let itself go: its room rings on
        assertEquals(stops, tonePlayer.stopCount)
    }

    @Test
    fun `nothing cuts the phrase that follows a placed note, nor its last note's room`() = runTest(dispatcher) {
        val vm = hearing()
        answerPhrase(vm)
        val phrase = vm.state.value.phrase
        vm.onNoteTapped(phrase[1])
        advanceTimeBy(100.milliseconds)
        vm.onNoteTapped(vm.current) // the last note, soon after: the phrase plays
        val stops = tonePlayer.stopCount

        advanceTimeBy((NotesViewModel.NOTE_MS + 50L).milliseconds) // past the placed note's own end
        assertEquals(stops, tonePlayer.stopCount)
        assertTrue(vm.state.value.phrasePlaying)

        advanceTimeBy(vm.playbackMillis.milliseconds)
        assertEquals(stops, tonePlayer.stopCount)
        assertFalse(vm.state.value.phrasePlaying)
    }

    /** A note's room rings a second and more past its end: wherever silence is wanted, it is hushed with the note. */
    @Test
    fun `a game switch hushes the room of a note that has ended`() = runTest(dispatcher) {
        val vm = viewModel()
        answerRight(vm) // Find's note is over, its room rings
        assertEquals(0, tonePlayer.stopCount)
        vm.openGame(NotesGame.HEAR)
        assertEquals(1, tonePlayer.stopCount)
        vm.openGame(NotesGame.FIND) // nothing of this game's sounds now: the shared player is left alone
        assertEquals(1, tonePlayer.stopCount)
    }

    @Test
    fun `Hold's balloon comes up in silence`() = runTest(dispatcher) {
        val vm = hearing()
        vm.onPhraseShown()
        advanceTimeBy((vm.shownMillis + 1).milliseconds) // the phrase is over, its last note's room rings
        assertEquals(0, tonePlayer.stopCount)
        vm.openGame(NotesGame.HOLD) // its microphone must not hear the room
        assertEquals(1, tonePlayer.stopCount)
    }

    @Test
    fun `the sound switched off hushes the room of a found note`() = runTest(dispatcher) {
        val vm = viewModel()
        answerRight(vm)
        vm.toggleSound()
        assertEquals(1, tonePlayer.stopCount)
        vm.toggleSound()
        vm.toggleSound() // nothing has sounded since
        assertEquals(1, tonePlayer.stopCount)
    }

    @Test
    fun `switching the sound off mid-phrase does not cut the phrase`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        vm.onPhraseShown()
        advanceTimeBy((NotesViewModel.LEAD_MS + 1L).milliseconds) // the breath is over, the first tone sounds
        assertEquals(1, tonePlayer.played.size)
        val stops = tonePlayer.stopCount

        vm.toggleSound()
        assertEquals(stops, tonePlayer.stopCount)
        assertTrue(vm.state.value.phrasePlaying)

        advanceTimeBy(vm.playbackMillis.milliseconds)
        assertEquals(tonesOf(phrase), tonePlayer.played)
    }

    @Test
    fun `a phrase that comes on screen waits a breath, then sounds each note for its length`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        assertEquals(2, phrase.size)
        val started = testScheduler.currentTime

        vm.onPhraseShown()
        runCurrent()
        assertTrue(vm.state.value.phrasePlaying)
        assertNull(vm.state.value.sounding)
        assertTrue(tonePlayer.played.isEmpty())

        advanceTimeBy((NotesViewModel.LEAD_MS - 1L).milliseconds)
        runCurrent()
        assertNull(vm.state.value.sounding) // the breath is not over yet
        assertTrue(tonePlayer.played.isEmpty())

        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertEquals(tonesOf(phrase.take(1)), tonePlayer.played) // one tone, NOTE_MS long
        assertEquals(0, vm.state.value.sounding)

        advanceTimeBy((NotesViewModel.NOTE_MS - 1L).milliseconds)
        runCurrent()
        assertEquals(0, vm.state.value.sounding) // still the first note
        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertNull(vm.state.value.sounding) // it has played out; the gap
        assertEquals(1, tonePlayer.played.size)

        advanceTimeBy((NotesViewModel.GAP_MS - 1L).milliseconds)
        runCurrent()
        assertNull(vm.state.value.sounding)
        assertEquals(1, tonePlayer.played.size)
        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertEquals(tonesOf(phrase), tonePlayer.played)
        assertEquals(1, vm.state.value.sounding)
        assertTrue(vm.state.value.phrasePlaying)

        advanceTimeBy(((NotesViewModel.NOTE_MS + NotesViewModel.GAP_MS) - 1L).milliseconds)
        runCurrent()
        assertTrue(vm.state.value.phrasePlaying) // the last gap is still to pass
        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertFalse(vm.state.value.phrasePlaying)
        assertNull(vm.state.value.sounding)
        assertEquals(vm.shownMillis, testScheduler.currentTime - started)
        assertEquals(0, tonePlayer.stopCount)
    }

    @Test
    fun `hear again starts at once`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        vm.onPhraseShown()
        advanceTimeBy((vm.shownMillis + 1).milliseconds)
        assertEquals(tonesOf(phrase), tonePlayer.played)
        assertFalse(vm.state.value.phrasePlaying)
        assertNull(vm.state.value.sounding)

        vm.hearAgain()
        runCurrent()
        assertEquals(tonesOf(phrase + phrase.take(1)), tonePlayer.played) // a new tone at once, no breath
        assertEquals(0, vm.state.value.sounding)
        assertTrue(vm.state.value.phrasePlaying)

        advanceTimeBy((NotesViewModel.NOTE_MS + NotesViewModel.GAP_MS).milliseconds)
        runCurrent()
        assertEquals(1, vm.state.value.sounding)
        vm.hearAgain() // cut in the middle of the second note: the old note goes dark at once
        // A window only this test sees: production's Main.immediate runs the job body inline, so no frame shows it dark.
        assertNull(vm.state.value.sounding)
        runCurrent()
        assertEquals(0, vm.state.value.sounding)
    }

    @Test
    fun `hear again during the breath starts at once and the breath sounds nothing later`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        vm.onPhraseShown()
        advanceTimeBy((NotesViewModel.LEAD_MS / 2L).milliseconds)
        assertTrue(tonePlayer.played.isEmpty())

        vm.hearAgain()
        runCurrent()
        assertEquals(tonesOf(phrase.take(1)), tonePlayer.played)
        assertEquals(0, vm.state.value.sounding)

        advanceTimeBy((vm.playbackMillis + NotesViewModel.LEAD_MS).milliseconds)
        assertEquals(tonesOf(phrase), tonePlayer.played) // the cut breath did not start a second playback
        assertFalse(vm.state.value.phrasePlaying)
        assertNull(vm.state.value.sounding)
    }

    @Test
    fun `the finished phrase lights its notes in turn with no breath first`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        assertEquals(2, phrase.size)
        vm.onNoteTapped(vm.current) // the last note of a phrase of two
        runCurrent()
        assertEquals(tonesOf(phrase.take(1)), tonePlayer.played) // a tone at once
        assertEquals(0, vm.state.value.sounding)

        advanceTimeBy((NotesViewModel.NOTE_MS + NotesViewModel.GAP_MS).milliseconds)
        runCurrent()
        assertEquals(tonesOf(phrase), tonePlayer.played)
        assertEquals(1, vm.state.value.sounding)
    }

    /** A view model on Hear whose first phrase was shown and whose first note is sounding now. */
    private fun TestScope.soundingFirstNote(): NotesViewModel {
        val vm = hearing()
        vm.onPhraseShown()
        advanceTimeBy(NotesViewModel.LEAD_MS.milliseconds)
        runCurrent()
        assertEquals(0, vm.state.value.sounding)
        return vm
    }

    @Test
    fun `a cut playback leaves no note lit`() = runTest(dispatcher) {
        val cuts = listOf<Pair<String, (NotesViewModel) -> Unit>>(
            "the tab left" to { it.leaveTab() },
            "the screen gone" to { it.stopSound() },
            "other notes picked" to { it.togglePracticeNote(69) },
        )
        for ((name, cut) in cuts) {
            val vm = soundingFirstNote()
            cut(vm)
            assertNull(name, vm.state.value.sounding)
            advanceTimeBy(5.seconds)
            assertNull("$name, later", vm.state.value.sounding) // the cut playback lights nothing more
        }
    }

    @Test
    fun `the screen going away while the finished phrase plays leaves no note lit`() = runTest(dispatcher) {
        val vm = hearing()
        val first = vm.state.value
        vm.onNoteTapped(vm.current)
        runCurrent()
        assertEquals(0, vm.state.value.sounding)

        vm.stopSound() // the answer moves on at once
        assertEquals(first.phraseId + 1, vm.state.value.phraseId)
        assertNull(vm.state.value.sounding)

        // And the round's last phrase: the summary comes up with nothing lit.
        val last = hearing()
        while (last.state.value.answered + (last.state.value.phrase.size - last.state.value.placed) < NotesRound.ROUND_LENGTH) {
            answerPhrase(last)
        }
        repeat(Phrases.MAX_LENGTH) { if (!last.state.value.solved) last.onNoteTapped(last.current) }
        assertEquals(NotesRound.ROUND_LENGTH, last.state.value.answered)
        runCurrent()
        assertEquals(0, last.state.value.sounding)

        last.stopSound()
        assertTrue(last.state.value.roundOver)
        assertNull(last.state.value.sounding)
    }

    @Test
    fun `a placed note sounds without lighting anything`() = runTest(dispatcher) {
        val vm = hearing()
        answerPhrase(vm) // clean, so the next phrase has three notes
        val phrase = vm.state.value.phrase
        assertEquals(3, phrase.size)
        val heard = tonePlayer.played.size

        vm.onNoteTapped(phrase[1]) // right, not the last of three
        runCurrent()
        assertEquals(tonesOf(listOf(phrase[1])), tonePlayer.played.drop(heard)) // one tone of NOTE_MS
        assertNull(vm.state.value.sounding)

        advanceTimeBy((NotesViewModel.NOTE_MS + 1L).milliseconds)
        assertNull(vm.state.value.sounding)
    }

    /** A view model that asks only middle C, the book as stored holding [count] of it. */
    private fun askingC4(count: Int, game: NotesGame = NotesGame.FIND): NotesViewModel {
        settings.practiceNotes = setOf(60)
        settings.noteProgress = NoteProgress(mapOf(60 to count))
        return viewModel().also { if (game == NotesGame.HEAR) it.openGame(game) }
    }

    @Test
    fun `stored progress is restored`() {
        settings.noteProgress = NoteProgress(mapOf(60 to 3))
        assertEquals(NoteProgress(mapOf(60 to 3)), viewModel().state.value.progress)
    }

    @Test
    fun `a first-try find grows the note and is saved`() = runTest(dispatcher) {
        val vm = viewModel()
        val asked = vm.current
        answerRight(vm)
        assertEquals(1, vm.state.value.progress.countOf(asked))
        assertEquals(1, settings.noteProgress.countOf(asked))
        assertTrue(asked in vm.state.value.grewThisRound)
        assertTrue(asked in vm.state.value.askedThisRound)
    }

    @Test
    fun `a miss costs the note asked one step, once`() = runTest(dispatcher) {
        val vm = askingC4(count = 3)
        StaffNotes.ALL.filter { it != 60 }.take(3).forEach(vm::onNoteTapped)
        assertEquals(2, vm.state.value.progress.countOf(60))
        assertEquals(2, settings.noteProgress.countOf(60)) // saved at the first miss

        vm.onNoteTapped(60)
        assertEquals(2, vm.state.value.progress.countOf(60)) // finding it late is not a find
        assertEquals(2, settings.noteProgress.countOf(60))
        assertTrue(60 !in vm.state.value.grewThisRound)
        assertTrue(60 in vm.state.value.askedThisRound) // asked all the same
    }

    @Test
    fun `a known note never loses its star`() = runTest(dispatcher) {
        val vm = askingC4(count = NoteProgress.KNOWN_AT)
        vm.onNoteTapped(vm.otherNote())
        assertEquals(NoteProgress.KNOWN_AT, vm.state.value.progress.countOf(60))
        assertEquals(NoteProgress.KNOWN_AT, settings.noteProgress.countOf(60))
        assertTrue(logger.events("notes.known").isEmpty())

        answerRight(vm)
        answerRight(vm) // and found at the first try, a known note stays where it is
        assertEquals(NoteProgress.KNOWN_AT, vm.state.value.progress.countOf(60))
        assertTrue(60 !in vm.state.value.grewThisRound)
        assertTrue(logger.events("notes.known").isEmpty())
    }

    @Test
    fun `reaching eight is logged once`() = runTest(dispatcher) {
        val vm = askingC4(count = NoteProgress.KNOWN_AT - 1)
        answerRight(vm)
        assertTrue(vm.state.value.progress.isKnown(60))
        val known = logger.events("notes.known").single()
        assertEquals('i', known.level)
        assertEquals(LogTags.NOTES, known.tag)
        assertEquals(60, known["midi"])

        answerRight(vm) // known already: nothing to log again
        assertEquals(1, logger.events("notes.known").size)
    }

    @Test
    fun `hear feeds the same book`() = runTest(dispatcher) {
        val vm = hearing()
        answerPhrase(vm) // the next phrase has three notes, so its first placement is not the last
        val placed = vm.current
        val before = vm.state.value.progress.countOf(placed)

        vm.onNoteTapped(placed)
        assertFalse(vm.state.value.solved)
        assertEquals(before + 1, vm.state.value.progress.countOf(placed))
        assertEquals(before + 1, settings.noteProgress.countOf(placed))
        assertTrue(placed in vm.state.value.grewThisRound)
        assertTrue(placed in vm.state.value.askedThisRound)
    }

    @Test
    fun `a miss in hear costs the note asked one step, once`() = runTest(dispatcher) {
        val vm = askingC4(count = 3, game = NotesGame.HEAR)
        assertEquals(60, vm.current)

        StaffNotes.ALL.filter { it != 60 }.take(2).forEach(vm::onNoteTapped)
        assertEquals(2, vm.state.value.progress.countOf(60))
        assertEquals(2, settings.noteProgress.countOf(60))

        vm.onNoteTapped(60)
        assertEquals(2, vm.state.value.progress.countOf(60))
        assertTrue(60 in vm.state.value.askedThisRound)
        assertTrue(60 !in vm.state.value.grewThisRound)
    }

    @Test
    fun `progress survives a new round, a new game and new notes`() = runTest(dispatcher) {
        val vm = viewModel()
        repeat(3) { answerRight(vm) }
        val progress = vm.state.value.progress
        assertTrue(progress.counts.isNotEmpty())
        assertTrue(vm.state.value.grewThisRound.isNotEmpty())
        assertTrue(vm.state.value.askedThisRound.isNotEmpty())

        vm.resetRound()
        assertEquals(progress, vm.state.value.progress)
        assertTrue(vm.state.value.grewThisRound.isEmpty())
        assertTrue(vm.state.value.askedThisRound.isEmpty())

        repeat(2) { answerRight(vm) }
        val later = vm.state.value.progress
        vm.openGame(NotesGame.HEAR)
        assertEquals(later, vm.state.value.progress)
        assertTrue(vm.state.value.grewThisRound.isEmpty())
        assertTrue(vm.state.value.askedThisRound.isEmpty())

        answerPhrase(vm)
        val heard = vm.state.value.progress
        assertTrue(vm.state.value.grewThisRound.isNotEmpty())
        vm.togglePracticeNote(69)
        assertEquals(heard, vm.state.value.progress)
        assertTrue(vm.state.value.grewThisRound.isEmpty())
        assertTrue(vm.state.value.askedThisRound.isEmpty())
        assertEquals(heard, settings.noteProgress)
    }

    @Test
    fun `a phrase cut while being heard plays again when the screen returns`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        vm.onPhraseShown()
        advanceTimeBy((NotesViewModel.LEAD_MS + 1L).milliseconds)
        assertEquals(1, tonePlayer.played.size) // one tone has sounded
        vm.stopSound()
        assertFalse(vm.state.value.phrasePlaying)

        vm.onPhraseShown() // the screen came back to the same phrase
        assertTrue(vm.state.value.phrasePlaying)
        advanceTimeBy((vm.shownMillis + 1).milliseconds)
        assertEquals(tonesOf(phrase.take(1) + phrase), tonePlayer.played)
        assertFalse(vm.state.value.phrasePlaying)
    }

    @Test
    fun `a phrase cut during its breath plays again when the screen returns`() = runTest(dispatcher) {
        val vm = hearing()
        val phrase = vm.state.value.phrase
        vm.onPhraseShown()
        advanceTimeBy((NotesViewModel.LEAD_MS - 1L).milliseconds)
        runCurrent()
        assertTrue(tonePlayer.played.isEmpty()) // still the breath: nothing has sounded
        vm.stopSound()
        assertFalse(vm.state.value.phrasePlaying)
        advanceTimeBy(5.seconds)
        assertTrue(tonePlayer.played.isEmpty()) // the cut breath sounds nothing later

        vm.onPhraseShown() // the screen came back to the same phrase
        assertTrue(vm.state.value.phrasePlaying)
        advanceTimeBy((NotesViewModel.LEAD_MS - 1L).milliseconds)
        runCurrent()
        assertTrue(tonePlayer.played.isEmpty()) // it waits its breath again
        advanceTimeBy(1.milliseconds)
        runCurrent()
        assertEquals(tonesOf(phrase.take(1)), tonePlayer.played)
        advanceTimeBy((vm.playbackMillis + 1).milliseconds)
        assertEquals(tonesOf(phrase), tonePlayer.played)
        assertFalse(vm.state.value.phrasePlaying)
    }

    @Test
    fun `two quick placements each sound whole`() = runTest(dispatcher) {
        val vm = hearing()
        answerPhrase(vm)
        answerPhrase(vm) // two clean phrases, so the staircase has reached four notes
        val phrase = vm.state.value.phrase
        assertEquals(4, phrase.size)
        val heard = tonePlayer.played.size
        val stops = tonePlayer.stopCount

        vm.onNoteTapped(phrase[1])
        advanceTimeBy(100.milliseconds)
        vm.onNoteTapped(phrase[2]) // neither is the last note: the second sounds 100 ms into the first
        assertEquals(tonesOf(phrase.subList(1, 3)), tonePlayer.played.drop(heard)) // both NOTE_MS long
        assertEquals(stops, tonePlayer.stopCount)

        advanceTimeBy((NotesViewModel.NOTE_MS + 1L).milliseconds) // both notes are over, their rooms ring on
        assertEquals(stops, tonePlayer.stopCount)
    }

    // ---- Hold (2026-11-28): the microphone, the tick, the saving and the log ----

    /** A view model on Hold, the microphone allowed and open: the balloon on screen opened it. */
    private fun TestScope.holding(): NotesViewModel {
        return viewModel().apply {
            openGame(NotesGame.HOLD)
            onHoldPermission(true)
            onHoldOnScreen(true)
            runCurrent()
        }
    }

    private val NotesViewModel.balloon: HoldState get() = hold.value.round

    /** The microphone hears [frames], one at a time. */
    private fun TestScope.hear(frames: List<PitchFrame>) = frames.forEach {
        engine.frames.tryEmit(it)
        runCurrent()
    }

    /** The balloon's note held past its length: it flies. */
    private fun TestScope.fly(vm: NotesViewModel) {
        hear(tone(vm.balloon.midi, vm.balloon.fullMs + 400.0))
        assertEquals("flown", HoldPhase.FLOWN, vm.balloon.phase)
    }

    /** [fly], and quiet until the next balloon is up (or the round is over). */
    private fun TestScope.flyAndWait(vm: NotesViewModel) {
        fly(vm)
        hear(quiet(HoldRules().letGoMs + 300.0))
    }

    /** The balloon's note held a second and a half, then quiet: it drops. */
    private fun TestScope.drop(vm: NotesViewModel) {
        hear(tone(vm.balloon.midi, 1500.0) + quiet(400.0))
        assertEquals("dropped", HoldPhase.DROPPED, vm.balloon.phase)
    }

    /** Click [n] of the newest tick, heard now. */
    private fun TestScope.tick(n: Int) {
        player.events.tryEmit(BeatEvent(ClickEvent(n * 48_000L, BeatStrength.WEAK, n % 4, n / 4L), audibleAtNanos = 0L, sessionId = player.lastSession))
        runCurrent()
    }

    @Test
    fun `hold is shown at once, the card or the balloon by what the phone says`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.HOLD)
        assertEquals(NotesGame.HOLD, vm.state.value.game)
        assertTrue(vm.state.value.gameOpen)
        assertFalse("no microphone yet: the card", vm.mic.value.granted)
        vm.onHoldPermission(true)
        assertTrue(vm.mic.value.granted)
        assertEquals(NotesGame.HOLD, vm.state.value.game)
    }

    @Test
    fun `a yes to the phone's question allows the microphone`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.HOLD)
        vm.onHoldPermissionAnswer(granted = true, canAskAgain = true)
        assertTrue(vm.mic.value.granted)
        assertFalse(vm.mic.value.blocked)
        assertTrue("Hold stays open", vm.state.value.gameOpen)
    }

    @Test
    fun `a no keeps the card and Hold open`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.HOLD)
        vm.onHoldPermissionAnswer(granted = false, canAskAgain = true)
        assertFalse(vm.mic.value.blocked)
        assertFalse(vm.mic.value.granted)
        assertEquals(NotesGame.HOLD, vm.state.value.game)
        assertTrue(vm.state.value.gameOpen)
    }

    @Test
    fun `a phone that will not ask again is blocked`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.HOLD)
        vm.onHoldPermissionAnswer(granted = false, canAskAgain = false)
        assertTrue(vm.mic.value.blocked)
        vm.onHoldPermission(true)
        assertFalse("allowed in Settings, it is no longer blocked", vm.mic.value.blocked)
    }

    @Test
    fun `not now on Hold's card goes to the grid`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.HOLD)
        vm.onHoldPermission(false)
        assertTrue(vm.state.value.gameOpen)
        vm.onHoldNotNow()
        assertFalse(vm.state.value.gameOpen)
        assertNotEquals("Hold is not what the closed tab holds", NotesGame.HOLD, vm.state.value.game)
        val grid = logger.events("notes.grid").single()
        assertEquals("not_now", grid["via"])
        assertEquals('i', grid.level)
        assertEquals(LogTags.NOTES, grid.tag)
    }

    @Test
    fun `the microphone opens only with the permission`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.HOLD)
        vm.onHoldOnScreen(true) // told of a balloon while the phone has not said yes: nothing opens
        runCurrent()
        assertEquals(0, engine.subscriptions)
        vm.onHoldPermission(true)
        vm.startHolding() // the screen's effect, as the phone says yes
        runCurrent()
        assertEquals(1, engine.subscriptions)
        assertTrue(vm.hold.value.listening)
        vm.startHolding()
        runCurrent()
        assertEquals(1, engine.subscriptions)
    }

    /**
     * Hold opens its microphone as the scales game does (since 2026-12-03): the balloon coming on screen opens it in the view
     * model, and the screen's own effect (`startHolding`: the app comes back, or the phone says yes) opens it only while the
     * balloon is on screen.
     */
    @Test
    fun `the balloon coming on screen opens the microphone, and off screen nothing opens it`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.HOLD)
        vm.onHoldPermission(true)
        vm.startHolding() // the app is there and the phone says yes, but no balloon is on screen yet
        runCurrent()
        assertEquals("not while the balloon is off screen", 0, engine.subscriptions)

        vm.onHoldOnScreen(true)
        runCurrent()
        assertEquals(1, engine.subscriptions)
        assertTrue(vm.hold.value.listening)
        vm.onHoldOnScreen(true)
        vm.startHolding() // the screen's own effect asks too: still one microphone
        runCurrent()
        assertEquals(1, engine.subscriptions)
        assertEquals(listOf("open"), logger.events("notes.hold").map { it["action"] })

        vm.onHoldOnScreen(false) // the picker
        vm.startHolding() // the app coming back under the picker opens nothing
        runCurrent()
        assertEquals(1, engine.subscriptions)
        assertFalse(vm.hold.value.listening)
    }

    /** The microphone closed under a growing balloon (the picker, the app put away): it waits again and is no retry (`HoldGame.stopped`). */
    @Test
    fun `a growing balloon waits again when the microphone closes under it`() = runTest(dispatcher) {
        val vm = holding()
        hear(tone(vm.balloon.midi, 1200.0))
        assertEquals(HoldPhase.GROWING, vm.balloon.phase)
        vm.stopListening() // the app put away
        assertEquals(HoldPhase.WAITING, vm.balloon.phase)
        assertEquals(0.0, vm.balloon.heldMs, 0.0)
        vm.startListening() // and back
        runCurrent()
        hear(quiet(600.0))
        assertEquals(HoldPhase.WAITING, vm.balloon.phase)
        assertFalse("the silence it came back to made it a retry", vm.balloon.retry)
        assertTrue("no balloon ended", logger.events("notes.balloon").isEmpty())
    }

    @Test
    fun `it closes when the balloon leaves the screen`() = runTest(dispatcher) {
        val vm = holding()
        vm.onHoldOnScreen(true)
        vm.onHoldOnScreen(false)
        runCurrent()
        assertFalse(vm.hold.value.listening)
        val close = logger.events("notes.hold").last()
        assertEquals("close", close["action"])
        assertEquals("picker", close["reason"])
    }

    @Test
    fun `it closes when the tab is left or the app goes away`() = runTest(dispatcher) {
        val vm = holding()
        vm.stopListening()
        runCurrent()
        assertFalse(vm.hold.value.listening)
        assertEquals(listOf("open", "close"), logger.events("notes.hold").map { it["action"] })
        assertEquals("left", logger.events("notes.hold").last()["reason"])
        vm.startHolding()
        runCurrent()
        vm.stopSound()
        runCurrent()
        assertFalse("stopSound closes it too", vm.hold.value.listening)
    }

    @Test
    fun `frames reach the game`() = runTest(dispatcher) {
        val vm = holding()
        hear(tone(vm.balloon.midi, 1200.0))
        assertEquals(HoldPhase.GROWING, vm.balloon.phase)
    }

    @Test
    fun `the tick starts with the note and is a run's`() = runTest(dispatcher) {
        val vm = holding()
        hear(tone(vm.balloon.midi, 600.0))
        assertEquals(listOf(FakeMetronomePlayer.Started(MetronomeConfig(60), MetronomePlayer.Owner.RUN, true)), player.started)
    }

    @Test
    fun `the tick stops at once on a drop`() = runTest(dispatcher) {
        val vm = holding()
        drop(vm)
        assertEquals(1, player.stopCount)
        assertNull(player.playback.value)
    }

    @Test
    fun `the tick stops once the click that follows the last beat has sounded`() = runTest(dispatcher) {
        val vm = holding()
        fly(vm)
        (0..3).forEach { tick(it) } // a full bar: four beats
        advanceTimeBy(500.milliseconds)
        assertEquals(0, player.stopCount)
        tick(4)
        advanceTimeBy((NotesViewModel.TICK_TAIL_MS - 1).milliseconds)
        assertEquals(0, player.stopCount)
        advanceTimeBy(2.milliseconds)
        assertEquals(1, player.stopCount)
        hear(quiet(HoldRules().letGoMs + 300.0))
        assertEquals("stopped once", 1, player.stopCount)
    }

    @Test
    fun `it stops by itself if that click never comes`() = runTest(dispatcher) {
        val vm = holding()
        fly(vm)
        hear(quiet(800.0))
        assertEquals(0, player.stopCount)
        hear(quiet(HoldRules().letGoMs))
        assertEquals(1, player.stopCount)
    }

    @Test
    fun `a tick that cannot start is not asked for again`() = runTest(dispatcher) {
        player.refuseStart = true
        val vm = holding()
        fly(vm)
        assertEquals(1, player.attempts)
    }

    /**
     * The engine ends a running session before it asks the phone for the sound (`AudioTrackMetronomePlayer.start`), so a
     * tick the phone refuses still ends the tab's drum. The fake refused first and left the drum on (the review of 2026-12-22).
     */
    @Test
    fun `a drum left clicking ends at her first note though her tick cannot start`() = runTest(dispatcher) {
        player.start(MetronomeConfig(100), MetronomePlayer.Owner.METRONOME)
        player.refuseStart = true
        val vm = holding()
        hear(tone(vm.balloon.midi, 600.0))
        assertEquals(HoldPhase.GROWING, vm.balloon.phase)
        assertNull("the drum clicks on under her note", player.playback.value)
        assertFalse(player.playing)
    }

    @Test
    fun `a drum left clicking ends at her first note`() = runTest(dispatcher) {
        player.start(MetronomeConfig(100), MetronomePlayer.Owner.METRONOME)
        val vm = holding()
        hear(tone(vm.balloon.midi, 600.0))
        assertEquals(MetronomePlayer.Owner.RUN, player.started.last().owner)
        assertEquals(MetronomePlayer.Owner.RUN, player.playback.value?.owner)
    }

    @Test
    fun `a balloon filled is saved on its note at once`() = runTest(dispatcher) {
        val vm = holding()
        val note = vm.balloon.midi
        fly(vm)
        assertTrue(note in settings.holdFlown)
    }

    @Test
    fun `every balloon asks a full bar, after a drop too`() = runTest(dispatcher) {
        val vm = holding()
        assertEquals(4, vm.balloon.beats)
        drop(vm)
        assertEquals(4, vm.balloon.beats)
    }

    @Test
    fun `a new round starts with other notes`() = runTest(dispatcher) {
        val vm = holding()
        fly(vm)
        val flown = vm.balloon.midi
        vm.resetRound()
        assertEquals(4, vm.balloon.beats)
        assertTrue(vm.balloon.flights.isEmpty())
        assertNotEquals(flown, vm.balloon.midi)
    }

    @Test
    fun `switching a note in the picker starts a fresh hold round`() = runTest(dispatcher) {
        val vm = holding()
        fly(vm)
        vm.togglePracticeNote(72)
        assertTrue(vm.balloon.flights.isEmpty())
        assertTrue(vm.balloon.midi in vm.state.value.practiceNotes)
        assertEquals(HoldPhase.WAITING, vm.balloon.phase)
    }

    @Test
    fun `a failing microphone says so and stops`() = runTest(dispatcher) {
        engine.flowOverride = flow { throw SecurityException("no microphone") }
        val vm = viewModel()
        vm.openGame(NotesGame.HOLD)
        vm.onHoldPermission(true)
        vm.onHoldOnScreen(true)
        runCurrent()
        assertTrue(vm.hold.value.micFailed)
        assertFalse(vm.hold.value.listening)
        assertEquals(1, logger.events("notes.hold_error").size)
        assertEquals("error", logger.events("notes.hold").last()["reason"])
    }

    @Test
    fun `a balloon and a round are logged`() = runTest(dispatcher) {
        val vm = holding()
        drop(vm)
        val dropped = logger.events("notes.balloon").single()
        assertEquals("short", dropped["end"])
        assertEquals("a full bar", 4, dropped["beats"])
        assertEquals(false, dropped["retry"])
        assertEquals(LogTags.NOTES, dropped.tag)
        hear(quiet(600.0))
        repeat(5) { flyAndWait(vm) }
        val balloons = logger.events("notes.balloon")
        assertEquals(6, balloons.size)
        assertEquals(listOf("flown"), balloons.drop(1).map { it["end"] }.distinct())
        assertEquals(true, balloons[1]["retry"])
        val round = logger.events("notes.hold_round").single()
        assertEquals(4, round["score"])
        assertTrue(vm.balloon.roundOver)
        assertFalse("the microphone closes on the summary", vm.hold.value.listening)
        assertEquals("summary", logger.events("notes.hold").last()["reason"])
    }

    @Test
    fun `find and hear never open the microphone`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onHoldPermission(true)
        vm.onHoldOnScreen(true) // even told a balloon is on screen, which no screen says of these games
        answerRight(vm)
        vm.openGame(NotesGame.HEAR)
        vm.onPhraseShown()
        advanceUntilIdle()
        vm.startHolding()
        runCurrent()
        assertEquals(0, engine.subscriptions)
    }

    @Test
    fun `hold adds nothing to the sticker book`() = runTest(dispatcher) {
        val vm = holding()
        val book = vm.state.value.progress
        repeat(5) { flyAndWait(vm) }
        assertEquals(NoteProgress.EMPTY, settings.noteProgress)
        assertEquals(book, vm.state.value.progress)
    }

    @Test
    fun `a permission taken away closes the microphone and shows the card again`() = runTest(dispatcher) {
        val vm = holding()
        vm.onHoldPermission(false)
        runCurrent()
        assertFalse(vm.hold.value.listening)
        assertFalse(vm.mic.value.granted)
    }

    @Test
    fun `a round that is over does not open the microphone again`() = runTest(dispatcher) {
        val vm = holding()
        repeat(5) { flyAndWait(vm) }
        vm.startHolding()
        runCurrent()
        assertEquals(1, engine.subscriptions)
    }

    // ---- Hold's rounds recorded (debug builds, 2026-11-28) ----

    @Test
    fun `a round is recorded from its first listening to its end`() = runTest(dispatcher) {
        val vm = holding()
        val started = recorder.started.single()
        assertEquals(vm.state.value.practiceNotes, started.round)
        vm.stopListening()
        vm.startHolding()
        runCurrent()
        assertEquals("one round, one recording: opening again goes on with it", 1, recorder.started.size)
        repeat(5) { flyAndWait(vm) }
        assertTrue(recorder.frames.isNotEmpty())
        assertEquals(vm.balloon, recorder.frames.last())
        assertTrue(recorder.ended.single().roundOver)
    }

    @Test
    fun `a round thrown away is ended`() = runTest(dispatcher) {
        val vm = holding()
        hear(tone(vm.balloon.midi, 600.0))
        vm.resetRound()
        assertEquals(1, recorder.ended.size)
        assertEquals(HoldPhase.GROWING, recorder.ended.single().phase)
        vm.resetRound()
        assertEquals("a round never listened to is not recorded", 1, recorder.ended.size)
    }

    @Test
    fun `a recorded round replays its notes from its seed`() = runTest(dispatcher) {
        val vm = holding()
        val first = vm.balloon.midi
        val started = recorder.started.single()
        val again = hr.bertlab.fluteassistant.domain.notes.HoldGame(started.round, emptySet(), Random(checkNotNull(started.seed)), previous = started.previous)
        assertEquals(first, again.state.midi)
    }

    // ---- Fixes of the final review (2026-11-28) ----

    @Test
    fun `a round left for another game is ended`() = runTest(dispatcher) {
        val vm = holding()
        hear(tone(vm.balloon.midi, 600.0))
        vm.openGame(NotesGame.FIND)
        assertEquals(1, recorder.ended.size)
    }

    @Test
    fun `leaving the tab with hold not allowed shows the grid on the next visit`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.openGame(NotesGame.HOLD)
        vm.onHoldPermissionAnswer(granted = false, canAskAgain = true)
        vm.leaveTab()
        assertFalse(vm.state.value.gameOpen)
        assertNotEquals(NotesGame.HOLD, vm.state.value.game)
    }

    @Test
    fun `again on hold's summary stays on hold`() = runTest(dispatcher) {
        val vm = holding()
        repeat(5) { flyAndWait(vm) }
        vm.resetRound()
        assertEquals(NotesGame.HOLD, vm.state.value.game)
        assertTrue(vm.balloon.flights.isEmpty())
    }

    @Test
    fun `a microphone that fails at once is closed`() = runTest {
        Dispatchers.setMain(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler))
        engine.flowOverride = flow { throw SecurityException("no microphone") }
        val vm = viewModel()
        vm.openGame(NotesGame.HOLD)
        vm.onHoldPermission(true)
        vm.onHoldOnScreen(true)
        assertTrue(vm.hold.value.micFailed)
        assertFalse(vm.hold.value.listening)
    }

    // ---- The scales game (2026-12-03): the microphone as Hold's, the turns, the saving and the log ----

    /** G major from G4 over one octave, a fresh install's scale: G A B C D E F♯ G F♯ E D C B A G. */
    private val gMajor = ScaleNotes.of(G_MAJOR)

    /** The scales tile, the picture of [item]'s kind and its sticker, tapped in turn: its round is up. */
    private fun NotesViewModel.play(item: ScaleItem = gScale) {
        openGame(NotesGame.SCALES)
        openScalePage(item.kind)
        playScale(item)
    }

    /** A view model on a round of [item], the microphone allowed and its staff on screen: listening. */
    private fun TestScope.scaling(item: ScaleItem = gScale): NotesViewModel = viewModel(1).apply {
        onHoldPermission(true)
        play(item)
        onScaleOnScreen(true)
        runCurrent()
    }

    private val NotesViewModel.scaleRound: ScaleState get() = scales.value.round

    /** The line [event] makes in the log, as `LogLine` writes it (null as `none`, text with a space quoted). */
    private fun line(event: FakeLogger.Event): String = LogLine.format(event.event, *event.fields.toList().toTypedArray())

    /** G major's scale, a fresh install's, and its arpeggio: a thing each, with stickers of their own. */
    private val gScale = KeyScale(ScaleKey.G_MAJOR)
    private val gArpeggio = KeyArpeggio(ScaleKey.G_MAJOR)

    @Test
    fun `the scales tile opens the four pictures and starts nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onHoldPermission(true)
        vm.openGame(NotesGame.SCALES)
        vm.onScaleOnScreen(true)
        runCurrent()
        assertEquals(NotesGame.SCALES, vm.state.value.game)
        assertTrue(vm.state.value.gameOpen)
        assertFalse(vm.scales.value.playing)
        assertNull(vm.scales.value.page)
        assertEquals("no microphone", 0, engine.subscriptions)
        val game = logger.events("notes.game").single()
        assertEquals("scales", game["game"])
        assertEquals('i', game.level)
        assertTrue("no round", logger.events("notes.scale").isEmpty())

        vm.openScalePage(ScaleKind.ARPEGGIO)
        runCurrent()
        assertEquals(ScaleKind.ARPEGGIO, vm.scales.value.page)
        assertFalse(vm.scales.value.playing)
        assertEquals(0, engine.subscriptions)
        assertEquals("the stickers are not logged", listOf("notes.game"), logger.events.map { it.event })
    }

    @Test
    fun `a tapped sticker starts its round`() {
        val vm = viewModel()
        vm.play(gScale)
        val scale = Scale(G4, Mode.MAJOR, Span.OCTAVE, Shape.SCALE)
        assertTrue(vm.scales.value.playing)
        assertEquals("the way back is to its kind's stickers", ScaleKind.SCALE, vm.scales.value.page)
        assertEquals(scale, vm.scales.value.turn.scale)
        assertEquals(gScale, vm.scales.value.turn.item)
        assertEquals(ScaleNotes.of(scale), vm.scaleRound.notes)
        assertTrue(vm.scaleRound.played.isEmpty())
        assertFalse(vm.scales.value.summaryUp)

        val round = logger.events("notes.scale").single()
        assertEquals('d', round.level)
        assertEquals(LogTags.NOTES, round.tag)
        assertEquals("notes.scale key=G_MAJOR mode=MAJOR shape=SCALE span=OCTAVE notes=\"67 69 71 72 74 76 78 79 78 76 74 72 71 69 67\"", line(round))
        val order = logger.events.map { it.event }.filter { it == "notes.game" || it == "notes.scale" }
        assertEquals("the tile, then the round of the sticker", listOf("notes.game", "notes.scale"), order)
    }

    /** Two fingers on two stickers, or a second tap let go as the round came: the first one's round stands. */
    @Test
    fun `a second sticker does nothing while a round is up`() {
        val vm = viewModel()
        vm.play(gScale)
        vm.playScale(KeyScale(ScaleKey.D_MAJOR))
        vm.openScalePage(ScaleKind.SEVENTH)
        assertEquals(gScale, vm.scales.value.turn.item)
        assertEquals(ScaleKind.SCALE, vm.scales.value.page)
        assertEquals(1, logger.events("notes.scale").size)
    }

    @Test
    fun `back goes one step at a time and closes the microphone`() = runTest(dispatcher) {
        val vm = scaling(gArpeggio)
        hear(tongued(ScaleNotes.of(gArpeggio.scale(Span.OCTAVE)).take(2)))
        assertTrue(vm.scales.value.listening)
        val before = logger.events.size

        vm.scaleBack("back_key")
        runCurrent()
        assertFalse(vm.scales.value.playing)
        assertEquals(ScaleKind.ARPEGGIO, vm.scales.value.page)
        assertFalse("the microphone is closed", vm.scales.value.listening)
        assertEquals("the recording ended as it stood", 2, scaleRecorder.ended.single().played.size)
        val list = logger.events.drop(before).single()
        assertEquals('d', list.level)
        assertEquals("notes.scale_list kind=arpeggio via=back_key", line(list))
        vm.startScaleListening()
        runCurrent()
        assertFalse("and nothing opens it on the stickers", vm.scales.value.listening)

        vm.scaleBack("back_button")
        assertNull(vm.scales.value.page)
        assertTrue(vm.state.value.gameOpen)
        assertEquals("from the stickers nothing is logged", before + 1, logger.events.size)

        vm.scaleBack("back_button")
        assertFalse(vm.state.value.gameOpen)
        assertEquals("back_button", logger.events("notes.grid").single()["via"])
    }

    @Test
    fun `the tile opens the four pictures again after the tab was left in a round`() {
        val vm = viewModel()
        vm.play(gArpeggio)
        vm.leaveTab()
        vm.openGame(NotesGame.SCALES)
        assertFalse(vm.scales.value.playing)
        assertNull(vm.scales.value.page)
    }

    /** The green second after the last note: the fifth is saved with the last note, and the summary that was waiting never comes up. */
    @Test
    fun `back in the green second keeps the sticker's fill and brings no summary up`() = runTest(dispatcher) {
        val vm = scaling()
        hear(tongued(gMajor))
        assertTrue(vm.scaleRound.roundOver)
        vm.scaleBack("back_button")
        advanceTimeBy((2 * NotesViewModel.FEEDBACK_MS).milliseconds)
        assertFalse(vm.scales.value.summaryUp)
        assertFalse(vm.scales.value.playing)
        assertEquals(1, vm.scales.value.progress.fifthsOf(gScale))
        assertEquals(1, settings.scaleProgress.fifthsOf(gScale))
        assertEquals("ended once", 1, scaleRecorder.ended.size)
    }

    @Test
    fun `a chip chooses the minor's form, saves it and starts nothing`() {
        val eMinor = KeyScale(ScaleKey.E_MINOR)
        val vm = viewModel()
        vm.openGame(NotesGame.SCALES)
        vm.openScalePage(ScaleKind.SCALE)
        val lines = logger.events.size
        vm.chooseScaleForm(Mode.HARMONIC_MINOR)
        assertEquals(Mode.HARMONIC_MINOR, vm.scales.value.choice.form)
        assertEquals(Mode.HARMONIC_MINOR, settings.scaleChoice.form)
        assertFalse(vm.scales.value.playing)
        assertEquals("nothing is logged", lines, logger.events.size)
        vm.playScale(eMinor)
        assertEquals(eMinor.scale(Span.OCTAVE, Mode.HARMONIC_MINOR), vm.scales.value.turn.scale)
    }

    @Test
    fun `nothing is drawn or logged for the scales game until its tile opens it`() {
        val vm = viewModel()
        vm.openGame(NotesGame.FIND)
        vm.openGame(NotesGame.HOLD)
        assertTrue(logger.events("notes.scale").isEmpty())
        assertEquals("the stored choice is what the game shows", ScaleChoice.DEFAULT, vm.scales.value.choice)
        assertEquals(gScale, vm.scales.value.turn.item)
    }

    @Test
    fun `the microphone opens only while the scales staff is on screen`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.play()
        vm.onScaleOnScreen(true) // without the permission
        vm.startScaleListening()
        runCurrent()
        assertEquals("never without the permission", 0, engine.subscriptions)
        assertFalse(vm.scales.value.listening)

        vm.onScaleOnScreen(false)
        vm.onHoldPermission(true)
        vm.startScaleListening() // allowed, but the staff is not on screen (the summary)
        runCurrent()
        assertEquals("not while the staff is off screen", 0, engine.subscriptions)

        vm.onScaleOnScreen(true)
        runCurrent()
        assertEquals(1, engine.subscriptions)
        assertTrue(vm.scales.value.listening)
        vm.onScaleOnScreen(true)
        vm.startScaleListening() // the screen's own effect asks too: still one microphone
        runCurrent()
        assertEquals(1, engine.subscriptions)

        vm.stopListening() // the app went away
        runCurrent()
        assertFalse(vm.scales.value.listening)
        vm.startScaleListening() // and came back, the staff still on screen
        runCurrent()
        assertEquals(2, engine.subscriptions)
        assertTrue(vm.scales.value.listening)

        val closers = listOf<Pair<String, (NotesViewModel) -> Unit>>(
            "the staff off screen" to { it.onScaleOnScreen(false) },
            "the way back" to { it.scaleBack("back_key") },
            "the tab left" to { it.leaveTab() },
            "the screen gone" to { it.stopSound() },
        )
        for ((how, close) in closers) {
            val open = scaling()
            assertTrue(how, open.scales.value.listening)
            close(open)
            runCurrent()
            assertFalse("$how closes it", open.scales.value.listening)
            val opened = engine.subscriptions
            open.startScaleListening()
            runCurrent()
            // The screen gone and back, its staff still on screen, opens it again; the others leave nothing to open it for.
            if (how != "the screen gone") assertEquals("$how: it stays closed", opened, engine.subscriptions)
        }
        assertEquals(
            "its opening and closing are not logged",
            setOf("notes.game", "notes.scale", "notes.scale_list"),
            logger.events.map { it.event }.toSet(),
        )
    }

    @Test
    fun `no other game opens the scales microphone`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onHoldPermission(true)
        for (game in listOf(NotesGame.FIND, NotesGame.HEAR, NotesGame.HOLD)) {
            vm.openGame(game)
            vm.onScaleOnScreen(true)
            vm.startScaleListening()
            runCurrent()
            assertFalse("$game", vm.scales.value.listening)
        }
        assertEquals(0, engine.subscriptions)
        assertTrue(logger.events("notes.scale").isEmpty())
    }

    @Test
    fun `opening the scales game closes hold's microphone`() = runTest(dispatcher) {
        val vm = holding()
        assertTrue(vm.hold.value.listening)
        vm.openGame(NotesGame.SCALES)
        runCurrent()
        assertFalse(vm.hold.value.listening)
    }

    @Test
    fun `a sticker plays in the stored form and range`() {
        val eMinor = KeyScale(ScaleKey.E_MINOR)
        settings.scaleChoice = ScaleChoice(Mode.HARMONIC_MINOR, mapOf(eMinor to Span.TWELFTH))
        val vm = viewModel()
        vm.play(eMinor)
        assertEquals(eMinor, vm.scales.value.turn.item)
        assertEquals(Mode.HARMONIC_MINOR, vm.scales.value.turn.scale.mode)
        assertEquals(Span.TWELFTH, vm.scales.value.turn.scale.span)
    }

    @Test
    fun `a round of a chromatic scale is logged by its stored name and its shape`() {
        viewModel().play(ChromaticScale.FROM_G)
        val notes = ScaleNotes.of(ChromaticScale.FROM_G.scale(Span.OCTAVE)).joinToString(" ") { it.midi.toString() }
        assertEquals("67 68 69 70 71 72 73 74 75 76 77 78 79 78 77 76 75 74 73 72 71 70 69 68 67", notes)
        assertEquals(
            "notes.scale key=FROM_G mode=MAJOR shape=CHROMATIC span=OCTAVE notes=\"$notes\"",
            line(logger.events("notes.scale").single()),
        )
    }

    @Test
    fun `a round of a seventh is logged by its stored name, its shape and its range`() {
        val dominant = SeventhChord.DOMINANT_IN_G
        settings.scaleChoice = ScaleChoice(Mode.NATURAL_MINOR, mapOf(dominant to Span.TWO_OCTAVES))
        val vm = viewModel()
        vm.play(dominant)
        val drawn = logger.events("notes.scale").single()
        assertEquals("DOMINANT_IN_G", drawn["key"])
        assertEquals("DOMINANT_SEVENTH", drawn["shape"])
        assertEquals("TWO_OCTAVES", drawn["span"])
        assertEquals(62, vm.scaleRound.notes.first().midi)
    }

    @Test
    fun `each credited note is logged`() = runTest(dispatcher) {
        scaling()
        hear(tongued(listOf(G4)))
        val first = logger.events("notes.scale_note").single()
        assertEquals('d', first.level)
        assertEquals(LogTags.NOTES, first.tag)
        assertEquals("notes.scale_note index=0 wanted=67 heard=67 mark=first", line(first))

        // A4 the phone did not hear: B4 held past the window takes it as played, and one frame credits two notes.
        hear(tone(71, 400.0))
        val (unheard, next) = logger.events("notes.scale_note").drop(1)
        assertEquals("notes.scale_note index=1 wanted=69 heard=none mark=second", line(unheard))
        assertTrue("heard is there, and empty", "heard" in unheard.fields && unheard["heard"] == null)
        assertEquals("notes.scale_note index=2 wanted=71 heard=71 mark=first", line(next))
        assertEquals(3, logger.events("notes.scale_note").size)
    }

    @Test
    fun `a shown note is logged as shown`() = runTest(dispatcher) {
        val vm = scaling()
        hear(tongued(listOf(G4)) + tone(76, 400.0) + quiet(200.0) + tone(76, 400.0) + quiet(200.0) + tone(69, 300.0))
        assertEquals(ScaleMark.SHOWN, vm.scaleRound.played[1].mark)
        assertEquals("notes.scale_note index=1 wanted=69 heard=69 mark=shown", line(logger.events("notes.scale_note")[1]))
    }

    @Test
    fun `the round's end saves the sticker, logs the round and comes to the summary a green second later`() = runTest(dispatcher) {
        val vm = scaling()
        hear(tongued(gMajor))
        assertTrue(vm.scaleRound.roundOver)
        assertEquals(1, settings.scaleProgress.fifthsOf(gScale))
        assertEquals("the arpeggio's sticker is its own", 0, settings.scaleProgress.fifthsOf(gArpeggio))
        assertEquals(settings.scaleProgress, vm.scales.value.progress)
        assertEquals("where the round began", ScaleProgress.EMPTY, vm.scales.value.startProgress)
        val round = logger.events("notes.scale_round").single()
        assertEquals('i', round.level)
        assertEquals(LogTags.NOTES, round.tag)
        assertEquals("notes.scale_round first=15 shown=0 notes=15", line(round))
        assertEquals(15, logger.events("notes.scale_note").size)
        assertFalse("the microphone closes", vm.scales.value.listening)
        assertFalse("That's it! stands a green second first", vm.scales.value.summaryUp)

        advanceTimeBy((NotesViewModel.FEEDBACK_MS - 1L).milliseconds)
        assertFalse(vm.scales.value.summaryUp)
        advanceTimeBy(2.milliseconds)
        assertTrue(vm.scales.value.summaryUp)

        vm.startScaleListening() // the summary is up; a round that is over never opens the microphone again
        vm.onScaleOnScreen(true)
        runCurrent()
        assertEquals(1, engine.subscriptions)
    }

    @Test
    fun `a round with a shown note takes a fifth back`() = runTest(dispatcher) {
        settings.scaleProgress = ScaleProgress(mapOf(gScale to 3))
        val vm = scaling()
        assertEquals(ScaleProgress(mapOf(gScale to 3)), vm.scales.value.startProgress)
        hear(tongued(listOf(G4)) + tone(76, 400.0) + quiet(200.0) + tone(76, 400.0) + quiet(200.0) + tongued(gMajor.drop(1)))
        assertTrue(vm.scaleRound.roundOver)
        assertTrue(vm.scaleRound.anyShown)
        assertEquals(2, settings.scaleProgress.fifthsOf(gScale))
        assertEquals("notes.scale_round first=14 shown=1 notes=15", line(logger.events("notes.scale_round").single()))
        assertEquals("the start is kept for the summary's sticker", 3, vm.scales.value.startProgress.fifthsOf(gScale))
    }

    @Test
    fun `a note the phone did not hear blocks the fifth and takes nothing back`() = runTest(dispatcher) {
        settings.scaleProgress = ScaleProgress(mapOf(gScale to 2))
        val vm = scaling()
        hear(tongued(listOf(G4)) + tone(71, 400.0) + quiet(100.0) + tongued(gMajor.drop(3)))
        assertTrue(vm.scaleRound.roundOver)
        assertEquals(PlayedNote(gMajor[1], null, ScaleMark.SECOND), vm.scaleRound.played[1])
        assertEquals("the user's ruling of 2026-12-03: no fifth more, none back", 2, settings.scaleProgress.fifthsOf(gScale))
        assertEquals(2, vm.scales.value.progress.fifthsOf(gScale))
        assertEquals("notes.scale_round first=14 shown=0 notes=15", line(logger.events("notes.scale_round").single()))
    }

    @Test
    fun `a learned key stays learned`() = runTest(dispatcher) {
        settings.scaleProgress = ScaleProgress(mapOf(gScale to ScaleProgress.LEARNED_AT))
        val vm = scaling()
        hear(tongued(listOf(G4)) + tone(76, 400.0) + quiet(200.0) + tone(76, 400.0) + quiet(200.0) + tongued(gMajor.drop(1)))
        assertTrue(vm.scaleRound.anyShown)
        assertEquals(ScaleProgress.LEARNED_AT, settings.scaleProgress.fifthsOf(gScale))
    }

    @Test
    fun `a finished arpeggio round fills the arpeggio's sticker and leaves the scale's`() = runTest(dispatcher) {
        settings.scaleProgress = ScaleProgress(mapOf(gScale to 2, gArpeggio to 1))
        val vm = scaling(gArpeggio)
        assertEquals(gArpeggio, vm.scales.value.turn.item)
        hear(tongued(ScaleNotes.of(gArpeggio.scale(Span.OCTAVE))))
        assertTrue(vm.scaleRound.roundOver)
        assertEquals(2, settings.scaleProgress.fifthsOf(gArpeggio))
        assertEquals("the scale's sticker is not the arpeggio's", 2, settings.scaleProgress.fifthsOf(gScale))
        assertEquals(settings.scaleProgress, vm.scales.value.progress)
    }

    @Test
    fun `again plays the same thing in the same form and range`() = runTest(dispatcher) {
        val eMinor = KeyScale(ScaleKey.E_MINOR)
        settings.scaleChoice = ScaleChoice(Mode.MELODIC_MINOR, mapOf(eMinor to Span.TWELFTH))
        val vm = scaling(eMinor)
        val turn = vm.scales.value.turn
        repeat(5) {
            vm.resetRound()
            assertEquals(turn, vm.scales.value.turn)
            assertTrue(vm.scales.value.playing)
            assertTrue(vm.scaleRound.played.isEmpty())
        }
    }

    @Test
    fun `again on a single scale plays it again, a fresh round`() = runTest(dispatcher) {
        val vm = scaling()
        hear(tongued(gMajor))
        vm.resetRound()
        assertEquals(G_MAJOR, vm.scales.value.turn.scale)
        assertTrue(vm.scaleRound.played.isEmpty())
        assertFalse(vm.scaleRound.roundOver)
        assertFalse(vm.scales.value.summaryUp)
        assertEquals(settings.scaleProgress, vm.scales.value.startProgress)
    }

    /** Two fingers, the ⬅️ and Again in one frame: the way back stands, and Again finds no round to play again. */
    @Test
    fun `again after the way back stays on the stickers`() = runTest(dispatcher) {
        val vm = scaling()
        hear(tongued(gMajor))
        vm.scaleBack("back_key")
        val rounds = logger.events("notes.scale").size
        vm.resetRound()
        assertEquals(ScaleKind.SCALE, vm.scales.value.page)
        assertFalse(vm.scales.value.playing)
        assertEquals("no round", rounds, logger.events("notes.scale").size)
    }

    /** Two fingers again, a sticker and a chip in one frame: the form is as the round has it. And the notes' picker is no part of this game. */
    @Test
    fun `a chip or a practice note does nothing while a round is up`() {
        val vm = viewModel()
        vm.play(KeyScale(ScaleKey.E_MINOR))
        vm.chooseScaleForm(Mode.MELODIC_MINOR)
        assertEquals(Mode.NATURAL_MINOR, vm.scales.value.choice.form)
        val notes = vm.state.value.practiceNotes
        vm.togglePracticeNote(notes.first())
        assertEquals(notes, vm.state.value.practiceNotes)
        assertTrue(vm.scales.value.playing)
    }

    @Test
    fun `again inside the green second never brings the summary up over the new round`() = runTest(dispatcher) {
        val vm = scaling()
        hear(tongued(gMajor))
        advanceTimeBy((NotesViewModel.FEEDBACK_MS / 2L).milliseconds)
        vm.resetRound()
        advanceTimeBy(NotesViewModel.FEEDBACK_MS.milliseconds)
        assertFalse(vm.scales.value.summaryUp)
        assertFalse(vm.scaleRound.roundOver)
    }

    @Test
    fun `a scales round adds nothing to the notes' sticker book`() = runTest(dispatcher) {
        settings.noteProgress = NoteProgress(mapOf(67 to 2))
        val vm = scaling()
        val book = vm.state.value.progress
        hear(tongued(gMajor))
        assertTrue(vm.scaleRound.roundOver)
        assertEquals(NoteProgress(mapOf(67 to 2)), settings.noteProgress)
        assertEquals(book, vm.state.value.progress)
    }

    @Test
    fun `a scales round is recorded from its first listening to its end`() = runTest(dispatcher) {
        val vm = scaling()
        val started = scaleRecorder.started.single()
        assertEquals(vm.scales.value.turn.scale, started.round)
        assertEquals(ScaleRules(), started.rules)
        assertNull("nothing is drawn, so there is no seed", started.seed)
        assertNull(started.previous)

        vm.stopListening()
        vm.startScaleListening()
        runCurrent()
        assertEquals("one round, one recording: opening again goes on with it", 1, scaleRecorder.started.size)
        hear(tongued(ScaleNotes.of(started.round)))
        assertTrue(scaleRecorder.frames.isNotEmpty())
        assertEquals(vm.scaleRound, scaleRecorder.frames.last())
        assertTrue(scaleRecorder.ended.single().roundOver)

        vm.resetRound()
        vm.startScaleListening()
        runCurrent()
        assertEquals(2, scaleRecorder.started.size)
        assertEquals("Again's round is the same scale", started.round, scaleRecorder.started.last().round)
    }

    @Test
    fun `a scales round thrown away is ended, one never listened to is not recorded`() = runTest(dispatcher) {
        val vm = scaling()
        hear(tongued(gMajor.take(2)))
        vm.resetRound()
        assertEquals(1, scaleRecorder.ended.size)
        assertEquals(2, scaleRecorder.ended.single().played.size)
        vm.resetRound()
        assertEquals("a round never listened to is not recorded", 1, scaleRecorder.ended.size)
        vm.onScaleOnScreen(true)
        runCurrent()
        vm.closeGame("back_key")
        assertEquals(2, scaleRecorder.ended.size)
        assertEquals(2, scaleRecorder.started.size)
    }

    @Test
    fun `the scales game hears with a tracker of its own`() = runTest(dispatcher) {
        // D major slurred 40 cents flat through the real detector: with Hold's tracker (a five-frame median) it stalled at
        // the seventh of fifteen notes (ScalePathTest); with the scales game's own (three) every note is a first try.
        val vm = scaling(KeyScale(ScaleKey.D_MAJOR))
        val notes = vm.scaleRound.notes
        assertEquals(62, notes.first().midi)
        val samples = FluteSound.render(FluteSound.line(notes.map { it.midi to 350 }, cents = -40.0))
        hear(ListenPath.frames(samples, FluteSound.RATE).frames)
        val round = vm.scaleRound
        assertEquals(round.played.toString(), notes, round.played.map { it.pitch })
        assertTrue(round.played.toString(), round.played.all { it.mark == ScaleMark.FIRST })
        assertEquals(0, round.missCount)
        assertTrue(round.roundOver)

        val rules = scaleRecorder.started.single().trackerRules
        assertEquals(ScaleGame.TRACKER_RULES, rules)
        assertNotEquals("not Hold's tracker", NoteOnsetTracker.Rules(), rules)
    }

    @Test
    fun `a fresh round forgets the note still sounding`() = runTest(dispatcher) {
        val vm = scaling()
        // The round ends on G4, held: the tracker still hears it sounding when the microphone closes.
        hear(tongued(gMajor.dropLast(1)) + tone(67, 300.0))
        assertTrue(vm.scaleRound.roundOver)
        assertEquals(67, vm.scaleRound.sounding)
        vm.resetRound() // Again
        vm.startScaleListening()
        runCurrent()
        // Her G4 straight on, with no silence the tracker heard: a new start for a tracker reset with the round, so it is the
        // tonic. A tracker that kept the old G4 sounding would credit nothing until she stopped and began it again.
        hear(tone(67, 400.0))
        assertEquals(listOf(PlayedNote(G4, 67, ScaleMark.FIRST)), vm.scaleRound.played)
    }

    @Test
    fun `a failing microphone says so`() = runTest(dispatcher) {
        engine.flowOverride = flow { throw SecurityException("no microphone") }
        val vm = scaling()
        assertTrue(vm.scales.value.micFailed)
        assertFalse(vm.scales.value.listening)
        val error = logger.events("notes.scale_error").single()
        assertEquals('w', error.level)
        assertEquals(LogTags.NOTES, error.tag)
        assertEquals("no microphone", error["message"])
        assertTrue(error.error is SecurityException)

        engine.flowOverride = null
        vm.startScaleListening() // tried again: it opens, and the failure is forgotten
        runCurrent()
        assertTrue(vm.scales.value.listening)
        assertFalse(vm.scales.value.micFailed)
    }

    @Test
    fun `a scales microphone that fails at once is closed`() = runTest {
        Dispatchers.setMain(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler))
        engine.flowOverride = flow { throw SecurityException("no microphone") }
        val vm = viewModel()
        vm.play()
        vm.onHoldPermission(true)
        vm.onScaleOnScreen(true)
        assertTrue(vm.scales.value.micFailed)
        assertFalse(vm.scales.value.listening)
        engine.flowOverride = null
        vm.startScaleListening()
        assertTrue("a failed job is not taken for an open one", vm.scales.value.listening)
    }

    @Test
    fun `the phone stays awake only while a note sounds`() = runTest(dispatcher) {
        val vm = scaling()
        assertTrue(vm.scales.value.listening)
        assertFalse("listening in silence", vm.scales.value.isBusy)
        hear(quiet(300.0))
        assertFalse(vm.scales.value.isBusy)
        hear(tone(67, 300.0))
        assertTrue("a tone sounds", vm.scales.value.isBusy)
        hear(quiet(300.0))
        assertFalse(vm.scales.value.isBusy)

        // After the last note the round's sounding stays where its last frame left it: the wake lock asks the round too.
        hear(tongued(gMajor.drop(1).dropLast(1)) + tone(67, 300.0))
        assertTrue(vm.scaleRound.roundOver)
        assertEquals(67, vm.scaleRound.sounding)
        assertFalse(vm.scales.value.isBusy)
        assertFalse("a round that is over keeps no phone awake, listening or not", vm.scales.value.copy(listening = true).isBusy)
    }

    @Test
    fun `the permission is one word for both games`() = runTest(dispatcher) {
        val vm = viewModel()
        assertFalse(vm.mic.value.granted)
        vm.onHoldPermission(true)
        assertTrue(vm.mic.value.granted)
        vm.onHoldPermissionAnswer(granted = false, canAskAgain = false)
        assertTrue(vm.mic.value.blocked)
        assertFalse(vm.mic.value.granted)
        vm.onHoldPermission(true)
        assertFalse("allowed in Settings, it is no longer blocked", vm.mic.value.blocked)
        assertTrue(vm.mic.value.granted)
        vm.onHoldPermissionAnswer(granted = true, canAskAgain = true)
        assertTrue(vm.mic.value.granted)

        val open = scaling()
        open.onHoldPermission(false) // taken away in Settings
        runCurrent()
        assertFalse(open.scales.value.listening)
        assertFalse(open.mic.value.granted)
    }

    // ---- Fix round 1 of the scales game's review (2026-12-03) ----

    @Test
    fun `the way back inside the green second leaves no summary waiting`() = runTest(dispatcher) {
        val leaves = listOf<Pair<String, (NotesViewModel) -> Unit>>(
            "the way back" to { it.closeGame("back_key") },
            "the tab left" to { it.leaveTab() },
        )
        for ((how, leave) in leaves) {
            val vm = scaling()
            hear(tongued(gMajor))
            assertTrue(how, vm.scaleRound.roundOver)
            advanceTimeBy((NotesViewModel.FEEDBACK_MS / 2L).milliseconds)
            leave(vm)
            advanceTimeBy(NotesViewModel.FEEDBACK_MS.milliseconds)
            assertFalse("$how: the summary came up on the grid", vm.scales.value.summaryUp)
        }
    }

    /**
     * The scales staff runs a whole scale, with no one note on screen, so the game opened after it avoids nothing: not the
     * hidden Find round the tab keeps under it. Hold's recording names no note before, and over the seeds Find opens on that
     * hidden note too. The phrase counter still goes on.
     */
    @Test
    fun `after the scales game the next round avoids nothing`() = runTest(dispatcher) {
        for ((how, leave) in ways) {
            val vm = askingOnly(60, 62)
            vm.openGame(NotesGame.SCALES)
            leave(vm)
            vm.openGame(NotesGame.HOLD)
            vm.onHoldPermission(true)
            vm.onHoldOnScreen(true)
            runCurrent()
            assertNull("$how: Hold's round avoided ${recorder.started.last().previous}", recorder.started.last().previous)
        }
        for ((how, leave) in ways) {
            var met = false
            for (seed in 1..20) {
                val vm = askingOnly(60, 62, seed = seed)
                vm.openGame(NotesGame.SCALES)
                val hidden = vm.current
                leave(vm)
                vm.openGame(NotesGame.FIND)
                if (vm.current == hidden) met = true
            }
            assertTrue("$how: Find never opened on the scales game's hidden note: it was avoided", met)
        }
        for ((how, leave) in ways) {
            val vm = askingOnly(60, 62)
            vm.openGame(NotesGame.HEAR)
            val heard = vm.state.value.phraseId
            leave(vm)
            vm.openGame(NotesGame.SCALES)
            leave(vm)
            vm.openGame(NotesGame.HEAR)
            assertEquals("$how: the phrase counter goes on across the scales game", heard + 1, vm.state.value.phraseId)
        }
    }

    @Test
    fun `not now on the scales game's card goes back to the stickers, on hold's to the grid`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.play()
        vm.onHoldNotNow()
        assertTrue(vm.state.value.gameOpen)
        assertFalse(vm.scales.value.playing)
        assertEquals("notes.scale_list kind=scale via=not_now", line(logger.events("notes.scale_list").single()))
        assertTrue(logger.events("notes.grid").isEmpty())
        vm.openGame(NotesGame.HOLD)
        vm.onHoldNotNow()
        assertFalse(vm.state.value.gameOpen)
        assertEquals("not_now", logger.events("notes.grid").single()["via"])
    }

    // ---- The name button (2026-12-04, spec `2026-12-04-scales-lighter-pick-design.md`, "How far"): a tap takes the thing one step
    // further, saves it and starts the round afresh on the same thing ----

    @Test
    fun `the name button takes this scale one step further and starts it again`() = runTest(dispatcher) {
        val vm = scaling()
        hear(tongued(gMajor.take(3)))
        assertEquals(3, vm.scaleRound.played.size)
        val before = logger.events.size

        vm.scaleFurther()
        val turn = vm.scales.value.turn
        assertEquals("the same thing", gScale, turn.item)
        assertEquals("in the same form", Mode.MAJOR, turn.scale.mode)
        assertEquals("at the next range", Span.TWELFTH, turn.scale.span)
        assertEquals(ScaleNotes.of(G_MAJOR.copy(span = Span.TWELFTH)), vm.scaleRound.notes)
        assertTrue("nothing played", vm.scaleRound.played.isEmpty())
        assertFalse(vm.scaleRound.roundOver)
        assertEquals("saved with its range", Span.TWELFTH, settings.scaleChoice.rangeOf(gScale))
        assertEquals(settings.scaleChoice, vm.scales.value.choice)
        assertTrue(vm.state.value.gameOpen)
        assertEquals(NotesGame.SCALES, vm.state.value.game)

        // Logged: the step, then the fresh round.
        val logged = logger.events.drop(before)
        assertEquals(listOf("notes.scale_far", "notes.scale"), logged.map { it.event })
        val far = logged.first()
        assertEquals('d', far.level)
        assertEquals(LogTags.NOTES, far.tag)
        assertEquals("notes.scale_far key=G_MAJOR shape=SCALE span=TWELFTH", line(far))
        assertEquals("G_MAJOR", logged[1]["key"])
        assertEquals("TWELFTH", logged[1]["span"])

        // The round it replaced is ended as any replaced round is, and the staff, still on screen, hears the new one.
        assertEquals("the round thrown away is ended", 1, scaleRecorder.ended.size)
        assertEquals(3, scaleRecorder.ended.single().played.size)
        runCurrent()
        assertTrue("the microphone is open again", vm.scales.value.listening)
        assertEquals(2, engine.subscriptions)
        assertEquals("a new recording", 2, scaleRecorder.started.size)
        assertEquals(G_MAJOR.copy(span = Span.TWELFTH), scaleRecorder.started.last().round)
        hear(tongued(listOf(G4)))
        assertEquals(listOf(PlayedNote(G4, 67, ScaleMark.FIRST)), vm.scaleRound.played)
    }

    @Test
    fun `after the furthest it goes round again`() = runTest(dispatcher) {
        val vm = scaling()
        vm.scaleFurther()
        vm.scaleFurther()
        assertEquals(Span.TWO_OCTAVES, vm.scales.value.turn.scale.span)
        assertEquals(Span.TWO_OCTAVES, settings.scaleChoice.rangeOf(gScale))
        vm.scaleFurther()
        assertEquals(Span.OCTAVE, vm.scales.value.turn.scale.span)
        assertEquals(gScale, vm.scales.value.turn.item)
        assertEquals("back at its first, as a fresh install's", ScaleChoice.DEFAULT, settings.scaleChoice)
        assertEquals(listOf("TWELFTH", "TWO_OCTAVES", "OCTAVE"), logger.events("notes.scale_far").map { it["span"] })
        assertEquals(listOf("OCTAVE", "TWELFTH", "TWO_OCTAVES", "OCTAVE"), logger.events("notes.scale").map { it["span"] })
    }

    @Test
    fun `a seventh has two steps`() = runTest(dispatcher) {
        val dominant = SeventhChord.DOMINANT_IN_G
        val vm = scaling(dominant)
        vm.scaleFurther()
        assertEquals(dominant, vm.scales.value.turn.item)
        assertEquals(Span.TWO_OCTAVES, vm.scales.value.turn.scale.span)
        assertEquals("notes.scale_far key=DOMINANT_IN_G shape=DOMINANT_SEVENTH span=TWO_OCTAVES", line(logger.events("notes.scale_far").single()))
        vm.scaleFurther()
        assertEquals("no twelfth for a seventh: round again", Span.OCTAVE, vm.scales.value.turn.scale.span)
        assertEquals(Span.OCTAVE, settings.scaleChoice.rangeOf(dominant))
        assertEquals(listOf("TWO_OCTAVES", "OCTAVE"), logger.events("notes.scale_far").map { it["span"] })
    }

    /** A minor key's arpeggio is one turn, the natural minor's, whatever the forms: the next round is that arpeggio a step further. */
    @Test
    fun `a minor key's arpeggio goes further as itself`() = runTest(dispatcher) {
        val eArpeggio = KeyArpeggio(ScaleKey.E_MINOR)
        settings.scaleChoice = ScaleChoice(Mode.HARMONIC_MINOR)
        val vm = scaling(eArpeggio)
        vm.scaleFurther()
        val turn = vm.scales.value.turn
        assertEquals(eArpeggio, turn.item)
        assertEquals(eArpeggio.scale(Span.TWELFTH), turn.scale)
        assertEquals(ScaleNotes.of(eArpeggio.scale(Span.TWELFTH)), vm.scaleRound.notes)
        assertEquals(Span.TWELFTH, settings.scaleChoice.rangeOf(eArpeggio))
        assertEquals("notes.scale_far key=E_MINOR shape=ARPEGGIO span=TWELFTH", line(logger.events("notes.scale_far").single()))
    }

    /** A chromatic scale steps as a scale does: one octave, a twelfth, two octaves. */
    @Test
    fun `a chromatic scale goes further as itself`() = runTest(dispatcher) {
        val chromatic = ChromaticScale.FROM_G
        val vm = scaling(chromatic)
        vm.scaleFurther()
        assertEquals(chromatic, vm.scales.value.turn.item)
        assertEquals(chromatic.scale(Span.TWELFTH), vm.scales.value.turn.scale)
        vm.scaleFurther()
        assertEquals(chromatic.scale(Span.TWO_OCTAVES), vm.scales.value.turn.scale)
        assertEquals(ScaleNotes.of(chromatic.scale(Span.TWO_OCTAVES)), vm.scaleRound.notes)
        assertEquals(Span.TWO_OCTAVES, settings.scaleChoice.rangeOf(chromatic))
        assertEquals(
            listOf("notes.scale_far key=FROM_G shape=CHROMATIC span=TWELFTH", "notes.scale_far key=FROM_G shape=CHROMATIC span=TWO_OCTAVES"),
            logger.events("notes.scale_far").map(::line),
        )
    }

    @Test
    fun `tapped in the green second after the last note, no summary comes up over the fresh round`() = runTest(dispatcher) {
        val vm = scaling()
        hear(tongued(gMajor))
        assertTrue(vm.scaleRound.roundOver)
        assertFalse(vm.scales.value.listening)
        advanceTimeBy((NotesViewModel.FEEDBACK_MS / 2L).milliseconds)

        vm.scaleFurther()
        advanceTimeBy(NotesViewModel.FEEDBACK_MS.milliseconds)
        assertFalse("the summary that was waiting stays down", vm.scales.value.summaryUp)
        assertFalse(vm.scaleRound.roundOver)
        assertTrue(vm.scaleRound.played.isEmpty())
        assertEquals(Span.TWELFTH, vm.scales.value.turn.scale.span)
        assertEquals("the new round starts from the sticker the last one saved", settings.scaleProgress, vm.scales.value.startProgress)
        // A round that was over opens the microphone again for the new one, as Again does, with a new recording.
        assertTrue(vm.scales.value.listening)
        assertEquals(2, scaleRecorder.started.size)
        assertEquals("the round that ended was ended once", 1, scaleRecorder.ended.size)
    }

    @Test
    fun `tapped on a minor's harmonic round, the next round is its harmonic again`() = runTest(dispatcher) {
        val eMinor = KeyScale(ScaleKey.E_MINOR)
        settings.scaleChoice = ScaleChoice(Mode.HARMONIC_MINOR)
        val vm = scaling(eMinor)
        assertEquals(Mode.HARMONIC_MINOR, vm.scales.value.turn.scale.mode)
        repeat(3) { step ->
            vm.scaleFurther()
            assertEquals("step $step: the same form", Mode.HARMONIC_MINOR, vm.scales.value.turn.scale.mode)
            assertEquals(eMinor, vm.scales.value.turn.item)
        }
        assertEquals(listOf(Span.TWELFTH, Span.TWO_OCTAVES, Span.OCTAVE), logger.events("notes.scale_far").map { Span.valueOf(it["span"] as String) })
        assertEquals("one range for all its forms", Span.OCTAVE, settings.scaleChoice.rangeOf(eMinor))
        assertEquals(Mode.HARMONIC_MINOR, settings.scaleChoice.form)
    }

    @Test
    fun `outside the scales game it does nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.scaleFurther() // the grid, before any game
        for (game in listOf(NotesGame.FIND, NotesGame.HEAR, NotesGame.HOLD)) {
            vm.openGame(game)
            val round = vm.state.value
            vm.scaleFurther()
            assertEquals("$game: its round goes on", round, vm.state.value)
        }
        vm.play()
        vm.scaleBack("back_key")
        vm.scaleFurther() // the stickers
        vm.closeGame("back_key")
        vm.scaleFurther() // the grid the scales game went back to
        assertEquals(ScaleChoice.DEFAULT, settings.scaleChoice)
        assertEquals(ScaleChoice.DEFAULT, vm.scales.value.choice)
        assertTrue(logger.events("notes.scale_far").isEmpty())
        assertEquals("only the sticker started a round", 1, logger.events("notes.scale").size)
    }
}
