// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Held
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Pace
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.Walk
import hr.bertlab.fluteassistant.domain.flute.WrongNote
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.score.sixteenths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FluteUiStateTest {

    @Test
    fun `lit note and index follow playback first, then the held key`() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER))
        val playing = FluteUiState(score = score(tune), held = Held(72, index = 1), playing = Playing(0))
        assertEquals("C's key", 0, playing.litLetter)
        assertEquals(0, playing.litIndex)
        val held = FluteUiState(score = score(tune), held = Held(72, index = 1))
        assertEquals("the held key, by its letter", 0, held.litLetter)
        assertEquals(1, held.litIndex)
        assertNull(FluteUiState().litLetter)
        assertNull(FluteUiState().litIndex)
    }

    @Test
    fun `empty and playing flags`() {
        assertTrue(FluteUiState().isEmpty)
        assertFalse(FluteUiState().isPlaying)
        assertTrue(FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER))), playing = Playing(0)).isPlaying)
    }

    @Test
    fun `the rest key is lit while held or while its rest plays`() {
        val tune = listOf(note(60, HoldLength.QUARTER), rest(HoldLength.HALF), Breath)
        assertFalse(FluteUiState(score = score(tune)).restLit)
        assertTrue(FluteUiState(score = score(tune), held = Held(midi = null, index = 1)).restLit)
        assertTrue(FluteUiState(score = score(tune), playing = Playing(1)).restLit)
        assertNull(FluteUiState(score = score(tune), playing = Playing(1)).litLetter)
        assertEquals(1, FluteUiState(score = score(tune), playing = Playing(1)).litIndex)
        assertFalse(FluteUiState(score = score(tune), playing = Playing(0)).restLit)
        assertEquals(0, FluteUiState(score = score(tune), playing = Playing(0)).litLetter)
    }

    @Test
    fun `running covers playback and listening, and the lit step follows the listened one`() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER))
        assertTrue(FluteUiState(score = score(tune), playing = Playing(0)).isRunning)
        val listening = FluteUiState(score = score(tune), listening = Listening(index = 1))
        assertTrue(listening.isRunning)
        assertEquals(1, listening.litIndex)
        assertEquals(1, listening.animalIndex)
        assertEquals(0, FluteUiState(score = score(tune), playing = Playing(0), listening = Listening(index = 1)).animalIndex)
        assertNull(FluteUiState(score = score(tune), held = Held(midi = null, index = 1)).animalIndex)
        assertEquals(1, FluteUiState(score = score(tune), held = Held(midi = null, index = 1)).litIndex)
        assertFalse(FluteUiState().isRunning)
    }

    @Test
    fun `the animal stands on the last click's beat only while the tune plays`() {
        val tune = listOf(note(60, HoldLength.HALF), note(67, HoldLength.QUARTER))
        assertEquals(4, FluteUiState(score = score(tune), playing = Playing(0, at = Duration(4))).animalAt.sixteenths)
        // Your turn waits over the head of the step.
        assertEquals(0, FluteUiState(score = score(tune), listening = Listening(index = 0)).animalAt.sixteenths)
    }

    @Test
    fun `only a tune with a note can be listened to`() {
        assertFalse(FluteUiState().canListen)
        assertFalse(FluteUiState(score = score(listOf(rest(HoldLength.QUARTER), Breath))).canListen)
        assertTrue(FluteUiState(score = score(listOf(rest(HoldLength.QUARTER), note(60, HoldLength.QUARTER)))).canListen)
    }

    @Test
    fun `advice follows the hearing, and a repeat held on instead of started again comes first`() {
        assertEquals(TunerAdvice.NONE, FluteUiState(listening = Listening(index = null, hearing = Hearing.CLEAR)).advice)
        assertEquals(TunerAdvice.COME_CLOSER, FluteUiState(listening = Listening(index = null, hearing = Hearing.QUIET_UNCLEAR)).advice)
        assertEquals(TunerAdvice.CLEAR_NOTE, FluteUiState(listening = Listening(index = null, hearing = Hearing.LOUD_UNCLEAR)).advice)
        assertEquals(TunerAdvice.PLAY_AGAIN, FluteUiState(listening = Listening(index = null, repeatHeld = true)).advice)
        assertEquals(TunerAdvice.PLAY_AGAIN, FluteUiState(listening = Listening(index = null, hearing = Hearing.LOUD_UNCLEAR, repeatHeld = true)).advice)
    }

    @Test
    fun `while the last note sounds the animal stays over it but nothing is lit or waited on`() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER))
        val finishing = FluteUiState(score = score(tune), listening = Listening(index = 1, finishing = true))
        assertTrue(finishing.isRunning)
        assertEquals(1, finishing.animalIndex)
        assertNull(finishing.litIndex)
        assertFalse(finishing.waiting)
        assertTrue(FluteUiState(score = score(tune), listening = Listening(index = 1)).waiting)
    }

    @Test
    fun `the shelf shows the open book's live tune and the others as stored`() {
        val books = List(6) { Book() }.toMutableList().also { it[2] = Book(score(listOf(note(64, HoldLength.QUARTER)), tempo = 120)) }
        val state = FluteUiState(score = score(listOf(note(60, HoldLength.QUARTER))), openBook = 0, books = books)
        assertEquals(listOf(note(60, HoldLength.QUARTER)), state.shelf[0].score.line.items)
        assertEquals(books[2], state.shelf[2])
        assertEquals(Songbook.SIZE, state.shelf.size)
    }

    @Test
    fun `the shelf keeps the open book's speed and beat as stored`() {
        val stored = Book(score(listOf(note(64, HoldLength.QUARTER)), tempo = 90))
        val books = List(6) { Book() }.toMutableList().also { it[3] = stored }
        val state = FluteUiState(score = score(listOf(note(60, HoldLength.HALF))), openBook = 3, books = books)
        assertEquals(stored.copy(score = score(state.tune)), state.shelf[3])
        assertEquals(books[0], state.shelf[0])
    }

    @Test
    fun `a fresh state is on the first of six empty books`() {
        val state = FluteUiState()
        assertEquals(0, state.openBook)
        assertEquals(List(Songbook.SIZE) { Book() }, state.books)
    }

    // ---- The room under the stage while the flute listens (the user's "3C" of 2026-11-10) ----

    private val lamb = listOf(rest(HoldLength.QUARTER), note(71, HoldLength.QUARTER), note(69, HoldLength.QUARTER), note(67, HoldLength.QUARTER))

    /** Until the first note of a run is judged, the room says which note to play: a waiting screen says what it waits for. */
    @Test
    fun `the note to start with is asked for until a note is judged`() {
        val waiting = FluteUiState(score = score(lamb), listening = Listening(index = 1))
        assertEquals(71, waiting.promptMidi)
        assertNull("a star was earned: the child has the idea", waiting.copy(listening = Listening(index = 2), marks = mapOf(1 to hr.bertlab.fluteassistant.domain.flute.StepMark.FIRST_TRY)).promptMidi)
        assertNull("a wrong note has its own line", waiting.copy(listening = Listening(index = 1, wrong = hr.bertlab.fluteassistant.domain.flute.WrongNote(1, 62))).promptMidi)
        assertNull("advice has the line", waiting.copy(listening = Listening(index = 1, hearing = Hearing.QUIET_UNCLEAR)).promptMidi)
        assertNull("playing back asks for nothing", FluteUiState(score = score(lamb), playing = Playing(1)).promptMidi)
        assertNull(FluteUiState(score = score(lamb)).promptMidi)
    }

    /** While a wrong note stands, the room shows how the note that was wanted is fingered. */
    @Test
    fun `a wrong note brings the fingering of the note that was wanted`() {
        val missed = FluteUiState(score = score(lamb), listening = Listening(index = 2, wrong = hr.bertlab.fluteassistant.domain.flute.WrongNote(2, 62)))
        assertEquals(69, missed.fingeringMidi)
        assertEquals(TunerAdvice.CHECK_FINGERS, missed.advice)
        assertNull(FluteUiState(score = score(lamb), listening = Listening(index = 2)).fingeringMidi)
        assertNull(FluteUiState(score = score(lamb), playing = Playing(1)).fingeringMidi)
        assertNull(FluteUiState(score = score(lamb)).fingeringMidi)
    }

    // ---- The walk of Your turn (2026-11-11): each note held for its length ----

    @Test
    fun `the animal stands where the walk is`() {
        val tune = listOf(note(60, HoldLength.HALF), note(67, HoldLength.QUARTER))
        val walking = FluteUiState(score = score(tune), listening = Listening(index = 0, walk = Walk(0, Duration(4), Walk.Phase.SOUNDING)))
        assertEquals(0, walking.animalIndex)
        assertEquals(4, walking.animalAt.sixteenths)
        assertEquals(0, walking.litIndex)
        assertTrue("the note is still waited on while it sounds", walking.waiting)
    }

    @Test
    fun `while an earned note finishes its time its star shows and nothing is waited on`() {
        val tune = listOf(note(60, HoldLength.HALF), note(67, HoldLength.QUARTER))
        val done = FluteUiState(
            score = score(tune), marks = mapOf(0 to StepMark.FIRST_TRY),
            listening = Listening(index = 1, walk = Walk(0, Duration(4), Walk.Phase.DONE)),
        )
        assertEquals(0, done.animalIndex)
        assertEquals(4, done.animalAt.sixteenths)
        assertEquals("the ring stays with the animal", 0, done.litIndex)
        assertFalse(done.waiting)
    }

    @Test
    fun `a rest walked is ringed and not waited on`() {
        // Rests behave as in Play (2026-11-13): ringed, the animal on its clicks, nothing waited on under it.
        val tune = listOf(note(60, HoldLength.QUARTER), rest(HoldLength.QUARTER), note(62, HoldLength.QUARTER))
        val resting = FluteUiState(score = score(tune), listening = Listening(index = 2, walk = Walk(1, Duration(0), Walk.Phase.REST)))
        assertEquals(1, resting.litIndex)
        assertEquals(1, resting.animalIndex)
        assertFalse(resting.waiting)
        val ending = FluteUiState(score = score(tune.take(2)), listening = Listening(index = 0, walk = Walk(1, Duration(0), Walk.Phase.REST)))
        assertEquals("the rest that ends the tune is ringed too", 1, ending.litIndex)
        assertFalse(ending.waiting)
    }

    @Test
    fun `a note cut short asks to hold it longer with no fingering`() {
        val short = FluteUiState(score = score(lamb), listening = Listening(index = 1, walk = Walk(1, Duration(0), Walk.Phase.SHORT)))
        assertEquals(TunerAdvice.HOLD_LONGER, short.advice)
        assertNull(short.fingeringMidi)
        assertNull(short.promptMidi)
        assertEquals(1, short.animalIndex)
        assertTrue("it waits to be played again", short.waiting)
    }

    @Test
    fun `the prompt goes once the first note sounds`() {
        val sounding = FluteUiState(score = score(lamb), listening = Listening(index = 1, walk = Walk(1, Duration(0), Walk.Phase.SOUNDING)))
        assertNull(sounding.promptMidi)
    }

    @Test
    fun `a note cut short and marked is not waited on, and an ended run rings nothing`() {
        val cut = FluteUiState(score = score(lamb), listening = Listening(index = 2, walk = Walk(1, Duration(0), Walk.Phase.CUT)))
        assertFalse(cut.waiting)
        assertEquals("the animal stands on the note let go too early", 1, cut.animalIndex)
        val pace = Pace(bpm = 64, pairs = 7, knobBpm = 100, speaks = true)
        // A run whose last rest was walked: without the speed line its animal's step would be ringed.
        val ended = FluteUiState(score = score(lamb), listening = Listening(index = 3, walk = Walk(3, Duration(0), Walk.Phase.REST), pace = pace))
        assertNull(ended.litIndex)
        assertFalse(ended.waiting)
        assertEquals(pace, ended.pace)
    }

    @Test
    fun `the tab is busy while it plays or hears a note, not while it listens to silence`() {
        assertFalse(FluteUiState(score = score(lamb)).isBusy)
        assertTrue(FluteUiState(score = score(lamb), playing = Playing(0)).isBusy)
        assertFalse(FluteUiState(score = score(lamb), listening = Listening(index = 0)).isBusy)
        assertTrue(FluteUiState(score = score(lamb), listening = Listening(index = 0, heardNow = 67)).isBusy)
    }

    @Test
    fun `the lit letter is in the chosen octave`() {
        val c5 = listOf(note(72, HoldLength.QUARTER))
        assertEquals(0, FluteUiState(score = score(c5), playing = Playing(0), octave = 2).litLetter)
        assertNull("c2 plays while the keys show octave one", FluteUiState(score = score(c5), playing = Playing(0)).litLetter)
        assertEquals("E's key for an E flat", 2, FluteUiState(score = score(listOf(note(63, HoldLength.QUARTER))), playing = Playing(0)).litLetter)
        // A held key is its letter, whatever the pills say now.
        assertEquals(0, FluteUiState(score = score(listOf(note(60, HoldLength.EIGHTH))), held = Held(60, index = 0), octave = 2).litLetter)
        assertNull(FluteUiState().litLetter)
    }

    @Test
    fun `the join key follows the selection`() {
        val tune = listOf(rest(HoldLength.QUARTER), note(62, HoldLength.QUARTER), note(64, HoldLength.QUARTER))
        assertTrue(FluteUiState(score = score(tune)).canJoin)
        assertFalse(FluteUiState(score = score(tune), selected = 1).canJoin)
        assertTrue(FluteUiState(score = score(tune), selected = 2).canJoin)
        // A key held on the chosen step: the next note is written at the end, not after the held one.
        assertFalse(FluteUiState(score = score(tune), selected = 2, held = Held(65, index = 2, replaces = true)).canJoin)
        assertTrue("a key held at the end joins its note to the next", FluteUiState(score = score(tune), held = Held(64, index = 2)).canJoin)
    }

    // ---- Your turn on the beat (since 2026-11-27) ----

    @Test
    fun `the fingering is the note wanted where another was heard`() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER))
        val state = FluteUiState(score = score(tune), listening = Listening(index = 1, wrong = WrongNote(1, 65), onBeat = true))
        assertEquals(62, state.fingeringMidi)
    }

    @Test
    fun `on the beat the animal stands at the tick's place, not the run's`() {
        val tune = listOf(note(60, HoldLength.HALF), note(62, HoldLength.QUARTER))
        val listening = Listening(index = 1, onBeat = true, walk = Walk(1, Duration.ZERO, Walk.Phase.SOUNDING))
        val ticked = FluteUiState(score = score(tune), listening = listening, beatPlace = Place(0, Duration(4), rest = false, countIn = false))
        assertEquals(0, ticked.animalIndex)
        assertEquals(Duration(4), ticked.animalAt)
        assertEquals("before the first click is heard: the run's own place", 1, ticked.copy(beatPlace = null).animalIndex)
        assertEquals(Duration.ZERO, ticked.copy(beatPlace = null).animalAt)
        assertEquals("the old run walks its own", 1, ticked.copy(listening = listening.copy(onBeat = false)).animalIndex)
    }

    @Test
    fun `on the beat the prompt names the first note through the count-in only`() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER))
        val countIn = Listening(index = 0, onBeat = true, countIn = true, walk = Walk(0, Duration.ZERO, Walk.Phase.DONE))
        assertEquals(60, FluteUiState(score = score(tune), listening = countIn).promptMidi)
        assertNull("the tune has begun", FluteUiState(score = score(tune), listening = countIn.copy(countIn = false)).promptMidi)
        assertNull(
            "the sound is unclear: the line is the advice's",
            FluteUiState(score = score(tune), listening = countIn.copy(hearing = Hearing.QUIET_UNCLEAR)).promptMidi,
        )
    }

    @Test
    fun `on the beat the ring is on the animal's step, as in Play`() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER))
        val listening = Listening(index = 1, onBeat = true, walk = Walk(1, Duration.ZERO, Walk.Phase.DONE))
        val ticked = FluteUiState(score = score(tune), listening = listening, beatPlace = Place(0, Duration.ZERO, rest = false, countIn = false))
        assertEquals("the run's frames are at d, the tick still on c (the Gate 2 decision)", 0, ticked.litIndex)
        assertEquals("before a click is heard: the run's own place", 1, ticked.copy(beatPlace = null).litIndex)
        assertNull("none while the run finishes", ticked.copy(listening = listening.copy(finishing = true)).litIndex)
    }

    @Test
    fun `often is the ended run's line`() {
        assertEquals(Often.LATE, FluteUiState(listening = Listening(index = null, onBeat = true, often = Often.LATE)).often)
        assertNull(FluteUiState(listening = Listening(index = 0, onBeat = true)).often)
        assertNull(FluteUiState().often)
    }

    @Test
    fun `the tick is on and nothing was heard instead until a run says`() {
        assertTrue(FluteUiState().tick)
        assertTrue(FluteUiState().heardInstead.isEmpty())
        assertNull(FluteUiState().beatPlace)
    }
}
