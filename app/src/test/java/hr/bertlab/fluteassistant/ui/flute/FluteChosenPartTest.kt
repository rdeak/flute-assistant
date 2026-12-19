// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.flute

import hr.bertlab.fluteassistant.audio.metronome.BeatEvent
import hr.bertlab.fluteassistant.audio.metronome.ClickHold
import hr.bertlab.fluteassistant.audio.metronome.ClickEvent
import hr.bertlab.fluteassistant.audio.metronome.MetronomePlayer
import hr.bertlab.fluteassistant.domain.edit.Part
import hr.bertlab.fluteassistant.domain.edit.Sticker
import hr.bertlab.fluteassistant.domain.flute.ChosenPart
import hr.bertlab.fluteassistant.domain.flute.Often
import hr.bertlab.fluteassistant.domain.flute.Opened
import hr.bertlab.fluteassistant.domain.flute.Refusal
import hr.bertlab.fluteassistant.domain.metronome.BeatStrength
import hr.bertlab.fluteassistant.domain.metronome.MetronomeConfig
import hr.bertlab.fluteassistant.domain.metronome.TimeSignature
import hr.bertlab.fluteassistant.domain.listen.TestFrames.framesFor
import hr.bertlab.fluteassistant.domain.listen.TestFrames.silent
import hr.bertlab.fluteassistant.domain.perform.Holds
import hr.bertlab.fluteassistant.domain.perform.Performance
import hr.bertlab.fluteassistant.domain.perform.PlayAsk
import hr.bertlab.fluteassistant.domain.perform.Pulse
import hr.bertlab.fluteassistant.domain.perform.TimedHold
import hr.bertlab.fluteassistant.domain.perform.Timetable
import hr.bertlab.fluteassistant.domain.score.Articulation
import hr.bertlab.fluteassistant.domain.score.Breath
import hr.bertlab.fluteassistant.domain.score.Duration
import hr.bertlab.fluteassistant.domain.score.Hand
import hr.bertlab.fluteassistant.domain.score.Marks
import hr.bertlab.fluteassistant.domain.score.PianoNote
import hr.bertlab.fluteassistant.domain.score.PianoPart
import hr.bertlab.fluteassistant.domain.score.PianoTime
import hr.bertlab.fluteassistant.domain.score.Pitch
import hr.bertlab.fluteassistant.domain.score.Score
import hr.bertlab.fluteassistant.domain.score.Sounding
import hr.bertlab.fluteassistant.domain.score.n
import hr.bertlab.fluteassistant.domain.score.s
import hr.bertlab.fluteassistant.domain.score.score
import hr.bertlab.fluteassistant.fakes.FakeMetronomePlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The part a child chooses on the flute's first screen, in the view model (since 2026-12-15, spec
 * `2026-12-15-flute-play-a-part-design.md`, "Choosing it", "What keeps and what clears the part"): the long press and the
 * drag move it, the lift logs it, the ✕ and a new tune clear it, and writing moves it with its notes. Its rule is
 * `ChosenPart` and `PartEdit`; this is the wiring.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FluteChosenPartTest : FluteVmTestBase() {

    /** Eight quarters, c d e f g a b c: two bars of 4/4. */
    private val eight = score(n(60, 4), n(62, 4), n(64, 4), n(65, 4), n(67, 4), n(69, 4), n(71, 4), n(72, 4))

    private val FluteViewModel.part: ChosenPart? get() = state.value.chosenPart

    private val FluteViewModel.line get() = state.value.score.line.items

    /** The letter key [key] (0 = C), held [ms] of the test's time, as a finger writes a note. */
    private fun TestScope.write(vm: FluteViewModel, key: Int, ms: Long = 500) {
        vm.onKeyPressed(key)
        after(ms)
        vm.onKeyReleased(key)
    }

    private fun clears() = logger.events("flute.part_clear").map { it["reason"] }

    @Test
    fun `a hold and a drag choose a part, and the lift logs it once`() = runTest(dispatcher) {
        val vm = loaded(eight)
        assertNull(vm.part)
        vm.onPartMove(5, 5)
        assertEquals(ChosenPart(5, 5), vm.part)
        vm.onPartMove(5, 7)
        assertEquals(ChosenPart(5, 7), vm.part)
        vm.onPartMove(5, 3)
        assertEquals(ChosenPart(3, 5), vm.part)
        assertTrue("the band follows the finger and says nothing", logger.events("flute.part_choose").isEmpty())
        vm.onPartSettled(PartHow.HOLD)
        assertEquals(mapOf("from" to 3, "to" to 5, "how" to "hold"), logger.events("flute.part_choose").single().fields)
        vm.onPartMove(5, 6)
        vm.onPartSettled(PartHow.HANDLE)
        assertEquals(mapOf("from" to 5, "to" to 6, "how" to "handle"), logger.events("flute.part_choose").last().fields)
    }

    @Test
    fun `a drag past the line's ends keeps the part inside it, and a lift with no part logs nothing`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartSettled(PartHow.HOLD)
        assertTrue(logger.events("flute.part_choose").isEmpty())
        vm.onPartMove(6, 40)
        assertEquals(ChosenPart(6, 7), vm.part)
        vm.onPartMove(6, -3)
        assertEquals(ChosenPart(0, 6), vm.part)
    }

    @Test
    fun `the clear key clears the part and says so`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartClear()
        assertTrue("no part: no line", logger.events("flute.part_clear").isEmpty())
        vm.onPartMove(2, 4)
        vm.onPartClear()
        assertNull(vm.part)
        assertEquals(mapOf("reason" to "x"), logger.events("flute.part_clear").single().fields)
    }

    @Test
    fun `the screen reader's from and to choose and log at once`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartFrom(2)
        assertEquals("with no part, from here is the one step", ChosenPart(2, 2), vm.part)
        assertEquals(mapOf("from" to 2, "to" to 2, "how" to "reader"), logger.events("flute.part_choose").last().fields)
        vm.onPartTo(5)
        assertEquals("to here, from the part's first", ChosenPart(2, 5), vm.part)
        assertEquals(mapOf("from" to 2, "to" to 5, "how" to "reader"), logger.events("flute.part_choose").last().fields)
        vm.onPartFrom(4)
        assertEquals("from here, to the part's last", ChosenPart(4, 5), vm.part)
        assertEquals(mapOf("from" to 4, "to" to 5, "how" to "reader"), logger.events("flute.part_choose").last().fields)
        vm.onPartTo(1)
        assertEquals("a reversed range is the same part", ChosenPart(1, 4), vm.part)
        assertEquals(mapOf("from" to 1, "to" to 4, "how" to "reader"), logger.events("flute.part_choose").last().fields)
        assertEquals(4, logger.events("flute.part_choose").size)
        vm.onPartClear()
        vm.onPartTo(6)
        assertEquals("with no part, to here is the one step", ChosenPart(6, 6), vm.part)
    }

    @Test
    fun `nothing chooses while the tune runs, or on the writing screen`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartMove(2, 3)
        vm.togglePlayback()
        runCurrent()
        assertTrue(vm.state.value.isPlaying)
        vm.onPartMove(0, 7)
        vm.onPartFrom(5)
        vm.onPartTo(6)
        vm.onPartSettled(PartHow.HOLD)
        vm.onPartClear()
        assertEquals("a run leaves the part as it was", ChosenPart(2, 3), vm.part)
        vm.stopRun()
        runCurrent()
        vm.startListening()
        runCurrent()
        assertTrue(vm.state.value.isListening)
        vm.onPartMove(0, 7)
        vm.onPartClear()
        assertEquals(ChosenPart(2, 3), vm.part)
        vm.stopRun()
        runCurrent()

        vm.openWriting(Part.FLUTE)
        vm.onPartMove(0, 7)
        vm.onPartFrom(5)
        vm.onPartTo(6)
        vm.onPartSettled(PartHow.HANDLE)
        vm.onPartClear()
        assertEquals("the writing screen is not the first", ChosenPart(2, 3), vm.part)
        vm.closeWriting(WriteDone.OK)

        vm.openSpeed()
        vm.onPartMove(0, 7)
        vm.onPartClear()
        assertEquals("nor is the speed panel", ChosenPart(2, 3), vm.part)
        vm.closeSpeed()

        assertTrue("none of it was logged", logger.events("flute.part_choose").isEmpty() && logger.events("flute.part_clear").isEmpty())
        vm.onPartMove(0, 7)
        assertEquals("back on the first screen it chooses again", ChosenPart(0, 7), vm.part)
    }

    @Test
    fun `the part stays through Play, Stop, the speed panel, a new beat and writing`() = runTest(dispatcher) {
        // A whole note in the part's middle, which 3/4 cuts across a bar line: the line still has the same steps.
        val tune = score(n(60, 4), n(62, 4), n(64, 4), n(65, 4), n(67, 16), n(69, 4), n(71, 4), n(72, 4))
        val vm = loaded(tune)
        val part = ChosenPart(3, 5)
        vm.onPartMove(3, 5)

        vm.togglePlayback()
        runCurrent()
        assertEquals("Play", part, vm.part)
        vm.onNap(Part.FLUTE)
        assertEquals("a nap", part, vm.part)
        vm.stopRun()
        runCurrent()
        assertEquals("Stop", part, vm.part)
        vm.togglePlayback()
        runCurrent()
        advanceTimeBy(30_000)
        runCurrent()
        assertEquals("the tune ended by itself", 1, logger.events("flute.play_done").size)
        assertFalse(vm.state.value.isPlaying)
        assertEquals("the tune's end", part, vm.part)

        vm.openSpeed()
        assertEquals("the speed panel", part, vm.part)
        vm.closeSpeed()

        vm.setTimeSignature(TimeSignature.THREE_FOUR)
        runCurrent()
        assertEquals(TimeSignature.THREE_FOUR, vm.state.value.score.time)
        assertEquals("the beat's bars cut no step", tune.line.items, vm.line)
        assertEquals("a new beat", part, vm.part)

        vm.openWriting(Part.FLUTE)
        assertEquals("writing", part, vm.part)
        vm.closeWriting(WriteDone.OK)
        assertEquals("and back", part, vm.part)
        assertTrue(logger.events("flute.part_clear").isEmpty())
    }

    @Test
    fun `another slot, a file and another tab clear the part, and the same slot again keeps it`() = runTest(dispatcher) {
        store.scores[1] = eight
        val vm = loaded(eight)
        vm.onPartMove(2, 4)

        vm.openBook(0)
        vm.chooseSlot(0)
        assertEquals("the same slot again", ChosenPart(2, 4), vm.part)
        assertTrue(clears().isEmpty())

        vm.chooseSlot(1)
        assertEquals(1, vm.state.value.openBook)
        assertNull(vm.part)
        assertEquals(listOf("slot"), clears())

        vm.onPartMove(1, 2)
        inbox.offer(Opened.Refused(Refusal.TOO_LONG))
        runCurrent()
        assertEquals("a file that was refused leaves the slot as it was", ChosenPart(1, 2), vm.part)
        inbox.offer(Opened.Tune(score(n(71, 4), n(72, 4), n(74, 4))))
        runCurrent()
        assertEquals("the file came", 3, vm.line.size)
        assertNull(vm.part)
        assertEquals(listOf("slot", "file"), clears())

        vm.onPartMove(0, 1)
        vm.leftTab()
        assertNull(vm.part)
        assertEquals(listOf("slot", "file", "tab"), clears())
        vm.leftTab()
        assertEquals("a tab left with no part says nothing", 3, clears().size)
    }

    @Test
    fun `the app going to the background or a language switch keeps the part`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.enterTab()
        vm.onPartMove(2, 4)
        vm.leaveTab() // the tab off the screen: only another tab chosen (`leftTab`) clears it
        assertEquals(ChosenPart(2, 4), vm.part)
        vm.enterTab()
        assertEquals(ChosenPart(2, 4), vm.part)
        assertTrue(clears().isEmpty())
    }

    @Test
    fun `a file that comes while a key is held clears the part with one line`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartMove(3, 3)
        vm.openWriting(Part.FLUTE)
        vm.choose(3)
        vm.onKeyPressed(1) // a key held over the chosen step: it takes the step's place, a note still
        after(500)
        assertNotNull(vm.state.value.held)
        assertEquals(ChosenPart(3, 3), vm.part)
        inbox.offer(Opened.Tune(score(n(71, 4), n(72, 4), n(74, 4))))
        runCurrent()
        assertNull("the key was let go first", vm.state.value.held)
        assertEquals("the file came", 3, vm.line.size)
        assertNull(vm.part)
        assertEquals("ending the hold moved nothing and logged nothing", listOf("file"), clears())
    }

    @Test
    fun `a file that comes while Play runs clears the part with one line`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartMove(2, 4)
        vm.togglePlayback()
        runCurrent()
        assertTrue(vm.state.value.isPlaying)
        assertEquals("Play leaves it", ChosenPart(2, 4), vm.part)
        inbox.offer(Opened.Tune(score(n(71, 4), n(72, 4), n(74, 4))))
        runCurrent()
        assertFalse("the file stopped Play", vm.state.value.isPlaying)
        assertEquals(3, vm.line.size)
        assertNull(vm.part)
        assertEquals(listOf("file"), clears())
    }

    @Test
    fun `another slot chosen while Play runs ends Play and clears the part`() = runTest(dispatcher) {
        store.scores[1] = eight
        val vm = loaded(eight)
        vm.onPartMove(2, 4)
        vm.togglePlayback()
        runCurrent()
        assertTrue(vm.state.value.isPlaying)
        vm.chooseSlot(1)
        assertFalse("Play ended with the slot", vm.state.value.isPlaying)
        assertNull(vm.part)
        assertEquals(listOf("slot"), clears())
        assertEquals(listOf("book"), logger.events("flute.stop").map { it["reason"] })
    }

    @Test
    fun `another tab chosen while Play runs stops it before the part goes, as the tab's own stop would`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartMove(2, 4)
        vm.togglePlayback()
        runCurrent()
        assertTrue(vm.state.value.isPlaying)
        vm.leftTab() // chosen on the bar: the tab's own stop (`leaveTab`) comes a frame later
        assertFalse("Play ended with the tab chosen, not a frame later", vm.state.value.isPlaying)
        assertNull(vm.part)
        assertEquals(listOf("tab"), clears())
        val order = logger.events.map { it.event }.filter { it == "flute.stop" || it == "flute.part_clear" }
        assertEquals("the run stops first", listOf("flute.stop", "flute.part_clear"), order)
        assertEquals("leave", logger.events("flute.stop").single()["reason"])
        vm.leaveTab()
        assertEquals("the tab's own stop finds nothing to stop", 1, logger.events("flute.stop").size)
    }

    @Test
    fun `a letter key in the middle moves the part as the caret says`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartMove(3, 5) // f g a
        vm.openWriting(Part.FLUTE)
        vm.onClefTapped()
        write(vm, 0) // a note before the first step: the part moves on
        assertEquals(9, vm.line.size)
        assertEquals(ChosenPart(4, 6), vm.part)

        vm.onStepTapped(4) // the caret after the part's first step
        write(vm, 1)
        assertEquals("a note inside the part joins it", ChosenPart(4, 7), vm.part)

        vm.onStepTapped(7) // the caret right after the part's last step
        write(vm, 2)
        assertEquals("a note right after it stays out", ChosenPart(4, 7), vm.part)
        assertEquals(11, vm.line.size)

        vm.onStepTapped(2) // the caret before the part
        write(vm, 3)
        assertEquals(ChosenPart(5, 8), vm.part)
        assertTrue("writing never clears it here", clears().isEmpty())
    }

    @Test
    fun `a note erased inside the part leaves it, and the last one clears it`() = runTest(dispatcher) {
        val vm = loaded(score(n(60, 4), n(62, 4), n(64, 4), n(65, 4), n(67, 4))) // c d e f g
        vm.onPartMove(1, 3) // d e f
        vm.openWriting(Part.FLUTE)
        vm.choose(2)
        vm.eraseLast() // e
        assertEquals(listOf(60, 62, 65, 67), vm.line.map { (it as Sounding).pitch.midi })
        assertEquals(ChosenPart(1, 2), vm.part)
        vm.choose(1)
        vm.eraseLast() // d
        assertEquals(ChosenPart(1, 1), vm.part)
        assertTrue("it only shrank", clears().isEmpty())
        vm.choose(1)
        vm.eraseLast() // f, the last of the part
        assertNull(vm.part)
        assertEquals(listOf("erased"), clears())
        assertEquals(2, vm.line.size)
    }

    @Test
    fun `erasing what leaves the line with no note says erased, and an emptied line says empty`() = runTest(dispatcher) {
        val rests = loaded(score(n(60, 4), s(4)))
        rests.onPartMove(0, 0)
        rests.openWriting(Part.FLUTE)
        rests.choose(0)
        rests.eraseLast()
        assertNull(rests.part)
        assertEquals("a line of a rest has no part", listOf("erased"), clears())

        val one = loaded(score(n(60, 4)))
        one.onPartMove(0, 0)
        one.openWriting(Part.FLUTE)
        one.eraseLast()
        assertTrue(one.line.isEmpty())
        assertNull(one.part)
        assertEquals(listOf("erased", "empty"), clears())
    }

    @Test
    fun `the sponge on the part's one note among equal notes clears it`() = runTest(dispatcher) {
        val vm = loaded(score(n(60, 4), n(60, 4), n(60, 4)))
        vm.onPartMove(1, 1)
        vm.openWriting(Part.FLUTE)
        vm.onStepTapped(1) // the caret after the middle note
        assertEquals(2, vm.state.value.caret)
        vm.eraseLast() // the sponge takes the step before the caret: the part's note
        assertEquals(2, vm.line.size)
        assertNull(vm.part)
        assertEquals(listOf("erased"), clears())

        // The same three notes, the caret at the end: it takes the last one, and the part keeps its note.
        val end = loaded(score(n(60, 4), n(60, 4), n(60, 4)))
        end.onPartMove(1, 1)
        end.openWriting(Part.FLUTE)
        end.eraseLast()
        assertEquals(ChosenPart(1, 1), end.part)

        // And with the caret after the first: it takes the first, and the part's note moves down.
        val first = loaded(score(n(60, 4), n(60, 4), n(60, 4)))
        first.onPartMove(1, 1)
        first.openWriting(Part.FLUTE)
        first.onStepTapped(0)
        first.eraseLast()
        assertEquals(ChosenPart(0, 0), first.part)
        assertEquals(listOf("erased"), clears())
    }

    @Test
    fun `the rest key, the breath key, a join and a sticker move or keep the part by the same rule`() = runTest(dispatcher) {
        val rest = loaded(eight)
        rest.onPartMove(2, 3)
        rest.openWriting(Part.FLUTE)
        rest.onClefTapped()
        rest.onRestPressed()
        after(500)
        rest.onRestReleased()
        assertEquals(9, rest.line.size)
        assertEquals("a rest before the part moves it on", ChosenPart(3, 4), rest.part)

        val breath = loaded(eight)
        breath.onPartMove(2, 3)
        breath.openWriting(Part.FLUTE)
        breath.onStepTapped(0)
        breath.onBreath()
        assertEquals(Breath, breath.line[1])
        assertEquals("a breath before the part moves it on", ChosenPart(3, 4), breath.part)
        breath.onStepTapped(3) // the caret after the part's first step (the breath before it put the part at 3..4)
        breath.onBreath()
        assertEquals("a breath inside it joins it", ChosenPart(3, 5), breath.part)
        assertFalse("and is never an end", breath.line[breath.part!!.last] is Breath || breath.line[breath.part!!.first] is Breath)

        val join = loaded(eight)
        join.onPartMove(2, 3)
        join.openWriting(Part.FLUTE)
        join.onStepTapped(2) // the caret inside the part, after its first step
        join.onJoin()
        write(join, 1)
        assertEquals(9, join.line.size)
        assertTrue((join.line[3] as Sounding).slurred)
        assertEquals("a joined note inside it joins it", ChosenPart(2, 4), join.part)

        val sticker = loaded(eight)
        sticker.onPartMove(3, 3)
        sticker.openWriting(Part.FLUTE)
        sticker.choose(3)
        sticker.onStickers()
        sticker.onSticker(Sticker.ACCENT)
        assertTrue(Articulation.ACCENT in sticker.line[3].marks.articulations)
        assertEquals("a changed step stays in it", ChosenPart(3, 3), sticker.part)
        assertTrue(clears().isEmpty())
    }

    @Test
    fun `the words show when the tune has a note and no part, and never while it runs`() = runTest(dispatcher) {
        val vm = loaded(eight)
        assertTrue(vm.state.value.showsPartWords)
        vm.onPartMove(2, 3)
        assertFalse("a part is chosen", vm.state.value.showsPartWords)
        vm.onPartClear()
        assertTrue(vm.state.value.showsPartWords)
        vm.togglePlayback()
        runCurrent()
        assertFalse("Play runs", vm.state.value.showsPartWords)
        vm.stopRun()
        runCurrent()
        assertTrue(vm.state.value.showsPartWords)

        assertFalse("an empty slot", loaded(Score()).state.value.showsPartWords)
        assertFalse("rests alone", loaded(score(s(4), s(4))).state.value.showsPartWords)
        assertTrue(loaded(score(s(4), n(60, 4))).state.value.showsPartWords)
    }

    @Test
    fun `a tune of only a piano has no part and no words`() = runTest(dispatcher) {
        val piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime(0), PianoTime(96), Hand.LOWER)))
        val vm = loaded(Score(piano = piano))
        assertTrue(vm.state.value.hasPiano)
        assertTrue(vm.line.isEmpty())
        vm.onPartMove(0, 0)
        vm.onPartFrom(0)
        vm.onPartTo(1)
        assertNull(vm.part)
        assertFalse(vm.state.value.showsPartWords)
        assertTrue(logger.events("flute.part_choose").isEmpty())
    }

    /**
     * The first screen's page draws the flute's line with a rest to the piano's end where the piano goes on past it, at rest too
     * since 2026-12-16 ([FluteUiState.pageScore]): that rest is a step of the page past the child's line. The page takes no hold
     * and offers a screen reader no part there (since 2026-12-17, `ChosenPartScreenTest`), and a drag onto it stays on the
     * line's last step (`PartChoosing`'s `lastOf`); the view model too reads a step past the line as its last
     * ([ChosenPart.of]), whatever hands it one.
     */
    @Test
    fun `a step past the child's line is its last step to the view model`() = runTest(dispatcher) {
        val piano = PianoPart.of(listOf(PianoNote(Pitch.of(48), PianoTime(0), PianoTime(PianoTime.PER_QUARTER * 12), Hand.LOWER)))
        val vm = loaded(score(n(60, 4), n(62, 4), n(64, 4)).copy(piano = piano))
        val rest = vm.state.value.pageScore().line.items.lastIndex
        assertEquals("the page's rest is the step past the child's line", vm.line.size, rest)
        vm.onPartMove(rest, rest)
        assertEquals(ChosenPart(2, 2), vm.part)
        vm.onPartMove(0, rest)
        assertEquals(ChosenPart(0, 2), vm.part)
        vm.onPartClear()
        vm.onPartFrom(rest)
        assertEquals(ChosenPart(2, 2), vm.part)
        vm.onPartFrom(1)
        vm.onPartTo(rest)
        assertEquals(ChosenPart(1, 2), vm.part)
    }

    // ---- Play plays the part: the window, the count-in, "Get ready"'s note, and where the animal stands ----

    /** A tune's whole performance at the default 120 in 4/4 (a quarter is 500 ms), as Play makes it, cut to [part] as Play cuts it. */
    private fun performanceOf(tune: Score, part: ChosenPart?): Performance {
        val played = Performance.scoreToPlay(tune)
        val whole = Performance.of(played.line.items, played.piano, Pulse(120, TimeSignature.FOUR_FOUR), played.startAt)
        return part?.let { whole.window(it.steps, throughEnd = it.throughEnd(tune.line.items)) } ?: whole
    }

    /**
     * Everything Play sent the voice by [expected]'s own times, the first moment at [firstMs] of the test's time: nothing
     * a millisecond before a moment, all of it at its time, in order.
     */
    private fun TestScope.assertPlaysEachAtItsTime(expected: Performance, firstMs: Long) {
        var sent = emptyList<List<PlayAsk>>()
        for (moment in expected.moments.filter { it.asks.isNotEmpty() }) {
            after(firstMs + moment.atMs - 1 - testScheduler.currentTime)
            assertEquals("nothing before ${moment.atMs} ms", sent, tonePlayer.moments)
            after(1)
            sent = sent + listOf(moment.asks)
            assertEquals("the asks at ${moment.atMs} ms", sent, tonePlayer.moments)
        }
    }

    private val List<PlayAsk>.midis: List<Int> get() = filterIsInstance<PlayAsk.FluteOn>().map { it.midi }

    @Test
    fun `Play with a part sends only the part's asks, from its start`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartMove(2, 4) // e f g, from beat three
        val expected = performanceOf(eight, ChosenPart(2, 4))
        assertEquals("three quarters, worked by hand", 1500L, expected.lengthMs)
        val begun = testScheduler.currentTime
        vm.togglePlayback()
        runCurrent()
        // Six clicks of 500 ms in: five to the last tick and a click more to the first note.
        assertPlaysEachAtItsTime(expected, firstMs = begun + 3000)
        assertEquals("the part's own notes, not the tune's", listOf(64, 65, 67), tonePlayer.moments.flatten().midis)
    }

    @Test
    fun `Play with a part ends at the part's end and logs play_done`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartMove(2, 4)
        val begun = testScheduler.currentTime
        vm.togglePlayback()
        runCurrent()
        after(begun + 3000 + 1500 - 1 - testScheduler.currentTime)
        assertTrue("a millisecond before the part's end", vm.state.value.isPlaying)
        assertTrue(logger.events("flute.play_done").isEmpty())
        after(1)
        assertNull(vm.state.value.playing)
        assertEquals(1, logger.events("flute.play_done").size)
        assertNull("the voice was let go at the part's end", tonePlayer.sounding)
        assertEquals("the part stays", ChosenPart(2, 4), vm.part)
    }

    @Test
    fun `Play with a part logs from and to`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartMove(3, 6)
        vm.togglePlayback()
        runCurrent()
        assertEquals(
            mapOf(
                "notes" to 8, "rests" to 0, "bpm" to 120, "time" to TimeSignature.FOUR_FOUR.label,
                "leadIn" to 7, "tick" to false, "from" to 3, "to" to 6,
            ),
            logger.events("flute.play").single().fields,
        )
    }

    /** Click [n] of the newest session, at 120 in 4/4, heard now. */
    private fun TestScope.tick(n: Int) {
        player.events.tryEmit(
            BeatEvent(
                ClickEvent(
                    frame = n * 24_000L, strength = if (n % 4 == 0) BeatStrength.STRONG else BeatStrength.WEAK,
                    beatIndex = n % 4, barIndex = (n / 4).toLong(),
                ),
                audibleAtNanos = System.nanoTime(),
                sessionId = player.lastSession,
            ),
        )
        runCurrent()
    }

    @Test
    fun `a part starting on beat three counts in six ticks`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.setTick(true)
        vm.onPartMove(2, 4)
        vm.togglePlayback()
        runCurrent()
        assertEquals(
            listOf(FakeMetronomePlayer.Started(MetronomeConfig(120, TimeSignature.FOUR_FOUR), MetronomePlayer.Owner.RUN, audible = true, sounding = 6)),
            player.started,
        )
        assertEquals("on the first stone from the tap", Playing(2, stone = 0), vm.state.value.playing)
        for (click in 0..5) {
            tick(click)
            assertEquals(Playing(2, stone = click), vm.state.value.playing)
            assertTrue("nothing sounds on a stone", tonePlayer.moments.isEmpty())
        }
        after(499)
        assertTrue("the first note comes a click after the last tick", tonePlayer.moments.isEmpty())
        after(1)
        assertEquals(listOf(64), tonePlayer.moments.flatten().midis)
        assertEquals(Playing(2), vm.state.value.playing)
        assertEquals(6, logger.events("flute.play").single()["leadIn"])
    }

    /** The note Play's count-in names for [tune] with [part] chosen, as the words row reads it, on the first stone. */
    private fun TestScope.promptWith(tune: Score, part: ChosenPart): Int? {
        val vm = loaded(tune)
        vm.onPartMove(part.first, part.last)
        vm.togglePlayback()
        runCurrent()
        assertEquals("on a stone", 0, vm.state.value.playing?.stone)
        return vm.state.value.promptPitch?.midi
    }

    @Test
    fun `Get ready names the part's first note`() = runTest(dispatcher) {
        assertEquals("the part's, not the tune's c", 64, promptWith(eight, ChosenPart(2, 4)))
    }

    @Test
    fun `Get ready names the first note of the part after its rest`() = runTest(dispatcher) {
        assertEquals(64, promptWith(score(n(60, 4), s(4), n(64, 4), n(65, 4)), ChosenPart(1, 3)))
    }

    @Test
    fun `a part of a rest has no note to name in Get ready, and never the tune's`() = runTest(dispatcher) {
        assertNull(promptWith(score(n(60, 4), s(4), n(64, 4)), ChosenPart(1, 1)))
    }

    @Test
    fun `with a part the staff shows the part's lead-in stones`() = runTest(dispatcher) {
        val vm = loaded(eight)
        vm.onPartMove(2, 4)
        vm.togglePlayback()
        runCurrent()
        val leadIn = Timetable.ofPart(eight.line.items, 2..4, Pulse(120, TimeSignature.FOUR_FOUR), eight.startAt).leadIn
        assertEquals("a bar and the two clicks before beat three", 6, leadIn)
        for (stone in 0 until leadIn) {
            val state = vm.state.value
            assertEquals(Playing(2, stone = stone), state.playing)
            assertEquals("the part's stones for the staff", leadIn, state.stones)
            assertEquals("the animal on its stone", stone, state.animalStone)
            assertEquals("the stones lead to the part's first step", 2, state.animalIndex)
            assertNull("unlit through the count-in", state.litIndex)
            after(500)
        }
        assertEquals("the tune has begun", Playing(2), vm.state.value.playing)
        assertEquals(2, vm.state.value.litIndex)
        assertNull("off the stones", vm.state.value.animalStone)
        assertEquals("and their room stays while the part plays", leadIn, vm.state.value.stones)
    }

    @Test
    fun `Play with no part plays as before`() = runTest(dispatcher) {
        val vm = loaded(eight)
        val expected = performanceOf(eight, null)
        assertEquals("the whole tune: eight quarters", 4000L, expected.lengthMs)
        val begun = testScheduler.currentTime
        vm.togglePlayback()
        runCurrent()
        assertEquals("the count-in's four stones are shown", 4, vm.state.value.stones)
        // Four clicks of 500 ms in: three to the last tick and a click more to the first note.
        assertPlaysEachAtItsTime(expected, firstMs = begun + 2000)
        assertEquals(listOf(60, 62, 64, 65, 67, 69, 71, 72), tonePlayer.moments.flatten().midis)
        val line = logger.events("flute.play").single()
        assertEquals(
            listOf("notes", "rests", "bpm", "time", "leadIn", "tick"),
            line.fields.keys.toList(),
        )
        assertEquals(4, line["leadIn"])
        after(begun + 2000 + 4000 - testScheduler.currentTime)
        assertEquals(1, logger.events("flute.play_done").size)
    }

    // ---- Listen to me with a part (stage 2, plan Task 9) ----

    @Test
    fun `Listen to me with a part runs over the part and logs from and to`() = runTest(dispatcher) {
        // c d e f g a b c', a fermata over d (before the part) and over f (inside it); the part e f g, from beat three.
        val tune = score(*eight.line.items.mapIndexed { i, item -> if (i == 1 || i == 3) (item as Sounding).copy(marks = Marks(fermata = true)) else item }.toTypedArray())
        val items = tune.line.items
        val pulse = Pulse(120, TimeSignature.FOUR_FOUR)
        val vm = loaded(tune)
        vm.onPartMove(2, 4)
        vm.startListening()
        runCurrent()
        assertTrue(vm.state.value.isListening)
        // The run's setup, the value the session is given too: the whole line, the part's own timetable, waiting at f's hold
        // alone, and the part.
        val setup = recorder.beatStarted.single()
        assertEquals(items, setup.tune)
        assertEquals(2..4, setup.part)
        val timetable = Timetable.ofPart(items, 2..4, pulse, tune.startAt, Holds.of(items, pulse.timeSignature))
        assertEquals(timetable, setup.timetable)
        assertEquals("f's hold, two clicks into the part's bar and one more", listOf(TimedHold(4.0, 500.0)), timetable.holds)
        assertEquals("the run's tick waits there, counted from its first click", listOf(ClickHold(8.0, 500.0)), player.started.single().holds)
        // Its count-in leads to the part's first step: a bar and two clicks, the animal on the first stone, "Get ready" naming e.
        val state = vm.state.value
        assertEquals(6, state.stones)
        assertEquals(0, state.animalStone)
        assertEquals(2, state.animalIndex)
        assertEquals(2, state.listening?.index)
        assertEquals(64, state.promptPitch?.midi)
        assertEquals(
            mapOf("notes" to 8, "countIn" to 4, "run" to "beat", "tick" to false, "from" to 2, "to" to 4),
            logger.events("flute.listen").single().fields,
        )

        // Silent frames: the run ends by itself after the part's time (its last slot's end and the frames that finish it, before
        // two silent bars would), as a run over by itself after its last note: its screen stands, with its one line (the part's
        // three notes all missed), and the part with it.
        repeat(framesFor(8_000.0)) {
            engine.frames.tryEmit(silent)
            runCurrent()
        }
        assertEquals(true, vm.state.value.listening?.ended)
        assertEquals(Often.MISSED, vm.state.value.listening?.often)
        val done = logger.events("flute.listen_done").single()
        assertEquals("the part's three notes, none heard", 3, done["nothing"])
        assertEquals("missed", done["often"])
        assertTrue("not ended by silence", logger.events("flute.listen_stop").isEmpty())
        assertEquals(ChosenPart(2, 4), vm.part)
        vm.stopRun()
        runCurrent()
        assertFalse(vm.state.value.isListening)
        assertEquals("Stop keeps the part", ChosenPart(2, 4), vm.part)
        // Started again and stopped on a stone: the part stays.
        vm.startListening()
        runCurrent()
        vm.stopRun()
        runCurrent()
        assertEquals(ChosenPart(2, 4), vm.part)
        assertTrue(logger.events("flute.part_clear").isEmpty())

        // With the part cleared the run is the whole tune's, as before: its timetable, both holds, and no from or to.
        vm.onPartClear()
        vm.startListening()
        runCurrent()
        val whole = recorder.beatStarted.last()
        assertNull(whole.part)
        assertEquals(Timetable.of(items, pulse, tune.startAt, Holds.of(items, pulse.timeSignature)), whole.timetable)
        assertEquals(listOf("notes", "countIn", "run", "tick"), logger.events("flute.listen").last().fields.keys.toList())
        assertEquals(4, vm.state.value.stones)
        assertEquals(0, vm.state.value.listening?.index)
        vm.stopRun()
        runCurrent()
    }

    // The review of Task 9 (M1, the controller's ruling): a part with no note gives Listen to me nothing to check, as a tune of
    // rests alone does, so its button is off; Play still plays the part's silence.
    @Test
    fun `Listen to me is off for a part of rests alone and on again when the part is cleared`() = runTest(dispatcher) {
        val vm = loaded(score(n(60, 4), s(8), n(62, 4)))
        assertTrue(vm.state.value.canListen)
        vm.onPartMove(1, 1)
        assertEquals(ChosenPart(1, 1), vm.part)
        assertFalse("a part of rests alone: nothing to check", vm.state.value.canListen)
        assertTrue("Play still plays its silence", vm.state.value.canPlay)
        vm.startListening()
        runCurrent()
        assertFalse(vm.state.value.isListening)
        assertTrue("no run, no session", recorder.beatStarted.isEmpty())
        // A part with a note in it, beside the rest: on again.
        vm.onPartMove(1, 2)
        assertTrue(vm.state.value.canListen)
        vm.onPartMove(1, 1)
        assertFalse(vm.state.value.canListen)
        // The part cleared: the whole tune, which has notes.
        vm.onPartClear()
        assertTrue(vm.state.value.canListen)
        vm.startListening()
        runCurrent()
        assertTrue(vm.state.value.isListening)
        vm.stopRun()
        runCurrent()
    }

    @Test
    fun `a part ending on the last note before a closing breath plays on to the piano's end`() = runTest(dispatcher) {
        // c d e f and a breath, a low C held eight quarters under them: the piano goes on 2000 ms past the flute.
        val bass = PianoNote(Pitch.of(48), PianoTime(0), PianoTime(PianoTime.PER_QUARTER * 8), Hand.LOWER)
        val tune = score(n(60, 4), n(62, 4), n(64, 4), n(65, 4), Breath).copy(piano = PianoPart.of(listOf(bass)))
        val vm = loaded(tune)
        assertEquals("the line ends in its breath", Breath, vm.line.last())
        vm.onPartMove(1, 3) // d e f, the last note: only the breath follows
        assertEquals(ChosenPart(1, 3), vm.part)
        val expected = performanceOf(tune, ChosenPart(1, 3))
        assertEquals("from d's start to the piano's end: 4000 - 500", 3500L, expected.lengthMs)

        val begun = testScheduler.currentTime
        vm.togglePlayback()
        runCurrent()
        // The part begins one quarter into its bar: a bar and a click in, five clicks of 500 ms to the last tick, a click more.
        val start = begun + 2500
        after(start - 1 - testScheduler.currentTime)
        assertTrue("the bass is not struck before the part", tonePlayer.pianoSounding.isEmpty())
        after(1)
        assertEquals("struck again where the part begins, as a pianist who starts there plays it", setOf(48), tonePlayer.pianoSounding)
        after(start + 1500 - testScheduler.currentTime) // where a part that stopped after its last note would end
        assertTrue("the part's last note is over, the piano is not", vm.state.value.isPlaying)
        after(start + 3500 - 1 - testScheduler.currentTime)
        assertTrue("still playing with the piano a millisecond before its end", vm.state.value.isPlaying)
        assertEquals("the bass sounds through it", setOf(48), tonePlayer.pianoSounding)
        after(1)
        assertFalse(vm.state.value.isPlaying)
        assertEquals(1, logger.events("flute.play_done").size)
        assertTrue("every key let go", tonePlayer.pianoSounding.isEmpty())
    }
}
