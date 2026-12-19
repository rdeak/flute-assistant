// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.domain.edit.Held
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.flute.Book
import hr.bertlab.fluteassistant.domain.flute.Listening
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Songbook
import hr.bertlab.fluteassistant.domain.flute.StepMark
import hr.bertlab.fluteassistant.domain.flute.WrongNote
import hr.bertlab.fluteassistant.domain.listen.Hearing
import hr.bertlab.fluteassistant.domain.listen.TunerAdvice
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.engrave.StaffLine
import hr.bertlab.fluteassistant.domain.perform.Place
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Silence
import hr.bertlab.fluteassistant.domain.score.note
import hr.bertlab.fluteassistant.domain.score.rest
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.domain.score.sixteenths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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

    /**
     * The first screen's page lays the piano's lines along the flute's row, so at rest, as in Play, it draws the flute's line
     * with a rest to the piano's end where the piano goes on past it (since 2026-12-16: a tune of only a piano drew its piano's
     * lines empty at rest, and an outro's notes stood at the flute's end). The rest is the page's alone: the shown score, the
     * tune and the flags writing and the keys read stay the child's line.
     */
    @Test
    fun `the first screen's page draws Play's line, at rest too, and nothing else does`() {
        val piano = PianoPart.of((0 until 12).map { PianoNote(Pitch.of(60), PianoTime(it * PianoTime.PER_QUARTER), PianoTime(PianoTime.PER_QUARTER), Hand.UPPER) })
        val pianoOnly = Score(piano = piano)
        val outro = score(List(4) { note(72, HoldLength.QUARTER) }).copy(piano = piano)
        for (tune in listOf(pianoOnly, outro)) {
            val rest = FluteUiState(score = tune)
            val page = rest.pageScore()
            assertEquals("Play's line", Performance.scoreToPlay(tune), page)
            assertEquals("the child's line and a rest", tune.line.items, page.line.items.dropLast(1))
            assertEquals(Silence(Duration.WHOLE * 3 - tune.line.items.fold(Duration.ZERO) { sum, item -> sum + item.duration }), page.line.items.last())
            assertSame("the shown score is the child's", tune, rest.shownScore)
            assertEquals(tune.line.items, rest.tune)
        }
        // The page lays the piano along its row (`PianoGeometry.RowTimes`): on the page's line each of the outro's notes stands at
        // a place of its own, on and on past the flute's last note, where on the child's line the eight past it all stood at its
        // end (the bug of 2026-12-16).
        fun xs(tune: Score): List<Float> {
            val marks = StaffLine.of(tune).marks
            val times = PianoGeometry.RowTimes(tune.line.items, marks, StaffGeometry.itemStarts(marks, 1f, 1f))
            return piano.notes.map { times.x(it.start) }
        }
        assertTrue("each note its own place, in order", xs(FluteUiState(score = outro).pageScore()).zipWithNext().all { (a, b) -> b > a })
        assertEquals("the child's line piles them at its end", 1, xs(outro).drop(4).distinct().size)
        // A child's line that ends with a rest: Play's rest joins it, so the page has the same steps, its last one longer.
        val resting = score(List(4) { note(72, HoldLength.QUARTER) } + rest(HoldLength.QUARTER)).copy(piano = piano)
        val restingPage = FluteUiState(score = resting).pageScore()
        assertEquals(Performance.scoreToPlay(resting), restingPage)
        assertEquals("no step more", resting.line.items.size, restingPage.line.items.size)
        assertEquals(resting.line.items.dropLast(1), restingPage.line.items.dropLast(1))
        assertEquals("the child's rest, to the piano's end", Silence(Duration.WHOLE * 2), restingPage.line.items.last())
        assertTrue("a tune of only a piano is empty to writing", FluteUiState(score = pianoOnly).isEmpty)
        assertFalse(FluteUiState(score = pianoOnly).hasNote)
        // Any other tune at rest is the child's score itself: the flute alone, a piano that ends with the flute, the empty slot.
        val flute = score(List(12) { note(72, HoldLength.QUARTER) })
        for (tune in listOf(flute, flute.copy(piano = piano), Score())) assertSame(tune, FluteUiState(score = tune).pageScore())
        // Listen to me's page is the flute alone, the child's line; Play's is the line it plays.
        assertSame(outro, FluteUiState(score = outro, listening = Listening(index = 0)).pageScore())
        val played = Performance.scoreToPlay(outro)
        assertSame(played, FluteUiState(score = outro, playing = Playing(0), playScore = played).pageScore())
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
    fun `running covers playback and listening, and the lit step follows the tick's place`() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER))
        assertTrue(FluteUiState(score = score(tune), playing = Playing(0)).isRunning)
        val listening = FluteUiState(score = score(tune), listening = Listening(index = 1), beatPlace = Place(1, Duration.ZERO))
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
        // Your turn with no place of the tick's: the step's head.
        assertEquals(0, FluteUiState(score = score(tune), listening = Listening(index = 0)).animalAt.sixteenths)
    }

    @Test
    fun `the flute's line has a note only with a sounding step, a piano's notes not counted`() {
        assertFalse("the empty slot", FluteUiState().hasNote)
        assertFalse("rests and a breath", FluteUiState(score = score(listOf(rest(HoldLength.QUARTER), Breath))).hasNote)
        assertTrue(FluteUiState(score = score(listOf(rest(HoldLength.QUARTER), note(60, HoldLength.QUARTER)))).hasNote)
        val piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime(0), PianoTime(PianoTime.PER_QUARTER), Hand.LOWER)))
        assertFalse("a piano alone", FluteUiState(score = Score(piano = piano)).hasNote)
    }

    @Test
    fun `only a tune with a note can be listened to`() {
        assertFalse(FluteUiState().canListen)
        assertFalse(FluteUiState(score = score(listOf(rest(HoldLength.QUARTER), Breath))).canListen)
        assertTrue(FluteUiState(score = score(listOf(rest(HoldLength.QUARTER), note(60, HoldLength.QUARTER)))).canListen)
    }

    @Test
    fun `advice follows the hearing`() {
        assertEquals(TunerAdvice.NONE, FluteUiState(listening = Listening(index = null, hearing = Hearing.CLEAR)).advice)
        assertEquals(TunerAdvice.COME_CLOSER, FluteUiState(listening = Listening(index = null, hearing = Hearing.QUIET_UNCLEAR)).advice)
        assertEquals(TunerAdvice.CLEAR_NOTE, FluteUiState(listening = Listening(index = null, hearing = Hearing.LOUD_UNCLEAR)).advice)
    }

    @Test
    fun `while the last note sounds the animal stays over it but nothing is lit`() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(67, HoldLength.QUARTER))
        val finishing = FluteUiState(score = score(tune), listening = Listening(index = 1, finishing = true), beatPlace = Place(1, Duration.ZERO))
        assertTrue(finishing.isRunning)
        assertEquals(1, finishing.animalIndex)
        assertNull(finishing.litIndex)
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

    /** Through the count-in the room says which note to start with, unless another line has the room. */
    @Test
    fun `the note to start with is asked for through the count-in`() {
        val countIn = FluteUiState(score = score(lamb), listening = Listening(index = 1, countIn = true))
        assertEquals(71, countIn.promptPitch?.midi)
        assertNull("the tune has begun", countIn.copy(listening = Listening(index = 1)).promptPitch?.midi)
        assertNull("a wrong note has its own line", countIn.copy(listening = Listening(index = 1, countIn = true, wrong = WrongNote(1, 62))).promptPitch?.midi)
        assertNull("advice has the line", countIn.copy(listening = Listening(index = 1, countIn = true, hearing = Hearing.QUIET_UNCLEAR)).promptPitch?.midi)
        assertNull("playing back asks for nothing", FluteUiState(score = score(lamb), playing = Playing(1)).promptPitch?.midi)
        assertNull(FluteUiState(score = score(lamb)).promptPitch?.midi)
    }

    /** A piano note that ends after the child's line (`lamb`), so Play's line goes on past it with a rest. */
    private val longPiano = score(lamb).copy(
        piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime.ZERO, PianoTime(PianoTime.PER_QUARTER * 64), Hand.LOWER))),
    )

    /**
     * The piano is folded at rest unless opened (since 2026-12-17, spec `2026-12-17-flute-first-screen-focus-design.md`): the
     * page still draws Play's line, the flute's rest to the piano's end (the spec's call 10), but not the piano's lines.
     */
    @Test
    fun `a folded piano's page draws Play's line but not the piano`() {
        val s = FluteUiState(score = longPiano)
        assertTrue(s.pianoFolded)
        assertFalse(s.showsPiano)
        assertTrue(s.pageHasPiano)
        assertEquals(Performance.scoreToPlay(s.score), s.pageScore())
    }

    /** Open, the piano is on the page at rest and in Play, never in Listen to me, which plays the flute alone (2026-12-11). */
    @Test
    fun `an open piano is on the page at rest and in Play, never in Listen to me`() {
        val open = FluteUiState(score = longPiano, pianoOpen = true)
        assertTrue(open.showsPiano)
        assertFalse(open.pianoFolded)
        assertTrue(open.copy(playing = Playing(0)).showsPiano)
        val heard = open.copy(listening = Listening(index = 0))
        assertFalse(heard.showsPiano)
        assertFalse(heard.pianoFolded)
        assertSame(heard.score, heard.pageScore())
    }

    @Test
    fun `with no piano nothing is folded or open`() {
        val s = FluteUiState(score = score(lamb), pianoOpen = true)
        assertFalse(s.pageHasPiano)
        assertFalse(s.showsPiano)
        assertFalse(s.pianoFolded)
    }

    /** A wrong note asks to check the fingers (its fingering is on no running screen since 2026-12-11). */
    @Test
    fun `a wrong note asks to check the fingers`() {
        val missed = FluteUiState(score = score(lamb), listening = Listening(index = 2, wrong = hr.bertlab.fluteassistant.domain.flute.WrongNote(2, 62)))
        assertEquals(TunerAdvice.CHECK_FINGERS, missed.advice)
    }

    // ---- The animal in Your turn: where the tick is (the run's own walk, 2026-11-11, went on 2026-11-28) ----

    @Test
    fun `the animal stands where the tick is`() {
        val tune = listOf(note(60, HoldLength.HALF), note(67, HoldLength.QUARTER))
        val walking = FluteUiState(score = score(tune), listening = Listening(index = 0), beatPlace = Place(0, Duration(4)))
        assertEquals(0, walking.animalIndex)
        assertEquals(4, walking.animalAt.sixteenths)
        assertEquals(0, walking.litIndex)
    }

    @Test
    fun `while an earned note finishes its time its star shows and the ring stays with the animal`() {
        val tune = listOf(note(60, HoldLength.HALF), note(67, HoldLength.QUARTER))
        val done = FluteUiState(
            score = score(tune), marks = mapOf(0 to StepMark.FIRST_TRY),
            listening = Listening(index = 1), beatPlace = Place(0, Duration(4)),
        )
        assertEquals(0, done.animalIndex)
        assertEquals(4, done.animalAt.sixteenths)
        assertEquals("the ring stays with the animal", 0, done.litIndex)
    }

    @Test
    fun `a rest walked is ringed`() {
        // Rests behave as in Play (2026-11-13): ringed, the animal on its clicks.
        val tune = listOf(note(60, HoldLength.QUARTER), rest(HoldLength.QUARTER), note(62, HoldLength.QUARTER))
        val resting = FluteUiState(score = score(tune), listening = Listening(index = 2), beatPlace = Place(1, Duration(0)))
        assertEquals(1, resting.litIndex)
        assertEquals(1, resting.animalIndex)
        val ending = FluteUiState(score = score(tune.take(2)), listening = Listening(index = 0), beatPlace = Place(1, Duration(0)))
        assertEquals("the rest that ends the tune is ringed too", 1, ending.litIndex)
    }

    @Test
    fun `a note let go too early asks to hold it longer`() {
        val listening = Listening(index = 1, remark = StepMark.SHORT)
        val short = FluteUiState(score = score(lamb), listening = listening, beatPlace = Place(1, Duration(0)))
        assertEquals(TunerAdvice.HOLD_LONGER, short.advice)
        assertNull(short.promptPitch?.midi)
        assertEquals(1, short.animalIndex)
    }

    @Test
    fun `an ended run rings nothing`() {
        // A run whose last rest was walked: without its one line its animal's step would be ringed.
        val listening = Listening(index = 3, often = Often.LATE, ended = true)
        val ended = FluteUiState(score = score(lamb), listening = listening, beatPlace = Place(3, Duration(0)))
        assertNull(ended.litIndex)
        assertEquals(Often.LATE, ended.often)
        val noLine = FluteUiState(score = score(lamb), listening = Listening(index = 3, ended = true), beatPlace = Place(3, Duration(0)))
        assertNull("with no line too (since 2026-12-11)", noLine.litIndex)
    }

    @Test
    fun `an ended run's screen keeps no line of a note but its own one line`() {
        // Its screen stands until Stop with or without a line (since 2026-12-11): the last remark's words would stand stale.
        assertEquals(TunerAdvice.TOO_LONG, FluteUiState(listening = Listening(index = 3, remark = StepMark.LONG)).advice)
        assertEquals(TunerAdvice.NONE, FluteUiState(listening = Listening(index = 3, remark = StepMark.LONG, ended = true)).advice)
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

    @Test
    fun `the join key and the sponge read the caret`() {
        val tune = listOf(rest(HoldLength.QUARTER), note(62, HoldLength.QUARTER), note(64, HoldLength.QUARTER))
        assertEquals("no caret: the end", 3, FluteUiState(score = score(tune)).caretAt)
        assertFalse("after the rest", FluteUiState(score = score(tune), caret = 1).canJoin)
        assertTrue("after D", FluteUiState(score = score(tune), caret = 2).canJoin)
        assertTrue(FluteUiState(score = score(tune), caret = 1).eraseEnabled)
        assertFalse("nothing before the caret", FluteUiState(score = score(tune), caret = 0).eraseEnabled)
        assertTrue("a ♯♭ waiting at the start: the sponge drops it", FluteUiState(score = score(tune), caret = 0, signWaiting = true).eraseEnabled)
        assertTrue("a chosen step", FluteUiState(score = score(tune), caret = 1, selected = 0).eraseEnabled)
        assertFalse(FluteUiState(score = score(emptyList())).eraseEnabled)
        assertFalse("nothing before the caret to stick on", FluteUiState(score = score(tune), caret = 0).stickerKeyOn)
        assertTrue(FluteUiState(score = score(tune), caret = 1).stickerKeyOn)
    }

    /**
     * A state with [size] steps in each part ([chosen] writes: its [caret], its step [selected] and the ♯♭ [sign] are read), the
     * part that is not chosen given the opposite caret and choice, so a sponge that read it would say something else.
     */
    private fun twoParts(chosen: Part, size: Int, caret: Int?, selected: Int?, sign: Boolean): FluteUiState {
        val flute = List(size) { note(60 + it, HoldLength.QUARTER) }
        val piano = PianoPart.of(List(size) { PianoNote(Pitch.of(48 + it), PianoTime(it * PianoTime.PER_QUARTER), PianoTime(PianoTime.PER_QUARTER), Hand.LOWER) })
        val otherCaret = if (caret == 0) null else 0
        val otherSelected = if (selected == null) 0 else null
        val state = FluteUiState(score = score(flute).copy(piano = piano), writing = chosen, signWaiting = sign)
        return when (chosen) {
            Part.FLUTE -> state.copy(caret = caret, selected = selected, pianoCaret = otherCaret, pianoSelected = otherSelected)
            Part.PIANO -> state.copy(pianoCaret = caret, pianoSelected = selected, caret = otherCaret, selected = otherSelected)
        }
    }

    @Test
    fun `the sponge reads the chosen part's caret, chosen step and waiting sign, whichever part it is`() {
        // size, caret, chosen step, ♯♭ waiting -> on, "the chosen note", "the note before where the next note goes"
        data class Case(val what: String, val size: Int, val caret: Int?, val selected: Int?, val sign: Boolean, val on: Boolean, val chosen: Boolean, val before: Boolean)
        val cases = listOf(
            Case("the caret at the end", 3, null, null, false, on = true, chosen = false, before = false),
            Case("the caret after the last step, given", 3, 3, null, false, on = true, chosen = false, before = false),
            Case("the caret in the middle", 3, 2, null, false, on = true, chosen = false, before = true),
            Case("the caret at the start: nothing before it", 3, 0, null, false, on = false, chosen = false, before = true),
            Case("the caret at the start, a ♯♭ waiting: it drops it", 3, 0, null, true, on = true, chosen = false, before = true),
            Case("a chosen step, its caret after it", 3, 2, 1, false, on = true, chosen = true, before = false),
            Case("the first step chosen", 3, 1, 0, false, on = true, chosen = true, before = false),
            Case("nothing in the part", 0, null, null, false, on = false, chosen = false, before = false),
            Case("nothing in the part, a ♯♭ waiting", 0, null, null, true, on = false, chosen = false, before = false),
        )
        for (part in Part.entries) {
            for (case in cases) {
                val state = twoParts(part, case.size, case.caret, case.selected, case.sign)
                val what = "$part, ${case.what}"
                assertEquals("$what: on", case.on, state.eraseEnabled)
                assertEquals("$what: chosen", case.chosen, state.eraseChosen)
                assertEquals("$what: before the caret", case.before, state.eraseBeforeCaret)
            }
        }
    }

    @Test
    fun `the piano's caret is in range, and the end when it is not given`() {
        val piano = PianoPart.of(List(3) { PianoNote(Pitch.of(48 + it), PianoTime(it * PianoTime.PER_QUARTER), PianoTime(PianoTime.PER_QUARTER), Hand.LOWER) })
        val state = FluteUiState(score = Score(piano = piano))
        assertEquals("no caret: the end", 3, state.pianoCaretAt)
        assertEquals(0, state.copy(pianoCaret = 0).pianoCaretAt)
        assertEquals(2, state.copy(pianoCaret = 2).pianoCaretAt)
        assertEquals("kept in the part", 3, state.copy(pianoCaret = 9).pianoCaretAt)
        assertEquals("an empty piano has only its end", 0, FluteUiState().pianoCaretAt)
        assertEquals("the flute's own caret is not it", 3, state.copy(caret = 0).pianoCaretAt)
    }

    // ---- Your turn on the beat (since 2026-11-27) ----

    @Test
    fun `on the beat the animal stands at the tick's place, not the run's`() {
        val tune = listOf(note(60, HoldLength.HALF), note(62, HoldLength.QUARTER))
        val listening = Listening(index = 1)
        val ticked = FluteUiState(score = score(tune), listening = listening, beatPlace = Place(0, Duration(4)))
        assertEquals(0, ticked.animalIndex)
        assertEquals(Duration(4), ticked.animalAt)
        assertNull("the frames move no animal: no place of the tick's, none", ticked.copy(beatPlace = null).animalIndex)
        assertEquals(Duration.ZERO, ticked.copy(beatPlace = null).animalAt)
        assertNull("not listening: no tick's place", ticked.copy(listening = null).animalIndex)
    }

    @Test
    fun `on the beat the prompt names the first note through the count-in only`() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER))
        val countIn = Listening(index = 0, countIn = true)
        assertEquals(60, FluteUiState(score = score(tune), listening = countIn).promptPitch?.midi)
        assertNull("the tune has begun", FluteUiState(score = score(tune), listening = countIn.copy(countIn = false)).promptPitch?.midi)
        assertNull(
            "the sound is unclear: the line is the advice's",
            FluteUiState(score = score(tune), listening = countIn.copy(hearing = Hearing.QUIET_UNCLEAR)).promptPitch?.midi,
        )
    }

    @Test
    fun `on the beat the ring is on the animal's step, as in Play`() {
        val tune = listOf(note(60, HoldLength.QUARTER), note(62, HoldLength.QUARTER))
        val listening = Listening(index = 1)
        val ticked = FluteUiState(score = score(tune), listening = listening, beatPlace = Place(0, Duration.ZERO))
        assertEquals("the run's frames are at d, the tick still on c (the Gate 2 decision)", 0, ticked.litIndex)
        assertNull("the frames ring nothing: no place of the tick's, no ring", ticked.copy(beatPlace = null).litIndex)
        assertNull("none while the run finishes", ticked.copy(listening = listening.copy(finishing = true)).litIndex)
    }

    /** Through the lead-in (since 2026-11-28) the animal is on a stone: nothing says "play" before beat one. */
    @Test
    fun `on a stone nothing is ringed and the line still names the first note`() {
        val onStone = FluteUiState(
            score = score(lamb), listening = Listening(index = 1, countIn = true),
            beatPlace = Place(0, Duration.ZERO, stone = 2), beatLead = 4,
        )
        assertNull(onStone.litIndex)
        assertEquals("the first slot's, the rest lamb opens with", 0, onStone.animalIndex)
        assertEquals(2, onStone.animalStone)
        assertEquals(4, onStone.stones)
        assertEquals(71, onStone.promptPitch?.midi)
        val landed = onStone.copy(beatPlace = Place(0, Duration.ZERO))
        assertEquals("beat 1 lights the ring", 0, landed.litIndex)
        assertNull(landed.animalStone)
        assertEquals("the lead-in's room stays while the run's screen stands", 4, landed.stones)
    }

    @Test
    fun `no stones while the child writes`() {
        assertEquals(0, FluteUiState(score = score(lamb), beatLead = 4).stones)
        assertNull(FluteUiState(score = score(lamb), beatPlace = Place(0, Duration.ZERO, stone = 1)).animalStone)
    }

    /** Play counts in as a run does (since 2026-11-28): through its lead-in it is on a stone, and nothing says "play". */
    @Test
    fun `playing on a stone rings nothing, lights no key and names the first note`() {
        val onStone = FluteUiState(score = score(lamb), playing = Playing(0, stone = 2), beatLead = 4)
        assertNull(onStone.litIndex)
        assertNull(onStone.litLetter)
        assertFalse("lamb opens with a rest: its key is not lit on a stone", onStone.restLit)
        assertEquals(2, onStone.animalStone)
        assertEquals(0, onStone.animalIndex)
        assertEquals(4, onStone.stones)
        assertEquals(71, onStone.promptPitch?.midi)
        val landed = onStone.copy(playing = Playing(0))
        assertEquals(0, landed.litIndex)
        assertTrue(landed.restLit)
        assertNull(landed.animalStone)
        assertNull("the tune has begun", landed.promptPitch?.midi)
        assertEquals("the room stays while Play is on", 4, landed.stones)
        assertEquals("none once Play is over", 0, landed.copy(playing = null).stones)
    }

    @Test
    fun `often is the ended run's line`() {
        assertEquals(Often.LATE, FluteUiState(listening = Listening(index = null, often = Often.LATE)).often)
        assertNull(FluteUiState(listening = Listening(index = 0)).often)
        assertNull(FluteUiState().often)
    }

    @Test
    fun `the tick is on and nothing was heard instead until a run says`() {
        assertTrue(FluteUiState().tick)
        assertTrue(FluteUiState().heardInstead.isEmpty())
        assertNull(FluteUiState().beatPlace)
    }
}
