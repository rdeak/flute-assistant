// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.data.musicxml.MusicXmlReader
import hr.bertlab.fluteassistant.data.musicxml.MusicXmlWriter
import hr.bertlab.fluteassistant.domain.edit.HoldLength
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.ScoreWriter
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.perform.PlayAsk
import hr.bertlab.fluteassistant.domain.perform.Playback
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.Hand.LOWER
import hr.bertlab.fluteassistant.domain.score.Hand.UPPER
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
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The keys write the piano (spec `2026-12-08-flute-piano-design.md`, "Writing it (stage 2)"; plan
 * `2026-12-09-flute-piano-write-it.md`, Task 4): with 🎹 chosen, the keys, the sponge and a tap on a piano step go to the
 * piano's writer, its sound is the piano's, every change is saved, and whatever takes the tab leaves no piano note sounding.
 * The knob is at 120 (a quarter is 500 ms).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FlutePianoWritingTest : FluteVmTestBase() {

    private val tune = score(n(60, 4), n(62, 4), n(64, 4))

    private fun key(midi: Int, hand: Hand, start: Int, length: Int) = PianoNote(Pitch.of(midi), PianoTime(start), PianoTime(length), hand)

    /** A chord (C4 a quarter over C3 a half), then E3 a quarter: two steps. */
    private val chord = PianoPart.of(listOf(key(60, UPPER, 0, 48), key(48, LOWER, 0, 96), key(52, LOWER, 96, 48)))

    private val FluteViewModel.now: FluteUiState get() = state.value

    private fun hold(length: HoldLength): Long = Playback.durationMs(length.duration, ScoreWriter.WRITING_PULSE)

    /** A model on [tune] with the piano chosen. */
    private fun TestScope.pianoChosen(tune: Score = this@FlutePianoWritingTest.tune): FluteViewModel =
        loaded(tune).also { it.onPart(Part.PIANO) }

    @Test
    fun `with the piano chosen a key sounds the piano while held and writes it, and the flute's line stays`() = runTest(dispatcher) {
        val vm = pianoChosen()
        vm.onKeyPressed(0) // C3
        assertEquals(listOf(PlayAsk.PianoOn(48)), tonePlayer.pianoAsked.last())
        assertEquals(setOf(48), tonePlayer.pianoSounding)
        assertNull("the flute is silent", tonePlayer.sounding)
        assertNull(vm.now.held)
        assertEquals(48, vm.now.pianoHeld?.midi)
        assertEquals(0, vm.now.litLetter)
        after(500)
        vm.onKeyReleased(0)
        assertNull(vm.now.pianoHeld)
        after(ScoreWriter.HOLD_REJOIN_MS) // a let-go key rings the rejoin window out (the review of stage 2)
        assertEquals(listOf(PlayAsk.PianoOff(48)), tonePlayer.pianoAsked.last())
        assertTrue(tonePlayer.pianoSounding.isEmpty())
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48))), vm.now.score.piano)
        assertEquals(tune.measures, vm.now.score.measures)
        assertEquals(tune.line.items, vm.now.score.line.items)
    }

    @Test
    fun `a finger that bounces on a piano key holds one sound, struck once`() = runTest(dispatcher) {
        // The touch screen can split a held press in two: the writer goes on with the hold (the rejoin window), and the
        // piano must not strike the note again (the review of stage 2). Let go, it rings the window out, then stops.
        val vm = pianoChosen()
        vm.onKeyPressed(0) // C3
        val asked = tonePlayer.pianoAsked.size
        after(300)
        vm.onKeyReleased(0)
        after(ScoreWriter.HOLD_REJOIN_MS / 2)
        assertEquals("still ringing within the window", setOf(48), tonePlayer.pianoSounding)
        vm.onKeyPressed(0)
        assertEquals("struck once", asked, tonePlayer.pianoAsked.size)
        assertEquals(setOf(48), tonePlayer.pianoSounding)
        after(300)
        vm.onKeyReleased(0)
        assertEquals(setOf(48), tonePlayer.pianoSounding)
        after(ScoreWriter.HOLD_REJOIN_MS)
        assertEquals(listOf(PlayAsk.PianoOff(48)), tonePlayer.pianoAsked.last())
        assertTrue(tonePlayer.pianoSounding.isEmpty())
        assertEquals(1, vm.now.score.piano.notes.size)
        assertEquals(1, logger.events("flute.piano_rejoin").size)
    }

    @Test
    fun `a piano key let go and another pressed in the window stops the first as the second sounds`() = runTest(dispatcher) {
        val vm = pianoChosen()
        vm.onKeyPressed(0) // C3
        after(300)
        vm.onKeyReleased(0)
        after(ScoreWriter.HOLD_REJOIN_MS / 2)
        vm.onKeyPressed(2) // E3
        assertEquals(listOf(PlayAsk.PianoOff(48), PlayAsk.PianoOn(52)), tonePlayer.pianoAsked.last())
        assertEquals(setOf(52), tonePlayer.pianoSounding)
    }

    @Test
    fun `a piano key let go stops at once when something else takes the sound`() = runTest(dispatcher) {
        val vm = pianoChosen()
        vm.onKeyPressed(0)
        after(300)
        vm.onKeyReleased(0)
        vm.onPart(Part.FLUTE)
        assertTrue("silent at once", tonePlayer.pianoSounding.isEmpty())
        val asked = tonePlayer.pianoAsked.size
        after(ScoreWriter.HOLD_REJOIN_MS * 2)
        assertEquals("no late stop after it", asked, tonePlayer.pianoAsked.size)
        vm.onPart(Part.PIANO)
        vm.onKeyPressed(0)
        after(300)
        vm.onKeyReleased(0)
        vm.togglePlayback()
        runCurrent()
        assertFalse("Play's piano is not stopped by the key's late stop", logger.events("flute.play").isEmpty())
        val playing = tonePlayer.pianoAsked.size
        after(ScoreWriter.HOLD_REJOIN_MS)
        assertTrue("nothing of the key's after Play began", tonePlayer.pianoAsked.drop(playing).none { it == listOf(PlayAsk.PianoOff(48)) })
    }

    @Test
    fun `a press over a held piano key ends it with its length, and the old key stops sounding in the same moment`() = runTest(dispatcher) {
        val vm = pianoChosen()
        vm.onKeyPressed(0)
        after(500)
        vm.onKeyPressed(2) // E3 over the C3 held
        assertEquals(listOf(PlayAsk.PianoOff(48), PlayAsk.PianoOn(52)), tonePlayer.pianoAsked.last())
        assertEquals(setOf(52), tonePlayer.pianoSounding)
        assertEquals(key(48, LOWER, 0, 48), vm.now.score.piano.notes.first())
        assertEquals(500L, logger.events("flute.piano_note").single()["heldMs"])
        vm.onKeyReleased(0) // the first finger lifts: it holds nothing now
        assertEquals(setOf(52), tonePlayer.pianoSounding)
        after(200)
        vm.onKeyReleased(2)
        after(ScoreWriter.HOLD_REJOIN_MS) // a let-go key rings the rejoin window out (the review of stage 2)
        assertTrue(tonePlayer.pianoSounding.isEmpty())
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48), key(52, LOWER, 48, 24))), vm.now.score.piano)
    }

    @Test
    fun `a screen reader's piano key is a quarter note`() = runTest(dispatcher) {
        val vm = pianoChosen()
        vm.onKeyActivated(4) // G3
        assertEquals(setOf(55), tonePlayer.pianoSounding)
        after(ScoreWriter.TAP_MS)
        assertTrue(tonePlayer.pianoSounding.isEmpty())
        vm.onRestActivated()
        after(ScoreWriter.TAP_MS)
        assertNull(vm.now.pianoHeld)
        assertEquals(PianoPart.of(listOf(key(55, LOWER, 0, 48)), PianoTime(96)), vm.now.score.piano)
    }

    @Test
    fun `a screen reader's piano rest activated again adds another quarter`() = runTest(dispatcher) {
        val vm = pianoChosen()
        vm.onKeyActivated(4) // G3
        after(ScoreWriter.TAP_MS)
        vm.onRestActivated()
        after(ScoreWriter.TAP_MS)
        after(1_000) // far past the window: the second activation is a hold of its own (2026-12-13)
        vm.onRestActivated()
        after(ScoreWriter.TAP_MS)
        assertNull(vm.now.pianoHeld)
        assertEquals(PianoPart.of(listOf(key(55, LOWER, 0, 48)), PianoTime(144)), vm.now.score.piano)
    }

    @Test
    fun `every piano change is saved, and a book with only a piano comes back in a new model`() = runTest(dispatcher) {
        val vm = pianoChosen(Score())
        vm.onKeyPressed(0)
        assertEquals("saved as the key goes down", 1, store.scores[0].piano.notes.size)
        after(500)
        vm.onKeyReleased(0)
        vm.onOctave(4)
        vm.onKeyPressed(2) // E4
        after(hold(HoldLength.HALF))
        vm.onKeyReleased(2)
        vm.onRestPressed()
        after(500)
        vm.onRestReleased()
        val written = PianoPart.of(listOf(key(48, LOWER, 0, 48), key(64, UPPER, 48, 96)), PianoTime(192))
        assertEquals(written, vm.now.score.piano)
        assertEquals(written, store.scores[0].piano)
        vm.onPianoStepTapped(1)
        vm.eraseLast() // E4 made a silence
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48)), PianoTime(192)), store.scores[0].piano)
        // As the file stores it: read back, the same piano, and no flute.
        val back = MusicXmlReader.read(MusicXmlWriter.write(store.scores[0]))
        assertEquals(store.scores[0].piano, back.piano)
        assertTrue(back.line.items.isEmpty())
        val again = viewModel().also { runCurrent() }
        assertEquals(store.scores[0].piano, again.now.score.piano)
        assertTrue(again.now.hasPiano)
        assertTrue(again.now.isEmpty)
        assertEquals(Part.FLUTE, again.now.writing)
    }

    @Test
    fun `a tapped piano step sounds each of its notes for its length at the knob's speed`() = runTest(dispatcher) {
        val vm = pianoChosen(tune.copy(piano = chord))
        vm.onPianoStepTapped(0)
        assertEquals(setOf(PlayAsk.PianoOn(48), PlayAsk.PianoOn(60)), tonePlayer.pianoAsked.last().toSet())
        assertEquals(setOf(48, 60), tonePlayer.pianoSounding)
        assertEquals(0, vm.now.pianoSelected)
        after(499)
        assertEquals(setOf(48, 60), tonePlayer.pianoSounding)
        after(1)
        assertEquals("C4 is a quarter", setOf(48), tonePlayer.pianoSounding)
        after(500)
        assertTrue("C3 a half", tonePlayer.pianoSounding.isEmpty())
        assertNull("no flute note", tonePlayer.sounding)
        // A key silences a tapped step first.
        vm.onPianoStepTapped(1)
        vm.onPianoStepTapped(0)
        assertEquals(setOf(48, 60), tonePlayer.pianoSounding)
        vm.onKeyPressed(4)
        assertEquals(setOf(55), tonePlayer.pianoSounding)
        after(200)
        vm.onKeyReleased(4)
        after(2000)
        assertTrue(tonePlayer.pianoSounding.isEmpty())
    }

    @Test
    fun `the toggle tapped under a held piano key ends it, and nothing rings on`() = runTest(dispatcher) {
        val vm = pianoChosen()
        vm.onKeyPressed(0)
        after(500)
        vm.onPart(Part.FLUTE)
        assertNull(vm.now.pianoHeld)
        assertTrue(tonePlayer.pianoSounding.isEmpty())
        assertNull(tonePlayer.sounding)
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48))), vm.now.score.piano)
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48))), store.scores[0].piano)
        vm.onKeyReleased(0) // the finger lifts: nothing more
        assertEquals(tune.line.items, vm.now.score.line.items)
        // The next key writes the flute.
        vm.onKeyPressed(2)
        after(200)
        vm.onKeyReleased(2)
        assertEquals(64, (vm.now.score.line.items.last() as Sounding).midi)
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48))), vm.now.score.piano)
        assertTrue(tonePlayer.pianoSounding.isEmpty())
    }

    @Test
    fun `the tab left, the speed panel, a book or Listen to me leave no piano note sounding`() = runTest(dispatcher) {
        val takes: List<Pair<String, FluteViewModel.() -> Unit>> = listOf(
            "leave" to { leaveTab() },
            "speed" to { openSpeed() },
            "book" to {
                openSlots()
                openBook(1)
            },
            "listen" to { startListening() },
        )
        for ((what, take) in takes) {
            for (tapped in listOf(false, true)) {
                settings.openBook = 0
                tonePlayer.pianoSounding.clear()
                var soundingAtHush: Set<Int>? = null
                tonePlayer.onHush = { soundingAtHush = tonePlayer.pianoSounding.toSet() }
                val vm = pianoChosen(tune.copy(piano = chord))
                vm.enterTab()
                if (tapped) vm.onPianoStepTapped(0) else vm.onKeyPressed(0)
                assertTrue("$what $tapped", tonePlayer.pianoSounding.isNotEmpty())
                vm.take()
                runCurrent()
                assertTrue("$what, tapped $tapped: ${tonePlayer.pianoSounding}", tonePlayer.pianoSounding.isEmpty())
                assertNull("$what $tapped", vm.now.pianoHeld)
                if (what == "listen") {
                    assertTrue(vm.now.isListening)
                    assertEquals("silent before the microphone opens, tapped $tapped", emptySet<Int>(), soundingAtHush)
                    vm.stopRun()
                }
                after(3000)
                assertTrue("$what, tapped $tapped: nothing struck after", tonePlayer.pianoSounding.isEmpty())
            }
        }
    }

    @Test
    fun `an erase from a sponge held since before the toggle changes neither part`() = runTest(dispatcher) {
        // The sponge's repeat carries the part its hold began under: a tick that comes after 🪈 was tapped (the frame
        // before the key is drawn anew) must not take the flute's last note, nor the other way round.
        val vm = pianoChosen(tune.copy(piano = PianoPart.of(chord.notes, PianoTime(240))))
        val piano = vm.now.score.piano
        vm.onPart(Part.FLUTE)
        vm.eraseLast(Part.PIANO)
        assertEquals(tune.line.items, vm.now.score.line.items)
        assertEquals(piano, vm.now.score.piano)
        vm.onPart(Part.PIANO)
        vm.eraseLast(Part.FLUTE)
        assertEquals(tune.line.items, vm.now.score.line.items)
        assertEquals(piano, vm.now.score.piano)
        vm.eraseLast(Part.PIANO)
        assertEquals(piano.steps.size - 1, vm.now.score.piano.steps.size)
    }

    @Test
    fun `a piano sponge press that drops a waiting sign erases nothing and ends its hold`() = runTest(dispatcher) {
        // As the flute's (since 2026-12-10): a hold that began by cancelling goes no further, and the next press erases.
        val vm = pianoChosen(tune.copy(piano = PianoPart.of(chord.notes, PianoTime(240))))
        val piano = vm.now.score.piano
        vm.onSign()
        assertFalse("the press only dropped the sign, so its hold stops", vm.eraseLast(Part.PIANO))
        assertFalse(vm.now.signWaiting)
        assertEquals(piano, vm.now.score.piano)
        assertTrue("the next press erases", vm.eraseLast(Part.PIANO))
        assertEquals(piano.steps.size - 1, vm.now.score.piano.steps.size)
        assertTrue("a hold of it repeats", vm.eraseLast(Part.PIANO))
    }

    @Test
    fun `the sponge on a chosen silence stores nothing and logs no erase, and the choice goes`() = runTest(dispatcher) {
        val part = PianoPart.of(listOf(key(60, UPPER, 0, 48), key(64, UPPER, 96, 48)))
        val vm = pianoChosen(tune.copy(piano = part))
        assertTrue(vm.now.score.piano.steps[1].notes.isEmpty())
        vm.onPianoStepTapped(1)
        assertEquals(1, vm.now.pianoSelected)
        val untouched = Score()
        store.scores[0] = untouched
        vm.eraseLast()
        assertNull(vm.now.pianoSelected)
        assertEquals(part, vm.now.score.piano)
        assertSame("nothing stored", untouched, store.scores[0])
        assertTrue(logger.events("flute.piano_erase").isEmpty())
        assertEquals(null to "erase", logger.events("flute.piano_select").last().let { it["index"] to it["reason"] })
    }

    @Test
    fun `a file's piano with one step changed reads back from its book as it was stored`() = runTest(dispatcher) {
        // The review of stage 2: the round trip was tested on pianos the keys write, not on one as a file brings it.
        // Triplet eighths, a chord in both hands, F4 alone, G2 tied over the bar line, and a silence to the end.
        val part = PianoPart.of(
            listOf(
                key(72, UPPER, 0, 16), key(74, UPPER, 16, 16), key(76, UPPER, 32, 16),
                key(64, UPPER, 48, 48), key(67, UPPER, 48, 48), key(48, LOWER, 48, 48),
                key(65, UPPER, 96, 48),
                key(43, LOWER, 144, 96),
            ),
            PianoTime(384),
        )
        val vm = pianoChosen(tune.copy(piano = part))
        val f4 = vm.now.score.piano.steps.indexOfFirst { it.start == PianoTime(96) }
        vm.onPianoStepTapped(f4)
        vm.onKeyPressed(1) // D3 in its place
        after(hold(HoldLength.QUARTER))
        vm.onKeyReleased(1)
        val stored = store.scores[0]
        assertEquals(key(50, LOWER, 96, 48), stored.piano.notes.single { it.start == PianoTime(96) })
        assertEquals("no other note moved", part.notes.filter { it.start != PianoTime(96) }, stored.piano.notes.filter { it.start != PianoTime(96) })
        assertEquals(PianoTime(384), stored.piano.end)
        val back = MusicXmlReader.read(MusicXmlWriter.write(stored))
        assertEquals(stored.piano, back.piano)
        assertEquals(stored.line.items, back.line.items)
    }

    @Test
    fun `the sponge held wipes the piano step by step, and the book is then a book with no piano`() = runTest(dispatcher) {
        val vm = pianoChosen(tune.copy(piano = PianoPart.of(chord.notes, PianoTime(240))))
        assertEquals(3, vm.now.score.piano.steps.size)
        assertTrue(vm.now.eraseEnabled)
        repeat(3) { vm.eraseLast() }
        assertEquals(listOf(2, 1, 0), logger.events("flute.piano_erase").map { it["left"] })
        assertTrue(vm.now.score.piano.isEmpty)
        assertFalse(vm.now.eraseEnabled)
        vm.eraseLast()
        assertEquals(3, logger.events("flute.piano_erase").size)
        assertEquals(tune.line.items, vm.now.score.line.items)
        val stored = store.scores[0]
        assertEquals(MusicXmlWriter.write(tune.copy(tempo = stored.tempo)), MusicXmlWriter.write(stored))
        vm.onPart(Part.FLUTE)
        assertTrue("the flute's own sponge", vm.now.eraseEnabled)
        assertEquals(tune.line.items, vm.now.score.line.items)
    }

    @Test
    fun `the piano's octave and the flute's are kept apart, C3 to B3 first`() = runTest(dispatcher) {
        val vm = loaded(Score())
        assertEquals(1, vm.now.keysOctave)
        vm.onOctave(2)
        vm.onPart(Part.PIANO)
        assertEquals(3, vm.now.pianoOctave)
        assertEquals(3, vm.now.keysOctave)
        vm.onOctave(5)
        assertEquals(5, vm.now.keysOctave)
        assertEquals(2, vm.now.octave)
        vm.onOctave(1) // not the piano's
        vm.onOctave(5) // the chosen one again
        assertEquals(5, vm.now.keysOctave)
        assertEquals(listOf(5), logger.events("flute.piano_octave").map { it["octave"] })
        assertEquals(listOf(2), logger.events("flute.octave").map { it["octave"] })
        vm.onKeyActivated(6) // B5
        after(ScoreWriter.TAP_MS)
        assertEquals(83, vm.now.score.piano.notes.single().pitch.midi)
        vm.onPart(Part.FLUTE)
        assertEquals(2, vm.now.keysOctave)
        vm.onKeyActivated(0) // c²
        after(ScoreWriter.TAP_MS)
        assertEquals(72, (vm.now.score.line.items.single() as Sounding).midi)
        vm.onPart(Part.PIANO)
        assertEquals("kept while the flute was chosen", 5, vm.now.keysOctave)
    }

    @Test
    fun `another book, a placed file or a new beat under the piano, and the next key writes into that tune's piano`() = runTest(dispatcher) {
        val second = Score(piano = PianoPart.of(listOf(key(72, UPPER, 0, 96))))
        store.scores[1] = second
        val vm = pianoChosen(tune.copy(piano = chord))
        vm.onSign()
        assertTrue(vm.now.signWaiting)
        vm.onPianoStepTapped(1)
        vm.openSlots()
        vm.openBook(1)
        assertFalse(vm.now.signWaiting)
        assertNull(vm.now.pianoSelected)
        assertEquals(Part.PIANO, vm.now.writing)
        vm.onKeyPressed(0)
        after(500)
        vm.onKeyReleased(0)
        val written = PianoPart.of(listOf(key(72, UPPER, 0, 96), key(48, LOWER, 96, 48)))
        assertEquals(written, vm.now.score.piano)
        assertEquals(written, store.scores[1].piano)
        assertEquals(chord, store.scores[0].piano)

        // A file placed in the open book (1, since 2026-12-10 a file goes into the open slot): its piano, the next key at its end.
        val file = score(n(67, 4)).copy(piano = PianoPart.of(listOf(key(43, LOWER, 0, 192))))
        vm.onPianoStepTapped(0)
        inbox.offer(Opened.Tune(file))
        runCurrent()
        assertNull(vm.now.pianoSelected)
        vm.onKeyActivated(1) // D3
        after(ScoreWriter.TAP_MS)
        assertEquals(PianoPart.of(listOf(key(43, LOWER, 0, 192), key(50, LOWER, 192, 48))), vm.now.score.piano)
        assertEquals(vm.now.score.piano, store.scores[1].piano)

        // A new beat: the piano as it was, the next key at its end.
        metronome.update { it.copy(timeSignature = TimeSignature.THREE_FOUR) }
        runCurrent()
        assertEquals(TimeSignature.THREE_FOUR, vm.now.score.time)
        vm.onKeyActivated(2) // E3
        after(ScoreWriter.TAP_MS)
        assertEquals(
            PianoPart.of(listOf(key(43, LOWER, 0, 192), key(50, LOWER, 192, 48), key(52, LOWER, 240, 48))),
            vm.now.score.piano,
        )
    }

    @Test
    fun `Play and Listen to me with the piano chosen run as before, and the piano stays chosen after`() = runTest(dispatcher) {
        val flute = loaded(tune)
        flute.togglePlayback()
        advanceUntilIdle()
        val fluteMoments = tonePlayer.moments.toList()
        val flutePlay = logger.events("flute.play").single().fields
        tonePlayer.moments.clear()

        val vm = pianoChosen()
        vm.togglePlayback()
        assertTrue(vm.now.isPlaying)
        advanceUntilIdle()
        assertFalse(vm.now.isPlaying)
        assertEquals(fluteMoments, tonePlayer.moments)
        assertEquals(flutePlay, logger.events("flute.play").last().fields)
        assertTrue(tonePlayer.pianoAsked.isEmpty())
        assertEquals(Part.PIANO, vm.now.writing)
        vm.startListening()
        runCurrent()
        assertTrue(vm.now.isListening)
        vm.stopRun()
        assertEquals(Part.PIANO, vm.now.writing)
        // The keys still write the piano.
        vm.onKeyActivated(0)
        after(ScoreWriter.TAP_MS)
        assertEquals(PianoPart.of(listOf(key(48, LOWER, 0, 48))), vm.now.score.piano)
    }

    @Test
    fun `the piano's events are logged`() = runTest(dispatcher) {
        val vm = pianoChosen(Score())
        assertEquals("piano", logger.events("flute.part").single()["part"])
        vm.onOctave(4)
        assertEquals(4, logger.events("flute.piano_octave").single()["octave"])
        vm.onSign()
        assertEquals(true, logger.events("flute.piano_sign").single()["waiting"])
        vm.onKeyPressed(0) // C♯4
        after(500)
        vm.onKeyReleased(0)
        after(30)
        vm.onKeyPressed(0) // a bounce goes on with it
        val rejoin = logger.events("flute.piano_rejoin").single()
        assertEquals(61, rejoin["midi"])
        assertEquals(30L, rejoin["gapMs"])
        after(100)
        vm.onKeyReleased(0)
        val note = logger.events("flute.piano_note").first()
        assertEquals(mapOf("midi" to 61, "heldMs" to 500L, "length" to HoldLength.QUARTER, "added" to true, "replaced" to false), note.fields)
        vm.onRestPressed()
        after(500)
        vm.onRestReleased()
        assertEquals(
            mapOf("heldMs" to 500L, "length" to HoldLength.QUARTER, "added" to true, "replaced" to false),
            logger.events("flute.piano_rest").single().fields,
        )

        vm.onPianoStepTapped(0)
        vm.onKeyPressed(2) // E4 on the chosen step
        after(200)
        vm.onKeyReleased(2)
        assertEquals(true, logger.events("flute.piano_note").last()["replaced"])
        vm.onPianoStepTapped(0)
        vm.onRestPressed() // the chosen step made silent at once
        after(200)
        vm.onRestReleased()
        assertEquals(
            mapOf("added" to false, "replaced" to true),
            logger.events("flute.piano_rest").last().fields.filterKeys { it == "added" || it == "replaced" },
        )
        vm.onKeyActivated(4) // G4 at the end: the second step
        after(ScoreWriter.TAP_MS)
        vm.onPianoStepTapped(1)
        vm.eraseLast()
        assertEquals(true, logger.events("flute.piano_erase").single()["selected"])
        vm.eraseLast()
        assertEquals(false, logger.events("flute.piano_erase").last()["selected"])
        assertEquals(0, logger.events("flute.piano_erase").last()["left"])
        vm.onSign()
        vm.eraseLast()
        assertEquals("erase", logger.events("flute.piano_sign_cancel").single()["reason"])
        vm.onKeyActivated(0) // a step to choose
        after(ScoreWriter.TAP_MS)
        vm.onPianoStepTapped(0)
        vm.onStageTapped()
        vm.onSign()
        vm.onPianoStepTapped(0)
        vm.onPart(Part.FLUTE)
        assertEquals("part", logger.events("flute.piano_sign_cancel").last()["reason"])
        assertEquals(
            listOf(0 to "tap", null to "key", 0 to "tap", null to "rest", 1 to "tap", null to "erase", 0 to "tap", null to "tap", 0 to "tap", null to "part"),
            logger.events("flute.piano_select").map { it["index"] to it["reason"] },
        )
        assertEquals(listOf("piano", "flute"), logger.events("flute.part").map { it["part"] })
        assertTrue("the flute's own events stay the flute's", logger.events("flute.note").isEmpty() && logger.events("flute.select").isEmpty())
    }
}
